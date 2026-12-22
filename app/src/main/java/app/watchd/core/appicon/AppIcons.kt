package app.watchd.core.appicon

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import app.watchd.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Launcher icon styles. Each is an `<activity-alias>` in the manifest named `.Icon<Name>`. */
enum class AppIcon(
    @StringRes val label: Int,
    @DrawableRes val background: Int,
    @DrawableRes val foreground: Int,
) {
    Classic(R.string.icon_classic, R.drawable.ic_launcher_classic_background, R.drawable.ic_launcher_foreground),
    Midnight(
        R.string.icon_midnight,
        R.drawable.ic_launcher_midnight_background,
        R.drawable.ic_launcher_midnight_foreground,
    ),
    Paper(R.string.icon_paper, R.drawable.ic_launcher_paper_background, R.drawable.ic_launcher_paper_foreground),
    Glacier(
        R.string.icon_glacier,
        R.drawable.ic_launcher_glacier_background,
        R.drawable.ic_launcher_glacier_foreground,
    ),
    Sunset(R.string.icon_sunset, R.drawable.ic_launcher_sunset_background, R.drawable.ic_launcher_sunset_foreground),
    Holiday(
        R.string.icon_holiday,
        R.drawable.ic_launcher_holiday_background,
        R.drawable.ic_launcher_holiday_foreground,
    ),
    Bold(R.string.icon_bold, R.drawable.ic_launcher_bold_background, R.drawable.ic_launcher_bold_foreground),
    Hairline(
        R.string.icon_hairline,
        R.drawable.ic_launcher_hairline_background,
        R.drawable.ic_launcher_hairline_foreground,
    ),
    Neon(R.string.icon_neon, R.drawable.ic_launcher_neon_background, R.drawable.ic_launcher_neon_foreground),
    Retro(R.string.icon_retro, R.drawable.ic_launcher_retro_background, R.drawable.ic_launcher_retro_foreground),
    ;

    companion object {
        /** The alias the manifest enables, used until someone picks another icon. */
        val Default = Retro
    }
}

/** Switches the launcher icon by enabling one alias and disabling the rest. */
@Singleton
class AppIcons @Inject constructor(@ApplicationContext private val context: Context) {
    private val packages get() = context.packageManager

    private fun component(icon: AppIcon) = ComponentName(context.packageName, "app.watchd.Icon${icon.name}")

    fun current(): AppIcon = AppIcon.entries.firstOrNull { icon ->
        when (packages.getComponentEnabledSetting(component(icon))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == AppIcon.Default
            else -> false
        }
    } ?: AppIcon.Default

    /** Enables the new icon before disabling the old, so the app is never missing from the launcher. */
    fun set(icon: AppIcon) {
        packages.setComponentEnabledSetting(
            component(icon),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        AppIcon.entries.filter { it != icon }.forEach {
            packages.setComponentEnabledSetting(
                component(it),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
