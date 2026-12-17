package app.watchd.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.auth.TraktAuthStore
import app.watchd.core.data.comments.BlockedUsersStore
import app.watchd.core.data.settings.SettingsBackup
import app.watchd.core.data.transfer.Bingers
import app.watchd.core.data.transfer.DocumentIo
import app.watchd.core.data.transfer.ImportResult
import app.watchd.core.data.transfer.Letterboxd
import app.watchd.core.data.transfer.MalXml
import app.watchd.core.data.transfer.TransferRepository
import app.watchd.core.sync.SyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ExportKind(val mime: String, val fileName: String) {
    Letterboxd("text/csv", "watchd-letterboxd.csv"),
    Mal("text/xml", "watchd-anime-mal.xml"),
    Trakt("application/json", "watchd-trakt.json"),
    Settings("application/json", "watchd-settings.json"),
}

enum class ImportKind(val mimes: Array<String>) {
    Letterboxd(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/octet-stream")),
    Mal(arrayOf("text/xml", "application/xml", "application/octet-stream")),
    Bingers(arrayOf("application/zip", "application/x-zip-compressed", "text/csv", "application/octet-stream")),
    Settings(arrayOf("application/json", "application/octet-stream")),
}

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
) : ViewModel() {
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val events = Channel<DataEvent>(Channel.BUFFERED)
    val eventFlow: Flow<DataEvent> = events.receiveAsFlow()

    val blocked: StateFlow<List<String>> = blockedUsers.blocked.map { it.sorted() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    fun export(kind: ExportKind, uri: Uri) = run(needsTrakt = kind != ExportKind.Settings) {
        val text = when (kind) {
            ExportKind.Letterboxd -> transfer.letterboxdCsv()
            ExportKind.Mal -> transfer.malXml()
            ExportKind.Trakt -> transfer.traktJson()
            ExportKind.Settings -> backup.export()
        }
        documents.write(uri, text)
        DataEvent.Exported
    }

    fun import(kind: ImportKind, uri: Uri) = run(needsTrakt = kind != ImportKind.Settings) {
        if (kind == ImportKind.Bingers) {
            val export = Bingers.read(documents.readBytes(uri))
            require(!export.isEmpty) { "Not a Bingers export" }
            return@run DataEvent.Imported(transfer.importBingers(export))
        }
        val text = documents.read(uri)
        when (kind) {
            ImportKind.Letterboxd -> DataEvent.Imported(transfer.importLetterboxd(Letterboxd.read(text)))
            ImportKind.Mal -> DataEvent.Imported(transfer.importMal(MalXml.read(text)))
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

    private fun run(needsTrakt: Boolean, block: suspend () -> DataEvent) {
        if (needsTrakt && auth.session.value == null) {
            events.trySend(DataEvent.NeedsSignIn)
            return
        }
        _busy.value = true
        viewModelScope.launch {
            val event = try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                DataEvent.Failed(e.message)
            }
            _busy.value = false
            events.send(event)
        }
    }
}
