package com.ridecompanion.app

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

internal const val AUTO_LOG_MAX_CHARS = 24_000
private const val AUTO_LOG_FILE = "auto-log.txt"
private const val AUTO_LOG_TAG = "RideCompanionAutoLog"
private const val AUTO_LOG_TRIM_AT_BYTES = 128_000
private const val AUTO_LOG_MAX_PENDING_LINES = 512
private const val AUTO_LOG_MAX_MESSAGE_CHARS = 240
private const val AUTO_LOG_IDLE_FLUSH_MS = 1_000L
private const val AUTO_LOG_BATCH_FLUSH_CHARS = 4_000

private val autoLogClock: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
    SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)
}

/** Returns the newest part of a log, starting on a full line when the text was shortened. */
internal fun latestAutoLogText(text: String, maxChars: Int = AUTO_LOG_MAX_CHARS): String {
    if (text.length <= maxChars) return text
    val kept = text.takeLast(maxChars)
    val start = kept.indexOf('\n')
    return if (start >= 0 && start + 1 < kept.length) kept.substring(start + 1) else kept
}

/** One line of the tablet activity log: local time, source, and message. */
internal fun formatAutoLogLine(atMs: Long, source: String, message: String): String =
    "${autoLogClock.get()!!.format(Date(atMs))} $source: $message"

/**
 * Collapses a run of identical consecutive lines into one line plus a repeat
 * summary, so a fast repeating event cannot push the rest of the log out.
 */
internal class AutoLogRuns {
    private var source: String? = null
    private var message: String? = null
    private var repeats = 0
    private var lastMs = 0L

    /** Adds one entry and returns the text to append; empty while a repeat run continues. */
    fun add(atMs: Long, source: String, message: String): String {
        if (source == this.source && message == this.message) {
            repeats++
            lastMs = atMs
            return ""
        }
        val summary = summary()
        this.source = source
        this.message = message
        repeats = 0
        lastMs = atMs
        return summary + formatAutoLogLine(atMs, source, message) + "\n"
    }

    /** Ends the open run when the log goes quiet and returns its repeat summary. */
    fun endRun(): String = summary().also {
        source = null
        message = null
        repeats = 0
    }

    private fun summary(): String {
        if (repeats <= 0 || source == null) return ""
        val lastClock = autoLogClock.get()!!.format(Date(lastMs)).substring(6)
        return formatAutoLogLine(lastMs, source!!, "(line above repeated $repeats more times; last at $lastClock)") + "\n"
    }
}

/**
 * Rolling record of the tablet's background work: link changes, bridge traffic,
 * music updates, artwork loads and failures. The tablet syncs it to the phone,
 * where "Share crash log" includes it. Lines are written on one worker thread
 * so callers never wait for the disk.
 */
internal object AutoLog {
    private data class Entry(val atMs: Long, val source: String, val message: String)

    private val writeLock = Any()
    @Volatile private var appContext: Context? = null
    @Volatile private var queue: ArrayBlockingQueue<Entry>? = null
    @Volatile private var worker: Thread? = null
    private val droppedLines = AtomicInteger()
    private val throttleLock = Any()
    private val throttleLastAtMs = mutableMapOf<String, Long>()

    /** Starts the writer once per process. Safe to call from every entry point. */
    fun install(context: Context) {
        if (appContext != null) return
        synchronized(writeLock) {
            if (appContext != null) return
            appContext = context.applicationContext
            queue = ArrayBlockingQueue(AUTO_LOG_MAX_PENDING_LINES)
            worker = Thread(::runWorker, "RideCompanionAutoLog").apply {
                isDaemon = true
                priority = Thread.MIN_PRIORITY
                start()
            }
        }
    }

    /** Adds one background event. Never blocks the caller and never throws. */
    fun log(source: String, message: String) {
        val pending = queue ?: return
        val clean = message.replace('\n', ' ').take(AUTO_LOG_MAX_MESSAGE_CHARS)
        if (!pending.offer(Entry(System.currentTimeMillis(), source, clean))) droppedLines.incrementAndGet()
    }

    /** Adds a line at most once per interval for a repeated condition key. */
    fun logThrottled(key: String, source: String, message: String, minIntervalMs: Long = 5_000L) {
        val now = System.currentTimeMillis()
        val allowed = synchronized(throttleLock) {
            val last = throttleLastAtMs[key]
            if (last == null || now < last || now - last >= minIntervalMs) {
                if (throttleLastAtMs.size > 128) throttleLastAtMs.clear()
                throttleLastAtMs[key] = now
                true
            } else false
        }
        if (allowed) log(source, message)
    }

