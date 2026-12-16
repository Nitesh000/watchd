package app.watchd.feature.wallpaper

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.wallpaper.WallpaperRepository
import app.watchd.core.data.wallpaper.WallpaperTarget
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface WallpaperEvent {
    data object WallpaperSet : WallpaperEvent
    data object Saved : WallpaperEvent
    data class Failed(val message: String?) : WallpaperEvent
}

@HiltViewModel
class WallpaperViewModel @Inject constructor(private val repository: WallpaperRepository) : ViewModel() {
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val events = Channel<WallpaperEvent>(Channel.BUFFERED)
    val eventFlow: Flow<WallpaperEvent> = events.receiveAsFlow()

    fun set(url: String, target: WallpaperTarget) = run(WallpaperEvent.WallpaperSet) {
        repository.setWallpaper(url, target)
    }

    fun save(url: String, name: String) = run(WallpaperEvent.Saved) { repository.saveToGallery(url, name) }

    private fun run(success: WallpaperEvent, block: suspend () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            val event = try {
                block()
                success
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                WallpaperEvent.Failed(e.message)
            }
            _busy.value = false
            events.send(event)
        }
    }
}
