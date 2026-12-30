package io.github.lazydroidhost.companion.update

import java.io.IOException
import java.security.MessageDigest
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GitHubAppReleasesTest {
    @get:Rule val temp = TemporaryFolder()
    private val server = MockWebServer()
    private val answers = mutableMapOf<String, MockResponse>()
    private lateinit var github: GitHubAppReleases

    @Before fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = answers[request.path] ?: MockResponse().setResponseCode(404)
        }
        github = GitHubAppReleases("test", server.url("/"), server.url("/api"), trusted = { it.host == server.hostName })
    }

    @After fun stop() = server.shutdown()

    private fun says(path: String, text: String) { answers[path] = MockResponse().setBody(text) }
    private fun leads(path: String, to: String) { answers[path] = MockResponse().setResponseCode(302).setHeader("Location", to) }
    private fun version(text: String) = AppVersion.parse(text)!!

    @Test fun testVersionsComeFromTheFeed() {
        says("/LazyDroidHost/ldh-companion/releases.atom", """
            <entry><link rel="alternate" type="text/html" href="https://github.com/LazyDroidHost/ldh-companion/releases/tag/v1.0.0-rc.2"/>
            <content>&lt;a href=&quot;https://github.com/LazyDroidHost/ldh-companion/releases/tag/v9.0.0&quot;&gt;</content></entry>
            <entry><link rel="alternate" href="https://github.com/LazyDroidHost/ldh-companion/releases/tag/v1.0.0-rc.1"/></entry>""")
        assertEquals(listOf("v1.0.0-rc.2", "v1.0.0-rc.1"), github.tags(version("1.0.0-rc.1")))
    }

    @Test fun fullVersionsComeFromTheLatestRelease() {
        leads("/LazyDroidHost/ldh-companion/releases/latest", "/LazyDroidHost/ldh-companion/releases/tag/v1.0.1")
        says("/LazyDroidHost/ldh-companion/releases/tag/v1.0.1", "<html>")
        assertEquals(listOf("v1.0.1"), github.tags(version("1.0.0")))
        // Without a full version, GitHub leads to the list.
        leads("/LazyDroidHost/ldh-companion/releases/latest", "/LazyDroidHost/ldh-companion/releases")
        says("/LazyDroidHost/ldh-companion/releases", "<html>")
        assertEquals(emptyList<String>(), github.tags(version("1.0.0")))
    }

    @Test fun theChecksumComesFromTheApiOrTheFileNextToIt() {
        val name = "ldh-companion-v2.0.0.apk"
        says("/LazyDroidHost/ldh-companion/releases/download/v2.0.0/SHA256SUMS.txt", "${"b".repeat(64)}  other.apk\n${"A".repeat(64)}  $name\n")
        assertEquals(Apk("a".repeat(64), null), github.apk("v2.0.0"))
        val api = "/api/repos/LazyDroidHost/ldh-companion/releases/tags/v2.0.0"
        says(api, """{"assets":[{"name":"$name","size":7,"digest":"sha256:${"c".repeat(64)}","state":"uploaded"}]}""")
        assertEquals(Apk("c".repeat(64), 7), github.apk("v2.0.0"))
        says(api, """{"assets":[]}""")
        assertTrue("has no $name yet" in assertThrows(UpdateException::class.java) { github.apk("v2.0.0") }.message)
        assertTrue("no checksum" in assertThrows(UpdateException::class.java) { github.apk("v3.0.0") }.message)
    }

    @Test fun downloadsAndCounts() {
        leads("/LazyDroidHost/ldh-companion/releases/download/v2.0.0/ldh-companion-v2.0.0.apk", server.url("/files/1").toString())
        says("/files/1", "content")
        val file = temp.newFile()
        var last = 0L to (null as Long?)
        val sha256 = github.download("v2.0.0", file) { bytes, total -> last = bytes to total }
        assertEquals("content", file.readText())
        assertEquals(MessageDigest.getInstance("SHA-256").digest("content".toByteArray()).joinToString("") { "%02x".format(it) }, sha256)
        assertEquals(7L to 7L, last)
        assertThrows(UpdateException::class.java) { github.download("v3.0.0", file) { _, _ -> } }
    }

    @Test fun neverLeavesGitHub() {
        leads("/LazyDroidHost/ldh-companion/releases/download/v2.0.0/ldh-companion-v2.0.0.apk", server.url("/files/1").newBuilder().host("127.0.0.1").build().toString())
        github = GitHubAppReleases("test", server.url("/").newBuilder().host("localhost").build(), server.url("/api"), trusted = { it.host == "localhost" })
        assertTrue("Refusing to leave GitHub" in assertThrows(IOException::class.java) { github.download("v2.0.0", temp.newFile()) { _, _ -> } }.message!!)
        for (url in listOf("https://github.com/a", "https://api.github.com/", "https://release-assets.githubusercontent.com/x")) assertTrue(url, GitHubAppReleases.isGitHub(url.toHttpUrl()))
        for (url in listOf("http://github.com/", "https://github.com.example.com/", "https://evilgithubusercontent.com/")) assertFalse(url, GitHubAppReleases.isGitHub(url.toHttpUrl()))
    }
}
