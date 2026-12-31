package io.github.lazydroidhost.companion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import io.github.lazydroidhost.companion.api.AppSetting
import io.github.lazydroidhost.companion.api.AppSettings
import io.github.lazydroidhost.companion.api.Site
import io.github.lazydroidhost.companion.data.Address
import io.github.lazydroidhost.design.Choice
import io.github.lazydroidhost.design.Muted
import io.github.lazydroidhost.design.Section
import io.github.lazydroidhost.design.SwitchRow
import io.github.lazydroidhost.design.Symbol

/** The form for what a web app wants to know. The same as in LazyDroidHost, except that the phone checks the values. */
@Composable
internal fun AppSettingsCard(site: Site, asked: AppSettings, remote: Remote) {
    if (asked.settings.any { it.secret }) KeepScreenPrivate()
    // Only until it's saved, and never in the saved state of the screen: some of it is secret.
    val typed = remember(remote, site.id, asked.version) { mutableStateMapOf<String, String>() }
    val focus = LocalFocusManager.current
    val phone = remote.phone.title
    Section("Settings of the web app", Symbol.SETTINGS) {
        Muted(
            if (asked.waiting) "${asked.version} needs them before it can go live. Until then, everything stays as it is."
            else "The web app asks for them. They're encrypted on $phone. When you save, it starts again.",
        )
        if (asked.settings.any { it.secret } && Address.isOpen(remote.phone.address)) {
            Muted("This connection isn't encrypted. On a network you don't trust, enter secrets on $phone itself.")
        }
        for (setting in asked.settings) key(setting.name) { Field(setting, typed[setting.name], phone, !remote.busy) { typed[setting.name] = it } }
        Button(enabled = typed.isNotEmpty() && !remote.busy, onClick = {
            focus.clearFocus()
            // If the phone refuses one, nobody has to type everything again.
            remote.change({ fillIn(site.id, typed.toMap()) }) { typed.clear() }
        }) { Text("Save") }
    }
}

/** [typed] is null until the user changes something. */
@Composable
private fun Field(setting: AppSetting, typed: String?, phone: String, enabled: Boolean, type: (String) -> Unit) {
    val label = setting.label.ifEmpty { setting.name } + if (setting.required && !setting.filled && setting.value == null) " (needed)" else ""
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        when (setting.type) {
            "switch" -> SwitchRow(label, setting.help.orEmpty(), (typed ?: setting.value) == "true", enabled = enabled) { type("$it") }
            "choice" -> {
                Text(label, style = MaterialTheme.typography.bodyLarge)
                setting.help?.let { Muted(it) }
                Column(Modifier.selectableGroup()) {
                    for (one in setting.choices) Choice(one, selected = one == (typed ?: setting.value), enabled) { type(one) }
                }
            }
            else -> {
                OutlinedTextField(
                    // The phone never sends what is secret.
                    value = typed ?: if (setting.secret) "" else setting.value.orEmpty(),
                    onValueChange = type,
                    enabled = enabled,
                    label = { Text(label) },
                    placeholder = { if (setting.secret && setting.filled) Text("Type to replace it") },
                    supportingText = setting.help?.let { { Text(it) } },
                    singleLine = true,
                    visualTransformation = if (setting.secret) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = !setting.secret && setting.type == "text",
                        keyboardType = when {
                            setting.secret -> KeyboardType.Password
                            setting.type == "number" -> KeyboardType.Decimal
                            else -> KeyboardType.Text
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (setting.secret && setting.filled) when {
                    typed == "" -> Muted(if (setting.generated) "When you save, $phone makes up a new one." else "It's removed when you save.")
                    typed != null -> Unit
                    setting.generated -> {
                        Muted("Saved. $phone made it up, unless somebody typed one.")
                        TextButton(enabled = enabled, onClick = { type("") }) { Text("Make up a new one") }
                    }
                    else -> {
                        Muted("Saved.")
                        if (!setting.required) TextButton(enabled = enabled, onClick = { type("") }) { Text("Remove it") }
                    }
                }
            }
        }
    }
}
