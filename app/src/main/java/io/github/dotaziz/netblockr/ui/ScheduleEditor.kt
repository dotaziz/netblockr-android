package io.github.dotaziz.netblockr.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.dotaziz.netblockr.Catalog
import io.github.dotaziz.netblockr.Schedule
import io.github.dotaziz.netblockr.normalizeDomain

// ---- Plain-language helpers shared with Schedules.kt ----

/** End minute meaning "until midnight": with start 0 the window covers the whole day. */
internal const val ALL_DAY_END = 24 * 60

internal val Schedule.allDay get() = startMinute == 0 && endMinute >= ALL_DAY_END - 1

internal val WEEKDAYS = Catalog.days.take(5).toSet()
internal val WEEKEND = Catalog.days.drop(5).toSet()

/** Sites a schedule can choose: the build's always-blocked ones never open. */
internal val selectableSites get() = Catalog.sites.filter { !it.alwaysBlocked }

internal fun siteName(key: String): String = when (key) {
    "other" -> "Other social sites"
    else -> Catalog.site(key)?.label ?: key
}

/** "A", "A and B", "A, B and C", "A, B and 3 more". */
internal fun joinNames(names: List<String>, max: Int = 3): String = when {
    names.isEmpty() -> ""
    names.size == 1 -> names[0]
    names.size <= max -> names.dropLast(1).joinToString() + " and " + names.last()
    else -> names.take(max - 1).joinToString() + " and ${names.size - (max - 1)} more"
}

/** Names of what a schedule covers, in catalog order, then websites. */
internal fun targetNames(sites: Set<String>, domains: Set<String>): List<String> {
    val all = selectableSites.map { it.key }.toSet()
    val siteNames = if (sites.isNotEmpty() && sites.containsAll(all)) listOf("All social media")
    else selectableSites.filter { it.key in sites }.map { siteName(it.key) }
    return siteNames + domains.sorted()
}

internal fun daysLabel(days: Set<String>): String = when {
    days.size == 7 -> "Every day"
    days == WEEKDAYS -> "Weekdays"
    days == WEEKEND -> "Weekend"
    else -> Catalog.days.filter { it in days }.joinToString { it.replaceFirstChar(Char::uppercase) }
}

private val dayNames = mapOf(
    "mon" to "Mondays", "tue" to "Tuesdays", "wed" to "Wednesdays", "thu" to "Thursdays",
    "fri" to "Fridays", "sat" to "Saturdays", "sun" to "Sundays",
)

private fun daysPhrase(days: Set<String>): String = when {
    days.size == 7 -> "every day"
    days == WEEKDAYS -> "on weekdays"
    days == WEEKEND -> "at the weekend"
    else -> "on " + joinNames(Catalog.days.filter { it in days }.map { dayNames.getValue(it) }, 7)
}

internal fun windowLabel(s: Schedule) = if (s.allDay) "All day" else "${time(s.startMinute)}–${time(s.endMinute)}"

/** One line for a schedule card: "Instagram, YouTube open · Weekdays 19:00–20:00". */
internal fun scheduleSummary(s: Schedule): String {
    val what = joinNames(targetNames(s.sites, s.domains), 3).ifEmpty { "Nothing" }
    return "$what ${if (s.open) "open" else "blocked"} · ${daysLabel(s.days)} ${windowLabel(s)}"
}

private fun fallbackName(open: Boolean) = if (open) "Open time" else "Blocked time"

/**
 * Exactly what a schedule will do, in short sentences. [normallyBlocked] are the social sites the setup blocks,
 * which is what an Allow schedule opens.
 */
internal fun previewLines(s: Schedule, normallyBlocked: Set<String>): List<String> {
    val names = joinNames(targetNames(s.sites, s.domains), 4)
    val period = if (s.allDay) "all day ${daysPhrase(s.days)}" else "${daysPhrase(s.days)} from ${time(s.startMinute)} to ${time(s.endMinute)}"
    val lines = mutableListOf("$names will be ${if (s.open) "open" else "blocked"} $period.")
    if (s.open) {
        val stillBlocked = s.sites.filter { it in normallyBlocked }.toSet()
        val notBlocked = selectableSites.filter { it.key in s.sites && it.key !in normallyBlocked }.map { siteName(it.key) }
        val alwaysOpen = s.allDay && s.days.size == 7
        if (!alwaysOpen && (stillBlocked.isNotEmpty() || s.domains.isNotEmpty())) {
            lines += "${joinNames(targetNames(stillBlocked, s.domains), 4)} will be blocked the rest of the time."
        }
        if (notBlocked.isNotEmpty()) {
            val one = notBlocked.size == 1
            lines += "${joinNames(notBlocked, 3)} ${if (one) "isn't" else "aren't"} blocked normally, so this changes nothing for ${if (one) "it" else "them"}."
        }
    }
    if (!s.allDay && s.endMinute < s.startMinute) lines += "Ends at ${time(s.endMinute)} the next morning."
    return lines
}

