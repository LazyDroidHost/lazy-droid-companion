package io.github.lazydroidhost.companion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import io.github.lazydroidhost.companion.CompanionApp
import io.github.lazydroidhost.companion.api.PhoneClient
import io.github.lazydroidhost.companion.api.PhoneException
import io.github.lazydroidhost.companion.api.Shown
import io.github.lazydroidhost.companion.data.Address
import io.github.lazydroidhost.companion.data.Phone
import io.github.lazydroidhost.companion.data.Phones
import io.github.lazydroidhost.design.Header
import io.github.lazydroidhost.design.Muted
import io.github.lazydroidhost.design.Page
import io.github.lazydroidhost.design.Pose
import io.github.lazydroidhost.design.SwitchRow
import io.github.lazydroidhost.design.Symbol
import io.github.lazydroidhost.design.Wrong
import java.util.UUID
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** The form for a new phone, or for the [saved] one. It's only saved once the phone has answered. */
@Composable
internal fun ConnectScreen(app: CompanionApp, phones: Phones, saved: Phone?, back: (() -> Unit)?, done: (new: Boolean) -> Unit) {
    KeepScreenPrivate()
    var name by rememberSaveable { mutableStateOf(saved?.name.orEmpty()) }
    var address by rememberSaveable { mutableStateOf(saved?.address.orEmpty()) }
    var access by rememberSaveable { mutableStateOf(saved?.accessId != null) }
    // Not rememberSaveable: Android would keep these outside of the encrypted storage.
    var key by remember { mutableStateOf("") }
    var accessId by remember { mutableStateOf("") }
    var accessSecret by remember { mutableStateOf("") }
    // The fingerprint of the certificate that the user has compared.
    var trusted by rememberSaveable { mutableStateOf(saved?.certificate) }
    // The address that [trusted] belongs to.
    var trustedAt by rememberSaveable { mutableStateOf(saved?.address) }
    var offer by remember { mutableStateOf<Shown?>(null) }
    // The address that saved secrets would go to now, while the user is asked about it, and the one with a yes.
    var asking by remember { mutableStateOf<String?>(null) }
    var confirmed by remember { mutableStateOf<String?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current

    fun connect() {
        focus.clearFocus()
        problem = null
        val where = Address.parse(address) ?: return run { problem = "This isn't an address like http://192.168.1.50:8089." }
        val phone = Phone(
            id = saved?.id ?: UUID.randomUUID().toString(),
            name = name.trim().ifEmpty { null },
            address = where,
            key = key.trim().ifEmpty { saved?.key.orEmpty() },
            accessId = if (access) accessId.trim().ifEmpty { saved?.accessId.orEmpty() } else null,
            accessSecret = if (access) accessSecret.trim().ifEmpty { saved?.accessSecret.orEmpty() } else null,
        )
        problem = when {
            access && !where.toHttpUrl().isHttps -> "Cloudflare Access needs an https address."
            !Phones.canBeSent(phone.key) -> "Enter the key from LazyDroidHost. It has only letters, digits and dashes."
            access && !(Phones.canBeSent(phone.accessId!!) && Phones.canBeSent(phone.accessSecret!!)) -> "Enter both parts of the service token, without spaces."
            else -> phones.problem(phone)
        }
        if (problem != null) return
        val reusingSecrets = saved != null && (key.isBlank() || (access && (accessId.isBlank() || accessSecret.isBlank())))
        if (addressChangeWarning(saved?.address, where, reusingSecrets) != AddressChange.NONE && confirmed != where) {
            asking = where
            return
        }
        // Another phone has another certificate. The saved one is only good for the saved address.
        if (!sameHost(trustedAt, where)) {
            trusted = saved?.certificate?.takeIf { sameHost(saved.address, where) }
            trustedAt = where
        }
        busy = true
        // The yes is for the network that the user sees now, even if this device joins another one before the phone answers.
        val network = app.network.value
        scope.launch {
            try {
                // Before anything else, so that the key only goes to a phone that the user has recognized.
                val shown = PhoneClient(app.http, phone).certificate()
                if (shown != null && !shown.known && shown.fingerprint != trusted) {
                    offer = shown
                    return@launch
                }
                val whole = phone.copy(certificate = shown?.takeIf { !it.known }?.fingerprint)
                PhoneClient(app.http, whole).status()
                app.store.update { it.with(whole) }
                app.openNetworks.approve(whole, network)
                done(saved == null)
            } catch (e: PhoneException) {
                problem = e.message
            } catch (_: java.security.GeneralSecurityException) {
                problem = "Android couldn't encrypt the key, so nothing was saved. Restart this device and try again."
            } finally {
                busy = false
            }
        }
    }

    Page({ Header(if (saved == null) "Connect to a phone" else "Edit ${saved.title}", "LDH Companion", Pose.CONNECT, back = back) }) {
        if (app.store.lost && phones.all.isEmpty()) Wrong("This device can no longer read the saved phones. Connect to them again.")
        if (saved == null) {
            Muted("This app manages phones that run LazyDroidHost. In LazyDroidHost on that phone, open Connect and turn on the admin page. It shows the address and a key.")
        }
        Field("Address", address, "http://192.168.1.50:8089", KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next)) { address = it }
        if (Address.parse(address)?.let(Address::isOpen) == true) Muted("This connection isn't encrypted. Use it only on a network you trust. A newer LazyDroidHost can encrypt it: $WHERE_HTTPS_IS.")
        Secret("Key", key, saved?.key != null) { key = it }
        Field("Name, if you like", name, "A8+ (local)", KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next)) { name = it }
        SwitchRow("Cloudflare Access", "Only if you put it in front of the phone. It needs a service token.", access, Symbol.KEY) { access = it }
        if (access) {
            Secret("Client ID", accessId, saved?.accessId != null) { accessId = it }
            Secret("Client secret", accessSecret, saved?.accessSecret != null) { accessSecret = it }
        }
        problem?.let { Wrong(it) }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Button(enabled = !busy && address.isNotBlank() && (key.isNotBlank() || saved != null), onClick = ::connect) {
            Text(if (saved == null) "Connect" else "Save")
        }
    }
    offer?.let { shown ->
        CertificateQuestion(shown, changed = trusted != null, cancel = { offer = null }) {
            trusted = shown.fingerprint
            offer = null
            connect()
        }
    }
    val where = asking
    if (saved != null && where != null) {
        AddressQuestion(saved, where, cancel = { asking = null }) {
            confirmed = where
            asking = null
            connect()
        }
    }
}

