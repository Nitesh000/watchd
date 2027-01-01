package app.watchd.core.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.watchd.core.designsystem.component.CatalogLayout
import app.watchd.core.designsystem.component.PosterTitle
import app.watchd.core.designsystem.component.ProgressStyle
import app.watchd.core.designsystem.component.ToggleWidth
import app.watchd.core.designsystem.haptics.VibrationLevel
import app.watchd.core.designsystem.theme.MotionLevel
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// One small setter per setting keeps call sites obvious, so the function count grows with the settings.
@Suppress("TooManyFunctions")
@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val settings: Flow<UserSettings> = dataStore.data.map { it.toSettings() }

    suspend fun setThemeMode(mode: ThemeMode) = dataStore.edit { it[Keys.ThemeMode] = mode.name }
    suspend fun setAmoledBlack(enabled: Boolean) = dataStore.edit { it[Keys.Amoled] = enabled }
    suspend fun setDynamicColor(enabled: Boolean) = dataStore.edit { it[Keys.DynamicColor] = enabled }

    /** Picking a palette turns wallpaper colours off, so the choice shows straight away. */
    suspend fun setPalette(palette: ColorPalette) = dataStore.edit {
        it[Keys.Palette] = palette.name
        it[Keys.DynamicColor] = false
    }
    suspend fun setFetchInterval(interval: FetchInterval) = dataStore.edit { it[Keys.FetchInterval] = interval.name }
    suspend fun setWifiOnly(enabled: Boolean) = dataStore.edit { it[Keys.WifiOnly] = enabled }
    suspend fun setNewEpisodeAlerts(enabled: Boolean) = dataStore.edit { it[Keys.Alerts] = enabled }
    suspend fun setHideAdult(enabled: Boolean) = dataStore.edit { it[Keys.HideAdult] = enabled }
    suspend fun setSpoilerSafe(enabled: Boolean) = dataStore.edit { it[Keys.SpoilerSafe] = enabled }
    suspend fun setShowSpecials(enabled: Boolean) = dataStore.edit { it[Keys.Specials] = enabled }
    suspend fun setCrashReportsOptIn(enabled: Boolean) = dataStore.edit { it[Keys.CrashReports] = enabled }

    suspend fun setGridColumns(columns: Int) = dataStore.edit { it[Keys.GridColumns] = columns }
    suspend fun setPosterTitle(position: PosterTitle) = dataStore.edit { it[Keys.PosterTitle] = position.name }
    suspend fun setProgressStyle(style: ProgressStyle) = dataStore.edit { it[Keys.ProgressStyle] = style.name }

    suspend fun setVibration(level: VibrationLevel) = dataStore.edit { it[Keys.Vibration] = level.name }

    suspend fun setMotion(level: MotionLevel) = dataStore.edit { it[Keys.Motion] = level.name }

    suspend fun setToggleWidth(width: ToggleWidth) = dataStore.edit { it[Keys.ToggleWidth] = width.name }

    suspend fun setTapVibration(on: Boolean) = dataStore.edit { it[Keys.TapVibration] = on }

    suspend fun setWidgetMatchApp(on: Boolean) = dataStore.edit { it[Keys.WidgetMatchApp] = on }

    suspend fun setWidgetPalette(palette: ColorPalette) = dataStore.edit {
        it[Keys.WidgetPalette] = palette.name
        it[Keys.WidgetWallpaper] = false
    }

    suspend fun setWidgetWallpaper(on: Boolean) = dataStore.edit { it[Keys.WidgetWallpaper] = on }

    suspend fun setWidgetMode(mode: ThemeMode) = dataStore.edit { it[Keys.WidgetMode] = mode.name }

    suspend fun setWidgetTranslucent(on: Boolean) = dataStore.edit { it[Keys.WidgetTranslucent] = on }

    suspend fun setAnimeEnabled(on: Boolean) = dataStore.edit { it[Keys.AnimeEnabled] = on }
    suspend fun setShowCredits(on: Boolean) = dataStore.edit { it[Keys.ShowCredits] = on }
    suspend fun setCatalogLayout(layout: CatalogLayout) = dataStore.edit { it[Keys.CatalogLayout] = layout.name }
    suspend fun setShowRatings(enabled: Boolean) = dataStore.edit { it[Keys.ShowRatings] = enabled }

    suspend fun setSyncAniListProgress(enabled: Boolean) = dataStore.edit { it[Keys.SyncAniList] = enabled }
    suspend fun setStartTab(tab: StartTab) = dataStore.edit { it[Keys.StartTab] = tab.name }

    suspend fun setShowMoviesTvTab(enabled: Boolean) = dataStore.edit {
        // One of the two content tabs always stays.
        it[Keys.ShowMoviesTv] = enabled || it[Keys.ShowAnime] == false
    }
    suspend fun setShowManga(enabled: Boolean) = dataStore.edit { it[Keys.ShowManga] = enabled }
    suspend fun setSaveSearchHistory(enabled: Boolean) = dataStore.edit { it[Keys.SaveSearchHistory] = enabled }
    suspend fun setSecureScreen(enabled: Boolean) = dataStore.edit { it[Keys.SecureScreen] = enabled }
    suspend fun setShowTimeLeft(enabled: Boolean) = dataStore.edit { it[Keys.ShowTimeLeft] = enabled }
    suspend fun setBackupFrequency(value: BackupFrequency) = dataStore.edit { it[Keys.BackupFrequency] = value.name }

    suspend fun setBackupRetention(value: BackupRetention) = dataStore.edit { it[Keys.BackupRetention] = value.name }
    suspend fun setBackupFolder(uri: String?) = dataStore.edit {
        if (uri == null) it.remove(Keys.BackupFolder) else it[Keys.BackupFolder] = uri
    }
    suspend fun setLastBackupAt(millis: Long) = dataStore.edit { it[Keys.LastBackupAt] = millis }
    suspend fun setShowAnimeTab(enabled: Boolean) = dataStore.edit {
        it[Keys.ShowAnime] = enabled || it[Keys.ShowMoviesTv] == false
    }
    suspend fun setContinueFilter(filter: ContinueFilter) = dataStore.edit { it[Keys.ContinueFilter] = filter.name }
    suspend fun setProfileIdentity(identity: ProfileIdentity) =
        dataStore.edit { it[Keys.ProfileIdentity] = identity.name }
}

