package io.github.lazydroidhost.companion.api

import io.github.lazydroidhost.companion.BuildConfig
import io.github.lazydroidhost.companion.data.Phone
import java.io.EOFException
import java.io.IOException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionPool
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/**
 * Something went wrong. [message] is written for the user, and never has a key in it. With [silent], there was no answer at all.
 * With [stranger], something answered with a certificate that nobody has compared, and got nothing.
 */
class PhoneException(override val message: String, cause: Throwable? = null, val silent: Boolean = false, val stranger: Boolean = false) :
    IOException(message, cause)

/** Which log, and which part of it. [before] and [after] are numbers of entries. */
data class LogQuery(
    /** The ID of a website, or null for the log of the app. */
    val site: String? = null,
    /** What the program of a web app has printed. Needs [site]. */
    val printed: Boolean = false,
    val errors: Boolean = false,
    val bots: Boolean = true,
    val before: Long? = null,
    val after: Long? = null,
    val limit: Int = 100,
)

/** Speaks to one phone that runs LazyDroidHost. */
class PhoneClient(private val plain: OkHttpClient, private val phone: Phone) {
    /** The phone's own certificate is good for this phone only. */
    private val http = phone.certificate?.let { Tls.trusting(plain, it) } ?: plain

    /**
     * Sent only once. Otherwise a bad connection could add a website twice. And on a new connection, because the phone may have
     * closed the last one, which only shows after something was sent.
     */
    private val once = http.newBuilder().retryOnConnectionFailure(false).connectionPool(ConnectionPool(0, 1, TimeUnit.SECONDS)).build()

