package app.watchd.feature.settings

import androidx.annotation.StringRes
import app.watchd.core.data.transfer.OnTransferProgress
import app.watchd.core.data.transfer.TransferProgress
import app.watchd.core.data.transfer.TransferStage
import app.watchd.core.di.ApplicationScope
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** The import or export that is running: which row started it and how far it has got. */
data class DataJob(@StringRes val title: Int, val progress: TransferProgress)

/**
 * Runs imports and exports in the app scope, so leaving Settings doesn't cancel one halfway
 * through. One job at a time; the result comes back on [events].
 */
@Singleton
class DataJobs @Inject constructor(@ApplicationScope private val scope: CoroutineScope) {
    private val _job = MutableStateFlow<DataJob?>(null)
    val job: StateFlow<DataJob?> = _job.asStateFlow()

    private val channel = Channel<DataEvent>(Channel.BUFFERED)
    val events: Flow<DataEvent> = channel.receiveAsFlow()

    fun send(event: DataEvent) {
        channel.trySend(event)
    }

    fun start(@StringRes title: Int, block: suspend (OnTransferProgress) -> DataEvent) {
        if (_job.value != null) return
        _job.value = DataJob(title, TransferProgress(TransferStage.Starting))
        val report: OnTransferProgress = { p -> _job.value = _job.value?.copy(progress = p) }
        scope.launch {
            val event = try {
                block(report)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                DataEvent.Failed(e.message)
            } finally {
                _job.value = null
            }
            channel.send(event)
        }
    }
}
