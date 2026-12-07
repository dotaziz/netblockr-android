package io.github.dotaziz.netblockr.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.NoAdultContent
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.dotaziz.netblockr.Catalog
import io.github.dotaziz.netblockr.Config

/** Hooks into the system that the setup screens need. */
interface SetupActions {
    fun allowVpn()
    fun openGuardSettings()
    fun allowAdmin()
    fun openVpnSettings()
    /** Saves the setup; [password] replaces the lock password when not blank. */
    fun save(config: Config, password: String)
    /** Technical mode: shows DNS, lists and raw details. */
    fun setTechnical(on: Boolean)
}

private val IPV4 = Regex("""(\d{1,3}\.){3}\d{1,3}""")
private val IPV6 = Regex("[0-9a-fA-F]{0,4}(:[0-9a-fA-F]{0,4}){2,7}")

private const val MIN_PASSWORD = 4

private enum class Step { Welcome, TurnOn, Block, Dns, Allowed, Lock, Done }

@Composable
fun SetupFlow(initial: Config, protections: Protections, hasPassword: Boolean, actions: SetupActions, onCancel: (() -> Unit)?) {
    val technical = Nb.technical
    val steps = Step.entries.filter {
        when (it) {
            Step.Welcome -> onCancel == null
            Step.Dns, Step.Allowed -> technical
            else -> true
        }
    }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val step = steps[index.coerceIn(steps.indices)]
    var pickedProfile by rememberSaveable { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf(initial.copy(lockMode = Catalog.forcedLockMode ?: initial.lockMode)) }
    var whitelistText by remember { mutableStateOf(initial.whitelist.joinToString("\n")) }
    var customDnsText by remember { mutableStateOf(initial.customDns.joinToString(", ")) }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var confirmSave by remember { mutableStateOf(false) }
    var forward by remember { mutableStateOf(true) }

    val customDns = customDnsText.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val dnsValid = draft.dnsProvider != "custom" || (customDns.isNotEmpty() && customDns.all { IPV4.matches(it) || IPV6.matches(it) })
    val passwordProblem = when {
        draft.lockMode == Catalog.LockMode.NONE -> null
        password.isEmpty() && confirm.isEmpty() ->
            if (draft.lockMode == Catalog.LockMode.PASSWORD && !hasPassword) "Choose a password" else null
        password.length < MIN_PASSWORD -> "Use at least $MIN_PASSWORD characters"
        password != confirm -> "Passwords don't match"
        else -> null
    }
    val finished = draft.copy(
        whitelist = whitelistText.lines().map { it.trim().lowercase().removePrefix("https://").removePrefix("http://").trimEnd('/') }.filter { it.isNotEmpty() },
        customDns = customDns,
        locked = draft.lockMode != Catalog.LockMode.NONE,
        enabled = true,
        setupDone = true,
    )
    val canContinue = when (step) {
        Step.Dns -> dnsValid
        Step.Lock -> passwordProblem == null
        else -> true
    }
    val next: () -> Unit = { forward = true; index++ }
    val back: () -> Unit = { forward = false; index-- }

    BackHandler(enabled = index > 0 || onCancel != null) { if (index > 0) back() else onCancel?.invoke() }

    Column(Modifier.fillMaxSize().background(Nb.colors.canvas)) {
        val numbered = steps.filter { it != Step.Welcome }
        if (step != Step.Welcome) {
            TopBar(numbered.indexOf(step) + 1, numbered.size, onCancel)
        } else {
            Spacer(Modifier.statusBarsPadding())
        }
        AnimatedContent(
            targetState = step,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                (fadeIn(tween(240)) + slideInHorizontally(tween(240)) { if (forward) it / 8 else -it / 8 }) togetherWith fadeOut(tween(120))
            },
            label = "step",
        ) { current ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Nb.gutter).padding(top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                when (current) {
                    Step.Welcome -> Welcome(actions)
                    Step.TurnOn -> TurnOnStep(protections, actions)
                    Step.Block -> BlockStep(draft, pickedProfile, { pickedProfile = it }) { draft = it }
                    Step.Dns -> DnsStep(draft, { draft = it }, customDnsText, { customDnsText = it }, dnsValid)
                    Step.Allowed -> AllowedStep(whitelistText) { whitelistText = it }
                    Step.Lock -> LockStep(
                        draft, { draft = it }, initial.lockMode, protections, actions, hasPassword,
                        password, { password = it }, confirm, { confirm = it }, passwordProblem,
                    )
                    Step.Done -> DoneStep(finished, protections)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(Nb.colors.canvas)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = Nb.gutter, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (index > 0) PillButton("Back", back, Modifier.weight(1f), style = ButtonStyle.Secondary)
            when (step) {
                Step.Welcome -> PillButton("Get started", next, Modifier.weight(1f))
                Step.Done -> PillButton(
                    if (finished.locked) "Finish and lock" else "Finish",
                    { if (finished.locked) confirmSave = true else actions.save(finished, password) },
                    Modifier.weight(if (index > 0) 1.4f else 1f),
                    icon = if (finished.locked) Icons.Rounded.Lock else null,
                )
                else -> PillButton("Next", next, Modifier.weight(1f), enabled = canContinue)
            }
        }
    }

    if (confirmSave) {
        AlertDialog(
            onDismissRequest = { confirmSave = false },
            icon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
            title = { Text("Lock NetBlockr?") },
            text = {
                val withPassword = if (password.isNotEmpty() || hasPassword) ", with your password." else "."
                Text(
                    when {
                        finished.lockMode != Catalog.LockMode.ADB -> "Once locked, NetBlockr can only be changed or switched off with your password."
                        technical -> "Once locked, NetBlockr can only be changed, switched off or removed from a computer over ADB$withPassword"
                        else -> "Once locked, NetBlockr can only be changed, switched off or removed from a computer$withPassword"
                    },
                )
            },
            confirmButton = { PillButton("Lock", { confirmSave = false; actions.save(finished, password) }, compact = true) },
            dismissButton = { TextButton(onClick = { confirmSave = false }) { Text("Not yet") } },
        )
    }
}