// ---- Editor ----

/** Older entry point (guided setup): a blank new schedule. */
@Composable
fun ScheduleEditor(onDismiss: () -> Unit, onAdd: (Schedule) -> Unit) {
    ScheduleEditor(
        draft = Schedule("", 19 * 60, 20 * 60, WEEKDAYS, open = true, sites = emptySet()),
        isNew = true,
        normallyBlocked = Catalog.sites.map { it.key }.toSet(),
        onDismiss = onDismiss,
        onSave = onAdd,
    )
}

/**
 * Full-screen schedule editor, prefilled from [draft]. [onDelete] shows a delete button (existing schedules).
 * [normallyBlocked]: social sites the setup blocks, used to explain what an Allow schedule changes.
 */
@Composable
fun ScheduleEditor(
    draft: Schedule,
    isNew: Boolean,
    normallyBlocked: Set<String>,
    onDismiss: () -> Unit,
    onSave: (Schedule) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(draft.name) }
    var open by remember { mutableStateOf(draft.open) }
    var sites by remember { mutableStateOf(draft.sites.filter { key -> selectableSites.any { it.key == key } }.toSet()) }
    var domains by remember { mutableStateOf(draft.domains) }
    var days by remember { mutableStateOf(draft.days) }
    var allDay by remember { mutableStateOf(draft.allDay) }
    var start by remember { mutableIntStateOf(if (draft.allDay) 9 * 60 else draft.startMinute) }
    var end by remember { mutableIntStateOf(if (draft.allDay) 17 * 60 else draft.endMinute) }
    var website by remember { mutableStateOf("") }
    var websiteError by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val result = Schedule(
        name = name.trim().ifEmpty { fallbackName(open) },
        startMinute = if (allDay) 0 else start,
        endMinute = if (allDay) ALL_DAY_END else end,
        days = days, open = open, sites = sites, domains = domains, paused = draft.paused,
    )
    val missing = when {
        sites.isEmpty() && domains.isEmpty() -> "Pick at least one site or add a website."
        days.isEmpty() -> "Pick at least one day."
        !allDay && start == end -> "Pick an end time different from the start."
        else -> null
    }

    fun addWebsite() {
        if (website.isBlank()) return
        val domain = normalizeDomain(website)
        if (domain == null) {
            websiteError = "That doesn't look like a website"
        } else {
            domains = domains + domain
            website = ""
            websiteError = null
        }
    }

    fun pick(initial: Int, set: (Int) -> Unit) =
        TimePickerDialog(context, { _, h, m -> set(h * 60 + m) }, (initial / 60) % 24, initial % 60, true).show()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Nb.colors.canvas)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close", tint = Nb.colors.ink) }
                Text(
                    if (isNew) "New schedule" else "Edit schedule", Modifier.weight(1f).padding(start = 4.dp),
                    style = MaterialTheme.typography.titleLarge, color = Nb.colors.ink,
                )
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = Nb.gutter).padding(top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Section("Name") {
                    NbTextField(
                        name, { name = it }, placeholder = fallbackName(open),
                        keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    )
                }

                Section("What happens") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Segment("Allow", Icons.Rounded.LockOpen, open, Modifier.weight(1f)) { open = true }
                        Segment("Block", Icons.Rounded.Block, !open, Modifier.weight(1f)) { open = false }
                    }
                }

                Section(
                    "Which sites",
                    action = {
                        val all = selectableSites.map { it.key }.toSet()
                        val allChosen = sites.containsAll(all)
                        TextButton(onClick = { sites = if (allChosen) emptySet() else all }) {
                            Text(if (allChosen) "Clear" else "Select all", color = Nb.colors.brand, style = MaterialTheme.typography.labelLarge)
                        }
                    },
                ) {
                    PillFlow {
                        selectableSites.forEach { site ->
                            ChoicePill(siteName(site.key), site.key in sites, { sites = if (site.key in sites) sites - site.key else sites + site.key })
                        }
                    }
                    Spacer(Modifier.size(4.dp))
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f)) {
                            NbTextField(
                                website, { website = it; websiteError = null }, placeholder = "Add any website, e.g. youtube.com",
                                error = websiteError, leading = Icons.Rounded.Language,
                                keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                                onDone = ::addWebsite,
                            )
                        }
                        PillButton("Add", ::addWebsite, style = ButtonStyle.Soft, icon = Icons.Rounded.Add, enabled = website.isNotBlank())
                    }
                    if (domains.isNotEmpty()) {
                        PillFlow { domains.sorted().forEach { d -> WebsitePill(d) { domains = domains - d } } }
                    }
                }

                Section("Which days") {
                    PillFlow {
                        ChoicePill("Every day", days.size == 7, { days = Catalog.days.toSet() })
                        ChoicePill("Weekdays", days == WEEKDAYS, { days = WEEKDAYS })
                        ChoicePill("Weekend", days == WEEKEND, { days = WEEKEND })
                    }
                    PillFlow {
                        Catalog.days.forEach { day ->
                            ChoicePill(day.replaceFirstChar(Char::uppercase), day in days, { days = if (day in days) days - day else days + day })
                        }
                    }
                }

                Section("What time") {
                    PillFlow { ChoicePill("All day", allDay, { allDay = !allDay }) }
                    if (!allDay) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TimeButton("From", start, Modifier.weight(1f)) { pick(start) { start = it } }
                            TimeButton("Until", end, Modifier.weight(1f)) { pick(end) { end = it } }
                        }
                    }
                }

                if (missing == null) {
                    Panel(if (open) Tone.Green else Tone.Coral) {
                        Eyebrow("What will happen", if (open) Tone.Green else Tone.Coral, small = true)
                        previewLines(result, normallyBlocked).forEach {
                            Text(it, style = MaterialTheme.typography.bodyLarge, color = Nb.colors.ink)
                        }
                    }
                } else {
                    Panel(Tone.Neutral) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Info, null, tint = Nb.colors.inkMuted, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(missing, style = MaterialTheme.typography.bodyMedium, color = Nb.colors.inkSoft)
                        }
                    }
                }

                TechnicalOnly {
                    Section("Details") {
                        NbCard(padding = PaddingValues(16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Mono(result.describe())
                                Mono("sites: " + sites.sorted().joinToString().ifEmpty { "-" })
                                Mono("domains: " + domains.sorted().joinToString().ifEmpty { "-" })
                                Mono("window: ${result.startMinute}..${result.endMinute} min")
                            }
                        }
                    }
                }

                if (onDelete != null) {
                    PillButton("Delete schedule", { confirmDelete = true }, Modifier.fillMaxWidth(), style = ButtonStyle.Danger, icon = Icons.Rounded.DeleteOutline)
                }
            }
            Box(Modifier.fillMaxWidth().size(height = 1.dp, width = 0.dp).background(Nb.colors.border))
            PillButton(
                if (isNew) "Add schedule" else "Save changes", { onSave(result) },
                Modifier.fillMaxWidth().padding(horizontal = Nb.gutter, vertical = 12.dp).bottomSafe(),
                enabled = missing == null,
            )
        }
    }

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this schedule?") },
            text = { Text("\"${result.name}\" will stop working straight away.") },
            confirmButton = { PillButton("Delete", { confirmDelete = false; onDelete() }, style = ButtonStyle.Danger, compact = true) },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Section(title: String, action: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Kicker(title, Modifier.weight(1f).padding(top = 8.dp))
            action?.invoke()
        }
        content()
    }
}

