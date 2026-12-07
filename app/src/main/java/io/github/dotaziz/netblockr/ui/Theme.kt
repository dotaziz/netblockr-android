package io.github.dotaziz.netblockr.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/*
 * Visual language (see ui/DESIGN.md): white canvas, flat tinted panels instead of shadows,
 * big radii, pill buttons and labels, one maroon brand colour, navy as the single strong anchor.
 */

/** Semantic tones for panels, labels and icon tiles. Pick by meaning, not decoration. */
enum class Tone { Maroon, Green, Sun, Coral, Blue, Lavender, Neutral, Navy }

@Immutable
data class TonePalette(val fg: Color, val bg: Color, val border: Color)

@Immutable
data class NbColors(
    val canvas: Color,
    val surfaceAlt: Color,
    val card: Color,
    val ink: Color,
    val inkSoft: Color,
    val inkMuted: Color,
    val inkFaint: Color,
    val border: Color,
    val borderStrong: Color,
    val brand: Color,
    val onBrand: Color,
    val danger: Color,
    private val tones: Map<Tone, TonePalette>,
) {
    fun tone(tone: Tone) = tones.getValue(tone)
}

private val LightNb = NbColors(
    canvas = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFF7F6F3),
    card = Color(0xFFFFFFFF),
    ink = Color(0xFF1C2230),
    inkSoft = Color(0xFF3A4250),
    inkMuted = Color(0xFF5E6773),
    inkFaint = Color(0xFFA7AEB8),
    border = Color(0xFFE8E7E1),
    borderStrong = Color(0xFFD2D5CD),
    brand = Color(0xFF800000),
    onBrand = Color.White,
    danger = Color(0xFFD63A3A),
    tones = mapOf(
        Tone.Maroon to TonePalette(Color(0xFF800000), Color(0xFFFBEDEB), Color(0xFFEDBCB5)),
        Tone.Green to TonePalette(Color(0xFF0F7A43), Color(0xFFEBF7F0), Color(0xFF9FD8B6)),
        Tone.Sun to TonePalette(Color(0xFF7A4A00), Color(0xFFFFF3DC), Color(0xFFFFD58F)),
        Tone.Coral to TonePalette(Color(0xFFC2410C), Color(0xFFFFEDE4), Color(0xFFFFC1AA)),
        Tone.Blue to TonePalette(Color(0xFF1F5FCC), Color(0xFFE7F1FF), Color(0xFF9EC5FE)),
        Tone.Lavender to TonePalette(Color(0xFF6F42C1), Color(0xFFF0EAFA), Color(0xFFC5B3E7)),
        Tone.Neutral to TonePalette(Color(0xFF3A4250), Color(0xFFF1F1EC), Color(0xFFD2D5CD)),
        Tone.Navy to TonePalette(Color(0xFFFFFFFF), Color(0xFF0E2140), Color(0xFF1B3257)),
    ),
)

private val DarkNb = NbColors(
    canvas = Color(0xFF121418),
    surfaceAlt = Color(0xFF1A1D22),
    card = Color(0xFF181B20),
    ink = Color(0xFFECEDEF),
    inkSoft = Color(0xFFCDD1D6),
    inkMuted = Color(0xFF9AA2AD),
    inkFaint = Color(0xFF5E6672),
    border = Color(0xFF2A2E35),
    borderStrong = Color(0xFF3A3F47),
    brand = Color(0xFFFF8A7E),
    onBrand = Color(0xFF3A0000),
    danger = Color(0xFFFF8A80),
    tones = mapOf(
        Tone.Maroon to TonePalette(Color(0xFFFFB4A8), Color(0xFF3A1C1A), Color(0xFF5C2A26)),
        Tone.Green to TonePalette(Color(0xFF7FD6A4), Color(0xFF14291E), Color(0xFF24503A)),
        Tone.Sun to TonePalette(Color(0xFFFFCF7A), Color(0xFF2E2414), Color(0xFF5A4520)),
        Tone.Coral to TonePalette(Color(0xFFFFA98A), Color(0xFF331E16), Color(0xFF5E3424)),
        Tone.Blue to TonePalette(Color(0xFF9CC2FF), Color(0xFF15223A), Color(0xFF26406B)),
        Tone.Lavender to TonePalette(Color(0xFFC9B2F2), Color(0xFF231B33), Color(0xFF41325E)),
        Tone.Neutral to TonePalette(Color(0xFFCDD1D6), Color(0xFF1F2227), Color(0xFF353A42)),
        Tone.Navy to TonePalette(Color(0xFFFFFFFF), Color(0xFF16294A), Color(0xFF26406B)),
    ),
)

