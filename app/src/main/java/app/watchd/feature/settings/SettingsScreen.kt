package app.watchd.feature.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.alerts.AlertReceiver
import app.watchd.core.data.auth.TraktSession
import app.watchd.core.data.settings.FetchInterval
import app.watchd.core.data.settings.ProfileIdentity
import app.watchd.core.data.settings.ThemeMode
import app.watchd.core.data.settings.UserSettings
import app.watchd.core.designsystem.component.LatestSnackbar
import app.watchd.core.designsystem.component.LocalDisplayPrefs
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.component.ToggleWidth
import app.watchd.core.designsystem.component.WatchdSnackbarHost
import app.watchd.core.designsystem.component.rememberLatestSnackbar
import app.watchd.core.designsystem.haptics.VibrationLevel
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.core.designsystem.icon.WatchdSymbols
import app.watchd.core.designsystem.theme.MotionLevel

/** The Settings home: a list of categories. Each one opens [SettingsCategoryScreen]. */
@Composable
fun SettingsScreen(
    onOpenCategory: (SettingsCategory) -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
    aniListViewModel: AniListAccountViewModel = hiltViewModel(),
) {
    SettingsHomeContent(
        showAccounts = viewModel.traktConfigured || aniListViewModel.configured,
        onOpen = onOpenCategory,
        onOpenAbout = onOpenAbout,
        onBack = onBack,
        modifier = modifier,
    )
}

/** One category of settings on its own page. */
@Composable
fun SettingsCategoryScreen(
    category: SettingsCategory,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
    dataViewModel: DataViewModel = hiltViewModel(),
    displayViewModel: DisplaySettingsViewModel = hiltViewModel(),
    aniListViewModel: AniListAccountViewModel = hiltViewModel(),
    syncTools: SyncToolsViewModel = hiltViewModel(),
) {
    val snackbar = rememberLatestSnackbar()
    SyncToolResults(syncTools, snackbar)
    val dataActions = rememberDataActions(dataViewModel, snackbar)
    val job by dataViewModel.job.collectAsStateWithLifecycle()
    val blocked by dataViewModel.blocked.collectAsStateWithLifecycle()
    val autoBackup by dataViewModel.autoBackup.collectAsStateWithLifecycle()
    val restorePlan by dataViewModel.restorePlan.collectAsStateWithLifecycle()
    restorePlan?.let { RestoreDialog(it, dataViewModel::confirmRestore, dataViewModel::cancelRestore) }
    val s by viewModel.settings.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val aniListSession by aniListViewModel.session.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        snackbarHost = { WatchdSnackbarHost(snackbar.state) },
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(category.title)) },
                navigationIcon = {
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = onBack) {
                        Icon(
                            Symbols.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
        ) {
            when (category) {
                SettingsCategory.Accounts -> {
                    if (viewModel.traktConfigured) item(key = "trakt") { TraktAccountRow(session, viewModel) }
                    if (session != null) item(key = "trakt-profile") { TraktProfileRow() }
                    // With anime off, AniList isn't needed: no account row and no identity choice.
                    if (s.animeEnabled) aniListAccountItems(aniListViewModel)
                    if (s.animeEnabled && aniListSession != null) item(key = "anilist-profile") { AniListProfileRow() }
                    if (s.animeEnabled && session != null && aniListSession != null) {
                        section(R.string.settings_profile_identity)
                        item(key = "profile-identity") {
                            ProfileIdentityPicker(s.profileIdentity, viewModel::setProfileIdentity)
                        }
                    }
                }
                SettingsCategory.Appearance -> appearanceItems(s, viewModel, snackbar)
                SettingsCategory.Display -> displayItems(s, displayViewModel)
                SettingsCategory.Content -> {
                    contentItems(s, viewModel)
                    section(R.string.blocked_title)
                    blockedItems(blocked, dataViewModel::unblock)
                }
                SettingsCategory.Sync -> {
                    syncItems(s, viewModel, dataViewModel::syncNow)
                    syncToolItems(
                        syncTools,
                        trakt = session != null,
                        aniList = s.animeEnabled && aniListSession != null,
                    )
                }
                SettingsCategory.Data -> dataItems(dataActions, job, autoBackup, s.animeEnabled)
                SettingsCategory.Privacy -> privacyItems(s, viewModel, snackbar)
            }
        }
    }
}