/** One half of a two-choice pill switch. */
@Composable
private fun Segment(label: String, icon: ImageVector, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = Nb.colors.tone(Tone.Maroon)
    Row(
        modifier.clip(CircleShape).background(if (selected) p.bg else Nb.colors.card)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) p.border else Nb.colors.border, CircleShape)
            .semantics { this.selected = selected }
            .clickable(role = Role.RadioButton, onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (selected) p.fg else Nb.colors.inkMuted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = if (selected) p.fg else Nb.colors.inkSoft, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun TimeButton(label: String, minute: Int, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(Nb.radius.lg)).background(Nb.colors.card)
            .border(1.dp, Nb.colors.borderStrong, RoundedCornerShape(Nb.radius.lg))
            .clickable(role = Role.Button, onClickLabel = "Change $label time", onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Nb.colors.inkMuted)
        Text(time(minute), style = MaterialTheme.typography.headlineMedium, color = Nb.colors.ink)
    }
}

@Composable
private fun WebsitePill(domain: String, onRemove: () -> Unit) {
    val p = Nb.colors.tone(Tone.Lavender)
    Row(
        Modifier.clip(CircleShape).background(p.bg).border(1.dp, p.border, CircleShape).heightIn(min = 40.dp).padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(domain, color = p.fg, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        Box(
            Modifier.padding(start = 4.dp).size(32.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Close, "Remove $domain", tint = p.fg, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun NbTextField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    error: String? = null,
    leading: ImageVector? = null,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    onDone: (() -> Unit)? = null,
) {
    val c = Nb.colors
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = true, modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, color = c.inkFaint) },
        leadingIcon = leading?.let { { Icon(it, null, tint = c.inkMuted) } },
        isError = error != null, supportingText = error?.let { { Text(it) } },
        keyboardOptions = keyboard,
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() ?: defaultKeyboardAction(ImeAction.Done) }),
        shape = RoundedCornerShape(Nb.radius.md),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = c.ink, unfocusedTextColor = c.ink,
            focusedContainerColor = c.card, unfocusedContainerColor = c.card, errorContainerColor = c.card,
            focusedBorderColor = c.brand, unfocusedBorderColor = c.border, cursorColor = c.brand,
            errorBorderColor = c.danger, errorSupportingTextColor = c.danger, errorTextColor = c.ink,
        ),
    )
}

@Composable
private fun Mono(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = Nb.colors.inkSoft)
}
