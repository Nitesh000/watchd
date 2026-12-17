package app.watchd.core.designsystem.component

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest

private const val BLURRED_WIDTH_PX = 32
private const val BLURRED_HEIGHT_PX = 18
private const val BADGE_ALPHA = 0.72f

/**
 * An episode still that can be hidden as a spoiler. When [hidden], a tiny copy of the image is
 * scaled up, which reads as a soft blur on every Android version; Android 12+ blurs it further.
 * An eye-off badge says why the image is blurred.
 */
@Composable
fun SpoilerImage(
    url: String?,
    hidden: Boolean,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    hiddenDescription: String? = null,
) {
    Box(modifier) {
        if (url != null) {
            if (hidden) {
                val context = LocalContext.current
                val request = remember(url) {
                    ImageRequest.Builder(context).data(url).size(BLURRED_WIDTH_PX, BLURRED_HEIGHT_PX).build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = hiddenDescription,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Low,
                    modifier = Modifier.fillMaxSize().then(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(12.dp) else Modifier,
                    ),
                )
            } else {
                AsyncImage(
                    model = url,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        if (hidden) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = Color.Black.copy(alpha = BADGE_ALPHA),
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.Center),
            ) {
                Icon(
                    Icons.Rounded.VisibilityOff,
                    contentDescription = if (url == null) hiddenDescription else null,
                    modifier = Modifier.padding(8.dp).size(20.dp),
                )
            }
        }
    }
}
