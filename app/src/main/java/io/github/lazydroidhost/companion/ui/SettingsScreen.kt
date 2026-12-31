package io.github.lazydroidhost.companion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import io.github.lazydroidhost.companion.api.Status
import io.github.lazydroidhost.design.Muted
import io.github.lazydroidhost.design.Section
import io.github.lazydroidhost.design.SwitchRow
import io.github.lazydroidhost.design.Symbol
import io.github.lazydroidhost.design.SymbolRow
import io.github.lazydroidhost.design.Working
import io.github.lazydroidhost.design.Wrong
import io.github.lazydroidhost.design.many
import io.github.lazydroidhost.design.palette
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The settings of LazyDroidHost on the phone in use. */
@Composable
internal fun SettingsScreen(status: Status, remote: Remote) {
    val settings = status.settings
    val free = !remote.busy
    fun set(name: String, on: Boolean) = remote.change { changeSettings(buildJsonObject { put(name, on) }) }

    AppCard(status, remote)
    RunnersCard(status, remote)
    Section("General", Symbol.SETTINGS) {
        settings.startWithPhone?.let {
            SwitchRow("Start with the phone", "After a restart, the websites come back by themselves, unless somebody stopped them.", it, Symbol.POWER, free) { on -> set("startWithPhone", on) }
        }
        SwitchRow("Statistics", "Counts visits and what LazyDroidHost needs, without storing who visited.", settings.statistics, Symbol.STATISTICS, free) { on -> set("statistics", on) }
    }
    DomainCard(status, remote)
    status.gitServers?.let { GitServersCard(it, status, remote.phone.title) }
    if (settings.appLogDays != null && settings.siteLogDays != null) Section("Logs", Symbol.LOG) {
        Text("Keep the log of LazyDroidHost for", style = MaterialTheme.typography.titleMedium)
        Days(settings.appLogDays, listOf(7, 30, 90), free) { remote.change { changeSettings(buildJsonObject { put("appLogDays", it) }) } }
        Text("Keep the logs of the websites for", style = MaterialTheme.typography.titleMedium)
        Days(settings.siteLogDays, listOf(0, 1, 7, 30, 90), free) { remote.change { changeSettings(buildJsonObject { put("siteLogDays", it) }) } }
    }
    BackupCard(status, remote)
    Muted("More is on the phone itself, on its admin page, and in ldh.")
}

/** Only shows how it is. A mistake here would cut off this app too, so the switch and the token are on the phone itself. */
@Composable
private fun DomainCard(status: Status, remote: Remote) {
    val domain = status.domain
    Section("Your own domain", Symbol.CLOUD) {
        when {
            !status.settings.ownDomain -> SymbolRow(Symbol.WEBSITE, "Off", if (status.settings.hasTunnelToken) "The token of your Cloudflare Tunnel is on the phone." else "It needs the token of a Cloudflare Tunnel.", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            domain.problem != null -> Wrong(domain.problem)
            domain.state == "connected" -> SymbolRow(Symbol.GOOD, "Connected", "Through your Cloudflare Tunnel", tint = palette.good)
            else -> SymbolRow(Symbol.TIME, domain.state.replaceFirstChar(Char::uppercase), "Through your Cloudflare Tunnel")
        }
        for (route in domain.routes) {
            val site = status.sites.indexOfFirst { it.id == route.site }
            Column {
                SelectionContainer { Text(route.address) }
                Muted("Leads to ${if (site >= 0) status.sites[site].name else route.service}")
            }
        }
        Muted("You change this in LazyDroidHost on ${remote.phone.title}, under Connect.")
    }
}

/** The version of LazyDroidHost, and what happens with new ones. */
@Composable
private fun AppCard(status: Status, remote: Remote) {
    val update = status.app.update
    val phone = remote.phone.title
    Section("LazyDroidHost ${status.app.version}", Symbol.UPDATE) {
        update.problem?.let { Wrong(it) }
        when (update.activity) {
            "checking" -> Working("Looking for a new version", null)
            "downloading" -> Working("Downloading ${update.available.orEmpty()}", update.percent)
            "installing" -> Working("Installing ${update.available.orEmpty()}. The phone doesn't answer for a few seconds.", null)
            else -> {
                if (update.available != null) Text("${update.available} is ready.")
                else update.checkedAt?.let { Muted("This is the newest version. Last checked ${ago(status.time - it)}.") }
                if (update.available != null && update.alone == false) Muted("Somebody has to tap Update on the phone.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (update.available != null && update.alone != false) Button(enabled = !remote.busy, onClick = {
                        remote.ask(
                            "Update LazyDroidHost on $phone?",
                            "From ${status.app.version} to ${update.available}. The websites are offline for a few seconds, and temporary addresses change.", "Update",
                        ) { remote.change { installApp() } }
                    }) { Text("Update") }
                    OutlinedButton(enabled = !remote.busy, onClick = { remote.change { checkApp() } }) { Text("Check now") }
                }
            }
        }
        status.settings.appUpdates?.let { mode ->
            Text("New versions", style = MaterialTheme.typography.titleMedium)
            Modes(mode, !remote.busy) { remote.change { changeSettings(buildJsonObject { put("appUpdates", it) }) } }
        }
    }
}

/** The small apps in which web apps run, and the update of all of them. The first install is always up to somebody at the phone. */
@Composable
private fun RunnersCard(status: Status, remote: Remote) {
    if (status.runners.isEmpty()) return
    val updates = status.runnerUpdates
    val phone = remote.phone.title
    Section("Runners", Symbol.PROGRAM) {
        Muted("Small apps on the phone in which web apps run, away from the rest of it. They come with LazyDroidHost.")
        for (one in status.runners) {
            val old = one.number in updates?.outdated.orEmpty()
            SymbolRow(
                if (old) Symbol.UPDATE else Symbol.GOOD, "Runner ${one.number}, version ${one.version}" + if (old) ", needs an update" else "",
                status.sites.filter { it.id in one.sites }.joinToString { it.name }.ifEmpty { "No web app in it" }, tint = if (old) palette.warn else palette.good,
            )
        }
        when {
            updates == null -> Unit
            updates.updating != null -> Working("Updating Runner ${updates.updating}", null)
            updates.outdated.isEmpty() -> Muted("All of them are up to date.")
            !updates.alone -> Muted("Somebody has to tap Update on the phone, at the top of Websites.")
            else -> Button(enabled = !remote.busy, onClick = {
                remote.ask("Update the Runners on $phone?", "Each web app is offline for a few seconds. Its data stays.", "Update") { remote.change { updateRunners() } }
            }) { Text(if (updates.outdated.size > 1) "Update all Runners" else "Update Runner ${updates.outdated.single()}") }
        }
        updates?.problem?.let { Wrong(it) }
    }
}

@Composable
private fun Days(chosen: Int, choices: List<Int>, enabled: Boolean, choose: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // On the admin page or with ldh, it can be any number.
        for (one in (choices + chosen).distinct().sorted()) {
            FilterChip(one == chosen, { if (one != chosen) choose(one) }, { Text(if (one == 0) "Off" else many(one.toLong(), "day")) }, enabled = enabled)
        }
    }
}
