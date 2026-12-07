package io.github.dotaziz.netblockr.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Accessibility
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreTime
import androidx.compose.material.icons.rounded.RemoveModerator
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.dotaziz.netblockr.Catalog
import io.github.dotaziz.netblockr.Schedule
import io.github.dotaziz.netblockr.normalizeDomain
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(state: AppState, actions: AppActions, onTab: (Tab) -> Unit) {
    var blockSite by rememberSaveable { mutableStateOf(false) }
    var unlocking by rememberSaveable { mutableStateOf(false) }
    var confirmLock by rememberSaveable { mutableStateOf(false) }
    val config = state.config
    val needsAttention = state.on && !state.protections.complete(state.locked)
    // Password lock without a stored password can't be undone on the phone, so don't offer it.
    val canLock = config.lockMode == Catalog.LockMode.ADB || (config.lockMode == Catalog.LockMode.PASSWORD && state.hasPassword)

    Column(
        Modifier.fillMaxSize().background(Nb.colors.canvas).verticalScroll(rememberScrollState())
            .statusBarsPadding().padding(horizontal = Nb.gutter).padding(top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        var section = 0
        Header(state.locked)
        FadeIn(section++) { StatusHero(state, needsAttention, actions::setEnabled) }
        if (needsAttention) FadeIn(section++) { NeedsAttention(state, actions) }
        if (state.locked) FadeIn(section++) { LockedCard(state, onUnlock = { unlocking = true }) }
        FadeIn(section++) { Stats(state) { onTab(Tab.Activity) } }
        FadeIn(section++) { RightNow(state.activeSchedules) { onTab(Tab.Schedules) } }
        if (!state.locked) {
            FadeIn(section++) {
                QuickActions(
                    canLock = canLock,
                    onBlockSite = { blockSite = true },
                    onSchedule = { onTab(Tab.Schedules) },
                    onLock = { confirmLock = true },
                )
            }
        }
        TechnicalOnly { FadeIn(section) { Details(state) } }
    }

    if (blockSite) {
        BlockSiteDialog(
            existing = config.blockedDomains,
            onDismiss = { blockSite = false },
            onAdd = { domain ->
                actions.update(config.copy(blockedDomains = config.blockedDomains + domain))
                blockSite = false
            },
        )
    }
    if (unlocking) {
        PasswordDialog(onDismiss = { unlocking = false }) { password ->
            actions.unlock(password).also { if (it) unlocking = false }
        }
    }
    if (confirmLock) {
        LockDialog(
            computer = config.lockMode == Catalog.LockMode.ADB,
            onDismiss = { confirmLock = false },
            onConfirm = { confirmLock = false; actions.lockNow() },
        )
    }
}

@Composable
private fun Header(locked: Boolean) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Logo(26.dp, Nb.colors.brand)
        Spacer(Modifier.width(10.dp))
        Text("NetBlockr", style = MaterialTheme.typography.titleLarge, color = Nb.colors.ink, modifier = Modifier.weight(1f))
        if (locked) Eyebrow("Locked", Tone.Neutral, small = true, icon = Icons.Rounded.Lock)
    }
}

@Composable
private fun StatusHero(state: AppState, needsAttention: Boolean, setEnabled: (Boolean) -> Unit) {
    val (tone, icon, title) = when {
        !state.on -> Triple(Tone.Neutral, Icons.Rounded.RemoveModerator, "Protection is off")
        needsAttention -> Triple(Tone.Sun, Icons.Rounded.GppMaybe, "Needs your attention")
        else -> Triple(Tone.Green, Icons.Rounded.VerifiedUser, "You're protected")
    }
    val lead = when {
        !state.on -> "Ads & trackers are getting through"
        needsAttention -> "One more step to finish"
        else -> "Blocking ads & trackers on every app"
    }
    val p = Nb.colors.tone(tone)
    Panel(tone, padding = 24.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(Nb.colors.card), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = p.fg, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.weight(1f))
            if (!state.locked) NbSwitch(state.on, setEnabled)
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.headlineLarge, color = Nb.colors.ink)
            Text(lead, style = MaterialTheme.typography.bodyLarge, color = Nb.colors.inkMuted)
        }
        if (!state.on && !state.locked) {
            PillButton("Turn on", { setEnabled(true) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Shield)
        }
    }
}

