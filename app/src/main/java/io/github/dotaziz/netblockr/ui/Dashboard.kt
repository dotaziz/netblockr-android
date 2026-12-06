package io.github.dotaziz.netblockr.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.dotaziz.netblockr.ActivityLog
import io.github.dotaziz.netblockr.Catalog
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.ui.graphics.Color
import io.github.dotaziz.netblockr.Config
import java.text.DateFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class DashboardData(
    val config: Config,
    val protections: Protections,
    val domains: Int,
    val listsUpdated: Long,
    val activity: List<ActivityLog.Entry>,
) {
    val blockedToday = activity.count { it.type == "blocked" && it.day() == LocalDate.now() }
    val activeSchedules = config.schedules.filter { it.activeAt(LocalDateTime.now()) }.toSet()
}

private fun ActivityLog.Entry.day() = java.time.Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate()

/** What the dashboard can ask of the app. */
interface DashboardActions : SetupActions {
    fun setEnabled(on: Boolean)
    fun editSetup()
    fun lockNow()
    /** Unlocks a password-locked setup; false when the password is wrong. */
    fun unlock(password: String): Boolean
}

@Composable
fun Dashboard(data: DashboardData, actions: DashboardActions, onShowActivity: () -> Unit) {
    val config = data.config
    val on = config.enabled || config.locked
    var unlocking by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        BrandHeader(
            when {
                config.locked && config.lockMode == Catalog.LockMode.ADB -> "Locked · computer lock"
                config.locked -> "Locked · password lock"
                else -> "Not locked"
            },
        ) {
            if (config.locked) Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = Color.White)
        }
        Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            StatusHero(on, data.protections.complete(config.locked), config.locked, actions)
            if (on && !data.protections.complete(config.locked)) {
                SectionCard("Needs attention") {
                    val p = data.protections
                    if (!p.vpn || !p.filter) RequirementRow("Filter", "Not running", false, if (!p.vpn) "Allow" else null, actions::allowVpn)
                    if (config.locked && !p.guard) RequirementRow("Guard", "Turn on NetBlockr in Accessibility", false, "Open", actions::openGuardSettings)
                    if (config.locked && !p.admin) RequirementRow("Uninstall protection", "Device admin is off", false, "Turn on", actions::allowAdmin)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat("%,d".format(data.blockedToday), "blocked today", Modifier.weight(1f))
                Stat("%,d".format(data.domains), "domains on the list", Modifier.weight(1f))
            }
            SectionCard("Recent activity") {
                val recent = data.activity.take(5)
                if (recent.isEmpty()) Text("Nothing yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                recent.forEach { ActivityRow(it) }
                TextButton(onClick = onShowActivity) { Text("See all activity") }
            }
            SetupOverview(config, data.activeSchedules)
            when {
                !config.locked -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = actions::editSetup, modifier = Modifier.weight(1f).height(52.dp)) {
                        Icon(Icons.Filled.Edit, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Edit setup")
                    }
                    if (config.lockMode != Catalog.LockMode.NONE) Button(onClick = actions::lockNow, modifier = Modifier.weight(1f).height(52.dp)) {
                        Icon(Icons.Filled.Lock, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Lock now")
                    }
                }
                config.lockMode == Catalog.LockMode.PASSWORD -> OutlinedButton(onClick = { unlocking = true }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Icon(Icons.Filled.Lock, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Unlock with password")
                }
                else -> Footer("Locked. To change it, connect a computer and run scripts/setup.sh unlock.")
            }
            if (data.listsUpdated > 0) Footer("Lists updated ${DateFormat.getDateInstance().format(data.listsUpdated)}")
        }
    }
    if (unlocking) PasswordDialog(onDismiss = { unlocking = false }) { actions.unlock(it).also { ok -> if (ok) unlocking = false } }
}

@Composable
private fun Footer(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
}

@Composable
private fun PasswordDialog(onDismiss: () -> Unit, onSubmit: (String) -> Boolean) {
    var password by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Lock, contentDescription = null) },
        title = { Text("Unlock NetBlockr") },
        text = { PasswordField(password, { password = it; wrong = false }, "Password", if (wrong) "Wrong password" else null) },
        confirmButton = { Button(onClick = { wrong = !onSubmit(password) }, enabled = password.isNotEmpty()) { Text("Unlock") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun StatusHero(on: Boolean, complete: Boolean, locked: Boolean, actions: DashboardActions) {
    val ok = on && complete
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = when {
                ok -> MaterialTheme.colorScheme.primaryContainer
                on -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning, contentDescription = null,
                tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when { ok -> "You're protected"; on -> "Protection incomplete"; else -> "Protection is off" },
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    when {
                        !on -> "Nothing is being filtered. Switch it on to start."
                        !complete -> "Some protections are off. Fix them below."
                        locked -> "Filtering is on and locked."
                        else -> "Filtering is on."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (!locked) {
                Spacer(Modifier.width(12.dp))
                Switch(checked = on, onCheckedChange = actions::setEnabled)
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Card(modifier, shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(20.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium)
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ActivityRow(entry: ActivityLog.Entry) {
    val format = DateFormat.getTimeInstance(DateFormat.SHORT)
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(format.format(entry.time), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(64.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.message.substringBefore(" ("), style = MaterialTheme.typography.bodyMedium, fontFamily = if (entry.type == "blocked") FontFamily.Monospace else null)
            if (entry.type == "blocked") Text(entry.message.substringAfter(" (").removeSuffix(")"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(entries: List<ActivityLog.Entry>, onBack: () -> Unit) {
    var blockedOnly by remember { mutableStateOf(false) }
    val shown = if (blockedOnly) entries.filter { it.type == "blocked" } else entries
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Activity") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
        )
    }) { padding ->
        LazyColumn(Modifier.padding(padding).padding(horizontal = 20.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    FilterChip(!blockedOnly, { blockedOnly = false }, label = { Text("All") })
                    FilterChip(blockedOnly, { blockedOnly = true }, label = { Text("Blocked") })
                }
            }
            if (shown.isEmpty()) item { Text("Nothing yet", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            var lastDay: LocalDate? = null
            shown.forEach { entry ->
                val day = entry.day()
                if (day != lastDay) {
                    lastDay = day
                    item(key = "day-$day-${entry.time}") {
                        Text(DateFormat.getDateInstance(DateFormat.FULL).format(entry.time), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
                    }
                }
                item { ActivityRow(entry); HorizontalDivider() }
            }
        }
    }
}
