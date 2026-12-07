package io.github.dotaziz.netblockr.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Schedule as ScheduleIcon
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.dotaziz.netblockr.Catalog
import io.github.dotaziz.netblockr.Schedule
import kotlinx.coroutines.delay
import java.time.LocalDateTime

/** What the editor is working on: [index] null for a new schedule. */
private class Editing(val index: Int?, val draft: Schedule)

private class Preset(val name: String, val line: String, val icon: ImageVector, val tone: Tone, val make: (Set<String>) -> Schedule)

private val everyDay = Catalog.days.toSet()

/** [blocked]: social sites the setup blocks; Allow presets open those (or all, if none are blocked). */
private val presets = listOf(
    Preset("Bedtime", "Social media blocked 22:00–07:00", Icons.Rounded.Bedtime, Tone.Lavender) {
        Schedule("Bedtime", 22 * 60, 7 * 60, everyDay, open = false, sites = selectableSites.map { s -> s.key }.toSet())
    },
    Preset("School or work", "Social media blocked weekdays 08:00–16:00", Icons.Rounded.School, Tone.Blue) {
        Schedule("School or work", 8 * 60, 16 * 60, WEEKDAYS, open = false, sites = selectableSites.map { s -> s.key }.toSet())
    },
    Preset("Evening social", "Social media open weekdays 19:00–21:00", Icons.Rounded.Forum, Tone.Green) { blocked ->
        Schedule("Evening social", 19 * 60, 21 * 60, WEEKDAYS, open = true, sites = blocked)
    },
    Preset("Weekend free", "Social media open all weekend", Icons.Rounded.Weekend, Tone.Sun) { blocked ->
        Schedule("Weekend free", 0, ALL_DAY_END, WEEKEND, open = true, sites = blocked)
    },
)

@Composable
fun SchedulesScreen(state: AppState, actions: AppActions) {
    val config = state.config
    val schedules = config.schedules
    val locked = state.locked
    val normallyBlocked = config.socialSites
    var editing by remember { mutableStateOf<Editing?>(null) }
    var unlocking by remember { mutableStateOf(false) }

    // Keeps "Running now" honest while the screen stays open.
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = LocalDateTime.now()
        }
    }

    fun save(list: List<Schedule>) = actions.update(config.copy(schedules = list))
    fun newSchedule() {
        editing = Editing(null, Schedule("", 19 * 60, 20 * 60, WEEKDAYS, open = true, sites = emptySet()))
    }
    val presetSites = selectableSites.map { it.key }.filter { it in normallyBlocked }.toSet()
        .ifEmpty { selectableSites.map { it.key }.toSet() }

    ScreenColumn(
        "Schedules",
        subtitle = "Choose when sites open and when they're blocked",
        trailing = if (!locked && schedules.isNotEmpty()) {
            { PillButton("Add", ::newSchedule, icon = Icons.Rounded.Add, compact = true) }
        } else null,
    ) {
        if (locked) LockedNote(config.lockMode, state.hasPassword) { unlocking = true }

        if (schedules.isEmpty()) {
            EmptyState(
                Icons.Rounded.CalendarMonth, "No schedules yet", tone = Tone.Sun,
                text = if (locked) null else "Start with one of these or make your own.",
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                schedules.forEachIndexed { i, schedule ->
                    FadeIn(i) {
                        ScheduleCard(
                            schedule, running = schedule.activeAt(now), locked = locked,
                            onEdit = { editing = Editing(i, schedule) },
                            onPause = { paused -> save(schedules.toMutableList().also { it[i] = schedule.copy(paused = paused) }) },
                        )
                    }
                }
            }
        }

        if (!locked) {
            Column {
                Kicker("Quick start")
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    presets.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { preset ->
                                PresetCard(preset, Modifier.weight(1f)) { editing = Editing(null, preset.make(presetSites)) }
                            }
                        }
                    }
                }
            }
            if (schedules.isEmpty()) {
                PillButton("Make your own", ::newSchedule, Modifier.fillMaxWidth(), style = ButtonStyle.Secondary, icon = Icons.Rounded.Add)
            }
        }
    }

    editing?.let { e ->
        ScheduleEditor(
            draft = e.draft,
            isNew = e.index == null,
            normallyBlocked = normallyBlocked,
            onDismiss = { editing = null },
            onSave = { s ->
                save(if (e.index == null) schedules + s else schedules.toMutableList().also { it[e.index] = s })
                editing = null
            },
            onDelete = e.index?.let { i -> { save(schedules.filterIndexed { j, _ -> j != i }); editing = null } },
        )
    }

    if (unlocking) {
        PasswordDialog(onDismiss = { unlocking = false }) { password ->
            actions.unlock(password).also { if (it) unlocking = false }
        }
    }
}

@Composable
private fun ScheduleCard(schedule: Schedule, running: Boolean, locked: Boolean, onEdit: () -> Unit, onPause: (Boolean) -> Unit) {
    val tone = when {
        schedule.paused -> Tone.Neutral
        schedule.open -> Tone.Green
        else -> Tone.Coral
    }
    NbCard(padding = PaddingValues(16.dp), onClick = if (locked) null else onEdit) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ToneIcon(if (schedule.open) Icons.Rounded.LockOpen else Icons.Rounded.Block, tone)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                when {
                    running -> Eyebrow("Running now", Tone.Sun, small = true, icon = Icons.Rounded.ScheduleIcon)
                    schedule.paused -> Eyebrow("Paused", Tone.Neutral, small = true)
                }
                Text(schedule.name, style = MaterialTheme.typography.titleMedium, color = Nb.colors.ink)
                Text(
                    scheduleSummary(schedule), style = MaterialTheme.typography.bodyMedium,
                    color = if (schedule.paused) Nb.colors.inkFaint else Nb.colors.inkMuted,
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.semantics { contentDescription = "${schedule.name} on" }) {
                NbSwitch(!schedule.paused, { on -> onPause(!on) }, enabled = !locked)
            }
        }
        TechnicalOnly {
            Text(
                schedule.describe(), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace, color = Nb.colors.inkMuted,
            )
        }
    }
}

@Composable
private fun PresetCard(preset: Preset, modifier: Modifier, onClick: () -> Unit) {
    NbCard(modifier, padding = PaddingValues(16.dp), onClick = onClick) {
        ToneIcon(preset.icon, preset.tone)
        Text(preset.name, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall, color = Nb.colors.ink)
        Text(preset.line, style = MaterialTheme.typography.bodySmall, color = Nb.colors.inkMuted, minLines = 2)
    }
}

/** Read-only notice for a locked setup, with the way to unlock it. */
@Composable
private fun LockedNote(lockMode: String, hasPassword: Boolean, onUnlock: () -> Unit) {
    val password = lockMode == Catalog.LockMode.PASSWORD && hasPassword
    Panel(Tone.Neutral) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ToneIcon(Icons.Rounded.Lock, Tone.Navy)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Schedules are locked", style = MaterialTheme.typography.titleSmall, color = Nb.colors.ink)
                Text(
                    if (password) "Unlock to make changes." else "Unlock from your computer to make changes.",
                    style = MaterialTheme.typography.bodySmall, color = Nb.colors.inkMuted,
                )
            }
        }
        if (password) {
            PillButton("Unlock", onUnlock, style = ButtonStyle.Dark, icon = Icons.Rounded.LockOpen, compact = true)
        } else {
            TechnicalOnly {
                Text("scripts/setup.sh unlock", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = Nb.colors.inkSoft)
            }
        }
    }
}
