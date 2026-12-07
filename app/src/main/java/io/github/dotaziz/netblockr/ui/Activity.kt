package io.github.dotaziz.netblockr.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdsClick
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.dotaziz.netblockr.ActivityLog
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Rows rendered in the log; the file holds up to 2000 and nobody scrolls that far on a phone. */
private const val LOG_CAP = 300
private const val TOP_SITES = 8

private enum class LogFilter(val label: String) { All("All"), Ads("Ads & trackers"), Social("Social"), Yours("Your sites"), System("System") }

/** One log line, parsed once. [site] is the readable name everyday mode shows and groups by. */
private class Item(val entry: ActivityLog.Entry, val day: LocalDate) {
    val isBlocked = entry.type == "blocked"
    val domain = if (isBlocked) entry.domain else ""
    val reason = if (isBlocked) entry.reason else ""
    val kind = if (isBlocked) blockKind(reason) else null
    val site = when {
        !isBlocked -> entry.message
        kind == BlockKind.Social -> reason
        else -> baseSite(domain)
    }
}

private class Summary(
    val items: List<Item>,
    val week: List<Item>,
    /** Oldest first, ending today. */
    val days: List<Pair<LocalDate, Int>>,
    val today: Int,
    val kinds: List<Pair<BlockKind, Int>>,
)

@Composable
fun ActivityScreen(state: AppState, actions: AppActions) {
    val technical = state.technical
    val summary = remember(state.activity) { summarize(state.activity) }
    val filters = remember(technical) { LogFilter.entries.filter { technical || it != LogFilter.System } }
    var filterIndex by rememberSaveable { mutableIntStateOf(0) }
    val filter = filters[filterIndex.coerceIn(0, filters.lastIndex)]
    var selected by remember { mutableStateOf<Item?>(null) }

    val log = remember(summary, filter) {
        summary.items.filter {
            when (filter) {
                LogFilter.All -> it.isBlocked
                LogFilter.Ads -> it.kind == BlockKind.AdsTrackers
                LogFilter.Social -> it.kind == BlockKind.Social
                LogFilter.Yours -> it.kind == BlockKind.Yours
                LogFilter.System -> it.entry.type in setOf("setup", "list", "schedule")
            }
        }
    }
    val shown = log.take(LOG_CAP)
    val groups = remember(shown) { shown.groupBy { it.day }.toList() }
    val top = remember(summary, technical) {
        summary.week.groupingBy { if (technical) it.domain else it.site }.eachCount()
            .entries.sortedByDescending { it.value }.take(TOP_SITES)
    }
    val nothingBlocked = summary.items.none { it.isBlocked }

    LazyColumn(
        Modifier.fillMaxSize().background(Nb.colors.canvas).statusBarsPadding(),
        contentPadding = PaddingValues(start = Nb.gutter, end = Nb.gutter, top = 12.dp, bottom = 32.dp),
    ) {
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ScreenHeader("Activity", "What NetBlockr blocked on this phone")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TintIcon(Icons.Rounded.Lock, Nb.colors.inkFaint, 14.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("Stays on this phone, never uploaded.", style = MaterialTheme.typography.bodySmall, color = Nb.colors.inkFaint)
                }
            }
        }

        if (nothingBlocked && (!technical || summary.items.isEmpty())) {
            item(key = "empty") {
                EmptyState(
                    Icons.Rounded.Shield, "Nothing blocked yet", Modifier.padding(top = 24.dp),
                    text = "Blocked ads, trackers and sites show up here.", tone = Tone.Green,
                )
            }
        } else {
            item(key = "summary") { Gap(); FadeIn(0) { SummaryPanel(summary) } }
            if (summary.kinds.isNotEmpty()) {
                item(key = "kinds") { Gap(); FadeIn(1) { KindBreakdown(summary.kinds) } }
            }
            if (top.isNotEmpty()) {
                item(key = "top") { Gap(); FadeIn(2) { TopSites(top.map { it.key to it.value }, technical) } }
            }
            item(key = "filters") {
                Gap(28.dp)
                Kicker("Recent")
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    FilterTabs(filters.map { it.label }, filters.indexOf(filter), { filterIndex = it })
                }
            }
            if (shown.isEmpty()) {
                item(key = "none") {
                    EmptyState(Icons.Rounded.VerifiedUser, "Nothing here yet", tone = Tone.Neutral)
                }
            }
            groups.forEach { (day, rows) ->
                item(key = "day-$day", contentType = "day") {
                    Text(
                        dayLabel(day), Modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
                        style = MaterialTheme.typography.titleSmall, color = Nb.colors.inkMuted,
                    )
                }
                rows.forEachIndexed { i, item ->
                    item(key = "row-$day-$i", contentType = "row") {
                        LogRow(
                            item, technical, first = i == 0, last = i == rows.lastIndex,
                            onClick = if (item.isBlocked && !state.locked) ({ selected = item }) else null,
                        )
                    }
                }
            }
            if (log.size > shown.size) {
                item(key = "more") {
                    Text(
                        "Showing the latest $LOG_CAP of ${log.size}.", Modifier.fillMaxWidth().padding(top = 16.dp),
                        style = MaterialTheme.typography.bodySmall, color = Nb.colors.inkFaint,
                    )
                }
            }
        }
    }

    selected?.let { item ->
        SiteSheet(item, state, actions, technical, onDismiss = { selected = null })
    }
}

