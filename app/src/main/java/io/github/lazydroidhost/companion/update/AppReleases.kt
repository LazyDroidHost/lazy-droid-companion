package io.github.lazydroidhost.companion.update

import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/** The file of a version. Its checksum shows if a download is complete. Whom it's from, Android sees by its signature. */
data class Apk(val sha256: String, val size: Long?)

/** A reason not to install a version, in words for people. */
class UpdateException(override val message: String) : IOException(message)

/** Where new versions of this app come from. All calls block, and throw IOException when the network fails. */
interface AppReleases {
    /** Tags that may be newer than [current], in any order. */
    fun tags(current: AppVersion): List<String>

    fun apk(tag: String): Apk

    /** Downloads the APK of [tag] to [target] and returns its SHA-256. */
    fun download(tag: String, target: File, onProgress: (bytes: Long, total: Long?) -> Unit): String
}

/** The releases of this app on GitHub. */
class GitHubAppReleases(
    private val userAgent: String,
    private val web: HttpUrl = "https://github.com".toHttpUrl(),
    private val api: HttpUrl = "https://api.github.com".toHttpUrl(),
    private val trusted: (HttpUrl) -> Boolean = ::isGitHub,
) : AppReleases {
    private val json = Json { ignoreUnknownKeys = true }

    /** Not the client for the phones: this one follows redirects, but never away from GitHub, and never gets a key. */
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addNetworkInterceptor { chain ->
            if (!trusted(chain.request().url)) throw IOException("Refusing to leave GitHub for ${chain.request().url.host}")
            chain.proceed(chain.request())
        }
        .build()

    /** Test versions are only in the feed for news readers. "Latest" leaves them out. Neither counts against the limit of GitHub's API. */
    override fun tags(current: AppVersion): List<String> {
        if (current.isTest) {
            val feed = text(web.at("$REPO/releases.atom")) ?: throw IOException("GitHub doesn't know $REPO")
            // Quotes in the release notes are escaped, so this only finds the links of the feed itself.
            return FEED_TAG.findAll(feed).mapNotNull { web.resolve(it.groupValues[1])?.tag() }.toList()
        }
        // It redirects to the page of the newest full version, or to the list if there is none.
        return get(web.at("$REPO/releases/latest")) { response ->
            if (!response.isSuccessful) throw IOException("GitHub answered HTTP ${response.code}")
            listOfNotNull(response.request.url.tag())
        }
    }

    override fun apk(tag: String): Apk {
        val name = fileName(tag)
        val release = fromApi(tag)
        val asset = release?.assets?.firstOrNull { it.name == name && it.state == "uploaded" }
        if (release != null && asset == null) throw UpdateException("$tag has no $name yet.")
        val sha256 = asset?.digest?.removePrefix("sha256:")?.takeIf(SHA256::matches)
            ?: checksum(tag, name)
            ?: throw UpdateException("$tag has no checksum for $name yet.")
        return Apk(sha256.lowercase(), asset?.size)
    }

    override fun download(tag: String, target: File, onProgress: (Long, Long?) -> Unit): String = get(file(tag, fileName(tag))) { response ->
        if (response.code == 404) throw UpdateException("$tag has no ${fileName(tag)} yet.")
        if (!response.isSuccessful) throw IOException("GitHub answered HTTP ${response.code}")
        val total = response.body.contentLength().takeIf { it >= 0 }
        val digest = MessageDigest.getInstance("SHA-256")
        var bytes = 0L
        target.outputStream().use { output ->
            val input = response.body.byteStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                bytes += read
                if (bytes > MOST_BYTES) throw UpdateException("$tag is too big for this app.")
                output.write(buffer, 0, read)
                digest.update(buffer, 0, read)
                onProgress(bytes, total)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** Null if the API doesn't answer, most likely because of its limit. SHA256SUMS.txt is the way around it. */
    private fun fromApi(tag: String): Release? = try {
        text(api.at("repos/$REPO/releases/tags").newBuilder().addPathSegment(tag).build())?.let { json.decodeFromString<Release>(it) }
    } catch (_: IOException) {
        null
    } catch (_: SerializationException) {
        null
    }

    /** From SHA256SUMS.txt. Its lines look like `<hash>  <file name>`. */
    private fun checksum(tag: String, name: String): String? = text(file(tag, "SHA256SUMS.txt"))?.lineSequence()
        ?.map { it.trim().split(Regex("\\s+\\*?"), limit = 2) }
        ?.firstOrNull { it.size == 2 && it[1] == name && SHA256.matches(it[0]) }?.first()

    private fun file(tag: String, name: String) = web.at("$REPO/releases/download").newBuilder().addPathSegment(tag).addPathSegment(name).build()

    private fun HttpUrl.at(path: String) = newBuilder().addPathSegments(path).build()

    /** Null on 404. */
    private fun text(url: HttpUrl): String? = get(url) { response ->
        when {
            response.code == 404 -> null
            !response.isSuccessful -> throw IOException("GitHub answered HTTP ${response.code}")
            else -> response.peekBody(MOST_TEXT).string()
        }
    }

    private fun <T> get(url: HttpUrl, read: (Response) -> T): T =
        http.newCall(Request.Builder().url(url).header("User-Agent", userAgent).build()).execute().use(read)

    @Serializable
    private data class Release(val assets: List<Asset> = emptyList())

    @Serializable
    private data class Asset(val name: String, val size: Long? = null, val digest: String? = null, val state: String = "uploaded")

    companion object {
        private const val REPO = "LazyDroidHost/ldh-companion"
        private const val MOST_TEXT = 4L * 1024 * 1024
        private const val MOST_BYTES = 200L * 1024 * 1024
        private val FEED_TAG = Regex("""href="([^"]*/releases/tag/[^"]+)"""")
        private val SHA256 = Regex("[0-9a-fA-F]{64}")

        /** The release workflow gives the file this name. */
        private fun fileName(tag: String) = "ldh-companion-$tag.apk"

        fun page(tag: String) = "https://github.com/$REPO/releases/tag/$tag"

        private fun HttpUrl.tag() = pathSegments.takeIf { it.size == 5 && it[2] == "releases" && it[3] == "tag" }?.last()

        internal fun isGitHub(url: HttpUrl) =
            url.isHttps && (url.host == "github.com" || url.host == "api.github.com" || url.host.endsWith(".githubusercontent.com"))
    }
}
