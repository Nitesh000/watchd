package app.watchd.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.watchd.BuildConfig
import app.watchd.R

/** The pages Settings is split into. Each opens its own screen from the Settings home. */
enum class SettingsCategory(
    @param:StringRes val title: Int,
    @param:StringRes val summary: Int,
    val icon: ImageVector,
) {
    Accounts(R.string.settings_cat_accounts, R.string.settings_cat_accounts_summary, Icons.Rounded.ManageAccounts),
    Appearance(R.string.settings_appearance, R.string.settings_cat_appearance_summary, Icons.Rounded.Palette),
    Display(R.string.settings_cat_display, R.string.settings_cat_display_summary, Icons.Rounded.ViewQuilt),
    Content(R.string.settings_cat_content, R.string.settings_cat_content_summary, Icons.Rounded.VisibilityOff),
    Sync(R.string.settings_sync, R.string.settings_cat_sync_summary, Icons.Rounded.NotificationsActive),
    Data(R.string.data_section, R.string.settings_cat_data_summary, Icons.Rounded.SaveAlt),
    Privacy(R.string.settings_privacy, R.string.settings_cat_privacy_summary, Icons.Rounded.PrivacyTip),
}

/** Categories under a heading on the Settings home. */
private val GROUPS = listOf(
    R.string.settings_group_you to listOf(SettingsCategory.Accounts),
    R.string.settings_group_look to listOf(SettingsCategory.Appearance, SettingsCategory.Display),
    R.string.settings_group_watching to listOf(SettingsCategory.Content, SettingsCategory.Sync),
    R.string.settings_group_data to listOf(SettingsCategory.Data, SettingsCategory.Privacy),
)

private val GroupCorner = 24.dp
private val InnerCorner = 6.dp
private val IconTile = 44.dp

/** The Settings home: every category as a row in rounded groups, then About. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsHomeContent(
    showAccounts: Boolean,
    onOpen: (SettingsCategory) -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.tab_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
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
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            GROUPS.forEach { (heading, categories) ->
                val shown = categories.filter { it != SettingsCategory.Accounts || showAccounts }
                if (shown.isNotEmpty()) group(heading, shown.map { category -> categoryRow(category, onOpen) })
            }
            group(
                R.string.settings_group_app,
                listOf(
                    SettingsRowModel(
                        key = "about",
                        title = R.string.about_entry,
                        icon = Icons.Rounded.Info,
                        onClick = onOpenAbout,
                        summaryArg = BuildConfig.VERSION_NAME,
                        summary = R.string.settings_cat_about_summary,
                        tintIndex = SettingsCategory.entries.size,
                    ),
                ),
            )
        }
    }
}

private class SettingsRowModel(
    val key: String,
    @param:StringRes val title: Int,
    @param:StringRes val summary: Int,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val summaryArg: String? = null,
    val tintIndex: Int = 0,
)

private fun categoryRow(category: SettingsCategory, onOpen: (SettingsCategory) -> Unit) = SettingsRowModel(
    key = category.name,
    title = category.title,
    summary = category.summary,
    icon = category.icon,
    onClick = { onOpen(category) },
    tintIndex = category.ordinal,
)

private fun LazyListScope.group(@StringRes heading: Int, rows: List<SettingsRowModel>) {
    item(key = "heading-$heading") {
        Text(
            text = stringResource(heading),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp, top = 20.dp, bottom = 8.dp),
        )
    }
    rows.forEachIndexed { index, row ->
        item(key = row.key) {
            val top = if (index == 0) GroupCorner else InnerCorner
            val bottom = if (index == rows.lastIndex) GroupCorner else InnerCorner
            CategoryCard(row, RoundedCornerShape(top, top, bottom, bottom), tint(row.tintIndex))
        }
    }
}

/** Each row gets its own accent, cycling through the theme's three, so the list doesn't read as a wall. */
@Composable
private fun tint(index: Int): Pair<Color, Color> {
    val c = MaterialTheme.colorScheme
    return when (index % 3) {
        0 -> c.primaryContainer to c.onPrimaryContainer
        1 -> c.secondaryContainer to c.onSecondaryContainer
        else -> c.tertiaryContainer to c.onTertiaryContainer
    }
}

@Composable
private fun CategoryCard(row: SettingsRowModel, shape: RoundedCornerShape, tint: Pair<Color, Color>) {
    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier.clickable(onClick = row.onClick).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(IconTile).background(tint.first, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) { Icon(row.icon, contentDescription = null, tint = tint.second) }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(row.title), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (row.summaryArg != null) {
                        stringResource(row.summary, row.summaryArg)
                    } else {
                        stringResource(row.summary)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
