package io.github.lazydroidhost.companion.update

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import io.github.lazydroidhost.companion.CompanionApp
import io.github.lazydroidhost.companion.R
import io.github.lazydroidhost.companion.ui.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What happens with new versions. [id] is how LazyDroidHost calls the same in its API. */
enum class UpdateMode(val id: String) { AUTOMATIC("automatic"), ASK("ask"), OFF("off") }

/** What the user chose about new versions of this app. */
class UpdateSettings(context: Context) {
    private val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val _mode = MutableStateFlow(UpdateMode.entries.firstOrNull { it.id == prefs.getString("mode", null) } ?: UpdateMode.ASK)
    val mode: StateFlow<UpdateMode> = _mode.asStateFlow()

    /** The version that a notification was about, so that there is only one for each. */
    var told: String?
        get() = prefs.getString("told", null)
        set(tag) = prefs.edit { putString("told", tag) }

    fun choose(mode: UpdateMode) {
        prefs.edit { putString("mode", mode.id) }
        _mode.value = mode
    }
}

/** Android starts this every few hours, also while the app is closed. */
class UpdateJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val app = application as CompanionApp
        val check = app.checkForUpdate(alone = true) ?: return false
        app.scope.launch {
            check.join()
            app.tellAboutUpdate()
            jobFinished(params, false)
        }
        return true
    }

    /** Android wants the network or the time for something else. The next check finds out again. */
    override fun onStopJob(params: JobParameters) = false

    companion object {
        private const val ID = 1
        private const val EVERY_MS = 6 * 60 * 60 * 1000L

        /**
         * Plans the checks, or ends them. Without a change, the plan stays as it is: otherwise the time would start again.
         * This runs at every start of the app. If Android refuses the plan, the app has to open anyway, and then looks by itself.
         */
        @SuppressLint("MissingPermission") // RECEIVE_BOOT_COMPLETED is in the manifest.
        fun plan(context: Context, mode: UpdateMode) {
            val jobs = context.getSystemService(JobScheduler::class.java)
            if (mode == UpdateMode.OFF) return jobs.cancel(ID)
            // A download without anybody asking for it must not cost anything.
            val network = if (mode == UpdateMode.AUTOMATIC) JobInfo.NETWORK_TYPE_UNMETERED else JobInfo.NETWORK_TYPE_ANY
            val job = JobInfo.Builder(ID, ComponentName(context, UpdateJob::class.java))
                .setPeriodic(EVERY_MS).setRequiredNetworkType(network).setPersisted(true).build()
            @Suppress("DEPRECATION") // Its replacement needs a newer Android.
            if (jobs.getPendingJob(ID)?.networkType != network) runCatching { jobs.schedule(job) }
        }
    }
}

/** After an update, however it came. Android starts the app for this, which also plans the next checks. */
class UpdatedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) UpdateNotice.cancel(context)
    }
}

/** Says that a new version is ready. A tap opens the app. */
internal object UpdateNotice {
    private const val ID = 1
    private const val CHANNEL = "app_updates"

    fun show(context: Context, tag: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.notification_channel_updates), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(
            ID,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(ContextCompat.getColor(context, R.color.brand_violet))
                .setContentTitle("$tag of LDH Companion is ready")
                .setContentText("Tap to open the app and update it.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }

    fun cancel(context: Context) = context.getSystemService(NotificationManager::class.java).cancel(ID)
}