private val LocalNbColors = staticCompositionLocalOf { LightNb }

/** True when the person opted into technical mode: raw domains, DNS, lists and engine details. */
val LocalTechnical = staticCompositionLocalOf { false }

/** Design tokens. `Nb.colors.ink`, `Nb.colors.tone(Tone.Green).bg`, `Nb.radius.lg`, `Nb.gutter`. */
object Nb {
    val colors: NbColors
        @Composable @ReadOnlyComposable get() = LocalNbColors.current

    val technical: Boolean
        @Composable @ReadOnlyComposable get() = LocalTechnical.current

    object radius {
        val xs = 8.dp
        val sm = 12.dp
        val md = 16.dp
        val lg = 20.dp
        val xl = 28.dp
        val sheet = 36.dp
    }

    val gutter = 20.dp
    val sectionGap = 28.dp
}

private fun headline(size: Int, line: Int, weight: FontWeight = FontWeight.SemiBold) =
    TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = (-0.02).em)

private fun body(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

// Headings 600 with tight tracking, body airy.
private val NbTypography = Typography(
    displaySmall = headline(34, 40),
    headlineLarge = headline(30, 36),
    headlineMedium = headline(26, 32),
    headlineSmall = headline(22, 28),
    titleLarge = headline(20, 26),
    titleMedium = headline(16, 22),
    titleSmall = headline(14, 20),
    bodyLarge = body(16, 24),
    bodyMedium = body(14, 21),
    bodySmall = body(12, 18),
    labelLarge = body(14, 20, FontWeight.SemiBold),
    labelMedium = body(12, 16, FontWeight.Medium),
    labelSmall = body(11, 14, FontWeight.Medium),
)

private val NbShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun NetBlockrTheme(technical: Boolean = false, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val nb = if (dark) DarkNb else LightNb
    // Material components (dialogs, switches, text fields) pick these up.
    val scheme = if (dark) {
        darkColorScheme(
            primary = nb.brand, onPrimary = nb.onBrand,
            primaryContainer = nb.tone(Tone.Maroon).bg, onPrimaryContainer = nb.tone(Tone.Maroon).fg,
            secondaryContainer = nb.tone(Tone.Maroon).bg, onSecondaryContainer = nb.tone(Tone.Maroon).fg,
            background = nb.canvas, onBackground = nb.ink, surface = nb.canvas, onSurface = nb.ink,
            surfaceVariant = nb.surfaceAlt, onSurfaceVariant = nb.inkMuted,
            surfaceContainerLowest = nb.canvas, surfaceContainerLow = nb.surfaceAlt, surfaceContainer = nb.surfaceAlt,
            surfaceContainerHigh = nb.card, surfaceContainerHighest = nb.border,
            outline = nb.borderStrong, outlineVariant = nb.border, error = nb.danger,
        )
    } else {
        lightColorScheme(
            primary = nb.brand, onPrimary = nb.onBrand,
            primaryContainer = nb.tone(Tone.Maroon).bg, onPrimaryContainer = nb.tone(Tone.Maroon).fg,
            secondaryContainer = nb.tone(Tone.Maroon).bg, onSecondaryContainer = nb.tone(Tone.Maroon).fg,
            background = nb.canvas, onBackground = nb.ink, surface = nb.canvas, onSurface = nb.ink,
            surfaceVariant = nb.surfaceAlt, onSurfaceVariant = nb.inkMuted,
            surfaceContainerLowest = nb.canvas, surfaceContainerLow = nb.surfaceAlt, surfaceContainer = nb.surfaceAlt,
            surfaceContainerHigh = nb.card, surfaceContainerHighest = nb.border,
            outline = nb.borderStrong, outlineVariant = nb.border, error = nb.danger,
        )
    }
    CompositionLocalProvider(LocalNbColors provides nb, LocalTechnical provides technical) {
        MaterialTheme(colorScheme = scheme, typography = NbTypography, shapes = NbShapes, content = content)
    }
}
