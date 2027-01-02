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
private const val TABLET_CRASH_LOG_FILE = "tablet-crash-log.txt"
private const val TABLET_AUTO_LOG_FILE = "tablet-auto-log.txt"
private const val CRASH_LOG_MAX_CHARS = 16_000
private const val TABLET_LOG_MAX_CHARS = 24_000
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

    /** Reads this device's own crash log. */
    fun read(context: Context): String = readFile(context, CRASH_LOG_FILE)

    /** Reads the latest crash log synced from the passenger tablet. */
    fun readTablet(context: Context): String = readFile(context, TABLET_CRASH_LOG_FILE)

    /** Reads the latest background activity log synced from the passenger tablet. */
    fun readTabletAutoLog(context: Context): String = readFile(context, TABLET_AUTO_LOG_FILE)

    /** Stores a crash log synced from the tablet. A shorter Bluetooth copy never replaces a longer copy. */
    fun saveTabletLog(context: Context, text: String, complete: Boolean) {
        saveSyncedTabletLog(context, TABLET_CRASH_LOG_FILE, text, complete, "crash log")
    }

    /** Stores the tablet activity log. A shorter Bluetooth copy never replaces a longer copy. */
    fun saveTabletAutoLog(context: Context, text: String, complete: Boolean) {
        saveSyncedTabletLog(context, TABLET_AUTO_LOG_FILE, text, complete, "activity log")
    }

    private fun saveSyncedTabletLog(context: Context, fileName: String, text: String, complete: Boolean, label: String) {
        try {
            val appContext = context.applicationContext
            val updated = pickTabletLogUpdate(readFile(appContext, fileName), text, complete) ?: return
            File(appContext.filesDir, fileName).writeText(updated)
        } catch (error: Exception) {
            Log.w(TAG, "Couldn't save the tablet $label", error)
        }
    }

    private fun readFile(context: Context, name: String): String = try {
        val file = File(context.applicationContext.filesDir, name)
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
                AutoLog.flush()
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

/**
 * Returns the tablet log text to store, or null when the incoming copy adds nothing.
 * A full sync replaces the saved log. A shortened Bluetooth copy is added as a new
 * entry when its text is not saved yet, and is ignored when it is already there.
 */
internal fun pickTabletLogUpdate(
    existing: String,
    incoming: String,
    complete: Boolean,
    maxChars: Int = TABLET_LOG_MAX_CHARS,
): String? {
    val trimmed = incoming.trim().take(maxChars)
    if (trimmed.isEmpty()) return null
    val saved = existing.trim()
    if (complete) return trimmed.takeIf { it != saved }
    if (saved.contains(trimmed)) return null
    if (saved.isEmpty()) return trimmed
    return (saved + "\n" + trimmed).takeLast(maxChars)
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
