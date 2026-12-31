package io.github.lazydroidhost.companion

import io.github.lazydroidhost.companion.data.NetworkGate
import io.github.lazydroidhost.companion.data.Phone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkGateTest {
    private fun phone(id: String, address: String = "http://$id.lan:8089") = Phone(id, id, address, "secret-key")
    private val attic = phone("attic")
    private val office = phone("office")
    private val home = 101L
    private val cafe = 202L
    private val gate = NetworkGate()

    @Test fun nobodyReadsAlongWithHttpsOrOnThisDevice() {
        for (address in listOf("https://admin.example.com", "http://127.0.0.1:8089", "http://localhost:8089", "http://[::1]:8089")) {
            for (network in listOf(home, null)) assertTrue("$address on $network", gate.allowed(phone("x", address), network))
        }
    }

    @Test fun waitsAfterAStart() {
        assertFalse(gate.allowed(attic, home))
        gate.approve(attic, home)
        assertTrue(gate.allowed(attic, home))
        assertFalse("Another start", NetworkGate().allowed(attic, home))
    }

    @Test fun aYesIsForOnePhone() {
        gate.approve(attic, home)
        assertTrue(gate.allowed(attic, home))
        assertFalse(gate.allowed(office, home))
        gate.approve(office, home)
        assertTrue(gate.allowed(attic, home))
        assertTrue(gate.allowed(office, home))
    }

    @Test fun waitsOnAnotherNetwork() {
        gate.approve(attic, home)
        assertFalse(gate.allowed(attic, cafe))
        assertFalse(gate.allowed(attic, null))
        gate.approve(attic, cafe)
        assertTrue(gate.allowed(attic, cafe))
        assertFalse("Only the last network counts", gate.allowed(attic, home))
    }

    @Test fun waitsAtAnotherAddress() {
        gate.approve(attic, home)
        assertFalse(gate.allowed(attic.copy(address = "http://192.168.1.50:8089"), home))
        assertTrue("A new name changes nothing", gate.allowed(attic.copy(name = "loft"), home))
    }

    @Test fun forgets() {
        gate.approve(attic, home)
        gate.approve(office, home)
        gate.forget(attic.id)
        assertFalse(gate.allowed(attic, home))
        assertTrue(gate.allowed(office, home))
    }

    @Test fun keepsOnlyWhatNeedsAYes() {
        gate.approve(attic, null)
        gate.approve(phone("x", "https://admin.example.com"), home)
        assertEquals(emptyMap<String, NetworkGate.Approved>(), gate.approvals.value)
        gate.approve(attic, home)
        assertEquals(mapOf(attic.id to NetworkGate.Approved(attic.address, home)), gate.approvals.value)
    }
}
