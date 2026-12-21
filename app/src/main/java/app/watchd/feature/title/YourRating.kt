package app.watchd.feature.title

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.designsystem.component.StarRating

/** Your own Trakt rating for a title or episode, as five tappable stars. */
@Composable
fun YourRating(rating: Int, onRate: (Int) -> Unit, modifier: Modifier = Modifier) {
    val words = stringArrayResource(R.array.rating_words)
    Column(modifier) {
        SectionHeader(stringResource(R.string.rating_your))
        StarRating(rating, onRate, Modifier.padding(horizontal = 12.dp))
        AnimatedContent(rating, label = "rating-words") { value ->
            Text(
                if (value == 0) {
                    stringResource(R.string.rating_hint)
                } else {
                    stringResource(R.string.rating_out_of_ten, value) + " · " + words[value - 1]
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            )
        }
    }
}
