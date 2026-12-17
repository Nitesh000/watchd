package app.watchd.screenshots

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import app.watchd.core.data.anime.toAnimeItem
import app.watchd.core.data.person.PersonDetails
import app.watchd.core.data.person.toDetails
import app.watchd.core.data.settings.ThemeMode
import app.watchd.core.designsystem.component.DisplayPrefs
import app.watchd.core.designsystem.component.FloatingNavBar
import app.watchd.core.designsystem.component.FloatingNavItem
import app.watchd.core.designsystem.component.FloatingNavReservedSpace
import app.watchd.core.designsystem.component.LocalDisplayPrefs
import app.watchd.core.designsystem.component.LocalFloatingNavInset
import app.watchd.core.designsystem.component.emberGlow
import app.watchd.core.designsystem.theme.WatchdTheme
import app.watchd.core.model.AnimeItem
import app.watchd.core.network.anilist.AniMediaDto
import app.watchd.core.network.anilist.GraphQlResponse
import app.watchd.core.network.anilist.StaffData
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import java.security.MessageDigest
import kotlinx.serialization.json.Json

private val json = Json { ignoreUnknownKeys = true }

/** Real AniList data captured into test resources (see the screenshot README). */
object Fixtures {
    private val anime: Map<String, List<AniMediaDto>> by lazy {
        val text = Fixtures::class.java.getResource("/screenshots/anilist.json")!!.readText()
        json.decodeFromString(text)
    }

    fun anime(set: String): List<AnimeItem> = anime.getValue(set).map { it.toAnimeItem() }

    /** Kana Hanazawa's AniList staff page, fetched with the app's own query. */
    fun staff(): PersonDetails {
        val text = Fixtures::class.java.getResource("/screenshots/staff.json")!!.readText()
        return json.decodeFromString<GraphQlResponse<StaffData>>(text).data!!.staff!!.toDetails(includeAdult = false)
    }
}

private const val GRADIENT_W = 342
private const val GRADIENT_H = 513

/**
 * Serves images from test resources when a copy of the URL's image is there
 * (`/screenshots/images/<sha1>.jpg`), else draws a gradient picked from the URL.
 */
private val previewImages = AsyncImagePreviewHandler { request ->
    val url = request.data.toString()
    val name = MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
    val stream = Fixtures::class.java.getResourceAsStream("/screenshots/images/$name.jpg")
    val bitmap = stream?.use { BitmapFactory.decodeStream(it) } ?: gradient(url)
    bitmap.asImage()
}

private val PALETTE = listOf(
    0xFF3A1C71.toInt() to 0xFFD76D77.toInt(),
    0xFF0F2027.toInt() to 0xFF2C5364.toInt(),
    0xFF42275A.toInt() to 0xFF734B6D.toInt(),
    0xFF141E30.toInt() to 0xFF243B55.toInt(),
    0xFF5A3F37.toInt() to 0xFF2C7744.toInt(),
    0xFF603813.toInt() to 0xFFB29F94.toInt(),
)

private fun gradient(key: String): Bitmap {
    val (a, b) = PALETTE[Math.floorMod(key.hashCode(), PALETTE.size)]
    val bitmap = Bitmap.createBitmap(GRADIENT_W, GRADIENT_H, Bitmap.Config.ARGB_8888)
    Canvas(bitmap).drawPaint(
        Paint().apply {
            shader = LinearGradient(0f, 0f, GRADIENT_W.toFloat(), GRADIENT_H.toFloat(), a, b, Shader.TileMode.CLAMP)
        },
    )
    return bitmap
}

private val NAV_ITEMS = listOf(
    FloatingNavItem("Continue", Icons.Outlined.Tv, Icons.Rounded.Tv),
    FloatingNavItem("Movies & TV", Icons.Outlined.Movie, Icons.Rounded.Movie),
    FloatingNavItem("Anime", Icons.Outlined.AutoAwesome, Icons.Rounded.AutoAwesome),
    FloatingNavItem("Profile", Icons.Outlined.AccountCircle, Icons.Rounded.AccountCircle),
)

/** The app's chrome around a screen: theme, ember glow, display prefs and the floating nav. */
@Composable
fun AppFrame(
    modifier: Modifier = Modifier,
    selectedTab: Int? = null,
    prefs: DisplayPrefs = DisplayPrefs(),
    content: @Composable () -> Unit,
) {
    WatchdTheme(themeMode = ThemeMode.Dark, dynamicColor = false) {
        CompositionLocalProvider(
            LocalInspectionMode provides true,
            LocalAsyncImagePreviewHandler provides previewImages,
            LocalDisplayPrefs provides prefs,
            LocalFloatingNavInset provides
                if (selectedTab != null) FloatingNavReservedSpace else FloatingNavReservedSpace * 0,
        ) {
            // Surface sets the content colour, as the app's Scaffold does.
            Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.fillMaxSize().emberGlow()) { content() }
            }
            Box(Modifier.fillMaxSize()) {
                if (selectedTab != null) {
                    FloatingNavBar(NAV_ITEMS, selectedTab, onSelect = {
                    }, modifier = Modifier.align(Alignment.BottomCenter))
                }
            }
        }
    }
}
