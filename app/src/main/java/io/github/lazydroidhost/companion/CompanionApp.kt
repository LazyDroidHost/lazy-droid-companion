package io.github.lazydroidhost.companion

import android.app.Application
import io.github.lazydroidhost.companion.api.PhoneClient
import io.github.lazydroidhost.companion.data.PhoneStore

/** Holds what lasts as long as the app. */
class CompanionApp : Application() {
    val store by lazy { PhoneStore(this) }
    val http by lazy { PhoneClient.http() }
}
