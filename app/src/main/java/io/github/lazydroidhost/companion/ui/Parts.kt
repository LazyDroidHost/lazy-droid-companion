package io.github.lazydroidhost.companion.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.lazydroidhost.design.Choice

/** What happens with new versions: automatic, ask or off, as the API calls it. */
@Composable
internal fun Modes(selected: String, enabled: Boolean, onSelect: (String) -> Unit) {
    Column(Modifier.selectableGroup()) {
        for ((mode, text) in listOf("automatic" to "Install automatically", "ask" to "Ask first", "off" to "Don't check")) {
            Choice(text, mode == selected, enabled) { if (mode != selected) onSelect(mode) }
        }
    }
}
