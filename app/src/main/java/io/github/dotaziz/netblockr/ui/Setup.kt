package io.github.dotaziz.netblockr.ui

import androidx.compose.animation.AnimatedContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.dotaziz.netblockr.Catalog
import io.github.dotaziz.netblockr.Config
import io.github.dotaziz.netblockr.Schedule

/** Hooks into the system that the setup screens need. */
interface SetupActions {
    fun allowVpn()
    fun openGuardSettings()
    fun allowAdmin()
    fun openVpnSettings()
    /** Saves the setup; [password] replaces the lock password when not blank. */
    fun save(config: Config, password: String)
}

private val IPV4 = Regex("""(\d{1,3}\.){3}\d{1,3}""")
private val IPV6 = Regex("[0-9a-fA-F]{0,4}(:[0-9a-fA-F]{0,4}){2,7}")

private const val MIN_PASSWORD = 4

private enum class Step(val title: String) {
    Welcome(""), Filter("Filtering"), Profile("Profile"), Blocklists("Blocklists"), Social("Social media"),
    Schedules("Schedules"), Dns("Whitelist & DNS"), Lock("Lock"), Review("Review"),
}

@Composable
fun SetupFlow(initial: Config, protections: Protections, hasPassword: Boolean, actions: SetupActions, onCancel: (() -> Unit)?) {
    val steps = Step.entries.let { if (onCancel != null) it - Step.Welcome else it }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val step = steps[index]
    var draft by remember { mutableStateOf(initial.copy(lockMode = Catalog.forcedLockMode ?: initial.lockMode)) }
    var whitelistText by remember { mutableStateOf(initial.whitelist.joinToString("\n")) }
    var customDnsText by remember { mutableStateOf(initial.customDns.joinToString(", ")) }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var confirmSave by remember { mutableStateOf(false) }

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

    BackHandler(enabled = index > 0 || onCancel != null) { if (index > 0) index-- else onCancel?.invoke() }

    Column(Modifier.fillMaxSize()) {
        if (step == Step.Welcome) {
            BrandHeader("Your phone, your rules.", large = true)
        } else {
            BrandHeader("Step $index of ${steps.size - 1} · ${step.title}") {
                if (onCancel != null) TextButton(onClick = onCancel) { Text("Cancel", color = androidx.compose.ui.graphics.Color.White) }
            }
            LinearProgressIndicator(progress = { index / (steps.size - 1f) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp))
        }
        AnimatedContent(targetState = step, modifier = Modifier.weight(1f), label = "step") { current ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (current) {
                    Step.Welcome -> Welcome()
                    Step.Filter -> FilterPermissionStep(protections, actions)
                    Step.Profile -> ProfileStep(draft) { draft = it }
                    Step.Blocklists -> BlocklistStep(draft) { draft = it }
                    Step.Social -> SocialStep(draft) { draft = it }
                    Step.Schedules -> ScheduleStep(draft) { draft = it }
                    Step.Dns -> FilterStep(draft, { draft = it }, whitelistText, { whitelistText = it }, customDnsText, { customDnsText = it }, dnsValid)
                    Step.Lock -> LockStep(draft, { draft = it }, protections, actions, hasPassword, password, { password = it }, confirm, { confirm = it }, passwordProblem)
                    Step.Review -> ReviewStep(finished, protections)
                }
            }
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (index > 0) OutlinedButton(onClick = { index-- }, modifier = Modifier.weight(1f).height(52.dp)) { Text("Back") }
            when (step) {
                Step.Welcome -> Button(onClick = { index++ }, modifier = Modifier.weight(1f).height(52.dp)) { Text("Get started") }
                Step.Review -> Button(onClick = { if (finished.locked) confirmSave = true else actions.save(finished, password) }, modifier = Modifier.weight(1f).height(52.dp)) {
                    if (finished.locked) {
                        Icon(Icons.Filled.Lock, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Save and lock")
                    } else Text("Save")
                }
                else -> Button(onClick = { index++ }, enabled = canContinue, modifier = Modifier.weight(1f).height(52.dp)) { Text("Next") }
            }
        }
    }

    if (confirmSave) {
        AlertDialog(
            onDismissRequest = { confirmSave = false },
            icon = { Icon(Icons.Filled.Lock, contentDescription = null) },
            title = { Text("Lock this setup?") },
            text = {
                Text(
                    if (finished.lockMode == Catalog.LockMode.ADB) "Once locked, NetBlockr can only be changed, switched off or removed from a computer over ADB" +
                        (if (password.isNotEmpty() || hasPassword) ", with your password." else ".")
                    else "Once locked, NetBlockr can only be changed or switched off with your password.",
                )
            },
            confirmButton = { Button(onClick = { confirmSave = false; actions.save(finished, password) }) { Text("Lock") } },
            dismissButton = { TextButton(onClick = { confirmSave = false }) { Text("Not yet") } },
        )
    }
}

