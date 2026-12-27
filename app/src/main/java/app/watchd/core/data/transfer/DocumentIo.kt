package app.watchd.core.data.transfer

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.io.OutputStream
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads and writes files the user picked through the system file picker. */
class DocumentIo @Inject constructor(@ApplicationContext private val context: Context) {
    suspend fun write(uri: Uri, text: String) = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Can't open $uri")
        stream.bufferedWriter().use { it.write(text) }
    }

    /** Hands [block] the file's stream and closes it after. */
    suspend fun writeStream(uri: Uri, block: suspend (OutputStream) -> Unit) {
        val stream = withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt") }
            ?: throw IOException("Can't open $uri")
        stream.use { block(it) }
    }

    suspend fun read(uri: Uri): String = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("Can't open $uri")
        stream.bufferedReader().use { it.readText() }
    }

    suspend fun readBytes(uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("Can't open $uri")
        stream.use { it.readBytes() }
    }
}
