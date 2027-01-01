package app.watchd.screenshots

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import app.watchd.core.data.settings.BackupFrequency
import app.watchd.core.data.settings.BackupRetention
import app.watchd.feature.settings.AutoBackupCard
import app.watchd.feature.settings.AutoBackupUi
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Settings › Data › Automatic backups, with how long to keep them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h900dp-xxhdpi", application = android.app.Application::class)
class AutoBackupCardTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun keepPresets() {
        compose.setContent {
            AppFrame {
                AutoBackupCard(
                    ui = AutoBackupUi(
                        frequency = BackupFrequency.Daily,
                        retention = BackupRetention.Month,
                        folder = "content://com.android.externalstorage.documents/tree/primary%3ADownload%2FWatchd",
                        lastBackupAt = 1_798_000_000_000,
                    ),
                    onFrequency = {},
                    onRetention = {},
                    onChooseFolder = {},
                    onBackupNow = {},
                )
            }
        }
        compose.onRoot().captureRoboImage("screenshots/auto_backup_keep.png")
    }
}