    /** Looks at the certificate of the phone without sending anything, not even the key. Null if the address has no HTTPS. */
    suspend fun certificate(): Shown? {
        val address = phone.address.toHttpUrl()
        if (!address.isHttps) return null
        val seen = AtomicReference<Shown>()
        val call = Tls.looking(plain, seen::set).newCall(Request.Builder().url(address).build())
        return suspendCancellableCoroutine { waiting ->
            waiting.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) =
                    seen.get()?.let(waiting::resume) ?: waiting.resumeWithException(unreachable(e, changes = false))

                override fun onResponse(call: Call, response: Response) {
                    response.close()
                    waiting.resumeWithException(IllegalStateException("It never lets a request through"))
                }
            })
        }
    }

    suspend fun status(): Status = send(Status.serializer(), url("status").build())

    /** What visitors did in the last 24h, 7d, 30d or 12m, on one website or on all of them. */
    suspend fun statistics(site: String?, range: String): Statistics {
        val where = if (site == null) url("stats") else url("sites", site, "stats")
        return send(Statistics.serializer(), where.addQueryParameter("range", range).build())
    }

    /** Wakes the websites up, or puts them to sleep. The admin page stays open, or nobody could wake them from here again. */
    suspend fun serve(awake: Boolean) = act("POST", if (awake) "start" else "stop")

    // These answer right away, and the phone goes on by itself. Its status says what comes of it.

    /** Adds a website and installs its newest version. [source] says where it comes from. */
    suspend fun add(source: JsonObject): Site = send(Site.serializer(), url("sites").build(), "POST", source)

    suspend fun check(site: String) = act("POST", "sites", site, "check")
    suspend fun install(site: String) = act("POST", "sites", site, "install")

    /** Goes live with a version that is on the phone. */
    suspend fun activate(site: String, version: String) = act("POST", "sites", site, "versions", version, "activate")

    /** [fields] as in docs/API.md. The phone checks the values, and a mistake changes nothing. */
    suspend fun change(site: String, fields: JsonObject) = act("PATCH", "sites", site, fields = fields)

    /** Removes it with all its versions. */
    suspend fun remove(site: String) = act("DELETE", "sites", site)

    /** Fills in what a web app wants to know, by the names of its settings. An empty text goes back to the default. */
    suspend fun fillIn(site: String, values: Map<String, String>) =
        act("PATCH", "sites", site, "app-settings", fields = JsonObject(values.mapValues { JsonPrimitive(it.value) }))

    /** The websites and settings of the phone, as a file. */
    suspend fun backup(): String = ask(url("backup").build(), "GET", null) { it }

    /** Replaces all websites and settings by those of a backup. */
    suspend fun restore(backup: JsonObject) = act("PUT", "backup", fields = backup)

    suspend fun changeSettings(fields: JsonObject) = act("PATCH", "settings", fields = fields)

    /** Looks for a new version of LazyDroidHost. */
    suspend fun checkApp() = act("POST", "app", "check")
    suspend fun installApp() = act("POST", "app", "install")

    /** Updates all Runners that are older than those in LazyDroidHost. */
    suspend fun updateRunners() = act("POST", "runners", "update")

    suspend fun log(query: LogQuery): LogPage {
        val url = if (query.site == null) url("log") else url("sites", query.site, if (query.printed) "output" else "log")
        url.addQueryParameter("limit", "${query.limit}")
        if (query.errors) url.addQueryParameter("errors", "true")
        if (!query.bots) url.addQueryParameter("bots", "false")
        query.before?.let { url.addQueryParameter("before", "$it") }
        query.after?.let { url.addQueryParameter("after", "$it") }
        return send(LogPage.serializer(), url.build())
    }

    /** Deletes the log of one website, or that of LazyDroidHost. Or what the program of a web app has [printed]. */
    suspend fun clearLog(site: String?, printed: Boolean = false) =
        if (site == null) act("DELETE", "log") else act("DELETE", "sites", site, if (printed) "output" else "log")

    private fun url(vararg path: String): HttpUrl.Builder =
        phone.address.toHttpUrl().newBuilder().addPathSegments("api/v1").apply { path.forEach(::addPathSegment) }

    /** Only whether it worked matters. */
    private suspend fun act(method: String, vararg path: String, fields: JsonObject? = null) = ask(url(*path).build(), method, fields) { }

    private suspend fun <T> send(type: DeserializationStrategy<T>, url: HttpUrl, method: String = "GET", fields: JsonObject? = null): T =
        ask(url, method, fields) { json.decodeFromString(type, it) }

    /** Hands the text of the answer to [read]. Everything that goes wrong is a [PhoneException]. */
    private suspend fun <T> ask(url: HttpUrl, method: String, fields: JsonObject?, read: (String) -> T): T {
        val changes = method != "GET"
        val request = try {
            Request.Builder().url(url)
                .method(method, (fields?.toString() ?: "").toRequestBody(JSON).takeIf { method == "POST" || method == "PATCH" || method == "PUT" })
                .header("Authorization", "Bearer ${phone.key}")
                .header("User-Agent", "ldh-companion/${BuildConfig.VERSION_NAME}")
                .apply {
                    // Cloudflare always has HTTPS. Without it, others on the network could read the service token.
                    if (url.isHttps && phone.accessId != null && phone.accessSecret != null) {
                        header("CF-Access-Client-Id", phone.accessId)
                        header("CF-Access-Client-Secret", phone.accessSecret)
                    }
                }.build()
        } catch (_: IllegalArgumentException) {
            // Its message can have the secret in it.
            throw PhoneException("The saved key can't be sent. Enter it again.")
        }
        return suspendCancellableCoroutine { waiting ->
            val call = (if (changes) once else http).newCall(request)
            waiting.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) = waiting.resumeWithException(unreachable(e, changes))

                override fun onResponse(call: Call, response: Response) {
                    val answer = runCatching {
                        try {
                            read(response.use(::textOf))
                        } catch (e: SerializationException) {
                            throw PhoneException("${phone.title} gave an answer that this app doesn't understand.", e)
                        }
                    }
                    answer.fold(waiting::resume) { waiting.resumeWithException(it as? PhoneException ?: unreachable(it, changes)) }
                }
            })
        }
    }

    private fun textOf(response: Response): String {
        if (response.code == 204) return ""
        val fromPhone = response.header("Content-Type").orEmpty().startsWith("application/json")
        if (fromPhone) {
            val source = response.body.source()
            if (source.request(MOST_BYTES + 1)) throw PhoneException("The answer of ${phone.title} is too long.")
            val text = source.buffer.readUtf8()
            if (response.isSuccessful) return text
            val said = json.decodeFromString(Refusal.serializer(), text).error
            if (TOO_OLD.any { it in said }) throw PhoneException("LazyDroidHost on ${phone.title} is too old for this. Update it first.")
            if (said.isNotEmpty()) throw PhoneException(said)
        }
        if ("cloudflareaccess.com" in response.header("Location").orEmpty() || (response.code == 403 && !fromPhone)) {
            throw PhoneException("Cloudflare Access is in front of ${phone.title}. It needs a valid service token.")
        }
        throw PhoneException("Something answered at ${phone.address}, but it isn't LazyDroidHost, or its server is off (HTTP ${response.code}).", silent = !response.isSuccessful && response.code >= 500)
    }

    private fun unreachable(e: Throwable, changes: Boolean): PhoneException {
        if (Tls.isAboutTheCertificate(e)) return PhoneException(
            (if (phone.certificate == null) "${phone.title} has a certificate that you haven't compared yet" else "${phone.title} has another certificate than the one you compared") +
                ", so nothing was sent to it. If somebody changed it on the phone, edit the phone in this app, and compare the new one.",
            e, stranger = true,
        )
        return PhoneException(
            when {
                e is UnknownHostException -> "${phone.address} can't be found. Check the address, and if this device is online."
                e is SSLException -> "There is no secure connection to ${phone.address}."
                // Something is there, but it hung up. That's how the phone treats a request without encryption at a port for HTTPS.
                e is EOFException || e.cause is EOFException -> "${phone.title} ended the connection." + if (phone.address.startsWith("http://")) " If HTTPS is on there, start the address with https." else ""
                else -> "${phone.title} doesn't answer. Is LazyDroidHost running, and is this device on the same network?"
            } + if (changes) " It isn't sure if the change got there, so look before you try again." else "",
            e, silent = true,
        )
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()

        /** What a phone says to a request or a setting that is newer than its LazyDroidHost. */
        private val TOO_OLD = listOf("There is nothing at this address", "\" isn't a setting", "Use GET", "Use POST")
        private const val MOST_BYTES = 16L * 1024 * 1024
        private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

        fun http(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            // The phone never redirects. Cloudflare Access does, to its login page, which must not get the key.
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }
}