/** Step counter, a slim progress bar and, when re-running setup, a close button. */
@Composable
private fun TopBar(current: Int, total: Int, onCancel: (() -> Unit)?) {
    val progress by animateFloatAsState(if (total == 0) 0f else current / total.toFloat(), tween(320), label = "progress")
    Row(
        Modifier.fillMaxWidth().statusBarsPadding()
            .padding(start = Nb.gutter, end = if (onCancel != null) 8.dp else Nb.gutter, top = 8.dp).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Step $current of $total", style = MaterialTheme.typography.labelMedium, color = Nb.colors.inkMuted)
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Nb.colors.surfaceAlt)) {
                Box(Modifier.fillMaxWidth(progress).fillMaxHeight().clip(CircleShape).background(Nb.colors.brand))
            }
        }
        if (onCancel != null) {
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = onCancel) { Icon(Icons.Rounded.Close, "Close setup", tint = Nb.colors.ink) }
        }
    }
}

// Welcome (first run only)

@Composable
private fun Welcome(actions: SetupActions) {
    val maroon = Nb.colors.tone(Tone.Maroon)
    FadeIn(0) {
        Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(Nb.radius.xl)).background(maroon.bg)) {
            Blob(Nb.colors.tone(Tone.Coral).bg, 150.dp, Modifier.align(Alignment.TopEnd).offset(x = 40.dp, y = (-36).dp))
            Blob(Nb.colors.tone(Tone.Sun).bg, 110.dp, Modifier.align(Alignment.BottomStart).offset(x = (-30).dp, y = 34.dp))
            Blob(maroon.border.copy(alpha = 0.35f), 64.dp, Modifier.align(Alignment.BottomEnd).offset(x = (-36).dp, y = (-28).dp))
            Box(
                Modifier.align(Alignment.Center).size(112.dp).clip(CircleShape).background(Nb.colors.card),
                contentAlignment = Alignment.Center,
            ) { Logo(68.dp, Nb.colors.brand) }
        }
    }
    FadeIn(1) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Eyebrow("NetBlockr", icon = Icons.Rounded.Shield)
            Text("Block ads and trackers on every app", style = MaterialTheme.typography.headlineLarge, color = Nb.colors.ink)
            Text("Set up in about a minute. Everything stays on this phone.", style = MaterialTheme.typography.bodyLarge, color = Nb.colors.inkMuted)
        }
    }
    FadeIn(2) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Benefit(Icons.Rounded.Campaign, Tone.Coral, "Ads & trackers", "Gone from apps and websites.")
            Benefit(Icons.Rounded.Public, Tone.Blue, "Websites and social media", "Block the ones you choose.")
            Benefit(Icons.Rounded.Schedule, Tone.Sun, "Schedules", "Decide when sites open and when they don't.")
        }
    }
    FadeIn(3) {
        NbCard {
            SwitchRow(
                "I'm technical", Nb.technical, actions::setTechnical,
                subtitle = "Also set DNS and allowed sites", icon = Icons.Rounded.Code, tone = Tone.Neutral,
            )
        }
    }
}

