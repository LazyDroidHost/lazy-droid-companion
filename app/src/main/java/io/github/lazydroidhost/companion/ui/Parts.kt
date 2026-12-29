package io.github.lazydroidhost.companion.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.lazydroidhost.companion.R
import io.github.lazydroidhost.companion.data.Phone

/** A scrolling page of cards. With [back], the title has an arrow. [tabs] stay in place under it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Page(
    title: @Composable () -> Unit,
    back: (() -> Unit)? = null,
    scroll: ScrollState = rememberScrollState(),
    tabs: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = title,
                    navigationIcon = {
                        if (back != null) IconButton(onClick = back) { Icon(painterResource(R.drawable.ic_back), "Back") }
                    },
                )
                tabs()
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(scroll),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                // On a tablet or an unfolded device, lines of full width would be hard to read.
                Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = content,
            )
        }
    }
}

/** For a page about a part of a phone, so that it's always clear which one it is. */
@Composable
internal fun TitleOn(text: String, phone: Phone) = Column {
    Title(text)
    Muted("on ${phone.title}")
}

@Composable
internal fun Title(text: String) = Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)

/** A card with a title. */
@Composable
internal fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable
internal fun Muted(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
internal fun Wrong(text: String) = Text(text, color = MaterialTheme.colorScheme.error)

/** Something that takes a while. Without [percent], nobody knows how long. */
@Composable
internal fun Working(text: String, percent: Int?) {
    Muted(text)
    if (percent == null) LinearProgressIndicator(Modifier.fillMaxWidth()) else LinearProgressIndicator({ percent / 100f }, Modifier.fillMaxWidth())
}

/** The whole row is one switch, which is easier to hit and reads as one item in a screen reader. */
@Composable
internal fun SwitchRow(title: String, detail: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, enabled, Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Muted(detail)
        }
        Switch(checked, onCheckedChange = null, enabled = enabled)
    }
}

/** What happens with new versions: automatic, ask or off, as the API calls it. */
@Composable
internal fun Modes(selected: String, enabled: Boolean, onSelect: (String) -> Unit) {
    Column(Modifier.selectableGroup()) {
        for ((mode, text) in listOf("automatic" to "Install automatically", "ask" to "Ask first", "off" to "Don't check")) Row(
            Modifier.fillMaxWidth().selectable(mode == selected, enabled, Role.RadioButton) { if (mode != selected) onSelect(mode) }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RadioButton(mode == selected, onClick = null, enabled = enabled)
            Text(text)
        }
    }
}
