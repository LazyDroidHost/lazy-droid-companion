package io.github.lazydroidhost.companion

import io.github.lazydroidhost.companion.data.BackupFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupFileTest {
    private val text = """{"app":"LazyDroidHost","format":1,"sites":[{"id":"main","port":8090,"repo":{"owner":"me","name":"blog"},"later":1},
        {"id":"b","port":8091}],"ownDomain":true,"later":{"a":[1]}}"""

    @Test fun saysWhatARestoreWouldDo() {
        val backup = BackupFile.read(text)!!
        assertEquals(listOf("blog (port 8090)", "New website (port 8091)"), backup.sites.map { it.title })
        assertTrue(backup.keeps("main", "Me/Blog"))
        assertFalse(backup.keeps("main", "me/shop"))
        assertFalse(backup.keeps("b", "me/blog"))
    }

    @Test fun leavesTheOwnDomainToThePhone() {
        val sent = BackupFile.read(text)!!.content(ownDomain = false).toString()
        assertTrue(sent, "\"ownDomain\":false" in sent)
        // What only the phone understands has to arrive there.
        assertTrue(sent, "\"later\":{\"a\":[1]}" in sent && "\"later\":1" in sent && "\"format\":1" in sent)
    }

    @Test fun refusesOtherFiles() {
        for (other in listOf("", "hello", "[]", "{}", "null", """{"app":"Other","sites":[]}""", """{"app":"LazyDroidHost"}""", """{"app":"LazyDroidHost","sites":7}""")) {
            assertNull(other, BackupFile.read(other))
        }
    }

    @Test fun namesTheFile() {
        assertEquals("lazydroidhost-backup-A8-local-2026-12-30.json", BackupFile.name("A8+ (local)", "2026-12-30"))
        assertEquals("lazydroidhost-backup-2026-12-30.json", BackupFile.name("../", "2026-12-30"))
    }
}
