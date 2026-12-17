package app.watchd.feature.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.core.data.anime.AniListLibrary
import app.watchd.core.data.anime.LibraryItem
import app.watchd.core.data.anime.LibraryType
import app.watchd.core.data.anime.ListEntry
import app.watchd.core.data.anime.ListStatus
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.navigation.AniListLibraryRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val type: LibraryType = LibraryType.Anime,
    val items: Map<LibraryType, List<LibraryItem>> = emptyMap(),
    val status: ListStatus = ListStatus.Current,
    val loading: Boolean = true,
    val error: String? = null,
    /** Entries with a +1 in flight. */
    val saving: Set<Long> = emptySet(),
) {
    val all: List<LibraryItem> get() = items[type].orEmpty()
    val counts: Map<ListStatus, Int> get() = all.groupingBy { it.status }.eachCount()
    val visible: List<LibraryItem> get() = all.filter { it.status == status }
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val library: AniListLibrary,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(
        LibraryUiState(type = LibraryType.valueOf(savedStateHandle.toRoute<AniListLibraryRoute>().type)),
    )
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        val type = _state.value.type
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val includeAdult = !settings.settings.first().hideAdult
                val items = library.collection(type, includeAdult)
                _state.update { s ->
                    val status = s.status.takeIf { st -> items.any { it.status == st } }
                        ?: ListStatus.entries.firstOrNull { st -> items.any { it.status == st } }
                        ?: s.status
                    s.copy(items = s.items + (type to items), loading = false, status = status)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                _state.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    fun setType(type: LibraryType) {
        _state.update { it.copy(type = type) }
        if (type !in _state.value.items) load()
    }

    fun setStatus(status: ListStatus) = _state.update { it.copy(status = status) }

    /** One more episode or chapter. Finishing the last one moves the entry to Completed. */
    fun increment(item: LibraryItem) {
        if (item.entryId in _state.value.saving) return
        val progress = item.progress + 1
        val done = item.total != null && progress >= item.total
        val updated = item.copy(progress = progress, status = if (done) ListStatus.Completed else item.status)
        replace(updated, saving = true)
        viewModelScope.launch {
            try {
                val entry = ListEntry(item.entryId, item.mediaId, item.status, item.progress, item.score, item.total)
                library.save(entry, updated.status, progress, item.score)
                _state.update { it.copy(saving = it.saving - item.entryId) }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                replace(item, saving = false)
                _state.update { it.copy(error = e.message) }
            }
        }
    }

    private fun replace(item: LibraryItem, saving: Boolean) = _state.update { s ->
        val list = s.items[item.type].orEmpty().map { if (it.entryId == item.entryId) item else it }
        s.copy(
            items = s.items + (item.type to list),
            saving = if (saving) s.saving + item.entryId else s.saving - item.entryId,
        )
    }
}
