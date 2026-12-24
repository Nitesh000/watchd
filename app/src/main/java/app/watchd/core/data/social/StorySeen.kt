package app.watchd.core.data.social

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Which story slides (AniList activity ids) you've viewed, for as long as the app runs. */
@Singleton
class StorySeen @Inject constructor() {
    private val _seen = MutableStateFlow<Set<Long>>(emptySet())
    val seen: StateFlow<Set<Long>> = _seen.asStateFlow()

    fun mark(id: Long) = _seen.update { if (id in it) it else it + id }
}
