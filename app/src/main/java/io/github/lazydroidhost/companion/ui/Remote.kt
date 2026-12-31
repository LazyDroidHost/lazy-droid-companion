package io.github.lazydroidhost.companion.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.lazydroidhost.companion.CompanionApp
import io.github.lazydroidhost.companion.api.PhoneClient
import io.github.lazydroidhost.companion.api.PhoneException
import io.github.lazydroidhost.companion.api.Status
import io.github.lazydroidhost.companion.data.Address
import io.github.lazydroidhost.companion.data.Phone
import io.github.lazydroidhost.design.Muted
import io.github.lazydroidhost.design.Panel
import io.github.lazydroidhost.design.Section
import io.github.lazydroidhost.design.StateMark
import io.github.lazydroidhost.design.Symbol
import io.github.lazydroidhost.design.palette
import io.github.lazydroidhost.design.wholeWidth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Something to say yes or no to. [title] names the phone. [others] are more answers that do something. */
internal class Question(val title: String, val text: String, val yes: String, val others: List<Answer> = emptyList(), val change: () -> Unit)

internal class Answer(val text: String, val change: () -> Unit)

/**
 * The phone in use, as the screens see it: its newest status, and the way to change something on it. [mayAsk] says whether the key may
 * travel on the network this device is on right now, and [connectHere] is the user's yes to that.
 */
@Stable
internal class Remote(
    val phone: Phone, private val phoneClient: PhoneClient, private val scope: CoroutineScope,
    private val mayAsk: () -> Boolean, val connectHere: () -> Unit,
) {
    /** Others on the network could read the key on its way. */
    val open: Boolean = Address.isOpen(phone.address)

    /** Nothing is sent until the user says that it's fine on this network. */
    var paused by mutableStateOf(false)

    /** There is no network that the user could say yes to. */
    var offline by mutableStateOf(false)

    /**
     * Get it anew for each request, and don't keep it: the screen only hears about another network a moment later, and by then the key
     * would be on its way.
     */
    val client: PhoneClient get() = if (mayAsk()) phoneClient else throw PhoneException(NOT_HERE)

    /** The last one the phone sent. */
    var status by mutableStateOf<Status?>(null)
        private set

    /** Why there is no newer one. */
    var problem by mutableStateOf<String?>(null)
        private set

    /** There was no answer at all, so the phone may be off or somewhere else. */
    var silent by mutableStateOf(false)
        private set

    /** Nothing goes on there as far as this app can tell: it shows in grey. */
    val asleep get() = paused || problem != null || status?.awake == false

    /** How old [status] is, in milliseconds. */
    var age by mutableLongStateOf(0L)
        private set

    /** A change is on its way. Until it's done, there can't be another one. */
    var busy by mutableStateOf(false)
        private set

    /** Why the last change didn't work, until the user has read it. */
    var refusal by mutableStateOf<String?>(null)
    var question by mutableStateOf<Question?>(null)

    private var answeredAt = 0L
    private var changes = 0

    /** Asks the phone again and again. */
    suspend fun follow() {
        while (true) {
            look()
            val now = status
            delay(if (now != null && (now.app.update.activity != "idle" || now.runnerUpdates?.updating != null || now.sites.any { it.activity != "idle" })) BUSY_MS else REFRESH_MS)
        }
    }

    private suspend fun look() {
        if (!mayAsk()) return
        val before = changes
        try {
            val answer = client.status()
            // Asked before a change, and answered after it: this would show the old state again.
            if (before != changes) return
            status = answer
            problem = null
            silent = false
            answeredAt = SystemClock.elapsedRealtime()
        } catch (e: PhoneException) {
            problem = e.message
            silent = e.silent
            age = SystemClock.elapsedRealtime() - answeredAt
        }
    }

    /** Does [what], and then [done] if it worked. Goes on if the user leaves the screen. */
    fun <T> change(what: suspend PhoneClient.() -> T, done: (T) -> Unit = {}) {
        if (busy) return
        if (paused || !mayAsk()) {
            refusal = NOT_HERE
            return
        }
        busy = true
        scope.launch {
            try {
                val result = client.what()
                changes++
                look()
                done(result)
            } catch (e: PhoneException) {
                changes++
                refusal = e.message
            } finally {
                busy = false
            }
        }
    }

    fun change(what: suspend PhoneClient.() -> Unit) = change(what) { }

    fun ask(title: String, text: String, yes: String, others: List<Answer> = emptyList(), change: () -> Unit) {
        question = Question(title, text, yes, others, change)
    }

    private companion object {
        const val REFRESH_MS = 5_000L
        const val BUSY_MS = 1_000L
        const val NOT_HERE = "Connect on this network first."
    }
}

