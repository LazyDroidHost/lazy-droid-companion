package io.github.lazydroidhost.companion

import io.github.lazydroidhost.companion.api.LogQuery
import io.github.lazydroidhost.companion.api.PhoneClient
import io.github.lazydroidhost.companion.api.PhoneException
import io.github.lazydroidhost.companion.data.Phone
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PhoneClientTest {
    private val server = MockWebServer()
    private val http = PhoneClient.http()

    @Before fun start() = server.start()
    @After fun stop() = server.shutdown()

    private fun client(accessSecret: String? = null, key: String = "good") =
        PhoneClient(http, Phone("1", "attic", server.url("/").toString().removeSuffix("/"), key, accessSecret?.let { "i" }, accessSecret))

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json; charset=UTF-8").setBody(body))

    private fun refused(client: PhoneClient = client()): String {
        val e = assertThrows(PhoneException::class.java) { runBlocking { client.status() } }
        for (secret in listOf("good", "s3cret")) assertFalse(e.toString(), secret in e.toString())
        return e.message
    }

    @Test fun status() = runBlocking {
        answer(
            """{"time":5000,"new":{"a":1},"app":{"version":"1.0.0","update":{"available":"v1.1.0"}},
            "phone":{"model":"Pixel","android":"16","batteryPercent":80,"charging":null},"domain":{"state":"connected","problem":null},
            "sites":[{"id":"main","name":"blog","repo":"me/blog","port":8090,"live":"v2","addresses":[{"kind":"domain","url":"https://blog.example.com"}],
            "last24h":{"requests":3,"visitors":2,"views":3,"bytes":9},"program":null}],"usage":null}""",
        )
        val status = client("s3cret").status()
        assertEquals("v1.1.0", status.app.update.available)
        assertEquals("https://blog.example.com", status.sites.single().addresses.single().url)
        assertNull(status.usage)
        val request = server.takeRequest()
        assertEquals("/api/v1/status", request.path)
        assertEquals("Bearer good", request.getHeader("Authorization"))
        assertEquals("i", request.getHeader("CF-Access-Client-Id"))
        assertEquals("s3cret", request.getHeader("CF-Access-Client-Secret"))
    }

    @Test fun anOlderPhoneSendsLess() = runBlocking {
        answer("""{"app":{"version":"0.1.0-beta.11"},"phone":{},"sites":[{"id":"main"}]}""")
        val status = client().status()
        assertNull(status.settings.siteLogDays)
        assertNull(status.sites.single().last24h)
        assertNull(server.takeRequest().getHeader("CF-Access-Client-Id"))
    }

    @Test fun logs() = runBlocking {
        answer("""{"entries":[{"n":7,"time":1000,"kind":"request","text":"","error":true,"request":{"method":"GET","path":"/a","status":404,"ms":3.2}}],"more":true}""")
        answer("""{"entries":[],"more":false}""")
        answer("""{"entries":[],"more":false}""")
        val page = client().log(LogQuery("a/b", errors = true, bots = false, before = 9))
        assertTrue(page.more)
        assertEquals(404, page.entries.single().request?.status)
        client().log(LogQuery(after = 7))
        client().log(LogQuery("main", printed = true, limit = 5))
        assertEquals("/api/v1/sites/a%2Fb/log?limit=100&errors=true&bots=false&before=9", server.takeRequest().path)
        assertEquals("/api/v1/log?limit=100&after=7", server.takeRequest().path)
        assertEquals("/api/v1/sites/main/output?limit=5", server.takeRequest().path)
    }

    @Test fun whatThePhoneSays() {
        answer("""{"error":"The key is missing or wrong."}""", 401)
        assertEquals("The key is missing or wrong.", refused())
        answer("""{"error":"There is nothing at this address."}""", 404)
        assertTrue("too old" in refused())
        answer("[]")
        assertTrue("doesn't understand" in refused())
        answer("not JSON", 500)
        assertTrue("doesn't understand" in refused())
        server.enqueue(MockResponse().setBody("<h1>Router</h1>"))
        assertTrue("isn't LazyDroidHost" in refused())
        assertTrue("can't be sent" in refused(client("s3cret\n")))
    }

    @Test fun theKeyNeverFollowsARedirect() {
        val stranger = MockWebServer().apply { start() }
        for (code in listOf(302, 307)) {
            server.enqueue(MockResponse().setResponseCode(code).setHeader("Location", stranger.url("/team.cloudflareaccess.com/login")))
            assertTrue("Cloudflare Access" in refused())
        }
        assertEquals(0, stranger.requestCount)
        stranger.shutdown()
        server.enqueue(MockResponse().setResponseCode(403).setBody("<h1>Forbidden</h1>"))
        assertTrue("Cloudflare Access" in refused())
    }

    @Test fun nobodyThere() {
        val client = client()
        server.shutdown()
        assertTrue("attic doesn't answer" in refused(client))
    }
}