@Composable
private fun Gap(height: Dp = 20.dp) = Spacer(Modifier.height(height))

@Composable
private fun TintIcon(icon: ImageVector, tint: Color, size: Dp) =
    androidx.compose.material3.Icon(icon, null, tint = tint, modifier = Modifier.size(size))

@Composable
private fun SummaryPanel(summary: Summary) {
    val navy = Nb.colors.tone(Tone.Navy)
    val week = summary.week.size
    Panel(Tone.Navy, padding = 24.dp) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(count(week), style = MaterialTheme.typography.displaySmall, color = navy.fg)
                Text("blocked this week", style = MaterialTheme.typography.bodyMedium, color = navy.fg.copy(alpha = 0.75f))
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(count(summary.today), style = MaterialTheme.typography.headlineSmall, color = navy.fg)
                Text("today", style = MaterialTheme.typography.bodyMedium, color = navy.fg.copy(alpha = 0.75f))
            }
        }
        Spacer(Modifier.height(4.dp))
        WeekChart(summary.days)
    }
}

/** Seven bars, oldest to today; today's is solid, the rest translucent. */
@Composable
private fun WeekChart(days: List<Pair<LocalDate, Int>>) {
    val fg = Nb.colors.tone(Tone.Navy).fg
    val max = days.maxOf { it.second }.coerceAtLeast(1)
    val description = "Blocked per day: " + days.joinToString { (d, n) -> "${dayName(d.dayOfWeek, full = true)} $n" }
    val today = LocalDate.now()
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        days.forEach { (day, n) ->
            val isToday = day == today
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.BottomCenter) {
                    Box(
                        Modifier.fillMaxWidth().fillMaxHeight((n.toFloat() / max).coerceAtLeast(0.04f))
                            .clip(RoundedCornerShape(8.dp)).background(fg.copy(alpha = if (isToday) 1f else 0.28f)),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    dayName(day.dayOfWeek), style = MaterialTheme.typography.labelMedium,
                    color = if (isToday) fg else fg.copy(alpha = 0.6f),
                )
            }
        }
    }
}

@Composable
private fun KindBreakdown(kinds: List<Pair<BlockKind, Int>>) {
    val max = kinds.maxOf { it.second }.coerceAtLeast(1)
    Column {
        Kicker("This week by type")
        NbCard {
            kinds.forEachIndexed { i, (kind, n) ->
                if (i > 0) RowDivider()
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp)
                        .semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ToneIcon(kindIcon(kind), kind.tone)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(kind.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = Nb.colors.ink)
                            Text(count(n), style = MaterialTheme.typography.bodyMedium, color = Nb.colors.inkMuted)
                        }
                        Bar(n.toFloat() / max, kind.tone)
                    }
                }
            }
        }
    }
}

@Composable
private fun Bar(fraction: Float, tone: Tone) {
    val p = Nb.colors.tone(tone)
    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(p.bg)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0.02f, 1f)).fillMaxHeight().clip(CircleShape).background(p.fg))
    }
}

