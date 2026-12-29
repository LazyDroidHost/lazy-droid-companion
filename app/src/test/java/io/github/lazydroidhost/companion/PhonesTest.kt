package io.github.lazydroidhost.companion

import io.github.lazydroidhost.companion.data.Address
import io.github.lazydroidhost.companion.data.Phone
import io.github.lazydroidhost.companion.data.Phones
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
        for (name in listOf("", "a b", "-a", "http://a", "a:1")) assertNotNull(name, phones.problem(phone("y", name)))
    }

    @Test fun keysStayOutOfTexts() {
        val text = Phones().with(attic).toString()
        assertFalse(text, "secret" in text)
        assertTrue(Phones.canBeSent("ldh-7k3m"))
        for (key in listOf("", "a b", "a\nb", "\u2026")) assertFalse(key, Phones.canBeSent(key))
    }
}
