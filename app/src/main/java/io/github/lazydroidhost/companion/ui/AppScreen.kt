package io.github.lazydroidhost.companion.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.lazydroidhost.companion.CompanionApp
import io.github.lazydroidhost.companion.R
import io.github.lazydroidhost.companion.data.Phone
import io.github.lazydroidhost.companion.data.Phones

private enum class Tab(val title: String, @param:DrawableRes val icon: Int) {
    WEBSITES("Websites", R.drawable.ic_websites),
    LOG("Log", R.drawable.ic_log),
    SETTINGS("Settings", R.drawable.ic_settings),
    PHONES("Phones", R.drawable.ic_phones),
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
    // An unfolded device or a tablet has more room at the side than at the bottom.
    val wide = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } >= 600.dp
    // A second tap on a section leads back to its start, for example from one website to all of them.
    var openId by rememberSaveable(phone?.id) { mutableStateOf<String?>(null) }
    var adding by rememberSaveable(phone?.id) { mutableStateOf(false) }
    fun go(to: Tab) {
        if (to == tab) {
            openId = null
            adding = false
        }
        tab = to
    }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (!wide) NavigationBar {
                for (one in Tab.entries) NavigationBarItem(one == tab, { go(one) }, { Icon(painterResource(one.icon), null) }, label = { Text(one.title, maxLines = 1) })
            }
        },
    ) { padding ->
        Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            if (wide) NavigationRail {
                for (one in Tab.entries) NavigationRailItem(one == tab, { go(one) }, { Icon(painterResource(one.icon), null) }, label = { Text(one.title, maxLines = 1) })
            }
            // The menu only takes the side. The page itself has to stay clear of the status bar and the taskbar.
            Box(if (wide) Modifier.weight(1f).consumeWindowInsets(NavigationRailDefaults.windowInsets.only(WindowInsetsSides.Horizontal)) else Modifier.weight(1f)) {
                when {
                    tab == Tab.PHONES || phone == null -> PhonesScreen(app, phones, use = { id ->
                        app.store.update { it.using(id) }
                        tab = Tab.WEBSITES
                    }, edit = { form = it }) { form = NEW }
                    // Nothing of one phone may stay on the screen under the name of another.
                    else -> key(phone) {
                        val remote = rememberRemote(app, phone)
                        Dialogs(remote)
                        val switcher = @Composable { Switcher(phones, phone, { id -> app.store.update { it.using(id) } }) { form = NEW } }
                        val edit = { form = phone.id }
                        when {
                            tab == Tab.LOG -> {
                                val scroll = rememberScrollState()
                                Page(switcher, scroll = scroll) { LogView(remote.client, site = null, days = remote.status?.settings?.appLogDays, scroll) }
                            }
                            tab == Tab.SETTINGS -> Page(switcher) { WithStatus(remote, edit) { SettingsScreen(it, remote) } }
                            adding -> {
                                BackHandler { adding = false }
                                AddScreen(remote, { adding = false }) { id ->
                                    // Unless the user has gone back in the meantime.
                                    if (adding) openId = id
                                    adding = false
                                }
                            }
                            openId != null -> {
                                val id = openId!!
                                // A removal can take a while. By then, another website may be open.
                                val close = { if (openId == id) openId = null }
                                BackHandler(onBack = close)
                                SiteScreen(remote, id, edit, close)
                            }
                            else -> Page(switcher) { WithStatus(remote, edit) { WebsitesScreen(it, phone, { id -> openId = id }) { adding = true } } }
                        }
                    }
                }
            }
        }
    }
}

/** The name of the phone in use. A tap shows the others. */
@Composable
private fun Switcher(phones: Phones, inUse: Phone, use: (String) -> Unit, add: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.clickable(onClickLabel = "Choose another phone", role = Role.DropdownList) { open = true }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(inUse.title, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(painterResource(R.drawable.ic_down), null)
        }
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
