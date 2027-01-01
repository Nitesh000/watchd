package app.watchd.core.data.settings

import app.watchd.core.designsystem.component.CatalogLayout
import app.watchd.core.designsystem.component.DisplayPrefs
import app.watchd.core.designsystem.component.PosterTitle
import app.watchd.core.designsystem.component.ProgressStyle
import app.watchd.core.designsystem.component.ToggleWidth
import app.watchd.core.designsystem.haptics.VibrationLevel
import app.watchd.core.designsystem.theme.MotionLevel

enum class ThemeMode { System, Light, Dark }

/** The app's colours when wallpaper colours are off. Gruvbox is the default; Ember is the original brand palette. */
enum class ColorPalette {
    Ember,
    Catppuccin,
    Dracula,
    Nord,
    Gruvbox,
    TokyoNight,
    RosePine,
    Everforest,
    Solarized,
    Festive,
    Mono,
}

/** What the Continue tab shows. */
enum class ContinueFilter { All, MoviesTv, Anime }

/** Whose avatar, name and banner the Profile header shows. */
enum class ProfileIdentity { Trakt, AniList }

/** The tab the app opens on. */
enum class StartTab { Continue, MoviesTv, Anime, Profile }

/** How often the background sync runs. Exact air-time alerts are scheduled separately at each sync. */
enum class FetchInterval(val hours: Long) {
    Hours6(6),
    Hours8(8),
    Hours12(12),
    Hours24(24),
    Days2(48),
    Weekly(168),
}

/** How often automatic backups run. */
enum class BackupFrequency(val hours: Long) {
    Off(0),
    TwiceDaily(12),
    Daily(24),
    Weekly(168),
}

/**
 * Which automatic backups to keep. Older ones are deleted after each backup; the newest is always
 * kept, so a folder never ends up empty even if backups stopped running for a while.
 */
enum class BackupRetention(val keepCount: Int?, val keepDays: Long?) {
    LastFive(keepCount = 5, keepDays = null),
    Week(keepCount = null, keepDays = 7),
    Month(keepCount = null, keepDays = 30),
    ThreeMonths(keepCount = null, keepDays = 90),
    Forever(keepCount = null, keepDays = null),
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val amoledBlack: Boolean = false,
    /** Off by default so the chosen palette shows; wallpaper colors are opt-in (Android 12+). */
    val dynamicColor: Boolean = false,
    val palette: ColorPalette = ColorPalette.Gruvbox,
    val fetchInterval: FetchInterval = FetchInterval.Hours12,
    val wifiOnly: Boolean = false,
    val newEpisodeAlerts: Boolean = true,
    val hideAdult: Boolean = true,
    val spoilerSafe: Boolean = false,
    val showSpecials: Boolean = false,
    val crashReportsOptIn: Boolean = true,
    /** Poster grid columns; 0 picks a count from the screen width. */
    val gridColumns: Int = 0,
    val posterTitle: PosterTitle = PosterTitle.Below,
    val progressStyle: ProgressStyle = ProgressStyle.Wavy,
    val catalogLayout: CatalogLayout = CatalogLayout.Grid,
    val showRatings: Boolean = true,
    /** After each Trakt sync, raise AniList progress for mapped anime (when signed in to AniList). */
    val syncAniListProgress: Boolean = true,
    val startTab: StartTab = StartTab.Continue,
    val showMoviesTvTab: Boolean = true,
    val showAnimeTab: Boolean = true,
    /** Manga (and light novels) next to anime in the Anime tab and search. Off until turned on. */
    val showManga: Boolean = false,
    /** Episodes and time left on each Up next row and in total. */
    val showTimeLeft: Boolean = true,
    val continueFilter: ContinueFilter = ContinueFilter.All,
    val profileIdentity: ProfileIdentity = ProfileIdentity.Trakt,
    /** Remember searches on this device. */
    val saveSearchHistory: Boolean = true,
    /** Blocks screenshots and blanks the app in the recent-apps view (FLAG_SECURE). */
    val secureScreen: Boolean = false,
    val backupFrequency: BackupFrequency = BackupFrequency.Off,
    val backupRetention: BackupRetention = BackupRetention.LastFive,
    /** A folder the user picked (a SAF tree URI) that automatic backups are written to. */
    val backupFolder: String? = null,
    /** When the last automatic backup finished, in epoch millis. */
    val lastBackupAt: Long? = null,
    /** How strongly buttons, toggles and gestures vibrate. */
    val vibration: VibrationLevel = VibrationLevel.Normal,
    val motion: MotionLevel = MotionLevel.Subtle,
    val toggleWidth: ToggleWidth = ToggleWidth.Steady,
    /** A light tick on every tap, not only on toggles and confirmations. */
    val tapVibration: Boolean = true,
    /** Home screen widgets follow the app's theme, or use their own below. */
    val widgetMatchApp: Boolean = true,
    val widgetPalette: ColorPalette = ColorPalette.Gruvbox,
    /** Wallpaper colors for widgets (Android 12+), when not matching the app. */
    val widgetWallpaper: Boolean = false,
    val widgetMode: ThemeMode = ThemeMode.System,
    /** Let the wallpaper show through widget backgrounds a little. */
    val widgetTranslucent: Boolean = false,
    /**
     * Anime and manga at all. Off, Watchd is for movies and TV only: no Anime tab, no anime in
     * search, lists or stats, and AniList counts as signed out (the sign-in stays saved).
     */
    val animeEnabled: Boolean = true,
    /** "Made by" on title pages: key crew, studios, companies and networks. */
    val showCredits: Boolean = true,
) {
    /** The Anime tab shows only while anime is on; Movies & TV then can't be hidden. */
    val animeTabVisible: Boolean get() = animeEnabled && showAnimeTab
    val moviesTvTabVisible: Boolean get() = showMoviesTvTab || !animeTabVisible

    /** The start tab, falling back to Continue when the chosen tab is hidden. */
    val effectiveStartTab: StartTab get() = when {
        startTab == StartTab.MoviesTv && !moviesTvTabVisible -> StartTab.Continue
        startTab == StartTab.Anime && !animeTabVisible -> StartTab.Continue
        else -> startTab
    }

    val display: DisplayPrefs get() = DisplayPrefs(
        gridColumns,
        posterTitle,
        catalogLayout,
        showRatings,
        progressStyle,
        animeEnabled,
        showCredits,
        toggleWidth,
    )
}
