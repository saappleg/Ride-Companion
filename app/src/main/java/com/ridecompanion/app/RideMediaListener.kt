package com.ridecompanion.app

import android.app.Notification
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Icon
import android.media.session.MediaSession
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

class RideMediaListener : NotificationListenerService() {
    private val artworkHandler = Handler(Looper.getMainLooper())
    private val artworkExecutor = ThreadPoolExecutor(
        1, 1, 0L, TimeUnit.MILLISECONDS, ArrayBlockingQueue<Runnable>(1),
        { task -> Thread(task, "RideCompanion-NotificationArt").apply { priority = Thread.MIN_PRIORITY } },
        ThreadPoolExecutor.DiscardOldestPolicy(),
    )
    @Volatile private var artworkGeneration = 0
    private var lastArtworkBitmap: Bitmap? = null
    private var lastArtworkBitmapGeneration = -1
    private var lastArtworkIcon: Icon? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        runCatching { activeNotifications.orEmpty() }
            .getOrDefault(emptyArray())
            .filter { it.packageName in BridgeProtocol.BITCHORD_PACKAGES }
            .forEach(::cacheMusicArtwork)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName in BridgeProtocol.BITCHORD_PACKAGES) cacheMusicArtwork(sbn)
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        if (!prefs.getBoolean("auto_reset_enabled", false)) return

        if (sbn.packageName !in RideCompletionDetector.SUPPORTED_PACKAGES) return

        val extras = sbn.notification?.extras ?: return
        val content = buildList {
            add(extras.getCharSequence(Notification.EXTRA_TITLE))
            add(extras.getCharSequence(Notification.EXTRA_TEXT))
            add(extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.let { addAll(it) }
        }

        if (RideCompletionDetector.isCompletionRisingEdge(
                sbn.packageName,
                sbn.key,
                content,
                SystemClock.elapsedRealtime(),
            )
        ) {
            val pendingAtMs = System.currentTimeMillis()
            val persisted = prefs.edit()
                .putBoolean("auto_reset_pending", true)
                .putLong("auto_reset_pending_at_ms", pendingAtMs)
                .commit()

            if (!persisted) {
                RideCompletionDetector.clearNotification(sbn.packageName, sbn.key)
                return
            }

            sendBroadcast(
                Intent(BridgeProtocol.ACTION_RIDE_END_DETECTED)
                    .setPackage(packageName)
            )
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        RideCompletionDetector.clearNotification(sbn.packageName, sbn.key)
        if (sbn.packageName in BridgeProtocol.BITCHORD_PACKAGES && latestArtwork?.notificationKey == sbn.key) {
            clearArtwork()
        }
    }

    override fun onListenerDisconnected() {
        clearArtwork()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        clearArtwork()
        artworkExecutor.shutdownNow()
        artworkHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun clearArtwork() {
        artworkGeneration++
        latestArtwork = null
        lastArtworkBitmap = null
        lastArtworkBitmapGeneration = -1
        lastArtworkIcon = null
        sendBroadcast(Intent(ACTION_MUSIC_ARTWORK_UPDATED).setPackage(packageName))
    }

    private fun cacheMusicArtwork(sbn: StatusBarNotification) {
        val notification = sbn.notification ?: return
        val extras = notification.extras
        if (notification.category != Notification.CATEGORY_TRANSPORT &&
            !extras.containsKey(Notification.EXTRA_MEDIA_SESSION)
        ) return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val artist = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val icon = notification.getLargeIcon()
        val bitmap = notificationBitmap(notification)
        val sessionToken = runCatching {
            if (Build.VERSION.SDK_INT >= 33) extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
            else {
                @Suppress("DEPRECATION")
                extras.getParcelable(Notification.EXTRA_MEDIA_SESSION) as? MediaSession.Token
            }
        }.getOrNull()
        val previous = latestArtwork
        val sameTrack = previous != null && previous.notificationKey == sbn.key && previous.title == title &&
            previous.artist == artist && previous.sessionToken == sessionToken
        // Transport updates sometimes omit the cover. Keep the completed image
        // (or its pending encode) only while the track and session still match.
        if (sameTrack && bitmap == null && icon == null &&
            (previous?.encoded != null || lastArtworkBitmap != null || lastArtworkIcon != null)
        ) return
        // BitChord can post track text first and attach the cover in a later update.
        // Skip only an already encoded, unchanged image; a missing image is retried.
        if (sameTrack && previous?.encoded != null && bitmap === lastArtworkBitmap &&
            (bitmap?.generationId ?: -1) == lastArtworkBitmapGeneration && icon === lastArtworkIcon
        ) return
        val generation = ++artworkGeneration
        lastArtworkBitmap = bitmap
        lastArtworkBitmapGeneration = bitmap?.generationId ?: -1
        lastArtworkIcon = icon
        if (!sameTrack) {
            latestArtwork = Artwork(sbn.key, title, artist, sessionToken, null)
            sendBroadcast(Intent(ACTION_MUSIC_ARTWORK_UPDATED).setPackage(packageName))
        }
        if (title.isBlank()) return
        artworkExecutor.execute {
            val encodeResult = runCatching { encodeArtwork(bitmap, icon) }
            encodeResult.exceptionOrNull()?.let { Log.w(TAG, "Couldn't encode BitChord notification artwork", it) }
            artworkHandler.post {
                if (generation != artworkGeneration) return@post
                latestArtwork = Artwork(sbn.key, title, artist, sessionToken, encodeResult.getOrNull())
                sendBroadcast(Intent(ACTION_MUSIC_ARTWORK_UPDATED).setPackage(packageName))
            }
        }
    }

    private fun notificationBitmap(notification: Notification): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= 33) {
            notification.extras.getParcelable(Notification.EXTRA_LARGE_ICON, Bitmap::class.java)
        } else {
            @Suppress("DEPRECATION")
            notification.extras.getParcelable(Notification.EXTRA_LARGE_ICON) as? Bitmap
        }
    }.getOrNull()

    private fun encodeArtwork(source: Bitmap?, icon: Icon?): String? {
        if (source != null) return NowPlayingArtworkEncoder.encode(source)
        val drawable = icon?.loadDrawable(this) ?: return null
        val originalWidth = drawable.intrinsicWidth.takeIf { it > 0 } ?: NowPlayingArtworkEncoder.TARGET_EDGE
        val originalHeight = drawable.intrinsicHeight.takeIf { it > 0 } ?: NowPlayingArtworkEncoder.TARGET_EDGE
        val scale = minOf(1f, NowPlayingArtworkEncoder.TARGET_EDGE.toFloat() / maxOf(originalWidth, originalHeight))
        val bitmap = Bitmap.createBitmap(
            (originalWidth * scale).toInt().coerceAtLeast(1),
            (originalHeight * scale).toInt().coerceAtLeast(1),
            Bitmap.Config.RGB_565,
        )
        try {
            Canvas(bitmap).apply {
                drawable.setBounds(0, 0, bitmap.width, bitmap.height)
                drawable.draw(this)
            }
            return NowPlayingArtworkEncoder.encode(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    companion object {
        const val ACTION_MUSIC_ARTWORK_UPDATED = "com.ridecompanion.app.action.MUSIC_ARTWORK_UPDATED"
        private const val TAG = "RideMediaListener"

        private data class Artwork(
            val notificationKey: String,
            val title: String,
            val artist: String,
            val sessionToken: MediaSession.Token?,
            val encoded: String?,
        )
        @Volatile private var latestArtwork: Artwork? = null

        fun currentMusicArtwork(title: String, artist: String, sessionToken: MediaSession.Token?): String? {
            val artwork = latestArtwork ?: return null
            return artwork.encoded.takeIf {
                title.isNotBlank() && title == artwork.title &&
                    (artist.isBlank() || artist == artwork.artist) &&
                    (sessionToken == null || artwork.sessionToken == null || sessionToken == artwork.sessionToken)
            }
        }

    }
}
