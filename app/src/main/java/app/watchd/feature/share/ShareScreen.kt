package app.watchd.feature.share

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.data.share.ShareCardData
import app.watchd.core.data.share.ShareKind
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val MINUTES_PER_HOUR = 60
private const val MAX_RATING = 10f
private val DEFAULT_ACCENT = Color(0xFFFFB4A8)

@Composable
fun ShareScreen(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: ShareViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val layer = rememberGraphicsLayer()
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.share_title)) },
                navigationIcon = {
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = onBack) {
                        Icon(
                            Symbols.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = { state.data?.let { ShareLinkButton(it.title, it.link) } },
            )
        },
    ) { padding ->
        val data = state.data
        Column(Modifier.fillMaxSize().padding(padding)) {
            when {
                data != null -> {
                    CapturableCard(state.format, layer, Modifier.weight(1f).fillMaxWidth().padding(16.dp)) {
                        ShareCard(state.template, shareText(data, state.userRating), shareImages(data))
                    }
                    Controls(state, viewModel, layer)
                }
                state.loading -> SkeletonBox(
                    Modifier.weight(1f).fillMaxWidth().padding(32.dp),
                    MaterialTheme.shapes.extraLarge,
                )
                else -> ErrorState(state.error, viewModel::load)
            }
        }
    }
}

/** Shares just the title's link: it opens in Watchd, or offers the download. */
@Composable
private fun ShareLinkButton(title: String, link: String) {
    val context = LocalContext.current
    val caption = stringResource(R.string.share_caption, title, link)
    val chooser = stringResource(R.string.share_link)
    IconButton(
        shapes = IconButtonDefaults.shapes(),
        onClick = { context.startActivity(ShareExporter.linkIntent(caption, chooser)) },
    ) {
        Icon(TagSymbols.Link, contentDescription = chooser)
    }
}

@Composable
private fun Controls(state: ShareUiState, viewModel: ShareViewModel, layer: GraphicsLayer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val chooser = stringResource(R.string.share_chooser)
    val saved = stringResource(R.string.wallpaper_saved)
    val failed = stringResource(R.string.wallpaper_failed)
    val caption = state.data?.let { stringResource(R.string.share_caption, it.title, it.link) }
    fun capture(block: suspend (android.graphics.Bitmap) -> Unit) {
        viewModel.setBusy(true)
        scope.launch {
            try {
                block(layer.toImageBitmap().asAndroidBitmap())
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                Toast.makeText(context, "$failed ${e.message.orEmpty()}", Toast.LENGTH_SHORT).show()
            } finally {
                viewModel.setBusy(false)
            }
        }
    }
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            capture {
                viewModel.saveToGallery(it)
                Toast.makeText(context, saved, Toast.LENGTH_SHORT).show()
            }
        }
    }
    Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(ShareTemplate.entries, key = { it.name }) { template ->
                FilterChip(
                    selected = template == state.template,
                    onClick = { viewModel.setTemplate(template) },
                    label = { Text(templateName(template)) },
                )
            }
        }
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            PillToggle(
                options = ShareFormat.entries.map {
                    stringResource(if (it == ShareFormat.Story) R.string.share_story else R.string.share_square)
                },
                selectedIndex = ShareFormat.entries.indexOf(state.format),
                onSelect = { viewModel.setFormat(ShareFormat.entries[it]) },
                icons = ShareFormat.entries.map {
                    if (it ==
                        ShareFormat.Story
                    ) {
                        TagSymbols.CropPortrait
                    } else {
                        TagSymbols.CropSquare
                    }
                },
            )
        }
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (state.userRating == 0) {
                    stringResource(R.string.share_your_rating_none)
                } else {
                    stringResource(R.string.share_your_rating, state.userRating)
                },
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.width(120.dp),
            )
            Slider(
                value = state.userRating.toFloat(),
                onValueChange = { viewModel.setUserRating(it.roundToInt()) },
                valueRange = 0f..MAX_RATING,
                steps = MAX_RATING.toInt() - 1,
                modifier = Modifier.weight(1f),
            )
        }
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                shapes = ButtonDefaults.shapes(),
                onClick = {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else {
                        capture {
                            viewModel.saveToGallery(it)
                            Toast.makeText(context, saved, Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                enabled = !state.busy,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Symbols.Download, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.wallpaper_save))
            }
            Button(
                shapes = ButtonDefaults.shapes(),
                onClick = {
                    capture {
                        val png = ShareExporter.writePng(context, it)
                        context.startActivity(ShareExporter.shareIntent(png, chooser, caption))
                    }
                },
                enabled = !state.busy,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Symbols.Share, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.share_action))
            }
        }
    }
}

