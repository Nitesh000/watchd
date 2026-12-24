package app.watchd.feature.video

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.watchd.BuildConfig
import app.watchd.R
import app.watchd.core.data.settings.ThemeMode
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.theme.WatchdTheme
import app.watchd.core.model.Video

/**
 * Plays a YouTube video with YouTube's own embedded player (no API key), in its own full-screen
 * activity. A WebView's video draws on a surface behind its window, which a dialog on top of the
 * app can hide (sound, but a black picture); a plain activity window doesn't have that problem.
 */
class TrailerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Light bar icons on the black player, whatever the system theme.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawable(ColorDrawable(AndroidColor.BLACK))
        val key = intent.getStringExtra(EXTRA_KEY).orEmpty()
        val video = Video(name = intent.getStringExtra(EXTRA_NAME).orEmpty(), youtubeKey = key, type = "Trailer")
        setContent {
            WatchdTheme(themeMode = ThemeMode.Dark, dynamicColor = false) {
                TrailerPlayerScreen(
                    video = video,
                    onClose = ::finish,
                    onOpenInYouTube = {
                        openInYouTube(video.url)
                        finish()
                    },
                    onFullScreen = ::setFullScreen,
                )
            }
        }
    }

    private fun openInYouTube(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        } catch (@Suppress("SwallowedException") e: ActivityNotFoundException) {
            // Nothing can open it; staying put is all that's left.
        }
    }

    /** The player's full-screen mode: landscape, without system bars. */
    private fun setFullScreen(on: Boolean) {
        requestedOrientation = if (on) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (on) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    companion object {
        private const val EXTRA_KEY = "youtube_key"
        private const val EXTRA_NAME = "name"

        fun start(context: Context, video: Video) {
            context.startActivity(
                Intent(context, TrailerActivity::class.java)
                    .putExtra(EXTRA_KEY, video.youtubeKey)
                    .putExtra(EXTRA_NAME, video.name),
            )
        }
    }
}

/**
 * The player page: title bar, the video, and Open in YouTube. When the uploader has turned
 * embedding off, or the player can't load, it says so and offers YouTube instead.
 */
@Composable
internal fun TrailerPlayerScreen(
    video: Video,
    onClose: () -> Unit,
    onOpenInYouTube: () -> Unit,
    onFullScreen: (Boolean) -> Unit,
) {
    var blocked by remember(video.youtubeKey) { mutableStateOf(false) }
    // The player's own full-screen view, shown over everything while it's up.
    var fullScreen by remember { mutableStateOf<View?>(null) }
    var hideFullScreen by remember { mutableStateOf<(() -> Unit)?>(null) }
    BackHandler(enabled = fullScreen != null) { hideFullScreen?.invoke() }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding(), verticalArrangement = Arrangement.Center) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose, shapes = IconButtonDefaults.shapes()) {
                    Icon(Symbols.Close, stringResource(R.string.trailer_close), tint = Color.White)
                }
                Text(
                    video.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                )
            }
            Box(Modifier.fillMaxWidth().aspectRatio(VIDEO_ASPECT), contentAlignment = Alignment.Center) {
                if (blocked) {
                    Text(
                        stringResource(R.string.trailer_blocked),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                        modifier = Modifier.padding(24.dp),
                    )
                } else {
                    YouTubeEmbed(
                        key = video.youtubeKey,
                        onBlock = { blocked = true },
                        onLeave = onOpenInYouTube,
                        onFullScreen = { view, exit ->
                            fullScreen = view
                            hideFullScreen = exit
                            onFullScreen(view != null)
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.Center) {
                FilledTonalButton(onClick = onOpenInYouTube, shapes = ButtonDefaults.shapes()) {
                    Icon(Symbols.OpenInNew, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.trailer_open_youtube))
                }
            }
        }
        fullScreen?.let { view ->
            key(view) {
                AndroidView(
                    factory = { view.apply { (parent as? ViewGroup)?.removeView(this) } },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YouTubeEmbed(
    key: String,
    onBlock: () -> Unit,
    onLeave: () -> Unit,
    onFullScreen: (view: View?, exit: (() -> Unit)?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val block by rememberUpdatedState(onBlock)
    val leave by rememberUpdatedState(onLeave)
    val fullScreen by rememberUpdatedState(onFullScreen)
    var webView by remember { mutableStateOf<WebView?>(null) }
    // Pause when the app goes to the background, so the sound doesn't carry on.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, webView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> webView?.onPause()
                Lifecycle.Event.ON_RESUME -> webView?.onResume()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(AndroidColor.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                val main = Handler(Looper.getMainLooper())
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onError(code: Int) {
                            if (code in EMBED_BLOCKED) main.post { block() }
                        }
                    },
                    BRIDGE,
                )
                // Links out of the player (the YouTube logo, "Watch on YouTube") leave the app.
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (!request.isForMainFrame) return false
                        main.post { leave() }
                        return true
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                        fullScreen(view) { callback.onCustomViewHidden() }
                    }

                    override fun onHideCustomView() = fullScreen(null, null)
                }
                // YouTube's embedded player needs to know which app embeds it: the base URL makes
                // the page's origin (and the Referer it sends) this app's ID.
                loadDataWithBaseURL(EMBED_ORIGIN, embedPage(key), "text/html", "utf-8", null)
                webView = this
            }
        },
        onRelease = {
            webView = null
            it.destroy()
        },
        modifier = modifier,
    )
}

/** YouTube's player error codes for "this video can't be played here". */
private val EMBED_BLOCKED = setOf(2, 5, 100, 101, 150, 152, 153)
private const val BRIDGE = "Watchd"
private const val EMBED_ORIGIN = "https://" + BuildConfig.APPLICATION_ID
private const val VIDEO_ASPECT = 16f / 9f

private val KEY_PATTERN = Regex("^[A-Za-z0-9_-]{6,20}$")

/** The embed page: YouTube's IFrame player filling the view, reporting errors back to the app. */
internal fun embedPage(key: String): String {
    val safe = key.takeIf { KEY_PATTERN.matches(it) } ?: ""
    return """
        <!DOCTYPE html>
        <html><head>
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <style>html,body{margin:0;height:100%;background:#000;overflow:hidden}#p{width:100%;height:100%}</style>
        </head><body><div id="p"></div>
        <script>
          if (!"$safe") { $BRIDGE.onError(2); }
          var tag = document.createElement('script');
          tag.src = "https://www.youtube.com/iframe_api";
          tag.onerror = function () { $BRIDGE.onError(5); };
          document.head.appendChild(tag);
          function onYouTubeIframeAPIReady() {
            new YT.Player('p', {
              width: '100%', height: '100%', videoId: "$safe",
              playerVars: { autoplay: 1, playsinline: 1, rel: 0, fs: 1, origin: "$EMBED_ORIGIN" },
              events: {
                onReady: function (e) { e.target.playVideo(); },
                onError: function (e) { $BRIDGE.onError(e.data); }
              }
            });
          }
        </script>
        </body></html>
    """.trimIndent()
}
