package io.github.dotaziz.netblockr.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.NoAdultContent
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.dotaziz.netblockr.BuildConfig
import io.github.dotaziz.netblockr.Catalog
import io.github.dotaziz.netblockr.Config
import io.github.dotaziz.netblockr.normalizeDomain
import java.text.DateFormat
import java.util.Date

private const val SOURCE_URL = "https://github.com/dotaziz/netblockr-android"
private const val DESKTOP_URL = "https://github.com/dotaziz/netblockr"

private enum class SettingsPage { Main, Social }

@Composable
fun SettingsScreen(state: AppState, actions: AppActions) {
    var page by rememberSaveable { mutableStateOf(SettingsPage.Main) }
    when (page) {
        SettingsPage.Main -> SettingsMain(state, actions) { page = SettingsPage.Social }
        SettingsPage.Social -> {
            BackHandler { page = SettingsPage.Main }
            SocialPage(state, actions) { page = SettingsPage.Main }
        }
    }
}

@Composable
private fun SettingsMain(state: AppState, actions: AppActions, openSocial: () -> Unit) {
    val config = state.config
    val editable = !state.locked
    val save: (Config) -> Unit = { if (editable) actions.update(it) }
    var section = 0

    ScreenColumn("Settings", subtitle = if (state.locked) "Locked. Unlock to make changes." else null) {
        FadeIn(section++) { BlockSection(config, editable, save, openSocial) }
        FadeIn(section++) {
            DomainListSection(
                kicker = "Your blocked websites",
                icon = Icons.Rounded.Language,
                tone = Tone.Lavender,
                entries = config.blockedDomains,
                emptyText = "No websites added yet",
                placeholder = "example.com",
                addLabel = "Block",
                editable = editable,
                validate = { normalizeDomain(it)?.let(Result.Companion::success) ?: Result.failure(Exception("That doesn't look like a website")) },
                onChange = { save(config.copy(blockedDomains = it)) },
            )
        }
        FadeIn(section++) {
            val technical = state.technical
            DomainListSection(
                kicker = "Always allowed",
                icon = Icons.Rounded.CheckCircle,
                tone = Tone.Green,
                entries = config.whitelist,
                emptyText = "Nothing here yet",
                placeholder = if (technical) "example.com or *.example.com" else "example.com",
                addLabel = "Allow",
                editable = editable,
                hint = if (technical) "* matches one part of a name: *.example.com covers cdn.example.com" else null,
                validate = { input -> if (technical) validateAllowEntry(input) else normalizeDomain(input)?.let(Result.Companion::success) ?: Result.failure(Exception("That doesn't look like a website")) },
                onChange = { save(config.copy(whitelist = it)) },
            )
        }
        FadeIn(section++) { LockSection(state, actions, save) }
        FadeIn(section++) {
            Column {
                Kicker("Display")
                NbCard {
                    SwitchRow(
                        "Technical mode", state.technical, actions::setTechnical,
                        subtitle = "Show domains, DNS and lists", icon = Icons.Rounded.Code, tone = Tone.Neutral,
                    )
                }
            }
        }
        TechnicalOnly {
            FadeIn(section++) { DnsSection(config, editable, save) }
        }
        TechnicalOnly {
            FadeIn(section++) { ListsSection(state, actions) }
        }
        TechnicalOnly {
            FadeIn(section++) { SystemSection(state.protections, actions) }
        }
        TechnicalOnly {
            FadeIn(section++) { ComputerSection() }
        }
        FadeIn(section) { GeneralSection(state, actions) }
    }
}

// What to block

@Composable
private fun BlockSection(config: Config, editable: Boolean, save: (Config) -> Unit, openSocial: () -> Unit) {
    Column {
        Kicker("What to block")
        NbCard {
            SwitchRow(
                "Ads & trackers", checked = true, onChange = {}, enabled = false,
                subtitle = "Always on", icon = Icons.Rounded.Block, tone = Tone.Coral,
            )
            Catalog.categories.forEach { category ->
                RowDivider()
                val fixed = category.alwaysOn
                SwitchRow(
                    category.label,
                    checked = fixed || category.key in config.categories,
                    onChange = { on ->
                        save(config.copy(categories = if (on) config.categories + category.key else config.categories - category.key))
                    },
                    enabled = editable && !fixed,
                    subtitle = if (fixed) "Always on" else category.description,
                    icon = categoryIcon(category.key), tone = Tone.Maroon,
                )
            }
            RowDivider()
            val blocked = Catalog.sites.count { it.alwaysBlocked || it.key in config.socialSites }
            ListRow(
                "Social media",
                subtitle = when (blocked) {
                    0 -> "All allowed"
                    Catalog.sites.size -> "All blocked"
                    else -> "$blocked of ${Catalog.sites.size} blocked"
                },
                icon = Icons.Rounded.Forum, tone = Tone.Blue, onClick = openSocial,
            )
        }
    }
}

