package io.github.dotaziz.netblockr.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Building blocks for every screen. Prefer these over raw Material components so screens stay consistent.

/** Tinted panel for emphasis (hero, callouts). No shadow; big radius. */
@Composable
fun Panel(
    tone: Tone,
    modifier: Modifier = Modifier,
    padding: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = Nb.colors.tone(tone)
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(Nb.radius.xl)).background(p.bg)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(padding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** White card with a hairline border. The default container for grouped rows. */
@Composable
fun NbCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(vertical = 6.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(Nb.radius.lg)).background(Nb.colors.card)
            .border(1.dp, Nb.colors.border, RoundedCornerShape(Nb.radius.lg))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(padding),
        content = content,
    )
}

/** Tinted pill label that opens a section. */
@Composable
fun Eyebrow(label: String, tone: Tone = Tone.Maroon, small: Boolean = false, icon: ImageVector? = null) {
    val p = Nb.colors.tone(tone)
    Row(
        Modifier.clip(CircleShape).background(p.bg).border(if (small) 1.dp else 1.5.dp, p.border, CircleShape)
            .padding(horizontal = if (small) 10.dp else 12.dp, vertical = if (small) 3.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = p.fg, modifier = Modifier.size(if (small) 12.dp else 14.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, color = p.fg, fontSize = if (small) 11.5.sp else 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Small uppercase caption above a group. */
@Composable
fun Kicker(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(), modifier.padding(start = 4.dp, bottom = 8.dp),
        color = Nb.colors.inkMuted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp,
    )
}

/** Screen or section intro: optional eyebrow, title, one short lead line. Keep leads to one sentence. */
@Composable
fun SectionIntro(title: String, modifier: Modifier = Modifier, eyebrow: String? = null, tone: Tone = Tone.Maroon, lead: String? = null) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        eyebrow?.let { Eyebrow(it, tone) }
        Text(title, style = MaterialTheme.typography.headlineSmall, color = Nb.colors.ink)
        lead?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = Nb.colors.inkMuted) }
    }
}

/** Soft tinted rounded square holding a single-colour icon. */
@Composable
fun ToneIcon(icon: ImageVector, tone: Tone, size: Dp = 40.dp) {
    val p = Nb.colors.tone(tone)
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(p.bg), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = p.fg, modifier = Modifier.size(size * 0.5f))
    }
}

enum class ButtonStyle { Primary, Dark, Soft, Secondary, Ghost, Danger }

/** Pill button that shrinks a little on press. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val c = Nb.colors
    val (bg, fg, border) = when (style) {
        ButtonStyle.Primary -> Triple(c.brand, c.onBrand, null)
        ButtonStyle.Dark -> Triple(c.tone(Tone.Navy).bg, c.tone(Tone.Navy).fg, null)
        ButtonStyle.Soft -> Triple(c.tone(Tone.Maroon).bg, c.tone(Tone.Maroon).fg, null)
        ButtonStyle.Secondary -> Triple(c.card, c.ink, c.borderStrong)
        ButtonStyle.Ghost -> Triple(Color.Transparent, c.brand, null)
        ButtonStyle.Danger -> Triple(c.tone(Tone.Coral).bg, c.danger, null)
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && enabled) 0.96f else 1f, tween(120), label = "press")
    Row(
        modifier.scale(scale).alpha(if (enabled) 1f else 0.45f).heightIn(min = if (compact) 40.dp else 52.dp).clip(CircleShape).background(bg)
            .then(if (border != null) Modifier.border(1.dp, border, CircleShape) else Modifier)
            .clickable(interaction, null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 16.dp else 22.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = fg, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Settings/menu row: icon tile, title and subtitle, then a value, custom trailing content or a chevron. */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    tone: Tone = Tone.Maroon,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    showChevron: Boolean = onClick != null,
    monoSubtitle: Boolean = false,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            ToneIcon(icon, tone)
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Nb.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            subtitle?.let {
                Text(
                    it, style = MaterialTheme.typography.bodySmall, color = Nb.colors.inkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    fontFamily = if (monoSubtitle) FontFamily.Monospace else null,
                )
            }
        }
        value?.let {
            Spacer(Modifier.width(8.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = Nb.colors.inkMuted, maxLines = 1)
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        } else if (showChevron) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Nb.colors.inkFaint)
        }
    }
}

/** A row with a switch. [enabled] false shows it fixed (e.g. forced by the build or locked). */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    tone: Tone = Tone.Maroon,
    enabled: Boolean = true,
) {
    ListRow(
        title, modifier.then(if (enabled) Modifier.clickable(role = Role.Switch) { onChange(!checked) } else Modifier),
        subtitle = subtitle, icon = icon, tone = tone,
    ) {
        NbSwitch(checked, onChange, enabled)
    }
}

