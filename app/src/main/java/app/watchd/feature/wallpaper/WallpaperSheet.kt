package app.watchd.feature.wallpaper

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.data.wallpaper.WallpaperTarget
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
        onClick = { open = true },
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = SCRIM_ALPHA),
        ),
        modifier = modifier,
    ) {
        Icon(Icons.Rounded.Wallpaper, contentDescription = stringResource(R.string.wallpaper_title))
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
                Row(Modifier.padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { option ->
                        FilterChip(selected = option == selected, onClick = {
                            selected = option
                        }, label = { Text(option.label) })
                    }
                }
            }
            if (busy) LinearWavyProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp))
            SheetRow(Icons.Rounded.Home, stringResource(R.string.wallpaper_home), !busy) {
                viewModel.set(selected.url, WallpaperTarget.Home)
            }
            SheetRow(Icons.Rounded.Lock, stringResource(R.string.wallpaper_lock), !busy) {
                viewModel.set(selected.url, WallpaperTarget.Lock)
            }
            SheetRow(Icons.Rounded.PhoneAndroid, stringResource(R.string.wallpaper_both), !busy) {
                viewModel.set(selected.url, WallpaperTarget.Both)
            }
            SheetRow(Icons.Rounded.Download, stringResource(R.string.wallpaper_save), !busy) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                } else {
                    viewModel.save(selected.url, name)
                }
            }
        }
    }
}

@Composable
private fun SheetRow(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { Icon(icon, contentDescription = null) },
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick).padding(horizontal = 8.dp),
    )
}