@Composable
private fun TraktAccountRow(session: TraktSession?, viewModel: SettingsViewModel) {
    val context = LocalContext.current
    ListItem(
        overlineContent = { Text(stringResource(R.string.settings_trakt)) },
        headlineContent = {
            Text(
                when {
                    session == null -> stringResource(R.string.settings_not_signed_in)
                    session.username != null -> stringResource(R.string.settings_signed_in_as, session.username)
                    else -> stringResource(R.string.settings_signed_in)
                },
            )
        },
        trailingContent = {
            if (session == null) {
                FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = {
                    CustomTabsIntent.Builder().build().launchUrl(context, viewModel.authorizeUrl())
                }) { Text(stringResource(R.string.settings_sign_in)) }
            } else {
                OutlinedButton(shapes = ButtonDefaults.shapes(), onClick = viewModel::signOut) {
                    Text(stringResource(R.string.settings_sign_out))
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

private fun LazyListScope.appearanceItems(s: UserSettings, viewModel: SettingsViewModel, snackbar: LatestSnackbar) {
    item { ThemeModePicker(s.themeMode, viewModel::setThemeMode) }
    item { SwitchRow(R.string.settings_amoled, R.string.settings_amoled_summary, s.amoledBlack, viewModel::setAmoled) }
    section(R.string.settings_palette)
    item(key = "palette") {
        PalettePicker(
            palette = s.palette,
            wallpaper = s.dynamicColor,
            amoled = s.amoledBlack,
            onWallpaper = { viewModel.setDynamicColor(true) },
            onPalette = { palette -> viewModel.update { setPalette(palette) } },
        )
    }
    section(R.string.settings_progress_style)
    item(key = "progress-style") {
        ProgressStylePicker(s.progressStyle, onSelect = { style -> viewModel.update { setProgressStyle(style) } })
    }
    motionItems(s, viewModel)
    section(R.string.settings_toggle_width)
    item(key = "toggle-width") {
        ToggleWidthPicker(s.toggleWidth) { width -> viewModel.update { setToggleWidth(width) } }
    }
    section(R.string.settings_vibration)
    item(key = "vibration") {
        VibrationPicker(s.vibration, onSelect = { level -> viewModel.update { setVibration(level) } })
    }
    item(key = "tap-vibration") {
        SwitchRow(
            R.string.settings_tap_vibration,
            R.string.settings_tap_vibration_summary,
            s.tapVibration && s.vibration != VibrationLevel.Off,
            onChange = { on -> viewModel.update { setTapVibration(on) } },
        )
    }
    widgetItems(s, viewModel)
    section(R.string.settings_app_icon)
    item(key = "app-icon") { AppIconPicker(snackbar) }
}

/** Home screen widgets: the app's theme, or their own palette, light or dark, and translucency. */
private fun LazyListScope.widgetItems(s: UserSettings, viewModel: SettingsViewModel) {
    section(R.string.settings_widgets)
    item(key = "widget-match") {
        SwitchRow(R.string.settings_widget_match, R.string.settings_widget_match_summary, s.widgetMatchApp) { on ->
            viewModel.updateWidgets { setWidgetMatchApp(on) }
        }
    }
    if (!s.widgetMatchApp) {
        item(key = "widget-mode") {
            ThemeModePicker(s.widgetMode) { mode -> viewModel.updateWidgets { setWidgetMode(mode) } }
        }
        item(key = "widget-palette") {
            PalettePicker(
                palette = s.widgetPalette,
                wallpaper = s.widgetWallpaper,
                amoled = false,
                onWallpaper = { viewModel.updateWidgets { setWidgetWallpaper(true) } },
                onPalette = { palette -> viewModel.updateWidgets { setWidgetPalette(palette) } },
            )
        }
    }
    item(key = "widget-translucent") {
        SwitchRow(
            R.string.settings_widget_translucent,
            R.string.settings_widget_translucent_summary,
            s.widgetTranslucent,
        ) { on ->
            viewModel.updateWidgets { setWidgetTranslucent(on) }
        }
    }
}

/** Off, Light, Normal, Strong. Picking one plays a sample at that strength. */
@Composable
private fun VibrationPicker(selected: VibrationLevel, onSelect: (VibrationLevel) -> Unit) {
    val haptics = LocalHapticFeedback.current
    var changed by remember { mutableStateOf(false) }
    // The new level takes effect once saved, so the sample plays when it arrives.
    LaunchedEffect(selected) {
        if (changed) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }
    val labels = mapOf(
        VibrationLevel.Off to R.string.settings_vibration_off,
        VibrationLevel.Light to R.string.settings_vibration_light,
        VibrationLevel.Normal to R.string.settings_vibration_normal,
        VibrationLevel.Strong to R.string.settings_vibration_strong,
    )
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PillToggle(
            options = VibrationLevel.entries.map { stringResource(labels.getValue(it)) },
            selectedIndex = VibrationLevel.entries.indexOf(selected),
            onSelect = {
                changed = true
                onSelect(VibrationLevel.entries[it])
            },
            fill = true,
        )
        Text(
            stringResource(R.string.settings_vibration_summary),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

private fun LazyListScope.contentItems(s: UserSettings, viewModel: SettingsViewModel) {
    item(key = "anime-enabled") {
        SwitchRow(R.string.settings_anime_enabled, R.string.settings_anime_enabled_summary, s.animeEnabled) { on ->
            viewModel.update { setAnimeEnabled(on) }
        }
    }
    item {
        SwitchRow(
            R.string.settings_spoiler_safe,
            R.string.settings_spoiler_safe_summary,
            s.spoilerSafe,
            viewModel::setSpoilerSafe,
        )
    }
    item { SwitchRow(R.string.settings_specials, null, s.showSpecials, viewModel::setShowSpecials) }
    item {
        SwitchRow(
            R.string.settings_time_left,
            R.string.settings_time_left_summary,
            s.showTimeLeft,
            viewModel::setShowTimeLeft,
        )
    }
    item { SwitchRow(R.string.settings_hide_adult, null, s.hideAdult, viewModel::setHideAdult) }
}

private fun LazyListScope.syncItems(s: UserSettings, viewModel: SettingsViewModel, onSyncNow: () -> Unit) {
    item(key = "alerts") { AlertsRow(s.newEpisodeAlerts, viewModel) }
    item { FetchIntervalPicker(s.fetchInterval, viewModel::setFetchInterval) }
    item { SwitchRow(R.string.settings_wifi_only, null, s.wifiOnly, viewModel::setWifiOnly) }
    item(key = "sync-now") {
        ListItem(
            headlineContent = { Text(stringResource(R.string.settings_sync_now)) },
            supportingContent = { Text(stringResource(R.string.settings_sync_now_summary)) },
            leadingContent = { Icon(Symbols.Sync, contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clip(MaterialTheme.shapes.large).clickable(onClick = onSyncNow),
        )
    }
}

internal fun LazyListScope.section(@StringRes title: Int) {
    item(key = "section-$title") {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp),
        )
    }
}

@Composable
internal fun SwitchRow(@StringRes title: Int, @StringRes summary: Int?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val haptics = LocalHapticFeedback.current
    ListItem(
        headlineContent = { Text(stringResource(title)) },
        supportingContent = summary?.let { { Text(stringResource(it)) } },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = {
                    haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                    onChange(it)
                },
            )
        },
    )
}

@Composable
private fun ThemeModePicker(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val labels = mapOf(
        ThemeMode.System to R.string.settings_theme_system,
        ThemeMode.Light to R.string.settings_theme_light,
        ThemeMode.Dark to R.string.settings_theme_dark,
    )
    PillToggle(
        options = ThemeMode.entries.map { stringResource(labels.getValue(it)) },
        selectedIndex = ThemeMode.entries.indexOf(selected),
        onSelect = { onSelect(ThemeMode.entries[it]) },
        fill = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun ProfileIdentityPicker(selected: ProfileIdentity, onSelect: (ProfileIdentity) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            stringResource(R.string.settings_profile_identity_summary),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        PillToggle(
            options = listOf(
                stringResource(R.string.profile_source_trakt),
                stringResource(R.string.profile_source_anilist),
            ),
            selectedIndex = ProfileIdentity.entries.indexOf(selected),
            onSelect = { onSelect(ProfileIdentity.entries[it]) },
            fill = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@StringRes
private fun FetchInterval.label(): Int = when (this) {
    FetchInterval.Hours6 -> R.string.interval_6h
    FetchInterval.Hours8 -> R.string.interval_8h
    FetchInterval.Hours12 -> R.string.interval_12h
    FetchInterval.Hours24 -> R.string.interval_24h
    FetchInterval.Days2 -> R.string.interval_2d
    FetchInterval.Weekly -> R.string.interval_weekly
}

@Composable
private fun FetchIntervalPicker(selected: FetchInterval, onSelect: (FetchInterval) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        ListItem(
            headlineContent = { Text(stringResource(R.string.settings_fetch_interval)) },
            supportingContent = { Text(stringResource(selected.label())) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clip(MaterialTheme.shapes.large).clickable { expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, shape = MaterialTheme.shapes.large) {
            FetchInterval.entries.forEach { interval ->
                DropdownMenuItem(
                    text = { Text(stringResource(interval.label())) },
                    onClick = {
                        onSelect(interval)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun AlertsRow(enabled: Boolean, viewModel: SettingsViewModel) {
    val context = LocalContext.current
    var canPost by remember { mutableStateOf(AlertReceiver.canPost(context)) }
    var canExact by remember { mutableStateOf(viewModel.canScheduleExactAlerts()) }
    LifecycleResumeEffect(Unit) {
        canPost = AlertReceiver.canPost(context)
        val exact = viewModel.canScheduleExactAlerts()
        if (exact != canExact) viewModel.rescheduleAlerts()
        canExact = exact
        onPauseOrDispose { }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        canPost = granted
        if (granted) viewModel.setAlerts(true)
    }
    Column {
        SwitchRow(R.string.settings_alerts, R.string.settings_alerts_summary, enabled) { on ->
            if (on && !canPost && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.setAlerts(on)
            }
        }
        if (enabled && !canPost) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_notifications_off)) },
                trailingContent = {
                    TextButton(shapes = ButtonDefaults.shapes(), onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                        )
                    }) { Text(stringResource(R.string.settings_notifications_allow)) }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
        if (enabled && !canExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_exact_alerts)) },
                supportingContent = { Text(stringResource(R.string.settings_exact_alerts_summary)) },
                modifier = Modifier.clip(MaterialTheme.shapes.large).clickable {
                    context.startActivity(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri()),
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
    }
}

private fun LazyListScope.motionItems(s: UserSettings, viewModel: SettingsViewModel) {
    section(R.string.settings_motion)
    item(key = "motion") {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val labels = mapOf(
                MotionLevel.Off to R.string.settings_motion_off,
                MotionLevel.Subtle to R.string.settings_motion_subtle,
                MotionLevel.Bouncy to R.string.settings_motion_bouncy,
            )
            PillToggle(
                options = MotionLevel.entries.map { stringResource(labels.getValue(it)) },
                selectedIndex = MotionLevel.entries.indexOf(s.motion),
                onSelect = { index -> viewModel.update { setMotion(MotionLevel.entries[index]) } },
                fill = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                stringResource(R.string.settings_motion_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Steady or Fit, with a live filter row underneath that you can tap to see the difference. */
@Composable
internal fun ToggleWidthPicker(selected: ToggleWidth, onSelect: (ToggleWidth) -> Unit) {
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PillToggle(
            options = listOf(
                stringResource(R.string.settings_toggle_steady),
                stringResource(R.string.settings_toggle_fit),
            ),
            selectedIndex = ToggleWidth.entries.indexOf(selected),
            onSelect = { onSelect(ToggleWidth.entries[it]) },
            fill = true,
            modifier = Modifier.fillMaxWidth(),
        )
        var preview by rememberSaveable { mutableIntStateOf(0) }
        val anime = LocalDisplayPrefs.current.anime
        val options = buildList {
            add(stringResource(R.string.search_scope_all) to TagSymbols.Apps)
            add(stringResource(R.string.tab_movies_tv) to WatchdSymbols.Television)
            if (anime) add(stringResource(R.string.tab_anime) to WatchdSymbols.Tomoe)
        }
        PillToggle(
            options = options.map { it.first },
            selectedIndex = preview.coerceIn(0, options.lastIndex),
            onSelect = { preview = it },
            icons = options.map { it.second },
        )
        Text(
            stringResource(R.string.settings_toggle_width_summary),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
