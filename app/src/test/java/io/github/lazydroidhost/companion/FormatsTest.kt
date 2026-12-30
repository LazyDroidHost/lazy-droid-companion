package io.github.lazydroidhost.companion

import io.github.lazydroidhost.companion.api.Certificate
import io.github.lazydroidhost.companion.api.LoggedRequest
import io.github.lazydroidhost.companion.ui.ago
import io.github.lazydroidhost.companion.ui.dayName
import io.github.lazydroidhost.companion.ui.details
import io.github.lazydroidhost.companion.ui.port
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatsTest {
    @Test fun times() {
        val minute = 60_000L
        assertEquals(
            listOf("just now", "just now", "1 minute ago", "59 minutes ago", "1 hour ago", "47 hours ago", "2 days ago"),
            listOf(-5 * minute, 59_999, minute, 59 * minute, 60 * minute, 48 * 60 * minute - 1, 48 * 60 * minute).map(::ago),
        )
        val today = LocalDate.of(2026, 12, 29)
        assertEquals(listOf("Today", "Yesterday", "Sunday, Dec 27"), (0L..2L).map { dayName(today.minusDays(it), today) })
    }

    @Test fun certificates() {
        val one = Certificate(names = listOf("192.168.1.50", "phone.example.com"), expiresAt = 1_798_588_800_000, fingerprint = "AB:CD")
        assertEquals("Valid for 192.168.1.50, phone.example.com, until Dec 30, 2026. SHA-256 fingerprint: AB:CD", details(one, 0, ZoneOffset.UTC))
        assertEquals("Valid for no address, expired Dec 30, 2026. SHA-256 fingerprint: AB:CD", details(one.copy(names = emptyList()), Long.MAX_VALUE, ZoneOffset.UTC))
        assertNull(details(one.copy(fingerprint = null), 0))
    }

    @Test fun aPortIsSentAsANumber() {
        assertEquals(listOf("8095", "\"80a\""), listOf("8095", "80a").map { port(it).toString() })
    }

    @Test fun requests() {
        assertEquals("GET, 1.2 kB, 3 ms, Philippines, bot", details(LoggedRequest("GET", "/a", 404, 1_200, 3.2, "PH", true)))
        // Country codes come from outside.
        assertEquals("GET, 0 B, T1", details(LoggedRequest("GET", country = "T1")))
        assertEquals("GET, 0 B, ???", details(LoggedRequest("GET", country = "???")))
    }
}
