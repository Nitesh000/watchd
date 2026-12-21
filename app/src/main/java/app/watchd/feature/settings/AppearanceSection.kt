package app.watchd.feature.settings

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import app.watchd.R
import app.watchd.core.appicon.AppIcon
import app.watchd.core.appicon.AppIcons
import app.watchd.core.data.settings.ColorPalette
import app.watchd.core.designsystem.component.LatestSnackbar
import app.watchd.core.designsystem.component.SnackbarTone
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.theme.scheme
import app.watchd.core.designsystem.theme.swatch
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

private val TileWidth = 76.dp
private val SwatchSize = 52.dp

/** Wallpaper colours (Android 12+) and the built-in palettes, as a wrapping grid of swatches. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PalettePicker(
    palette: ColorPalette,
    wallpaper: Boolean,
    amoled: Boolean,
    onWallpaper: () -> Unit,
    onPalette: (ColorPalette) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = MaterialTheme.colorScheme.background.isDark()
    val context = LocalContext.current
    FlowRow(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val scheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            ChoiceTile(R.string.palette_wallpaper, selected = wallpaper, onClick = onWallpaper) { ring ->
                Swatch(scheme.swatch(), ring, amoled && dark)
            }
        }
        ColorPalette.entries.forEach { option ->
            ChoiceTile(option.label, selected = !wallpaper && option == palette, onClick = {
                onPalette(option)
            }) { ring ->
                Swatch(option.scheme(dark).swatch(), ring, amoled && dark)
            }
        }
    }
}

/** A zero-width border still draws a hairline, so skip it entirely when unselected. */
@Composable
private fun Modifier.ring(width: Dp, shape: Shape): Modifier =
    if (width > 0.dp) border(width, MaterialTheme.colorScheme.primary, shape) else this

private const val DARK_LUMINANCE = 0.2f

private fun Color.isDark() = luminance() < DARK_LUMINANCE

/** A circle cut into four: background on the left, the three accents stacked on the right. */
@Composable
private fun Swatch(colors: List<Color>, ring: Dp, amoled: Boolean) {
    val (background, primary, secondary, tertiary) = colors
    Row(
        Modifier
            .size(SwatchSize)
            .ring(ring, CircleShape)
            .padding(ring + 2.dp)
            .clip(CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
    ) {
        Box(Modifier.weight(1f).fillMaxSize().background(if (amoled) Color.Black else background))
        Column(Modifier.weight(1f).fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth().background(primary))
            Box(Modifier.weight(1f).fillMaxWidth().background(secondary))
            Box(Modifier.weight(1f).fillMaxWidth().background(tertiary))
        }
    }
}

@Composable
private fun ChoiceTile(
    @StringRes label: Int,
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable (ring: Dp) -> Unit,
) {
    val ring by animateDpAsState(if (selected) 3.dp else 0.dp, label = "ring")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(TileWidth)
            .clip(RoundedCornerShape(16.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 6.dp),
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            content(ring)
            if (selected) {
                Icon(
                    Symbols.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .size(20.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .padding(3.dp),
                )
            }
        }
        Text(
            stringResource(label),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@HiltViewModel
class AppIconViewModel @Inject constructor(private val icons: AppIcons) : ViewModel() {
    fun current(): AppIcon = icons.current()
    fun set(icon: AppIcon) = icons.set(icon)
}

@Composable
internal fun AppIconPicker(
    snackbar: LatestSnackbar,
    modifier: Modifier = Modifier,
    viewModel: AppIconViewModel = hiltViewModel(),
) {
    var selected by remember { mutableStateOf(viewModel.current()) }
    val resources = LocalResources.current
    AppIconGrid(selected, modifier = modifier, onSelect = { icon ->
        if (icon != selected) {
            selected = icon
            viewModel.set(icon)
            snackbar.show(resources.getString(R.string.app_icon_changed), SnackbarTone.Success)
        }
    })
}

/** The launcher icon styles, drawn the way an adaptive icon is: both layers, cropped by the mask. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppIconGrid(selected: AppIcon, onSelect: (AppIcon) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppIcon.entries.forEach { icon ->
                ChoiceTile(icon.label, selected = icon == selected, onClick = { onSelect(icon) }) { ring ->
                    IconPreview(icon, ring)
                }
            }
        }
        Text(
            stringResource(R.string.app_icon_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        )
    }
}

/** Adaptive icons are 108 dp with a 72 dp visible area, so the layers are drawn 1.5x and cropped. */
private const val ADAPTIVE_BLEED = 1.5f

@Composable
fun IconPreview(icon: AppIcon, ring: Dp, modifier: Modifier = Modifier, shape: Shape = CircleShape) {
    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(SwatchSize)
            .ring(ring, shape)
            .padding(ring + 2.dp)
            .clip(shape),
    ) {
        val layer = Modifier.requiredSize(maxWidth * ADAPTIVE_BLEED)
        Image(painterResource(icon.background), contentDescription = null, modifier = layer)
        Image(painterResource(icon.foreground), contentDescription = null, modifier = layer)
    }
}

private val ColorPalette.label: Int
    get() = when (this) {
        ColorPalette.Ember -> R.string.palette_ember
        ColorPalette.Catppuccin -> R.string.palette_catppuccin
        ColorPalette.Dracula -> R.string.palette_dracula
        ColorPalette.Nord -> R.string.palette_nord
        ColorPalette.Gruvbox -> R.string.palette_gruvbox
        ColorPalette.TokyoNight -> R.string.palette_tokyo_night
        ColorPalette.RosePine -> R.string.palette_rose_pine
        ColorPalette.Everforest -> R.string.palette_everforest
        ColorPalette.Solarized -> R.string.palette_solarized
        ColorPalette.Festive -> R.string.palette_festive
        ColorPalette.Mono -> R.string.palette_mono
    }
