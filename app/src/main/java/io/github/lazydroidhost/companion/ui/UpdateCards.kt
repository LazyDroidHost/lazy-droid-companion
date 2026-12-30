package io.github.lazydroidhost.companion.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.lazydroidhost.companion.BuildConfig
import io.github.lazydroidhost.companion.CompanionApp
import io.github.lazydroidhost.companion.update.ApkInstaller
import io.github.lazydroidhost.companion.update.AppUpdateStep
import io.github.lazydroidhost.companion.update.GitHubAppReleases
import io.github.lazydroidhost.companion.update.UpdateMode
import io.github.lazydroidhost.design.Look
import io.github.lazydroidhost.design.LookRow
import io.github.lazydroidhost.design.Muted
import io.github.lazydroidhost.design.Section
import io.github.lazydroidhost.design.Symbol
import io.github.lazydroidhost.design.SymbolButton
import io.github.lazydroidhost.design.WholeWidth
import io.github.lazydroidhost.design.Working
import io.github.lazydroidhost.design.Wrong

/** Shown at the top, but only if there is a new version of this app. */
@Composable
internal fun UpdateCard(app: CompanionApp) {
    val status by app.updater.status.collectAsStateWithLifecycle()
    if (status.record.available == null) return
    WholeWidth { Section("New version of LDH Companion", Symbol.UPDATE) { Offer(app) } }
}

/** The new version, and the button to install it. */
@Composable
private fun Offer(app: CompanionApp) {
    val status by app.updater.status.collectAsStateWithLifecycle()
    val tag = status.record.available ?: return
    val context = LocalContext.current
    val links = LocalUriHandler.current
    var allowing by rememberSaveable { mutableStateOf(false) }
    // Android's setting opens on top of the app. Go on where the user left off.
    LifecycleResumeEffect(Unit) {
        if (allowing && app.installer.allowed) app.updater.install()
        allowing = false
        onPauseOrDispose { }
    }
    when (val step = status.step) {
        is AppUpdateStep.Downloading -> Working("Downloading $tag", step.percent)
        is AppUpdateStep.Installing -> Working("Installing $tag. This app closes when it's done.", null)
        AppUpdateStep.Idle, AppUpdateStep.Checking -> {
            Text("$tag is ready to install. You have v${BuildConfig.VERSION_NAME}.")
            Muted("Your phones stay saved, and their websites go on.")
            if (!app.installer.allowed) Muted("Android first asks you to allow this app to install apps. It only installs its own updates.")
            status.record.problem?.let { Wrong(it) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(enabled = step == AppUpdateStep.Idle, onClick = {
                    if (app.installer.allowed) app.updater.install()
                    else allowing = runCatching { context.startActivity(app.installer.settings()) }.isSuccess
                }) { Text("Update") }
                // runCatching: a device without a browser would otherwise crash the app.
                TextButton(onClick = { runCatching { links.openUri(GitHubAppReleases.page(tag)) } }) { Text("What's new") }
            }
        }
    }
}

/** What belongs to this app, and not to a phone. */
@Composable
internal fun OwnSettings(app: CompanionApp) {
    val look: Look by app.look.look.collectAsStateWithLifecycle()
    Section("This app", Symbol.SCREEN, BuildConfig.VERSION_NAME) {
        LookRow(look, app.look::choose)
        HorizontalDivider()
        if (BuildConfig.DEBUG) Muted("A debug build doesn't look for new versions.") else OwnUpdates(app)
    }
}

@Composable
private fun OwnUpdates(app: CompanionApp) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val context = LocalContext.current
    val status by app.updater.status.collectAsStateWithLifecycle()
    val chosen by app.updates.mode.collectAsStateWithLifecycle()
    val mode = if (chosen == UpdateMode.AUTOMATIC && !ApkInstaller.POSSIBLE_ALONE) UpdateMode.ASK else chosen
    var mayInstall by remember { mutableStateOf(true) }
    var mayNotify by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        mayInstall = app.installer.allowed
        mayNotify = app.mayNotify
        onPauseOrDispose { }
    }
    val openNotifications = {
        runCatching { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }
        Unit
    }
    // Android asks at most twice. After that, only its settings help.
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { yes ->
        mayNotify = app.mayNotify
        if (!yes) openNotifications()
    }

    Text("New versions of this app", style = MaterialTheme.typography.titleMedium)
    Modes(mode.id, enabled = true, alone = ApkInstaller.POSSIBLE_ALONE) { id -> app.chooseUpdates(UpdateMode.entries.first { it.id == id }) }
    if (mode == UpdateMode.AUTOMATIC) {
        Muted("Over Wi-Fi, while you don't use the app.")
        if (!mayInstall) {
            Wrong("Android has to allow this app to install apps. Until then, it asks first.")
            Button(onClick = { runCatching { context.startActivity(app.installer.settings()) } }) { Text("Allow") }
        }
    } else if (mode == UpdateMode.ASK && !mayNotify) {
        Muted("Without notifications, you only see a new version when you open the app.")
        OutlinedButton(onClick = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else openNotifications()
        }) { Text("Allow notifications") }
    }
    val record = status.record
    if (record.available != null) return@Column Offer(app)
    if (status.step == AppUpdateStep.Checking) return@Column Working("Looking for a new version", null)
    record.problem?.let { Wrong(it) }
        ?: record.checkedAt?.let { Muted("This is the newest version. Last checked ${ago(System.currentTimeMillis() - it)}.") }
    SymbolButton("Check now", Symbol.REFRESH) { app.updater.check(install = false) }
}
