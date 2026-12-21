package app.watchd.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import app.watchd.core.data.settings.ColorPalette

/**
 * The few colours that define a palette. The rest of the Material scheme (containers, surface
 * steps, outlines) is mixed from these, so every palette keeps the same contrast rules.
 */
internal class PaletteTones(
    val background: Color,
    /** The most raised surface: sheets, cards, the nav pill. */
    val raised: Color,
    val text: Color,
    val muted: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val error: Color,
)

internal class PaletteSpec(val dark: PaletteTones, val light: PaletteTones)

fun ColorPalette.scheme(dark: Boolean): ColorScheme = when (this) {
    ColorPalette.Ember -> if (dark) WatchdDarkColors else WatchdLightColors
    else -> spec().let { if (dark) it.dark.darkScheme() else it.light.lightScheme() }
}

/** Background, primary, secondary and tertiary: what the palette picker's swatch shows. */
fun ColorScheme.swatch(): List<Color> = listOf(background, primary, secondary, tertiary)

private const val CONTRAST_OFFSET = 0.05f

private fun contrast(a: Color, b: Color): Float {
    val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
    return (hi + CONTRAST_OFFSET) / (lo + CONTRAST_OFFSET)
}

/** White or the palette's darkest ink, whichever reads better on [accent]. */
private fun onAccent(accent: Color, ink: Color): Color =
    if (contrast(accent, ink) >= contrast(accent, Color.White)) ink else Color.White

private fun PaletteTones.darkScheme(): ColorScheme {
    val ink = lerp(background, Color.Black, 0.4f)
    fun container(accent: Color) = lerp(background, accent, 0.3f)
    fun onContainer(accent: Color) = lerp(accent, Color.White, 0.55f)
    fun step(f: Float) = lerp(background, raised, f)
    return darkColorScheme(
        primary = primary,
        onPrimary = onAccent(primary, ink),
        primaryContainer = container(primary),
        onPrimaryContainer = onContainer(primary),
        inversePrimary = lerp(primary, Color.Black, 0.35f),
        secondary = secondary,
        onSecondary = onAccent(secondary, ink),
        secondaryContainer = container(secondary),
        onSecondaryContainer = onContainer(secondary),
        tertiary = tertiary,
        onTertiary = onAccent(tertiary, ink),
        tertiaryContainer = container(tertiary),
        onTertiaryContainer = onContainer(tertiary),
        error = error,
        onError = onAccent(error, ink),
        errorContainer = container(error),
        onErrorContainer = onContainer(error),
        background = background,
        onBackground = text,
        surface = background,
        onSurface = text,
        surfaceVariant = step(0.85f),
        onSurfaceVariant = muted,
        surfaceTint = primary,
        inverseSurface = text,
        inverseOnSurface = background,
        outline = lerp(muted, background, 0.35f),
        outlineVariant = step(1.2f),
        surfaceDim = background,
        surfaceBright = step(1.25f),
        surfaceContainerLowest = lerp(background, Color.Black, 0.3f),
        surfaceContainerLow = step(0.3f),
        surfaceContainer = step(0.5f),
        surfaceContainerHigh = step(0.75f),
        surfaceContainerHighest = raised,
    )
}

private fun PaletteTones.lightScheme(): ColorScheme {
    val ink = lerp(text, Color.Black, 0.5f)
    fun container(accent: Color) = lerp(background, accent, 0.18f)
    fun onContainer(accent: Color) = lerp(accent, Color.Black, 0.45f)
    fun step(f: Float) = lerp(background, raised, f)
    return lightColorScheme(
        primary = primary,
        onPrimary = onAccent(primary, ink),
        primaryContainer = container(primary),
        onPrimaryContainer = onContainer(primary),
        inversePrimary = lerp(primary, Color.White, 0.45f),
        secondary = secondary,
        onSecondary = onAccent(secondary, ink),
        secondaryContainer = container(secondary),
        onSecondaryContainer = onContainer(secondary),
        tertiary = tertiary,
        onTertiary = onAccent(tertiary, ink),
        tertiaryContainer = container(tertiary),
        onTertiaryContainer = onContainer(tertiary),
        error = error,
        onError = Color.White,
        errorContainer = container(error),
        onErrorContainer = onContainer(error),
        background = background,
        onBackground = text,
        surface = background,
        onSurface = text,
        surfaceVariant = step(0.9f),
        onSurfaceVariant = muted,
        surfaceTint = primary,
        inverseSurface = text,
        inverseOnSurface = background,
        outline = lerp(muted, background, 0.25f),
        outlineVariant = step(1.3f),
        surfaceDim = step(1.1f),
        surfaceBright = background,
        surfaceContainerLowest = lerp(background, Color.White, 0.6f),
        surfaceContainerLow = step(0.3f),
        surfaceContainer = step(0.5f),
        surfaceContainerHigh = step(0.75f),
        surfaceContainerHighest = raised,
    )
}

