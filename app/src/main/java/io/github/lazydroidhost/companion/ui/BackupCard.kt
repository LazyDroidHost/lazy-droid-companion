package io.github.lazydroidhost.companion.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.lazydroidhost.companion.api.PhoneException
import io.github.lazydroidhost.companion.api.Status
import io.github.lazydroidhost.companion.data.BackupFile
import io.github.lazydroidhost.design.Muted
import io.github.lazydroidhost.design.Section
import io.github.lazydroidhost.design.StateMark
import io.github.lazydroidhost.design.Symbol
import io.github.lazydroidhost.design.Working
import io.github.lazydroidhost.design.Wrong
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class Result(val text: String, val good: Boolean)

/** Saves the settings of the phone to a file on this device, and puts them back. */
@Composable
internal fun BackupCard(status: Status, remote: Remote) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val phone = remote.phone.title
    var result by remember(remote) { mutableStateOf<Result?>(null) }
    var saving by remember(remote) { mutableStateOf(false) }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { file ->
        if (file != null) scope.launch {
            saving = true
            result = try {
                val text = remote.client.backup()
                withContext(Dispatchers.IO) { write(context, file, text) }
                Result("Saved.", good = true)
            } catch (e: PhoneException) {
                Result("Nothing was saved. ${e.message}", good = false)
            } catch (e: Exception) {
                Result("Couldn't save the file: ${e.message ?: e.javaClass.simpleName}", good = false)
            }
            saving = false
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file ->
        if (file != null) scope.launch {
            result = null
            val backup = try {
                withContext(Dispatchers.IO) { read(context, file) }?.let(BackupFile::read)
            } catch (e: Exception) {
                result = Result("Couldn't open the file: ${e.message ?: e.javaClass.simpleName}", good = false)
                return@launch
            }
            if (backup == null) result = Result("This isn't a backup of LazyDroidHost.", good = false)
            else remote.ask("Restore this backup on $phone?", consequences(backup, status, phone), "Restore") {
                remote.change({ restore(backup.content(status.settings.ownDomain)) }) { result = Result("Restored.", good = true) }
            }
        }
    }

    Section("Backup", Symbol.SAVE) {
        Muted(
            "A file with the websites of $phone, their ports and all settings, for example to move to another phone. " +
                "What web apps were told, the token for the own domain, the logins for git servers, certificates and the admin page aren't in it.",
        )
        result?.let { if (it.good) StateMark(it.text, Symbol.GOOD) else Wrong(it.text) }
        if (saving) Working("Asking $phone", null)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // runCatching: a device without a file picker would otherwise crash the app.
            OutlinedButton(enabled = !saving, onClick = {
                result = null
                runCatching { save.launch(BackupFile.name(phone, "${LocalDate.now()}")) }
            }) { Text("Save to a file") }
            // Any type: file managers disagree on what a .json file is.
            OutlinedButton(enabled = !saving && !remote.busy, onClick = { runCatching { open.launch(arrayOf("*/*")) } }) { Text("Restore") }
        }
    }
}

/** What the user reads before a restore: what comes, what goes, and what gets less safe. */
internal fun consequences(backup: BackupFile, status: Status, phone: String): String {
    val lost = status.sites.filter { site -> site.repo != null && !backup.keeps(site.id, site.repo) }
    fun titles(which: (BackupFile.Site) -> Boolean) = backup.sites.filter(which).joinToString { it.title }.ifEmpty { null }
    val shared = backup.sites.filter { it.runner > 0 }.groupBy { it.runner }.filterValues { it.size > 1 }.values
    return listOfNotNull(
        "From the backup: ${backup.sites.joinToString { it.title }.ifEmpty { "no websites" }}. The phone downloads their newest versions.",
        lost.takeIf { it.isNotEmpty() }?.let { all ->
            "Removed from $phone: ${all.joinToString { "${it.repo ?: it.name} (port ${it.port})" }}" + if (all.any { it.program != null }) ", with all the data that web apps have stored." else "."
        },
        titles { it.allowUnsigned }?.let { "Allows unsigned web apps for $it: whoever can publish there can run a program on $phone." },
        titles { it.temporary }?.let { "Opens a public temporary address for $it." },
        titles { it.localNetwork && !it.https }?.let { "Opens to the local network without HTTPS for $it." },
        *shared.map { all -> "Shares a Runner between ${all.joinToString { it.title }}: those web apps can read each other's data and secrets." }.toTypedArray(),
        backup.gitServers.filter { it.login != "NONE" && status.gitServers.orEmpty().none { here -> here.id == it.id } }.takeIf { it.isNotEmpty() }?.let { all ->
            "Then enter the login again on $phone for ${all.joinToString { it.name }}, under Settings > Git servers. No backup has the logins in it."
        },
        "The own domain stays switched ${if (status.settings.ownDomain) "on" else "off"}.",
    ).joinToString("\n\n")
}

private fun write(context: Context, file: Uri, text: String) {
    // "wt" also shortens a file that was there before.
    val output = context.contentResolver.openOutputStream(file, "wt") ?: throw IOException("Android gave no access to it.")
    output.use { it.write(text.toByteArray()) }
}

/** Null if it's too long: somebody picked a video. */
private fun read(context: Context, file: Uri): String? {
    val input = context.contentResolver.openInputStream(file) ?: throw IOException("Android gave no access to it.")
    val bytes = input.use {
        val some = ByteArray(BackupFile.MAX_BYTES + 1)
        var length = 0
        while (length < some.size) {
            val read = it.read(some, length, some.size - length)
            if (read < 0) break
            length += read
        }
        some.copyOf(length)
    }
    return bytes.takeIf { it.size <= BackupFile.MAX_BYTES }?.decodeToString()
}
