package app.watchd.core.data.transfer

/** What an import or export is doing right now. */
enum class TransferStage { Starting, Reading, Refreshing, Matching, Sending, Writing }

/** One step of a running transfer. [total] is 0 when the step can't be counted. */
data class TransferProgress(val stage: TransferStage, val done: Int = 0, val total: Int = 0) {
    val fraction: Float? get() = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else null
}

typealias OnTransferProgress = (TransferProgress) -> Unit
