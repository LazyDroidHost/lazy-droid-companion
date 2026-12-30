package io.github.lazydroidhost.companion.data

import kotlinx.serialization.Serializable

/** What it takes to reach a phone that runs LazyDroidHost. [id] never changes, and only this app knows it. */
@Serializable
data class Phone(
    val id: String,
    /** Only if the user chose one. Everything else asks [title]. */
    val name: String? = null,
    /** From [Address.parse]. */
    val address: String,
    val key: String,
    /** A service token for Cloudflare Access. */
    val accessId: String? = null,
    val accessSecret: String? = null,
    /** The SHA-256 fingerprint of the certificate that the phone made itself, once the user has compared it. Null if Android trusts it anyway. */
    val certificate: String? = null,
) {
    /** What the user calls the phone, or else its address without http://. The same as in `ldh`. */
    val title get() = name ?: address.substringAfter("://")

    /** The generated one would put the key in any log that prints a phone. */
    override fun toString() = "Phone($title)"
}

/** All phones, and which one the app is showing. */
@Serializable
data class Phones(val all: List<Phone> = emptyList(), val inUseId: String? = null) {
    val inUse get() = all.firstOrNull { it.id == inUseId }

    /** A new phone is in use right away. A change to a saved one doesn't switch to it. */
    fun with(phone: Phone): Phones =
        if (all.any { it.id == phone.id }) copy(all = all.map { if (it.id == phone.id) phone else it }) else Phones(all + phone, phone.id)

    fun using(id: String) = if (all.any { it.id == id }) copy(inUseId = id) else this

    /** With several phones left, the user chooses. Otherwise the next tap could be meant for another one. */
    fun without(id: String): Phones {
        val left = all.filter { it.id != id }
        return Phones(left, if (id == inUseId) left.singleOrNull()?.id else inUseId)
    }

    /** Why [phone] can't be saved, or null if it can. */
    fun problem(phone: Phone): String? {
        phone.name?.let(::nameProblem)?.let { return it }
        val others = all.filter { it.id != phone.id }
        others.firstOrNull { it.address == phone.address }?.let { return "You are already connected to this phone. It's ${it.title}." }
        if (others.any { it.title.equals(phone.title, ignoreCase = true) }) return "Another phone is already called ${phone.title}."
        return null
    }

    companion object {
        private const val LONGEST_NAME = 40
        private val HOST_AND_PORT = Regex("""\S+:\d+""")

        /** Why a phone can't have this [name], or null if it can. The same rules as in `ldh`, where a name can be typed as part of a command. */
        private fun nameProblem(name: String): String? = when {
            name.isBlank() -> "A name can't be empty."
            name.codePointCount(0, name.length) > LONGEST_NAME -> "A name has at most $LONGEST_NAME characters."
            // The second kind changes the direction of the text around it, so a name could look like another one.
            name.any { it.isISOControl() || it in '\u202A'..'\u202E' || it in '\u2066'..'\u2069' } -> "A name can't have line breaks or invisible characters."
            name.startsWith("-") -> "A name can't start with a hyphen."
            "://" in name || HOST_AND_PORT.matches(name) -> "This looks like an address. Choose another name."
            else -> null
        }

        /** Anything else can't be sent. Most likely, something else was copied along with it. */
        fun canBeSent(secret: String) = secret.isNotEmpty() && secret.all { it in '!'..'~' }
    }
}
