package io.github.lazydroidhost.companion

import android.app.Application
import io.github.lazydroidhost.companion.api.PhoneClient
import io.github.lazydroidhost.companion.data.PhoneStore
import kotlinx.coroutines.MainScope

/** Holds what lasts as long as the app. */
class CompanionApp : Application() {
    val store by lazy { PhoneStore(this) }
    val http by lazy { PhoneClient.http() }

    /** For changes on a phone. They go on when the user has moved to another screen. */
    val scope = MainScope()
}
