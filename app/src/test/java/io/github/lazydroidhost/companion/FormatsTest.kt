package io.github.lazydroidhost.companion

import io.github.lazydroidhost.companion.api.LoggedRequest
import io.github.lazydroidhost.companion.ui.ago
import io.github.lazydroidhost.companion.ui.bytes
import io.github.lazydroidhost.companion.ui.count
import io.github.lazydroidhost.companion.ui.dayName
import io.github.lazydroidhost.companion.ui.details
import io.github.lazydroidhost.companion.ui.many
import io.github.lazydroidhost.companion.ui.percent
import io.github.lazydroidhost.companion.ui.port
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatsTest {
    @Test fun numbers() {
        assertEquals(listOf("1,284", "12.9K", "3M"), listOf(1_284L, 12_900L, 3_000_000L).map(::count))
        assertEquals(listOf("850 B", "12 kB", "3.4 MB"), listOf(850L, 12_000L, 3_400_000L).map(::bytes))
        assertEquals(listOf("0%", "<0.1%", "2.6%", "30%"), listOf(0.0, 0.01, 2.6, 29.9).map(::percent))
        assertEquals("1 visitor", many(1, "visitor"))
    }

    @Test fun times() {
        val minute = 60_000L
        assertEquals(
            listOf("just now", "just now", "1 minute ago", "59 minutes ago", "1 hour ago", "47 hours ago", "2 days ago"),
            listOf(-5 * minute, 59_999, minute, 59 * minute, 60 * minute, 48 * 60 * minute - 1, 48 * 60 * minute).map(::ago),
        )
        val today = LocalDate.of(2026, 12, 29)
        assertEquals(listOf("Today", "Yesterday", "Sunday, Dec 27"), (0L..2L).map { dayName(today.minusDays(it), today) })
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
