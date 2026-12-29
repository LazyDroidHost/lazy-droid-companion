package io.github.lazydroidhost.companion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.lazydroidhost.companion.BuildConfig
import io.github.lazydroidhost.companion.CompanionApp
import io.github.lazydroidhost.companion.data.Phones

/** All saved phones. Also what the app shows if none of them is in use. */
@Composable
internal fun PhonesScreen(app: CompanionApp, phones: Phones, use: (String) -> Unit, edit: (String) -> Unit, add: () -> Unit) {
    var forgetting by rememberSaveable { mutableStateOf<String?>(null) }
    Page({ Title(if (phones.inUse == null) "Choose a phone" else "Phones") }) {
        for (phone in phones.all.sortedBy { it.title.lowercase() }) key(phone.id) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(phone.title, style = MaterialTheme.typography.titleLarge)
                    Muted(phone.address)
                    if (phone.id == phones.inUseId) Text("In use", color = MaterialTheme.colorScheme.primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (phone.id != phones.inUseId) Button(onClick = { use(phone.id) }) { Text("Use") }
                        OutlinedButton(onClick = { edit(phone.id) }) { Text("Edit") }
                        TextButton(onClick = { forgetting = phone.id }) { Text("Forget", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        OutlinedButton(onClick = add, Modifier.fillMaxWidth()) { Text("Connect to another phone") }
        Muted("LazyDroid Companion ${BuildConfig.VERSION_NAME}")
    }
    val phone = phones.all.firstOrNull { it.id == forgetting } ?: return
    AlertDialog(
        onDismissRequest = { forgetting = null },
        title = { Text("Forget ${phone.title}?") },
        text = { Text("This only removes it from this app. The key still works elsewhere. To end that, create a new key in LazyDroidHost on that phone.") },
        confirmButton = {
            TextButton(onClick = {
                forgetting = null
                app.store.update { it.without(phone.id) }
            }) { Text("Forget") }
        },
        dismissButton = { TextButton(onClick = { forgetting = null }) { Text("Cancel") } },
    )
}
