package io.github.lazydroidhost.companion

import io.github.lazydroidhost.companion.api.Program
import io.github.lazydroidhost.companion.api.Site
import io.github.lazydroidhost.companion.api.Status
import io.github.lazydroidhost.companion.data.BackupFile
import io.github.lazydroidhost.companion.ui.consequences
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
        assertEquals(listOf("me/blog (port 8090)", "New website (port 8091)"), backup.sites.map { it.title })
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

    @Test fun knowsWebsitesFromGitServers() {
        val backup = BackupFile.read(
            """{"app":"LazyDroidHost","format":2,"sites":[{"id":"a","port":8090,"repo":{"owner":"me","name":"blog","git":{"server":"s1","host":"git.example.com","branch":"ldh"}}}],
                "gitServers":[{"id":"s1","name":"Home","scheme":"ssh","host":"git.example.com","login":"SSH_KEY"}]}""",
        )!!
        assertTrue(backup.keeps("a", "git.example.com/me/blog"))
        assertFalse(backup.keeps("a", "me/blog"))
        assertEquals("git.example.com/me/blog (port 8090)", backup.sites.single().title)
        assertEquals("Home" to "SSH_KEY", backup.gitServers.single().run { name to login })
    }

    /** What the user reads before [sites] are restored on a phone that has [here]. */
    private fun question(sites: String, vararg here: Site) =
        consequences(BackupFile.read("""{"app":"LazyDroidHost","format":2,"sites":[$sites]}""")!!, Status(sites = here.toList()), "attic").split("\n\n")

    private fun site(name: String, port: Int, more: String = "") = """{"id":"$name","port":$port,"repo":{"owner":"me","name":"$name"}$more}"""

    @Test fun showsWholeRepositories() {
        val git = """{"id":"a","port":8090,"repo":{"owner":"me","name":"blog","git":{"host":"git.example.com"}}}"""
        assertEquals(
            listOf(
                "From the backup: git.example.com/me/blog (port 8090), me/shop (port 8091). The phone downloads their newest versions.",
                // The same name, but from somebody else.
                "Removed from attic: you/shop (port 8091), git.example.org/me/wiki (port 8092).",
                "The own domain stays switched off.",
            ),
            question(
                "$git,${site("shop", 8091)}", Site(id = "a", name = "blog", repo = "git.example.com/me/blog", port = 8090),
                Site(id = "shop", name = "shop", repo = "you/shop", port = 8091), Site(id = "wiki", name = "wiki", repo = "git.example.org/me/wiki", port = 8092),
            ),
        )
        val withData = question(site("shop", 8091), Site(id = "x", name = "app", repo = "you/app", port = 8093, program = Program()))
        assertTrue("$withData", "Removed from attic: you/app (port 8093), with all the data that web apps have stored." in withData)
    }

    @Test fun warnsAboutWhatGetsLessSafe() {
        val warnings = question(
            listOf(
                site("a", 1, ""","allowUnsigned":true,"runner":1"""), site("b", 2, ""","allowUnsigned":true,"temporary":true,"runner":2"""),
                site("c", 3, ""","localNetwork":true,"https":false,"runner":1"""), site("d", 4, ""","localNetwork":true,"https":true,"runner":2"""),
                site("e", 5, ""","localNetwork":true,"runner":3"""),
            ).joinToString(","),
        )
        assertEquals(
            listOf(
                "Allows unsigned web apps for me/a (port 1), me/b (port 2): whoever can publish there can run a program on attic.",
                "Opens a public temporary address for me/b (port 2).",
                "Opens to the local network without HTTPS for me/c (port 3), me/e (port 5).",
                "Shares a Runner between me/a (port 1), me/c (port 3): those web apps can read each other's data and secrets.",
                "Shares a Runner between me/b (port 2), me/d (port 4): those web apps can read each other's data and secrets.",
            ),
            warnings.drop(1).dropLast(1),
        )
    }

    @Test fun warnsAboutNothingInAHarmlessBackup() {
        // Without a Runner, the number is 0 for all of them. A Runner of its own is fine, and so is HTTPS.
        val harmless = listOf(
            site("a", 1), site("b", 2, ""","allowUnsigned":false,"temporary":false,"localNetwork":false,"https":false,"runner":0"""),
            site("c", 3, ""","localNetwork":true,"https":true,"runner":1"""), site("d", 4, ""","https":true,"runner":2"""),
        ).joinToString(",")
        assertEquals(
            listOf(
                "From the backup: me/a (port 1), me/b (port 2), me/c (port 3), me/d (port 4). The phone downloads their newest versions.",
                "The own domain stays switched off.",
            ),
            question(harmless),
        )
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
