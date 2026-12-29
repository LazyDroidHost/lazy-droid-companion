package io.github.lazydroidhost.companion.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.lazydroidhost.companion.api.Site
import io.github.lazydroidhost.companion.api.Status

/** The website [id] of the phone in use: how it is, its log, and its settings. */
@Composable
internal fun SiteScreen(remote: Remote, id: String, edit: () -> Unit, back: () -> Unit) {
    var tab by rememberSaveable(id) { mutableIntStateOf(0) }
    val site = remote.status?.sites?.firstOrNull { it.id == id }
    val scroll = rememberScrollState()
    Page(
        title = { TitleOn(site?.name ?: "Website", remote.phone) },
        back, scroll,
        tabs = {
            SecondaryTabRow(tab) {
                listOf("Overview", "Log", "Settings").forEachIndexed { index, title -> Tab(index == tab, { tab = index }, text = { Text(title) }) }
            }
        },
    ) {
        WithStatus(remote, edit) { status ->
            when {
                site == null -> Muted("This website is no longer on ${remote.phone.title}.")
                tab == 0 -> Overview(site, status, remote)
                tab == 2 -> SiteSettings(site, status, remote, removed = back)
                else -> LogView(remote.client, site.id, status.settings.siteLogDays, scroll, program = site.program != null)
            }
        }
    }
}

@Composable
private fun Overview(site: Site, status: Status, remote: Remote) {
    val free = !remote.busy && site.activity == "idle"
    Section("Website") {
        if (site.repo == null) Muted("Nothing is installed yet. Visitors see a welcome page.") else SelectionContainer { Text(site.repo) }
        Activity(site)
        site.checkedAt?.let { Muted("Last checked ${ago(status.time - it)}.") }
        when (site.updates) {
            "automatic" -> Muted("New releases are installed automatically.")
            "ask" -> Muted("The phone asks before it installs a new release.")
            "off" -> Muted("The phone doesn't check for new releases.")
        }
        if (status.settings.statistics) Visits(site)
        site.diskBytes?.takeIf { it > 0 }?.let { Muted("Needs ${bytes(it)} of storage.") }
        if (site.repo != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (site.available != null) Button(enabled = free, onClick = { remote.change { install(site.id) } }) { Text("Install") }
            // As on the phone itself: with automatic updates, what it finds is installed.
            OutlinedButton(enabled = free, onClick = { remote.change { if (site.updates == "automatic") install(site.id) else check(site.id) } }) { Text("Check now") }
        }
    }
    Section("Addresses") {
        val links = LocalUriHandler.current
        for (address in site.addresses) Column(
            // The address comes from the phone. Nothing but a web page may open. runCatching: there may be no browser.
            Modifier.fillMaxWidth().clickable(enabled = address.url.startsWith("https://") || address.url.startsWith("http://"), onClickLabel = "Open", role = Role.Button) {
                runCatching { links.openUri(address.url) }
            }.padding(vertical = 4.dp),
        ) {
            Text(address.url, color = MaterialTheme.colorScheme.primary)
            Muted(
                when (address.kind) {
                    "domain" -> "Your own domain"
                    "temporary" -> "Temporary address"
                    "local" -> "Only on the phone's network"
                    else -> address.kind
                },
            )
        }
        Muted(if (site.addresses.isEmpty()) "Only the phone itself can open it, on port ${site.port}." else "Port ${site.port} on the phone.")
    }
    site.program?.let { program ->
        Section("Program") {
            Text(
                when (program.state) {
                    "off" -> "Off"
                    "needs-runner" -> "Needs a Runner"
                    "needs-settings" -> "Needs a few settings"
                    "starting" -> "Starting"
                    "running" -> "Running"
                    "resting" -> "It ended, and starts again after a while"
                    else -> program.state
                },
            )
            if (program.runner != null && program.state != "needs-runner") Muted("In Runner ${program.runner}")
            if (program.trial) Muted("This version is new and still has to prove itself. If it fails, the one before it comes back.")
        }
    }
    if (site.versions.isNotEmpty()) Section("On the phone") {
        // The repository is only worth its space when there is more than one.
        val mixed = site.versions.map { it.repo }.distinct().size > 1
        for (version in site.versions) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f)) {
                Text(version.tag, style = MaterialTheme.typography.bodyLarge)
                Muted(listOfNotNull(version.repo.takeIf { mixed }, "installed ${ago(status.time - version.installedAt)}", version.bytes?.let(::bytes)).joinToString(", "))
            }
            if (version.live) Text("Live", color = MaterialTheme.colorScheme.primary)
            else TextButton(enabled = free, onClick = {
                remote.ask("Go live with ${version.tag} on ${remote.phone.title}?", "Visitors of ${site.name} then see it instead of ${site.live ?: "the welcome page"}.", "Go live") {
                    remote.change { activate(site.id, version.id) }
                }
            }) { Text("Go live") }
        }
    }
}