private fun categoryIcon(key: String): ImageVector = when (key) {
    "fakenews" -> Icons.Rounded.Newspaper
    "gambling" -> Icons.Rounded.Casino
    "porn" -> Icons.Rounded.NoAdultContent
    else -> Icons.Rounded.Block
}

@Composable
private fun SocialPage(state: AppState, actions: AppActions, onBack: () -> Unit) {
    val config = state.config
    val editable = !state.locked
    val fixed = Catalog.sites.filter { it.alwaysBlocked }.map { it.key }.toSet()
    ScreenColumn("Social media", subtitle = "Blocked sites stay closed in every app and browser.", onBack = onBack) {
        if (editable) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(
                    "Block all", { actions.update(config.copy(socialSites = Catalog.sites.map { it.key }.toSet())) },
                    style = ButtonStyle.Soft, compact = true,
                )
                PillButton("Allow all", { actions.update(config.copy(socialSites = fixed)) }, style = ButtonStyle.Secondary, compact = true)
            }
        }
        NbCard {
            Catalog.sites.forEachIndexed { i, site ->
                if (i > 0) RowDivider(inset = 16.dp)
                val always = site.alwaysBlocked
                SwitchRow(
                    site.label,
                    checked = always || site.key in config.socialSites,
                    onChange = { on ->
                        actions.update(config.copy(socialSites = if (on) config.socialSites + site.key else config.socialSites - site.key))
                    },
                    enabled = editable && !always,
                    subtitle = if (always) "Always blocked" else null,
                )
            }
        }
    }
}

// Website lists

private val GLOB = Regex("""[a-z0-9*]([a-z0-9*-]*[a-z0-9*])?(\.[a-z0-9*]([a-z0-9*-]*[a-z0-9*])?)+""")

/** Technical mode: a plain domain, or a pattern where `*` stands for one part of a name. */
private fun validateAllowEntry(input: String): Result<String> {
    val text = input.trim().lowercase()
    if ('*' !in text) return normalizeDomain(text)?.let { Result.success(it) } ?: Result.failure(Exception("Not a valid domain"))
    return if (GLOB.matches(text) && text.replace("*", "").replace(".", "").isNotEmpty()) Result.success(text)
    else Result.failure(Exception("Not a valid pattern. Try *.example.com"))
}

@Composable
private fun DomainListSection(
    kicker: String,
    icon: ImageVector,
    tone: Tone,
    entries: List<String>,
    emptyText: String,
    placeholder: String,
    addLabel: String,
    editable: Boolean,
    validate: (String) -> Result<String>,
    onChange: (List<String>) -> Unit,
    hint: String? = null,
) {
    var input by rememberSaveable(kicker) { mutableStateOf("") }
    var error by remember(kicker) { mutableStateOf<String?>(null) }
    fun add() {
        validate(input).fold(
            onSuccess = { entry ->
                if (entry in entries) error = "Already on the list"
                else {
                    onChange(entries + entry)
                    input = ""
                    error = null
                }
            },
            onFailure = { error = it.message },
        )
    }

    Column {
        Kicker(kicker)
        NbCard {
            if (entries.isEmpty()) {
                Text(
                    emptyText, Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.bodyMedium, color = Nb.colors.inkMuted,
                )
            }
            entries.forEachIndexed { i, entry ->
                if (i > 0) RowDivider()
                ListRow(entry, icon = icon, tone = tone) {
                    if (editable) {
                        IconButton(onClick = { onChange(entries - entry) }) {
                            Icon(Icons.Rounded.Close, "Remove $entry", tint = Nb.colors.inkMuted)
                        }
                    }
                }
            }
            if (editable) {
                if (entries.isNotEmpty()) RowDivider(inset = 0.dp)
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it; error = null },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(placeholder) },
                        singleLine = true,
                        isError = error != null,
                        supportingText = (error ?: hint)?.let { { Text(it) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (input.isNotBlank()) add() }),
                        shape = MaterialTheme.shapes.medium,
                    )
                    PillButton(addLabel, ::add, icon = Icons.Rounded.Add, enabled = input.isNotBlank(), compact = true, style = ButtonStyle.Soft)
                }
            }
        }
    }
}

// Lock & protection