@Composable
private fun TopSites(top: List<Pair<String, Int>>, technical: Boolean) {
    Column {
        Kicker("Most blocked this week")
        NbCard(padding = PaddingValues(vertical = 4.dp)) {
            top.forEachIndexed { i, (name, n) ->
                if (i > 0) RowDivider(inset = 16.dp)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp)
                        .semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${i + 1}", Modifier.width(24.dp), style = MaterialTheme.typography.labelLarge, color = Nb.colors.inkFaint,
                    )
                    Text(
                        name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = Nb.colors.ink,
                        fontFamily = if (technical) FontFamily.Monospace else null, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(count(n), style = MaterialTheme.typography.labelLarge, color = Nb.colors.inkMuted)
                }
            }
        }
    }
}

/** A log line drawn as one slice of a day's card, so the list stays lazy. */
@Composable
private fun LogRow(item: Item, technical: Boolean, first: Boolean, last: Boolean, onClick: (() -> Unit)?) {
    val c = Nb.colors
    val r = Nb.radius.lg
    val shape = RoundedCornerShape(
        topStart = if (first) r else 0.dp, topEnd = if (first) r else 0.dp,
        bottomStart = if (last) r else 0.dp, bottomEnd = if (last) r else 0.dp,
    )
    val kind = item.kind
    val tone = kind?.tone ?: Tone.Neutral
    val icon = kind?.let(::kindIcon) ?: systemIcon(item.entry.type)
    val title = if (technical && item.isBlocked) item.domain else item.site
    val subtitle = when {
        !item.isBlocked -> item.entry.type
        technical -> "${item.reason} · ${item.entry.type}"
        else -> kind?.label
    }
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .drawBehind {
                // Overdraw past the slice's open edges so only the outer card outline shows.
                val radius = r.toPx()
                val stroke = 1.dp.toPx()
                val top = if (first) stroke / 2 else -radius * 2
                val bottom = if (last) size.height - stroke / 2 else size.height + radius * 2
                drawRect(c.card)
                drawRoundRect(
                    c.border, Offset(stroke / 2, top), Size(size.width - stroke, bottom - top),
                    CornerRadius(radius), style = Stroke(stroke),
                )
            }
            .then(if (onClick != null) Modifier.clickable(onClickLabel = "Options", onClick = onClick) else Modifier),
    ) {
        if (!first) RowDivider(inset = 62.dp)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToneIcon(icon, tone, 34.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title, style = if (technical) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleSmall,
                    color = c.ink, maxLines = if (technical) 2 else 1, overflow = TextOverflow.Ellipsis,
                    fontFamily = if (technical && item.isBlocked) FontFamily.Monospace else null,
                )
                subtitle?.let {
                    Text(
                        it, style = MaterialTheme.typography.bodySmall, color = c.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontFamily = if (technical) FontFamily.Monospace else null,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(clock(item.entry.time), style = MaterialTheme.typography.bodySmall, color = c.inkFaint)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SiteSheet(item: Item, state: AppState, actions: AppActions, technical: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val config = state.config
    val domain = item.domain
    val parents = remember(domain) { generateSequence(domain) { it.substringAfter('.', "").ifEmpty { null } }.toSet() }
    val ownEntries = config.blockedDomains.filter { it in parents }
    val allowed = parents.any { it in config.whitelist }
    // The allowed list only overrides ads & trackers and social blocks (see Rules.verdict).
    val canAllow = item.kind == BlockKind.AdsTrackers || item.kind == BlockKind.Social
    var done by remember(item) { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Nb.colors.canvas,
        shape = RoundedCornerShape(topStart = Nb.radius.sheet, topEnd = Nb.radius.sheet),
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Nb.gutter).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ToneIcon(item.kind?.let(::kindIcon) ?: Icons.Rounded.Block, item.kind?.tone ?: Tone.Neutral, 48.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.site, style = MaterialTheme.typography.titleLarge, color = Nb.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (technical) domain else item.kind?.label.orEmpty(), style = MaterialTheme.typography.bodySmall,
                        color = Nb.colors.inkMuted, fontFamily = if (technical) FontFamily.Monospace else null,
                    )
                }
            }

            val message = done
            if (message != null) {
                Panel(Tone.Green, padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TintIcon(Icons.Rounded.CheckCircle, Nb.colors.tone(Tone.Green).fg, 20.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(message, style = MaterialTheme.typography.bodyMedium, color = Nb.colors.ink)
                    }
                }
                PillButton("Done", onDismiss, Modifier.fillMaxWidth(), style = ButtonStyle.Secondary)
                return@Column
            }

            if (ownEntries.isNotEmpty()) {
                PillButton("Unblock", {
                    actions.update(config.copy(blockedDomains = config.blockedDomains - ownEntries.toSet()))
                    done = "Unblocked ${ownEntries.joinToString()}."
                }, Modifier.fillMaxWidth(), icon = Icons.Rounded.RemoveCircleOutline)
            } else if (item.kind == BlockKind.Yours) {
                Note(Icons.Rounded.CalendarMonth, "Blocked by a schedule. Change it in Schedules.")
            }
            if (canAllow) {
                if (allowed) {
                    Note(Icons.Rounded.CheckCircle, "Already allowed. It opens next time.")
                } else {
                    PillButton("Always allow ${if (technical) domain else item.site}", {
                        actions.update(config.copy(whitelist = config.whitelist + domain))
                        done = "Allowed. It opens next time."
                    }, Modifier.fillMaxWidth(), style = if (ownEntries.isEmpty()) ButtonStyle.Primary else ButtonStyle.Secondary,
                        icon = Icons.Rounded.VerifiedUser)
                }
            } else if (ownEntries.isEmpty() && item.kind != BlockKind.Yours) {
                Note(Icons.Rounded.Lock, "This one is always blocked.")
            }
            TechnicalOnly {
                PillButton("Copy domain", {
                    context.getSystemService(ClipboardManager::class.java)
                        ?.setPrimaryClip(ClipData.newPlainText("domain", domain))
                    done = "Copied $domain."
                }, Modifier.fillMaxWidth(), style = ButtonStyle.Secondary, icon = Icons.Rounded.ContentCopy)
            }
        }
    }
}

