package io.github.lazydroidhost.companion.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.lazydroidhost.companion.CompanionApp
import io.github.lazydroidhost.companion.api.PhoneClient
import io.github.lazydroidhost.companion.api.PhoneException
import io.github.lazydroidhost.companion.api.Status
import io.github.lazydroidhost.companion.data.Phone
import io.github.lazydroidhost.design.Muted
import io.github.lazydroidhost.design.Section
import io.github.lazydroidhost.design.Symbol
import io.github.lazydroidhost.design.palette
import io.github.lazydroidhost.design.wholeWidth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Something to say yes or no to. [title] names the phone. */
internal class Question(val title: String, val text: String, val yes: String, val change: () -> Unit)

/** The phone in use, as the screens see it: its newest status, and the way to change something on it. */
@Stable
internal class Remote(val phone: Phone, val client: PhoneClient, private val scope: CoroutineScope) {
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
    val asleep get() = problem != null || status?.awake == false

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
            delay(if (now != null && (now.app.update.activity != "idle" || now.sites.any { it.activity != "idle" })) BUSY_MS else REFRESH_MS)
        }
    }

    private suspend fun look() {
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

    fun ask(title: String, text: String, yes: String, change: () -> Unit) {
        question = Question(title, text, yes, change)
    }

    private companion object {
        const val REFRESH_MS = 5_000L
        const val BUSY_MS = 1_000L
    }
}

/** Follows [phone] while the app is on the screen. */
@Composable
internal fun rememberRemote(app: CompanionApp, phone: Phone): Remote {
    val remote = remember(phone) { Remote(phone, PhoneClient(app.http, phone), app.scope) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, remote) { owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { remote.follow() } }
    return remote
}

/** Asks again and again while the app is on the screen, and keeps the last answer. [key] is what the answer belongs to. */
@Composable
internal fun <T : Any> rememberAnswer(vararg key: Any?, every: Long, ask: suspend () -> T): T? {
    var answer by remember(*key) { mutableStateOf<T?>(null) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, *key) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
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
                TextButton(onClick = {
                    remote.question = null
                    question.change()
                }) { Text(question.yes) }
            },
            dismissButton = { TextButton(onClick = { remote.question = null }) { Text("Cancel") } },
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

/** Shows [content] with the newest status. If the phone stopped answering, a card above it says so. */
@Composable
internal fun WithStatus(remote: Remote, edit: () -> Unit, content: @Composable (Status) -> Unit) {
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
