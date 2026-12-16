package app.watchd.feature.share

import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.core.data.share.ShareCardData
import app.watchd.core.data.share.ShareRepository
import app.watchd.core.data.wallpaper.WallpaperRepository
import app.watchd.core.model.MediaType
import app.watchd.navigation.ShareRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShareUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val data: ShareCardData? = null,
    val template: ShareTemplate = ShareTemplate.Hero,
    val format: ShareFormat = ShareFormat.Story,
    /** The user's own score, 1–10, or 0 to show the community score. */
    val userRating: Int = 0,
    val busy: Boolean = false,
)

@HiltViewModel
class ShareViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ShareRepository,
    private val gallery: WallpaperRepository,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<ShareRoute>()
    private val _state = MutableStateFlow(ShareUiState())
    val state: StateFlow<ShareUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val data = when (route.source) {
                    SOURCE_ANILIST -> repository.forAnime(route.id)
                    else -> repository.forTitle(MediaType.valueOf(route.type ?: MediaType.Movie.name), route.id)
                }
                _state.update { it.copy(loading = false, data = data) }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                _state.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    fun setTemplate(template: ShareTemplate) = _state.update { it.copy(template = template) }
    fun setFormat(format: ShareFormat) = _state.update { it.copy(format = format) }
    fun setUserRating(rating: Int) = _state.update { it.copy(userRating = rating) }
    fun setBusy(busy: Boolean) = _state.update { it.copy(busy = busy) }

    suspend fun saveToGallery(bitmap: Bitmap) {
        gallery.saveBitmapToGallery(bitmap, _state.value.data?.title ?: "watchd")
    }

    companion object {
        const val SOURCE_TMDB = "tmdb"
        const val SOURCE_ANILIST = "anilist"
    }
}
