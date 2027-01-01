package app.watchd.core.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import app.watchd.core.data.backup.BackupRepository
import app.watchd.core.data.settings.BackupRetention
import app.watchd.core.data.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Writes a full backup into the folder the user picked: your lists, settings, Trakt history,
 * ratings and watchlist, and AniList lists (Settings › Data › Restore reads it). Then deletes the
 * automatic backups that [BackupRetention] no longer keeps. Files with other names are left alone.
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
        val current = settings.settings.first()
        val folder = current.backupFolder ?: throw IOException("No backup folder chosen")
        val tree = Uri.parse(folder)
        val stamp = STAMP.format(clock.instant().atZone(ZoneId.systemDefault()))
        write(tree, "$BACKUP_PREFIX$stamp.json", backup.export())
        prune(tree, current.backupRetention)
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

    private suspend fun prune(tree: Uri, retention: BackupRetention) = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(
            tree,
            DocumentsContract.getTreeDocumentId(tree),
        )
        val files = mutableMapOf<String, String>()
        resolver.query(
            children,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(1)
                val id = cursor.getString(0)
                if (name != null && id != null) files[name] = id
            }
        }
        expiredBackups(files.keys, retention, clock.instant(), ZoneId.systemDefault()).forEach { name ->
            runCatching {
                val id = files.getValue(name)
                DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(tree, id))
            }
        }
    }

    companion object {
        private const val MIME = "application/json"
        internal const val BACKUP_PREFIX = "watchd-backup-"
        internal const val PARTIAL = ".part"
        internal val STAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm")

        /** "Download/Watchd" from a tree URI such as primary:Download/Watchd. */
        fun folderLabel(uri: String): String = runCatching {
            DocumentsContract.getTreeDocumentId(Uri.parse(uri)).substringAfter(':').ifEmpty { "/" }
        }.getOrDefault(uri)
    }
}

/**
 * The automatic backups in [names] that [retention] no longer keeps, oldest first. Only finished
 * files named like ours count (partial writes and anything else in the folder are never touched),
 * and the newest is always kept.
 */
internal fun expiredBackups(
    names: Collection<String>,
    retention: BackupRetention,
    now: Instant,
    zone: ZoneId,
): List<String> {
    val backups = names.mapNotNull { name ->
        if (!name.startsWith(AutoBackup.BACKUP_PREFIX) || name.endsWith(AutoBackup.PARTIAL)) return@mapNotNull null
        val stamp = name.removePrefix(AutoBackup.BACKUP_PREFIX).substringBefore('.')
        val at = runCatching { LocalDateTime.parse(stamp, AutoBackup.STAMP).atZone(zone).toInstant() }.getOrNull()
        at?.let { name to it }
    }.sortedByDescending { it.second }
    val older = backups.drop(1)
    val expired = when {
        retention.keepCount != null -> older.drop(retention.keepCount - 1)
        retention.keepDays != null -> older.filter { it.second < now.minus(Duration.ofDays(retention.keepDays)) }
        else -> emptyList()
    }
    return expired.map { it.first }.reversed()
}