@Composable
private fun LockSection(state: AppState, actions: AppActions, save: (Config) -> Unit) {
    val config = state.config
    var askPassword by remember { mutableStateOf(false) }
    val (title, subtitle) = when (config.lockMode) {
        Catalog.LockMode.PASSWORD -> "Password lock" to "Changes and switching off need your password"
        Catalog.LockMode.ADB -> "Computer lock" to "Changes need the computer it was set up with"
        else -> "No lock" to "Anyone with this phone can change it"
    }
    val canUnlock = state.locked && config.lockMode == Catalog.LockMode.PASSWORD && state.hasPassword

    Column {
        Kicker("Lock & protection")
        NbCard {
            ListRow(
                title, subtitle = subtitle,
                icon = if (state.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                tone = if (state.locked) Tone.Green else Tone.Neutral,
                value = when {
                    config.lockMode == Catalog.LockMode.NONE -> null
                    state.locked -> "Locked"
                    else -> "Unlocked"
                },
            )
            val showLockNow = config.lockMode != Catalog.LockMode.NONE && !state.locked
            if (showLockNow || canUnlock || !state.locked) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 70.dp, end = 16.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (showLockNow) PillButton("Lock now", actions::lockNow, icon = Icons.Rounded.Lock, compact = true)
                    if (canUnlock) PillButton("Unlock", { askPassword = true }, icon = Icons.Rounded.LockOpen, compact = true)
                    if (!state.locked) PillButton("Change lock", actions::runSetup, style = ButtonStyle.Secondary, compact = true)
                }
            }
            if (state.locked && config.lockMode == Catalog.LockMode.ADB) {
                Column(Modifier.padding(start = 70.dp, end = 16.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "To make changes, connect this phone to the computer it was set up with.",
                        style = MaterialTheme.typography.bodySmall, color = Nb.colors.inkMuted,
                    )
                    TechnicalOnly {
                        Text("scripts/setup.sh unlock", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = Nb.colors.ink)
                    }
                }
            }
            RowDivider()
            SwitchRow(
                "Close web browsers while locked", config.blockBrowsers, { save(config.copy(blockBrowsers = it)) },
                subtitle = "Apps still work", icon = Icons.Rounded.Public, tone = Tone.Sun, enabled = !state.locked,
            )
            RowDivider()
            ProtectionRow(
                "Can't be switched off", "Stops it being turned off in Settings", state.protections.guard,
                Icons.Rounded.PowerSettingsNew, actions::openGuardSettings,
            )
            RowDivider()
            ProtectionRow(
                "Can't be uninstalled", "Stops it being removed from this phone", state.protections.admin,
                Icons.Rounded.AdminPanelSettings, actions::allowAdmin,
            )
        }
    }
    if (askPassword) {
        PasswordDialog(onDismiss = { askPassword = false }) { password ->
            actions.unlock(password).also { if (it) askPassword = false }
        }
    }
}

@Composable
private fun ProtectionRow(title: String, subtitle: String, on: Boolean, icon: ImageVector, fix: () -> Unit) {
    ListRow(title, subtitle = subtitle, icon = icon, tone = if (on) Tone.Green else Tone.Sun) {
        if (on) StateValue(true, "On") else PillButton("Turn on", fix, compact = true, style = ButtonStyle.Soft)
    }
}

/** A short yes/no value with a matching icon. */
@Composable
private fun StateValue(ok: Boolean, label: String) {
    val tone = Nb.colors.tone(if (ok) Tone.Green else Tone.Sun)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Error, null, tint = tone.fg, modifier = Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = tone.fg)
    }
}

// Technical sections

private val IPV4 = Regex("""(\d{1,3}\.){3}\d{1,3}""")
private val IPV6 = Regex("[0-9a-fA-F]{0,4}(:[0-9a-fA-F]{0,4}){2,7}")

private fun validIp(text: String) =
    (IPV4.matches(text) && text.split('.').all { (it.toIntOrNull() ?: 256) <= 255 }) || IPV6.matches(text)