@Suppress("CyclomaticComplexMethod", "LongMethod", "MagicNumber")
private fun ColorPalette.spec(): PaletteSpec = when (this) {
    // Catppuccin Mocha and Latte.
    ColorPalette.Catppuccin -> PaletteSpec(
        dark = PaletteTones(
            background = Color(0xFF1E1E2E),
            raised = Color(0xFF313244),
            text = Color(0xFFCDD6F4),
            muted = Color(0xFFA6ADC8),
            primary = Color(0xFFCBA6F7),
            secondary = Color(0xFF89B4FA),
            tertiary = Color(0xFFF5C2E7),
            error = Color(0xFFF38BA8),
        ),
        light = PaletteTones(
            background = Color(0xFFEFF1F5),
            raised = Color(0xFFDCE0E8),
            text = Color(0xFF4C4F69),
            muted = Color(0xFF6C6F85),
            primary = Color(0xFF8839EF),
            secondary = Color(0xFF1E66F5),
            tertiary = Color(0xFFD9469C),
            error = Color(0xFFD20F39),
        ),
    )
    // Dracula and its light sibling, Alucard.
    ColorPalette.Dracula -> PaletteSpec(
        dark = PaletteTones(
            background = Color(0xFF282A36),
            raised = Color(0xFF44475A),
            text = Color(0xFFF8F8F2),
            muted = Color(0xFFA4ADD3),
            primary = Color(0xFFBD93F9),
            secondary = Color(0xFF8BE9FD),
            tertiary = Color(0xFFFF79C6),
            error = Color(0xFFFF5555),
        ),
        light = PaletteTones(
            background = Color(0xFFFFFBEB),
            raised = Color(0xFFECE6CC),
            text = Color(0xFF1F1F1F),
            muted = Color(0xFF635D97),
            primary = Color(0xFF644AC9),
            secondary = Color(0xFF036A96),
            tertiary = Color(0xFFA3144D),
            error = Color(0xFFCB3A2A),
        ),
    )
    // Nord: Polar Night, Snow Storm, Frost and Aurora.
    ColorPalette.Nord -> PaletteSpec(
        dark = PaletteTones(
            background = Color(0xFF2E3440),
            raised = Color(0xFF434C5E),
            text = Color(0xFFECEFF4),
            muted = Color(0xFFB4BCCB),
            primary = Color(0xFF88C0D0),
            secondary = Color(0xFF81A1C1),
            tertiary = Color(0xFFB48EAD),
            error = Color(0xFFBF616A),
        ),
        light = PaletteTones(
            background = Color(0xFFECEFF4),
            raised = Color(0xFFD8DEE9),
            text = Color(0xFF2E3440),
            muted = Color(0xFF4C566A),
            primary = Color(0xFF4C6E96),
            secondary = Color(0xFF3B6E7A),
            tertiary = Color(0xFF8A5E83),
            error = Color(0xFFA5414B),
        ),
    )
    ColorPalette.Gruvbox -> PaletteSpec(
        dark = PaletteTones(
            background = Color(0xFF282828),
            raised = Color(0xFF504945),
            text = Color(0xFFEBDBB2),
            muted = Color(0xFFBDAE93),
            primary = Color(0xFFFE8019),
            secondary = Color(0xFF8EC07C),
            tertiary = Color(0xFFFABD2F),
            error = Color(0xFFFB4934),
        ),
        light = PaletteTones(
            background = Color(0xFFFBF1C7),
            raised = Color(0xFFEBDBB2),
            text = Color(0xFF3C3836),
            muted = Color(0xFF665C54),
            primary = Color(0xFFAF3A03),
            secondary = Color(0xFF427B58),
            tertiary = Color(0xFF8F5B00),
            error = Color(0xFF9D0006),
        ),
    )
    // Tokyo Night and Tokyo Night Day.
    ColorPalette.TokyoNight -> PaletteSpec(
        dark = PaletteTones(
            background = Color(0xFF1A1B26),
            raised = Color(0xFF2F334D),
            text = Color(0xFFC0CAF5),
            muted = Color(0xFF9AA5CE),
            primary = Color(0xFF7AA2F7),
            secondary = Color(0xFF7DCFFF),
            tertiary = Color(0xFFBB9AF7),
            error = Color(0xFFF7768E),
        ),
        light = PaletteTones(
            background = Color(0xFFE1E2E7),
            raised = Color(0xFFC4C8DA),
            text = Color(0xFF3760BF),
            muted = Color(0xFF6172B0),
            primary = Color(0xFF2E7DE9),
            secondary = Color(0xFF007197),
            tertiary = Color(0xFF9854F1),
            error = Color(0xFFF52A65),
        ),
    )
    // Rosé Pine and Rosé Pine Dawn.
    ColorPalette.RosePine -> PaletteSpec(
        dark = PaletteTones(
            background = Color(0xFF191724),
            raised = Color(0xFF26233A),
            text = Color(0xFFE0DEF4),
            muted = Color(0xFF908CAA),
            primary = Color(0xFFEBBCBA),
            secondary = Color(0xFF9CCFD8),
            tertiary = Color(0xFFC4A7E7),
            error = Color(0xFFEB6F92),
        ),
        light = PaletteTones(
            background = Color(0xFFFAF4ED),
            raised = Color(0xFFF2E9E1),
            text = Color(0xFF575279),
            muted = Color(0xFF797593),
            primary = Color(0xFFB4637A),
            secondary = Color(0xFF286983),
            tertiary = Color(0xFF907AA9),
            error = Color(0xFFB4637A),
        ),
    )
    ColorPalette.Everforest -> PaletteSpec(
        dark = PaletteTones(
            background = Color(0xFF2D353B),
            raised = Color(0xFF475258),
            text = Color(0xFFD3C6AA),
            muted = Color(0xFF9DA9A0),
            primary = Color(0xFFA7C080),
            secondary = Color(0xFF7FBBB3),
            tertiary = Color(0xFFD699B6),
            error = Color(0xFFE67E80),
        ),
        light = PaletteTones(
            background = Color(0xFFFDF6E3),
            raised = Color(0xFFEFEBD4),
            text = Color(0xFF5C6A72),
            muted = Color(0xFF829181),
            primary = Color(0xFF6A7A00),
            secondary = Color(0xFF2F7FAE),
            tertiary = Color(0xFFB8509A),
            error = Color(0xFFE0393E),
        ),
    )
    ColorPalette.Solarized -> PaletteSpec(
        dark = PaletteTones(
            background = Color(0xFF002B36),
            raised = Color(0xFF0E4552),
            text = Color(0xFFEEE8D5),
            muted = Color(0xFF93A1A1),
            primary = Color(0xFF268BD2),
            secondary = Color(0xFF2AA198),
            tertiary = Color(0xFFD33682),
            error = Color(0xFFDC322F),
        ),
        light = PaletteTones(
            background = Color(0xFFFDF6E3),
            raised = Color(0xFFEEE8D5),
            text = Color(0xFF073642),
            muted = Color(0xFF586E75),
            primary = Color(0xFF1F6FA8),
            secondary = Color(0xFF1E7A73),
            tertiary = Color(0xFFB02A6C),
            error = Color(0xFFC42D2A),
        ),
    )
    // Pine green, berry red and candle gold.
    ColorPalette.Festive -> PaletteSpec(
        dark = PaletteTones(
            background = Color(0xFF0E1712),
            raised = Color(0xFF223328),
            text = Color(0xFFF4EFE6),
            muted = Color(0xFFB5C2B8),
            primary = Color(0xFFEF5A5F),
            secondary = Color(0xFF55C08D),
            tertiary = Color(0xFFF2C14E),
            error = Color(0xFFFFB4AB),
        ),
        light = PaletteTones(
            background = Color(0xFFFBF7F0),
            raised = Color(0xFFEDE5D6),
            text = Color(0xFF1E2A22),
            muted = Color(0xFF4F5E54),
            primary = Color(0xFFB3202A),
            secondary = Color(0xFF1F7A4D),
            tertiary = Color(0xFF8A6100),
            error = Color(0xFFBA1A1A),
        ),
    )
    ColorPalette.Mono -> PaletteSpec(
        dark = PaletteTones(
            background = Color(0xFF0A0A0A),
            raised = Color(0xFF262626),
            text = Color(0xFFF5F5F5),
            muted = Color(0xFFA3A3A3),
            primary = Color(0xFFF5F5F5),
            secondary = Color(0xFFD4D4D4),
            tertiary = Color(0xFFA3A3A3),
            error = Color(0xFFFF8A80),
        ),
        light = PaletteTones(
            background = Color(0xFFFAFAFA),
            raised = Color(0xFFE5E5E5),
            text = Color(0xFF0A0A0A),
            muted = Color(0xFF525252),
            primary = Color(0xFF171717),
            secondary = Color(0xFF404040),
            tertiary = Color(0xFF737373),
            error = Color(0xFFB3261E),
        ),
    )
    ColorPalette.Ember -> error("Ember has hand-tuned schemes")
}
