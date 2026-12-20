package app.watchd.core.designsystem

import androidx.compose.material3.SnackbarHostState
import app.watchd.core.designsystem.component.LatestSnackbar
import app.watchd.core.designsystem.component.SnackbarTone
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LatestSnackbarTest {
    // runCurrent, not advanceUntilIdle: virtual time must not run out the snackbar's own timeout.
    @Test fun `a new message replaces the current one instead of queueing`() = runTest {
        val state = SnackbarHostState()
        val latest = LatestSnackbar(state, backgroundScope)
        repeat(20) {
            latest.show("Episode ${it + 1} marked as watched", SnackbarTone.Success, "Undo")
            runCurrent()
        }
        assertEquals("Episode 20 marked as watched", state.currentSnackbarData?.visuals?.message)
        state.currentSnackbarData?.dismiss()
        runCurrent()
        // Nothing was waiting behind it.
        assertNull(state.currentSnackbarData)
    }
}