@Composable
private fun DnsSection(config: Config, editable: Boolean, save: (Config) -> Unit) {
    var servers by rememberSaveable { mutableStateOf(config.customDns.joinToString(", ")) }
    val parsed = servers.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val valid = parsed.isNotEmpty() && parsed.all(::validIp)
    Column {
        Kicker("DNS")
        NbCard {
            Catalog.dnsProviders.forEachIndexed { i, provider ->
                if (i > 0) RowDivider(inset = 16.dp)
                val selected = config.dnsProvider == provider.id
                ListRow(
                    provider.name,
                    subtitle = provider.servers.joinToString(", ").ifEmpty { null },
                    monoSubtitle = true,
                    onClick = if (editable && !selected) ({ save(config.copy(dnsProvider = provider.id)) }) else null,
                    showChevron = false,
                ) {
                    RadioButton(
                        selected = selected, onClick = null, enabled = editable,
                        colors = RadioButtonDefaults.colors(selectedColor = Nb.colors.brand),
                    )
                }
            }
            if (config.dnsProvider == "custom") {
                RowDivider(inset = 0.dp)
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = servers, onValueChange = { servers = it }, modifier = Modifier.fillMaxWidth(),
                        label = { Text("Servers") }, placeholder = { Text("9.9.9.9, 2620:fe::fe") }, singleLine = true,
                        enabled = editable,
                        isError = servers.isNotBlank() && !valid,
                        supportingText = { Text(if (servers.isNotBlank() && !valid) "Use IPv4 or IPv6 addresses, separated by commas" else "Current: ${config.customDns.joinToString().ifEmpty { "none, Quad9 is used" }}") },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        shape = MaterialTheme.shapes.medium,
                    )
                    if (editable) {
                        PillButton(
                            "Save servers", { save(config.copy(customDns = parsed)) },
                            enabled = valid && parsed != config.customDns, compact = true, style = ButtonStyle.Soft,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListsSection(state: AppState, actions: AppActions) {
    Column {
        Kicker("Blocklists")
        NbCard {
            ListRow("Main list", subtitle = "StevenBlack hosts", icon = Icons.Rounded.FilterList, tone = Tone.Coral) {
                Text(Catalog.listName(state.config.categories), style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace, color = Nb.colors.inkMuted)
            }
            RowDivider()
            ListRow("Domains blocked", icon = Icons.Rounded.Block, tone = Tone.Coral, value = "%,d".format(state.domains))
            RowDivider()
            ListRow(
                "Last updated", icon = Icons.Rounded.Refresh, tone = Tone.Neutral,
                value = if (state.listsUpdated > 0) DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(state.listsUpdated)) else "Never",
            )
            Row(Modifier.padding(start = 70.dp, end = 16.dp, bottom = 12.dp)) {
                PillButton("Update now", actions::refreshLists, icon = Icons.Rounded.Refresh, compact = true, style = ButtonStyle.Soft)
            }
        }
    }
}

@Composable
private fun SystemSection(p: Protections, actions: AppActions) {
    Column {
        Kicker("System")
        NbCard {
            listOf(
                "Filter permission (VPN)" to p.vpn,
                "Filter running" to p.filter,
                "Always-on VPN" to p.alwaysOn,
                "Guard (accessibility service)" to p.guard,
                "Device admin" to p.admin,
            ).forEachIndexed { i, (label, ok) ->
                if (i > 0) RowDivider(inset = 16.dp)
                ListRow(label) { StateValue(ok, if (ok) "Yes" else "No") }
            }
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                PillButton("VPN settings", actions::openVpnSettings, icon = Icons.Rounded.Tune, compact = true, style = ButtonStyle.Secondary)
            }
        }
    }
}

private val COMMANDS = listOf(
    "scripts/setup.sh unlock" to "reopen the setup (asks for the password)",
    "scripts/setup.sh lock" to "lock again",
    "scripts/setup.sh off" to "switch off (asks for the password); on to switch back",
    "scripts/setup.sh browsers-block" to "close web browsers (browsers-allow to undo)",
    "scripts/setup.sh status" to "current setup",
    "scripts/setup.sh log" to "recent activity",
    "scripts/setup.sh open" to "open the app",
    "scripts/remove.sh" to "uninstall (asks for the password)",
)

@Composable
private fun ComputerSection() {
    Column {
        Kicker("Computer control")
        NbCard(padding = PaddingValues(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ToneIcon(Icons.Rounded.Terminal, Tone.Neutral)
                Text("Over ADB, from the repository", style = MaterialTheme.typography.titleSmall, color = Nb.colors.ink)
            }
            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                COMMANDS.forEach { (command, what) ->
                    Column {
                        Text(command, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace, color = Nb.colors.ink)
                        Text(what, style = MaterialTheme.typography.bodySmall, color = Nb.colors.inkMuted)
                    }
                }
            }
        }
    }
}

// General

@Composable
private fun GeneralSection(state: AppState, actions: AppActions) {
    val context = LocalContext.current
    fun open(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            .onFailure { Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show() }
    }
    Column {
        Kicker("General")
        NbCard {
            if (!state.locked) {
                ListRow("Run setup again", subtitle = "Walk through the steps from the start", icon = Icons.Rounded.RestartAlt, tone = Tone.Maroon, onClick = actions::runSetup)
                RowDivider()
            }
            ListRow("Version", icon = Icons.Rounded.Info, tone = Tone.Neutral, value = BuildConfig.VERSION_NAME)
            RowDivider()
            ListRow("Source code", subtitle = "Open source on GitHub", icon = Icons.Rounded.Code, tone = Tone.Neutral, onClick = { open(SOURCE_URL) })
            RowDivider()
            ListRow("Desktop version", subtitle = "For Linux, macOS and Windows", icon = Icons.Rounded.Computer, tone = Tone.Neutral, onClick = { open(DESKTOP_URL) })
        }
    }
}
