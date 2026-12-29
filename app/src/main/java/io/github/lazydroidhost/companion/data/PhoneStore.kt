package io.github.lazydroidhost.companion.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

/** The saved phones, encrypted with all that belongs to them. */
class PhoneStore(context: Context) {
    private val prefs = context.getSharedPreferences("phones", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val stored = prefs.getString(PHONES, null)?.let { text ->
        SecretBox.decrypt(text)?.let { runCatching { json.decodeFromString<Phones>(it) }.getOrNull() }
    }
    private val _phones = MutableStateFlow(stored ?: Phones())
    val phones: StateFlow<Phones> = _phones.asStateFlow()

    /** There were phones, but Android no longer has the key to read them. */
    val lost = stored == null && prefs.contains(PHONES)

    /** Fails if Android can't encrypt. Then nothing changes. */
    @Synchronized
    fun update(change: (Phones) -> Phones) {
        val phones = change(_phones.value)
        val text = SecretBox.encrypt(json.encodeToString(phones))
        prefs.edit { putString(PHONES, text) }
        _phones.value = phones
    }

    private companion object {
        const val PHONES = "phones"
    }
}
