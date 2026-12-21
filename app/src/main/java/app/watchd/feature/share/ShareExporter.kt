package app.watchd.feature.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Writes a share card to the cache and hands it to the system share sheet. */
internal object ShareExporter {
    suspend fun writePng(context: Context, bitmap: Bitmap): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "watchd-${System.currentTimeMillis()}.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /** The image plus a caption with the title's link, so anyone can open it in Watchd or get the app. */
    fun shareIntent(uri: Uri, chooserTitle: String, caption: String? = null): Intent {
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        caption?.let { send.putExtra(Intent.EXTRA_TEXT, it) }
        return Intent.createChooser(send, chooserTitle)
    }

    /** Just the link, for the "Share link" button. */
    fun linkIntent(caption: String, chooserTitle: String): Intent = Intent.createChooser(
        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, caption),
        chooserTitle,
    )

    private const val PNG_QUALITY = 100
}
