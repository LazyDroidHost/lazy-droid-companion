package io.github.lazydroidhost.companion.api

import android.annotation.SuppressLint
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLSession
import javax.net.ssl.X509TrustManager
import okhttp3.OkHttpClient

/** What a phone shows to prove who it is. [known] means that Android trusts it for this address, so nobody has to compare it. */
data class Shown(val fingerprint: String, val expiresAt: Long, val known: Boolean)

/**
 * Whom to trust with HTTPS. What Android trusts works, such as the certificate of a tunnel. A phone can also make its own: nobody
 * vouches for that one, so the user compares its fingerprint once. From then on, only this certificate is good, at any address, and
 * no other one, not even if Android trusts it.
 */
@SuppressLint("CustomX509TrustManager")
internal object Tls {
    /** SHA-256, written like in LazyDroidHost: AB:CD:... */
    fun fingerprint(certificate: X509Certificate): String =
        MessageDigest.getInstance("SHA-256").digest(certificate.encoded).joinToString(":") { "%02X".format(it) }

    /** [http], but it only trusts the certificate with the fingerprint [pinned], whatever Android says. */
    fun trusting(http: OkHttpClient, pinned: String): OkHttpClient =
        http.with(Pinned(http.trust, pinned)) { _, session -> leafOf(session)?.let(::fingerprint) == pinned }

    /** [http], but it only looks at the certificate, and hands it to [seen]. It always hangs up before it has sent a request. */
    fun looking(http: OkHttpClient, seen: (Shown) -> Unit): OkHttpClient {
        val names = http.hostnameVerifier
        return http.with(Looking(http.trust, seen)) { host, session ->
            leafOf(session)?.let { seen(it.shown(known = names.verify(host, session))) }
            false
        }
    }

    /** Whether the connection ended because of the certificate. Nothing was sent then. */
    fun isAboutTheCertificate(e: Throwable) = generateSequence(e) { it.cause }.take(10).any { it is CertificateException || it is SSLPeerUnverifiedException }

    private val OkHttpClient.trust get() = checkNotNull(x509TrustManager)

    private fun OkHttpClient.with(trust: X509TrustManager, names: HostnameVerifier): OkHttpClient {
        val context = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trust), null) }
        return newBuilder().sslSocketFactory(context.socketFactory, trust).hostnameVerifier(names).build()
    }

    private fun leafOf(session: SSLSession) = runCatching { session.peerCertificates.firstOrNull() as? X509Certificate }.getOrNull()

    private fun X509Certificate.shown(known: Boolean) = Shown(fingerprint(this), notAfter.time, known)

    /** Has its own rule for servers, and leaves the rest to Android. */
    private abstract class Trust(protected val android: X509TrustManager) : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) = android.checkClientTrusted(chain, authType)
        override fun getAcceptedIssuers(): Array<X509Certificate> = android.acceptedIssuers
    }

    private class Pinned(android: X509TrustManager, private val pinned: String) : Trust(android) {
        override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) {
            if (fingerprint(chain.first()) != pinned) throw CertificateException("Certificate does not match pinned fingerprint")
        }
    }

    private class Looking(android: X509TrustManager, private val seen: (Shown) -> Unit) : Trust(android) {
        override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) = try {
            android.checkServerTrusted(chain, authType)
        } catch (e: CertificateException) {
            seen(chain.first().shown(known = false))
            throw e
        }
    }
}
