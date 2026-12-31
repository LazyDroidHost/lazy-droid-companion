package io.github.lazydroidhost.companion

import io.github.lazydroidhost.companion.api.Certificate
import io.github.lazydroidhost.companion.api.LogQuery
import io.github.lazydroidhost.companion.api.PhoneClient
import io.github.lazydroidhost.companion.api.PhoneException
import io.github.lazydroidhost.companion.api.Site
import io.github.lazydroidhost.companion.data.Phone
import io.github.lazydroidhost.companion.ui.shown
import io.github.lazydroidhost.companion.ui.Source
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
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
        // Never without encryption. TlsTest has the same with HTTPS, where they are sent.
        assertNull(request.getHeader("CF-Access-Client-Id"))
        assertNull(request.getHeader("CF-Access-Client-Secret"))
    }

    @Test fun `knows what can't be used in the live version`() = runBlocking {
        fun versions(live: String) = listOf("v2", "v1").joinToString { """{"id":"$it","tag":"$it","live":${it == live}${if (it == "v2") ",\"warning\":\"Line 3\"" else ""}}""" }
        for ((live, warning) in listOf("v2" to "Line 3", "v1" to null, "" to null)) {
            answer("""{"sites":[{"id":"main","versions":[${versions(live)}]}]}""")
            assertEquals(live, warning, client().status().sites.single().warning)
        }
    }

    @Test fun statistics() = runBlocking {
        answer(
            """{"site":null,"range":"7d","collecting":true,"total":{"requests":10,"visitors":3,"views":4,"bytes":99,"bots":1,"errors":2,"medianMs":null,"slowMs":8.5,"cpuMs":5},
            "series":[{"time":1,"requests":10,"visitors":3,"views":4,"bytes":99,"errors":2,"cpuMs":5}],"pages":[],"missing":[{"name":"/x","count":2}],"referrers":[],"countries":[],
            "statuses":[{"name":"404","count":2}],"sites":[{"id":"b","name":"shop","total":{"requests":1}},{"id":"gone","name":"old","total":{}}],
            "load":[{"time":1,"cpuPercent":null,"memoryBytes":null,"mostMemoryBytes":null}]}""",
        )
        val stats = client().statistics(null, "7d")
        assertEquals("/api/v1/stats?range=7d", server.takeRequest().path)
        assertEquals(8.5, stats.total.slowMs!!, 0.0)
        // The color of a website comes from its place in the list of the phone.
        assertEquals(listOf(1, Int.MAX_VALUE), stats.shown(listOf(Site(id = "a"), Site(id = "b"))).sites.map { it.place })
        answer("{}")
        client().statistics("b", "24h")
        assertEquals("/api/v1/sites/b/stats?range=24h", server.takeRequest().path)
    }

    @Test fun wakesAndStops() = runBlocking {
        for ((awake, path) in listOf(true to "start", false to "stop")) {
            answer("{}")
            client().serve(awake)
            val request = server.takeRequest()
            assertEquals("POST /api/v1/$path", "${request.method} ${request.path}")
        }
    }

    @Test fun aChangeSurvivesAClosedConnection() = runBlocking {
        // The phone answers, closes the connection, and doesn't say so.
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("{}").setSocketPolicy(SocketPolicy.DISCONNECT_AT_END))
        answer("{}")
        val client = client()
        client.status()
        client.serve(true)
    }

    @Test fun knowsSilenceFromARefusal() {
        answer("""{"error":"Wrong key."}""", 401)
        assertFalse(assertThrows(PhoneException::class.java) { runBlocking { client().status() } }.silent)
        // Cloudflare answers for a phone that isn't connected.
        server.enqueue(MockResponse().setResponseCode(530).setBody("error"))
        assertTrue(assertThrows(PhoneException::class.java) { runBlocking { client().status() } }.silent)
        val gone = client()
        server.shutdown()
        assertTrue(assertThrows(PhoneException::class.java) { runBlocking { gone.status() } }.silent)
    }

    @Test fun anOlderPhoneSendsLess() = runBlocking {
        answer("""{"app":{"version":"0.1.0-beta.11"},"phone":{},"sites":[{"id":"main"}]}""")
        val status = client().status()
        assertNull(status.settings.siteLogDays)
        val site = status.sites.single()
        assertNull(site.last24h)
        // Null, not false: then the app doesn't offer what the phone can't do.
        assertNull(site.https)
        assertNull(site.allowUnsigned)
        assertTrue(status.certificates.isEmpty())
        assertNull(server.takeRequest().getHeader("CF-Access-Client-Id"))
    }

    @Test fun httpsAndSignatures() = runBlocking {
        answer(
            """{"sites":[{"id":"main","https":true,"httpsPort":8490,"certificate":"c1","allowUnsigned":false,"unsigned":"v3","program":{"state":"running","signer":null}},
            {"id":"b","https":false,"httpsPort":null,"certificate":null,"allowUnsigned":true,"unsigned":null,"program":{"state":"running","signer":"AB"}}],
            "certificates":[{"id":"c1","name":"Home","kind":"pem","names":["*.example.com"],"expiresAt":9,"fingerprint":"AB:CD","sites":["main"],"admin":true},
            {"id":"c2","name":"Broken","kind":"pkcs12","names":[],"expiresAt":null,"fingerprint":null,"sites":[],"admin":false}]}""",
        )
        val status = client().status()
        val (main, other) = status.sites
        assertEquals(listOf(true, 8490, "c1", false, "v3", null), main.run { listOf(https, httpsPort, certificate, allowUnsigned, unsigned, program?.signer) })
        assertEquals(listOf(false, null, null, true, null, "AB"), other.run { listOf(https, httpsPort, certificate, allowUnsigned, unsigned, program?.signer) })
        assertEquals(Certificate("c1", "Home", "pem", listOf("*.example.com"), 9, "AB:CD", listOf("main"), true), status.certificates.first())
        assertNull(status.certificates.last().fingerprint)
        answer("""{"load":[{"time":1,"diskBytes":7},{"time":2}]}""")
        assertEquals(listOf(7L, null), client().statistics(null, "24h").load.map { it.diskBytes })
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

    @Test fun knowsWhereAWebsiteComesFrom() = runBlocking {
        answer("""{"gitServers":[{"id":"s1","name":"Home","address":"ssh://git@git.example.com","login":"ssh-key","publicKey":"ssh-ed25519 AAAA","ready":false,"sites":["a"]}],
            "sites":[{"id":"a","repo":"git.example.com/group/part/blog","gitServer":"s1","branch":"pages"},{"id":"b","repo":"me/blog"}]}""")
        val status = client().status()
        assertEquals("Home" to false, status.gitServers!!.single().run { name to ready })
        assertEquals(listOf(Source("group/part/blog", "s1", "pages"), Source("me/blog", null, "ldh")), status.sites.map(Source::of))
        assertEquals(Source("", null, "ldh"), Source.of(null))
        // An older phone knows only the repository.
        assertEquals("""{"repo":"me/blog"}""", Source("me/blog", null, "ldh").fields().toString())
        assertEquals("""{"repo":"me/blog","gitServer":"s1","branch":"pages"}""", Source("me/blog", "s1", "pages").fields().toString())
    }

    @Test fun changes() = runBlocking {
        answer("""{"id":"new","name":"blog","activity":"checking"}""", 201)
        assertEquals("new", client().add(Source("me/blog", null, "ldh").fields()).id)
        for (code in listOf(202, 202, 202, 200, 200, 202, 202)) answer("{}", code)
        server.enqueue(MockResponse().setResponseCode(204))
        client().run {
            check("a")
            install("a")
            activate("a", "v1.2/3-x")
            change("a", buildJsonObject { put("port", 8095); put("updates", "off") })
            changeSettings(buildJsonObject { put("statistics", true) })
            checkApp()
            installApp()
            remove("a")
        }
        val sent = List(9) { server.takeRequest().let { "${it.method} ${it.path} ${it.body.readUtf8()}".trim() } }
        assertEquals(
            listOf(
                """POST /api/v1/sites {"repo":"me/blog"}""", "POST /api/v1/sites/a/check", "POST /api/v1/sites/a/install",
                "POST /api/v1/sites/a/versions/v1.2%2F3-x/activate", """PATCH /api/v1/sites/a {"port":8095,"updates":"off"}""",
                """PATCH /api/v1/settings {"statistics":true}""", "POST /api/v1/app/check", "POST /api/v1/app/install", "DELETE /api/v1/sites/a",
            ),
            sent,
        )
    }

    @Test fun webAppSettingsBackupAndLogs() = runBlocking {
        answer(
            """{"runners":[{"number":1,"version":2,"sites":["a"]}],"domain":{"state":"connected","routes":[{"address":"https://a.example.com","service":"http://localhost:8090","site":"a"}]},
            "sites":[{"id":"a","program":{"state":"needs-runner","runner":null,"canChooseRunner":true},"appSettings":{"version":"v2","waiting":true,"settings":[
            {"name":"PASSWORD","label":"Password","help":null,"type":"text","choices":[],"required":true,"secret":true,"generated":false,"default":null,"filled":true,"value":null}]}}]}""",
        )
        val status = client().status()
        assertEquals(listOf("a"), status.runners.single().sites)
        assertEquals("a", status.domain.routes.single().site)
        status.sites.single().run {
            assertTrue(program!!.canChooseRunner)
            assertTrue(appSettings!!.waiting)
            assertTrue(appSettings.settings.single().run { secret && filled && value == null })
        }
        server.takeRequest()
        val file = """{"app":"LazyDroidHost","format":1,"sites":[],"later":1}"""
        answer(file)
        assertEquals(file, client().backup())
        answer("{}")
        answer("[]")
        repeat(3) { server.enqueue(MockResponse().setResponseCode(204)) }
        client().run {
            fillIn("a", mapOf("SMTP_PORT" to "25", "PASSWORD" to ""))
            restore(buildJsonObject { put("app", "LazyDroidHost") })
            clearLog(null)
            clearLog("a")
            clearLog("a", printed = true)
        }
        assertEquals(
            listOf(
                "GET /api/v1/backup", """PATCH /api/v1/sites/a/app-settings {"SMTP_PORT":"25","PASSWORD":""}""", """PUT /api/v1/backup {"app":"LazyDroidHost"}""",
                "DELETE /api/v1/log", "DELETE /api/v1/sites/a/log", "DELETE /api/v1/sites/a/output",
            ),
            List(6) { server.takeRequest().let { "${it.method} ${it.path} ${it.body.readUtf8()}".trim() } },
        )
    }

    @Test fun plainHttpAtAPortForHttps() {
        repeat(2) { server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)) }
        val e = assertThrows(PhoneException::class.java) { runBlocking { client().status() } }
        assertTrue(e.message, "start the address with https" in e.message)
    }

    @Test fun aChangeIsSentOnlyOnce() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
        val e = assertThrows(PhoneException::class.java) { runBlocking { client().add(Source("me/blog", null, "ldh").fields()) } }
        assertTrue(e.message, "look before you try again" in e.message)
        assertEquals(1, server.requestCount)
        answer("""{"error":"blog uses this port."}""", 400)
        assertEquals("blog uses this port.", assertThrows(PhoneException::class.java) { runBlocking { client().change("a", JsonObject(emptyMap())) } }.message)
        answer("""{"error":"\"position\" isn't a setting of a website."}""", 400)
        assertTrue("too old" in assertThrows(PhoneException::class.java) { runBlocking { client().change("a", JsonObject(emptyMap())) } }.message)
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
        assertTrue("can't be sent" in refused(client(key = "good\n")))
        // The service token is only sent with HTTPS. This fails before anything connects.
        assertTrue("can't be sent" in refused(PhoneClient(http, Phone("1", "attic", "https://127.0.0.1:1", "good", "i", "s3cret\n"))))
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

    @Test fun `knows when to ask about the data of a web app`() = runBlocking {
        val fields = """"sites":[{"id":"main","name":"My shop","displayName":"My shop","repo":"me/shop","movedTo":"me/new","earlierRepos":["me/old","git.example.com/me/old"],"program":{"state":"running","runner":1,"runnerVersion":2}},
            {"id":"b","name":"blog","repo":"git.example.com/me/blog","gitServer":"g","branch":"ldh","program":{"state":"running"}},{"id":"c","name":"c","repo":"me/c"}]"""
        answer("""{"runners":[{"number":1,"version":2,"sites":["main"]}],"runnerUpdates":{"newest":3,"outdated":[1],"alone":true,"updating":null,"problem":null},"gitServers":[{"id":"g","host":"git.example.com"},{"id":"h","host":"other.example.com"}],$fields}""")
        val status = client().status()
        assertEquals(listOf(1), status.runnerUpdates!!.outdated)
        assertEquals(2L to 2L, status.runners.single().version to status.sites.first().program!!.runnerVersion)
        fun data(site: Int, repo: String, server: String? = null) = Source(repo, server, Source.BRANCH).data(status.sites[site], status)
        assertEquals(Source.Data.ASK, data(0, "me/other"))
        assertEquals(Source.Data.STAYS, data(0, "Me/New"))
        assertEquals(listOf(Source.Data.EARLIER, Source.Data.EARLIER, Source.Data.ASK), listOf(data(0, "me/Old"), data(0, "me/old", "g"), data(0, "me/old", "h")))
        // Of the same name, but somewhere else.
        assertEquals(Source.Data.ASK, data(0, "me/new", "g"))
        assertEquals(Source.Data.ASK, data(1, "me/blog"))
        assertEquals(Source.Data.NONE, data(1, "me/blog", "g"))
        assertEquals(Source.Data.NONE, data(2, "me/other"))
        assertEquals("""{"repo":"me/new","keepData":true}""", "${Source("me/new", null, Source.BRANCH).fields(keepData = true)}")
        // An older phone can't keep it.
        answer("{$fields}")
        val older = client().status()
        assertEquals(Source.Data.LOST, Source("me/new", null, Source.BRANCH).data(older.sites[0], older))
        answer("{}", 202)
        client().updateRunners()
        repeat(2) { server.takeRequest() }
        assertEquals("POST /api/v1/runners/update HTTP/1.1", server.takeRequest().requestLine)
    }
}
