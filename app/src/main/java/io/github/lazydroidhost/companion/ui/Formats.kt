package io.github.lazydroidhost.companion.ui

import io.github.lazydroidhost.companion.api.LoggedRequest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

// Numbers and times as people read them, as in LazyDroidHost. The app is in English, so none of this follows the device's language.

/** 1,284 or 12.9K. */
internal fun count(value: Long): String = when {
    value < 10_000 -> "%,d".format(Locale.US, value)
    value < 1_000_000 -> short(value / 1e3) + "K"
    else -> short(value / 1e6) + "M"
}

/** 850 B, 12 kB, 3.4 MB. In steps of 1000, as Android counts. */
internal fun bytes(value: Long): String = when {
    value < 1_000 -> "$value B"
    value < 1_000_000 -> short(value / 1e3) + " kB"
    value < 1_000_000_000 -> short(value / 1e6) + " MB"
    else -> short(value / 1e9) + " GB"
}

internal fun percent(value: Double): String = when {
    value <= 0 -> "0%"
    value < 0.1 -> "<0.1%"
    value < 10 -> short(value) + "%"
    else -> "${value.roundToLong()}%"
}

internal fun millis(value: Double): String = when {
    value < 1 -> "<1 ms"
    value < 1_000 -> "${value.roundToLong()} ms"
    else -> "%.1f s".format(Locale.US, value / 1_000)
}

/** One decimal, unless there are enough digits without it. */
private fun short(value: Double) = if (value < 99.95) "%.1f".format(Locale.US, value).removeSuffix(".0") else "${value.roundToLong()}"

/** "1 visitor", "1,284 visitors" */
internal fun many(value: Long, one: String) = "${count(value)} $one" + if (value == 1L) "" else "s"

/** "5 minutes", from milliseconds. */
internal fun duration(ms: Long): String {
    val minutes = ms / 60_000
    return when {
        minutes < 1 -> "less than a minute"
        minutes < 60 -> many(minutes, "minute")
        minutes < 48 * 60 -> many(minutes / 60, "hour")
        else -> many(minutes / (24 * 60), "day")
    }
}

/** "just now", "5 minutes ago". Clocks can differ a little, so the future counts as now. */
internal fun ago(ms: Long): String = if (ms < 60_000) "just now" else duration(ms) + " ago"

internal fun dayOf(time: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()

internal fun dayName(day: LocalDate, today: LocalDate): String = when (day) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.ENGLISH).format(day)
}

internal fun clock(time: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ENGLISH).format(Instant.ofEpochMilli(time).atZone(zone))

/** The code comes from outside. One that isn't a country stays as it is. */
internal fun countryName(code: String): String =
    runCatching { Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.ENGLISH) }.getOrNull().orEmpty().ifEmpty { code }

/** Everything about a request but its path and status. */
internal fun details(request: LoggedRequest): String = listOfNotNull(
    request.method, bytes(request.bytes), request.ms?.let(::millis), request.country?.let(::countryName), "bot".takeIf { request.bot },
).joinToString(", ")
