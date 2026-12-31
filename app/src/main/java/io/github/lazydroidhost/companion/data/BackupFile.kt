package io.github.lazydroidhost.companion.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement

/**
 * A backup that a phone made, as far as this app has to understand it: enough to say what a restore would do. The phone checks
 * the rest, and has its own words for what is wrong.
 */
class BackupFile private constructor(private val all: JsonObject, val sites: List<Site>, val gitServers: List<Server>) {
    @Serializable
    data class Site(
        val id: String = "",
        val port: Int = 0,
        val repo: Repo? = null,
        /** Whether a web app may come without a signature. */
        val allowUnsigned: Boolean = false,
        /** Whether it has a temporary address, which is public. */
        val temporary: Boolean = false,
        val localNetwork: Boolean = false,
        /** Only for the local network. */
        val https: Boolean = false,
        /** The number of the Runner a web app is in. 0 without one. */
        val runner: Int = 0,
        /** What the user calls it. */
        val displayName: String = "",
    ) {
        /** With the whole repository: a stranger's can have the same name. */
        val title get() = "${repo ?: "New website"} (${if (displayName.isEmpty()) "" else "called $displayName, "}port $port)"
    }

    @Serializable
    data class Repo(val owner: String = "", val name: String = "", val git: Git? = null) {
        /** The same as in the status of the phone. */
        override fun toString() = listOfNotNull(git?.host, owner.ifEmpty { null }, name).joinToString("/")
    }

    /** Only if it comes from a git server. */
    @Serializable
    data class Git(val host: String = "")

    @Serializable
    data class Server(val id: String = "", val name: String = "", /** SSH_KEY, PASSWORD or NONE */ val login: String = "")

    @Serializable
    private data class Head(val app: String = "", val sites: List<Site>? = null, val gitServers: List<Server> = emptyList())

    /** Whether the website with this [id] would still show what is in [repo]. */
    fun keeps(id: String, repo: String) = sites.any { it.id == id && "${it.repo}".equals(repo, ignoreCase = true) }

    /** What is sent. The own domain stays as [ownDomain] says, because it's only switched on the phone itself. */
    fun content(ownDomain: Boolean) = JsonObject(all + ("ownDomain" to JsonPrimitive(ownDomain)))

    companion object {
        /** A phone doesn't take more. */
        const val MAX_BYTES = 1024 * 1024
        private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

        /** Null if [text] isn't a backup of LazyDroidHost. */
        fun read(text: String): BackupFile? = try {
            val all = json.parseToJsonElement(text) as? JsonObject
            val head = all?.let { json.decodeFromJsonElement<Head>(it) }
            if (head?.app == "LazyDroidHost" && head.sites != null) BackupFile(all, head.sites, head.gitServers) else null
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

        /** A name for the file of the phone called [phone]. Its name can have characters that a file can't. */
        fun name(phone: String, day: String): String {
            val plain = phone.map { if (it.isLetterOrDigit()) it else '-' }.joinToString("").replace(Regex("-+"), "-").trim('-').take(40)
            return listOf("lazydroidhost-backup", plain, day).filter { it.isNotEmpty() }.joinToString("-") + ".json"
        }
    }
}
