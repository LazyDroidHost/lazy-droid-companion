package io.github.lazydroidhost.companion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.lazydroidhost.companion.api.Problem
import io.github.lazydroidhost.companion.api.Site
import io.github.lazydroidhost.companion.api.Status
import io.github.lazydroidhost.companion.data.Phone
import io.github.lazydroidhost.design.Muted
import io.github.lazydroidhost.design.NumberStyle
import io.github.lazydroidhost.design.Panel
import io.github.lazydroidhost.design.PhoneGauges
import io.github.lazydroidhost.design.Range
import io.github.lazydroidhost.design.Section
import io.github.lazydroidhost.design.SiteTile
import io.github.lazydroidhost.design.Spark
import io.github.lazydroidhost.design.StateMark
import io.github.lazydroidhost.design.Symbol
import io.github.lazydroidhost.design.SymbolButton
import io.github.lazydroidhost.design.WholeWidth
import io.github.lazydroidhost.design.Working
import io.github.lazydroidhost.design.Wrong
import io.github.lazydroidhost.design.count
import io.github.lazydroidhost.design.inRows
import io.github.lazydroidhost.design.palette
import io.github.lazydroidhost.design.siteColor

/** The phone, and all its websites. */
@Composable
internal fun WebsitesScreen(status: Status, remote: Remote, open: (String) -> Unit, add: () -> Unit) {
    WholeWidth {
        PhoneCard(status, remote.problem != null)
        if (status.sites.isEmpty()) Muted("No websites yet on ${remote.phone.title}.")
    }
    val curves = rememberAnswer(remote, status.sites.map { it.id }, every = CURVES_MS, enabled = !remote.paused) {
        if (!status.settings.statistics) emptyMap()
        else status.sites.filter { it.repo != null }.associate { site -> site.id to remote.client.statistics(site.id, Range.DAY.id).series.map { it.visitors } }
    }
    status.sites.forEachIndexed { place, site ->
        key(site.id) { Box(Modifier.inRows()) { SiteSummary(site, place, status, remote, curves?.get(site.id)) { open(site.id) } } }
    }
    WholeWidth {
        if (remote.problem == null) SymbolButton("Add a website", Symbol.ADD, Modifier.widthIn(max = 480.dp).fillMaxWidth(), onClick = add)
        ProblemsCard(status)
    }
}

@Composable
private fun PhoneCard(status: Status, old: Boolean) {
    val hardware = status.phone
    Section(hardware.model.ifEmpty { "Phone" }, Symbol.PHONE, "Android ${hardware.android}") {
        val battery = (hardware.batteryCelsius?.let { "${Math.round(it)} \u00B0C" } ?: "Battery") + if (hardware.charging == true) ", charging" else ""
        status.usage?.let { PhoneGauges(it.shown(status), old, hardware.batteryPercent?.toDouble(), battery) }
        status.app.update.available?.let { Text("$it of LazyDroidHost is ready, see Settings.") }
        status.app.update.problem?.let { Wrong(it) }
        if (status.runnerUpdates?.outdated?.isNotEmpty() == true) Text("Runners need an update, see Settings.")
        status.domain.problem?.let { Wrong("Your own domain: $it") }
    }
}

/** One website: what it serves, where, and whether something needs a look. [curve] is how many visitors came, hour by hour. */
@Composable
private fun SiteSummary(site: Site, place: Int, status: Status, remote: Remote, curve: List<Long>?, open: () -> Unit) = Panel(open) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SiteTile(site.name, place, remote.asleep)
        Column(Modifier.weight(1f)) {
            Text(site.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                site.addresses.firstOrNull()?.url?.substringAfter("://")?.removeSuffix("/") ?: "Port ${site.port}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        when {
            remote.problem != null -> StateMark("Unknown", null)
            status.awake == false -> StateMark("Offline", null)
            site.live == null -> StateMark("Empty", null)
            site.program?.state in STUCK -> StateMark("Not running", Symbol.WARNING, palette.warn)
            site.addresses.any { it.kind != "local" } -> StateMark("Online", Symbol.GOOD)
            else -> StateMark("Running", Symbol.GOOD)
        }
    }
    val recent = site.last24h
    if (status.settings.statistics && recent != null && site.repo != null) Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column {
            Text(count(recent.visitors), style = NumberStyle)
            Muted(if (recent.visitors == 1L) "visitor in 24 hours" else "visitors in 24 hours")
        }
        Spark(curve.orEmpty(), if (remote.asleep) palette.asleep else siteColor(place), Modifier.weight(1f))
    }
    Activity(site)
}

/** What the phone is doing with it right now, and what needs a look. */
@Composable
internal fun Activity(site: Site) {
    if (site.activity != "idle") Working(site.activity.replaceFirstChar(Char::uppercase) + "\u2026", site.percent)
    site.available?.let { Text("$it is ready to install.") }
    // The phone usually says the same among its problems.
    if (site.problems.isEmpty()) when (site.program?.state) {
        "needs-runner" -> Wrong("Its program needs a Runner, which somebody has to install on the phone.")
        "needs-settings" -> Wrong("It needs a few settings. Fill them in on the phone, on its admin page, or with ldh.")
    }
    if (site.program?.state == "starting") Muted("Its program is starting.")
    site.problems.forEach { Wrong(it) }
    site.warning?.let { Wrong(it) }
}

/** What went wrong while nobody was looking. */
@Composable
private fun ProblemsCard(status: Status) {
    if (status.problems.isEmpty()) return
    var all by rememberSaveable { mutableStateOf(false) }
    Section(if (all) "Last problems" else "Last problem", Symbol.WARNING, tint = palette.warn) {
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

/** Until somebody or the phone does something, visitors get no answer from the program. */
private val STUCK = setOf("needs-runner", "needs-settings", "resting")

private const val CURVES_MS = 60_000L
