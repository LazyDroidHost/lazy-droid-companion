package io.github.lazydroidhost.companion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.lazydroidhost.companion.api.Site
import io.github.lazydroidhost.companion.api.Status
import io.github.lazydroidhost.design.Header
import io.github.lazydroidhost.design.Muted
import io.github.lazydroidhost.design.Page
import io.github.lazydroidhost.design.Section
import io.github.lazydroidhost.design.SwitchRow
import io.github.lazydroidhost.design.Symbol
import io.github.lazydroidhost.design.Working
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private const val PACKAGES = "A public GitHub repository whose releases have a site.zip, or for web apps with a program, an ldh-app.zip."

/** Asks for the repository of a new website. */
@Composable
internal fun AddScreen(remote: Remote, back: () -> Unit, added: (String) -> Unit) {
    Page({ Header("Add a website", "on ${remote.phone.title}", asleep = remote.asleep, back = back) }) {
        Muted(PACKAGES)
        Entry("Repository", "", "owner/repo", KeyboardType.Uri, "Install", !remote.busy) { repo ->
            remote.change({ add(repo) }) { added(it.id) }
        }
        if (remote.busy) Working("Adding it to ${remote.phone.title}", null)
    }
}

/** Everything about one website that can be changed. */
@Composable
internal fun SiteSettings(site: Site, status: Status, remote: Remote, removed: () -> Unit) {
    val phone = remote.phone.title
    val free = !remote.busy
    fun set(fields: JsonObjectBuilder.() -> Unit) = remote.change { change(site.id, buildJsonObject(fields)) }

    Section("Website", Symbol.WEBSITE) {
        Muted(PACKAGES)
        Entry("Repository", site.repo.orEmpty(), "owner/repo", KeyboardType.Uri, "Install", free) { repo ->
            if (site.repo == null) set { put("repo", repo) }
            else remote.ask("Replace ${site.name} on $phone?", "The phone installs $repo in its place. Visitors then see that website.", "Replace") { set { put("repo", repo) } }
        }
        Text("New releases", style = MaterialTheme.typography.titleMedium)
        Modes(site.updates, free) { set { put("updates", it) } }
    }
    Section("Addresses", Symbol.LINK) {
        SwitchRow(
            "Temporary address", "For trying it out, without an account. Anyone with the address can open the website. It changes with every start.",
            site.temporaryAddress, Symbol.CLOUD, free,
        ) { set { put("temporaryAddress", it) } }
        SwitchRow("Local network", "Other devices on the phone's network can open this website.", site.localNetwork, Symbol.NETWORK, free) { set { put("localNetwork", it) } }
        Entry("Port", "${site.port}", "8090", KeyboardType.Number, "Save", free) { set { put("port", port(it)) } }
        if (status.settings.ownDomain) Muted("If your domain leads to this website, change the port in Cloudflare too.")
    }
    Section("More", Symbol.SETTINGS) {
        SwitchRow("Single-page app", "Unknown addresses show the start page instead of \"not found\".", site.singlePageApp, Symbol.PAGE, free) { set { put("singlePageApp", it) } }
        val place = status.sites.indexOfFirst { it.id == site.id } + 1
        if (status.sites.size > 1) {
            Text("Place $place of ${status.sites.size} in the list", style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(enabled = free && place > 1, onClick = { set { put("position", place - 1) } }) { Text("Move up") }
                OutlinedButton(enabled = free && place < status.sites.size, onClick = { set { put("position", place + 1) } }) { Text("Move down") }
            }
        }
    }
    TextButton(enabled = free, onClick = {
        remote.ask(
            "Remove ${site.name} from $phone?",
            "It goes offline, and its versions are deleted from the phone" + (if (site.program != null) ", with all the data it has stored" else "") +
                ". The repository on GitHub stays as it is.",
            "Remove",
        ) { remote.change({ remove(site.id) }) { removed() } }
    }) { Text("Remove this website", color = if (free) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) }
}

/** A port the way the API wants it. If it isn't a number, the phone says what it has to be. */
internal fun port(typed: String): JsonPrimitive = typed.toIntOrNull()?.let { JsonPrimitive(it) } ?: JsonPrimitive(typed)

/** A field with its own button, which only works once there is something new in it. */
@Composable
private fun Entry(label: String, now: String, example: String, type: KeyboardType, button: String, enabled: Boolean, save: (String) -> Unit) {
    val focus = LocalFocusManager.current
    var text by rememberSaveable(now) { mutableStateOf(now) }
    val ready = enabled && text.isNotBlank() && text.trim() != now
    fun send() {
        if (!ready) return
        focus.clearFocus()
        save(text.trim())
    }
    OutlinedTextField(
        text, { text = it }, Modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = { Text(example) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = type, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { send() }),
    )
    Button(enabled = ready, onClick = ::send) { Text(button) }
}
