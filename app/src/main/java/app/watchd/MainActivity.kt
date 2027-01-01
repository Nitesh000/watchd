package app.watchd

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.watchd.core.data.auth.AniListAuthRepository
import app.watchd.core.data.auth.SignInResult
import app.watchd.core.data.auth.TraktAuthRepository
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.designsystem.component.LocalDisplayPrefs
import app.watchd.core.designsystem.haptics.WatchdHaptics
import app.watchd.core.designsystem.theme.WatchdTheme
import app.watchd.core.sync.SyncScheduler
import app.watchd.feature.crash.CrashPrompt
import app.watchd.navigation.DeepLink
import app.watchd.navigation.WatchdRoot
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository

    @Inject lateinit var traktAuth: TraktAuthRepository

    @Inject lateinit var aniListAuth: AniListAuthRepository

    @Inject lateinit var syncScheduler: SyncScheduler

    private val deepLinks = Channel<DeepLink>(Channel.CONFLATED)

    /**
     * The splash stays up until settings load (a few ms), so the first frame already has the
     * user's theme and start tab and nothing flickers or jumps.
     */
    @Volatile private var settingsLoaded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { !settingsLoaded }
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            val loaded by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
            val settings = loaded ?: return@setContent
            SideEffect { settingsLoaded = true }
            val secure = settings.secureScreen
            LaunchedEffect(secure) {
                if (secure) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
            val startTab = remember { settings.effectiveStartTab }
            WatchdTheme(
                themeMode = settings.themeMode,
                amoledBlack = settings.amoledBlack,
                dynamicColor = settings.dynamicColor,
                palette = settings.palette,
                motion = settings.motion,
            ) {
                CompositionLocalProvider(LocalDisplayPrefs provides settings.display) {
                    WatchdHaptics(settings.vibration, settings.tapVibration) {
                        WatchdRoot(
                            startTab = startTab,
                            showMoviesTv = settings.moviesTvTabVisible,
                            showAnime = settings.animeTabVisible,
                            deepLinks = deepLinks.receiveAsFlow(),
                        )
                        CrashPrompt(enabled = settings.crashReportsOptIn)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        DeepLink.from(intent)?.let {
            deepLinks.trySend(it)
            return
        }
        val uri = intent?.data ?: return
        DeepLink.from(uri)?.let {
            deepLinks.trySend(it)
            return
        }
        val signIn: (suspend () -> SignInResult)? = when {
            traktAuth.isAuthRedirect(uri) -> ({ traktAuth.completeSignIn(uri) })
            aniListAuth.isAuthRedirect(uri) -> ({ aniListAuth.completeSignIn(uri) })
            else -> null
        }
        if (signIn == null) return
        lifecycleScope.launch {
            val message = when (val result = signIn()) {
                SignInResult.Success -> {
                    // Fetch history, progress and lists now: a sign-in after an expired one starts
                    // from an empty local copy, and the periodic sync may be hours away.
                    syncScheduler.syncNow()
                    getString(R.string.sign_in_success)
                }
                SignInResult.Cancelled -> null
                SignInResult.Expired -> getString(R.string.sign_in_expired)
                is SignInResult.Failed -> getString(R.string.sign_in_failed, result.message.orEmpty())
            }
            message?.let { Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show() }
        }
    }
}
