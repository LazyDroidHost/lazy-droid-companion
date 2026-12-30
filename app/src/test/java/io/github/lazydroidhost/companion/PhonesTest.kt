package io.github.lazydroidhost.companion

import io.github.lazydroidhost.companion.data.Address
import io.github.lazydroidhost.companion.data.Phone
import io.github.lazydroidhost.companion.data.Phones
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhonesTest {
    private fun phone(id: String, name: String? = id, address: String = "http://$id.lan:8089") = Phone(id, name, address, "secret-key", "i", "access-secret")
    private val attic = phone("attic")
    private val office = phone("office")
    private val cellar = phone("cellar")

    /** The same examples as in `main_test.go` of ldh. */
    @Test fun addresses() {
        mapOf(
            "192.168.1.50:8089" to "http://192.168.1.50:8089", "localhost:8089" to "http://localhost:8089", "[::1]:8089" to "http://[::1]:8089",
            "admin.example.com" to "https://admin.example.com", "https://admin.example.com/x?y#z" to "https://admin.example.com",
            "http://phone.lan:8089/" to "http://phone.lan:8089", " 192.168.1.50:8089/some/page " to "http://192.168.1.50:8089",
            "https://me:pw@admin.example.com" to "https://admin.example.com",
            "192.168.1.50:8489" to "https://192.168.1.50:8489", "192.168.1.50:8443/x" to "https://192.168.1.50:8443", "[::1]:10443" to "https://[::1]:10443",
            "192.168.1.50:443" to "https://192.168.1.50", "192.168.1.50:4430" to "http://192.168.1.50:4430", "http://192.168.1.50:8489" to "http://192.168.1.50:8489",
        ).forEach { (typed, want) -> assertEquals(typed, want, Address.parse(typed)) }
        for (typed in listOf("", " ", "ftp://x", "http://", "::", "a b")) assertNull(typed, Address.parse(typed))
    }

    @Test fun saysWhenOthersCanRead() {
        assertTrue(Address.isOpen("http://192.168.1.50:8089"))
        for (address in listOf("https://admin.example.com", "http://localhost:8089", "http://127.0.0.1:8089", "http://[::1]:8089")) {
            assertFalse(address, Address.isOpen(address))
        }
    }

    @Test fun aNewPhoneIsInUse() {
        val phones = Phones().with(attic).with(office)
        assertEquals(office, phones.inUse)
        val renamed = phones.with(attic.copy(name = "loft"))
        assertEquals(listOf("loft", "office"), renamed.all.map { it.title })
        assertEquals(office, renamed.inUse)
        assertEquals(attic, phones.using("attic").inUse)
        assertEquals(phones, phones.using("nobody"))
    }

    @Test fun neverGuessesTheNextPhone() {
        val three = Phones().with(attic).with(office).with(cellar)
        assertNull(three.without("cellar").inUse)
        assertEquals(cellar, three.without("attic").inUse)
        assertEquals(attic, Phones().with(attic).with(office).without("office").inUse)
        assertNull(Phones().with(attic).without("attic").inUse)
    }

    @Test fun namesAndAddressesAreOnlyThereOnce() {
        val phones = Phones().with(attic).with(phone("x", null, "https://admin.example.com"))
        assertEquals("admin.example.com", phones.inUse?.title)
        assertNull(phones.problem(office))
        assertNull(phones.problem(attic.copy(key = "new")))
        assertNull(phones.problem(phone("y", "Büro-2.a_b")))
        assertNotNull(phones.problem(phone("y", "ATTIC")))
        assertNotNull(phones.problem(phone("y", "Admin.example.com")))
        assertNotNull(phones.problem(phone("y", "y", attic.address)))
    }

    @Test fun namesAreFreeForm() {
        val phones = Phones().with(phone("x", "A8+ (local)"))
        val robot = "\uD83E\uDD16"
        for (name in listOf("a b", "A8 (spare)", "Büro: 2. Stock", "Lola's phone #1", "$robot attic", robot.repeat(40), "a:b", "note: 8089", "x".repeat(40))) {
            assertNull(name, phones.problem(phone("y", name)))
        }
        assertEquals("Another phone is already called a8+ (LOCAL).", phones.problem(phone("y", "a8+ (LOCAL)")))
        mapOf(
            "A name can't be empty." to listOf("", " "),
            "A name has at most 40 characters." to listOf("x".repeat(41), robot.repeat(41)),
            "A name can't have line breaks or invisible characters." to listOf("a\nb", "a\tb", "a\u0000", "a\u0085b", "\u202Eabc", "a\u202A", "a\u2066b", "a\u2069"),
            "A name can't start with a hyphen." to listOf("-a", "--phone"),
            "This looks like an address. Choose another name." to listOf("http://a", "my x://y", "a:1", "192.168.1.50:8089"),
        ).forEach { (problem, names) -> for (name in names) assertEquals(name, problem, phones.problem(phone("y", name))) }
    }

    /** What an older version of this app has saved. */
    @Test fun readsPhonesWithoutACertificate() {
        val old = """{"all":[{"id":"1","name":"attic","address":"http://192.168.1.50:8089","key":"k"}],"inUseId":"1"}"""
        assertNull(Json.decodeFromString<Phones>(old).inUse!!.certificate)
        val pinned = Phones().with(attic.copy(certificate = "AB:CD"))
        assertEquals(pinned, Json.decodeFromString<Phones>(Json.encodeToString(pinned)))
    }

    @Test fun keysStayOutOfTexts() {
        val text = Phones().with(attic).toString()
        assertFalse(text, "secret" in text)
        assertTrue(Phones.canBeSent("ldh-7k3m"))
        for (key in listOf("", "a b", "a\nb", "\u2026")) assertFalse(key, Phones.canBeSent(key))
    }
}
