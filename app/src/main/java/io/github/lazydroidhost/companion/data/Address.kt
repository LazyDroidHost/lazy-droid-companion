package io.github.lazydroidhost.companion.data

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Where a phone answers, from what somebody typed. The same rules as in `ldh`. */
object Address {
    private val NUMBERS_AND_PORT = Regex("""(\d{1,3}(\.\d{1,3}){3}|\[[0-9a-fA-F:.]+]|localhost):(\d+)(/.*)?""")

    /** What LazyDroidHost suggests for HTTPS on the admin page. */
    private const val HTTPS_PORT = "8489"

    /** Without a path and a slash at the end, or null if it isn't an address. */
    fun parse(typed: String): String? {
        val text = typed.trim()
        // A tunnel comes with a name, and always has HTTPS. On the local network, the port tells.
        val port = NUMBERS_AND_PORT.matchEntire(text)?.groupValues?.get(3)
        val whole = if ("://" in text) text else if (port == null || port.endsWith("443") || port == HTTPS_PORT) "https://$text" else "http://$text"
        val url = whole.toHttpUrlOrNull() ?: return null
        return HttpUrl.Builder().scheme(url.scheme).host(url.host).port(url.port).build().toString().removeSuffix("/")
    }

    /** Whether others on the network could read the key on its way. */
    fun isOpen(address: String): Boolean {
        val url = address.toHttpUrlOrNull() ?: return false
        return !url.isHttps && url.host != "localhost" && url.host != "::1" && !Regex("""127(\.\d+){3}""").matches(url.host)
    }
}