@Composable
private fun StepHeader(title: String, description: String) {
    Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
    Text(description, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Welcome() {
    Text(
        "Block ads, malware, adult content and the social media you choose, across every app on this phone.",
        style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
    )
    Feature(Icons.Filled.Home, "Whole-phone filtering", "Works in every app and browser, using the StevenBlack lists.")
    Feature(Icons.Filled.Face, "Made for families", "Ready-made profiles, schedules and an activity log you can check.")
    Feature(Icons.Filled.Lock, "Locks the way you want", "No lock, a password lock, or a lock only a computer can undo.")
    Feature(Icons.Filled.CheckCircle, "Private by design", "No accounts, no tracking. Only DNS lookups pass through NetBlockr.")
}

@Composable
private fun Feature(icon: ImageVector, title: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(48.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(12.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FilterPermissionStep(p: Protections, actions: SetupActions) {
    StepHeader("Turn on filtering", "NetBlockr filters with a local VPN that only handles DNS lookups. Nothing is sent to us.")
    SectionCard(null) {
        RequirementRow("Filter", "Allow NetBlockr's local VPN.", p.vpn && p.filter, if (p.vpn) null else "Allow", actions::allowVpn)
        HorizontalDivider()
        RequirementRow(
            "Always-on VPN (recommended)",
            "Starts the filter when the phone starts. In VPN settings, tap the gear next to NetBlockr and turn on Always-on VPN.",
            p.alwaysOn, "Open", actions::openVpnSettings,
        )
    }
}

@Composable
private fun ProfileStep(draft: Config, update: (Config) -> Unit) {
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    StepHeader("Pick a starting point", "A profile fills in the next steps for you. You can still change anything after.")
    Catalog.profiles.forEach { profile ->
        val selected = chosen == profile.id
        Card(
            onClick = { chosen = profile.id; update(draft.withProfile(profile)) },
            shape = MaterialTheme.shapes.extraLarge,
            border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
            colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(profile.name, style = MaterialTheme.typography.titleMedium)
                    Text(profile.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                RadioButton(selected = selected, onClick = null)
            }
        }
    }
    Text("Skip this to set everything yourself.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun LockStep(
    draft: Config, update: (Config) -> Unit, p: Protections, actions: SetupActions, hasPassword: Boolean,
    password: String, setPassword: (String) -> Unit, confirm: String, setConfirm: (String) -> Unit, problem: String?,
) {
    StepHeader("How firmly should it lock?", "Locking stops NetBlockr being changed, switched off or uninstalled on this phone.")
    val forced = Catalog.forcedLockMode != null
    listOf(
        Triple(Catalog.LockMode.NONE, "No lock", "Anyone using this phone can switch NetBlockr off or change it."),
        Triple(Catalog.LockMode.PASSWORD, "Password lock", "Changing or switching off needs your password. Good for parents."),
        Triple(Catalog.LockMode.ADB, "Computer lock", "Only a computer with ADB can change or remove it, plus your password if you set one. The strongest option."),
    ).forEach { (mode, title, text) ->
        if (forced && mode != Catalog.forcedLockMode) return@forEach
        val selected = draft.lockMode == mode
        Card(
            onClick = { if (!forced) update(draft.copy(lockMode = mode)) },
            shape = MaterialTheme.shapes.extraLarge,
            border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
            colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(if (forced) "$text Always used in this build." else text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (forced) Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                else RadioButton(selected = selected, onClick = null)
            }
        }
    }
    if (draft.lockMode == Catalog.LockMode.NONE) return

    SectionCard("Password") {
        Text(
            when {
                hasPassword -> "Leave blank to keep your current password."
                draft.lockMode == Catalog.LockMode.ADB -> "Optional. When set, ADB commands ask for it too."
                else -> "You'll need this to change or switch off NetBlockr."
            },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PasswordField(password, setPassword, "Password")
        PasswordField(confirm, setConfirm, "Confirm password", problem)
        Text(
            "There is no password reset. If it's forgotten, the only way out is starting the phone in safe mode or a factory reset.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
        )
    }
    SectionCard("Lock protections") {
        RequirementRow(
            "Guard",
            "Stops NetBlockr being switched off in Settings. In Accessibility, open NetBlockr and turn it on. If it's greyed out: Settings > Apps > NetBlockr > ⋮ > Allow restricted settings.",
            p.guard, "Open", actions::openGuardSettings,
        )
        HorizontalDivider()
        RequirementRow("Uninstall protection", "Device admin, so NetBlockr can't be uninstalled from the phone.", p.admin, "Turn on", actions::allowAdmin)
    }
    SectionCard("Browsers") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Close web browsers when they open", style = MaterialTheme.typography.bodyLarge)
                Text("Needs the guard. Leave off to browse with filtering.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = draft.blockBrowsers, onCheckedChange = { update(draft.copy(blockBrowsers = it)) })
        }
    }
}

@Composable
fun PasswordField(value: String, onChange: (String) -> Unit, label: String, error: String? = null) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        isError = error != null, supportingText = error?.let { { Text(it) } },
    )
}

@Composable
private fun BlocklistStep(draft: Config, update: (Config) -> Unit) {
    StepHeader("Blocklists", "Choose what to block from the StevenBlack hosts lists. Social media is chosen site by site next.")
    SectionCard(null) {
        ToggleRow("Ads & malware", "Ads, trackers and malware. The base of every StevenBlack list, always on.", checked = true, locked = true) {}
        Catalog.categories.forEach { category ->
            HorizontalDivider()
            ToggleRow(
                category.label,
                if (category.alwaysOn) "${category.description}. Always on in this build." else category.description,
                checked = category.key in draft.categories,
                locked = category.alwaysOn,
            ) { on -> update(draft.copy(categories = if (on) draft.categories + category.key else draft.categories - category.key)) }
        }
    }
    Text("Google, Bing and DuckDuckGo always use safe search.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ToggleRow(title: String, description: String, checked: Boolean, locked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        if (locked) Icon(Icons.Filled.Lock, contentDescription = "Always on", tint = MaterialTheme.colorScheme.primary)
        else Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SocialStep(draft: Config, update: (Config) -> Unit) {
    StepHeader("Social media", "Choose which sites to block. You can open some at set times in the next step.")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AssistChip(onClick = { update(draft.copy(socialSites = Catalog.sites.map { it.key }.toSet())) }, label = { Text("Block all") })
        AssistChip(onClick = { update(draft.copy(socialSites = Catalog.sites.filter { it.alwaysBlocked }.map { it.key }.toSet())) }, label = { Text("Open all") })
    }
    SectionCard(null) {
        Catalog.sites.forEachIndexed { index, site ->
            if (index > 0) HorizontalDivider()
            val blocked = site.key in draft.socialSites
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(site.label, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        when {
                            site.alwaysBlocked -> "Always blocked in this build"
                            blocked -> "Blocked"
                            else -> "Open"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (blocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (site.alwaysBlocked) Icon(Icons.Filled.Lock, contentDescription = "Always blocked", tint = MaterialTheme.colorScheme.primary)
                else Switch(checked = blocked, onCheckedChange = { on ->
                    update(draft.copy(socialSites = if (on) draft.socialSites + site.key else draft.socialSites - site.key))
                })
            }
        }
    }
}

@Composable
private fun ScheduleStep(draft: Config, update: (Config) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    StepHeader("Schedules", "Open or block sites at set times, like LinkedIn open on weekdays 19:00–20:00. Optional.")
    if (draft.schedules.isEmpty()) {
        SectionCard(null) { Text("No schedules yet", color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    draft.schedules.forEach { schedule ->
        SectionCard(null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { ScheduleSummary(schedule) }
                IconButton(onClick = { update(draft.copy(schedules = draft.schedules - schedule)) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Remove ${schedule.name}")
                }
            }
        }
    }
    OutlinedButton(onClick = { editing = true }, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Filled.Add, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Add schedule")
    }
    if (editing) ScheduleEditor(onDismiss = { editing = false }) { update(draft.copy(schedules = draft.schedules + it)); editing = false }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleSummary(schedule: Schedule, active: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(schedule.name, style = MaterialTheme.typography.titleSmall)
        if (active) {
            Spacer(Modifier.width(8.dp))
            Text("Active now", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
    val days = if (schedule.days.size == 7) "Every day" else Catalog.days.filter { it in schedule.days }.joinToString { it.replaceFirstChar(Char::uppercase) }
    Text("${if (schedule.open) "Open" else "Block"} ${schedule.sites.mapNotNull { Catalog.site(it)?.label }.joinToString()}", style = MaterialTheme.typography.bodyMedium)
    Text("$days, ${time(schedule.startMinute)}–${time(schedule.endMinute)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun FilterStep(
    draft: Config, update: (Config) -> Unit,
    whitelist: String, setWhitelist: (String) -> Unit,
    customDns: String, setCustomDns: (String) -> Unit,
    dnsValid: Boolean,
) {
    StepHeader("Whitelist and DNS", "Fine-tune what gets through and where lookups go.")
    SectionCard("Whitelist") {
        Text("Domains that are never blocked, one per line. Subdomains are included; * matches one part.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = whitelist, onValueChange = setWhitelist, modifier = Modifier.fillMaxWidth(), minLines = 3,
            placeholder = { Text("example.com") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
    }
    SectionCard("DNS provider") {
        Text("Where allowed lookups are sent.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Catalog.dnsProviders.forEach { provider ->
            val selected = provider.id == draft.dnsProvider
            Row(
                Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) { update(draft.copy(dnsProvider = provider.id)) }.padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = selected, onClick = null)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(provider.name, style = MaterialTheme.typography.bodyLarge)
                    provider.servers.firstOrNull()?.let { Text(provider.servers.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
        if (draft.dnsProvider == "custom") {
            OutlinedTextField(
                value = customDns, onValueChange = setCustomDns, modifier = Modifier.fillMaxWidth(),
                label = { Text("Servers, comma separated") }, placeholder = { Text("9.9.9.9, 149.112.112.112") },
                isError = !dnsValid, supportingText = { if (!dnsValid) Text("Enter IP addresses") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), singleLine = true,
            )
        }
    }
}

@Composable
private fun ReviewStep(config: Config, p: Protections) {
    StepHeader(
        "Review",
        when (config.lockMode) {
            Catalog.LockMode.NONE -> "Check everything, then save. You can change it any time."
            Catalog.LockMode.PASSWORD -> "Check everything. Once locked, changes need your password."
            else -> "Check everything. Once locked, changes need a computer."
        },
    )
    if (!p.complete(config.locked)) {
        SectionCard(null) {
            Text("Some protections are still off. Go back to turn them on, or NetBlockr will be easy to switch off.", color = MaterialTheme.colorScheme.error)
        }
    }
    SetupOverview(config)
}

/** Read-only summary of a setup, shared by the review step and the dashboard. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupOverview(config: Config, activeSchedules: Set<Schedule> = emptySet()) {
    val (blocked, open) = Catalog.sites.partition { it.key in config.socialSites }
    SectionCard("Blocklists") {
        val chosen = listOf("Ads & malware") + Catalog.categories.filter { it.key in config.categories }.map { it.label }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { chosen.forEach { AssistChip(onClick = {}, label = { Text(it) }) } }
    }
    SectionCard("Social media") {
        Text("Blocked", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { blocked.forEach { AssistChip(onClick = {}, label = { Text(it.label) }) } }
        if (open.isNotEmpty()) {
            Text("Open", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { open.forEach { AssistChip(onClick = {}, label = { Text(it.label) }) } }
        }
    }
    if (config.schedules.isNotEmpty()) {
        SectionCard("Schedules") {
            config.schedules.forEachIndexed { i, s ->
                if (i > 0) HorizontalDivider()
                Box(Modifier.padding(vertical = 4.dp)) { Column { ScheduleSummary(s, s in activeSchedules) } }
            }
        }
    }
    SectionCard("Filtering") {
        val provider = Catalog.dnsProviders.firstOrNull { it.id == config.dnsProvider }?.name ?: config.dnsProvider
        Text("DNS: $provider" + if (config.dnsProvider == "custom") " (${config.customDns.joinToString()})" else "")
        Text("Whitelist: " + config.whitelist.joinToString().ifEmpty { "none" })
        Text("Browsers: " + if (config.blockBrowsers) "closed when opened" else "allowed")
        Text(
            "Lock: " + when (config.lockMode) {
                Catalog.LockMode.PASSWORD -> "password"
                Catalog.LockMode.ADB -> "computer (ADB)"
                else -> "none"
            },
        )
        Text("Safe search: on for Google, Bing and DuckDuckGo")
    }
}
