package io.github.lazydroidhost.companion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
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
import io.github.lazydroidhost.design.Choice
import io.github.lazydroidhost.design.Header
import io.github.lazydroidhost.design.Muted
import io.github.lazydroidhost.design.Page
import io.github.lazydroidhost.design.Section
import io.github.lazydroidhost.design.SwitchRow
import io.github.lazydroidhost.design.Symbol
import io.github.lazydroidhost.design.SymbolRow
import io.github.lazydroidhost.design.Working
import io.github.lazydroidhost.design.Wrong
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Asks where a new website comes from. */
@Composable
internal fun AddScreen(remote: Remote, status: Status?, back: () -> Unit, added: (String) -> Unit) {
    Page({ Header("Add a website", "on ${remote.phone.title}", asleep = remote.asleep, back = back) }) {
        SourceForm(null, status, remote.phone.title, !remote.busy) { source -> remote.change({ add(source.fields()) }) { added(it.id) } }
        if (remote.busy) Working("Adding it to ${remote.phone.title}", null)
    }
}

/** Everything about one website that can be changed. */
@Composable
internal fun SiteSettings(site: Site, status: Status, remote: Remote, removed: () -> Unit) {
    val phone = remote.phone.title
    val free = !remote.busy
    fun set(fields: JsonObjectBuilder.() -> Unit) = remote.change { change(site.id, buildJsonObject(fields)) }

    site.appSettings?.let { AppSettingsCard(site, it, remote) }
    Section("Website", Symbol.WEBSITE) {
        SourceForm(site, status, phone, free) { source ->
            fun install(keepData: Boolean? = null) = remote.change { change(site.id, source.fields(keepData)) }
            val data = source.data(site, status)
            when {
                site.repo == null -> install()
                data == Source.Data.STAYS -> install(keepData = true)
                data == Source.Data.ASK || data == Source.Data.EARLIER -> remote.ask(
                    "Still the same web app on $phone?",
                    (if (data == Source.Data.EARLIER) "${source.repo} was here before, and still has its own data from then.\n\n" else "") + "If ${site.name} only has a new name or a new place, keep its data. ${source.repo} then goes on with all that it has stored and with its settings, also the " +
                        "secret ones. It has to be signed with the same key.\n\nAnother web app has to start empty. The data from before then stays on the phone, out of its " +
                        "reach, until you remove this website.",
                    if (data == Source.Data.EARLIER) "Go on with its own data from before" else "Same web app, keep its data",
                    listOfNotNull(
                        if (data == Source.Data.EARLIER) Answer("Same web app as now, keep the data of now") { install(keepData = true) } else null,
                        Answer("Another one, start empty") { install(keepData = false) },
                    ),
                ) { install(keepData = if (data == Source.Data.EARLIER) null else true) }
                else -> remote.ask(
                    "Replace ${site.name} on $phone?",
                    "The phone installs ${source.repo}${if (source.server == null) "" else " from the branch ${source.branch}"} in its place. Visitors then see that website." +
                        if (data == Source.Data.LOST) " It starts without the data that the web app has stored. To keep that, first update LazyDroidHost." else "",
                    "Replace",
                ) { install() }
            }
        }
        Renamed(site, remote)
        Text(if (site.gitServer == null) "New releases" else "New versions", style = MaterialTheme.typography.titleMedium)
        Modes(site.updates, free) { set { put("updates", it) } }
        // Only web apps with a program are signed.
        if (site.allowUnsigned != null && (site.allowUnsigned || site.unsigned != null || site.program != null)) SwitchRow(
            "Allow unsigned releases",
            if (site.unsigned != null && !site.allowUnsigned) "${site.unsigned} has no signature, so it isn't installed."
            else "For web apps whose makers don't sign them, such as your own while you try things out.",
            site.allowUnsigned, Symbol.KEY, free,
        ) { on ->
            if (!on) set { put("allowUnsigned", false) }
            else remote.ask(
                "Allow unsigned releases of ${site.name} on $phone?",
                "A signature proves that a new version comes from the same people as the one before. Without it, anybody who gets into the repository can run their program on the phone, and in its network. Only do this if it's yours, or if you trust it.",
                "Allow",
            ) { set { put("allowUnsigned", true) } }
        }
    }
    if (status.runnerUpdates != null) Section("Name", Symbol.PAGE) {
        Entry("Name", site.displayName.orEmpty(), site.repo?.substringAfterLast('/') ?: "New website", KeyboardType.Text, "Save", free, mayBeEmpty = true) { set { put("displayName", it) } }
        Muted("Only for you. Empty: the name of the repository.")
        SelectionContainer { Muted("ID ${site.id}. It stays the same, whatever the website or its repository is called.") }
    }
    Section("Addresses", Symbol.LINK) {
        SwitchRow(
            "Temporary address", "For trying it out, without an account. Anyone with the address can open the website. It changes with every start.",
            site.temporaryAddress, Symbol.CLOUD, free,
        ) { set { put("temporaryAddress", it) } }
        SwitchRow("Local network", "Other devices on the phone's network can open this website.", site.localNetwork, Symbol.NETWORK, free) { set { put("localNetwork", it) } }
        if (site.localNetwork && site.https != null) Https(site, site.https, status, phone, free, ::set)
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
                ". The repository stays as it is.",
            "Remove",
        ) { remote.change({ remove(site.id) }) { removed() } }
    }) { Text("Remove this website", color = if (free) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) }
}