@Composable
private fun Benefit(icon: ImageVector, tone: Tone, title: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ToneIcon(icon, tone, 44.dp)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Nb.colors.ink)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Nb.colors.inkMuted)
        }
    }
}

// Turn on

@Composable
private fun TurnOnStep(p: Protections, actions: SetupActions) {
    val technical = Nb.technical
    SectionIntro(
        "Turn on protection",
        eyebrow = "Turn on",
        lead = if (technical) "A local VPN that only sees DNS lookups. Nothing is sent to us." else "Your phone asks once. Nothing is sent to us.",
    )
    val tone = if (p.vpn) Tone.Green else Tone.Maroon
    Panel(tone, padding = 24.dp) {
        ToneIcon(if (p.vpn) Icons.Rounded.VerifiedUser else Icons.Rounded.Shield, tone, 52.dp)
        Text(
            when {
                p.vpn -> "NetBlockr can filter"
                technical -> "Grant the VPN permission"
                else -> "Allow NetBlockr to filter"
            },
            style = MaterialTheme.typography.titleLarge, color = Nb.colors.ink,
        )
        Text(
            if (p.vpn) "Protection starts when you finish setup." else "Tap Allow, then OK on the message that appears.",
            style = MaterialTheme.typography.bodyMedium, color = Nb.colors.inkMuted,
        )
        if (!p.vpn) PillButton("Allow", actions::allowVpn, Modifier.fillMaxWidth(), icon = Icons.Rounded.Shield)
    }
    TechnicalOnly {
        NbCard {
            ListRow(
                "Always-on VPN",
                subtitle = if (p.alwaysOn) "On" else "Recommended. In VPN settings, tap the gear next to NetBlockr.",
                icon = Icons.Rounded.PowerSettingsNew, tone = if (p.alwaysOn) Tone.Green else Tone.Neutral,
            ) {
                if (p.alwaysOn) DoneMark() else PillButton("Open", actions::openVpnSettings, style = ButtonStyle.Soft, compact = true)
            }
        }
    }
}

// What to block

/** Friendly presentation of the catalog profiles, gentlest first. */
private class ProfileCard(val id: String, val title: String, val text: String, val icon: ImageVector, val tone: Tone)

private val profileCards = listOf(
    ProfileCard("work", "Ads & trackers only", "Just the essentials. Nothing else changes.", Icons.Rounded.Campaign, Tone.Coral),
    ProfileCard("guest", "Light", "Also blocks gambling.", Icons.Rounded.Person, Tone.Neutral),
    ProfileCard("home", "Home", "Also blocks adult content. Social media stays open.", Icons.Rounded.Home, Tone.Green),
    ProfileCard("focus", "Focus", "Blocks all social media and more.", Icons.Rounded.SelfImprovement, Tone.Sun),
    ProfileCard("kids", "Kids", "The strongest protection, made for children.", Icons.Rounded.ChildCare, Tone.Lavender),
)

