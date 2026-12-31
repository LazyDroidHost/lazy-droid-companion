package io.github.lazydroidhost.companion

import io.github.lazydroidhost.companion.ui.AddressChange
import io.github.lazydroidhost.companion.ui.addressChangeWarning
import org.junit.Assert.assertEquals
import org.junit.Test

class ConnectGuardTest {
    private fun reused(saved: String?, new: String) = addressChangeWarning(saved, new, reusingSecrets = true)
    private fun typed(saved: String?, new: String) = addressChangeWarning(saved, new, reusingSecrets = false)

    @Test fun aNewPhoneHasNothingToReuse() {
        assertEquals(AddressChange.NONE, reused(null, "http://192.168.1.50:8089"))
        assertEquals(AddressChange.NONE, typed(null, "https://admin.example.com"))
    }

    @Test fun theSameHostIsFine() {
        assertEquals(AddressChange.NONE, reused("http://192.168.1.50:8089", "http://192.168.1.50:8089"))
        assertEquals(AddressChange.NONE, reused("http://192.168.1.50:8089", "http://192.168.1.50:9000"))
        assertEquals(AddressChange.NONE, reused("https://192.168.1.50:8489", "https://192.168.1.50:8443"))
        assertEquals(AddressChange.NONE, reused("https://admin.example.com", "https://Admin.Example.com"))
    }

    @Test fun anUpgradeToHttpsIsFine() {
        assertEquals(AddressChange.NONE, reused("http://192.168.1.50:8089", "https://192.168.1.50:8489"))
    }

    @Test fun asksBeforeSavedSecretsGoToAnotherHost() {
        assertEquals(AddressChange.HOST_CHANGED, reused("http://192.168.1.50:8089", "http://192.168.1.51:8089"))
        assertEquals(AddressChange.HOST_CHANGED, reused("https://admin.example.com", "https://admin.example.org"))
        // https doesn't make another host the same phone.
        assertEquals(AddressChange.HOST_CHANGED, reused("http://192.168.1.50:8089", "https://admin.example.com"))
    }

    @Test fun anotherHostIsFineWithNewSecrets() {
        assertEquals(AddressChange.NONE, typed("http://192.168.1.50:8089", "http://192.168.1.51:8089"))
    }

    @Test fun asksBeforeSavedSecretsGoWithoutEncryption() {
        assertEquals(AddressChange.DOWNGRADED_TO_HTTP, reused("https://192.168.1.50:8489", "http://192.168.1.50:8089"))
        // The worse of the two, if the host changed as well.
        assertEquals(AddressChange.DOWNGRADED_TO_HTTP, reused("https://192.168.1.50:8489", "http://192.168.1.51:8089"))
    }

    @Test fun noEncryptionIsFineWithNewSecrets() {
        assertEquals(AddressChange.NONE, typed("https://192.168.1.50:8489", "http://192.168.1.50:8089"))
    }
}
