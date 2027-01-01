package app.watchd.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.data.settings.BackupFrequency
import app.watchd.core.data.settings.BackupRetention
import app.watchd.core.data.transfer.TransferProgress
import app.watchd.core.data.transfer.TransferStage
import app.watchd.core.designsystem.component.LatestSnackbar
import app.watchd.core.designsystem.component.SnackbarTone
import app.watchd.core.designsystem.component.WatchdProgress
import app.watchd.core.designsystem.component.show
import app.watchd.core.designsystem.icon.Symbols

/** Opens the system file pickers and passes the chosen file to [DataViewModel]. */
class DataActions(
    val export: (ExportKind) -> Unit,
    val import: (ImportKind) -> Unit,
    val chooseBackupFolder: () -> Unit = {},
    val setBackupFrequency: (BackupFrequency) -> Unit = {},
    val setBackupRetention: (BackupRetention) -> Unit = {},
    val backupNow: () -> Unit = {},
)

@Composable
fun rememberDataActions(viewModel: DataViewModel, snackbar: LatestSnackbar): DataActions {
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
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.setBackupFolder(uri)
    }
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            val text = when (event) {
                DataEvent.Exported -> resources.getString(R.string.data_exported)
                DataEvent.RestoreReady -> return@collect
                is DataEvent.Restored -> restoredMessage(resources, event.result)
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
            val tone = when (event) {
                is DataEvent.Failed, DataEvent.NeedsSignIn -> SnackbarTone.Error
                else -> SnackbarTone.Success
            }
            snackbar.show(text, tone)
        }
    }
    return remember(createLauncher, openLauncher, folderLauncher) {
        DataActions(
            export = { kind ->
                pendingExport = kind
                createLauncher.launch(kind.fileName)
            },
            import = { kind ->
                pendingImport = kind
                openLauncher.launch(kind.mimes)
            },
            chooseBackupFolder = { folderLauncher.launch(null) },
            setBackupFrequency = viewModel::setBackupFrequency,
            setBackupRetention = viewModel::setBackupRetention,
            backupNow = viewModel::backupNow,
        )
    }
}

internal fun LazyListScope.dataItems(
    actions: DataActions,
    job: DataJob?,
    autoBackup: AutoBackupUi = AutoBackupUi(),
    /** Anime on: show the MyAnimeList import and export. */
    anime: Boolean = true,
) {
    item(key = "job") { DataJobCard(job) }
    section(R.string.data_group_export)
    val exports = listOf(ExportKind.Everything) + ExportKind.entries.filter { it != ExportKind.Everything }
    exports.filter { it != ExportKind.Backup && (anime || it != ExportKind.Mal) }.forEach { kind ->
        item(key = "export-$kind") {
            DataRow(kind.title, kind.summary, Symbols.Download, job) { actions.export(kind) }
        }
    }
    section(R.string.data_group_import)
    ImportKind.entries.filter { it != ImportKind.Backup && (anime || it != ImportKind.Mal) }.forEach { kind ->
        item(key = "import-$kind") {
            DataRow(kind.title, kind.summary, Symbols.Upload, job) { actions.import(kind) }
        }
    }
    section(R.string.data_group_backup)
    item(key = "backup") {
        DataRow(R.string.data_backup, R.string.data_backup_summary, Symbols.Download, job) {
            actions.export(ExportKind.Backup)
        }
    }
    item(key = "restore") {
        DataRow(R.string.data_restore, R.string.data_restore_summary, Symbols.Upload, job) {
            actions.import(ImportKind.Backup)
        }
    }
    section(R.string.backup_auto)
    item(key = "auto-backup") {
        AutoBackupCard(
            ui = autoBackup,
            onFrequency = actions.setBackupFrequency,
            onRetention = actions.setBackupRetention,
            onChooseFolder = actions.chooseBackupFolder,
            onBackupNow = actions.backupNow,
        )
    }
}

private val ExportKind.summary: Int?
    get() = when (this) {
        ExportKind.Mal -> R.string.data_export_mal_summary
        ExportKind.Everything -> R.string.data_export_everything_summary
        else -> null
    }

