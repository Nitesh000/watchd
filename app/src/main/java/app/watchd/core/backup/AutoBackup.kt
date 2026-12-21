package app.watchd.core.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import app.watchd.core.data.auth.TraktAuthStore
import app.watchd.core.data.settings.SettingsBackup
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.data.transfer.TransferRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.Clock
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Writes a backup into the folder the user picked: the settings, and the Trakt history, ratings and
 * watchlist when signed in. Keeps the newest [KEEP] of each kind and deletes older ones.
 */
@Singleton
class AutoBackup @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val settingsBackup: SettingsBackup,
    private val transfer: TransferRepository,
    private val auth: TraktAuthStore,
    private val clock: Clock,
) {
    /** Returns how many files were written. Throws when there is no folder or it can't be written. */
    suspend fun run(): Int {
        val folder = settings.settings.first().backupFolder ?: throw IOException("No backup folder chosen")
        val tree = Uri.parse(folder)
        val stamp = STAMP.format(clock.instant().atZone(ZoneId.systemDefault()))
        var written = 0
        write(tree, "$SETTINGS_PREFIX$stamp.json", settingsBackup.export())
        written++
        if (auth.session.value != null) {
            write(tree, "$TRAKT_PREFIX$stamp.json", transfer.traktJson())
            written++
        }
        prune(tree, SETTINGS_PREFIX)
        prune(tree, TRAKT_PREFIX)
        settings.setLastBackupAt(clock.millis())
        return written
    }

    private suspend fun write(tree: Uri, name: String, text: String) = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val file = DocumentsContract.createDocument(resolver, parent, MIME, name)
            ?: throw IOException("Can't create $name")
        val stream = resolver.openOutputStream(file, "wt") ?: throw IOException("Can't open $name")
        stream.bufferedWriter().use { it.write(text) }
    }

    /** Timestamped names sort in time order, so everything after the newest [KEEP] goes. */
    private suspend fun prune(tree: Uri, prefix: String) = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(
            tree,
            DocumentsContract.getTreeDocumentId(tree),
        )
        val files = mutableListOf<Pair<String, String>>()
        resolver.query(
            children,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(1) ?: continue
                if (name.startsWith(prefix)) files += cursor.getString(0) to name
            }
        }
        files.sortedByDescending { it.second }.drop(KEEP).forEach { (id, _) ->
            runCatching {
                DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(tree, id))
            }
        }
    }

    companion object {
        const val KEEP = 5
        private const val MIME = "application/json"
        private const val SETTINGS_PREFIX = "watchd-settings-"
        private const val TRAKT_PREFIX = "watchd-trakt-"
        private val STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm")

        /** "Download/Watchd" from a tree URI such as primary:Download/Watchd. */
        fun folderLabel(uri: String): String = runCatching {
            DocumentsContract.getTreeDocumentId(Uri.parse(uri)).substringAfter(':').ifEmpty { "/" }
        }.getOrDefault(uri)
    }
}
