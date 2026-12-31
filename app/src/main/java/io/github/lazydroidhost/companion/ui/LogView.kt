package io.github.lazydroidhost.companion.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.lazydroidhost.companion.api.LogEntry
import io.github.lazydroidhost.companion.api.LogPage
import io.github.lazydroidhost.companion.api.LogQuery
import io.github.lazydroidhost.companion.api.PhoneException
import io.github.lazydroidhost.companion.api.Site
import io.github.lazydroidhost.design.Muted
import io.github.lazydroidhost.design.Wrong
import io.github.lazydroidhost.design.many
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Filter(val title: String, val errors: Boolean, val bots: Boolean) {
    ALL("Everything", false, true), ERRORS("Only errors", true, true), PEOPLE("Without bots", false, false),

    /** Another log, but nobody needs to know that. */
    PRINTED("Printed by the program", false, true)
}

/** The log of one website, or that of LazyDroidHost if [site] is null, from the newest entry to the oldest. It goes back [days]. */
@Composable
internal fun LogView(remote: Remote, site: Site?, days: Int?, scroll: ScrollState, edit: () -> Unit, program: Boolean = false) {
    if (remote.paused) return PausedCard(remote, edit)
    val id = site?.id
    if (site != null && days == 0) return Muted("Logs of the websites are off. Switch them on in the settings of LazyDroidHost.")
    val scope = rememberCoroutineScope()
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    // Counts how often somebody deleted it: then everything is read again.
    var round by remember { mutableIntStateOf(0) }
    var page by remember(remote, id, filter, round) { mutableStateOf<LogPage?>(null) }
    var problem by remember(remote, id, filter, round) { mutableStateOf<String?>(null) }

    suspend fun read(before: Long? = null, after: Long? = null) =
        remote.client.log(LogQuery(id, filter == Filter.PRINTED, filter.errors, filter.bots, before, after))

    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, remote, id, filter, round) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val shown = page
                // New entries on top would push away what somebody reads further down.
                if (shown == null || scroll.value == 0) try {
                    val fresh = read(after = shown?.entries?.firstOrNull()?.n)
                    // The user may have asked for older ones in the meantime.
                    val now = page
                    page = when {
                        // More new ones than fit: start over, or there would be a hole.
                        now == null || now.entries.isEmpty() || fresh.more -> fresh
                        else -> LogPage(fresh.entries + now.entries, now.more)
                    }
                    problem = null
                } catch (e: PhoneException) {
                    problem = e.message
                }
                delay(REFRESH_MS)
            }
        }
    }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (one in Filter.entries) {
            if ((site == null && one == Filter.PEOPLE) || (!program && one == Filter.PRINTED)) continue
            FilterChip(one == filter, { filter = one }, { Text(one.title) })
        }
    }
    problem?.let { Wrong(it) }
    val shown = page ?: return if (problem == null) Muted("Reading\u2026") else Unit
    if (shown.entries.isEmpty()) Muted(if (filter == Filter.ALL) "Nothing yet." else "Nothing like that.")
    val today = LocalDate.now()
    for ((day, entries) in shown.entries.groupBy { dayOf(it.time) }) key(day) {
        Text(dayName(day, today), style = MaterialTheme.typography.titleMedium)
        Card(Modifier.fillMaxWidth(), RoundedCornerShape(20.dp)) {
            SelectionContainer {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    entries.forEachIndexed { index, entry ->
                        key(entry.n) {
                            if (index > 0) HorizontalDivider()
                            Entry(entry)
                        }
                    }
                }
            }
        }
    }
    if (shown.more) {
        var asking by remember { mutableStateOf(false) }
        OutlinedButton(
            enabled = !asking,
            onClick = {
                asking = true
                scope.launch {
                    try {
                        val older = read(before = shown.entries.last().n)
                        // Only if the list still ends where it did. It may have started over in the meantime.
                        page = page?.let { if (it.entries.lastOrNull()?.n == shown.entries.last().n) LogPage(it.entries + older.entries, older.more) else it }
                    } catch (e: PhoneException) {
                        problem = e.message
                    } finally {
                        asking = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Show older") }
    }
    if (shown.entries.isNotEmpty()) {
        val printed = filter == Filter.PRINTED
        val what = when {
            printed -> "what the program of ${site?.name} has printed"
            site == null -> "the log of LazyDroidHost"
            else -> "the log of ${site.name}"
        }
        TextButton(enabled = !remote.busy, onClick = {
            remote.ask("Delete $what on ${remote.phone.title}?", "All of it, not only what is shown here. New entries still go into it.", "Delete") {
                remote.change({ clearLog(id, printed) }) { round++ }
            }
        }) { Text("Delete $what", color = if (remote.busy) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error) }
    }
    if (days != null) Muted("Kept for ${many(days.toLong(), "day")}. Times are in the time zone of this device.")
}

@Composable
private fun Entry(entry: LogEntry) {
    val request = entry.request
    val color = if (entry.error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Column(Modifier.padding(vertical = 10.dp)) {
        Text(if (request == null) entry.text else "${request.status}  ${request.path}", style = MaterialTheme.typography.bodyMedium, color = color)
        Muted(listOfNotNull(clock(entry.time), request?.let(::details)).joinToString(", "))
    }
}

private const val REFRESH_MS = 3_000L