@Composable
private fun Note(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
        TintIcon(icon, Nb.colors.inkMuted, 18.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Nb.colors.inkMuted)
    }
}

private fun summarize(activity: List<ActivityLog.Entry>): Summary {
    val zone = ZoneId.systemDefault()
    val items = activity.map { Item(it, Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate()) }
    val today = LocalDate.now()
    val start = today.minusDays(6)
    val week = items.filter { it.isBlocked && it.day >= start && it.day <= today }
    val perDay = week.groupingBy { it.day }.eachCount()
    val kinds = week.groupingBy { it.kind!! }.eachCount().toList().sortedByDescending { it.second }
    return Summary(
        items, week,
        (0..6).map { start.plusDays(it.toLong()).let { d -> d to (perDay[d] ?: 0) } },
        perDay[today] ?: 0, kinds,
    )
}

private val SECOND_LEVEL = setOf("co", "com", "net", "org", "gov", "edu", "ac", "ne", "or", "go", "gob", "nic")

/** "ads.tracker.example.co.uk" -> "example.co.uk"; good enough for display without a public suffix list. */
private fun baseSite(domain: String): String {
    val labels = domain.split('.')
    if (labels.size <= 2) return domain
    val keep = if (labels.last().length == 2 && labels[labels.size - 2] in SECOND_LEVEL) 3 else 2
    return labels.takeLast(keep).joinToString(".")
}

private fun kindIcon(kind: BlockKind) = when (kind) {
    BlockKind.AdsTrackers -> Icons.Rounded.AdsClick
    BlockKind.Social -> Icons.Rounded.Forum
    BlockKind.Yours -> Icons.Rounded.Language
    BlockKind.Bypass -> Icons.Rounded.GppMaybe
    BlockKind.Always -> Icons.Rounded.Block
}

private fun systemIcon(type: String) = when (type) {
    "list" -> Icons.Rounded.CloudDownload
    "schedule" -> Icons.Rounded.CalendarMonth
    else -> Icons.Rounded.Tune
}

private val DATE = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
private val DATE_YEAR = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH)
private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")

private fun dayLabel(day: LocalDate): String {
    val today = LocalDate.now()
    return when (day) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> day.format(if (day.year == today.year) DATE else DATE_YEAR)
    }
}

private fun dayName(day: DayOfWeek, full: Boolean = false) =
    day.getDisplayName(if (full) TextStyle.FULL else TextStyle.SHORT, Locale.ENGLISH)

private fun clock(time: Long) = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).format(CLOCK)

private fun count(n: Int) = "%,d".format(n)
