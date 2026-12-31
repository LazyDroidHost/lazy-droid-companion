package io.github.lazydroidhost.companion

import android.app.Activity
import android.app.Application
import android.app.NotificationManager
import android.net.ConnectivityManager
import android.net.Network
import android.os.Bundle
import io.github.lazydroidhost.companion.api.PhoneClient
import io.github.lazydroidhost.companion.data.NetworkGate
import io.github.lazydroidhost.companion.data.PhoneStore
import io.github.lazydroidhost.companion.update.ApkInstaller
import io.github.lazydroidhost.companion.update.AppUpdateStep
import io.github.lazydroidhost.companion.update.AppUpdater
import io.github.lazydroidhost.companion.update.GitHubAppReleases
import io.github.lazydroidhost.companion.update.UpdateJob
import io.github.lazydroidhost.companion.update.UpdateMode
import io.github.lazydroidhost.companion.update.UpdateNotice
import io.github.lazydroidhost.companion.update.UpdateSettings
import io.github.lazydroidhost.design.LookStore
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Holds what lasts as long as the app. */
class CompanionApp : Application() {
    val store by lazy { PhoneStore(this) }
    val look by lazy { LookStore(this) }
    val http by lazy { PhoneClient.http() }

    /** The networks on which the user lets the app talk to phones with plain http. */
    val openNetworks = NetworkGate()
    private val _network = MutableStateFlow<Long?>(null)

    /** The handle of the network that this device uses now, or null without one. Each time it joins a Wi-Fi network, there is a new one. */
    val network: StateFlow<Long?> = _network.asStateFlow()

    /** For changes on a phone. They go on when the user has moved to another screen. */
    val scope = MainScope()

    /** For new versions of this app itself. */
    val updates by lazy { UpdateSettings(this) }
    val installer by lazy { ApkInstaller(this) }
    val updater by lazy {
        AppUpdater(
            current = BuildConfig.VERSION_NAME,
            releases = GitHubAppReleases("LDH-Companion/${BuildConfig.VERSION_NAME}"),
            recordFile = File(filesDir, "app-update.json"),
            cacheDir = File(cacheDir, "app-update"),
            scope = scope,
            install = installer::install,
        )
    }

    /** Whether somebody is looking at the app. */
    private var visible = false

    override fun onCreate() {
        super.onCreate()
        watchNetwork()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                visible = true
                UpdateNotice.cancel(this@CompanionApp)
                checkForUpdate(alone = false)
            }

            override fun onActivityStopped(activity: Activity) { visible = false }
            override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
        planUpdates()
    }

    private fun watchNetwork() {
        runCatching {
            val connectivity = getSystemService(ConnectivityManager::class.java)
            _network.value = connectivity.activeNetwork?.networkHandle
            connectivity.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) { _network.value = network.networkHandle }

                override fun onLost(network: Network) {
                    if (_network.value == network.networkHandle) _network.value = connectivity.activeNetwork?.networkHandle
                }
            })
        }.onFailure { _network.value = null } // Without news about changes, an old network would count as the one now.
    }

    fun chooseUpdates(mode: UpdateMode) {
        updates.choose(mode)
        planUpdates()
        checkForUpdate(alone = false)
    }

    // Debug builds are a different app to Android, so no release can update them.
    private fun planUpdates() = UpdateJob.plan(this, if (BuildConfig.DEBUG) UpdateMode.OFF else updates.mode.value)

    /**
     * Looks for a new version of this app, unless the user doesn't want that or it was just done. With [alone], nobody asked for it:
     * then it's also installed, if the user wants that. But never while somebody is looking, because an update closes the app.
     */
    fun checkForUpdate(alone: Boolean): Job? {
        val mode = updates.mode.value
        if (BuildConfig.DEBUG || mode == UpdateMode.OFF) return null
        if (!alone && !updater.due(install = false)) return null
        return updater.check(install = alone && !visible && mode == UpdateMode.AUTOMATIC && installer.worksAlone)
    }

    /** Shows a notification about a new version that waits for the user, once for each. */
    fun tellAboutUpdate() {
        val status = updater.status.value
        val tag = status.record.available ?: return
        if (visible || status.step is AppUpdateStep.Installing || updates.told == tag || !mayNotify) return
        updates.told = tag
        UpdateNotice.show(this, tag)
    }

    val mayNotify get() = getSystemService(NotificationManager::class.java).areNotificationsEnabled()
}
