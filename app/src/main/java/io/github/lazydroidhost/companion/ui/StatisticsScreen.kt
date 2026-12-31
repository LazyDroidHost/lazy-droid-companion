package io.github.lazydroidhost.companion.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.lazydroidhost.companion.api.Counted
import io.github.lazydroidhost.companion.api.Numbers
import io.github.lazydroidhost.companion.api.Site
import io.github.lazydroidhost.companion.api.Statistics
import io.github.lazydroidhost.companion.api.Status
import io.github.lazydroidhost.companion.api.Usage
import io.github.lazydroidhost.design.AnswersCard
import io.github.lazydroidhost.design.LoadCard
import io.github.lazydroidhost.design.Muted
import io.github.lazydroidhost.design.NumberRow
import io.github.lazydroidhost.design.Range
import io.github.lazydroidhost.design.RangeChoice
import io.github.lazydroidhost.design.Section
import io.github.lazydroidhost.design.Share
import io.github.lazydroidhost.design.SharesCard
import io.github.lazydroidhost.design.SitesCard
import io.github.lazydroidhost.design.Stats
import io.github.lazydroidhost.design.Symbol
import io.github.lazydroidhost.design.SymbolButton
import io.github.lazydroidhost.design.TrafficCard
import io.github.lazydroidhost.design.Usage as ShownUsage
import io.github.lazydroidhost.design.UsageCard
import io.github.lazydroidhost.design.VisitorCards
import io.github.lazydroidhost.design.Working
import io.github.lazydroidhost.design.bytes
import io.github.lazydroidhost.design.millis
import io.github.lazydroidhost.design.percent
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** What visitors did, on all websites of the phone in use, or on one [site]. [open] leads to one of them. */
@Composable
internal fun StatisticsOf(remote: Remote, status: Status, site: Site?, open: (String) -> Unit) {
    var range by rememberSaveable { mutableStateOf(Range.DAY) }
    RangeChoice(range) { range = it }
    if (!status.settings.statistics) Section("Statistics are off", Symbol.STATISTICS) {
        Muted("Nothing new is counted on ${remote.phone.title}. The numbers from before are still there.")
        SymbolButton("Switch on", Symbol.START, enabled = !remote.busy) { remote.change { changeSettings(buildJsonObject { put("statistics", true) }) } }
    }
    val answer = rememberAnswer(remote, site?.id, range, every = REFRESH_MS, enabled = !remote.paused) { remote.client.statistics(site?.id, range.id) }
    if (answer == null) {
        if (remote.problem == null) Working("Adding up\u2026", null) else Muted("The numbers are kept on the phone. They show up here once it answers.")
        return
    }
    val stats = answer.shown(status.sites)
    TrafficCard(stats, range)
    if (site == null && stats.sites.size > 1) SitesCard(stats.sites, open)
    AnswersCard(stats)
    VisitorCards(stats, one = site != null)
    val usage = status.usage
    if (site == null) {
        usage?.shown(status)?.let {
            UsageCard(it)
            SharesCard(it.shares)
        }
        LoadCard(stats.load, range)
    } else {
        usage?.parts?.firstOrNull { it.kind == "site" && it.site == site.id }?.let { part ->
            Section("What it needs", Symbol.PROCESSOR) {
                NumberRow("Processor", percent(part.cpuPercent ?: 0.0), "Right now. In the time above: ${millis(answer.total.cpuMs.toDouble())} in total")
                part.memoryBytes?.let { NumberRow("Memory", bytes(it), "For its temporary address and program") }
                NumberRow("Storage", bytes(part.diskBytes ?: 0), "All versions on the phone")
            }
        }
    }
    Column { Muted("Counted on the phone, while its server runs. No addresses of visitors are stored.") }
}

internal fun Statistics.shown(all: List<Site>) = Stats(
    total.shown(), series.map { io.github.lazydroidhost.design.Point(it.time, it.requests, it.visitors, it.views, it.bytes) },
    pages.shown(), missing.shown(), referrers.shown(), countries.shown(), statuses.shown(),
    // Its place in the list decides about its color. One that isn't in the list has none.
    sites.map { one -> io.github.lazydroidhost.design.SiteNumbers(one.id, one.name, all.placeOf(one.id), one.total.shown()) },
    load.map { io.github.lazydroidhost.design.Load(it.time, it.cpuPercent, it.memoryBytes, it.diskBytes) },
)

private fun List<Site>.placeOf(id: String?) = indexOfFirst { it.id == id }.let { if (it < 0) Int.MAX_VALUE else it }

private fun Numbers.shown() = io.github.lazydroidhost.design.Numbers(requests, visitors, views, bytes, bots, errors, medianMs, slowMs)

private fun List<Counted>.shown() = map { io.github.lazydroidhost.design.Counted(it.name, it.count) }

internal fun Usage.shown(status: Status) = ShownUsage(
    cpuPercent, memoryBytes, diskBytes, cores, phoneMemoryBytes, phoneFreeMemoryBytes, phoneDiskBytes, phoneFreeDiskBytes,
    parts.map { part ->
        val name = when (part.kind) {
            "site" -> status.sites.firstOrNull { it.id == part.site }?.name ?: "Website"
            "domain" -> "Tunnel of your own domain"
            "admin" -> "Admin page"
            else -> "Shared by all"
        }
        Share(name, if (part.kind == "site") status.sites.placeOf(part.site) else null, part.cpuPercent, part.memoryBytes, part.diskBytes)
    },
)

private const val REFRESH_MS = 30_000L