@Composable
private fun BlockStep(draft: Config, picked: String?, pick: (String) -> Unit, update: (Config) -> Unit) {
    val technical = Nb.technical
    SectionIntro("What should NetBlockr block?", eyebrow = "Choose", lead = "Pick a starting point. You can change anything later.")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Forced categories can make profiles identical, so only the tapped card (or, before any tap,
        // the first match) is highlighted, and only while the draft still matches it.
        fun matches(id: String) = Catalog.profiles.firstOrNull { it.id == id }?.let { draft.withProfile(it) == draft } ?: false
        val current = picked?.takeIf(::matches) ?: if (picked == null) profileCards.firstOrNull { matches(it.id) }?.id else null
        profileCards.forEach { card ->
            val profile = Catalog.profiles.firstOrNull { it.id == card.id } ?: return@forEach
            val dns = Catalog.dnsProviders.firstOrNull { it.id == profile.dns }?.name ?: profile.dns
            SelectCard(card.title, if (technical) "${card.text} DNS: $dns." else card.text, card.icon, card.tone, card.id == current) {
                pick(card.id)
                update(draft.withProfile(profile))
            }
        }
    }

    Column {
        Kicker("Also block")
        NbCard {
            SwitchRow(
                "Ads & trackers", checked = true, onChange = {}, enabled = false,
                subtitle = "Always on", icon = Icons.Rounded.Campaign, tone = Tone.Coral,
            )
            Catalog.categories.forEach { category ->
                RowDivider()
                SwitchRow(
                    category.label,
                    checked = category.alwaysOn || category.key in draft.categories,
                    onChange = { on -> update(draft.copy(categories = if (on) draft.categories + category.key else draft.categories - category.key)) },
                    enabled = !category.alwaysOn,
                    subtitle = if (category.alwaysOn) "Always on" else category.description,
                    icon = categoryIcon(category.key), tone = Tone.Maroon,
                )
            }
        }
    }

    Column {
        val all = Catalog.sites.map { it.key }.toSet()
        val forced = Catalog.sites.filter { it.alwaysBlocked }.map { it.key }.toSet()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Kicker("Social media", Modifier.padding(top = 8.dp)) }
            if (draft.socialSites.containsAll(all)) {
                PillButton("Clear", { update(draft.copy(socialSites = forced)) }, style = ButtonStyle.Ghost, compact = true)
            } else {
                PillButton("Block all", { update(draft.copy(socialSites = all)) }, style = ButtonStyle.Ghost, compact = true)
            }
        }
        Text(
            "Tap the ones to block.", style = MaterialTheme.typography.bodyMedium, color = Nb.colors.inkMuted,
            modifier = Modifier.padding(start = 4.dp, bottom = 12.dp),
        )
        PillFlow {
            Catalog.sites.forEach { site ->
                val blocked = site.alwaysBlocked || site.key in draft.socialSites
                ChoicePill(
                    site.label, blocked,
                    onClick = { update(draft.copy(socialSites = if (blocked) draft.socialSites - site.key else draft.socialSites + site.key)) },
                    enabled = !site.alwaysBlocked,
                )
            }
        }
    }
}

private fun categoryIcon(key: String) = when (key) {
    "fakenews" -> Icons.Rounded.Newspaper
    "gambling" -> Icons.Rounded.Casino
    "porn" -> Icons.Rounded.NoAdultContent
    else -> Icons.Rounded.Block
}

// Technical only: DNS provider and allowed list

@Composable
private fun DnsStep(draft: Config, update: (Config) -> Unit, customDns: String, setCustomDns: (String) -> Unit, dnsValid: Boolean) {
    SectionIntro("DNS provider", eyebrow = "Technical", tone = Tone.Neutral, lead = "Where allowed lookups are sent.")
    NbCard {
        Catalog.dnsProviders.forEachIndexed { i, provider ->
            if (i > 0) RowDivider(inset = 56.dp)
            val selected = provider.id == draft.dnsProvider
            Row(
                Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) { update(draft.copy(dnsProvider = provider.id)) }
                    .heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = selected, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = Nb.colors.brand))
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(provider.name, style = MaterialTheme.typography.titleSmall, color = Nb.colors.ink)
                    if (provider.servers.isNotEmpty()) {
                        Text(provider.servers.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Nb.colors.inkMuted)
                    }
                }
            }
        }
    }
    if (draft.dnsProvider == "custom") {
        OutlinedTextField(
            value = customDns, onValueChange = setCustomDns, modifier = Modifier.fillMaxWidth(),
            label = { Text("Servers, comma separated") }, placeholder = { Text("9.9.9.9, 149.112.112.112") },
            isError = !dnsValid, supportingText = { if (!dnsValid) Text("Enter IPv4 or IPv6 addresses") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), singleLine = true,
            shape = MaterialTheme.shapes.medium,
        )
    }
}

