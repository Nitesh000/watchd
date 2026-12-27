package app.watchd.feature.person

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.core.data.anime.AniListVotes
import app.watchd.core.data.person.CreditGroup
import app.watchd.core.data.person.PersonCredit
import app.watchd.core.data.person.PersonDetails
import app.watchd.core.data.person.PersonRepository
import app.watchd.core.data.person.PersonSource
import app.watchd.core.data.person.arranged
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.model.WorksSort
import app.watchd.navigation.PersonRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PersonUiState(
    val route: PersonRoute,
    val details: PersonDetails? = null,
    val loading: Boolean = true,
    val error: String? = null,
    /** The filmography tab picked under Known for. */
    val group: CreditGroup? = null,
    val searchOpen: Boolean = false,
    val query: String = "",
    val sort: WorksSort = WorksSort.Newest,
) {
    val source: PersonSource get() = PersonSource.valueOf(route.source)

    /** The groups with credits, in display order, Known for left out (it has its own rail). */
    val groups: List<CreditGroup>
        get() = details?.credits?.keys.orEmpty().filter { it != CreditGroup.KnownFor }.sortedBy { it.ordinal }

    val selectedGroup: CreditGroup? get() = group?.takeIf { it in groups } ?: groups.firstOrNull()

    /** The picked group's credits, searched and sorted. */
    val shownCredits: List<PersonCredit>
        get() = selectedGroup?.let {
            details?.credits?.get(it)
        }.orEmpty().arranged(query.takeIf { searchOpen }.orEmpty(), sort)
}

@HiltViewModel
class PersonViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: PersonRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
    private val votes: AniListVotes,
) : ViewModel() {
    val canVote: Boolean get() = votes.canVote
    private var toggling = false
    private val route = savedStateHandle.toRoute<PersonRoute>()
    private val _state = MutableStateFlow(PersonUiState(route))
    val state: StateFlow<PersonUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val includeAdult = !settings.settings.first().hideAdult
                val today = LocalDate.now(clock)
                val details = repository.person(_state.value.source, route.id, includeAdult, today)
                _state.update { it.copy(details = details, loading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                _state.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    fun selectGroup(group: CreditGroup) = _state.update { it.copy(group = group) }

    fun toggleSearch() = _state.update { it.copy(searchOpen = !it.searchOpen, query = "") }

    fun setQuery(query: String) = _state.update { it.copy(query = query) }

    fun setSort(sort: WorksSort) = _state.update { it.copy(sort = sort) }

    /** Hearts or un-hearts this AniList voice actor or staff member. */
    fun toggleFavourite() {
        val details = _state.value.details ?: return
        val before = details.favourite ?: return
        if (toggling) return
        toggling = true
        setFavourite(!before)
        viewModelScope.launch {
            if (runCatching { votes.toggleStaff(route.id) }.isFailure) setFavourite(before)
            toggling = false
        }
    }

    private fun setFavourite(value: Boolean) = _state.update { state ->
        val details = state.details ?: return@update state
        val count = details.favourites?.let { if (value) it + 1 else (it - 1).coerceAtLeast(0) }
        state.copy(details = details.copy(favourite = value, favourites = count))
    }
}
