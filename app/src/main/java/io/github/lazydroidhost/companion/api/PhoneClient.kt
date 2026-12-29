package io.github.lazydroidhost.companion.api

import io.github.lazydroidhost.companion.BuildConfig
import io.github.lazydroidhost.companion.data.Phone
import java.io.IOException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/** Something went wrong. [message] is written for the user, and never has a key in it. */
class PhoneException(override val message: String, cause: Throwable? = null) : IOException(message, cause)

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
class PhoneClient(private val http: OkHttpClient, private val phone: Phone) {
    suspend fun status(): Status = get(Status.serializer(), url("status").build())

    suspend fun log(query: LogQuery): LogPage {
        val url = if (query.site == null) url("log") else url("sites", query.site, if (query.printed) "output" else "log")
        url.addQueryParameter("limit", "${query.limit}")
        if (query.errors) url.addQueryParameter("errors", "true")
        if (!query.bots) url.addQueryParameter("bots", "false")
        query.before?.let { url.addQueryParameter("before", "$it") }
        query.after?.let { url.addQueryParameter("after", "$it") }
        return get(LogPage.serializer(), url.build())
    }

    private fun url(vararg path: String): HttpUrl.Builder =
        phone.address.toHttpUrl().newBuilder().addPathSegments("api/v1").apply { path.forEach(::addPathSegment) }

    private suspend fun <T> get(type: DeserializationStrategy<T>, url: HttpUrl): T {
        val request = try {
            Request.Builder().url(url)
                .header("Authorization", "Bearer ${phone.key}")
                .header("User-Agent", "lazy-droid-companion/${BuildConfig.VERSION_NAME}")
                .apply {
                    if (phone.accessId != null && phone.accessSecret != null) {
                        header("CF-Access-Client-Id", phone.accessId)
                        header("CF-Access-Client-Secret", phone.accessSecret)
                    }
                }.build()
        } catch (_: IllegalArgumentException) {
            // Its message can have the secret in it.
            throw PhoneException("The saved key can't be sent. Enter it again.")
        }
        return suspendCancellableCoroutine { waiting ->
            val call = http.newCall(request)
            waiting.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) = waiting.resumeWithException(unreachable(e))

                override fun onResponse(call: Call, response: Response) {
                    val answer = runCatching { response.use { read(type, it) } }
                    answer.fold(waiting::resume) { waiting.resumeWithException(it as? PhoneException ?: unreachable(it)) }
                }
            })
        }
    }

    private fun <T> read(type: DeserializationStrategy<T>, response: Response): T {
        val fromPhone = response.header("Content-Type").orEmpty().startsWith("application/json")
        if (fromPhone) {
            val source = response.body.source()
            if (source.request(MOST_BYTES + 1)) throw PhoneException("The answer of ${phone.title} is too long.")
            val text = source.buffer.readUtf8()
            try {
                if (response.isSuccessful) return json.decodeFromString(type, text)
                val said = json.decodeFromString(Refusal.serializer(), text).error
                if (said.startsWith("There is nothing at this address")) {
                    throw PhoneException("LazyDroidHost on ${phone.title} is too old for this. Update it there.")
                }
                if (said.isNotEmpty()) throw PhoneException(said)
            } catch (e: SerializationException) {
                throw PhoneException("${phone.title} gave an answer that this app doesn't understand.", e)
            }
        }
        if ("cloudflareaccess.com" in response.header("Location").orEmpty() || (response.code == 403 && !fromPhone)) {
            throw PhoneException("Cloudflare Access is in front of ${phone.title}. It needs a valid service token.")
        }
        throw PhoneException("Something answered at ${phone.address}, but it isn't LazyDroidHost, or its server is off (HTTP ${response.code}).")
    }

    private fun unreachable(e: Throwable) = PhoneException(
        when (e) {
            is UnknownHostException -> "${phone.address} can't be found. Check the address, and if this device is online."
            is SSLException -> "There is no secure connection to ${phone.address}."
            else -> "${phone.title} doesn't answer. Is LazyDroidHost running, and is this device on the same network?"
        },
        e,
    )

    companion object {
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