private fun Preferences.toSettings(): UserSettings {
    val defaults = UserSettings()
    return UserSettings(
        themeMode = enumOr(this[Keys.ThemeMode], defaults.themeMode),
        amoledBlack = getOr(Keys.Amoled, defaults.amoledBlack),
        dynamicColor = getOr(Keys.DynamicColor, defaults.dynamicColor),
        palette = enumOr(this[Keys.Palette], defaults.palette),
        fetchInterval = enumOr(this[Keys.FetchInterval], defaults.fetchInterval),
        wifiOnly = getOr(Keys.WifiOnly, defaults.wifiOnly),
        newEpisodeAlerts = getOr(Keys.Alerts, defaults.newEpisodeAlerts),
        hideAdult = getOr(Keys.HideAdult, defaults.hideAdult),
        spoilerSafe = getOr(Keys.SpoilerSafe, defaults.spoilerSafe),
        showSpecials = getOr(Keys.Specials, defaults.showSpecials),
        crashReportsOptIn = getOr(Keys.CrashReports, defaults.crashReportsOptIn),
        gridColumns = getOr(Keys.GridColumns, defaults.gridColumns),
        posterTitle = enumOr(this[Keys.PosterTitle], defaults.posterTitle),
        progressStyle = enumOr(this[Keys.ProgressStyle], defaults.progressStyle),
        vibration = enumOr(this[Keys.Vibration], defaults.vibration),
        motion = enumOr(this[Keys.Motion], defaults.motion),
        toggleWidth = enumOr(this[Keys.ToggleWidth], defaults.toggleWidth),
        tapVibration = getOr(Keys.TapVibration, defaults.tapVibration),
        widgetMatchApp = getOr(Keys.WidgetMatchApp, defaults.widgetMatchApp),
        widgetPalette = enumOr(this[Keys.WidgetPalette], defaults.widgetPalette),
        widgetWallpaper = getOr(Keys.WidgetWallpaper, defaults.widgetWallpaper),
        widgetMode = enumOr(this[Keys.WidgetMode], defaults.widgetMode),
        widgetTranslucent = getOr(Keys.WidgetTranslucent, defaults.widgetTranslucent),
        animeEnabled = getOr(Keys.AnimeEnabled, defaults.animeEnabled),
        showCredits = getOr(Keys.ShowCredits, defaults.showCredits),
        catalogLayout = enumOr(this[Keys.CatalogLayout], defaults.catalogLayout),
        showRatings = getOr(Keys.ShowRatings, defaults.showRatings),
        syncAniListProgress = getOr(Keys.SyncAniList, defaults.syncAniListProgress),
        startTab = enumOr(this[Keys.StartTab], defaults.startTab),
        showMoviesTvTab = getOr(Keys.ShowMoviesTv, defaults.showMoviesTvTab),
        showAnimeTab = getOr(Keys.ShowAnime, defaults.showAnimeTab),
        showManga = getOr(Keys.ShowManga, defaults.showManga),
        showTimeLeft = getOr(Keys.ShowTimeLeft, defaults.showTimeLeft),
        saveSearchHistory = getOr(Keys.SaveSearchHistory, defaults.saveSearchHistory),
        secureScreen = getOr(Keys.SecureScreen, defaults.secureScreen),
        backupFrequency = enumOr(this[Keys.BackupFrequency], defaults.backupFrequency),
        backupRetention = enumOr(this[Keys.BackupRetention], defaults.backupRetention),
        backupFolder = this[Keys.BackupFolder],
        lastBackupAt = this[Keys.LastBackupAt],
        continueFilter = enumOr(this[Keys.ContinueFilter], defaults.continueFilter),
        profileIdentity = enumOr(this[Keys.ProfileIdentity], defaults.profileIdentity),
    )
}

