package io.github.lazydroidhost.companion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.lazydroidhost.companion.api.Problem
import io.github.lazydroidhost.companion.api.Site
import io.github.lazydroidhost.companion.api.Status
import io.github.lazydroidhost.companion.data.Phone

/** The phone, and all its websites. */
@Composable
internal fun WebsitesScreen(status: Status, phone: Phone, open: (String) -> Unit) {
    PhoneCard(status)
    if (status.sites.isEmpty()) Muted("No websites yet on ${phone.title}.")
    for (site in status.sites) key(site.id) { SiteSummary(site, status.settings.statistics) { open(site.id) } }
    ProblemsCard(status)
}

@Composable
private fun PhoneCard(status: Status) {
    val hardware = status.phone
    Section(hardware.model.ifEmpty { "Phone" }) {
        val battery = hardware.batteryPercent?.let { percent ->
            "battery $percent%" + (if (hardware.charging == true) " and charging" else "") + (hardware.batteryCelsius?.let { ", ${Math.round(it)} °C" } ?: "")
        }
        Muted(listOfNotNull("Android ${hardware.android}", battery).joinToString(", "))
        Muted("LazyDroidHost ${status.app.version}")
        status.app.update.available?.let { Text("$it of LazyDroidHost is ready.") }
        status.app.update.problem?.let { Wrong(it) }
        status.usage?.let { Muted("Processor ${percent(it.cpuPercent)}, memory ${bytes(it.memoryBytes)}, storage ${bytes(it.diskBytes)}") }
        hardware.freeBytes?.let { Muted("${bytes(it)} of storage free") }
        if (status.domain.state.isNotEmpty()) Muted("Your own domain: ${status.domain.state}")
        status.domain.problem?.let { Wrong(it) }
    }
}

/** One website: what it serves, where, and whether something needs a look. */
@Composable
private fun SiteSummary(site: Site, counted: Boolean, open: () -> Unit) {
    Card(onClick = open, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(site.name, style = MaterialTheme.typography.titleLarge)
            Muted((site.live ?: "Welcome page") + ", port ${site.port}" + if (site.localNetwork) ", local network" else "")
            site.addresses.firstOrNull()?.let { Text(it.url, color = MaterialTheme.colorScheme.primary) }
            if (counted) Visits(site)
            Activity(site)
        }
    }
}

@Composable
internal fun Visits(site: Site) {
    val recent = site.last24h ?: return
    if (site.repo != null) Muted("Last 24 hours: ${many(recent.visitors, "visitor")}, ${many(recent.requests, "request")}, ${bytes(recent.bytes)}")
}

/** What the phone is doing with it right now, and what needs a look. */
@Composable
internal fun Activity(site: Site) {
    if (site.activity != "idle") {
        Muted(site.activity.replaceFirstChar(Char::uppercase) + "\u2026")
        val percent = site.percent
        if (percent == null) LinearProgressIndicator(Modifier.fillMaxWidth()) else LinearProgressIndicator({ percent / 100f }, Modifier.fillMaxWidth())
    }
    site.available?.let { Text("$it is ready to install.") }
    when (site.program?.state) {
        "needs-runner" -> Wrong("Its program needs a Runner, which somebody has to install on the phone.")
        "needs-settings" -> Wrong("It needs a few settings. Fill them in on the phone, on its admin page, or with ldh.")
        "starting" -> Muted("Its program is starting.")
    }
    site.problems.forEach { Wrong(it) }
}

/** What went wrong while nobody was looking. */
@Composable
private fun ProblemsCard(status: Status) {
    if (status.problems.isEmpty()) return
    var all by rememberSaveable { mutableStateOf(false) }
    Section(if (all) "Last problems" else "Last problem") {
        for (problem in if (all) status.problems else status.problems.take(1)) Column {
            SelectionContainer { Text(problem.message) }
            Muted(whenAndWhere(problem, status))
        }
        if (status.problems.size > 1) TextButton(onClick = { all = !all }) { Text(if (all) "Show less" else "Show all ${status.problems.size}") }
    }
}

private fun whenAndWhere(problem: Problem, status: Status): String {
    val site = problem.site?.let { id -> status.sites.firstOrNull { it.id == id }?.name }
    return listOfNotNull(site, ago(status.time - problem.since)).joinToString(", ").replaceFirstChar(Char::uppercase) + ". " +
        (problem.until?.let { "Solved after ${duration(it - problem.since)}." } ?: "Not solved yet.")
}
