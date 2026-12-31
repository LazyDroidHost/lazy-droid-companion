package io.github.lazydroidhost.companion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import io.github.lazydroidhost.companion.api.Site
import io.github.lazydroidhost.companion.api.Status
import io.github.lazydroidhost.design.Header
import io.github.lazydroidhost.design.Muted
import io.github.lazydroidhost.design.Page
import io.github.lazydroidhost.design.Section
import io.github.lazydroidhost.design.SiteTile
import io.github.lazydroidhost.design.Symbol
import io.github.lazydroidhost.design.SymbolButton
import io.github.lazydroidhost.design.SymbolIcon
import io.github.lazydroidhost.design.SymbolRow
import io.github.lazydroidhost.design.Tabs
import io.github.lazydroidhost.design.bytes
import io.github.lazydroidhost.design.many
import io.github.lazydroidhost.design.palette
import io.github.lazydroidhost.design.symbolSize
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The website [id] of the phone in use: how it is, its numbers, its log, and its settings. With [numbersFirst], it opens on the numbers. */
@Composable
internal fun SiteScreen(remote: Remote, id: String, numbersFirst: Boolean, edit: () -> Unit, back: () -> Unit) {
    var tab by rememberSaveable(id) { mutableIntStateOf(if (numbersFirst) 1 else 0) }
    val site = remote.status?.sites?.firstOrNull { it.id == id }
    val scroll = rememberScrollState()
    val place = remote.status?.sites?.indexOfFirst { it.id == id } ?: -1
    Page(
        header = {
            Header(
                site?.name ?: "Website", "on ${remote.phone.title}", asleep = remote.asleep, back = back,
                art = { SiteTile(site?.name.orEmpty(), place.coerceAtLeast(0), remote.asleep, 56.dp, onHeader = true) },
            )
        },
        scroll, columns = tab == 0 || tab == 1,
        tabs = { Tabs(listOf(Symbol.OVERVIEW to "Overview", Symbol.STATISTICS to "Statistics", Symbol.LOG to "Log", Symbol.SETTINGS to "Settings"), tab) { tab = it } },
    ) {
        WithStatus(remote, edit) { status ->
            when {
                site == null -> Muted("This website is no longer on ${remote.phone.title}.")
                tab == 0 -> Overview(site, status, remote) { tab = 3 }
                tab == 1 -> StatisticsOf(remote, status, site) { }
                tab == 2 -> LogView(remote, site, status.settings.siteLogDays, scroll, edit, program = site.program != null)
                else -> SiteSettings(site, status, remote, removed = back)
            }
        }
    }
}

