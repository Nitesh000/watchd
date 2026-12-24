package app.watchd.screenshots

import androidx.compose.ui.test.junit4.createComposeRule
import app.watchd.feature.auth.ExpiredAccount
import app.watchd.feature.auth.SignInExpiredDialog
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The prompt shown when a Trakt or AniList sign-in expired. Run with: ./gradlew recordRoborazziDebug -Pscreenshots */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class SignInExpiredTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun traktExpired() {
        compose.setContent {
            AppFrame(selectedTab = 0) { SignInExpiredDialog(ExpiredAccount.Trakt, onSignIn = {}, onDismiss = {}) }
        }
        captureScreenRoboImage("screenshots/sign_in_expired.png")
    }
}
