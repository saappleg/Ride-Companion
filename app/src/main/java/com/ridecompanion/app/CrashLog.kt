package com.ridecompanion.app

import android.content.Context
import android.os.Process
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

private const val CRASH_LOG_FILE = "crash-log.txt"
private const val CRASH_LOG_MAX_CHARS = 16_000
private const val CRASH_LOG_MAX_ENTRY_CHARS = 6_000

/**
 * Keeps a small on-device record of the latest app failures so the driver can
 * share the details after the app closes by itself. The log stays on this phone
 * until the driver shares it.
 */
internal object CrashLog {
    private const val TAG = "RideCompanionCrashLog"

    @Volatile private var installed = false

    /** Records uncaught exceptions for the whole process, then lets Android handle them as before. */
    fun install(context: Context) {
        if (installed) return
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        if (previous is CrashHandler) {
            installed = true
            return
        }
        Thread.setDefaultUncaughtExceptionHandler(CrashHandler(appContext, previous))
        installed = true
    }

    /** Records a caught failure that must not close the app but should still be visible later. */
    fun record(context: Context, message: String, error: Throwable? = null) {
        try {
            appendCrashEntry(context.applicationContext, formatCrashEntry(message, error))
        } catch (writeError: Exception) {
            Log.w(TAG, "Couldn't write the crash log", writeError)
        }
    }

    fun read(context: Context): String = try {
        val file = File(context.applicationContext.filesDir, CRASH_LOG_FILE)
        if (file.isFile) file.readText() else ""
    } catch (_: Exception) {
        ""
    }

    private class CrashHandler(
        private val context: Context,
        private val previous: Thread.UncaughtExceptionHandler?,
    ) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(thread: Thread, error: Throwable) {
            try {
                appendCrashEntry(context, formatCrashEntry("Uncaught exception on thread ${thread.name}", error))
            } catch (writeError: Exception) {
                Log.w(TAG, "Couldn't write the crash log", writeError)
            }
            if (previous != null) {
                previous.uncaughtException(thread, error)
            } else {
                Process.killProcess(Process.myPid())
                exitProcess(10)
            }
        }
    }
}

private fun formatCrashEntry(message: String, error: Throwable?): String {
    val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
    val details = error?.stackTraceToString()?.take(CRASH_LOG_MAX_ENTRY_CHARS).orEmpty()
    return buildString {
        append("\n--- ").append(timestamp).append(" ---\n")
        append(message).append('\n')
        if (details.isNotBlank()) append(details).append('\n')
    }
}

private fun appendCrashEntry(context: Context, entry: String) {
    val file = File(context.filesDir, CRASH_LOG_FILE)
    val existing = if (file.isFile) runCatching { file.readText() }.getOrDefault("") else ""
    val combined = existing + entry
    file.writeText(if (combined.length > CRASH_LOG_MAX_CHARS) combined.takeLast(CRASH_LOG_MAX_CHARS) else combined)
}