private inline fun <reified E : Enum<E>> enumOr(name: String?, fallback: E): E =
    name?.let { runCatching { enumValueOf<E>(it) }.getOrNull() } ?: fallback

private object Keys {
    val ThemeMode = stringPreferencesKey("theme_mode")
    val Amoled = booleanPreferencesKey("amoled_black")
    val DynamicColor = booleanPreferencesKey("dynamic_color")
    val Palette = stringPreferencesKey("color_palette")
    val FetchInterval = stringPreferencesKey("fetch_interval")
    val WifiOnly = booleanPreferencesKey("wifi_only")
    val Alerts = booleanPreferencesKey("new_episode_alerts")
    val HideAdult = booleanPreferencesKey("hide_adult")
    val SpoilerSafe = booleanPreferencesKey("spoiler_safe")
    val Specials = booleanPreferencesKey("show_specials")
    val CrashReports = booleanPreferencesKey("crash_reports_opt_in")
    val GridColumns = intPreferencesKey("grid_columns")
    val PosterTitle = stringPreferencesKey("poster_title")
    val ProgressStyle = stringPreferencesKey("progress_style")
    val Vibration = stringPreferencesKey("vibration")
    val TapVibration = booleanPreferencesKey("tap_vibration")
    val Motion = stringPreferencesKey("motion")
    val ToggleWidth = stringPreferencesKey("toggle_width")
    val WidgetMatchApp = booleanPreferencesKey("widget_match_app")
    val WidgetPalette = stringPreferencesKey("widget_palette")
    val WidgetWallpaper = booleanPreferencesKey("widget_wallpaper")
    val WidgetMode = stringPreferencesKey("widget_mode")
    val WidgetTranslucent = booleanPreferencesKey("widget_translucent")
    val AnimeEnabled = booleanPreferencesKey("anime_enabled")
    val ShowCredits = booleanPreferencesKey("show_credits")
    val CatalogLayout = stringPreferencesKey("catalog_layout")
    val ShowRatings = booleanPreferencesKey("show_ratings")
    val SyncAniList = booleanPreferencesKey("sync_anilist_progress")
    val StartTab = stringPreferencesKey("start_tab")
    val ShowMoviesTv = booleanPreferencesKey("show_movies_tv_tab")
    val ShowAnime = booleanPreferencesKey("show_anime_tab")
    val ShowManga = booleanPreferencesKey("show_manga")
    val ShowTimeLeft = booleanPreferencesKey("show_time_left")
    val BackupFrequency = stringPreferencesKey("backup_frequency")
    val BackupRetention = stringPreferencesKey("backup_retention")
    val SaveSearchHistory = booleanPreferencesKey("save_search_history")
    val SecureScreen = booleanPreferencesKey("secure_screen")
    val BackupFolder = stringPreferencesKey(BACKUP_FOLDER_KEY)
    val LastBackupAt = longPreferencesKey(LAST_BACKUP_KEY)
    val ContinueFilter = stringPreferencesKey("continue_filter")
    val ProfileIdentity = stringPreferencesKey("profile_identity")
}

private fun <T> Preferences.getOr(key: Preferences.Key<T>, default: T): T = this[key] ?: default

/** Device-specific backup state; left out of settings backups. */
internal const val BACKUP_FOLDER_KEY = "backup_folder"
internal const val LAST_BACKUP_KEY = "last_backup_at"
