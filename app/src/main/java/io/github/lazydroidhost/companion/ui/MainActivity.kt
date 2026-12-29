package io.github.lazydroidhost.companion.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import io.github.lazydroidhost.companion.CompanionApp
import io.github.lazydroidhost.design.LazyDroidWindow

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as CompanionApp
        setContent {
            LazyDroidWindow(app.look, companion = true) { AppScreen(app) }
        }
    }
}
