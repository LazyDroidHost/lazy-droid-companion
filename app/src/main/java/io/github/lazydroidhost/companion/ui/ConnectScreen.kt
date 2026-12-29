package io.github.lazydroidhost.companion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import io.github.lazydroidhost.companion.CompanionApp
import io.github.lazydroidhost.companion.api.PhoneClient
import io.github.lazydroidhost.companion.api.PhoneException
import io.github.lazydroidhost.companion.data.Address
import io.github.lazydroidhost.companion.data.Phone
import io.github.lazydroidhost.companion.data.Phones
import java.util.UUID
import kotlinx.coroutines.launch

/** The form for a new phone, or for the [saved] one. It's only saved once the phone has answered. */
@Composable
internal fun ConnectScreen(app: CompanionApp, phones: Phones, saved: Phone?, back: (() -> Unit)?, done: (new: Boolean) -> Unit) {
    var name by rememberSaveable { mutableStateOf(saved?.name.orEmpty()) }
    var address by rememberSaveable { mutableStateOf(saved?.address.orEmpty()) }
    var access by rememberSaveable { mutableStateOf(saved?.accessId != null) }
    // Not rememberSaveable: Android would keep these outside of the encrypted storage.
    var key by remember { mutableStateOf("") }
    var accessId by remember { mutableStateOf("") }
    var accessSecret by remember { mutableStateOf("") }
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
            !Phones.canBeSent(phone.key) -> "Enter the key from LazyDroidHost. It has only letters, digits and dashes."
            access && !(Phones.canBeSent(phone.accessId!!) && Phones.canBeSent(phone.accessSecret!!)) -> "Enter both parts of the service token, without spaces."
            else -> phones.problem(phone)
        }
        if (problem != null) return
        busy = true
        scope.launch {
            try {
                PhoneClient(app.http, phone).status()
                app.store.update { it.with(phone) }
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

    Page({ Title(if (saved == null) "Connect to a phone" else "Edit ${saved.title}") }, back) {
        if (app.store.lost && phones.all.isEmpty()) Wrong("This device can no longer read the saved phones. Connect to them again.")
        if (saved == null) {
            Muted("This app manages phones that run LazyDroidHost. In LazyDroidHost on that phone, open Connect and turn on the admin page. It shows the address and a key.")
        }
        Field("Address", address, "http://192.168.1.50:8089", KeyboardType.Uri) { address = it }
        if (Address.parse(address)?.let(Address::isOpen) == true) Muted("This connection isn't encrypted. Use it only on a network you trust.")
        Secret("Key", key, saved?.key != null) { key = it }
        Field("Name, if you like", name, "attic") { name = it }
        Row(
            Modifier.fillMaxWidth().toggleable(access, role = Role.Switch) { access = it },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Cloudflare Access", style = MaterialTheme.typography.bodyLarge)
                Muted("Only if you put it in front of the phone. It needs a service token.")
            }
            Switch(access, onCheckedChange = null)
        }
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
}

@Composable
private fun Field(label: String, value: String, example: String, type: KeyboardType = KeyboardType.Text, change: (String) -> Unit) = OutlinedTextField(
    value, change, Modifier.fillMaxWidth(),
    label = { Text(label) },
    placeholder = { Text(example) },
    singleLine = true,
    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = type, imeAction = ImeAction.Next),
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
