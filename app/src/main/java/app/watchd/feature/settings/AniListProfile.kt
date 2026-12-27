package app.watchd.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.watchd.R
import app.watchd.core.data.anime.AniListProfile
import app.watchd.core.data.anime.AniListProfileRepository
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.feature.title.openUrl
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AniListProfileState(
    val profile: AniListProfile? = null,
    val loading: Boolean = false,
    val saving: Boolean = false,
    val error: Boolean = false,
    val saved: Boolean = false,
)

/** Loads the AniList profile settings when the editor opens and saves them in one request. */
@HiltViewModel
class AniListProfileViewModel @Inject constructor(private val repository: AniListProfileRepository) : ViewModel() {
    private val _state = MutableStateFlow(AniListProfileState())
    val state: StateFlow<AniListProfileState> = _state.asStateFlow()

    fun load() {
        _state.value = AniListProfileState(loading = true)
        run({ _state.update { it.copy(profile = repository.load(), loading = false) } }) {
            _state.update { it.copy(loading = false, error = true) }
        }
    }

    fun edit(change: AniListProfile.() -> AniListProfile) {
        _state.update { s -> s.copy(profile = s.profile?.change(), saved = false, error = false) }
    }

    fun save(onDone: () -> Unit) {
        val profile = _state.value.profile ?: return
        _state.update { it.copy(saving = true, error = false) }
        run({
            repository.save(profile)
            _state.update { it.copy(saving = false, saved = true) }
            onDone()
        }) { _state.update { it.copy(saving = false, error = true) } }
    }

    private fun run(block: suspend () -> Unit, onError: () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                onError()
            }
        }
    }
}

/** Settings › Accounts: edit the AniList profile here; the avatar and banner open the site. */
@Composable
internal fun AniListProfileRow(modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = { Icon(Symbols.Edit, contentDescription = null) },
        headlineContent = { Text(stringResource(R.string.anilist_profile_edit)) },
        supportingContent = { Text(stringResource(R.string.anilist_profile_edit_summary)) },
        modifier = modifier.clickable { open = true },
    )
    if (open) AniListProfileSheet(onDismiss = { open = false })
}

/** Trakt's API can't change a profile, so this opens Trakt's own settings. */
@Composable
internal fun TraktProfileRow(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = { Icon(Symbols.OpenInNew, contentDescription = null) },
        headlineContent = { Text(stringResource(R.string.trakt_profile_edit)) },
        supportingContent = { Text(stringResource(R.string.trakt_profile_edit_summary)) },
        modifier = modifier.clickable { openUrl(context, TRAKT_SETTINGS) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AniListProfileSheet(onDismiss: () -> Unit, viewModel: AniListProfileViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.load() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Text(
                stringResource(R.string.anilist_profile_edit),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            val profile = state.profile
            when {
                profile != null -> ProfileForm(profile, viewModel::edit)
                state.loading -> FormSkeleton()
            }
            if (state.error) {
                Text(
                    stringResource(
                        if (profile ==
                            null
                        ) {
                            R.string.anilist_profile_load_failed
                        } else {
                            R.string.anilist_profile_save_failed
                        },
                    ),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
            SheetActions(canSave = profile != null && !state.saving, onSave = { viewModel.save(onDismiss) })
        }
    }
}

@Composable
private fun ProfileForm(profile: AniListProfile, onEdit: (AniListProfile.() -> AniListProfile) -> Unit) {
    Column { ProfileFields(profile, onEdit) }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.ProfileFields(
    profile: AniListProfile,
    onEdit: (AniListProfile.() -> AniListProfile) -> Unit,
) {
    OutlinedTextField(
        value = profile.about,
        onValueChange = { text -> onEdit { copy(about = text) } },
        label = { Text(stringResource(R.string.anilist_profile_about)) },
        minLines = 3,
        maxLines = 8,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
    )
    Choices(R.string.anilist_profile_title_language, AniListProfileRepository.TitleLanguages, profile.titleLanguage) {
        onEdit { copy(titleLanguage = it) }
    }
    Choices(
        R.string.anilist_profile_staff_language,
        AniListProfileRepository.StaffNameLanguages,
        profile.staffNameLanguage,
    ) { onEdit { copy(staffNameLanguage = it) } }
    Choices(R.string.anilist_profile_score_format, AniListProfileRepository.ScoreFormats, profile.scoreFormat) {
        onEdit { copy(scoreFormat = it) }
    }
    ColorChoices(profile.profileColor) { onEdit { copy(profileColor = it) } }
    Toggle(R.string.anilist_profile_adult, profile.adultContent) { onEdit { copy(adultContent = it) } }
    Toggle(R.string.anilist_profile_airing, profile.airingNotifications) { onEdit { copy(airingNotifications = it) } }
    Toggle(R.string.anilist_profile_messages, profile.messagesFromFollowingOnly) {
        onEdit { copy(messagesFromFollowingOnly = it) }
    }
    val context = LocalContext.current
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = { Icon(Symbols.OpenInNew, contentDescription = null) },
        headlineContent = { Text(stringResource(R.string.anilist_profile_images)) },
        supportingContent = { Text(stringResource(R.string.anilist_profile_images_summary)) },
        modifier = Modifier.padding(horizontal = 8.dp).clickable { openUrl(context, ANILIST_SETTINGS) },
    )
}

@Composable
private fun Choices(@StringRes title: Int, values: List<String>, selected: String, onSelect: (String) -> Unit) {
    Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            values.forEach { value ->
                FilterChip(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    label = { Text(stringResource(choiceLabel(value))) },
                )
            }
        }
    }
}

@Composable
private fun ColorChoices(selected: String, onSelect: (String) -> Unit) {
    Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
        Text(stringResource(R.string.anilist_profile_color), style = MaterialTheme.typography.titleSmall)
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AniListProfileRepository.ProfileColors.forEach { name ->
                val label = stringResource(choiceLabel(name))
                val chosen = name == selected
                Surface(
                    shape = CircleShape,
                    color = profileColor(name),
                    modifier = Modifier
                        .size(36.dp)
                        .then(
                            if (chosen) {
                                Modifier.border(
                                    3.dp,
                                    MaterialTheme.colorScheme.onSurface,
                                    CircleShape,
                                )
                            } else {
                                Modifier
                            },
                        )
                        .semantics {
                            contentDescription = label
                            this.selected = chosen
                        }
                        .clickable(role = Role.RadioButton) { onSelect(name) },
                ) {}
            }
        }
    }
}