/** HTTPS for the local network, if it's [on]. Certificates are only added on the phone: from here, their keys would travel. */
@Composable
private fun Https(site: Site, on: Boolean, status: Status, phone: String, free: Boolean, set: (JsonObjectBuilder.() -> Unit) -> Unit) {
    val all = status.certificates
    val chosen = all.firstOrNull { it.id == site.certificate }
    if (all.isEmpty() && !on) return SymbolRow(Symbol.KEY, "HTTPS", "Off. It needs a certificate first. Add one in LazyDroidHost on $phone, under Connect.")
    SwitchRow(
        "HTTPS", "Encrypts the connections on the local network. Other devices then need the address with https. The tunnels go on as before.",
        on, Symbol.KEY, free,
    ) { wanted ->
        set {
            put("https", wanted)
            if (wanted) (chosen ?: all.firstOrNull())?.let { put("certificate", it.id) }
        }
    }
    if (!on) return
    Text("Certificate", style = MaterialTheme.typography.titleMedium)
    Column(Modifier.selectableGroup()) {
        for (one in all) Choice(one.name, one == chosen, free) {
            if (one != chosen) set {
                put("certificate", one.id)
                put("https", true)
            }
        }
    }
    if (chosen == null) Wrong(if (all.isEmpty()) "There is no certificate on $phone. Add one there, under Connect." else "Choose a certificate. Without one, HTTPS doesn't work.")
    else details(chosen, status.time)?.let { SelectionContainer { Muted(it) } } ?: Wrong("$phone can't read this certificate anymore. Replace it there.")
    Muted("You add certificates in LazyDroidHost on $phone, under Connect.")
    Entry("Port for HTTPS", site.httpsPort?.toString().orEmpty(), "8443", KeyboardType.Number, "Save", free) { set { put("httpsPort", port(it)) } }
}

/** GitHub leads from the old name to the new one, but the signature of a web app is only good for one of them. */
@Composable
internal fun Renamed(site: Site, remote: Remote) {
    val new = site.movedTo ?: return
    Text("This repository is now called $new.")
    Muted(if (site.program != null) "With the new name, the web app keeps its data and settings." else "With the new name, everything else stays as it is.")
    Button(enabled = !remote.busy && site.activity == "idle", onClick = { remote.change { change(site.id, Source(new, null, Source.BRANCH).fields(keepData = true)) } }) { Text("Use the new name") }
}

/** A port the way the API wants it. If it isn't a number, the phone says what it has to be. */
internal fun port(typed: String): JsonPrimitive = typed.toIntOrNull()?.let { JsonPrimitive(it) } ?: JsonPrimitive(typed)

/** A field with its own button, which only works once there is something new in it. */
@Composable
private fun Entry(label: String, now: String, example: String, type: KeyboardType, button: String, enabled: Boolean, mayBeEmpty: Boolean = false, save: (String) -> Unit) {
    val focus = LocalFocusManager.current
    var text by rememberSaveable(now) { mutableStateOf(now) }
    val ready = enabled && (mayBeEmpty || text.isNotBlank()) && text.trim() != now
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