    /** Returns the newest log text for the phone sync. */
    fun snapshot(): String {
        val context = appContext ?: return ""
        return try {
            synchronized(writeLock) {
                val file = File(context.filesDir, AUTO_LOG_FILE)
                if (file.isFile) latestAutoLogText(file.readText()) else ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    /** Writes queued lines now, before a crash entry is saved. */
    fun flush() {
        val context = appContext ?: return
        if (Thread.currentThread() === worker) return
        val pending = queue ?: return
        val drained = ArrayList<Entry>()
        pending.drainTo(drained)
        if (drained.isEmpty()) return
        val text = buildString {
            drained.forEach { append(formatAutoLogLine(it.atMs, it.source, it.message)).append('\n') }
        }
        appendText(context, text)
    }

    /** Short one-line description of a bridge payload for the log. */
    fun payloadSummary(data: JSONObject): String {
        val kind = data.optString("kind").ifBlank { data.optString("type") }.ifBlank { "?" }
        return buildString {
            append(kind)
            when (kind) {
                "player" -> {
                    append(" connected=").append(data.optBoolean("connected"))
                    if (data.has("available")) append(" available=").append(data.optBoolean("available"))
                    if (data.has("revision")) append(" track=").append(data.optLong("track")).append(" rev=").append(data.optLong("revision"))
                    if (data.optBoolean("statusOnly")) append(" statusOnly")
                    val message = data.optString("message")
                    if (message.isNotBlank()) append(" msg=\"").append(message.take(90)).append('"')
                }
                "error" -> append(" \"").append(data.optString("message").take(120)).append('"')
                "playerArtwork" -> append(" track=").append(data.optLong("track"))
                    .append(" chars=").append(data.optString("artwork").length)
                "karaoke" -> append(" track=").append(data.optLong("track"))
                    .append(" available=").append(data.optBoolean("available"))
                    .append(" line=").append(data.optInt("lineIndex"))
                    .append(" lines=").append(data.optJSONArray("lines")?.length() ?: 0)
                "karaokeClock" -> append(" track=").append(data.optLong("track"))
                    .append(" line=").append(data.optInt("lineIndex"))
                    .append(" playing=").append(data.optBoolean("isPlaying"))
                "transferRecoveryNeeded" -> append(" kind=").append(data.optString("transferKind"))
                "fragment" -> append(" kind=").append(data.optString("transferKind"))
                    .append(' ').append(data.optInt("part", -1) + 1).append('/').append(data.optInt("parts", -1))
                "driverCommand", "command" -> {
                    append(" action=").append(data.optString("action"))
                    if (data.has("commandId")) append(" id=").append(data.optString("commandId").take(8))
                }
                else -> {
                    val type = data.optString("type")
                    if (type.isNotBlank() && type != kind) append(" type=").append(type)
                }
            }
            append(" gen=").append(data.optLong("bleGeneration", -1L))
        }
    }

    private fun runWorker() {
        val pending = queue ?: return
        val runs = AutoLogRuns()
        while (true) {
            val first = try {
                pending.poll(AUTO_LOG_IDLE_FLUSH_MS, TimeUnit.MILLISECONDS)
            } catch (_: InterruptedException) {
                continue
            }
            val context = appContext ?: continue
            if (first == null) {
                val tail = runs.endRun()
                if (tail.isNotEmpty()) appendText(context, tail)
                continue
            }
            val out = StringBuilder()
            val missed = droppedLines.getAndSet(0)
            if (missed > 0) {
                out.append(formatAutoLogLine(System.currentTimeMillis(), "log", "$missed lines skipped because the log was busy")).append('\n')
            }
            var entry: Entry? = first
            while (entry != null) {
                out.append(runs.add(entry.atMs, entry.source, entry.message))
                if (out.length >= AUTO_LOG_BATCH_FLUSH_CHARS) {
                    appendText(context, out.toString())
                    out.setLength(0)
                }
                entry = pending.poll()
            }
            if (out.isNotEmpty()) appendText(context, out.toString())
        }
    }

    private fun appendText(context: Context, text: String) {
        if (text.isEmpty()) return
        synchronized(writeLock) {
            try {
                val file = File(context.filesDir, AUTO_LOG_FILE)
                FileOutputStream(file, true).use { it.write(text.toByteArray(Charsets.UTF_8)) }
                if (file.length() > AUTO_LOG_TRIM_AT_BYTES) {
                    file.writeText(latestAutoLogText(file.readText(), AUTO_LOG_MAX_CHARS))
                }
            } catch (error: Exception) {
                Log.w(AUTO_LOG_TAG, "Couldn't write the tablet activity log", error)
            }
        }
    }
}
