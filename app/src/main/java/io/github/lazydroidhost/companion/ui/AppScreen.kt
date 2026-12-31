package io.github.lazydroidhost.companion.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.lazydroidhost.companion.CompanionApp
import io.github.lazydroidhost.companion.data.Phone
import io.github.lazydroidhost.companion.data.Phones
import io.github.lazydroidhost.design.Header
import io.github.lazydroidhost.design.HeaderButton
import io.github.lazydroidhost.design.Menu
import io.github.lazydroidhost.design.Page
import io.github.lazydroidhost.design.Pose
import io.github.lazydroidhost.design.Symbol
import io.github.lazydroidhost.design.many

private enum class Tab(val title: String, val symbol: Symbol) {
    WEBSITES("Websites", Symbol.WEBSITE),
    STATISTICS("Statistics", Symbol.STATISTICS),
    LOG("Log", Symbol.LOG),
    SETTINGS("Settings", Symbol.SETTINGS),
    PHONES("Phones", Symbol.PHONE),
}

/** Stands for a phone that isn't saved yet where otherwise its ID goes. */
private const val NEW = "new"

/** The whole app: the sections for the phone in use, and the form to connect to one on top of them. */
@Composable
fun AppScreen(app: CompanionApp) {
    val phones by app.store.phones.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.WEBSITES) }
    var form by rememberSaveable { mutableStateOf<String?>(null) }

    val editing = phones.all.firstOrNull { it.id == form }
    if (phones.all.isEmpty() || form == NEW || editing != null) {
        val close = { form = null }.takeIf { phones.all.isNotEmpty() }
        if (close != null) BackHandler(onBack = close)
        return ConnectScreen(app, phones, editing, close) { new ->
            form = null
            if (new) tab = Tab.WEBSITES
        }
    }

    BackHandler(enabled = tab != Tab.WEBSITES) { tab = Tab.WEBSITES }
    val phone = phones.inUse
    // A second tap on a section leads back to its start, for example from one website to all of them.
    var openId by rememberSaveable(phone?.id) { mutableStateOf<String?>(null) }
    var numbersFirst by rememberSaveable(phone?.id) { mutableStateOf(false) }
    var adding by rememberSaveable(phone?.id) { mutableStateOf(false) }
    fun go(to: Tab) {
        if (to == tab) {
            openId = null
            adding = false
        }
        tab = to
    }
    Menu(Tab.entries.map { it.symbol to it.title }, tab.ordinal, { go(Tab.entries[it]) }) {
        when {
            tab == Tab.PHONES || phone == null -> PhonesScreen(app, phones, use = { id ->
                app.store.update { it.using(id) }
                tab = Tab.WEBSITES
            }, edit = { form = it }) { form = NEW }
            // Nothing of one phone may stay on the screen under the name of another.
            else -> key(phone) {
                val remote = rememberRemote(app, phone)
                Dialogs(remote)
                val edit = { form = phone.id }
                val header = @Composable { title: String, pose: Pose -> Header(title, "on ${phone.title}", pose, remote.asleep) }
                when {
                    tab == Tab.STATISTICS -> Page({ header("Statistics", Pose.STATISTICS) }, columns = true) {
                        WithStatus(remote, edit) { status ->
                            StatisticsOf(remote, status, site = null) {
                                openId = it
                                numbersFirst = true
                                tab = Tab.WEBSITES
                            }
                        }
                    }
                    tab == Tab.LOG -> {
                        val scroll = rememberScrollState()
                        Page({ header("Log", Pose.LOG) }, scroll) {
                            OpenNotice(remote)
                            LogView(remote, site = null, days = remote.status?.settings?.appLogDays, scroll, edit)
                        }
                    }
                    tab == Tab.SETTINGS -> Page({ header("Settings", Pose.SETTINGS) }, columns = true) {
                        OwnSettings(app)
                        WithStatus(remote, edit) { SettingsScreen(it, remote) }
                    }
                    adding -> {
                        BackHandler { adding = false }
                        AddScreen(remote, remote.status, { adding = false }) { id ->
                            // Unless the user has gone back in the meantime.
                            if (adding) {
                                openId = id
                                numbersFirst = false
                            }
                            adding = false
                        }
                    }
                    openId != null -> {
                        val id = openId!!
                        // A removal can take a while. By then, another website may be open.
                        val close = { if (openId == id) openId = null }
                        BackHandler(onBack = close)
                        SiteScreen(remote, id, numbersFirst, edit, close)
                    }
                    else -> Page({ PhoneHeader(remote) { Switcher(phones, phone, { id -> app.store.update { it.using(id) } }) { form = NEW } } }, columns = true) {
                        UpdateCard(app)
                        WithStatus(remote, edit) { WebsitesScreen(it, remote, { id ->
                            openId = id
                            numbersFirst = false
                        }) { adding = true } }
                    }
                }
            }
        }
    }
}

/** The phone in use, how it is, and whether its websites should be awake. */
@Composable
private fun PhoneHeader(remote: Remote, switcher: @Composable () -> Unit) {
    val status = remote.status
    val sites = many((status?.sites?.size ?: 0).toLong(), "website")
    Header(
        remote.phone.title,
        when {
            remote.paused -> "Waiting for you to connect"
            remote.problem != null -> if (remote.silent) "Asleep, or out of reach" else "No connection"
            status == null -> "Asking\u2026"
            status.awake == false -> "Asleep. Start to serve $sites."
            else -> "Awake. Serving $sites."
        },
        asleep = remote.asleep,
        buttons = {
            // An older LazyDroidHost doesn't say, and can't do it.
            val awake = status?.awake?.takeIf { !remote.paused && remote.problem == null }
            if (awake == true) HeaderButton("Stop", Symbol.STOP, enabled = !remote.busy) {
                remote.ask("Put the websites on ${remote.phone.title} to sleep?", "Nobody can open them until somebody taps Start, here or on the phone.", "Stop") { remote.change { serve(false) } }
            } else if (awake == false) HeaderButton("Start", Symbol.START, main = true, enabled = !remote.busy) { remote.change { serve(true) } }
            switcher()
        },
    )
}

/** Shows the other phones. */
@Composable
private fun Switcher(phones: Phones, inUse: Phone, use: (String) -> Unit, add: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        HeaderButton("Change phone", Symbol.DOWN, after = true) { open = true }
        DropdownMenu(open, { open = false }) {
            for (phone in phones.all.sortedBy { it.title.lowercase() }) DropdownMenuItem(
                text = { Text(phone.title) },
                trailingIcon = { if (phone.id == inUse.id) Text("In use", color = MaterialTheme.colorScheme.primary) },
                onClick = {
                    open = false
                    use(phone.id)
                },
            )
            HorizontalDivider()
            DropdownMenuItem(text = { Text("Connect to another phone") }, onClick = {
                open = false
                add()
            })
        }
    }
}
