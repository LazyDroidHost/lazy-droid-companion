package io.github.lazydroidhost.companion.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import io.github.lazydroidhost.companion.api.GitServer
import io.github.lazydroidhost.companion.api.Site
import io.github.lazydroidhost.companion.api.Status
import io.github.lazydroidhost.design.Muted
import io.github.lazydroidhost.design.Pick
import io.github.lazydroidhost.design.Picker
import io.github.lazydroidhost.design.Section
import io.github.lazydroidhost.design.Symbol
import io.github.lazydroidhost.design.SymbolButton
import io.github.lazydroidhost.design.SymbolRow
import io.github.lazydroidhost.design.Wrong
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Where a website comes from. [server] is the ID of a git server, or null for GitHub's releases. */
data class Source(val repo: String, val server: String?, val branch: String) {
    /** What the phone gets. It understands whole addresses too, and finds the git server for them. */
    fun fields(keepData: Boolean? = null): JsonObject = buildJsonObject {
        put("repo", repo)
        if (keepData != null) put("keepData", keepData)
        if (server != null) {
            put("gitServer", server)
            put("branch", branch)
        }
    }

    /** What this would mean for the data of the web app that [site] has now. */
    fun data(site: Site, status: Status): Data {
        val now = of(site)
        fun same(name: String?) = repo.equals(name, ignoreCase = true)
        return when {
            // An older phone always lets it start empty.
            status.runnerUpdates == null -> if (site.program == null || (same(now.repo) && server == now.server)) Data.NONE else Data.LOST
            server == null && same(site.movedTo) -> Data.STAYS
            site.program == null || (same(now.repo) && server == now.server) -> Data.NONE
            listOfNotNull(status.gitServers?.firstOrNull { it.id == server }?.host, repo).joinToString("/").lowercase() in site.earlierRepos -> Data.EARLIER
            else -> Data.ASK
        }
    }

    /** What becomes of the data of a web app. */
    enum class Data {
        /** Nothing to say about it. */
        NONE,

        /** GitHub itself says that it's the same repository. */
        STAYS,

        /** The user has to say if it's the same web app. */
        ASK,

        /** The same, but it was here before, and can also have its own data back. */
        EARLIER,
        LOST,
    }

    companion object {
        /** What the guide of LazyDroidHost calls it. */
        const val BRANCH = "ldh"

        /** The source of [site]. In its repository, the name of the git server comes first. */
        fun of(site: Site?) = if (site?.gitServer == null) Source(site?.repo.orEmpty(), null, BRANCH) else Source(site.repo.orEmpty().substringAfter('/'), site.gitServer, site.branch ?: BRANCH)
    }
}

/** Asks where a website comes from. An older phone knows no git servers, and then this is only about GitHub. */
@Composable
internal fun SourceForm(site: Site?, status: Status?, phone: String, enabled: Boolean, install: (Source) -> Unit) {
    val focus = LocalFocusManager.current
    val now = Source.of(site)
    val servers = status?.gitServers.orEmpty()
    // Typing isn't lost when the phone says how it is, but starts again once the website has another source.
    key(now) {
        var from by rememberSaveable { mutableStateOf(now.server) }
        var repo by rememberSaveable { mutableStateOf(now.repo) }
        var branch by rememberSaveable { mutableStateOf(now.branch) }
        val typed = Source(repo.trim(), from, branch.trim())
        val ready = enabled && typed.repo.isNotEmpty() && typed.branch.isNotEmpty() && typed != now

        fun send() {
            if (!ready) return
            focus.clearFocus()
            install(typed)
        }
        if (servers.isNotEmpty() || from != null) Picker(
            "From", listOf(Pick(null, "GitHub releases", "Of a public repository")) + servers.map { Pick(it.id, it.name, "Branch on ${it.address}") }, from,
        ) { from = it }
        Muted(
            if (from == null) "A public GitHub repository whose releases have a site.zip, or for web apps with a program, an ldh-app.zip."
            else "The branch needs the finished files: those of a website, or an ldh-app.zip for a web app with a program. Each new commit there is a new version.",
        )
        Entry("Repository", repo, "owner/repo", if (from == null) ImeAction.Done else ImeAction.Next, ::send) { repo = it }
        if (from != null) Entry("Branch", branch, Source.BRANCH, ImeAction.Done, ::send) { branch = it }
        Button(enabled = ready, onClick = ::send) { Text("Install") }
        if (status?.gitServers?.isEmpty() == true) Muted("For a private repository, or one that isn't on GitHub, first add its git server in LazyDroidHost on $phone, under Settings.")
    }
}

@Composable
private fun Entry(label: String, text: String, example: String, action: ImeAction, done: () -> Unit, change: (String) -> Unit) = OutlinedTextField(
    text, change, Modifier.fillMaxWidth(), label = { Text(label) }, placeholder = { Text(example) }, singleLine = true,
    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = action), keyboardActions = KeyboardActions(onDone = { done() }),
)

/** Only shows them. Their logins are secret, so they are entered on the phone itself. */
@Composable
internal fun GitServersCard(servers: List<GitServer>, status: Status, phone: String) {
    val context = LocalContext.current
    Section("Git servers", Symbol.BRANCH) {
        for (one in servers) key(one.id) {
            val users = status.sites.filter { it.id in one.sites }.joinToString { it.name }
            val login = when (one.login) {
                "ssh-key" -> "SSH key"
                "password" -> "Password or token"
                "none" -> "No login"
                else -> one.login
            }
            SymbolRow(Symbol.BRANCH, one.name, "$login. ${if (users.isEmpty()) "Not in use" else "Used by $users"}.")
            if (!one.ready) Wrong("Its login isn't on $phone. Enter it there again.")
            if (one.publicKey != null) {
                SelectionContainer { Text(one.publicKey, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) }
                SymbolButton("Copy public key", Symbol.COPY) {
                    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Public key", one.publicKey))
                }
            }
            HorizontalDivider()
        }
        Muted("For websites from private repositories, or from other places than GitHub. You add them in LazyDroidHost on $phone, under Settings.")
    }
}
