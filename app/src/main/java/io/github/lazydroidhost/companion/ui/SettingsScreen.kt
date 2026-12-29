package io.github.lazydroidhost.companion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.lazydroidhost.companion.BuildConfig
import io.github.lazydroidhost.companion.CompanionApp
import io.github.lazydroidhost.companion.api.Status
import io.github.lazydroidhost.design.LookRow
import io.github.lazydroidhost.design.Muted
import io.github.lazydroidhost.design.Section
import io.github.lazydroidhost.design.SwitchRow
import io.github.lazydroidhost.design.Symbol
import io.github.lazydroidhost.design.Working
import io.github.lazydroidhost.design.Wrong
import io.github.lazydroidhost.design.many
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The settings of LazyDroidHost on the phone in use. */
@Composable
internal fun SettingsScreen(status: Status, remote: Remote) {
    val settings = status.settings
    val phone = remote.phone.title
    val free = !remote.busy
    fun set(name: String, on: Boolean) = remote.change { changeSettings(buildJsonObject { put(name, on) }) }

    AppCard(status, remote)
    Section("General", Symbol.SETTINGS) {
        settings.startWithPhone?.let {
            SwitchRow("Start with the phone", "After a restart, the websites come back by themselves, unless somebody stopped them.", it, Symbol.POWER, free) { on -> set("startWithPhone", on) }
        }
        SwitchRow("Statistics", "Counts visits and what LazyDroidHost needs, without storing who visited.", settings.statistics, Symbol.STATISTICS, free) { on -> set("statistics", on) }
    }
    Section("Domain", Symbol.CLOUD) {
        SwitchRow(
            "Your own domain", if (settings.hasTunnelToken) "Puts the websites on the internet through your Cloudflare Tunnel." else "It needs a token, which you can enter on the phone, on its admin page, or with ldh.",
            settings.ownDomain, Symbol.WEBSITE, free && (settings.hasTunnelToken || settings.ownDomain),
        ) { on ->
            if (on) set("ownDomain", true)
            else remote.ask("Switch off your own domain on $phone?", "Nobody can reach its websites through your domain any more.", "Switch off") { set("ownDomain", false) }
        }
        if (settings.ownDomain) Muted("Now: ${status.domain.state}")
        status.domain.problem?.let { Wrong(it) }
    }
    if (settings.appLogDays != null && settings.siteLogDays != null) Section("Logs", Symbol.LOG) {
        Text("Keep the log of LazyDroidHost for", style = MaterialTheme.typography.titleMedium)
        Days(settings.appLogDays, listOf(7, 30, 90), free) { remote.change { changeSettings(buildJsonObject { put("appLogDays", it) }) } }
        Text("Keep the logs of the websites for", style = MaterialTheme.typography.titleMedium)
        Days(settings.siteLogDays, listOf(0, 1, 7, 30, 90), free) { remote.change { changeSettings(buildJsonObject { put("siteLogDays", it) }) } }
    }
    Muted("More is on the phone itself, on its admin page, and in ldh.")
}

/** What belongs to this app, and not to a phone. */
@Composable
internal fun OwnSettings(app: CompanionApp) {
    val look by app.look.look.collectAsStateWithLifecycle()
    Section("This app", Symbol.SCREEN, BuildConfig.VERSION_NAME) { LookRow(look, app.look::choose) }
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

@Composable
private fun Days(chosen: Int, choices: List<Int>, enabled: Boolean, choose: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // On the admin page or with ldh, it can be any number.
        for (one in (choices + chosen).distinct().sorted()) {
            FilterChip(one == chosen, { if (one != chosen) choose(one) }, { Text(if (one == 0) "Off" else many(one.toLong(), "day")) }, enabled = enabled)
        }
    }
}
