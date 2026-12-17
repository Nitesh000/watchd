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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import app.watchd.BuildConfig
import app.watchd.R
import app.watchd.core.alerts.AlertReceiver
import app.watchd.core.data.settings.FetchInterval
import app.watchd.core.data.settings.ThemeMode

@Composable
fun SettingsScreen(
    onOpenStats: () -> Unit,
    onBack: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
    dataViewModel: DataViewModel = hiltViewModel(),
    displayViewModel: DisplaySettingsViewModel = hiltViewModel(),
    aniListViewModel: AniListAccountViewModel = hiltViewModel(),
) {
    val snackbar = remember { SnackbarHostState() }
    val dataActions = rememberDataActions(dataViewModel, snackbar)
    val busy by dataViewModel.busy.collectAsStateWithLifecycle()
    val blocked by dataViewModel.blocked.collectAsStateWithLifecycle()
    val s by viewModel.settings.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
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
            if (viewModel.traktConfigured || aniListViewModel.configured) section(R.string.settings_account)
            if (viewModel.traktConfigured) {
                item {
                    val current = session
                    ListItem(
                        overlineContent = { Text(stringResource(R.string.settings_trakt)) },
                        headlineContent = {
                            Text(
                                when {
                                    current == null -> stringResource(R.string.settings_not_signed_in)
                                    current.username != null -> stringResource(
                                        R.string.settings_signed_in_as,
                                        current.username,
                                    )
                                    else -> stringResource(R.string.settings_signed_in)
                                },
                            )
                        },
                        trailingContent = {
                            if (current == null) {
                                FilledTonalButton(onClick = {
                                    CustomTabsIntent.Builder().build().launchUrl(context, viewModel.authorizeUrl())
                                }) { Text(stringResource(R.string.settings_sign_in)) }
                            } else {
                                OutlinedButton(onClick = viewModel::signOut) {
                                    Text(stringResource(R.string.settings_sign_out))
                                }
                            }
                        },
                    )
                }
            }

            aniListAccountItems(aniListViewModel)

            item(key = "stats") {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.stats_entry)) },
                    supportingContent = { Text(stringResource(R.string.stats_entry_summary)) },
                    leadingContent = { Icon(Icons.Rounded.BarChart, contentDescription = null) },
                    modifier = Modifier.clickable(onClick = onOpenStats),
                )
            }

            section(R.string.settings_appearance)
            item { ThemeModePicker(s.themeMode, viewModel::setThemeMode) }
            item {
                SwitchRow(
                    R.string.settings_amoled,
                    R.string.settings_amoled_summary,
                    s.amoledBlack,
                    viewModel::setAmoled,
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                item {
                    SwitchRow(
                        R.string.settings_dynamic_color,
                        R.string.settings_dynamic_color_summary,
                        s.dynamicColor,
                        viewModel::setDynamicColor,
                    )
                }
            }

            section(R.string.settings_display)
            displayItems(s, displayViewModel)

            section(R.string.settings_sync)
            item(key = "alerts") { AlertsRow(s.newEpisodeAlerts, viewModel) }
            item { FetchIntervalPicker(s.fetchInterval, viewModel::setFetchInterval) }
            item { SwitchRow(R.string.settings_wifi_only, null, s.wifiOnly, viewModel::setWifiOnly) }
            item(key = "sync-now") {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_sync_now)) },
                    supportingContent = { Text(stringResource(R.string.settings_sync_now_summary)) },
                    leadingContent = { Icon(Icons.Rounded.Sync, contentDescription = null) },
                    modifier = Modifier.clickable(onClick = dataViewModel::syncNow),
                )
            }

            section(R.string.data_section)
            dataItems(dataActions, busy)

            section(R.string.settings_content)
            item {
                SwitchRow(
                    R.string.settings_spoiler_safe,
                    R.string.settings_spoiler_safe_summary,
                    s.spoilerSafe,
                    viewModel::setSpoilerSafe,
                )
            }
            item { SwitchRow(R.string.settings_specials, null, s.showSpecials, viewModel::setShowSpecials) }
            item { SwitchRow(R.string.settings_hide_adult, null, s.hideAdult, viewModel::setHideAdult) }

            section(R.string.blocked_title)
            blockedItems(blocked, dataViewModel::unblock)

            section(R.string.settings_privacy)
            item {
                SwitchRow(
                    R.string.settings_crash_reports,
                    R.string.settings_crash_reports_summary,
                    s.crashReportsOptIn,
                    viewModel::setCrashReports,
                )
            }

            section(R.string.settings_about)
            item(key = "about") {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.about_entry)) },
                    supportingContent = { Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME)) },
                    leadingContent = { Icon(Icons.Rounded.Info, contentDescription = null) },
                    modifier = Modifier.clickable(onClick = onOpenAbout),
                )
            }
        }
    }
}

private fun LazyListScope.section(@StringRes title: Int) {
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
private fun SwitchRow(@StringRes title: Int, @StringRes summary: Int?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val haptics = LocalHapticFeedback.current
    ListItem(
        headlineContent = { Text(stringResource(title)) },
        supportingContent = summary?.let { { Text(stringResource(it)) } },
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
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        ThemeMode.entries.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = mode == selected,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
            ) { Text(stringResource(labels.getValue(mode))) }
        }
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
            modifier = Modifier.clickable { expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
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
                    TextButton(onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                        )
                    }) { Text(stringResource(R.string.settings_notifications_allow)) }
                },
            )
        }
        if (enabled && !canExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_exact_alerts)) },
                supportingContent = { Text(stringResource(R.string.settings_exact_alerts_summary)) },
                modifier = Modifier.clickable {
                    context.startActivity(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri()),
                    )
                },
            )
        }
    }
}
