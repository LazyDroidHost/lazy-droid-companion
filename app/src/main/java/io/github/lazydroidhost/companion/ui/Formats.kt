package io.github.lazydroidhost.companion.ui

import io.github.lazydroidhost.companion.api.Certificate
import io.github.lazydroidhost.companion.api.LoggedRequest
import io.github.lazydroidhost.design.bytes
import io.github.lazydroidhost.design.countryName
import io.github.lazydroidhost.design.many
import io.github.lazydroidhost.design.millis
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// Times and requests as people read them. Numbers are in the shared design. The app is in English, so none of this follows the device's language.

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

/** "Dec 30, 2026" */
internal fun date(time: Long, zone: ZoneId = ZoneId.systemDefault()): String = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH).format(dayOf(time, zone))

/** What to know about a certificate, or null if the phone can't read it. [now] is the phone's clock. */
internal fun details(certificate: Certificate, now: Long, zone: ZoneId = ZoneId.systemDefault()): String? {
    val fingerprint = certificate.fingerprint ?: return null
    val until = certificate.expiresAt?.let { ", ${if (it < now) "expired" else "until"} ${date(it, zone)}" }.orEmpty()
    return "Valid for ${certificate.names.joinToString(", ").ifEmpty { "no address" }}$until. SHA-256 fingerprint: $fingerprint"
}

/** Everything about a request but its path and status. */
internal fun details(request: LoggedRequest): String = listOfNotNull(
    request.method, bytes(request.bytes), request.ms?.let(::millis), request.country?.let(::countryName), "bot".takeIf { request.bot },
).joinToString(", ")
