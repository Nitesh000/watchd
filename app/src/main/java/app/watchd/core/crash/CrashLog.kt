package app.watchd.core.crash

import android.content.Context
import android.os.Build
import app.watchd.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.Instant

/**
 * Keeps the last crash on this phone, so the app can offer to share it the next time it opens.
 * Nothing leaves the phone unless you choose Share; the report holds the app and Android versions,
 * the device model and the error, never your lists, accounts or history.
 */
object CrashLog {
    private const val FILE = "crash/last-crash.txt"
    private const val MAX_CHARS = 60_000

    fun install(context: Context) {
        val file = File(context.filesDir, FILE)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            // Never let writing the report get in the way of the crash itself.
            runCatching { write(file, thread.name, error) }
            previous?.uncaughtException(thread, error)
        }
    }

    /** The last crash's report, or null when there isn't one. */
    fun last(context: Context): String? = File(context.filesDir, FILE).takeIf { it.isFile }?.let { file ->
        runCatching { file.readText() }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    fun clear(context: Context) {
        File(context.filesDir, FILE).delete()
    }

    internal fun report(threadName: String, error: Throwable, at: Instant = Instant.now()): String = buildString {
        appendLine("Watchd ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine(
            "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}",
        )
        appendLine("Crashed at $at on thread $threadName")
        appendLine()
        val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
        append(trace.take(MAX_CHARS))
    }

    private fun write(file: File, threadName: String, error: Throwable) {
        file.parentFile?.mkdirs()
        file.writeText(report(threadName, error))
    }
}
