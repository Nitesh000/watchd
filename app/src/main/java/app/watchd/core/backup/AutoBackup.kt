package app.watchd.core.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import app.watchd.core.data.backup.BackupRepository
import app.watchd.core.data.settings.SettingsRepository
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
 * Writes a full backup into the folder the user picked: your lists, settings, Trakt history,
 * ratings and watchlist, and AniList lists (Settings › Data › Restore reads it). Keeps the newest
 * [KEEP] and deletes older ones. Files from older versions are left alone; Restore reads those too.
 */
@Singleton
class AutoBackup @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val backup: BackupRepository,
    private val clock: Clock,
) {
    /** Returns how many files were written. Throws when there is no folder or it can't be written. */
    suspend fun run(): Int {
        val folder = settings.settings.first().backupFolder ?: throw IOException("No backup folder chosen")
        val tree = Uri.parse(folder)
        val stamp = STAMP.format(clock.instant().atZone(ZoneId.systemDefault()))
        write(tree, "$BACKUP_PREFIX$stamp.json", backup.export())
        prune(tree, BACKUP_PREFIX)
        settings.setLastBackupAt(clock.millis())
        return 1
    }

    /**
     * Writes under a temporary name and renames once the whole file is down, so a backup cut off
     * half way (full storage, the app killed) never looks like a good one.
     */
    private suspend fun write(tree: Uri, name: String, text: String) = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val partial = DocumentsContract.createDocument(resolver, parent, MIME, "$name$PARTIAL")
            ?: throw IOException("Can't create $name")
        try {
            val stream = resolver.openOutputStream(partial, "wt") ?: throw IOException("Can't open $name")
            stream.bufferedWriter().use { it.write(text) }
            DocumentsContract.renameDocument(resolver, partial, name) ?: throw IOException("Can't finish $name")
        } catch (e: IOException) {
            runCatching { DocumentsContract.deleteDocument(resolver, partial) }
            throw e
        }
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
                if (name.startsWith(prefix) && !name.endsWith(PARTIAL)) files += cursor.getString(0) to name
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
        private const val BACKUP_PREFIX = "watchd-backup-"
        private const val PARTIAL = ".part"
        private val STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm")

        /** "Download/Watchd" from a tree URI such as primary:Download/Watchd. */
        fun folderLabel(uri: String): String = runCatching {
            DocumentsContract.getTreeDocumentId(Uri.parse(uri)).substringAfter(':').ifEmpty { "/" }
        }.getOrDefault(uri)
    }
}
