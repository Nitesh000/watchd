package app.watchd.core.data.wallpaper

import android.app.WallpaperManager
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import coil3.SingletonImageLoader
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Size
import coil3.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class WallpaperTarget { Home, Lock, Both }

/** Full-resolution TMDB backdrops and posters and AniList banners, saved or set as wallpaper. */
@Singleton
class WallpaperRepository @Inject constructor(@ApplicationContext private val context: Context) {

    suspend fun setWallpaper(url: String, target: WallpaperTarget) {
        val bitmap = load(url)
        val flags = when (target) {
            WallpaperTarget.Home -> WallpaperManager.FLAG_SYSTEM
            WallpaperTarget.Lock -> WallpaperManager.FLAG_LOCK
            WallpaperTarget.Both -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
        }
        withContext(Dispatchers.IO) {
            WallpaperManager.getInstance(context).setBitmap(bitmap, null, true, flags)
        }
    }

    /** Saves to Pictures/Watchd. On Android 9 and lower the caller must hold WRITE_EXTERNAL_STORAGE. */
    suspend fun saveToGallery(url: String, name: String) = saveBitmapToGallery(load(url), name)

    /** Saves [bitmap] to Pictures/Watchd as a JPEG. */
    suspend fun saveBitmapToGallery(bitmap: Bitmap, name: String) {
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName(name))
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Watchd")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("Couldn't create the image file")
            resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
                ?: throw IOException("Couldn't write the image file")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            }
        }
    }

    private suspend fun load(url: String): Bitmap {
        val request = ImageRequest.Builder(context).data(url).size(Size.ORIGINAL).allowHardware(false).build()
        return when (val result = SingletonImageLoader.get(context).execute(request)) {
            is SuccessResult -> result.image.toBitmap()
            is ErrorResult -> throw IOException(result.throwable.message, result.throwable)
        }
    }

    private fun fileName(name: String): String {
        val safe = name.replace(Regex("[^\\p{L}\\p{N} ._-]"), "").trim().ifEmpty { "watchd" }
        return "$safe-${System.currentTimeMillis()}.jpg"
    }

    private companion object {
        const val JPEG_QUALITY = 95
    }
}
