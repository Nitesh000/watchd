package app.watchd.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.data.settings.ProfileIdentity
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import coil3.compose.AsyncImage

private val BANNER_HEIGHT = 196.dp
private val AVATAR_SIZE = 104.dp
private const val SCRIM_START = 0.35f

@get:androidx.annotation.StringRes
internal val ProfileIdentity.label: Int
    get() = when (this) {
        ProfileIdentity.Trakt -> R.string.profile_source_trakt
        ProfileIdentity.AniList -> R.string.profile_source_anilist
    }

/**
 * The banner, avatar and name of the account picked in Settings (or the only one signed in).
 * The other account sits underneath as a small chip; tapping it or the edit button opens the picker.
 */
@Composable
internal fun ProfileHeader(
    accounts: ProfileAccounts,
    onOpenSettings: () -> Unit,
    onChoose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val primary = accounts.primary
    Box(modifier.fillMaxWidth()) {
        Banner(primary?.bannerUrl)
        Row(
            Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (accounts.canChoose) {
                GlassButton(onChoose) {
                    Icon(Symbols.Edit, contentDescription = stringResource(R.string.profile_choose))
                }
            }
            GlassButton(onOpenSettings) {
                Icon(Symbols.Settings, contentDescription = stringResource(R.string.tab_settings))
            }
        }
        Column(Modifier.padding(top = BANNER_HEIGHT - AVATAR_SIZE / 2).padding(horizontal = 20.dp)) {
            Avatar(primary?.avatarUrl, AVATAR_SIZE, border = BorderStroke(4.dp, colors.background))
            primary?.name?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            if (primary != null) {
                val source = stringResource(primary.source.label)
                Text(
                    primary.handle?.let { "@$it · $source" } ?: source,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            accounts.secondary?.let { other ->
                Spacer(Modifier.height(12.dp))
                AccountChip(other, onChoose)
            }
        }
    }
}

@Composable
private fun Banner(url: String?) {
    val colors = MaterialTheme.colorScheme
    val fade = Brush.verticalGradient(SCRIM_START to Color.Black, 1f to Color.Transparent)
    // Faded with a mask rather than painted over, so it melts into whatever glow is behind the page.
    Box(
        Modifier
            .fillMaxWidth()
            .height(BANNER_HEIGHT)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(fade, blendMode = BlendMode.DstIn)
            },
    ) {
        // The gradient stays underneath, so there's no empty flash while a banner loads.
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(
                    listOf(
                        colors.primary.copy(alpha = 0.85f),
                        colors.tertiary.copy(alpha = 0.55f),
                        colors.secondary.copy(alpha = 0.45f),
                    ),
                ),
            ),
        )
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun GlassButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    IconButton(
        shapes = IconButtonDefaults.shapes(),
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = Color.Black.copy(alpha = 0.35f),
            contentColor = Color.White,
        ),
        content = content,
    )
}

@Composable
private fun Avatar(url: String?, size: Dp, border: BorderStroke? = null) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = border,
        modifier = Modifier.size(size),
    ) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = stringResource(R.string.profile_avatar),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                Icon(Symbols.Person, contentDescription = null, modifier = Modifier.size(size / 2))
            }
        }
    }
}

/** The account that isn't in the header, kept small. */
@Composable
private fun AccountChip(account: ProfileAccount, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            Modifier.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(account.avatarUrl, 28.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.profile_also_on, stringResource(account.source.label), account.name.orEmpty()),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Stats and AniList lists side by side; AniList shows a connect button until it's signed in. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfileActions(
    showStats: Boolean,
    aniListConfigured: Boolean,
    aniListSignedIn: Boolean,
    onOpenStats: () -> Unit,
    onOpenLibrary: () -> Unit,
    onConnectAniList: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenCommunity: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
) {
    FlowRow(
        modifier.padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (showStats) {
            FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = onOpenStats) {
                Icon(Symbols.BarChart, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.profile_stats_short))
            }
            FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = onOpenHistory) {
                Icon(Symbols.History, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.history_short))
            }
            FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = onOpenCalendar) {
                Icon(
                    Symbols.CalendarMonth,
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.calendar_title))
            }
        }
        FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = onOpenCommunity) {
            Icon(TagSymbols.Groups, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.social_community))
        }
        when {
            aniListSignedIn -> FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = onOpenLibrary) {
                Icon(Symbols.AutoAwesome, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.profile_anilist_lists))
            }
            aniListConfigured -> OutlinedButton(shapes = ButtonDefaults.shapes(), onClick = onConnectAniList) {
                Icon(Symbols.Add, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.profile_connect_anilist))
            }
        }
    }
}

@Composable
internal fun ChooseProfileSheet(
    accounts: ProfileAccounts,
    onChoose: (ProfileIdentity) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.profile_choose_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.profile_choose_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            listOfNotNull(accounts.primary, accounts.secondary)
                .sortedBy { it.source.ordinal }
                .forEach { account ->
                    ChoiceRow(account, selected = account == accounts.primary) { onChoose(account.source) }
                }
        }
    }
}

@Composable
private fun ChoiceRow(account: ProfileAccount, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        color = if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        modifier = Modifier.fillMaxWidth().semantics {
            this.selected = selected
            role = Role.RadioButton
        },
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(account.avatarUrl, 48.dp)
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(
                    account.name.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(stringResource(account.source.label), style = MaterialTheme.typography.bodyMedium)
            }
            if (selected) Icon(Symbols.Check, contentDescription = null)
        }
    }
}
