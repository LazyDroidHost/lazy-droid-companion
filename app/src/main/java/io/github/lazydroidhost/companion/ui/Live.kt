package io.github.lazydroidhost.companion.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.lazydroidhost.companion.api.PhoneClient
import io.github.lazydroidhost.companion.api.PhoneException
import io.github.lazydroidhost.companion.api.Status
import io.github.lazydroidhost.companion.data.Phone
import kotlinx.coroutines.delay

/** The last [status] a phone sent, and what is wrong if it no longer does. */
internal data class Live(
    val status: Status? = null,
    val problem: String? = null,
    /** How old [status] is, in milliseconds. */
    val age: Long = 0,
)

/** Asks [phone] again and again while the app is on the screen. */
@Composable
internal fun rememberLive(phone: Phone, client: PhoneClient): State<Live> {
    val live = remember(phone) { mutableStateOf(Live()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, phone) {
        var answeredAt = 0L
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                live.value = try {
                    Live(client.status()).also { answeredAt = SystemClock.elapsedRealtime() }
                } catch (e: PhoneException) {
                    Live(live.value.status, e.message, SystemClock.elapsedRealtime() - answeredAt)
                }
                delay(if (live.value.status?.sites.orEmpty().any { it.activity != "idle" }) BUSY_MS else REFRESH_MS)
            }
        }
    }
    return live
}

/** Shows [content] with the newest status. If the phone stopped answering, a card above it says so. */
@Composable
internal fun WithStatus(live: Live, phone: Phone, edit: () -> Unit, content: @Composable (Status) -> Unit) {
    val status = live.status
    if (live.problem != null) {
        Section("No connection") {
            Wrong(live.problem)
            Muted(if (status == null) "Trying again every few seconds." else "What is below is from ${ago(live.age)}.")
            OutlinedButton(onClick = edit) { Text("Change address or key") }
        }
    }
    if (status != null) {
        content(status)
    } else if (live.problem == null) {
        Muted("Asking ${phone.title}\u2026")
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

private const val REFRESH_MS = 5_000L
private const val BUSY_MS = 1_000L
