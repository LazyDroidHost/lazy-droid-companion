package io.github.lazydroidhost.companion.data

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Where a phone answers, from what somebody typed. The same rules as in `ldh`. */
object Address {
    private val NUMBERS_AND_PORT = Regex("""(\d{1,3}(\.\d{1,3}){3}|\[[0-9a-fA-F:.]+]|localhost):\d+(/.*)?""")

    /** Without a path and a slash at the end, or null if it isn't an address. */
    fun parse(typed: String): String? {
        val text = typed.trim()
        // Only the tunnel has HTTPS, and it always comes with a name instead of numbers.
        val whole = if ("://" in text) text else if (NUMBERS_AND_PORT.matches(text)) "http://$text" else "https://$text"
        val url = whole.toHttpUrlOrNull() ?: return null
        return HttpUrl.Builder().scheme(url.scheme).host(url.host).port(url.port).build().toString().removeSuffix("/")
    }

    /** Whether others on the network could read the key on its way. */
    fun isOpen(address: String): Boolean {
        val url = address.toHttpUrlOrNull() ?: return false
        return !url.isHttps && url.host != "localhost" && url.host != "::1" && !Regex("""127(\.\d+){3}""").matches(url.host)
    }
}
