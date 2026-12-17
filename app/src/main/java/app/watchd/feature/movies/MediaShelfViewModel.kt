package app.watchd.feature.movies

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import androidx.paging.PagingData
import androidx.paging.cachedIn
import app.watchd.core.data.media.MediaRepository
import app.watchd.core.data.media.MediaShelf
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.navigation.MediaShelfRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

@HiltViewModel
class MediaShelfViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: MediaRepository,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<MediaShelfRoute>()
    val type: MediaType = MediaType.valueOf(route.type)
    val shelf: MediaShelf = MediaShelf.valueOf(route.shelf)
    val results: Flow<PagingData<MediaItem>> = repository.shelfPager(type, shelf).cachedIn(viewModelScope)
}