private val ImportKind.summary: Int?
    get() = when (this) {
        ImportKind.Letterboxd -> R.string.data_import_letterboxd_summary
        ImportKind.Mal -> R.string.data_import_mal_summary
        ImportKind.Bingers -> R.string.data_import_bingers_summary
        ImportKind.Backup -> null
    }

@Composable
private fun DataRow(
    @StringRes title: Int,
    @StringRes summary: Int?,
    icon: ImageVector,
    job: DataJob?,
    onClick: () -> Unit,
) {
    val running = job?.title == title
    val enabled = job == null
    val fade by animateFloatAsState(if (enabled || running) 1f else DISABLED_ALPHA, label = "rowAlpha")
    ListItem(
        headlineContent = { Text(stringResource(title)) },
        supportingContent = when {
            running -> {
                { Text(stringResource(R.string.data_job_running), color = MaterialTheme.colorScheme.primary) }
            }
            summary != null -> {
                { Text(stringResource(summary)) }
            }
            else -> null
        },
        leadingContent = { Icon(icon, contentDescription = null) },
        trailingContent = if (running) {
            { LoadingIndicator(Modifier.size(32.dp)) }
        } else {
            null
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier
            .alpha(fade)
            .clip(MaterialTheme.shapes.large)
            .clickable(enabled = enabled, onClick = onClick),
    )
}

/** The running job: a morphing loading shape, the step it's on and a wavy bar that fills as batches go out. */
@Composable
private fun DataJobCard(job: DataJob?) {
    var shown by remember { mutableStateOf(job) }
    if (job != null) shown = job
    AnimatedVisibility(
        visible = job != null,
        enter = expandVertically(spring(dampingRatio = Spring.DampingRatioLowBouncy)) + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        val current = shown ?: return@AnimatedVisibility
        val fraction = current.progress.fraction
        val animated by animateFloatAsState(
            fraction ?: 0f,
            spring(stiffness = Spring.StiffnessLow),
            label = "jobProgress",
        )
        val colors = MaterialTheme.colorScheme
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        ) {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                LoadingIndicator(Modifier.size(56.dp), color = colors.onPrimaryContainer)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(current.title), style = MaterialTheme.typography.titleMedium)
                    Text(stageText(current.progress), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    WatchdProgress(
                        Modifier.fillMaxWidth(),
                        progress = if (fraction != null) ({ animated }) else null,
                        color = colors.onPrimaryContainer,
                        trackColor = colors.onPrimaryContainer.copy(alpha = TRACK_ALPHA),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.data_job_keeps_going),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onPrimaryContainer.copy(alpha = HINT_ALPHA),
                    )
                }
            }
        }
    }
}

@Composable
private fun stageText(p: TransferProgress): String {
    val counted = p.total > 0
    val step = (p.done + 1).coerceAtMost(p.total)
    return when (p.stage) {
        TransferStage.Starting -> stringResource(R.string.data_stage_starting)
        TransferStage.Reading -> stringResource(R.string.data_stage_reading)
        TransferStage.Refreshing -> if (counted) {
            stringResource(R.string.data_stage_refreshing_count, step, p.total)
        } else {
            stringResource(R.string.data_stage_refreshing)
        }
        TransferStage.Matching -> if (counted) {
            stringResource(R.string.data_stage_matching_count, step, p.total)
        } else {
            stringResource(R.string.data_stage_matching)
        }
        TransferStage.Sending -> if (counted) {
            stringResource(R.string.data_stage_sending_count, step, p.total)
        } else {
            stringResource(R.string.data_stage_sending)
        }
        TransferStage.Writing -> stringResource(R.string.data_stage_writing)
    }
}

private const val DISABLED_ALPHA = 0.38f
private const val TRACK_ALPHA = 0.2f
private const val HINT_ALPHA = 0.7f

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
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
    items(blocked, key = { "blocked-$it" }) { user ->
        ListItem(
            headlineContent = { Text(user) },
            trailingContent = {
                TextButton(shapes = ButtonDefaults.shapes(), onClick = {
                    onUnblock(user)
                }) { Text(stringResource(R.string.blocked_unblock)) }
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}
