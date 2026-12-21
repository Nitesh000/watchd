package app.watchd.feature.anime

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.anime.AnimeRepository
import app.watchd.core.data.anime.MangaShelf
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.model.AnimeItem
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MangaHomeState(val shelves: Map<MangaShelf, Rail<AnimeItem>> = MangaShelf.entries.associateWith { Rail() }) {
    val allFailed: Boolean get() = shelves.values.all { it.failed }
}

/** The Manga side of the Anime tab. Rails load only once the user switches to it. */
@HiltViewModel
class MangaViewModel @Inject constructor(
    private val repository: AnimeRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(MangaHomeState())
    val state: StateFlow<MangaHomeState> = _state.asStateFlow()
    private var started = false

    fun start() {
        if (started) return
        started = true
        refresh()
    }

    fun refresh() {
        _state.value = MangaHomeState()
        MangaShelf.entries.forEach(::loadShelf)
    }

    private fun loadShelf(shelf: MangaShelf) = viewModelScope.launch {
        val result = try {
            val includeAdult = !settings.settings.first().hideAdult
            repository.browse(shelf.query().copy(includeAdult = includeAdult), page = 1, RAIL_SIZE).items
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            null
        }
        _state.update { s ->
            s.copy(shelves = s.shelves + (shelf to Rail(result.orEmpty(), loading = false, failed = result == null)))
        }
    }

    private companion object {
        const val RAIL_SIZE = 15
    }
}
