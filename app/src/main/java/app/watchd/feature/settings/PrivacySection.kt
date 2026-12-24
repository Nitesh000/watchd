package app.watchd.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import app.watchd.R
import app.watchd.core.common.Links
import app.watchd.core.data.settings.UserSettings
import app.watchd.core.designsystem.component.LatestSnackbar
import app.watchd.core.designsystem.component.SnackbarTone
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.feature.title.openUrl

/** Settings → Privacy: what stays on this device, what others can see, and crash reports. */
internal fun LazyListScope.privacyItems(s: UserSettings, viewModel: SettingsViewModel, snackbar: LatestSnackbar) {
    section(R.string.privacy_group_device)
    item(key = "search-history") {
        SwitchRow(
            R.string.privacy_search_history,
            R.string.privacy_search_history_summary,
            s.saveSearchHistory,
            { on -> viewModel.privacy { setSaveSearchHistory(on) } },
        )
    }
    item(key = "clear-search") {
        val resources = LocalResources.current
        ActionRow(R.string.privacy_clear_search, null, Symbols.History) {
            viewModel.privacy { clearSearchHistory() }
            snackbar.show(resources.getString(R.string.privacy_search_cleared), SnackbarTone.Success)
        }
    }
    item(key = "clear-cache") {
        val resources = LocalResources.current
        ActionRow(R.string.privacy_clear_cache, R.string.privacy_clear_cache_summary, TagSymbols.Delete) {
            viewModel.privacy { clearCache() }
            snackbar.show(resources.getString(R.string.privacy_cache_cleared), SnackbarTone.Success)
        }
    }
    section(R.string.privacy_group_screen)
    item(key = "secure-screen") {
        SwitchRow(
            R.string.privacy_secure_screen,
            R.string.privacy_secure_screen_summary,
            s.secureScreen,
            { on -> viewModel.privacy { setSecureScreen(on) } },
        )
    }
    section(R.string.privacy_group_reports)
    item(key = "crash-reports") {
        SwitchRow(
            R.string.settings_crash_reports,
            R.string.settings_crash_reports_summary,
            s.crashReportsOptIn,
            viewModel::setCrashReports,
        )
    }
    item(key = "policy") {
        val context = LocalContext.current
        ActionRow(R.string.settings_privacy_policy, R.string.privacy_policy_summary, Symbols.Policy) {
            openUrl(context, Links.PRIVACY)
        }
    }
}

@Composable
private fun ActionRow(@StringRes title: Int, @StringRes summary: Int?, icon: ImageVector, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(stringResource(title)) },
        supportingContent = summary?.let { { Text(stringResource(it)) } },
        leadingContent = { Icon(icon, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clip(MaterialTheme.shapes.large).clickable(onClick = onClick),
    )
}