@Composable
private fun AllowedStep(whitelist: String, setWhitelist: (String) -> Unit) {
    SectionIntro("Allowed list", eyebrow = "Technical", tone = Tone.Neutral, lead = "Domains that are never blocked, one per line.")
    OutlinedTextField(
        value = whitelist, onValueChange = setWhitelist, modifier = Modifier.fillMaxWidth(), minLines = 5,
        placeholder = { Text("example.com\n*.cdn.example.net") },
        supportingText = { Text("Subdomains are included. * matches one label.") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        shape = MaterialTheme.shapes.medium,
    )
}

// Lock

private class LockOption(val mode: String, val title: String, val text: String, val icon: ImageVector)

@Composable
private fun LockStep(
    draft: Config, update: (Config) -> Unit, initialLock: String, p: Protections, actions: SetupActions, hasPassword: Boolean,
    password: String, setPassword: (String) -> Unit, confirm: String, setConfirm: (String) -> Unit, problem: String?,
) {
    val technical = Nb.technical
    val forced = Catalog.forcedLockMode
    SectionIntro("Lock it?", eyebrow = "Lock", lead = "A lock stops NetBlockr being changed or switched off on this phone.")

    val options = listOf(
        LockOption(Catalog.LockMode.NONE, "No lock", "Anyone using this phone can change it.", Icons.Rounded.LockOpen),
        LockOption(Catalog.LockMode.PASSWORD, "Password", "Changes need your password. Good for families.", Icons.Rounded.Password),
        LockOption(
            Catalog.LockMode.ADB, "Computer only",
            if (technical) "Changes only over ADB, plus your password if you set one." else "Only a computer can change or remove it.",
            Icons.Rounded.Computer,
        ),
    ).filter {
        when {
            forced != null -> it.mode == forced
            // Kept visible for someone re-running setup on a computer-locked phone.
            it.mode == Catalog.LockMode.ADB -> technical || initialLock == Catalog.LockMode.ADB
            else -> true
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { o ->
            SelectCard(
                o.title, if (forced != null) "${o.text} Always used on this version." else o.text, o.icon,
                if (o.mode == Catalog.LockMode.NONE) Tone.Neutral else Tone.Maroon, draft.lockMode == o.mode,
                enabled = forced == null,
            ) { update(draft.copy(lockMode = o.mode)) }
        }
    }
    if (draft.lockMode == Catalog.LockMode.NONE) return

    Column {
        Kicker("Password")
        NbCard(padding = PaddingValues(16.dp)) {
            Text(
                when {
                    hasPassword -> "Leave blank to keep your current password."
                    draft.lockMode == Catalog.LockMode.ADB -> "Optional. When set, the computer asks for it too."
                    else -> "You'll need it to change or switch off NetBlockr."
                },
                style = MaterialTheme.typography.bodyMedium, color = Nb.colors.inkMuted, modifier = Modifier.padding(bottom = 8.dp),
            )
            PasswordField(password, setPassword, "Password")
            PasswordField(confirm, setConfirm, "Confirm password", problem)
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.WarningAmber, null, tint = Nb.colors.danger, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("There's no way to reset it. Keep it somewhere safe.", style = MaterialTheme.typography.bodySmall, color = Nb.colors.danger)
            }
        }
    }

    Column {
        Kicker("Make it stick")
        NbCard {
            ListRow(
                "Stop it being switched off",
                subtitle = when {
                    p.guard -> "Done"
                    technical -> "Accessibility guard. Open NetBlockr in the list and turn it on."
                    else -> "Open NetBlockr in the list and turn it on."
                },
                icon = Icons.Rounded.PowerSettingsNew, tone = if (p.guard) Tone.Green else Tone.Maroon,
            ) {
                if (p.guard) DoneMark() else PillButton("Open", actions::openGuardSettings, style = ButtonStyle.Soft, compact = true)
            }
            if (!p.guard) {
                Text(
                    "Greyed out? Go to Settings > Apps > NetBlockr > ⋮ > Allow restricted settings.",
                    style = MaterialTheme.typography.bodySmall, color = Nb.colors.inkMuted,
                    modifier = Modifier.padding(start = 70.dp, end = 16.dp, bottom = 8.dp),
                )
            }
            RowDivider()
            ListRow(
                "Stop it being uninstalled",
                subtitle = when {
                    p.admin -> "Done"
                    technical -> "Device admin. Tap Turn on, then confirm."
                    else -> "Tap Turn on, then confirm."
                },
                icon = Icons.Rounded.DeleteForever, tone = if (p.admin) Tone.Green else Tone.Maroon,
            ) {
                if (p.admin) DoneMark() else PillButton("Turn on", actions::allowAdmin, style = ButtonStyle.Soft, compact = true)
            }
            RowDivider()
            SwitchRow(
                "Close web browsers", draft.blockBrowsers, { update(draft.copy(blockBrowsers = it)) },
                subtitle = "Closes them when they open. Leave off to browse with ads blocked.",
                icon = Icons.Rounded.Web, tone = Tone.Blue,
            )
        }
    }
}

// Done

@Composable
private fun DoneStep(config: Config, p: Protections) {
    val technical = Nb.technical
    SectionIntro(
        if (config.locked) "Ready to lock" else "You're all set",
        eyebrow = "Done", tone = Tone.Green,
        lead = when (config.lockMode) {
            Catalog.LockMode.NONE -> "Finish to turn on protection. You can change anything later."
            Catalog.LockMode.PASSWORD -> "Once locked, changes need your password."
            else -> "Once locked, changes need a computer."
        },
    )
    // The filter only starts on save, so check the permission, not the running service.
    if (!p.vpn || (config.locked && !(p.guard && p.admin))) {
        val missing = buildList {
            if (!p.vpn) add("allow NetBlockr to filter")
            if (config.locked && !p.guard) add("stop it being switched off")
            if (config.locked && !p.admin) add("stop it being uninstalled")
        }
        Panel(Tone.Sun) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.WarningAmber, null, tint = Nb.colors.tone(Tone.Sun).fg)
                Spacer(Modifier.width(10.dp))
                Text("A few steps aren't done", style = MaterialTheme.typography.titleSmall, color = Nb.colors.ink)
            }
            Text(
                "Go back to ${missing.joinToString(", ")}. Without this, NetBlockr is easy to switch off.",
                style = MaterialTheme.typography.bodyMedium, color = Nb.colors.inkSoft,
            )
        }
    }

    val navy = Nb.colors.tone(Tone.Navy)
    Panel(Tone.Navy, padding = 24.dp) {
        val categories = listOf("Ads & trackers") + Catalog.categories.filter { it.alwaysOn || it.key in config.categories }.map { it.label }
        val social = Catalog.sites.filter { it.alwaysBlocked || it.key in config.socialSites }
        SummaryRow(Icons.Rounded.Shield, "Blocking", categories.joinToString(", "))
        SummaryRow(
            Icons.Rounded.Groups, "Social media",
            when (social.size) {
                0 -> "All open"
                Catalog.sites.size -> "All blocked"
                else -> social.joinToString(", ") { it.label }
            },
        )
        SummaryRow(
            if (config.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen, "Lock",
            when (config.lockMode) {
                Catalog.LockMode.PASSWORD -> "Password"
                Catalog.LockMode.ADB -> if (technical) "Computer only (ADB)" else "Computer only"
                else -> "No lock"
            } + if (config.locked && config.blockBrowsers) ", web browsers closed" else "",
        )
        if (technical) {
            val provider = Catalog.dnsProviders.firstOrNull { it.id == config.dnsProvider }?.name ?: config.dnsProvider
            SummaryRow(Icons.Rounded.Dns, "DNS", provider + if (config.dnsProvider == "custom") " (${config.customDns.joinToString()})" else "")
            SummaryRow(Icons.Rounded.CheckCircle, "Allowed list", config.whitelist.joinToString().ifEmpty { "None" })
        }
        Text("Safe search is always on for Google, Bing and DuckDuckGo.", style = MaterialTheme.typography.bodySmall, color = navy.fg.copy(alpha = 0.7f))
    }
    Text(
        "Add schedules and your own websites from the app after you finish.",
        style = MaterialTheme.typography.bodyMedium, color = Nb.colors.inkMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SummaryRow(icon: ImageVector, label: String, value: String) {
    val navy = Nb.colors.tone(Tone.Navy)
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = navy.fg.copy(alpha = 0.8f), modifier = Modifier.padding(top = 2.dp).size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = navy.fg.copy(alpha = 0.7f))
            Text(value, style = MaterialTheme.typography.bodyLarge, color = navy.fg)
        }
    }
}

// Shared bits

/** Big selectable card: icon tile, title, one line, and a radio mark. */
@Composable
private fun SelectCard(
    title: String, text: String, icon: ImageVector, tone: Tone, selected: Boolean,
    enabled: Boolean = true, onClick: () -> Unit,
) {
    val maroon = Nb.colors.tone(Tone.Maroon)
    val shape = RoundedCornerShape(Nb.radius.lg)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (selected) maroon.bg else Nb.colors.card)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) maroon.border else Nb.colors.border, shape)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 72.dp).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToneIcon(icon, tone, 44.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Nb.colors.ink)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Nb.colors.inkMuted)
        }
        Spacer(Modifier.width(12.dp))
        Icon(
            if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
            tint = if (selected) maroon.fg else Nb.colors.inkFaint, modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun DoneMark() {
    Icon(Icons.Rounded.CheckCircle, "Done", tint = Nb.colors.tone(Tone.Green).fg, modifier = Modifier.size(26.dp))
}
