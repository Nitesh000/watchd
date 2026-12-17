package app.watchd.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.watchd.R

/** Opens the system file pickers and passes the chosen file to [DataViewModel]. */
class DataActions(val export: (ExportKind) -> Unit, val import: (ImportKind) -> Unit)

@Composable
fun rememberDataActions(viewModel: DataViewModel, snackbar: SnackbarHostState): DataActions {
    var pendingExport by remember { mutableStateOf<ExportKind?>(null) }
    var pendingImport by remember { mutableStateOf<ImportKind?>(null) }
    val createLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val kind = pendingExport
        if (uri != null && kind != null) viewModel.export(kind, uri)
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val kind = pendingImport
        if (uri != null && kind != null) viewModel.import(kind, uri)
    }
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            val text = when (event) {
                DataEvent.Exported -> resources.getString(R.string.data_exported)
                DataEvent.Restored -> resources.getString(R.string.data_restored)
                DataEvent.NeedsSignIn -> resources.getString(R.string.data_needs_sign_in)
                is DataEvent.Failed -> resources.getString(R.string.data_failed, event.message.orEmpty())
                is DataEvent.Imported -> buildString {
                    val r = event.result
                    append(resources.getQuantityString(R.plurals.data_imported, r.imported, r.imported))
                    if (r.notFound.isNotEmpty()) {
                        append(". ")
                        append(resources.getQuantityString(R.plurals.data_not_found, r.notFound.size, r.notFound.size))
                    }
                }
            }
            snackbar.showSnackbar(text)
        }
    }
    return remember(createLauncher, openLauncher) {
        DataActions(
            export = { kind ->
                pendingExport = kind
                createLauncher.launch(kind.fileName)
            },
            import = { kind ->
                pendingImport = kind
                openLauncher.launch(kind.mimes)
            },
        )
    }
}

internal fun LazyListScope.dataItems(actions: DataActions, busy: Boolean) {
    item(key = "export-letterboxd") {
        DataRow(R.string.data_export_letterboxd, null, Icons.Rounded.Download, busy) {
            actions.export(ExportKind.Letterboxd)
        }
    }
    item(key = "export-mal") {
        DataRow(R.string.data_export_mal, R.string.data_export_mal_summary, Icons.Rounded.Download, busy) {
            actions.export(ExportKind.Mal)
        }
    }
    item(key = "export-trakt") {
        DataRow(R.string.data_export_trakt, null, Icons.Rounded.Download, busy) { actions.export(ExportKind.Trakt) }
    }
    item(key = "import-letterboxd") {
        DataRow(R.string.data_import_letterboxd, R.string.data_import_letterboxd_summary, Icons.Rounded.Upload, busy) {
            actions.import(ImportKind.Letterboxd)
        }
    }
    item(key = "import-mal") {
        DataRow(R.string.data_import_mal, R.string.data_import_mal_summary, Icons.Rounded.Upload, busy) {
            actions.import(ImportKind.Mal)
        }
    }
    item(key = "import-bingers") {
        DataRow(R.string.data_import_bingers, R.string.data_import_bingers_summary, Icons.Rounded.Upload, busy) {
            actions.import(ImportKind.Bingers)
        }
    }
    item(key = "backup") {
        DataRow(R.string.data_backup, null, Icons.Rounded.Download, busy) { actions.export(ExportKind.Settings) }
    }
    item(key = "restore") {
        DataRow(R.string.data_restore, null, Icons.Rounded.Upload, busy) { actions.import(ImportKind.Settings) }
    }
}

@Composable
private fun DataRow(
    @StringRes title: Int,
    @StringRes summary: Int?,
    icon: ImageVector,
    busy: Boolean,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(stringResource(title)) },
        supportingContent = when {
            busy -> {
                { Text(stringResource(R.string.data_working)) }
            }
            summary != null -> {
                { Text(stringResource(summary)) }
            }
            else -> null
        },
        leadingContent = { Icon(icon, contentDescription = null) },
        modifier = if (busy) Modifier else Modifier.clickable(onClick = onClick),
    )
}

internal fun LazyListScope.blockedItems(blocked: List<String>, onUnblock: (String) -> Unit) {
    item(key = "blocked-summary") {
        ListItem(
            headlineContent = {
                Text(
                    if (blocked.isEmpty()) {
                        stringResource(R.string.blocked_none)
                    } else {
                        pluralStringResource(R.plurals.blocked_count, blocked.size, blocked.size)
                    },
                )
            },
        )
    }
    items(blocked, key = { "blocked-$it" }) { user ->
        ListItem(
            headlineContent = { Text(user) },
            trailingContent = {
                TextButton(onClick = { onUnblock(user) }) { Text(stringResource(R.string.blocked_unblock)) }
            },
        )
    }
}