@Composable
private fun NeedsAttention(state: AppState, actions: AppActions) {
    val p = state.protections
    val technical = state.technical
    Column {
        Kicker("Needs attention")
        NbCard {
            val rows = buildList<@Composable () -> Unit> {
                if (!(p.vpn && p.filter)) add {
                    FixRow(
                        title = if (technical) "VPN not running" else "Allow NetBlockr to filter",
                        subtitle = if (technical) "Consent ${yesNo(p.vpn)}, filter ${yesNo(p.filter)}" else "Needed to block ads & trackers",
                        icon = Icons.Rounded.VpnKey, action = "Allow", onClick = actions::allowVpn, mono = technical,
                    )
                }
                if (state.locked && !p.guard) add {
                    FixRow(
                        title = if (technical) "Accessibility guard off" else "Stop it being switched off",
                        subtitle = if (technical) "BlockerService not enabled" else "Turn on NetBlockr in the next screen",
                        icon = Icons.Rounded.Accessibility, action = "Open", onClick = actions::openGuardSettings, mono = technical,
                    )
                }
                if (state.locked && !p.admin) add {
                    FixRow(
                        title = if (technical) "Device admin inactive" else "Stop it being uninstalled",
                        subtitle = if (technical) "AdminReceiver not active" else "Needs your permission",
                        icon = Icons.Rounded.AdminPanelSettings, action = "Allow", onClick = actions::allowAdmin, mono = technical,
                    )
                }
                if (technical && !p.alwaysOn) add {
                    FixRow(
                        title = "Always-on VPN off", subtitle = "Optional, set in system VPN settings",
                        icon = Icons.Rounded.Dns, action = "Open", onClick = actions::openVpnSettings, tone = Tone.Neutral,
                    )
                }
            }
            rows.forEachIndexed { i, row ->
                if (i > 0) RowDivider()
                row()
            }
        }
    }
}

@Composable
private fun FixRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    action: String,
    onClick: () -> Unit,
    tone: Tone = Tone.Sun,
    mono: Boolean = false,
) {
    ListRow(title, subtitle = subtitle, icon = icon, tone = tone, monoSubtitle = mono) {
        PillButton(action, onClick, style = ButtonStyle.Soft, compact = true)
    }
}

@Composable
private fun LockedCard(state: AppState, onUnlock: () -> Unit) {
    val password = state.config.lockMode == Catalog.LockMode.PASSWORD && state.hasPassword
    NbCard {
        if (password) {
            ListRow("Locked", subtitle = "Changes need your password", icon = Icons.Rounded.Lock, tone = Tone.Neutral) {
                PillButton("Unlock", onUnlock, style = ButtonStyle.Secondary, icon = Icons.Rounded.LockOpen, compact = true)
            }
        } else {
            ListRow("Locked from a computer", subtitle = "Changes can only be made from a computer", icon = Icons.Rounded.Lock, tone = Tone.Neutral)
            TechnicalOnly {
                Text(
                    "scripts/setup.sh unlock",
                    Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(Nb.radius.sm)).background(Nb.colors.surfaceAlt).padding(horizontal = 14.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace, color = Nb.colors.inkSoft,
                )
            }
        }
    }
}

@Composable
private fun Stats(state: AppState, onClick: () -> Unit) {
    Column {
        Kicker("Ads & trackers blocked")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val tile = Modifier.weight(1f).clip(RoundedCornerShape(Nb.radius.lg)).clickable(onClick = onClick)
            StatTile("%,d".format(state.adsBlockedToday), "Today", Tone.Coral, tile, icon = Icons.Rounded.Block)
            StatTile("%,d".format(state.adsBlockedThisWeek), "This week", Tone.Neutral, tile, icon = Icons.Rounded.CalendarMonth)
        }
    }
}