@Composable
fun NbSwitch(checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Switch(
        checked = checked, onCheckedChange = onChange, enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedTrackColor = Nb.colors.brand, checkedThumbColor = Nb.colors.onBrand,
            uncheckedTrackColor = Nb.colors.surfaceAlt, uncheckedBorderColor = Nb.colors.borderStrong,
        ),
    )
}

/** Hairline between rows inside an [NbCard]. */
@Composable
fun RowDivider(inset: Dp = 70.dp) {
    Box(Modifier.padding(start = inset).fillMaxWidth().size(height = 1.dp, width = 0.dp).background(Nb.colors.border))
}

/** Pill filter tabs; the active one is maroon-tinted. */
@Composable
fun FilterTabs(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, label -> ChoicePill(label, i == selected, { onSelect(i) }) }
    }
}

/** Selectable pill (days, sites, options). */
@Composable
fun ChoicePill(label: String, selected: Boolean, onClick: () -> Unit, enabled: Boolean = true, icon: ImageVector? = null) {
    val p = Nb.colors.tone(Tone.Maroon)
    Row(
        Modifier.alpha(if (enabled) 1f else 0.5f).clip(CircleShape)
            .background(if (selected) p.bg else Nb.colors.card)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) p.border else Nb.colors.border, CircleShape)
            .clickable(enabled = enabled, role = Role.Checkbox, onClick = onClick)
            .heightIn(min = 40.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Icon(Icons.Rounded.Check, null, tint = p.fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        } else if (icon != null) {
            Icon(icon, null, tint = Nb.colors.inkMuted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, color = if (selected) p.fg else Nb.colors.inkSoft, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PillFlow(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

/** Big number tile. */
@Composable
fun StatTile(value: String, label: String, tone: Tone, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val p = Nb.colors.tone(tone)
    Column(
        modifier.clip(RoundedCornerShape(Nb.radius.lg)).background(p.bg).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        icon?.let { Icon(it, null, tint = p.fg, modifier = Modifier.size(20.dp)) }
        Text(value, style = MaterialTheme.typography.headlineMedium, color = if (tone == Tone.Navy) p.fg else Nb.colors.ink)
        Text(label, style = MaterialTheme.typography.bodySmall, color = if (tone == Tone.Navy) p.fg.copy(alpha = 0.75f) else Nb.colors.inkMuted)
    }
}

/** Friendly empty state. */
@Composable
fun EmptyState(icon: ImageVector, title: String, modifier: Modifier = Modifier, text: String? = null, tone: Tone = Tone.Neutral, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ToneIcon(icon, tone, 64.dp)
        Text(title, style = MaterialTheme.typography.titleMedium, color = Nb.colors.ink)
        text?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Nb.colors.inkMuted) }
        action?.invoke()
    }
}

/** Soft background circle for heroes. Place inside a Box with clipping. */
@Composable
fun Blob(color: Color, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(RoundedCornerShape(percent = 46)).background(color))
}

/**
 * Standard scrolling screen for a tab: big title, optional subtitle and trailing action, gutters,
 * section spacing. [onBack] shows a back button (for pushed screens).
 */
@Composable
fun ScreenColumn(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxSize().background(Nb.colors.canvas).verticalScroll(rememberScrollState())
            .statusBarsPadding().padding(horizontal = Nb.gutter).padding(top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        ScreenHeader(title, subtitle, onBack, trailing)
        content()
    }
}

@Composable
fun ScreenHeader(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.padding(end = 4.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Nb.colors.ink)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = Nb.colors.ink)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Nb.colors.inkMuted) }
        }
        trailing?.invoke(this)
    }
}

/** Content shown only in technical mode. */
@Composable
fun TechnicalOnly(content: @Composable () -> Unit) {
    if (Nb.technical) content()
}

/** Gentle fade-and-rise on first composition, staggered by [index] (capped so long lists don't drag). */
@Composable
fun FadeIn(index: Int = 0, content: @Composable () -> Unit) {
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val progress by animateFloatAsState(if (shown) 1f else 0f, tween(320, delayMillis = 40 * index.coerceAtMost(8)), label = "fade")
    Box(Modifier.graphicsLayer { alpha = progress; translationY = (1f - progress) * 24f }) { content() }
}

/** Edge-to-edge bottom padding for screens without the tab bar. */
fun Modifier.bottomSafe() = navigationBarsPadding()
