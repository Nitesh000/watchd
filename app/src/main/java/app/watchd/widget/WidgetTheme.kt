package app.watchd.widget

import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.glance.GlanceTheme
import androidx.glance.material3.ColorProviders
import app.watchd.core.data.settings.ColorPalette
import app.watchd.core.data.settings.ThemeMode
import app.watchd.core.data.settings.UserSettings
import app.watchd.core.designsystem.theme.scheme
import app.watchd.core.designsystem.theme.toAmoled
import kotlinx.coroutines.flow.first

/** The colours a widget draws with: a light and a dark scheme and which of them to use. */
internal data class WidgetLook(val light: ColorScheme, val dark: ColorScheme, val mode: ThemeMode)

/**
 * Widgets follow the app's theme (palette, wallpaper colors, light or dark, AMOLED) unless the
 * user gave them their own in Settings. The background is the scheme's container tone, so cards
 * inside it read as raised; translucent lets the wallpaper through.
 */
internal fun UserSettings.widgetLook(context: Context): WidgetLook {
    val wallpaper = if (widgetMatchApp) dynamicColor else widgetWallpaper
    val palette = if (widgetMatchApp) palette else widgetPalette
    val amoled = widgetMatchApp && amoledBlack
    fun scheme(dark: Boolean) =
        baseScheme(context, wallpaper, palette, dark).forWidget(dark && amoled, widgetTranslucent)
    return WidgetLook(scheme(false), scheme(true), if (widgetMatchApp) themeMode else widgetMode)
}

private fun baseScheme(context: Context, wallpaper: Boolean, palette: ColorPalette, dark: Boolean): ColorScheme =
    if (wallpaper && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        palette.scheme(dark)
    }

private fun ColorScheme.forWidget(amoled: Boolean, translucent: Boolean): ColorScheme {
    val scheme = if (amoled) toAmoled() else this
    val ground = if (amoled) scheme.background else scheme.surfaceContainer
    return scheme.copy(
        background = if (translucent) ground.copy(alpha = TRANSLUCENT) else ground,
        // Cards inside the widget.
        surfaceVariant = scheme.surfaceContainerHighest,
    )
}

internal suspend fun Context.widgetLook(): WidgetLook =
    widgetGraph().settingsRepository().settings.first().widgetLook(this)

@Composable
internal fun WatchdWidgetTheme(look: WidgetLook, content: @Composable () -> Unit) {
    val colors = when (look.mode) {
        ThemeMode.System -> ColorProviders(light = look.light, dark = look.dark)
        ThemeMode.Light -> ColorProviders(look.light)
        ThemeMode.Dark -> ColorProviders(look.dark)
    }
    GlanceTheme(colors = colors, content = content)
}

private const val TRANSLUCENT = 0.82f
