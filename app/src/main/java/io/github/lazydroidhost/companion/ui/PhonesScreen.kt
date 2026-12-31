package io.github.lazydroidhost.companion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.lazydroidhost.companion.CompanionApp
import io.github.lazydroidhost.companion.api.PhoneClient
import io.github.lazydroidhost.companion.api.PhoneException
import io.github.lazydroidhost.companion.api.Status
import io.github.lazydroidhost.companion.data.Address
import io.github.lazydroidhost.companion.data.Phone
import io.github.lazydroidhost.companion.data.Phones
import io.github.lazydroidhost.design.Droid
import io.github.lazydroidhost.design.Header
import io.github.lazydroidhost.design.Muted
import io.github.lazydroidhost.design.Page
import io.github.lazydroidhost.design.Panel
import io.github.lazydroidhost.design.Pose
import io.github.lazydroidhost.design.StateMark
import io.github.lazydroidhost.design.Symbol
import io.github.lazydroidhost.design.SymbolButton
import io.github.lazydroidhost.design.WholeWidth
import io.github.lazydroidhost.design.inRows
import io.github.lazydroidhost.design.many
import io.github.lazydroidhost.design.palette

/** All saved phones. Also what the app shows if none of them is in use. */
@Composable
internal fun PhonesScreen(app: CompanionApp, phones: Phones, use: (String) -> Unit, edit: (String) -> Unit, add: () -> Unit) {
    var forgetting by rememberSaveable { mutableStateOf<String?>(null) }
    val all = phones.all.sortedBy { it.title.lowercase() }
    val network by app.network.collectAsStateWithLifecycle()
    val approvals by app.openNetworks.approvals.collectAsStateWithLifecycle()
    // With plain http, others on the network could read the key. So only the phone in use is asked, and only after a yes to this network.
    val polled = remember(phones, network, approvals) {
        phones.all.filter { !Address.isOpen(it.address) || (it.id == phones.inUseId && app.openNetworks.allowed(it, network)) }.map { it.id }.toSet()
    }
    // What a phone said before the app stopped asking it is too old to show.
    val states = all.associate { phone -> phone.id to key(phone) { rememberState(app, phone, enabled = phone.id in polled) }?.takeIf { phone.id in polled } }
    val asked = states.values.count { it != null }
    val awake = states.values.count { it?.status != null && it.status.awake != false }
    Page(
        {
            Header(
                if (phones.inUse == null) "Choose a phone" else "Phones",
                when {
                    polled.isEmpty() || asked < polled.size -> many(all.size.toLong(), "phone")
                    polled.size < all.size -> "$awake of ${many(polled.size.toLong(), "checked phone")} ${if (awake == 1) "is" else "are"} awake"
                    all.size == 1 -> if (awake == 1) "It's awake" else "It's asleep, or out of reach"
                    else -> "$awake of ${all.size} ${if (awake == 1) "is" else "are"} awake"
                },
                Pose.LOG, asleep = polled.isNotEmpty() && asked == polled.size && awake == 0,
            )
        },
        columns = true,
    ) {
        if (phones.inUse == null) UpdateCard(app)
        for (phone in all) key(phone.id) {
            val state = states[phone.id]
            val status = state?.status
            Box(Modifier.inRows()) {
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val grey = state != null && (status == null || status.awake == false)
                        Box(Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(if (grey) palette.asleepHead else palette.head), Alignment.Center) { Droid(asleep = grey, size = 38.dp) }
                        Column(Modifier.weight(1f)) {
                            Text(phone.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Muted(phone.address)
                        }
                        status?.phone?.batteryPercent?.let { StateMark("$it%", Symbol.BATTERY, MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    if (Address.isOpen(phone.address)) StateMark("Not encrypted", Symbol.WARNING, palette.warn)
                    Muted(
                        (if (phone.id == phones.inUseId) "In use. " else "") + when {
                            phone.id !in polled ->
                                if (phone.id == phones.inUseId) "Waiting for you to connect on this network."
                                else "Not checked automatically over plain HTTP. Tap Use to connect."
                            state == null -> "Asking\u2026"
                            state.stranger -> "It has a certificate that you haven't compared. Edit it here to do that."
                            status == null -> if (state.silent) "No answer." else "It answers, but doesn't let this app in."
                            status.awake == false -> "Its websites are asleep."
                            else -> many(status.sites.size.toLong(), "website") + "."
                        },
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (phone.id != phones.inUseId) Button(onClick = { use(phone.id) }) { Text("Use") }
                        OutlinedButton(onClick = { edit(phone.id) }) { Text("Edit") }
                        TextButton(onClick = { forgetting = phone.id }) { Text("Forget", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        WholeWidth {
            SymbolButton("Connect to another phone", Symbol.ADD, Modifier.widthIn(max = 480.dp).fillMaxWidth(), onClick = add)
        }
        if (phones.inUse == null) OwnSettings(app)
    }
    val phone = phones.all.firstOrNull { it.id == forgetting } ?: return
    AlertDialog(
        onDismissRequest = { forgetting = null },
        title = { Text("Forget ${phone.title}?") },
        text = { Text("This only removes it from this app. The key still works elsewhere. To end that, create a new key in LazyDroidHost on that phone.") },
        confirmButton = {
            TextButton(onClick = {
                forgetting = null
                app.store.update { it.without(phone.id) }
                app.openNetworks.forget(phone.id)
            }) { Text("Forget") }
        },
        dismissButton = { TextButton(onClick = { forgetting = null }) { Text("Cancel") } },
    )
}

/** What a phone said last. Without a [status], it didn't, or it doesn't know the key, or it's a [stranger] by its certificate. */
private class PhoneState(val status: Status?, val silent: Boolean = false, val stranger: Boolean = false)

@Composable
private fun rememberState(app: CompanionApp, phone: Phone, enabled: Boolean): PhoneState? {
    val client = remember(phone) { PhoneClient(app.http, phone) }
    return rememberAnswer(phone, every = 15_000, enabled = enabled) {
        // The screen only hears about another network a moment later.
        if (!app.openNetworks.allowed(phone, app.network.value)) throw PhoneException("Connect on this network first.")
        try {
            PhoneState(client.status())
        } catch (e: PhoneException) {
            PhoneState(null, e.silent, e.stranger)
        }
    }
}