@Composable
private fun Toggle(@StringRes title: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(stringResource(title)) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
        modifier = Modifier.padding(horizontal = 8.dp),
    )
}

@Composable
private fun SheetActions(canSave: Boolean, onSave: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), horizontalArrangement = Arrangement.End) {
        Button(onClick = onSave, enabled = canSave, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.anilist_profile_save))
        }
    }
}

@Composable
private fun FormSkeleton() {
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SkeletonBox(Modifier.fillMaxWidth().heightIn(min = 96.dp))
        repeat(SKELETON_ROWS) { SkeletonBox(Modifier.fillMaxWidth().height(40.dp)) }
    }
}

/** AniList's own profile colours. */
private val AniListColors = mapOf(
    "blue" to Color(0xFF3DB4F2),
    "purple" to Color(0xFFC063FF),
    "pink" to Color(0xFFFC9DD6),
    "orange" to Color(0xFFEF881A),
    "red" to Color(0xFFE13333),
    "green" to Color(0xFF4CCA51),
    "gray" to Color(0xFF677B94),
)

private fun profileColor(name: String): Color = AniListColors[name] ?: AniListColors.getValue("blue")

@Suppress("CyclomaticComplexMethod")
private fun choiceLabel(value: String): Int = when (value) {
    "ROMAJI" -> R.string.anilist_lang_romaji
    "ENGLISH" -> R.string.anilist_lang_english
    "NATIVE" -> R.string.anilist_lang_native
    "ROMAJI_STYLISED" -> R.string.anilist_lang_romaji_stylised
    "ENGLISH_STYLISED" -> R.string.anilist_lang_english_stylised
    "NATIVE_STYLISED" -> R.string.anilist_lang_native_stylised
    "ROMAJI_WESTERN" -> R.string.anilist_staff_romaji_western
    "POINT_100" -> R.string.anilist_score_100
    "POINT_10_DECIMAL" -> R.string.anilist_score_10_decimal
    "POINT_10" -> R.string.anilist_score_10
    "POINT_5" -> R.string.anilist_score_5
    "POINT_3" -> R.string.anilist_score_3
    "purple" -> R.string.anilist_color_purple
    "pink" -> R.string.anilist_color_pink
    "orange" -> R.string.anilist_color_orange
    "red" -> R.string.anilist_color_red
    "green" -> R.string.anilist_color_green
    "gray" -> R.string.anilist_color_gray
    else -> R.string.anilist_color_blue
}

private const val ANILIST_SETTINGS = "https://anilist.co/settings"
private const val TRAKT_SETTINGS = "https://trakt.tv/settings"
private const val SKELETON_ROWS = 5
