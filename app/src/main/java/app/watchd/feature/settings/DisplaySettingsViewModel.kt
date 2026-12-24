package app.watchd.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.data.settings.StartTab
import app.watchd.core.designsystem.component.CatalogLayout
import app.watchd.core.designsystem.component.PosterTitle
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

/** Settings → Display. */
@HiltViewModel
class DisplaySettingsViewModel @Inject constructor(private val repository: SettingsRepository) : ViewModel() {
    fun setGridColumns(columns: Int) = launch { repository.setGridColumns(columns) }
    fun setPosterTitle(position: PosterTitle) = launch { repository.setPosterTitle(position) }
    fun setCatalogLayout(layout: CatalogLayout) = launch { repository.setCatalogLayout(layout) }
    fun setShowRatings(enabled: Boolean) = launch { repository.setShowRatings(enabled) }
    fun setShowCredits(enabled: Boolean) = launch { repository.setShowCredits(enabled) }
    fun setStartTab(tab: StartTab) = launch { repository.setStartTab(tab) }
    fun setShowMoviesTvTab(enabled: Boolean) = launch { repository.setShowMoviesTvTab(enabled) }
    fun setShowAnimeTab(enabled: Boolean) = launch { repository.setShowAnimeTab(enabled) }
    fun setShowManga(enabled: Boolean) = launch { repository.setShowManga(enabled) }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