/** What is risky about sending saved secrets to the new address of a phone. */
internal enum class AddressChange { NONE, HOST_CHANGED, DOWNGRADED_TO_HTTP }

/** Another port, or https instead of http, is fine on the same host. Without https is the worst, so it wins if the host changed too. */
internal fun addressChangeWarning(savedAddress: String?, newAddress: String, reusingSecrets: Boolean): AddressChange {
    if (savedAddress == null || !reusingSecrets) return AddressChange.NONE
    val old = savedAddress.toHttpUrlOrNull()
    val next = newAddress.toHttpUrlOrNull()
    return when {
        old?.isHttps == true && next?.isHttps == false -> AddressChange.DOWNGRADED_TO_HTTP
        !sameHost(savedAddress, newAddress) -> AddressChange.HOST_CHANGED
        else -> AddressChange.NONE
    }
}

private fun sameHost(one: String?, other: String): Boolean {
    val host = one?.toHttpUrlOrNull()?.host ?: return false
    return host.equals(other.toHttpUrlOrNull()?.host, ignoreCase = true)
}

/** Before anything saved for [phone] goes to [where], if that is another host or no longer encrypted. */
@Composable
private fun AddressQuestion(phone: Phone, where: String, cancel: () -> Unit, send: () -> Unit) {
    val open = addressChangeWarning(phone.address, where, reusingSecrets = true) == AddressChange.DOWNGRADED_TO_HTTP
    val moved = !sameHost(phone.address, where)
    AlertDialog(
        onDismissRequest = cancel,
        title = { Text(if (moved) "Send what is saved to another address?" else "Send what is saved without encryption?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("You didn't enter everything again. So the app sends the key or service token that it saved for ${phone.title} to the new address.")
                Text("Saved: ${phone.address}\nNew: $where")
                if (moved) Text("This is another address than before. Whoever is there gets what is saved, and could use it to get into your phone. Send it only if this is still the same phone.")
                if (open) Text("The new address starts with http://, so the connection is no longer encrypted. Others on the network could read what is sent.")
                Muted("Nothing was sent yet.")
            }
        },
        confirmButton = { TextButton(onClick = send) { Text("Send") } },
        dismissButton = { TextButton(onClick = cancel) { Text("Cancel") } },
    )
}

/** Nobody vouches for a certificate that a phone made itself. So the user compares it. [changed] if there was another one before. */
@Composable
private fun CertificateQuestion(shown: Shown, changed: Boolean, cancel: () -> Unit, trust: () -> Unit) = AlertDialog(
    onDismissRequest = cancel,
    title = { Text("Is this your phone?") },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (changed) Text("This isn't the certificate from last time. That's fine if somebody changed it on the phone.")
            Text("Android doesn't know the certificate at this address. Compare its fingerprint with the one in LazyDroidHost on the phone: $WHERE_HTTPS_IS. Trust it only if they are the same.")
            // In rows of 8, the same as in LazyDroidHost.
            SelectionContainer { Text(shown.fingerprint.chunked(24).joinToString("\n"), fontFamily = FontFamily.Monospace) }
            Muted("Valid until ${date(shown.expiresAt)}. Nothing was sent to the phone yet, not even the key.")
        }
    },
    confirmButton = { TextButton(onClick = trust) { Text("Trust it") } },
    dismissButton = { TextButton(onClick = cancel) { Text("Cancel") } },
)

internal const val WHERE_HTTPS_IS = "Connect > Admin page > HTTPS"

@Composable
private fun Field(label: String, value: String, example: String, keyboard: KeyboardOptions, change: (String) -> Unit) = OutlinedTextField(
    value, change, Modifier.fillMaxWidth(),
    label = { Text(label) },
    placeholder = { Text(example) },
    singleLine = true,
    keyboardOptions = keyboard,
)

/** With [saved], there is one already, which stays if this is empty. */
@Composable
private fun Secret(label: String, value: String, saved: Boolean, change: (String) -> Unit) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value, change, Modifier.fillMaxWidth(),
        label = { Text(label) },
        supportingText = if (saved) ({ Text("Saved. Leave it empty to keep it.") }) else null,
        trailingIcon = { TextButton(onClick = { visible = !visible }) { Text(if (visible) "Hide" else "Show") } },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
    )
}
