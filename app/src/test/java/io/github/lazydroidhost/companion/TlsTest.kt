package io.github.lazydroidhost.companion

import io.github.lazydroidhost.companion.api.PhoneClient
import io.github.lazydroidhost.companion.api.PhoneException
import io.github.lazydroidhost.companion.data.Phone
import java.io.InputStream
import java.net.InetAddress
import java.net.Socket
import java.security.MessageDigest
import java.util.concurrent.CopyOnWriteArrayList
import javax.net.ssl.SSLServerSocket
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Real encrypted connections to a phone that is played here. It keeps every byte that arrives after the handshake. */
class TlsTest {
    private class Played(certificate: HeldCertificate) {
        val got = CopyOnWriteArrayList<String>()
        private val server = HandshakeCertificates.Builder().heldCertificate(certificate).build().sslContext()
            .serverSocketFactory.createServerSocket(0, 50, InetAddress.getByName("127.0.0.1")) as SSLServerSocket
        val address = "https://127.0.0.1:${server.localPort}"
        private val waiting = CopyOnWriteArrayList<Thread>()

        init {
            thread(isDaemon = true) {
                while (true) {
                    val socket = runCatching { server.accept() }.getOrNull() ?: break
                    waiting += thread(isDaemon = true) { runCatching { serve(socket) } }
                }
            }
        }

        private fun serve(socket: Socket): Unit = socket.use {
            it.soTimeout = 5_000
            while (true) {
                got += it.getInputStream().head() ?: return
                it.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: 2\r\n\r\n{}".toByteArray())
            }
        }

        /** Null if nothing at all came. Something that was cut off counts as well. */
        private fun InputStream.head(): String? {
            val text = StringBuilder()
            while (!text.endsWith("\r\n\r\n")) {
                val next = read()
                if (next < 0) return text.toString().ifEmpty { null }
                text.append(next.toChar())
            }
            return text.toString()
        }

        /** What has arrived once every connection is over. */
        fun all(): List<String> {
            waiting.forEach { it.join(6_000) }
            return got
        }

        fun stop() = server.close()
    }

    private val played = mutableListOf<Played>()
    private fun play(certificate: HeldCertificate) = Played(certificate).also { played += it }
    @After fun stop() = played.forEach { it.stop() }

    private fun own(name: String = "127.0.0.1") = HeldCertificate.Builder().addSubjectAlternativeName(name).build()
    private val HeldCertificate.fingerprint get() =
        MessageDigest.getInstance("SHA-256").digest(certificate.encoded).joinToString(":") { "%02X".format(it) }

    private val http = PhoneClient.http()
    private fun client(phone: Played, certificate: String? = null, http: okhttp3.OkHttpClient = this.http) =
        PhoneClient(http, Phone("1", "attic", phone.address, "good", "i", "s3cret", certificate))

    /** An Android that trusts whatever [root] has signed. */
    private fun knowing(root: HeldCertificate) =
        HandshakeCertificates.Builder().addTrustedCertificate(root.certificate).build().let { http.newBuilder().sslSocketFactory(it.sslSocketFactory(), it.trustManager).build() }

    private fun refused(what: suspend () -> Unit) = assertThrows(PhoneException::class.java) { runBlocking { what() } }

    @Test fun looksWithoutSendingAnything() = runBlocking {
        val certificate = own()
        val phone = play(certificate)
        val shown = client(phone).certificate()!!
        assertEquals(certificate.fingerprint, shown.fingerprint)
        assertEquals(certificate.certificate.notAfter.time, shown.expiresAt)
        assertFalse(shown.known)
        assertEquals(emptyList<String>(), phone.all())
    }

    @Test fun aStrangerGetsNothing() {
        val phone = play(own())
        for (e in listOf(refused { client(phone).status() }, refused { client(phone).serve(false) })) {
            assertTrue(e.message, "haven't compared" in e.message && "nothing was sent" in e.message)
            assertTrue(e.stranger)
            assertFalse(e.silent)
        }
        assertEquals(emptyList<String>(), phone.all())
    }

