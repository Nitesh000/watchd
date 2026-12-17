package app.watchd.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.watchd.BuildConfig
import app.watchd.R
import app.watchd.core.common.Links
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.feature.title.openUrl

private data class Credit(@StringRes val name: Int, @StringRes val role: Int, val url: String)

private val CREDITS = listOf(
    Credit(R.string.credit_trakt, R.string.credit_trakt_role, Links.TRAKT),
    Credit(R.string.credit_tmdb, R.string.credit_tmdb_role, Links.TMDB),
    Credit(R.string.credit_anilist, R.string.credit_anilist_role, Links.ANILIST),
    Credit(R.string.credit_justwatch, R.string.credit_justwatch_role, Links.JUSTWATCH),
    Credit(R.string.credit_fribb, R.string.credit_fribb_role, Links.FRIBB),
)

/** Who made the app, how to support it, and the services it's built on. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = { BrowseTopBar(stringResource(R.string.settings_about), onBack, scrollBehavior) },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom =
                padding.calculateBottomPadding() + 32.dp,
            ),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "hero") { AboutHero() }
            item(key = "kofi") { KofiCard { openUrl(context, Links.KOFI) } }
            item(key = "credits-title") { SectionTitle(R.string.about_built_with) }
            CREDITS.forEach { credit ->
                item(key = credit.url) {
                    LinkRow(stringResource(credit.name), stringResource(credit.role), null) {
                        openUrl(context, credit.url)
                    }
                }
            }
            item(key = "tmdb-notice") {
                Text(
                    stringResource(R.string.about_tmdb_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = ScreenGutter, vertical = 8.dp),
                )
            }
            item(key = "links-title") { SectionTitle(R.string.about_links) }
            listOf(
                Triple(R.string.about_website, Icons.Rounded.Language, Links.WEBSITE),
                Triple(R.string.settings_source, Icons.Rounded.Code, Links.SOURCE),
                Triple(R.string.about_report_bug, Icons.Rounded.BugReport, Links.ISSUES),
                Triple(R.string.settings_privacy_policy, Icons.Rounded.Policy, Links.PRIVACY),
                Triple(R.string.settings_terms, Icons.Rounded.Gavel, Links.TERMS),
            ).forEach { (label, icon, url) ->
                item(key = "link-$label") { LinkRow(stringResource(label), null, icon) { openUrl(context, url) } }
            }
        }
    }
}

@Composable
private fun AboutHero() {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .size(96.dp)
                .background(
                    Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)),
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(120.dp),
            )
        }
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(R.string.about_tagline),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        Surface(
            onClick = { openUrl(context, Links.DEVELOPER) },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Text(
                stringResource(R.string.about_developed_by, stringResource(R.string.about_developer_name)),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun KofiCard(onClick: () -> Unit) {
    val kofi = Color(0xFFFF5E5B)
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = 12.dp),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.Favorite, contentDescription = null, tint = kofi)
                Text(
                    stringResource(R.string.about_kofi_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(stringResource(R.string.about_kofi_body), style = MaterialTheme.typography.bodyMedium)
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(containerColor = kofi, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text(stringResource(R.string.about_kofi_button), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SectionTitle(@StringRes title: Int) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = ScreenGutter, end = ScreenGutter, top = 20.dp, bottom = 4.dp),
    )
}

@Composable
private fun LinkRow(title: String, summary: String?, icon: ImageVector?, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = summary?.let { { Text(it) } },
        leadingContent = icon?.let { { Icon(it, contentDescription = null) } },
        trailingContent = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}
