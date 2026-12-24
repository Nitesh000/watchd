package app.watchd.feature.wallpaper

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.data.wallpaper.WallpaperTarget
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.component.WatchdProgress
import app.watchd.core.designsystem.component.groupedShape
import app.watchd.core.designsystem.icon.Symbols
import coil3.compose.AsyncImage

/** One image the user can pick, such as "Backdrop" or "Poster". */
data class WallpaperOption(val label: String, val url: String, val aspectRatio: Float)

private const val SCRIM_ALPHA = 0.8f
private const val MAX_PREVIEW_HEIGHT = 320

/** A round button for the hero that opens [WallpaperSheet]. Hidden when there's no image. */
@Composable
fun WallpaperButton(options: List<WallpaperOption>, name: String, modifier: Modifier = Modifier) {
    if (options.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    FilledTonalIconButton(
        shapes = IconButtonDefaults.shapes(),
        onClick = { open = true },
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = SCRIM_ALPHA),
        ),
        modifier = modifier,
    ) {
        Icon(Symbols.Wallpaper, contentDescription = stringResource(R.string.wallpaper_title))
    }
    if (open) WallpaperSheet(options, name, onDismiss = { open = false })
}

@Composable
fun WallpaperSheet(
    options: List<WallpaperOption>,
    name: String,
    onDismiss: () -> Unit,
    viewModel: WallpaperViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf(options.first()) }
    val messages = mapOf(
        WallpaperEvent.WallpaperSet::class to stringResource(R.string.wallpaper_set),
        WallpaperEvent.Saved::class to stringResource(R.string.wallpaper_saved),
    )
    val failed = stringResource(R.string.wallpaper_failed)
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            val text =
                (event as? WallpaperEvent.Failed)?.let { "$failed ${it.message.orEmpty()}" } ?: messages[event::class]
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
            if (event !is WallpaperEvent.Failed) dismiss()
        }
    }
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.save(selected.url, name)
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(
                stringResource(R.string.wallpaper_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            AsyncImage(
                model = selected.url,
                contentDescription = selected.label,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .fillMaxWidth()
                    .heightIn(max = MAX_PREVIEW_HEIGHT.dp)
                    .aspectRatio(selected.aspectRatio, matchHeightConstraintsFirst = true)
                    .clip(MaterialTheme.shapes.large),
            )
            if (options.size > 1) {
                PillToggle(
                    options = options.map { it.label },
                    selectedIndex = options.indexOf(selected),
                    onSelect = { selected = options[it] },
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
            if (busy) WatchdProgress(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp))
            // One rounded group of actions, like the rest of the app's lists.
            val actions = listOf(
                Triple(Symbols.Home, R.string.wallpaper_home) { viewModel.set(selected.url, WallpaperTarget.Home) },
                Triple(Symbols.Lock, R.string.wallpaper_lock) { viewModel.set(selected.url, WallpaperTarget.Lock) },
                Triple(Symbols.PhoneAndroid, R.string.wallpaper_both) {
                    viewModel.set(selected.url, WallpaperTarget.Both)
                },
                Triple(Symbols.Download, R.string.wallpaper_save) {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else {
                        viewModel.save(selected.url, name)
                    }
                },
            )
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                actions.forEachIndexed { index, (icon, label, onClick) ->
                    SheetRow(icon, stringResource(label), !busy, groupedShape(index, actions.size), onClick)
                }
            }
        }
    }
}

@Composable
private fun SheetRow(icon: ImageVector, label: String, enabled: Boolean, shape: Shape, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        ListItem(
            headlineContent = { Text(label) },
            leadingContent = {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Icon(icon, contentDescription = null, modifier = Modifier.padding(8.dp))
                }
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}