    @Test fun aComparedCertificateIsGoodAtAnyAddress() = runBlocking {
        val certificate = own("phone.example.com")
        val phone = play(certificate)
        val client = client(phone, certificate.fingerprint)
        client.status()
        client.serve(true)
        assertEquals(listOf("GET /api/v1/status HTTP/1.1", "POST /api/v1/start HTTP/1.1"), phone.got.map { it.lines().first() })
        assertTrue(phone.got.all { "Authorization: Bearer good" in it })
        // Encrypted, so the service token for Cloudflare Access goes along.
        assertTrue(phone.got.all { "CF-Access-Client-Id: i\r\n" in it && "CF-Access-Client-Secret: s3cret\r\n" in it })
    }

    @Test fun anotherCertificateThanLastTimeGetsNothing() {
        val phone = play(own())
        for (e in listOf(refused { client(phone, own().fingerprint).status() }, refused { client(phone, own().fingerprint).serve(false) })) {
            assertTrue(e.message, "another certificate" in e.message && "edit the phone" in e.message)
            assertFalse(e.message, "isn't sure" in e.message)
            for (secret in listOf("good", "s3cret")) assertFalse(e.toString(), secret in e.toString())
        }
        assertEquals(emptyList<String>(), phone.all())
    }

    @Test fun nobodyHasToCompareWhatAndroidTrusts() = runBlocking {
        val root = HeldCertificate.Builder().certificateAuthority(0).build()
        val http = knowing(root)
        val phone = play(HeldCertificate.Builder().addSubjectAlternativeName("127.0.0.1").signedBy(root).build())
        assertTrue(client(phone, http = http).certificate()!!.known)
        assertEquals(emptyList<String>(), phone.all())
        client(phone, http = http).status()
        client(phone, http = http).serve(true)
        assertEquals(2, phone.got.size)
        assertTrue(phone.got.all { "CF-Access-Client-Id: i\r\n" in it && "CF-Access-Client-Secret: s3cret\r\n" in it })
    }

    @Test fun aComparedCertificateIsTheOnlyOne() = runBlocking {
        val root = HeldCertificate.Builder().certificateAuthority(0).build()
        val http = knowing(root)
        fun signed() = HeldCertificate.Builder().addSubjectAlternativeName("127.0.0.1").signedBy(root).build()
        val certificate = signed()
        val phone = play(certificate)
        // Android trusts it, and the name fits. But the user has compared another one, of the phone itself or also signed.
        for (compared in listOf(own(), signed())) {
            val client = client(phone, compared.fingerprint, http)
            for (e in listOf(refused { client.status() }, refused { client.serve(false) })) {
                assertTrue(e.message, "another certificate" in e.message && "nothing was sent" in e.message)
                assertTrue(e.stranger)
            }
        }
        assertEquals(emptyList<String>(), phone.all())
        client(phone, certificate.fingerprint, http).status()
        assertEquals(1, phone.got.size)
    }

    @Test fun theNameHasToFitUnlessItWasCompared() = runBlocking {
        val root = HeldCertificate.Builder().certificateAuthority(0).build()
        val http = knowing(root)
        val certificate = HeldCertificate.Builder().addSubjectAlternativeName("*.example.com").signedBy(root).build()
        val phone = play(certificate)
        assertFalse(client(phone, http = http).certificate()!!.known)
        assertTrue(refused { client(phone, http = http).status() }.stranger)
        assertTrue(refused { client(phone, own().fingerprint, http).status() }.stranger)
        assertEquals(emptyList<String>(), phone.all())
        client(phone, certificate.fingerprint, http).status()
        assertEquals(1, phone.got.size)
    }

    @Test fun onlyHttpsHasACertificate() = runBlocking {
        val plain = MockWebServer().apply { start() }
        val address = plain.url("/").toString().removeSuffix("/")
        assertNull(PhoneClient(http, Phone("1", address = address, key = "good")).certificate())
        assertEquals(0, plain.requestCount)
        // Without a certificate, there is nothing to compare.
        val e = refused { PhoneClient(http, Phone("1", address = address.replace("http:", "https:"), key = "good")).certificate() }
        assertTrue(e.message, e.silent && !e.stranger)
        plain.shutdown()
        assertTrue(refused { PhoneClient(http, Phone("1", address = address.replace("http:", "https:"), key = "good")).certificate() }.silent)
    }
}