@Composable
private fun Overview(site: Site, status: Status, remote: Remote, openSettings: () -> Unit) {
    val free = !remote.busy && site.activity == "idle"
    Section("Website", Symbol.WEBSITE) {
        if (site.repo == null) Muted("Nothing is installed yet. Visitors see a welcome page.") else SelectionContainer { Text(site.repo) }
        site.branch?.let { Muted("Branch $it") }
        Renamed(site, remote)
        val checked = site.checkedAt?.let { "Last checked ${ago(status.time - it)}. " }.orEmpty()
        val mode = when (site.updates) {
            "automatic" -> "New releases are installed automatically."
            "ask" -> "The phone asks before it installs a new release."
            "off" -> "The phone doesn't check for new releases."
            else -> ""
        }
        if (site.live != null) SymbolRow(Symbol.GOOD, "${site.live} is live", checked + mode, tint = if (remote.asleep) MaterialTheme.colorScheme.onSurfaceVariant else palette.good)
        else if (site.repo != null) SymbolRow(Symbol.TIME, "Not live yet", checked + mode)
        val recent = site.last24h
        if (status.settings.statistics && recent != null && site.repo != null) {
            SymbolRow(Symbol.PEOPLE, "${many(recent.visitors, "visitor")} in 24 hours", "${many(recent.requests, "request")}, ${bytes(recent.bytes)} sent")
        }
        site.diskBytes?.takeIf { it > 0 }?.let { SymbolRow(Symbol.STORAGE, "${bytes(it)} of storage", "All versions on the phone") }
        Activity(site)
        if (site.repo != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (site.available != null) Button(enabled = free, onClick = { remote.change { install(site.id) } }) { Text("Install") }
            // As on the phone itself: with automatic updates, what it finds is installed.
            SymbolButton("Check now", Symbol.REFRESH, enabled = free) { remote.change { if (site.updates == "automatic") install(site.id) else check(site.id) } }
        }
    }
    Section("Addresses", Symbol.LINK) {
        val links = LocalUriHandler.current
        for (address in site.addresses) {
            val (symbol, kind) = when (address.kind) {
                "domain" -> Symbol.WEBSITE to "Your own domain"
                "temporary" -> Symbol.CLOUD to "Temporary address"
                "local" -> Symbol.NETWORK to "Only on the phone's network"
                else -> Symbol.LINK to address.kind
            }
            // The address comes from the phone. Nothing but a web page may open. runCatching: there may be no browser.
            val open = { runCatching { links.openUri(address.url) }; Unit }.takeIf { address.url.startsWith("https://") || address.url.startsWith("http://") }
            SymbolRow(symbol, kind, address.url, open) { if (open != null) SymbolIcon(Symbol.OPEN, Modifier.symbolSize(20.dp), "Open", MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Muted(if (site.addresses.isEmpty()) "Only the phone itself can open it, on port ${site.port}." else "Port ${site.port} on the phone.")
    }
    site.program?.let { program ->
        Section("Program", Symbol.PROGRAM) {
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
            if (program.state == "needs-runner") ChooseRunner(site, status, remote)
            val asked = site.appSettings
            if (asked != null && (asked.waiting || program.state == "needs-settings")) {
                if (asked.waiting) Muted("${asked.version} waits for them, and only then goes live.")
                Button(onClick = openSettings) { Text("Fill in settings") }
            }
            if (program.runner != null && program.state != "needs-runner") Muted("In Runner ${program.runner}" + program.runnerVersion?.let { ", version $it" }.orEmpty())
            // A phone that doesn't know about unsigned releases only installs signed ones.
            if (site.allowUnsigned != null && program.signer == null) Muted("This version isn't signed, so nobody can tell if it comes from its makers.")
            if (program.trial) Muted("This version is new and still has to prove itself. If it fails, the one before it comes back.")
        }
    }
    if (site.versions.isNotEmpty()) Section("On the phone", Symbol.PHONE) {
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

/** Installing one needs somebody at the phone, because Android asks there. From here, a web app can only share one that is there. */
@Composable
private fun ChooseRunner(site: Site, status: Status, remote: Remote) {
    val phone = remote.phone.title
    val number = site.program?.runner
    Muted("A Runner is a small app on the phone that keeps web apps away from the rest of the phone, and from each other.")
    Text(
        if (number != null) "Best is one of its own: open this web app in LazyDroidHost on $phone, and tap Install Runner $number."
        else "All Runners on $phone are taken.",
    )
    val taken = status.runners.filter { it.sites.isNotEmpty() }
    if (site.program?.canChooseRunner != true || taken.isEmpty()) return
    Text("Or share one", style = MaterialTheme.typography.titleMedium)
    Muted("Web apps in the same Runner can read and change each other's data. Only do that with web apps you trust. You can't change it later.")
    for (one in taken) {
        val others = one.sites.map { id -> status.sites.firstOrNull { it.id == id }?.name ?: id }.joinToString()
        OutlinedButton(enabled = !remote.busy, onClick = {
            remote.ask(
                "Run ${site.name} in Runner ${one.number} on $phone?", "It shares the Runner with $others. They can read and change each other's data, and you can't change it later.", "Share",
            ) { remote.change { change(site.id, buildJsonObject { put("runner", one.number) }) } }
        }) { Text("Runner ${one.number}, with $others") }
    }
}
