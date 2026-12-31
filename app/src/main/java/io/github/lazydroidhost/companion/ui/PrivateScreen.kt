package io.github.lazydroidhost.companion.ui

import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import java.util.WeakHashMap

/** How many parts of the screen want each window to be private. Only used on the main thread. */
private val wanted = WeakHashMap<Window, Int>()

/** No screenshots, recordings or preview in the list of recent apps, for as long as this is on the screen. Dialogs above it do the same. */
@Composable
internal fun KeepScreenPrivate() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        val before = wanted[window] ?: 0
        wanted[window] = before + 1
        if (before == 0) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            // While one screen replaces another, both can be there for a moment. The last one turns it off.
            val left = (wanted[window] ?: 1) - 1
            if (left > 0) {
                wanted[window] = left
            } else {
                wanted.remove(window)
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }
}