@Composable
private fun RightNow(active: List<Schedule>, openSchedules: () -> Unit) {
    Column {
        Kicker("Right now")
        NbCard {
            if (active.isEmpty()) {
                ListRow(
                    "No schedules running", subtitle = "Choose when websites open and close",
                    icon = Icons.Rounded.CalendarMonth, tone = Tone.Sun, onClick = openSchedules,
                )
            } else {
                active.forEachIndexed { i, schedule ->
                    if (i > 0) RowDivider()
                    ListRow(
                        scheduleLine(schedule), subtitle = schedule.name,
                        icon = if (schedule.open) Icons.Rounded.LockOpen else Icons.Rounded.Block, tone = Tone.Sun,
                    )
                }
                RowDivider(inset = 0.dp)
                ListRow("See all schedules", onClick = openSchedules)
            }
        }
    }
}

/** "Instagram open until 20:00", "TikTok, Reddit +1 blocked until 07:00 tomorrow". */
private fun scheduleLine(schedule: Schedule): String {
    val names = schedule.sites.mapNotNull { Catalog.site(it)?.label } + schedule.domains.sorted()
    val what = when {
        names.isEmpty() -> "Websites"
        names.size <= 2 -> names.joinToString()
        else -> "${names.take(2).joinToString()} +${names.size - 2}"
    }
    val now = LocalTime.now().let { it.hour * 60 + it.minute }
    val overnight = schedule.startMinute > schedule.endMinute && now >= schedule.startMinute
    val until = time(schedule.endMinute) + if (overnight) " tomorrow" else ""
    return "$what ${if (schedule.open) "open" else "blocked"} until $until"
}

@Composable
private fun QuickActions(canLock: Boolean, onBlockSite: () -> Unit, onSchedule: () -> Unit, onLock: () -> Unit) {
    Column {
        Kicker("Quick actions")
        NbCard {
            ListRow("Block a website", icon = Icons.Rounded.Block, tone = Tone.Lavender, onClick = onBlockSite)
            RowDivider()
            ListRow("Add a schedule", icon = Icons.Rounded.MoreTime, tone = Tone.Sun, onClick = onSchedule)
            if (canLock) {
                RowDivider()
                ListRow("Lock now", icon = Icons.Rounded.Lock, tone = Tone.Maroon, onClick = onLock)
            }
        }
    }
}

@Composable
private fun Details(state: AppState) {
    val dns = state.config.dnsProvider.let { id ->
        if (id == "custom") "Custom (${state.config.customDns.joinToString().ifEmpty { "none" }})"
        else Catalog.dnsProviders.firstOrNull { it.id == id }?.name ?: id
    }
    val updated = if (state.listsUpdated == 0L) "Never" else UPDATED.format(Instant.ofEpochMilli(state.listsUpdated).atZone(ZoneId.systemDefault()))
    Column {
        Kicker("Details")
        NbCard {
            ListRow("Domains on blocklists", icon = Icons.Rounded.Storage, tone = Tone.Neutral, value = "%,d".format(state.domains))
            RowDivider()
            ListRow("Lists updated", icon = Icons.Rounded.Update, tone = Tone.Neutral, value = updated)
            RowDivider()
            ListRow("DNS provider", subtitle = dns, icon = Icons.Rounded.Dns, tone = Tone.Neutral)
            RowDivider()
            ListRow("Always-on VPN", icon = Icons.Rounded.VpnKey, tone = Tone.Neutral, value = if (state.protections.alwaysOn) "On" else "Off")
        }
    }
}

private val UPDATED = DateTimeFormatter.ofPattern("d MMM, HH:mm")

private fun yesNo(value: Boolean) = if (value) "yes" else "no"

@Composable
private fun BlockSiteDialog(existing: List<String>, onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val submit = {
        val domain = normalizeDomain(text)
        error = when {
            domain == null -> "That doesn't look like a website"
            domain in existing -> "Already blocked"
            else -> null
        }
        if (domain != null && error == null) onAdd(domain)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Block, null) },
        title = { Text("Block a website") },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it; error = null }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("example.com") }, isError = error != null, supportingText = error?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                shape = MaterialTheme.shapes.medium,
            )
        },
        confirmButton = { PillButton("Block", submit, enabled = text.isNotBlank(), compact = true) },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun LockDialog(computer: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Lock, null) },
        title = { Text("Lock now?") },
        text = { Text(if (computer) "After this, changes can only be made from a computer." else "After this, changes need your password.") },
        confirmButton = { PillButton("Lock", onConfirm, compact = true) },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
