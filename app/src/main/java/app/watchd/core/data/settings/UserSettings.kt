package app.watchd.core.data.settings

enum class ThemeMode { System, Light, Dark }

/** How often the background sync runs. Exact air-time alerts are scheduled separately at each sync. */
enum class FetchInterval(val hours: Long) {
    Hours6(6),
    Hours8(8),
    Hours12(12),
    Hours24(24),
    Days2(48),
    Weekly(168),
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val amoledBlack: Boolean = false,
    /** Off by default so the Ember brand palette shows; wallpaper colors are opt-in (Android 12+). */
    val dynamicColor: Boolean = false,
    val fetchInterval: FetchInterval = FetchInterval.Hours12,
    val wifiOnly: Boolean = false,
    val newEpisodeAlerts: Boolean = true,
    val hideAdult: Boolean = true,
    val spoilerSafe: Boolean = false,
    val showSpecials: Boolean = false,
    val crashReportsOptIn: Boolean = false,
)
