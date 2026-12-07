package io.github.dotaziz.netblockr.ui

import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.dotaziz.netblockr.ActivityLog
import io.github.dotaziz.netblockr.Catalog
import io.github.dotaziz.netblockr.Config
import io.github.dotaziz.netblockr.Schedule
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Everything the screens show, read fresh on every resume and after every change. */
class AppState(
    val config: Config,
    val protections: Protections,
    val hasPassword: Boolean,
    /** Technical mode is on (also available as `Nb.technical`). */
    val technical: Boolean,
    /** Domains on the active blocklists. */
    val domains: Int,
    /** When the main list was last downloaded, epoch ms, 0 if never. */
    val listsUpdated: Long,
    /** Newest first. */
    val activity: List<ActivityLog.Entry>,
) {
    val on get() = config.enabled || config.locked
    val healthy get() = on && protections.complete(config.locked)
    /** Changes need unlocking first. */
    val locked get() = config.locked
    val blocked get() = activity.filter { it.type == "blocked" }
    val blockedToday get() = blocked.count { it.day() == LocalDate.now() }
    val blockedThisWeek get() = blocked.count { it.day() >= LocalDate.now().minusDays(6) }
    private val adsBlocked get() = blocked.filter { blockKind(it.reason) == BlockKind.AdsTrackers }
    val adsBlockedToday get() = adsBlocked.count { it.day() == LocalDate.now() }
    val adsBlockedThisWeek get() = adsBlocked.count { it.day() >= LocalDate.now().minusDays(6) }
    val activeSchedules: List<Schedule> get() = config.schedules.filter { it.activeAt(LocalDateTime.now()) }
}

fun ActivityLog.Entry.day(): LocalDate = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate()

/** A blocked lookup, split into domain and reason. Log messages look like "ads.example.com (StevenBlack list)". */
val ActivityLog.Entry.domain get() = message.substringBefore(" (")
val ActivityLog.Entry.reason get() = message.substringAfter(" (", "").removeSuffix(")")

/** What the screens can ask of the app. Changes to a locked setup are ignored; unlock first. */
interface AppActions : SetupActions {
    fun setEnabled(on: Boolean)
    /** Saves a changed setup straight away (no setup flow). Ignored while locked. */
    fun update(config: Config)
    fun lockNow()
    /** Unlocks a password-locked setup; false when the password is wrong. */
    fun unlock(password: String): Boolean
    /** Opens the guided setup again. Ignored while locked. */
    fun runSetup()
    /** Downloads fresh blocklists now. */
    fun refreshLists()
}

enum class Tab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Rounded.Shield),
    Schedules("Schedules", Icons.Rounded.CalendarMonth),
    Activity("Activity", Icons.Rounded.Insights),
    Settings("Settings", Icons.Rounded.Tune),
}

@Composable
fun AppShell(state: AppState, actions: AppActions, tab: Tab, onTab: (Tab) -> Unit) {
    Column(Modifier.fillMaxSize().background(Nb.colors.canvas)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                Tab.Home -> HomeScreen(state, actions, onTab)
                Tab.Schedules -> SchedulesScreen(state, actions)
                Tab.Activity -> ActivityScreen(state, actions)
                Tab.Settings -> SettingsScreen(state, actions)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Nb.colors.border))
        TabBar(tab, onTab)
    }
}

/** Bottom navigation: icon and label per tab, the active one on a maroon-tinted indicator. */
@Composable
private fun TabBar(tab: Tab, onTab: (Tab) -> Unit) {
    NavigationBar(containerColor = Nb.colors.canvas, tonalElevation = 0.dp) {
        Tab.entries.forEach { t ->
            NavigationBarItem(
                selected = t == tab,
                onClick = { onTab(t) },
                icon = { Icon(t.icon, contentDescription = null) },
                label = { Text(t.label, fontWeight = if (t == tab) FontWeight.SemiBold else FontWeight.Medium) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Nb.colors.tone(Tone.Maroon).fg,
                    selectedTextColor = Nb.colors.ink,
                    indicatorColor = Nb.colors.tone(Tone.Maroon).bg,
                    unselectedIconColor = Nb.colors.inkMuted,
                    unselectedTextColor = Nb.colors.inkMuted,
                ),
            )
        }
    }
}

/** Plain-language names for block reasons, shown when technical mode is off. */
enum class BlockKind(val label: String, val tone: Tone) {
    AdsTrackers("Ads & trackers", Tone.Coral),
    Social("Social media", Tone.Blue),
    Yours("Your blocked sites", Tone.Lavender),
    Bypass("Filter bypass attempt", Tone.Sun),
    Always("Always blocked", Tone.Maroon),
}

fun blockKind(reason: String): BlockKind = when (reason) {
    io.github.dotaziz.netblockr.Rules.MAIN_LIST -> BlockKind.AdsTrackers
    io.github.dotaziz.netblockr.Rules.OWN_LIST -> BlockKind.Yours
    io.github.dotaziz.netblockr.Rules.ENCRYPTED_DNS -> BlockKind.Bypass
    io.github.dotaziz.netblockr.Rules.ALWAYS -> BlockKind.Always
    else -> if (Catalog.sites.any { it.label == reason }) BlockKind.Social else BlockKind.AdsTrackers
}
