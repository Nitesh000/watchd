package app.watchd.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.data.settings.StartTab
import app.watchd.core.data.settings.UserSettings
import app.watchd.core.designsystem.component.CatalogItem
import app.watchd.core.designsystem.component.CatalogLayout
import app.watchd.core.designsystem.component.ChoiceChip
import app.watchd.core.designsystem.component.FilterSection
import app.watchd.core.designsystem.component.LocalDisplayPrefs
import app.watchd.core.designsystem.component.PosterTitle
import app.watchd.core.designsystem.component.tileColors

private val COLUMN_CHOICES = listOf(0, 2, 3, 4, 5)
private const val PREVIEW_ITEMS = 3

/** Settings → Display: layout, columns, poster titles, ratings and the start screen, with a live preview. */
internal fun LazyListScope.displayItems(s: UserSettings, viewModel: DisplaySettingsViewModel) {
    item(key = "display-preview") { DisplayPreview(s) }
    item(key = "display-options") {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FilterSection(stringResource(R.string.display_layout)) {
                ChoiceChip(stringResource(R.string.display_layout_grid), s.catalogLayout == CatalogLayout.Grid, {
                    viewModel.setCatalogLayout(CatalogLayout.Grid)
                })
                ChoiceChip(stringResource(R.string.display_layout_list), s.catalogLayout == CatalogLayout.List, {
                    viewModel.setCatalogLayout(CatalogLayout.List)
                })
            }
            FilterSection(stringResource(R.string.display_columns)) {
                COLUMN_CHOICES.forEach { columns ->
                    ChoiceChip(
                        if (columns == 0) stringResource(R.string.display_columns_auto) else columns.toString(),
                        s.gridColumns == columns,
                        { viewModel.setGridColumns(columns) },
                    )
                }
            }
            FilterSection(stringResource(R.string.display_titles)) {
                PosterTitle.entries.forEach { position ->
                    ChoiceChip(stringResource(position.label()), s.posterTitle == position, {
                        viewModel.setPosterTitle(position)
                    })
                }
            }
            FilterSection(stringResource(R.string.display_ratings)) {
                ChoiceChip(stringResource(R.string.display_ratings_show), s.showRatings, {
                    viewModel.setShowRatings(true)
                })
                ChoiceChip(stringResource(R.string.display_ratings_hide), !s.showRatings, {
                    viewModel.setShowRatings(false)
                })
            }
            FilterSection(stringResource(R.string.display_credits)) {
                ChoiceChip(stringResource(R.string.display_credits_show), s.showCredits, {
                    viewModel.setShowCredits(true)
                })
                ChoiceChip(stringResource(R.string.display_credits_hide), !s.showCredits, {
                    viewModel.setShowCredits(false)
                })
            }
            TabSections(s, viewModel)
            FilterSection(stringResource(R.string.display_start_tab)) {
                StartTab.entries.filter {
                    (it != StartTab.MoviesTv || s.moviesTvTabVisible) && (it != StartTab.Anime || s.animeTabVisible)
                }.forEach { tab ->
                    ChoiceChip(stringResource(tab.label()), s.effectiveStartTab == tab, { viewModel.setStartTab(tab) })
                }
            }
        }
    }
}

/** Which tabs show, and manga in the Anime tab. */
@Composable
private fun TabSections(s: UserSettings, viewModel: DisplaySettingsViewModel) {
    // With anime off there's only Movies & TV: nothing to choose.
    if (!s.animeEnabled) return
    FilterSection(stringResource(R.string.display_tabs)) {
        ChoiceChip(stringResource(R.string.tab_movies_tv), s.showMoviesTvTab, {
            viewModel.setShowMoviesTvTab(!s.showMoviesTvTab)
        })
        ChoiceChip(stringResource(R.string.tab_anime), s.showAnimeTab, {
            viewModel.setShowAnimeTab(!s.showAnimeTab)
        })
    }
    FilterSection(stringResource(R.string.display_manga)) {
        ChoiceChip(stringResource(R.string.display_manga_on), s.showManga, { viewModel.setShowManga(true) })
        ChoiceChip(stringResource(R.string.display_manga_off), !s.showManga, { viewModel.setShowManga(false) })
    }
}

/** Three sample posters drawn with the chosen settings. */
@Composable
private fun DisplayPreview(s: UserSettings) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        CompositionLocalProvider(LocalDisplayPrefs provides s.display) {
            val samples = listOf(
                stringResource(R.string.display_sample_1) to "8.4",
                stringResource(R.string.display_sample_2) to "7.9",
                stringResource(R.string.display_sample_3) to "91%",
            )
            if (s.catalogLayout == CatalogLayout.List) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    samples.take(2).forEach { (title, rating) -> Sample(title, rating) }
                }
            } else {
                val columns = if (s.gridColumns == 0) PREVIEW_ITEMS else s.gridColumns
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (index in 0 until columns) {
                        val (title, rating) = samples[index % samples.size]
                        Sample(title, rating, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun Sample(title: String, rating: String, modifier: Modifier = Modifier) {
    val (start, end) = tileColors(title)
    CatalogItem(
        title = title,
        posterUrl = null,
        subtitle = stringResource(R.string.display_sample_subtitle),
        rating = rating,
        onClick = {},
        imageModifier = Modifier,
        modifier = modifier,
        // The poster is a gradient so the preview needs no network.
        fallbackBrush = Brush.linearGradient(listOf(start, end)),
    )
}

@StringRes
private fun PosterTitle.label(): Int = when (this) {
    PosterTitle.Below -> R.string.display_titles_below
    PosterTitle.Overlay -> R.string.display_titles_overlay
    PosterTitle.Hidden -> R.string.display_titles_hidden
}

@StringRes
internal fun StartTab.label(): Int = when (this) {
    StartTab.Continue -> R.string.tab_continue
    StartTab.MoviesTv -> R.string.tab_movies_tv
    StartTab.Anime -> R.string.tab_anime
    StartTab.Profile -> R.string.tab_profile
}