@Composable
private fun templateName(template: ShareTemplate): String = stringResource(
    when (template) {
        ShareTemplate.Hero -> R.string.share_t_hero
        ShareTemplate.Minimal -> R.string.share_t_minimal
        ShareTemplate.Ticket -> R.string.share_t_ticket
        ShareTemplate.Polaroid -> R.string.share_t_polaroid
        ShareTemplate.Magazine -> R.string.share_t_magazine
        ShareTemplate.Neon -> R.string.share_t_neon
        ShareTemplate.Split -> R.string.share_t_split
        ShareTemplate.Stats -> R.string.share_t_stats
        ShareTemplate.Vhs -> R.string.share_t_vhs
        ShareTemplate.Receipt -> R.string.share_t_receipt
        ShareTemplate.Glass -> R.string.share_t_glass
        ShareTemplate.BigRating -> R.string.share_t_big_rating
    },
)

private fun shareImages(data: ShareCardData) = ShareImages(
    poster = data.poster,
    backdrop = data.backdrop,
    accent = data.accent?.let { Color(it) } ?: DEFAULT_ACCENT,
)

@Composable
private fun shareText(data: ShareCardData, userRating: Int): ShareText {
    val locale = currentLocale()
    val rating = when {
        userRating > 0 -> stringResource(R.string.share_rating_out_of_ten, userRating)
        data.communityScore != null -> "%.1f".format(locale, data.communityScore)
        else -> null
    }
    val hours = (data.minutesWatched / MINUTES_PER_HOUR).toInt()
    val countLabel = when (data.kind) {
        ShareKind.Movie -> pluralStringResource(R.plurals.share_times_watched, data.plays, data.plays)
        else -> pluralStringResource(R.plurals.stats_episode_count, data.plays, data.plays)
    }
    val meta = listOfNotNull(
        data.year,
        data.genres.firstOrNull(),
        if (data.kind == ShareKind.Movie) {
            data.runtimeMinutes?.let { pluralStringResource(R.plurals.anime_minutes, it, it) }
        } else {
            countLabel.takeIf { data.plays > 0 }
        },
    ).joinToString(" · ")
    return ShareText(
        title = data.title,
        kicker = stringResource(
            if (data.kind ==
                ShareKind.Movie
            ) {
                R.string.share_kicker_watched
            } else {
                R.string.share_kicker_finished
            },
        ),
        year = data.year,
        meta = meta,
        genres = data.genres,
        rating = rating,
        ratingValue = if (userRating > 0) userRating.toDouble() else data.communityScore,
        tagline = data.tagline,
        credit = data.studioOrDirector,
        date = data.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)),
        statLines = listOfNotNull(
            pluralStringResource(R.plurals.stats_hours, hours, hours) to stringResource(R.string.share_stat_time),
            data.plays.toString() to stringResource(
                if (data.kind == ShareKind.Movie) R.string.share_stat_plays else R.string.stats_episodes,
            ),
            rating?.let { it to stringResource(R.string.share_stat_score) },
            data.year?.let { it to stringResource(R.string.share_stat_year) },
        ),
        brand = stringResource(R.string.share_brand),
        labels = ShareLabels(
            admitOne = stringResource(R.string.share_admit_one),
            date = stringResource(R.string.share_label_date),
            score = stringResource(R.string.share_stat_score),
            total = stringResource(R.string.share_label_total),
            play = stringResource(R.string.share_label_play),
        ),
    )
}
