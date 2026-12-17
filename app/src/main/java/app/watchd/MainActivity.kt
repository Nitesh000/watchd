package app.watchd

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.watchd.core.data.auth.SignInResult
import app.watchd.core.data.auth.TraktAuthRepository
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.data.settings.UserSettings
import app.watchd.core.designsystem.theme.WatchdTheme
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

    private val deepLinks = Channel<DeepLink>(Channel.CONFLATED)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = UserSettings())
            WatchdTheme(
                themeMode = settings.themeMode,
                amoledBlack = settings.amoledBlack,
                dynamicColor = settings.dynamicColor,
            ) {
                WatchdRoot(deepLinks = deepLinks.receiveAsFlow())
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
        val uri = intent?.data
        if (!traktAuth.isAuthRedirect(uri) || uri == null) return
        lifecycleScope.launch {
            val message = when (val result = traktAuth.completeSignIn(uri)) {
                SignInResult.Success -> getString(R.string.sign_in_success)
                SignInResult.Cancelled -> null
                SignInResult.Expired -> getString(R.string.sign_in_expired)
                is SignInResult.Failed -> getString(R.string.sign_in_failed, result.message.orEmpty())
            }
            message?.let { Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show() }
        }
    }
}
