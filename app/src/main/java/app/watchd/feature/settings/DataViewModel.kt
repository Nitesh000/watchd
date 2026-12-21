package app.watchd.feature.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.R
import app.watchd.core.backup.BackupScheduler
import app.watchd.core.data.auth.TraktAuthStore
import app.watchd.core.data.comments.BlockedUsersStore
import app.watchd.core.data.settings.BackupFrequency
import app.watchd.core.data.settings.SettingsBackup
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.data.transfer.Bingers
import app.watchd.core.data.transfer.DocumentIo
import app.watchd.core.data.transfer.ImportResult
import app.watchd.core.data.transfer.Letterboxd
import app.watchd.core.data.transfer.MalXml
import app.watchd.core.data.transfer.OnTransferProgress
import app.watchd.core.data.transfer.TransferProgress
import app.watchd.core.data.transfer.TransferRepository
import app.watchd.core.data.transfer.TransferStage
import app.watchd.core.sync.SyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ExportKind(val mime: String, val fileName: String, @StringRes val title: Int) {
    Letterboxd("text/csv", "watchd-letterboxd.csv", R.string.data_export_letterboxd),
    Mal("text/xml", "watchd-anime-mal.xml", R.string.data_export_mal),
    Trakt("application/json", "watchd-trakt.json", R.string.data_export_trakt),
    Settings("application/json", "watchd-settings.json", R.string.data_backup),
}

enum class ImportKind(val mimes: Array<String>, @StringRes val title: Int) {
    Letterboxd(
        arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/octet-stream"),
        R.string.data_import_letterboxd,
    ),
    Mal(arrayOf("text/xml", "application/xml", "application/octet-stream"), R.string.data_import_mal),
    Bingers(
        arrayOf("application/zip", "application/x-zip-compressed", "text/csv", "application/octet-stream"),
        R.string.data_import_bingers,
    ),
    Settings(arrayOf("application/json", "application/octet-stream"), R.string.data_restore),
}

data class AutoBackupUi(
    val frequency: BackupFrequency = BackupFrequency.Off,
    val folder: String? = null,
    val lastBackupAt: Long? = null,
)

sealed interface DataEvent {
    data object Exported : DataEvent
    data object Restored : DataEvent
    data object NeedsSignIn : DataEvent
    data class Imported(val result: ImportResult) : DataEvent
    data class Failed(val message: String?) : DataEvent
}

private const val STOP_TIMEOUT_MS = 5_000L

@HiltViewModel
class DataViewModel @Inject constructor(
    private val transfer: TransferRepository,
    private val backup: SettingsBackup,
    private val documents: DocumentIo,
    private val blockedUsers: BlockedUsersStore,
    private val auth: TraktAuthStore,
    private val sync: SyncScheduler,
    private val jobs: DataJobs,
    private val settings: SettingsRepository,
    private val backupScheduler: BackupScheduler,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    val autoBackup: StateFlow<AutoBackupUi> = settings.settings
        .map { AutoBackupUi(it.backupFrequency, it.backupFolder, it.lastBackupAt) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AutoBackupUi())

    fun setBackupFrequency(value: BackupFrequency) = viewModelScope.launch { settings.setBackupFrequency(value) }

    /** Keeps access to the picked folder across restarts, then backs up once so it's known to work. */
    fun setBackupFolder(uri: Uri) = viewModelScope.launch {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
        settings.setBackupFolder(uri.toString())
        if (settings.settings.first().backupFrequency == BackupFrequency.Off) {
            settings.setBackupFrequency(BackupFrequency.Daily)
        }
        backupScheduler.backupNow()
    }

    fun backupNow() = backupScheduler.backupNow()

    val job: StateFlow<DataJob?> = jobs.job

    val eventFlow: Flow<DataEvent> = jobs.events

    val blocked: StateFlow<List<String>> = blockedUsers.blocked.map { it.sorted() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    fun export(kind: ExportKind, uri: Uri) = run(kind.title, needsTrakt = kind != ExportKind.Settings) { progress ->
        val text = when (kind) {
            ExportKind.Letterboxd -> transfer.letterboxdCsv(onProgress = progress)
            ExportKind.Mal -> transfer.malXml(progress)
            ExportKind.Trakt -> transfer.traktJson(progress)
            ExportKind.Settings -> backup.export()
        }
        progress(TransferProgress(TransferStage.Writing))
        documents.write(uri, text)
        DataEvent.Exported
    }

    fun import(kind: ImportKind, uri: Uri) = run(kind.title, needsTrakt = kind != ImportKind.Settings) { progress ->
        progress(TransferProgress(TransferStage.Reading))
        if (kind == ImportKind.Bingers) {
            val export = Bingers.read(documents.readBytes(uri))
            require(!export.isEmpty) { "Not a Bingers export" }
            return@run DataEvent.Imported(transfer.importBingers(export, progress))
        }
        val text = documents.read(uri)
        when (kind) {
            ImportKind.Letterboxd -> DataEvent.Imported(transfer.importLetterboxd(Letterboxd.read(text), progress))
            ImportKind.Mal -> DataEvent.Imported(transfer.importMal(MalXml.read(text), progress))
            ImportKind.Bingers -> error("handled above")
            ImportKind.Settings -> {
                backup.restore(text)
                DataEvent.Restored
            }
        }
    }

    fun unblock(username: String) {
        viewModelScope.launch { blockedUsers.unblock(username) }
    }

    fun syncNow() = sync.syncNow()

    private fun run(@StringRes title: Int, needsTrakt: Boolean, block: suspend (OnTransferProgress) -> DataEvent) {
        if (needsTrakt && auth.session.value == null) {
            jobs.send(DataEvent.NeedsSignIn)
            return
        }
        jobs.start(title, block)
    }
}