/** Follows [phone] while the app is on the screen. With plain http, only on a network that the user said yes to. */
@Composable
internal fun rememberRemote(app: CompanionApp, phone: Phone): Remote {
    val remote = remember(phone) {
        Remote(
            phone, PhoneClient(app.http, phone), app.scope,
            mayAsk = { app.openNetworks.allowed(phone, app.network.value) },
            connectHere = { app.openNetworks.approve(phone, app.network.value) },
        )
    }
    val network by app.network.collectAsStateWithLifecycle()
    val approvals by app.openNetworks.approvals.collectAsStateWithLifecycle()
    val allowed = remember(phone, network, approvals) { app.openNetworks.allowed(phone, network) }
    remote.paused = !allowed
    remote.offline = remote.open && network == null
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, remote, allowed) {
        if (allowed) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { remote.follow() }
    }
    return remote
}

/** Asks again and again while the app is on the screen, and keeps the last answer. [key] is what the answer belongs to. Asks nothing unless [enabled]. */
@Composable
internal fun <T : Any> rememberAnswer(vararg key: Any?, every: Long, enabled: Boolean = true, ask: suspend () -> T): T? {
    var answer by remember(*key) { mutableStateOf<T?>(null) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, enabled, *key) {
        if (enabled) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                // Without an answer, the status says why.
                try { answer = ask() } catch (_: PhoneException) { }
                delay(every)
            }
        }
    }
    return answer
}

/** What has to be answered or read before anything else. */
@Composable
internal fun Dialogs(remote: Remote) {
    remote.question?.let { question ->
        AlertDialog(
            onDismissRequest = { remote.question = null },
            title = { Text(question.title) },
            // What a restore does can be a long list.
            text = { Text(question.text, Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = {
                @Composable
                fun Choose(text: String, change: () -> Unit) = TextButton(onClick = {
                    remote.question = null
                    change()
                }) { Text(text) }
                // Three long answers don't fit next to each other.
                Column(horizontalAlignment = Alignment.End) {
                    Choose(question.yes, question.change)
                    question.others.forEach { Choose(it.text, it.change) }
                    if (question.others.isNotEmpty()) Choose("Cancel") { }
                }
            },
            dismissButton = if (question.others.isNotEmpty()) null else ({ TextButton(onClick = { remote.question = null }) { Text("Cancel") } }),
        )
    }
    remote.refusal?.let { why ->
        AlertDialog(
            onDismissRequest = { remote.refusal = null },
            title = { Text("That didn't work") },
            text = { Text(why) },
            confirmButton = { TextButton(onClick = { remote.refusal = null }) { Text("OK") } },
        )
    }
}

/** Instead of what the phone would say, while the app waits for a yes to this network. */
@Composable
internal fun PausedCard(remote: Remote, edit: () -> Unit) = Box(Modifier.wholeWidth()) {
    Section("Connection isn't encrypted", Symbol.WARNING, tint = palette.warn) {
        Text("The address of ${remote.phone.title} starts with http://. Others on the same network could read the key on its way. So the app sends nothing on a new network until you say so.")
        Muted("Connect only on a network you trust. To encrypt the connection, turn on HTTPS in LazyDroidHost on that phone: $WHERE_HTTPS_IS.")
        if (remote.offline) Muted("No network connection right now.")
        Button(enabled = !remote.offline, onClick = remote.connectHere) { Text("Connect on this network") }
        OutlinedButton(onClick = edit) { Text("Change address or key") }
    }
}

/** Stays as long as the app talks to a phone with plain http. */
@Composable
internal fun OpenNotice(remote: Remote) {
    if (remote.open && !remote.paused) Box(Modifier.wholeWidth()) {
        Panel { StateMark("Not encrypted \u2014 key travels in plain text on this network", Symbol.WARNING, palette.warn) }
    }
}

/** Shows [content] with the newest status. If the phone stopped answering, or the app waits for a yes to this network, a card says so. */
@Composable
internal fun WithStatus(remote: Remote, edit: () -> Unit, content: @Composable (Status) -> Unit) {
    // Without the content, nothing in it can ask the phone either.
    if (remote.paused) return PausedCard(remote, edit)
    OpenNotice(remote)
    val status = remote.status
    val problem = remote.problem
    if (problem != null) Box(Modifier.wholeWidth()) {
        Section("No connection", Symbol.WARNING, tint = palette.warn) {
            Text(problem)
            Muted(if (status == null) "Trying again every few seconds." else "What is below is from ${ago(remote.age)}.")
            OutlinedButton(onClick = edit) { Text("Change address or key") }
        }
    }
    if (status != null) {
        content(status)
    } else if (problem == null) {
        Muted("Asking ${remote.phone.title}\u2026")
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}
