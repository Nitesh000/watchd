package app.watchd.feature.episodes

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.watchd.R
import app.watchd.core.data.episodes.Episode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** "12 Mar 2026 · 54m", in the phone's locale. Air dates from TMDB are calendar dates without a zone. */
@Composable
internal fun episodeMeta(episode: Episode): String? {
    val date = episode.airDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    val runtime = episode.runtime?.takeIf { it > 0 }?.let { stringResource(R.string.title_runtime_m, it) }
    return listOfNotNull(date, runtime).joinToString(" · ").ifEmpty { null }
}
