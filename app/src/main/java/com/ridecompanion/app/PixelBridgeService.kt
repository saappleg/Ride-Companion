package com.ridecompanion.app

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.content.pm.PackageManager
import android.service.media.MediaBrowserService
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.util.LruCache
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.MediaMetadata as Media3Metadata
import androidx.media3.common.Player as Media3Player
import androidx.media3.session.MediaBrowser as Media3Browser
import androidx.media3.session.MediaController as Media3Controller
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import android.util.Base64
import com.google.common.util.concurrent.ListenableFuture
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.text.Normalizer
import java.util.ArrayDeque
import java.util.Locale
import java.security.SecureRandom
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

class PixelBridgeService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var destroyed = false
    private val artworkExecutor = ThreadPoolExecutor(
        1,
        1,
        0L,
        TimeUnit.MILLISECONDS,
        ArrayBlockingQueue<Runnable>(MAX_PENDING_ARTWORK_JOBS),
        ThreadFactory { task ->
            Thread(task, "RideCompanion-Artwork").apply {
                priority = Thread.MIN_PRIORITY
                isDaemon = true
            }
        },
        ThreadPoolExecutor.AbortPolicy(),
    )
    private val remoteArtworkCache = LruCache<String, String>(MAX_REMOTE_ARTWORK_CACHE_ENTRIES)
    private var server: BluetoothGattServer? = null
    private var gattServerGeneration = 0
    private var advertiser: android.bluetooth.le.BluetoothLeAdvertiser? = null
    private var stateCharacteristic: BluetoothGattCharacteristic? = null
    private var commandCharacteristic: BluetoothGattCharacteristic? = null
    private var authCharacteristic: BluetoothGattCharacteristic? = null
    private var currentController: android.media.session.MediaController? = null
    private var currentMetadata: MediaMetadata? = null
    @Volatile private var activeCatalogRequestId: String? = null
    private var mediaSessionManager: MediaSessionManager? = null
    private val activeSessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { refreshSession() }
    private var activeSessionsListenerRegistered = false
    private var libraryBrowser: Media3Browser? = null
    private var libraryBrowserFuture: ListenableFuture<Media3Browser>? = null
    private var browserConnecting = false
    private var playbackSelectionGeneration = 0
    private var pendingPlaybackSelectionRequestId: String? = null
    private var pendingPlaybackSelectionWireId: String? = null
    private data class PendingPlaybackSelectionAck(
        val requestId: String,
        val mediaId: String,
        val revision: Long,
        val playbackSnapshot: JSONObject,
        var attempts: Int = 1,
    )
    private val pendingPlaybackSelectionAcks = linkedMapOf<String, PendingPlaybackSelectionAck>()
    private var playbackSelectionAckRetry: Runnable? = null
    private val lastDroppedPlaybackRecoveryAtMs = mutableMapOf<String, Long>()
    // Keys sent to the tablet are deliberately bounded. Keep the provider's full
    // IDs only in this local cache so a passenger selection maps to the exact
    // MediaItem returned by BitChord.
    private val nativeCatalogItems = linkedMapOf<String, Media3Item>()
    private val nativeCatalogIds = linkedMapOf<String, String>()
    private val nativeCatalogWireIds = linkedMapOf<String, String>()
    private var media3PlaybackArtworkSourceKey: String? = null
    private var media3PlaybackArtworkCacheKey: String? = null
    private var media3PlaybackArtwork: String? = null
    private var media3PlaybackArtworkPendingKey: String? = null
    private var media3PlaybackArtworkAttemptedKey: String? = null
    private var media3PlaybackArtworkRetryCount = 0
    private var media3PlaybackArtworkRetryAtMs = 0L
    private var media3PlaybackArtworkRetryRunnable: Runnable? = null
    private var media3PlaybackArtworkGeneration = 0
    private val browserPlaybackListener = object : Media3Player.Listener {
        override fun onMediaItemTransition(mediaItem: Media3Item?, reason: Int) {
            clearMedia3PlaybackArtwork()
            publishPlayback()
        }

        override fun onMediaMetadataChanged(mediaMetadata: Media3Metadata) {
            publishPlayback()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            publishPlayback()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            publishPlayback()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Media3Player.PositionInfo,
            newPosition: Media3Player.PositionInfo,
            reason: Int,
        ) {
            publishPlayback()
        }
    }
    private data class PendingBrowserAction(
        val run: () -> Unit,
        val onUnavailable: (() -> Unit)?,
        val coalesceKey: String?,
    )
    private data class QueuedNotification(
        val bytes: ByteArray,
        val kind: String,
        val requestId: String?,
        val commandId: String? = null,
        val expiresAtMs: Long? = null,
        var retries: Int = 0,
    )
    private data class InFlightNotification(
        val device: BluetoothDevice,
        val notification: QueuedNotification,
        val timeout: Runnable,
    )
    private val pendingBrowserActions = ArrayDeque<PendingBrowserAction>()
    private data class PendingNativeSearch(val offset: Int, val requestId: String)
    private data class ActiveNativeSearchPage(
        val browser: Media3Browser,
        val query: String,
        val offset: Int,
        val requestId: String,
    )
    private data class SearchFolder(val id: String, val parentText: String)
    @Volatile private var activeCatalogParentId: String? = null
    private var activeNativeSearchPage: ActiveNativeSearchPage? = null
    private val pendingNativeSearches = mutableMapOf<String, PendingNativeSearch>()
    private val nativeSearchTimeouts = mutableMapOf<String, Runnable>()
    private val browserListener = object : Media3Browser.Listener {
        override fun onDisconnected(controller: Media3Controller) {
            controller.removeListener(browserPlaybackListener)
            if (destroyed || controller !== libraryBrowser) return
            libraryBrowser = null
            libraryBrowserFuture = null
            clearNativeCatalogItems()
            clearMedia3PlaybackArtwork()
            publishPlayback()
            nativeSearchUnavailableUntilMs = System.currentTimeMillis() + NATIVE_SEARCH_RETRY_AFTER_MS
            val waiting = pendingNativeSearches.toMutableMap()
            activeNativeSearchPage?.takeIf { it.browser === controller }?.let { page ->
                waiting[page.query] = PendingNativeSearch(page.offset, page.requestId)
                activeNativeSearchPage = null
            }
            pendingNativeSearches.clear()
            nativeSearchTimeouts.values.forEach(handler::removeCallbacks)
            nativeSearchTimeouts.clear()
            waiting.entries.distinctBy { it.value.requestId }.forEach { (query, pending) ->
                if (!isCurrentCatalogRequest(pending.requestId)) return@forEach
                Log.i(TAG, "BitChord native search disconnected; retrying with the library scan")
                ensureBrowser(
                    action = { fallbackSearch(query, pending.offset, pending.requestId) },
                    onUnavailable = {
                        publishError("BitChord disconnected during search. Try again.", pending.requestId)
                    },
                    coalesceKey = "library-request",
                )
            }
            if (hasConnectedTablet()) handler.postDelayed({
                if (!destroyed && hasConnectedTablet() && libraryBrowser == null) refreshTabletPlayback()
            }, 1500L)
        }

        override fun onSearchResultChanged(
            browser: Media3Browser,
            query: String,
            itemCount: Int,
            params: MediaLibraryService.LibraryParams?,
        ) {
            if (destroyed || browser !== libraryBrowser) return
            val pending = pendingNativeSearches.remove(query) ?: return
            nativeSearchTimeouts.remove(query)?.let(handler::removeCallbacks)
            if (!isCurrentCatalogRequest(pending.requestId)) return
            Log.i(TAG, "BitChord native search ready for ${query.take(48)}: $itemCount items")
            // BitChord redoes its search for each requested page. Fetch only the prefix
            // needed for this tablet page plus one item to determine hasMore.
            requestNativeSearchPage(query, pending.offset, pending.requestId)
        }
    }
    private val pairedAddresses = mutableSetOf<String>()
    private val subscribers = mutableSetOf<BluetoothDevice>()
    private val karaokeSubscribers = mutableSetOf<String>()
    private var internetBridge: PhoneInternetBridge? = null
    private val mtuByAddress = mutableMapOf<String, Int>()
    private val notificationQueues = mutableMapOf<String, ArrayDeque<QueuedNotification>>()
    private val notificationRetryRunnables = mutableMapOf<String, Runnable>()
    private val notificationDeliveryBlocked = mutableSetOf<String>()
    private var inFlightNotification: InFlightNotification? = null
    private var transferSequence = 0
    private var pairingCode = ""
    private var badPairAttempts = 0
    private var blockedUntilMs = 0L
    private var lastCatalogState = JSONObject().put("kind", "idle")
    private val playbackSync = PlaybackSync()
    private var karaokeTimeline: JSONObject? = null
    private var karaokeTimelineIdentity: String? = null
    private var karaokeTimelineTrack = -1L
    private var pendingKaraokeIdentity: String? = null
    private var failedKaraokeIdentity: String? = null
    private var failedKaraokeAtMs = 0L
    private var karaokeRequestGeneration = 0
    private val karaokeWindowReplay = KaraokeWindowReplayGate(KARAOKE_WINDOW_REPLAY_MS)
    private val karaokeClockTick = object : Runnable {
        override fun run() {
            val browser = libraryBrowser
            if (destroyed || karaokeSubscribers.isEmpty() || !isBitChordBrowserPlaybackReady(browser)) return
            publishKaraokePosition(checkNotNull(browser))
            if (checkNotNull(browser).isPlaying) handler.postDelayed(this, KARAOKE_CLOCK_INTERVAL_MS)
        }
    }
    private var currentPlayer = JSONObject().put("kind", "player").put("connected", true).put("available", false)
    private var forcePlayerRefresh = false

    private fun refreshTabletPlayback() {
        forcePlayerRefresh = true
        publishPlayback()
        if (!isBitChordBrowserPlaybackReady(libraryBrowser)) {
            ensureBrowser(onUnavailable = {}, coalesceKey = "playback-sync") { publishPlayback() }
        }
    }

    private fun sendPlayback(
        json: JSONObject,
        mediaId: String?,
        artwork: String?,
        selectionRequestId: String? = null,
        selectionMediaId: String? = null,
    ) {
        // Keep the high priority player snapshot small. Cover art travels in
        // its own generation tagged event so it cannot delay title or state.
        json.remove("artwork")
        json.put("mediaId", mediaId.orEmpty())
        val identity = listOf(mediaId.orEmpty(), json.optString("title"), json.optString("artist"))
        val previous = playbackSync.track
        val selectionId = selectionRequestId?.take(48)?.takeIf(String::isNotBlank)
        val change = playbackSync.update(
            identity,
            json.toString(),
            artwork.orEmpty(),
            forcePlayerRefresh || selectionId != null,
        )
        forcePlayerRefresh = false
        if (change.sendState) {
            currentPlayer = json.put("track", change.track).put("revision", change.revision)
        }
        if (!change.sendState && !change.sendCover) return
        // This is a one-shot confirmation. Keep it out of currentPlayer, which
        // is also returned by later GATT reads and reconnect snapshots.
        val stateSnapshot = if (selectionId != null) {
            JSONObject(currentPlayer.toString())
                .put("selectionRequestId", selectionId)
                .put("selectionMediaId", selectionMediaId.orEmpty().take(MAX_WIRE_MEDIA_ID_CHARS))
        } else currentPlayer
        val state = stateSnapshot.toString().toByteArray()
        val cover = if (change.sendCover) JSONObject().put("kind", "playerArtwork")
            .put("track", change.track).put("artwork", artwork).toString().toByteArray() else null
        subscribers.toList().forEach { device ->
            val active = inFlightNotification?.notification
            notificationQueues[device.address]?.removeAll {
                it !== active && ((change.sendState && it.kind == "player") ||
                    ((previous != change.track || change.sendCover) && it.kind == "playerArtwork"))
            }
            if (change.sendState) sendStatePayload(device, state)
            if (cover != null) sendStatePayload(device, cover)
        }
        val internet = internetBridge
        if (internet != null) {
            if (change.sendState) internet.sendPayloadBytes(state)
            if (cover != null) internet.sendPayloadBytes(cover)
        }
        AutoLog.log(
            "player",
            "send track=${change.track} rev=${change.revision} state=${change.sendState} cover=${change.sendCover} ble=${subscribers.size} net=${internet?.isTabletConnected() == true}",
        )
    }
    private var playbackArtworkCacheKey: String? = null
    private var playbackArtworkCache: String? = null
    private var playbackArtworkPendingKey: String? = null
    private var playbackArtworkGeneration = 0
    private var playbackArtworkRetryAtMs = 0L
    private var nextRequestNotificationId = REQUEST_NOTIFICATION_ID
    private var pendingTabletResetId: String? = null
    private var pendingTabletResetAutomatic = false
    private var pendingTabletResetFromSteadlane = false
    private var pendingTabletResetPreserveName = false
    private var pendingTabletResetNameRevision: Long? = null
    private var manualResetCountdownRunnable: Runnable? = null
    private var manualResetSeconds = 0
    private var nativeSearchUnavailableUntilMs = 0L
    private var bridgeStartInProgress = false
    private var bridgeRetryRequired = true
    private var rideEndReceiverRegistered = false
    private var bluetoothStateReceiverRegistered = false
    private val rideEndReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) {
            val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            if (intent?.action == BridgeProtocol.ACTION_RIDE_END_DETECTED && prefs.getBoolean("auto_reset_enabled", false)) {
                requestTabletReset(automatic = true)
            }
        }
    }
    private val playbackArtworkReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) {
            publishPlayback()
        }
    }
    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) {
            if (intent?.action != BluetoothAdapter.ACTION_STATE_CHANGED) return
            when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, Int.MIN_VALUE)) {
                BluetoothAdapter.STATE_TURNING_OFF,
                BluetoothAdapter.STATE_OFF -> handleBluetoothAdapterOff()
                BluetoothAdapter.STATE_ON -> {
                    handler.removeCallbacks(bluetoothRestartRunnable)
                    handler.postDelayed(bluetoothRestartRunnable, BLUETOOTH_RESTART_DELAY_MS)
                }
            }
        }
    }
    private val bluetoothRestartRunnable = Runnable {
        if (!destroyed && BluetoothAdapter.getDefaultAdapter()?.isEnabled == true) {
            bridgeRetryRequired = true
            startBluetoothBridge()
        }
    }
    private val tabletResetTimeout = Runnable {
        val commandId = pendingTabletResetId
        if (commandId != null) {
            pendingTabletResetId = null
            val wasAutomatic = pendingTabletResetAutomatic
            val wasSteadlane = pendingTabletResetFromSteadlane
            pendingTabletResetAutomatic = false
            pendingTabletResetFromSteadlane = false
            pendingTabletResetPreserveName = false
            pendingTabletResetNameRevision = null
            removeQueuedDriverCommand(commandId)
            val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            if (wasAutomatic && !wasSteadlane && prefs.getBoolean("auto_reset_enabled", false)) {
                prefs.edit().putBoolean("auto_reset_pending", true).apply()
                publishPixelDriverStatus("Ride-end reset was not confirmed. Check the tablet; use Next passenger if it did not reset.")
            } else {
                prefs.edit().putBoolean("auto_reset_pending", false).remove("auto_reset_pending_at_ms").apply()
                publishPixelDriverStatus(
                    if (wasSteadlane) "Steadlane ride changed, but the tablet did not reset. Tap Next passenger if needed."
                    else "Tablet reset was not confirmed. Check the tablet connection.",
                )
            }
            publishPlayback()
            (applicationContext as? ReleaseUpdateApplication)?.onRideEnded()
        }
    }
    private val passengerInfoKeys = setOf(
        "driver_display_name", "driver_note", "driver_favorite", "weather_area", "weather_summary", "weather_tip", "weather_forecast", "weather_hourly", "weather_updated_at",
        "current_rider_name",
        "driver_hometown", "driver_favorite_food", "driver_hobby", "driver_favorite_team", "driver_ask_about", "driver_tip_goal",
        "driver_tip_venmo", "driver_tip_cashapp", "driver_tip_zelle", "driver_tip_paypal", "driver_tip_other",
        SteadlaneRideSupport.PREF_STEADLANE_RIDE,
        "driver_profile_photo_data", "driver_profile_photo_removed",
        "music_pick_1_label", "music_pick_1_query", "music_pick_2_label", "music_pick_2_query", "music_pick_3_label", "music_pick_3_query",
        "local_pick_2_title", "local_pick_2_note", "local_pick_3_title", "local_pick_3_note",
    )
    private val passengerInfoUpdate = Runnable { publishPassengerInfo() }
    private val driverPhotoUpdate = Runnable { publishDriverPhoto() }
    private val driverPhotoKeys = setOf("driver_profile_photo_data", "driver_profile_photo_removed")
    private val passengerInfoPrefsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key in driverPhotoKeys) {
            handler.removeCallbacks(driverPhotoUpdate)
            handler.postDelayed(driverPhotoUpdate, 100)
        } else if (key in passengerInfoKeys) {
            handler.removeCallbacks(passengerInfoUpdate)
            handler.postDelayed(passengerInfoUpdate, 100)
            if (key == "current_rider_name") handler.post { refreshBridgeNotificationForRiderName() }
        }
    }
    private val steadlaneExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val steadlanePollRunnable: Runnable = object : Runnable {
        override fun run() {
            if (destroyed) return
            if (SteadlaneApiClient.isSignedIn(this@PixelBridgeService)) {
                steadlaneExecutor.execute {
                    if (destroyed) return@execute
                    val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
                    val previous = SteadlaneRideSupport.decodeJson(
                        prefs.getString(SteadlaneRideSupport.PREF_STEADLANE_RIDE, "").orEmpty(),
                    )
                    val result = SteadlaneApiClient.fetchActiveRide(this@PixelBridgeService, previous)
                    if (result != null && !destroyed) {
                        val applied = SteadlaneApiClient.applySyncResultWithEvents(this@PixelBridgeService, result, previous.active)
                        if (applied.changed) handler.post { publishPassengerInfo() }
                        if (applied.resetForNewSession) handler.post {
                            requestTabletReset(automatic = true, fromSteadlane = true)
                        }
                    }
                }
            }
            if (!destroyed) handler.postDelayed(this, 10_000L)
        }
    }
    private val weatherExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { task ->
        Thread(task, "RideCompanion-Weather").apply {
            priority = Thread.MIN_PRIORITY
            isDaemon = true
        }
    }
    @Volatile private var weatherRefreshInFlight = false
    @Volatile private var lastWeatherAttemptAtMs = 0L
    private val weatherPollRunnable: Runnable = object : Runnable {
        override fun run() {
            if (destroyed) return
            maybeAutoRefreshWeather()
            if (!destroyed) handler.postDelayed(this, WEATHER_POLL_INTERVAL_MS)
        }
    }

    private val mediaCallback = object : android.media.session.MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            currentMetadata = metadata
            publishPlayback()
        }
        override fun onPlaybackStateChanged(state: android.media.session.PlaybackState?) = publishPlayback()
        override fun onSessionDestroyed() {
            currentController = null
            currentMetadata = null
            clearPlaybackArtwork()
            publishPlayback()
        }
    }

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        AutoLog.install(this)
        AutoLog.log("app", "phone service start ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")
        running = true
        ensurePairingCode()
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).registerOnSharedPreferenceChangeListener(passengerInfoPrefsListener)
        handler.post(weatherPollRunnable)
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, bridgeNotification())
        ContextCompat.registerReceiver(
            this,
            rideEndReceiver,
            IntentFilter(BridgeProtocol.ACTION_RIDE_END_DETECTED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        rideEndReceiverRegistered = true
        ContextCompat.registerReceiver(
            this,
            playbackArtworkReceiver,
            IntentFilter(RideMediaListener.ACTION_MUSIC_ARTWORK_UPDATED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        ContextCompat.registerReceiver(
            this,
            bluetoothStateReceiver,
            IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
            ContextCompat.RECEIVER_EXPORTED,
        )
        bluetoothStateReceiverRegistered = true
        startBluetoothBridge()
        startInternetBridge()
        updateTabletConnectionNotification()
        mediaSessionManager = getSystemService(MediaSessionManager::class.java)
        registerActiveSessionsListener()
    }

    private fun registerActiveSessionsListener() {
        val manager = mediaSessionManager ?: return
        if (activeSessionsListenerRegistered) {
            refreshSession()
            return
        }
        try {
            manager.addOnActiveSessionsChangedListener(
                activeSessionsListener,
                ComponentName(this, RideMediaListener::class.java),
                handler,
            )
            activeSessionsListenerRegistered = true
            refreshSession()
        } catch (error: SecurityException) {
            currentController = null
            currentMetadata = null
            Log.i(TAG, "Notification access is off; notification-based BitChord artwork and session updates are unavailable", error)
            publishPlayback()
        }
    }

    private fun startBluetoothBridge() {
        if (bridgeStartInProgress || !bridgeRetryRequired) return
        bridgeStartInProgress = true
        publishPixelBridgeStatus("Starting Bluetooth bridge…")
        stopAdvertisingSafely()
        closeGattServerSafely()
        server = null
        advertiser = null
        if (Build.VERSION.SDK_INT >= 31 && (
                ContextCompat.checkSelfPermission(this, android.Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(this, android.Manifest.permission.BLUETOOTH_ADVERTISE) != PackageManager.PERMISSION_GRANTED
                )
        ) {
            failBluetoothBridgeStart("Allow Nearby devices access on the phone, then restart the bridge.")
            return
        }
        val adapter = BluetoothAdapter.getDefaultAdapter()
        if (adapter?.isEnabled != true) {
            failBluetoothBridgeStart("Bluetooth is off on the phone. Turn it on, then tap Start phone bridge.")
            return
        }
        advertiser = adapter.bluetoothLeAdvertiser
        if (advertiser == null) {
            failBluetoothBridgeStart("Bluetooth advertising is unavailable on this phone. Restart the bridge and try again.")
            return
        }
        try {
            val manager = getSystemService(BluetoothManager::class.java)
            server = manager?.openGattServer(this, createGattCallback(gattServerGeneration))
        } catch (_: SecurityException) {
            failBluetoothBridgeStart("Allow Nearby devices access on the phone, then restart the bridge.")
            return
        }
        if (server == null) {
            failBluetoothBridgeStart("Couldn't open the phone Bluetooth server. Restart Ride Companion and try again.")
            return
        }
        if (!addGattService()) {
            failBluetoothBridgeStart("Couldn't register the phone Bluetooth service. Restart the bridge and try again.")
            return
        }
    }

    private fun failBluetoothBridgeStart(message: String) {
        bridgeStartInProgress = false
        bridgeRetryRequired = true
        publishPixelBridgeStatus(message)
    }

    private fun handleBluetoothAdapterOff() {
        handler.removeCallbacks(bluetoothRestartRunnable)
        bridgeStartInProgress = false
        bridgeRetryRequired = true
        stopAdvertisingSafely()
        closeGattServerSafely()
        advertiser = null
        server = null
        stateCharacteristic = null
        commandCharacteristic = null
        authCharacteristic = null
        subscribers.clear()
        updateTabletConnectionNotification()
        mtuByAddress.clear()
        clearNotificationTransport()
        publishPixelBridgeStatus("Bluetooth is off on the phone. The bridge will restart when Bluetooth is back on.")
    }

    private fun clearNotificationTransport() {
        inFlightNotification?.let { handler.removeCallbacks(it.timeout) }
        inFlightNotification = null
        notificationRetryRunnables.values.forEach(handler::removeCallbacks)
        notificationRetryRunnables.clear()
        notificationDeliveryBlocked.clear()
        notificationQueues.clear()
    }

    @SuppressLint("MissingPermission")
    private fun stopAdvertisingSafely() {
        if (Build.VERSION.SDK_INT >= 31 &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.BLUETOOTH_ADVERTISE) != PackageManager.PERMISSION_GRANTED
        ) return
        try {
            advertiser?.stopAdvertising(advertiseCallback)
        } catch (_: SecurityException) { }
    }

    @SuppressLint("MissingPermission")
    private fun closeGattServerSafely() {
        // Invalidate queued callbacks before closing or replacing this server.
        gattServerGeneration++
        if (Build.VERSION.SDK_INT >= 31 &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) return
        try {
            server?.close()
        } catch (_: SecurityException) { }
    }

    private fun ensurePairingCode() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        pairingCode = prefs.getString("pairing_pin", null) ?: (100000 + SecureRandom().nextInt(900000)).toString().also {
            prefs.edit().putString("pairing_pin", it).apply()
        }
        prefs.getStringSet("paired_addresses", emptySet())?.let(pairedAddresses::addAll)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Ride Companion bridge", NotificationManager.IMPORTANCE_LOW),
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(REQUEST_CHANNEL_ID, "Passenger requests", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Alerts the driver when a passenger sends a comfort request."
                    enableVibration(true)
                },
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(TABLET_CONNECTION_CHANNEL_ID, "Tablet connection", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Shows when this phone is connected to the Ride Companion tablet."
                },
            )
        }
    }

    private fun bridgeNotification(status: String = "Bluetooth controls for BitChord are available to your paired tablet."): Notification {
        val riderName = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            .getString("current_rider_name", "")
            .orEmpty()
            .takeIf(String::isNotBlank)
        // Android drops actions with RemoteInput from promoted ongoing (Live
        // Update) notifications. Open a small name dialog in the app instead so
        // the entry stays available while the ride Live Update is on.
        val setRiderNameIntent = Intent(this, MainActivity::class.java).apply {
            action = ACTION_EDIT_RIDER_NAME
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val setRiderNamePendingIntent = PendingIntent.getActivity(
            this,
            EDIT_RIDER_NAME_ACTION_REQUEST_CODE,
            setRiderNameIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val setRiderNameAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_edit,
            if (riderName == null) "Set name" else "Change name",
            setRiderNamePendingIntent,
        ).build()
        val resetIntent = Intent(this, PixelBridgeService::class.java).setAction(BridgeProtocol.ACTION_RESET_TABLET)
        val resetPendingIntent = PendingIntent.getService(
            this,
            RESET_ACTION_REQUEST_CODE,
            resetIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val undoIntent = Intent(this, PixelBridgeService::class.java).setAction(BridgeProtocol.ACTION_UNDO_RESET_TABLET)
        val undoPendingIntent = PendingIntent.getService(
            this,
            UNDO_RESET_ACTION_REQUEST_CODE,
            undoIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(riderName?.let { "Current passenger · $it" } ?: "Ride Companion bridge")
            .setContentText(status)
            .addAction(setRiderNameAction)
            .setRequestPromotedOngoing(true)
            .setShortCriticalText("RIDE")
            .setOngoing(true)
            .setSilent(true)
        if (manualResetSeconds > 0) {
            builder.addAction(android.R.drawable.ic_menu_revert, "Undo reset", undoPendingIntent)
        } else {
            builder.addAction(android.R.drawable.ic_menu_revert, "Next passenger", resetPendingIntent)
        }
        return builder.build()
    }

    private fun tabletConnectionNotification(connected: Boolean, text: String): Notification {
        val openConsole = PendingIntent.getActivity(
            this,
            TABLET_CONNECTION_ACTION_REQUEST_CODE,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, TABLET_CONNECTION_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(if (connected) "Tablet connected" else "Tablet not connected")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openConsole)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
    }

    /** Keeps the phone's Tablet connection notification and the driver console in sync with both links. */
    private fun updateTabletConnectionNotification() {
        if (destroyed) return
        val bluetooth = subscribers.isNotEmpty()
        val internet = internetBridge?.isTabletConnected() == true
        val text = when {
            bluetooth && internet -> "Connected to the tablet by Bluetooth and internet."
            bluetooth -> "Connected to the tablet by Bluetooth. The internet link is not ready."
            internet -> "Connected to the tablet by internet. The Bluetooth backup is not ready."
            else -> "Not connected to the tablet. Looking for it now."
        }
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
            .putString(PREF_TABLET_CONNECTION_STATUS, text)
            .putBoolean(PREF_TABLET_CONNECTED, bluetooth || internet)
            .apply()
        getSystemService(NotificationManager::class.java).notify(
            TABLET_CONNECTION_NOTIFICATION_ID,
            tabletConnectionNotification(bluetooth || internet, text),
        )
        sendBroadcast(
            Intent(ACTION_TABLET_CONNECTION)
                .setPackage(packageName)
                .putExtra(EXTRA_TABLET_CONNECTION_STATUS, text),
        )
    }

    private fun refreshBridgeNotificationForRiderName() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        // A manual edit already posted its own feedback. Do not replace it
        // with a reset confirmation from the preceding passenger.
        if (!prefs.getString(PREF_CURRENT_RIDER_NAME, null).isNullOrBlank()) return
        val status = prefs.getString(
            "tablet_reset_status",
            prefs.getString("pixel_bridge_status", "Bluetooth controls for BitChord are available to your paired tablet."),
        ).orEmpty()
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, bridgeNotification(status))
    }

    private fun handleManualRiderName(intent: Intent) {
        val submittedName = (
            intent.getStringExtra(EXTRA_SUBMITTED_RIDER_NAME)
                ?: RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(EXTRA_REMOTE_RIDER_NAME)
                    ?.toString()
            )
            .orEmpty()
            .trim()
            .take(MAX_REMOTE_RIDER_NAME_INPUT_CHARS)
        val riderName = PassengerName.normalizeFirstName(submittedName)
        if (riderName == null) {
            publishRiderNameStatus(
                if (submittedName.isBlank()) "No name entered. The current passenger name was not changed."
                else "Enter a passenger first name with at least two letters.",
            )
            return
        }

        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val nameRevision = nextRiderNameRevision(prefs.getLong(PREF_RIDER_NAME_REVISION, 0L))
        prefs.edit()
            .putString(PREF_CURRENT_RIDER_NAME, riderName)
            .putLong(PREF_RIDER_NAME_REVISION, nameRevision)
            .remove(PREF_LEGACY_MANUAL_RIDER_NAME)
            .apply()
        sendBroadcast(
            Intent(ACTION_RIDER_NAME_UPDATED)
                .setPackage(packageName)
                .putExtra(EXTRA_RIDER_NAME, riderName),
        )
        pendingNameConfirmation = nameRevision
        publishRiderNameStatus(
            when {
                !hasConnectedTablet() -> "Passenger name saved. It will sync when the tablet reconnects."
                else -> "Passenger name saved. Waiting for the tablet to confirm it received the update."
            },
        )
    }

    private fun nextRiderNameRevision(current: Long): Long =
        if (current >= Long.MAX_VALUE - 1L) 1L else current + 1L

    private var pendingNameConfirmation: Long? = null

    private fun publishRiderNameStatus(status: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, bridgeNotification(status))
    }

    private fun handleRiderNameAck(command: JSONObject) {
        recordPeerVersionFromCommand(command)
        // Profile, weather and reconnect snapshots also include a name revision.
        // Only a matching reset command result can confirm passenger cleanup.
        val acknowledgedRevision = command.optLong("riderNameRevision", -1L)
        if (acknowledgedRevision != pendingNameConfirmation || !command.optBoolean("riderNamePresent")) return
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        if (acknowledgedRevision != prefs.getLong(PREF_RIDER_NAME_REVISION, 0L)) return
        pendingNameConfirmation = null
        if (pendingTabletResetId == null) publishRiderNameStatus("Tablet confirmed the passenger name is ready.")
    }

    private fun recordPeerVersionFromCommand(command: JSONObject) {
        val before = AppVersionHandshake.readPeerVersion(this)
        AppVersionHandshake.storePeerVersion(
            this,
            command.optString(AppVersionHandshake.KEY_APP_VERSION_NAME),
            command.optInt(AppVersionHandshake.KEY_APP_VERSION_CODE, 0),
        )
        if (AppVersionHandshake.readPeerVersion(this) != before) {
            sendBroadcast(Intent(ACTION_TABLET_STATUS).setPackage(packageName))
        }
    }

    private fun handleTabletStatus(command: JSONObject) {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val level = command.optInt("batteryLevel", -1)
        val charging = command.optBoolean("batteryCharging")
        val before = AppVersionHandshake.readPeerVersion(this)
        AppVersionHandshake.storePeerVersion(
            this,
            command.optString(AppVersionHandshake.KEY_APP_VERSION_NAME),
            command.optInt(AppVersionHandshake.KEY_APP_VERSION_CODE, 0),
        )
        val versionChanged = AppVersionHandshake.readPeerVersion(this) != before
        if (level in 0..100 || versionChanged) {
            val editor = prefs.edit()
            if (level in 0..100) {
                editor.putInt(PREF_TABLET_BATTERY_LEVEL, level)
                    .putBoolean(PREF_TABLET_BATTERY_CHARGING, charging)
                    .putLong(PREF_TABLET_BATTERY_UPDATED_AT_MS, System.currentTimeMillis())
            }
            editor.apply()
            AutoLog.log(
                "battery",
                "tablet level=${if (level in 0..100) "$level%" else "unknown"} charging=$charging",
            )
            sendBroadcast(Intent(ACTION_TABLET_STATUS).setPackage(packageName))
        }
    }

    private fun handleTabletCrashLog(command: JSONObject) {
        val text = command.optString("text")
        if (text.isBlank()) return
        CrashLog.saveTabletLog(this, text, command.optBoolean("complete", false))
        sendBroadcast(Intent(ACTION_CRASH_LOG_UPDATED).setPackage(packageName))
    }

    private fun handleTabletAutoLog(command: JSONObject) {
        val text = command.optString("text")
        if (text.isBlank()) return
        CrashLog.saveTabletAutoLog(this, text, command.optBoolean("complete", false))
        sendBroadcast(Intent(ACTION_CRASH_LOG_UPDATED).setPackage(packageName))
    }

    private fun handleMusicQr(command: JSONObject) {
        val link = validMusicQrLink(command.optString("link"))
        val expiresAtMs = if (link.isBlank()) 0L else command.optLong("expiresAtMs", 0L).coerceAtLeast(0L)
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
            .putString(PREF_PHONE_MUSIC_QR_LINK, link)
            .putLong(PREF_PHONE_MUSIC_QR_EXPIRES_AT_MS, expiresAtMs)
            .apply()
        sendBroadcast(Intent(ACTION_MUSIC_QR_UPDATED).setPackage(packageName))
    }

    private fun publishPixelDriverStatus(status: String, undoSeconds: Int = manualResetSeconds) {
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit().putString("tablet_reset_status", status).apply()
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, bridgeNotification(status))
        sendBroadcast(Intent(BridgeProtocol.ACTION_RESET_STATUS)
            .setPackage(packageName)
            .putExtra(BridgeProtocol.EXTRA_RESET_STATUS, status)
            .putExtra(BridgeProtocol.EXTRA_UNDO_SECONDS, undoSeconds))
    }

    private fun scheduleManualTabletReset() {
        cancelManualResetCountdown()
        manualResetSeconds = MANUAL_RESET_UNDO_SECONDS
        AutoLog.log("reset", "manual undo window seconds=$manualResetSeconds")
        val tick = object : Runnable {
            override fun run() {
                if (destroyed) return
                manualResetSeconds -= 1
                if (manualResetSeconds > 0) {
                    publishPixelDriverStatus(manualResetUndoStatus(manualResetSeconds), manualResetSeconds)
                    handler.postDelayed(this, 1_000L)
                } else {
                    manualResetCountdownRunnable = null
                    manualResetSeconds = 0
                    AutoLog.log("reset", "manual undo window expired")
                    endSteadlaneRideForManualReset()
                    requestTabletReset()
                }
            }
        }
        manualResetCountdownRunnable = tick
        publishPixelDriverStatus(manualResetUndoStatus(manualResetSeconds), manualResetSeconds)
        handler.postDelayed(tick, 1_000L)
    }

    private fun cancelManualResetCountdown(): Boolean {
        val runnable = manualResetCountdownRunnable ?: return false
        handler.removeCallbacks(runnable)
        manualResetCountdownRunnable = null
        manualResetSeconds = 0
        return true
    }

    private fun undoManualTabletReset() {
        if (!cancelManualResetCountdown()) return
        AutoLog.log("reset", "manual reset undone")
        publishPixelDriverStatus("Next-passenger reset cancelled. The passenger session was not changed.", undoSeconds = 0)
    }

    private fun endSteadlaneRideForManualReset() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        SteadlaneApiClient.revokeShareLinkAsync(applicationContext)
        prefs.edit().remove(SteadlaneRideSupport.PREF_STEADLANE_RIDE).apply()
        sendBroadcast(Intent(ACTION_MANUAL_RESET_COMMITTED).setPackage(packageName))
    }

    private fun manualResetUndoStatus(seconds: Int): String =
        "Resetting the tablet in $seconds second${if (seconds == 1) "" else "s"}. Tap Undo to cancel."

    private fun publishPixelBridgeStatus(status: String) {
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit().putString("pixel_bridge_status", status).apply()
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, bridgeNotification(status))
        sendBroadcast(Intent(ACTION_BRIDGE_STATUS)
            .setPackage(packageName)
            .putExtra(EXTRA_BRIDGE_STATUS, status))
    }

    private fun requestTabletReset(automatic: Boolean = false, fromSteadlane: Boolean = false) {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        if (automatic && !fromSteadlane && !prefs.getBoolean("auto_reset_enabled", false)) return
        if (automatic || fromSteadlane) cancelManualResetCountdown()
        pendingNameConfirmation = null
        if (pendingTabletResetId != null) {
            AutoLog.log("reset", "request skipped: already waiting id=${pendingTabletResetId?.take(8)}")
            if (automatic && !fromSteadlane) prefs.edit().putBoolean("auto_reset_pending", true).apply()
            publishPixelDriverStatus("A tablet reset is already waiting for confirmation.")
            return
        }
        if (!hasConnectedTablet()) {
            AutoLog.log("reset", "request skipped: no tablet connected automatic=$automatic")
            if (fromSteadlane) {
                prefs.edit().putBoolean("auto_reset_pending", false).remove("auto_reset_pending_at_ms").apply()
                publishPixelDriverStatus("Steadlane ride changed, but the tablet is not connected. Use Next passenger after it reconnects.")
                (applicationContext as? ReleaseUpdateApplication)?.onRideEnded()
            } else if (automatic) {
                prefs.edit().putBoolean("auto_reset_pending", true).apply()
                publishPixelDriverStatus("Ride end detected while tablet was offline. Confirm the rider exited, then tap Next passenger after reconnecting.")
            } else {
                publishPixelDriverStatus("Tablet not connected. Reset it after Bluetooth reconnects.")
            }
            return
        }
        val commandId = System.currentTimeMillis().toString()
        AutoLog.log("reset", "send id=${commandId.take(8)} automatic=$automatic steadlane=$fromSteadlane ble=${subscribers.size} net=${internetBridge?.isTabletConnected() == true}")
        pendingTabletResetId = commandId
        pendingTabletResetAutomatic = automatic
        pendingTabletResetFromSteadlane = fromSteadlane
        pendingTabletResetPreserveName = fromSteadlane && SteadlaneRideSupport.decodeJson(
            prefs.getString(SteadlaneRideSupport.PREF_STEADLANE_RIDE, "").orEmpty(),
        ).active
        pendingTabletResetNameRevision = prefs.getLong(PREF_RIDER_NAME_REVISION, 0L)
        if (!fromSteadlane) SteadlaneApiClient.markActiveBookingReset(this)
        // Keep the in-flight reset marker durable for recovery, but never replay it
        // after a disconnect: the queued event may belong to a later passenger.
        if (automatic) prefs.edit().putBoolean("auto_reset_pending", true).apply()
        publishPixelDriverStatus(
            when {
                fromSteadlane -> "Steadlane ride changed. Resetting the tablet…"
                automatic -> "Ride end detected. Resetting the tablet…"
                else -> "Sending next-passenger reset to the tablet…"
            },
        )
        val resetCommand = JSONObject()
            .put("kind", "driverCommand")
            .put("action", "resetForNextPassenger")
            .put("commandId", commandId)
            .put("expiresAtMs", System.currentTimeMillis() + TABLET_RESET_COMMAND_TTL_MS)
        val resetBytes = resetCommand.toString().toByteArray(StandardCharsets.UTF_8)
        subscribers.toList().forEach { device ->
            if (subscribers.contains(device)) sendStatePayload(device, resetBytes)
        }
        internetBridge?.sendPayloadBytes(resetBytes)
        handler.removeCallbacks(tabletResetTimeout)
        handler.postDelayed(tabletResetTimeout, TABLET_RESET_TIMEOUT_MS)
    }

    private fun handleTabletResetResult(command: JSONObject) {
        if (command.optString("commandId") != pendingTabletResetId) return
        handler.removeCallbacks(tabletResetTimeout)
        pendingTabletResetId = null
        val wasAutomatic = pendingTabletResetAutomatic
        val wasSteadlane = pendingTabletResetFromSteadlane
        val preserveName = pendingTabletResetPreserveName
        pendingTabletResetAutomatic = false
        pendingTabletResetFromSteadlane = false
        pendingTabletResetPreserveName = false
        val resetNameRevision = pendingTabletResetNameRevision
        pendingTabletResetNameRevision = null
        val succeeded = command.optBoolean("succeeded")
        AutoLog.log("reset", "result id=${command.optString("commandId").take(8)} succeeded=$succeeded automatic=$wasAutomatic steadlane=$wasSteadlane")
        if (succeeded) {
            val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            val riderNameChangedDuringReset = resetNameRevision != null &&
                prefs.getLong(PREF_RIDER_NAME_REVISION, 0L) != resetNameRevision
            val editor = prefs.edit()
                .putBoolean("auto_reset_pending", false)
                .remove("auto_reset_pending_at_ms")
            if (!preserveName && resetNameRevision != null && prefs.getLong(PREF_RIDER_NAME_REVISION, 0L) == resetNameRevision) {
                editor.putLong(PREF_RIDER_NAME_REVISION, nextRiderNameRevision(resetNameRevision))
                    .remove(PREF_CURRENT_RIDER_NAME)
                    .remove(PREF_LEGACY_MANUAL_RIDER_NAME)
            }
            editor.apply()
            if (riderNameChangedDuringReset || preserveName) publishPassengerInfo()
            val manager = getSystemService(NotificationManager::class.java)
            for (id in REQUEST_NOTIFICATION_ID until nextRequestNotificationId) manager.cancel(id)
            publishPixelDriverStatus(
                when {
                    preserveName -> "Tablet reset for the new Steadlane ride."
                    riderNameChangedDuringReset -> "Tablet reset confirmed. Sending the newer passenger name to the tablet."
                    wasAutomatic -> "Ride ended. Tablet reset and ready for the next passenger."
                    else -> "Tablet reset. Ready for the next passenger."
                },
            )
            publishPlayback()
            (applicationContext as? ReleaseUpdateApplication)?.onRideEnded()
        } else {
            val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            if (wasAutomatic && !wasSteadlane && prefs.getBoolean("auto_reset_enabled", false)) {
                prefs.edit().putBoolean("auto_reset_pending", true).apply()
                publishPixelDriverStatus("Tablet did not confirm the ride-end reset. Confirm the rider exited, then tap Next passenger if needed.")
            } else {
                prefs.edit().putBoolean("auto_reset_pending", false).remove("auto_reset_pending_at_ms").apply()
                publishPixelDriverStatus(
                    if (wasSteadlane) "Steadlane ride changed, but the tablet did not reset. Tap Next passenger if needed."
                    else "Tablet did not reset. Try again. If it keeps failing, share the crash log from the Connect tab.",
                )
            }
            publishPlayback()
            (applicationContext as? ReleaseUpdateApplication)?.onRideEnded()
        }
    }

    private fun addGattService(): Boolean {
        val service = BluetoothGattService(BridgeProtocol.SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)
        authCharacteristic = BluetoothGattCharacteristic(
            BridgeProtocol.AUTH_UUID,
            BluetoothGattCharacteristic.PROPERTY_WRITE,
            BluetoothGattCharacteristic.PERMISSION_WRITE,
        )
        commandCharacteristic = BluetoothGattCharacteristic(
            BridgeProtocol.COMMAND_UUID,
            BluetoothGattCharacteristic.PROPERTY_WRITE,
            BluetoothGattCharacteristic.PERMISSION_WRITE,
        )
        stateCharacteristic = BluetoothGattCharacteristic(
            BridgeProtocol.STATE_UUID,
            BluetoothGattCharacteristic.PROPERTY_READ or BluetoothGattCharacteristic.PROPERTY_NOTIFY,
            BluetoothGattCharacteristic.PERMISSION_READ,
        ).apply {
            addDescriptor(BluetoothGattDescriptor(
                BridgeProtocol.CCCD_UUID,
                BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE,
            ))
        }
        service.addCharacteristic(authCharacteristic)
        service.addCharacteristic(commandCharacteristic)
        service.addCharacteristic(stateCharacteristic)
        return try { server?.addService(service) == true } catch (_: SecurityException) { false }
    }

    private fun startAdvertising() {
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
            .setConnectable(true)
            .setTimeout(0)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM)
            .build()
        val data = AdvertiseData.Builder().addServiceUuid(android.os.ParcelUuid(BridgeProtocol.SERVICE_UUID)).build()
        try {
            val bleAdvertiser = advertiser
            if (bleAdvertiser == null || BluetoothAdapter.getDefaultAdapter()?.isEnabled != true) {
                failBluetoothBridgeStart("Bluetooth advertising is unavailable. Turn on Bluetooth and restart the bridge.")
                return
            }
            publishPixelBridgeStatus("Starting Bluetooth advertising…")
            bleAdvertiser.startAdvertising(settings, data, advertiseCallback)
        } catch (_: SecurityException) {
            failBluetoothBridgeStart("Allow Nearby devices access on the phone, then restart the bridge.")
        }
    }

    /** Android can stop connectable advertising after a connection; restart it so the tablet can find the phone. */
    private fun restartAdvertisingIfNeeded() {
        if (destroyed || subscribers.isNotEmpty() || bridgeStartInProgress || bridgeRetryRequired) return
        if (server == null || advertiser == null || BluetoothAdapter.getDefaultAdapter()?.isEnabled != true) return
        stopAdvertisingSafely()
        bridgeStartInProgress = true
        startAdvertising()
    }

    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
            if (!bridgeStartInProgress || server == null || advertiser == null ||
                BluetoothAdapter.getDefaultAdapter()?.isEnabled != true
            ) return
            bridgeStartInProgress = false
            bridgeRetryRequired = false
            publishPixelBridgeStatus("Bluetooth is advertising. Open Ride Companion on the tablet and pair with this code.")
            publishPlayback()
        }
        override fun onStartFailure(errorCode: Int) {
            if (!bridgeStartInProgress || BluetoothAdapter.getDefaultAdapter()?.isEnabled != true) return
            failBluetoothBridgeStart("Bluetooth advertising failed ($errorCode). Restart the bridge and try again.")
        }
    }

    private fun isCurrentGattServer(generation: Int): Boolean =
        !destroyed && server != null && generation == gattServerGeneration

    private fun dispatchGattCallback(generation: Int, action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            if (isCurrentGattServer(generation)) action()
        } else handler.post { if (isCurrentGattServer(generation)) action() }
    }

    private fun createGattCallback(generation: Int) = object : BluetoothGattServerCallback() {
        override fun onNotificationSent(device: BluetoothDevice, status: Int) {
            dispatchGattCallback(generation) { handleNotificationSent(device, status) }
        }

        override fun onServiceAdded(status: Int, service: BluetoothGattService) {
            dispatchGattCallback(generation) {
                if (!bridgeStartInProgress || BluetoothAdapter.getDefaultAdapter()?.isEnabled != true) return@dispatchGattCallback
                if (service.uuid == BridgeProtocol.SERVICE_UUID) {
                    if (status == BluetoothGatt.GATT_SUCCESS) startAdvertising()
                    else failBluetoothBridgeStart("Bluetooth couldn't register the bridge service ($status). Restart it and try again.")
                }
            }
        }

        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            dispatchGattCallback(generation) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    if (isPaired(device)) publishPixelBridgeStatus("Passenger tablet connected.")
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    subscribers.remove(device)
                    removeKaraokeSubscriber(device.address)
                    mtuByAddress.remove(device.address)
                    clearNotificationDevice(device.address)
                    if (isPaired(device)) publishPixelBridgeStatus("Tablet disconnected. Bluetooth is ready to reconnect.")
                    drainNextNotification()
                    restartAdvertisingIfNeeded()
                    updateTabletConnectionNotification()
                }
            }
        }

        override fun onMtuChanged(device: BluetoothDevice, mtu: Int) {
            dispatchGattCallback(generation) {
                mtuByAddress[device.address] = mtu.coerceIn(MIN_BLE_MTU, MAX_BLE_MTU)
            }
        }

        override fun onCharacteristicReadRequest(device: BluetoothDevice, requestId: Int, offset: Int, characteristic: BluetoothGattCharacteristic) {
            dispatchGattCallback(generation) {
                if (characteristic.uuid != BridgeProtocol.STATE_UUID || !isPaired(device)) {
                    sendGattResponse(device, requestId, BluetoothGatt.GATT_READ_NOT_PERMITTED, offset, null)
                    return@dispatchGattCallback
                }
                val stateBytes = currentPlayer.toString().toByteArray()
                val bytes = if (stateBytes.size <= MAX_NOTIFICATION_BYTES) stateBytes else JSONObject()
                    .put("kind", "player")
                    .put("statusOnly", true)
                    .put("connected", pairedAddresses.isNotEmpty())
                    .put("available", currentController != null)
                    .toString()
                    .toByteArray(StandardCharsets.UTF_8)
                if (offset !in 0..bytes.size) sendGattResponse(device, requestId, BluetoothGatt.GATT_INVALID_OFFSET, offset, null)
                else sendGattResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, bytes.copyOfRange(offset, bytes.size))

            }
        }

        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice,
            requestId: Int,
            characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray,
        ) {
            val valueCopy = value.copyOf()
            dispatchGattCallback(generation) {
                val message = valueCopy.toString(StandardCharsets.UTF_8)
                val result = when (characteristic.uuid) {
                    BridgeProtocol.AUTH_UUID -> authenticate(device, message, generation)
                    BridgeProtocol.COMMAND_UUID -> if (isPaired(device)) {
                        // Confirm ATT first; execute the media command after this callback.
                        handler.post { if (isCurrentGattServer(generation)) handleCommand(message, device) }
                        BluetoothGatt.GATT_SUCCESS
                    } else BluetoothGatt.GATT_INSUFFICIENT_AUTHENTICATION
                    else -> BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED
                }
                if (responseNeeded) sendGattResponse(device, requestId, result, offset, null)
            }
        }

        override fun onDescriptorWriteRequest(
            device: BluetoothDevice,
            requestId: Int,
            descriptor: BluetoothGattDescriptor,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray,
        ) {
            val valueCopy = value.copyOf()
            dispatchGattCallback(generation) {
                if (descriptor.uuid == BridgeProtocol.CCCD_UUID && isPaired(device)) {
                    val enableNotifications = valueCopy.contentEquals(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                    val wasSubscribed = subscribers.contains(device)
                    if (enableNotifications) {
                        subscribers.add(device)
                        notificationDeliveryBlocked.remove(device.address)
                        notificationRetryRunnables.remove(device.address)?.let(handler::removeCallbacks)
                        notificationQueues[device.address]?.peekFirst()?.retries = 0
                    } else subscribers.remove(device)
                    updateTabletConnectionNotification()
                    if (responseNeeded) sendGattResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, valueCopy)
                    if (enableNotifications) {
                        refreshTabletPlayback()
                        if (!wasSubscribed) {
                            handler.postDelayed({
                                if (isCurrentGattServer(generation) && subscribers.contains(device)) sendPassengerInfo(device)
                            }, PASSENGER_INFO_DELAY_MS)
                        }
                        handleQueuedAutoResetOnReconnect()
                    }
                    else clearNotificationDevice(device.address)
                } else if (responseNeeded) sendGattResponse(device, requestId, BluetoothGatt.GATT_WRITE_NOT_PERMITTED, offset, null)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun sendGattResponse(
        device: BluetoothDevice,
        requestId: Int,
        status: Int,
        offset: Int,
        value: ByteArray?,
    ) {
        if (Build.VERSION.SDK_INT >= 31 &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            publishPixelBridgeStatus("Nearby devices permission was revoked. Allow it again to reconnect the tablet.")
            return
        }
        try {
            server?.sendResponse(device, requestId, status, offset, value)
        } catch (_: SecurityException) {
            publishPixelBridgeStatus("Nearby devices permission was revoked. Allow it again to reconnect the tablet.")
        }
    }

    private fun authenticate(device: BluetoothDevice, pin: String, serverGeneration: Int): Int {
        if (pairedAddresses.contains(device.address)) return BluetoothGatt.GATT_SUCCESS
        if (System.currentTimeMillis() < blockedUntilMs) return BluetoothGatt.GATT_INSUFFICIENT_AUTHENTICATION
        if (pin != pairingCode) {
            badPairAttempts++
            if (badPairAttempts >= 5) { blockedUntilMs = System.currentTimeMillis() + 30_000; badPairAttempts = 0 }
            return BluetoothGatt.GATT_INSUFFICIENT_AUTHENTICATION
        }
        badPairAttempts = 0
        pairedAddresses.add(device.address)
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit().putStringSet("paired_addresses", pairedAddresses.toSet()).apply()
        publishPixelBridgeStatus("Passenger tablet paired and connected.")
        publishPlayback()
        handler.postDelayed({ if (isCurrentGattServer(serverGeneration)) publishPassengerInfo() }, 180)
        return BluetoothGatt.GATT_SUCCESS
    }

    private fun isPaired(device: BluetoothDevice) = pairedAddresses.contains(device.address)

    /** A reset queued while BLE was offline may refer to a later passenger. */
    private fun handleQueuedAutoResetOnReconnect() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        if (!prefs.getBoolean("auto_reset_enabled", false) || !prefs.getBoolean("auto_reset_pending", false)) return
        val queuedAt = prefs.getLong("auto_reset_pending_at_ms", 0L)
        val ageMs = if (queuedAt > 0L) (System.currentTimeMillis() - queuedAt).coerceAtLeast(0L) else Long.MAX_VALUE
        prefs.edit()
            .putBoolean("auto_reset_pending", false)
            .remove("auto_reset_pending_at_ms")
            .apply()
        val status = if (ageMs >= AUTO_RESET_PENDING_MAX_AGE_MS) {
            "Queued ride-end reset expired while the tablet was offline. Confirm passengers have exited, then tap Next passenger."
        } else {
            "Ride-end reset was queued while the tablet was offline. Confirm passengers have exited, then tap Next passenger."
        }
        publishPixelDriverStatus(status)
    }

    private fun hasConnectedTablet(): Boolean =
        subscribers.isNotEmpty() || internetBridge?.isTabletConnected() == true

    private fun startInternetBridge() {
        if (destroyed || internetBridge != null) return
        val bridge = PhoneInternetBridge(
            applicationContext,
            onCommand = { raw ->
                if (!destroyed) {
                    try {
                        handleCommand(raw, null, fromInternet = true)
                    } catch (error: Exception) {
                        Log.e(TAG, "Couldn't handle an internet bridge command", error)
                        CrashLog.record(this, "Couldn't handle an internet bridge command", error)
                    }
                }
            },
            onTabletConnectedChanged = { connected ->
                try {
                    handleInternetTabletConnection(connected)
                } catch (error: Exception) {
                    Log.e(TAG, "Couldn't update the internet bridge connection state", error)
                    CrashLog.record(this, "Couldn't update the internet bridge connection state", error)
                }
            },
        )
        internetBridge = bridge
        bridge.start()
    }

    private fun handleInternetTabletConnection(connected: Boolean) {
        if (destroyed) return
        AutoLog.log("net", "tablet online=$connected ble=${subscribers.size} karaoke=${karaokeSubscribers.size}")
        updateTabletConnectionNotification()
        if (!connected) {
            removeKaraokeSubscriber(InternetBridgeProtocol.SUBSCRIBER_ID)
            return
        }
        // The tablet prefers the internet link. Stop sending karaoke over a
        // Bluetooth standby subscription; the tablet subscribes over the active link.
        val standbySubscribers = karaokeSubscribers.filter { it != InternetBridgeProtocol.SUBSCRIBER_ID }
        if (standbySubscribers.isNotEmpty()) {
            karaokeSubscribers.removeAll(standbySubscribers.toSet())
            AutoLog.log("karaoke", "cleared ${standbySubscribers.size} Bluetooth standby subscriber(s)")
            updateKaraokeClockTicker()
        }
        refreshTabletPlayback()
        sendInternetPassengerInfo()
        handleQueuedAutoResetOnReconnect()
    }

    private fun sendInternetPassengerInfo() {
        val bridge = internetBridge ?: return
        if (!bridge.isTabletConnected()) return
        bridge.sendPayloadBytes(currentPassengerInfoBytes())
        handler.postDelayed({
            internetBridge?.takeIf { it.isTabletConnected() }?.sendPayloadBytes(currentMusicPicksBytes())
        }, 260)
        handler.postDelayed({
            internetBridge?.takeIf { it.isTabletConnected() }?.sendPayloadBytes(currentLocalGuideBytes())
        }, 520)
        handler.postDelayed({
            internetBridge?.takeIf { it.isTabletConnected() }?.sendPayloadBytes(currentDriverPhotoBytes())
        }, 780)
    }

    private fun handleCommand(raw: String, device: BluetoothDevice?, fromInternet: Boolean = false) {
        val subscriberId = device?.address ?: InternetBridgeProtocol.SUBSCRIBER_ID
        val authorizedSender = fromInternet || (device != null && isPaired(device))
        var action = "unknown"
        try {
            val command = JSONObject(raw)
            action = command.optString("action")
            AutoLog.log("cmd", "$action via ${if (fromInternet) "net" else "ble"} auth=$authorizedSender")
            if (action in PLAYBACK_ACTIONS) {
                playbackSelectionGeneration++
                cancelPendingPlaybackSelection("The music request was replaced by a newer playback command.")
            }
            when (action) {
                "play", "pause", "toggle", "next", "previous" -> controlPlayback(action)
                "browse" -> {
                    val requestId = command.optString("requestId")
                    beginCatalogRequest(requestId)
                    browse(command.optString("id", "__root__"), command.optInt("offset", 0), requestId)
                }
                "search" -> {
                    val requestId = command.optString("requestId")
                    beginCatalogRequest(requestId)
                    search(command.optString("query", ""), command.optInt("offset", 0), requestId)
                }
                "playItem" -> {
                    cancelCatalogRequest()
                    playItem(
                        command.optString("id", ""),
                        command.optString("requestId").take(48).takeIf(String::isNotBlank),
                    )
                }
                "selectionAck" -> acknowledgePlaybackSelection(
                    command.optString("requestId"),
                    command.optString("id"),
                )
                "refreshPlayback" -> if (authorizedSender) {
                    AutoLog.log("player", "refresh requested via ${if (fromInternet) "net" else "ble"}")
                    refreshTabletPlayback()
                }
                "refreshKaraoke" -> if (authorizedSender) {
                    val subscribed = subscriberId in karaokeSubscribers
                    AutoLog.log("karaoke", "refresh requested via ${if (fromInternet) "net" else "ble"} subscribed=$subscribed")
                    if (subscribed) {
                        karaokeWindowReplay.reset()
                        val browser = libraryBrowser
                        if (isBitChordBrowserPlaybackReady(browser)) publishKaraokePosition(checkNotNull(browser))
                        else publishKaraokeUnavailable("disconnected")
                    }
                }
                "queueItem" -> addSearchResultToQueue(
                    wireId = command.optString("id", ""),
                    requestId = command.optString("requestId", "").take(48),
                )
                "karaokeSubscribe" -> {
                    val enabled = command.optBoolean("enabled")
                    if (!authorizedSender) {
                        AutoLog.log("karaoke", "subscribe ignored: unauthorized via ${if (fromInternet) "net" else "ble"}")
                        return
                    }
                    if (enabled) {
                        karaokeSubscribers.add(subscriberId)
                        AutoLog.log("karaoke", "subscribe=true via ${if (fromInternet) "net" else "ble"} total=${karaokeSubscribers.size}")
                        failedKaraokeIdentity = null
                        karaokeWindowReplay.reset()
                        if (!isBitChordBrowserPlaybackReady(libraryBrowser)) {
                            publishKaraokeUnavailable("unavailable")
                            ensureBrowser(onUnavailable = { publishKaraokeUnavailable("unavailable") }, coalesceKey = "karaoke") {
                                publishPlayback()
                            }
                        } else {
                            publishPlayback()
                        }
                    } else {
                        removeKaraokeSubscriber(subscriberId)
                    }
                }
                "riderRequest" -> {
                    val requestId = command.optString("requestId").take(48)
                    val (delivered, message) = notifyPassengerRequest(
                        requestId,
                        command.optString("id", "Passenger request"),
                    )
                    publish(JSONObject()
                        .put("kind", "requestResult")
                        .put("requestId", requestId)
                        .put("delivered", delivered)
                        .put("message", message))
                    handler.postDelayed(::publishPlayback, REQUEST_RESULT_HOLD_MS)
                }
                "driverCommandResult" -> handleTabletResetResult(command)
                "riderNameAck" -> if (authorizedSender) handleRiderNameAck(command)
                "tabletStatus" -> if (authorizedSender) handleTabletStatus(command)
                "crashLog" -> if (authorizedSender) handleTabletCrashLog(command)
                "autoLog" -> if (authorizedSender) handleTabletAutoLog(command)
                "musicQr" -> if (authorizedSender) handleMusicQr(command)
            }
            if (action != "riderRequest" && action != "driverCommandResult" && action != "riderNameAck" && action != "tabletStatus" && action != "karaokeSubscribe" && action != "crashLog" && action != "autoLog" && action != "musicQr") {
                handler.postDelayed(::publishCurrentPlayback, 250)
            }
        } catch (error: Exception) {
            Log.e(TAG, "Couldn't handle BitChord bridge command: $action", error)
            publishError("BitChord couldn't process that music request. Try Browse BitChord again.")
        }
    }

    private fun cancelPendingPlaybackSelection(message: String) {
        val requestId = pendingPlaybackSelectionRequestId ?: return
        val mediaId = pendingPlaybackSelectionWireId.orEmpty()
        pendingPlaybackSelectionRequestId = null
        pendingPlaybackSelectionWireId = null
        publishPlaybackSelectionFailure(requestId, mediaId, message)
    }

    private fun failPlaybackSelection(requestId: String?, mediaId: String, message: String) {
        if (requestId.isNullOrBlank()) {
            publishError(message)
            return
        }
        if (requestId != pendingPlaybackSelectionRequestId || mediaId != pendingPlaybackSelectionWireId) return
        pendingPlaybackSelectionRequestId = null
        pendingPlaybackSelectionWireId = null
        publishPlaybackSelectionFailure(requestId, mediaId, message)
    }

    private fun publishPlaybackSelectionFailure(requestId: String, mediaId: String, message: String) {
        publish(
            JSONObject()
                .put("kind", "selectionResult")
                .put("requestId", requestId.take(48))
                .put("selectionMediaId", mediaId.take(MAX_WIRE_MEDIA_ID_CHARS))
                .put("succeeded", false)
                .put("message", message.take(180)),
        )
    }

    private fun publishPlaybackSelectionSuccess(requestId: String, mediaId: String, revision: Long) {
        if (requestId.isBlank() || mediaId.isBlank()) return
        pendingPlaybackSelectionAcks.remove(requestId)
        if (pendingPlaybackSelectionAcks.size >= MAX_PENDING_SELECTION_ACKS) {
            pendingPlaybackSelectionAcks.remove(pendingPlaybackSelectionAcks.keys.firstOrNull())
        }
        val snapshot = JSONObject(currentPlayer.toString())
            .put("selectionRequestId", requestId.take(48))
            .put("selectionMediaId", mediaId.take(MAX_WIRE_MEDIA_ID_CHARS))
        val ack = PendingPlaybackSelectionAck(
            requestId.take(48),
            mediaId.take(MAX_WIRE_MEDIA_ID_CHARS),
            revision,
            snapshot,
        )
        pendingPlaybackSelectionAcks[ack.requestId] = ack
        sendPlaybackSelectionAck(ack)
        schedulePlaybackSelectionAckRetry()
    }

    private fun sendPlaybackSelectionAck(ack: PendingPlaybackSelectionAck) {
        publish(
            JSONObject()
                .put("kind", "selectionResult")
                .put("requestId", ack.requestId)
                .put("selectionMediaId", ack.mediaId)
                .put("revision", ack.revision)
                .put("succeeded", true)
                .put("playbackSnapshot", JSONObject(ack.playbackSnapshot.toString())),
        )
    }

    private fun schedulePlaybackSelectionAckRetry() {
        playbackSelectionAckRetry?.let(handler::removeCallbacks)
        if (pendingPlaybackSelectionAcks.isEmpty()) {
            playbackSelectionAckRetry = null
            return
        }
        val retry = Runnable {
            playbackSelectionAckRetry = null
            val iterator = pendingPlaybackSelectionAcks.values.iterator()
            while (iterator.hasNext()) {
                val ack = iterator.next()
                if (ack.attempts >= MAX_SELECTION_ACK_ATTEMPTS) {
                    iterator.remove()
                } else {
                    ack.attempts++
                    sendPlaybackSelectionAck(ack)
                }
            }
            schedulePlaybackSelectionAckRetry()
        }
        playbackSelectionAckRetry = retry
        handler.postDelayed(retry, SELECTION_ACK_RETRY_MS)
    }

    private fun acknowledgePlaybackSelection(requestId: String, mediaId: String) {
        if (requestId.isBlank() || mediaId.isBlank()) return
        val ack = pendingPlaybackSelectionAcks[requestId] ?: return
        if (ack.mediaId != mediaId) return
        pendingPlaybackSelectionAcks.remove(requestId)
        schedulePlaybackSelectionAckRetry()
    }

    private fun refreshSession(publishState: Boolean = true) {
        val manager = mediaSessionManager ?: return
        try {
            val listener = ComponentName(this, RideMediaListener::class.java)
            val sessions = manager.getActiveSessions(listener)
                .filter { it.packageName in BridgeProtocol.BITCHORD_PACKAGES }
            val found = sessions.firstOrNull {
                it.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING
            } ?: sessions.firstOrNull()
            if (found?.sessionToken != currentController?.sessionToken) {
                currentController?.unregisterCallback(mediaCallback)
                currentController = found
                currentMetadata = found?.metadata
                currentController?.registerCallback(mediaCallback, handler)
                clearPlaybackArtwork()
            }
            if (publishState) publishPlayback()
        } catch (error: SecurityException) {
            currentController = null
            currentMetadata = null
            Log.i(TAG, "Notification access is off; using the BitChord media browser for playback status", error)
            publishPlayback()
        }
    }

    private fun activeSession(): android.media.session.MediaController? {
        // Active-session changes are delivered by MediaSessionManager. Avoid querying
        // the system service again for every playback callback and transport command.
        return currentController
    }

    private fun isAuthorizedBitChordBrowser(browser: Media3Browser?): Boolean =
        browser != null && browser === libraryBrowser && browser.isConnected &&
            browser.connectedToken?.packageName in BridgeProtocol.BITCHORD_PACKAGES

    private fun isBitChordBrowserReady(browser: Media3Browser?): Boolean {
        if (!isAuthorizedBitChordBrowser(browser)) return false
        val connectedBrowser = checkNotNull(browser)
        val sessionCommands = connectedBrowser.availableSessionCommands
        return sessionCommands.contains(SessionCommand.COMMAND_CODE_LIBRARY_GET_LIBRARY_ROOT) &&
            sessionCommands.contains(SessionCommand.COMMAND_CODE_LIBRARY_GET_CHILDREN) &&
            sessionCommands.contains(SessionCommand.COMMAND_CODE_LIBRARY_SEARCH) &&
            sessionCommands.contains(SessionCommand.COMMAND_CODE_LIBRARY_GET_SEARCH_RESULT) &&
            connectedBrowser.isCommandAvailable(Media3Player.COMMAND_SET_MEDIA_ITEM) &&
            connectedBrowser.isCommandAvailable(Media3Player.COMMAND_PREPARE) &&
            connectedBrowser.isCommandAvailable(Media3Player.COMMAND_PLAY_PAUSE) &&
            connectedBrowser.isCommandAvailable(Media3Player.COMMAND_GET_CURRENT_MEDIA_ITEM) &&
            connectedBrowser.isCommandAvailable(Media3Player.COMMAND_GET_METADATA)
    }

    private fun isBitChordBrowserPlaybackReady(browser: Media3Browser?): Boolean {
        if (!isAuthorizedBitChordBrowser(browser)) return false
        val connectedBrowser = checkNotNull(browser)
        return connectedBrowser.isCommandAvailable(Media3Player.COMMAND_GET_CURRENT_MEDIA_ITEM) &&
            connectedBrowser.isCommandAvailable(Media3Player.COMMAND_GET_METADATA) &&
            connectedBrowser.isCommandAvailable(Media3Player.COMMAND_PLAY_PAUSE)
    }

    private fun addSearchResultToQueue(wireId: String, requestId: String) {
        if (requestId.isBlank()) return
        val browser = libraryBrowser
        val action = "com.music.bitchord.action.RIDE_COMPANION_ADD_TO_QUEUE"
        val command = SessionCommand(action, Bundle.EMPTY)
        val mediaId = resolveNativeMediaId(wireId)
        if (!isAuthorizedBitChordBrowser(browser) || mediaId.isNullOrBlank() ||
            !checkNotNull(browser).availableSessionCommands.contains(command)
        ) {
            publishQueueResult(requestId, added = false)
            return
        }

        val arguments = Bundle().apply { putString("mediaId", mediaId) }
        try {
            listen(checkNotNull(browser).sendCustomCommand(command, arguments), { result ->
                publishQueueResult(requestId, added = result.resultCode == SessionResult.RESULT_SUCCESS)
            }, { error ->
                Log.w(TAG, "BitChord rejected a Ride Companion queue request", error)
                publishQueueResult(requestId, added = false)
            })
        } catch (error: Exception) {
            Log.w(TAG, "Couldn't send a Ride Companion queue request", error)
            publishQueueResult(requestId, added = false)
        }
    }

    private fun publishQueueResult(requestId: String, added: Boolean) {
        publish(JSONObject()
            .put("kind", "queueResult")
            .put("requestId", requestId.take(48))
            .put("added", added))
    }

    private fun controlPlayback(action: String) {
        // This is the same connected Media3 browser used for search and song
        // selection. Prefer it over the legacy session snapshot, which can
        // remain active while its reported playback state is stale.
        if (sendBrowserPlaybackCommand(libraryBrowser, action)) {
            Log.i(TAG, "BitChord playback command sent through Media3: action=$action")
            return
        }

        val session = activeSession()?.takeIf { it.packageName in BridgeProtocol.BITCHORD_PACKAGES }
        if (session != null) {
            Log.i(TAG, "BitChord playback command sent through the legacy media session: action=$action")
            when (action) {
                "play" -> session.transportControls.play()
                "pause" -> session.transportControls.pause()
                "toggle" -> if (session.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING) {
                    session.transportControls.pause()
                } else session.transportControls.play()
                "next" -> session.transportControls.skipToNext()
                "previous" -> session.transportControls.skipToPrevious()
            }
            return
        }

        val browser = libraryBrowser
        if (!isAuthorizedBitChordBrowser(browser) || !sendBrowserPlaybackCommand(browser, action)) {
            publishError("BitChord playback controls aren't available right now. Search again or ask your driver for help.")
        }
    }

    private fun sendBrowserPlaybackCommand(browser: Media3Browser?, action: String): Boolean {
        if (!isAuthorizedBitChordBrowser(browser)) return false
        val connectedBrowser = checkNotNull(browser)
        val canSkipNextItem = connectedBrowser.isCommandAvailable(Media3Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
        val canSkipNext = connectedBrowser.isCommandAvailable(Media3Player.COMMAND_SEEK_TO_NEXT)
        val canSkipPreviousItem = connectedBrowser.isCommandAvailable(Media3Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
        val canSkipPrevious = connectedBrowser.isCommandAvailable(Media3Player.COMMAND_SEEK_TO_PREVIOUS)
        val commandAvailable = when (action) {
            "play", "pause", "toggle" -> connectedBrowser.isCommandAvailable(Media3Player.COMMAND_PLAY_PAUSE)
            "next" -> canSkipNextItem || canSkipNext
            "previous" -> canSkipPreviousItem || canSkipPrevious
            else -> return false
        }
        if (!commandAvailable) return false
        when (action) {
            "play" -> connectedBrowser.play()
            "pause" -> connectedBrowser.pause()
            "toggle" -> if (connectedBrowser.isPlaying) connectedBrowser.pause() else connectedBrowser.play()
            "next" -> if (canSkipNextItem) connectedBrowser.seekToNextMediaItem() else connectedBrowser.seekToNext()
            "previous" -> if (canSkipPreviousItem) connectedBrowser.seekToPreviousMediaItem() else connectedBrowser.seekToPrevious()
        }
        return true
    }

    private fun publishCurrentPlayback() {
        publishPlayback()
    }

    private fun publishBrowserPlayback(
        browser: Media3Browser,
        selectionRequestId: String? = null,
        selectionMediaId: String? = null,
    ) {
        if (!isBitChordBrowserPlaybackReady(browser)) return
        val item = browser.currentMediaItem
        val metadata = browser.mediaMetadata
        val itemMetadata = item?.mediaMetadata
        val title = (itemMetadata?.title ?: metadata.title)?.toString().orEmpty()
        val artist = (itemMetadata?.artist ?: metadata.artist)?.toString().orEmpty()
        val session = activeSession()?.takeIf { it.packageName in BridgeProtocol.BITCHORD_PACKAGES }
        val sessionMetadata = session?.metadata?.takeIf {
            val sessionTitle = it.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
            val sessionArtist = it.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
            val sessionId = it.getString(MediaMetadata.METADATA_KEY_MEDIA_ID)
            title.isNotBlank() && sessionTitle == title && artist.isNotBlank() && artist == sessionArtist &&
                mediaIdsMatch(item?.mediaId, sessionId)
        }
        val artwork = browserPlaybackArtwork(item, browser)
            ?: sessionMetadata?.let(::encodePlaybackArtwork)
        val json = JSONObject()
            .put("kind", "player")
            .put("connected", pairedAddresses.isNotEmpty())
            .put("available", true)
            .put("title", title.take(160))
            .put("artist", artist.take(120))
            .put("isPlaying", browser.isPlaying)
            // Do not include the changing playback position here. Position belongs
            // in karaokeClock; including it made every position callback resend the
            // player state and refresh the tablet cover and karaoke display.
            .put("playbackError", browser.playerError != null)
        sendPlayback(
            json,
            item?.mediaId,
            artwork,
            selectionRequestId = selectionRequestId,
            selectionMediaId = selectionMediaId,
        )
        synchronizeKaraoke(browser, item, title, artist)
    }

    private fun synchronizeKaraoke(browser: Media3Browser, item: Media3Item?, title: String, artist: String) {
        if (karaokeSubscribers.isEmpty()) return
        val mediaId = item?.mediaId?.takeIf(String::isNotBlank)
        if (mediaId == null) {
            publishKaraokeUnavailable("unavailable")
            return
        }
        val identity = listOf(mediaId, title, artist).joinToString("\u001f")
        val track = playbackSync.track
        if (karaokeTimelineIdentity == identity && karaokeTimelineTrack == track && karaokeTimeline != null) {
            publishKaraokePosition(browser)
            return
        }
        if (pendingKaraokeIdentity == identity) return
        if (failedKaraokeIdentity == identity &&
            android.os.SystemClock.elapsedRealtime() - failedKaraokeAtMs < KARAOKE_RETRY_AFTER_MS
        ) return

        karaokeTimeline = null
        karaokeTimelineIdentity = identity
        karaokeTimelineTrack = track
        karaokeWindowReplay.reset()
        AutoLog.log("karaoke", "lyrics request track=$track")
        val command = SessionCommand(BridgeProtocol.ACTION_BITCHORD_GET_RIDE_COMPANION_LYRICS, Bundle.EMPTY)
        if (!isAuthorizedBitChordBrowser(browser) || !browser.availableSessionCommands.contains(command)) {
            failKaraokeRequest(identity, "unavailable")
            return
        }
        pendingKaraokeIdentity = identity
        val generation = ++karaokeRequestGeneration
        val args = Bundle().apply { putString(BridgeProtocol.EXTRA_BITCHORD_MEDIA_ID, mediaId) }
        try {
            listen(browser.sendCustomCommand(command, args), { result ->
                if (destroyed || generation != karaokeRequestGeneration ||
                    pendingKaraokeIdentity != identity || libraryBrowser !== browser ||
                    karaokeSubscribers.isEmpty()
                ) return@listen
                pendingKaraokeIdentity = null
                val currentItem = browser.currentMediaItem
                val currentIdentity = currentItem?.mediaId?.let { id ->
                    val currentMetadata = currentItem.mediaMetadata
                    listOf(
                        id,
                        (currentMetadata.title ?: browser.mediaMetadata.title)?.toString().orEmpty(),
                        (currentMetadata.artist ?: browser.mediaMetadata.artist)?.toString().orEmpty(),
                    ).joinToString("\u001f")
                }
                if (currentIdentity != identity || playbackSync.track != track) return@listen
                if (result.resultCode != SessionResult.RESULT_SUCCESS) {
                    failKaraokeRequest(identity, "unavailable")
                    return@listen
                }
                val payload = runCatching {
                    JSONObject(result.extras.getString(BridgeProtocol.EXTRA_BITCHORD_LYRICS_JSON).orEmpty())
                }.getOrNull()
                val lines = payload?.optJSONArray("lines")
                if (payload?.optBoolean("available") != true || payload.optString("mediaId") != mediaId ||
                    lines == null || lines.length() == 0
                ) {
                    failKaraokeRequest(identity, "unavailable")
                    return@listen
                }
                karaokeTimeline = payload
                karaokeTimelineIdentity = identity
                karaokeTimelineTrack = track
                failedKaraokeIdentity = null
                karaokeWindowReplay.reset()
                AutoLog.log("karaoke", "lyrics ready track=$track lines=${lines.length()}")
                publishKaraokePosition(browser)
            }, { error ->
                if (generation != karaokeRequestGeneration || pendingKaraokeIdentity != identity) return@listen
                Log.w(TAG, "BitChord didn't provide timed lyrics to Ride Companion", error)
                AutoLog.log("karaoke", "lyrics error track=${playbackSync.track} ${error.javaClass.simpleName}")
                pendingKaraokeIdentity = null
                failKaraokeRequest(identity, "unavailable")
            })
        } catch (error: Exception) {
            Log.w(TAG, "Couldn't request timed lyrics from BitChord", error)
            AutoLog.log("karaoke", "lyrics request failed track=${playbackSync.track} ${error.javaClass.simpleName}")
            pendingKaraokeIdentity = null
            failKaraokeRequest(identity, "unavailable")
        }
    }

    private fun failKaraokeRequest(identity: String, status: String) {
        AutoLog.log("karaoke", "lyrics unavailable track=${playbackSync.track} status=$status")
        failedKaraokeIdentity = identity
        failedKaraokeAtMs = android.os.SystemClock.elapsedRealtime()
        karaokeTimeline = null
        karaokeWindowReplay.reset()
        publishKaraokeUnavailable(status)
        updateKaraokeClockTicker()
    }

    private fun publishKaraokeUnavailable(status: String) {
        AutoLog.logThrottled(
            "karaoke-unavailable",
            "karaoke",
            "send unavailable track=${playbackSync.track} status=$status",
            3_000L,
        )
        val json = JSONObject()
            .put("kind", "karaoke")
            .put("track", playbackSync.track)
            .put("available", false)
            .put("status", status)
            .put("lineIndex", -1)
            .put("positionMs", 0L)
            .put("isPlaying", false)
            .put("lines", JSONArray())
        sendKaraokePayload(json)
    }

    private fun publishKaraokePosition(browser: Media3Browser) {
        val timeline = karaokeTimeline
        val lines = timeline?.optJSONArray("lines")
        if (timeline == null || lines == null || lines.length() == 0 ||
            karaokeTimelineTrack != playbackSync.track || karaokeSubscribers.isEmpty()
        ) return
        val positionMs = browser.currentPosition.coerceAtLeast(0L)
        var lineIndex = -1
        for (index in 0 until lines.length()) {
            val line = lines.optJSONObject(index) ?: continue
            if (line.optLong("timeMs", Long.MAX_VALUE) <= positionMs) lineIndex = index else break
        }
        val now = android.os.SystemClock.elapsedRealtime()
        val syncAdjustmentMs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            .getInt(BridgeProtocol.KARAOKE_SYNC_ADJUSTMENT_MS, 0)
            .coerceIn(-1_500, 1_500)
        val bleTargets = subscribers.count { it.address in karaokeSubscribers }
        val netTarget = InternetBridgeProtocol.SUBSCRIBER_ID in karaokeSubscribers
        if (karaokeWindowReplay.shouldSend(lineIndex, now)) {
            val window = createKaraokeWindow(lines, lineIndex)
            val snapshot = JSONObject()
                .put("kind", "karaoke")
                .put("track", playbackSync.track)
                .put("available", true)
                .put("lineIndex", lineIndex)
                .put("positionMs", positionMs)
                .put("isPlaying", browser.isPlaying)
                .put("playbackSpeed", browser.playbackParameters.speed.toDouble())
                .put("syncAdjustmentMs", syncAdjustmentMs)
                .put("lines", window)
            AutoLog.log(
                "karaoke",
                "send window track=${playbackSync.track} line=$lineIndex lines=${window.length()} chars=${snapshot.toString().length} ble=$bleTargets net=$netTarget",
            )
            sendKaraokePayload(snapshot)
            karaokeWindowReplay.recordSent(lineIndex, now)
        }
        AutoLog.log(
            "karaoke",
            "send clock track=${playbackSync.track} line=$lineIndex playing=${browser.isPlaying} ble=$bleTargets net=$netTarget",
        )
        sendKaraokePayload(
            JSONObject()
                .put("kind", "karaokeClock")
                .put("track", playbackSync.track)
                .put("lineIndex", lineIndex)
                .put("positionMs", positionMs)
                .put("isPlaying", browser.isPlaying)
                .put("playbackSpeed", browser.playbackParameters.speed.toDouble())
                .put("syncAdjustmentMs", syncAdjustmentMs),
        )
        updateKaraokeClockTicker()
    }

    private fun createKaraokeWindow(lines: JSONArray, lineIndex: Int): JSONArray {
        val output = JSONArray()
        val indexes = when {
            lineIndex < 0 -> 0..minOf(1, lines.length() - 1)
            else -> (lineIndex - 1).coerceAtLeast(0)..(lineIndex + 1).coerceAtMost(lines.length() - 1)
        }
        for (index in indexes) {
            val source = lines.optJSONObject(index) ?: continue
            val line = JSONObject()
                .put("index", index)
                .put("timeMs", source.optLong("timeMs").coerceAtLeast(0L))
                .put("endMs", source.optLong("endMs").coerceAtLeast(0L))
                .put("text", source.optString("text").take(MAX_KARAOKE_LINE_CHARS))
            if (index == lineIndex) {
                val words = JSONArray()
                source.optJSONArray("words")?.let { sourceWords ->
                    for (wordIndex in 0 until minOf(sourceWords.length(), MAX_KARAOKE_WORDS_PER_LINE)) {
                        val sourceWord = sourceWords.optJSONObject(wordIndex) ?: continue
                        val word = JSONObject()
                            .put("startMs", sourceWord.optLong("startMs").coerceAtLeast(0L))
                            .put("endMs", sourceWord.optLong("endMs").coerceAtLeast(0L))
                            .put("text", sourceWord.optString("text").take(MAX_KARAOKE_WORD_CHARS))
                        val syllables = JSONArray()
                        sourceWord.optJSONArray("syllables")?.let { sourceSyllables ->
                            for (syllableIndex in 0 until minOf(sourceSyllables.length(), MAX_KARAOKE_SYLLABLES_PER_WORD)) {
                                val syllable = sourceSyllables.optJSONObject(syllableIndex) ?: continue
                                syllables.put(
                                    JSONObject()
                                        .put("startMs", syllable.optLong("startMs").coerceAtLeast(0L))
                                        .put("endMs", syllable.optLong("endMs").coerceAtLeast(0L))
                                        .put("startChar", syllable.optInt("startChar").coerceAtLeast(0))
                                        .put("endChar", syllable.optInt("endChar").coerceAtLeast(0)),
                                )
                            }
                        }
                        word.put("syllables", syllables)
                        words.put(word)
                    }
                }
                line.put("words", words)
            }
            output.put(line)
        }
        val current = (0 until output.length()).mapNotNull(output::optJSONObject)
            .firstOrNull { it.optInt("index") == lineIndex }
        val payload = JSONObject().put("lines", output)
        if (payload.toString().toByteArray(StandardCharsets.UTF_8).size > MAX_KARAOKE_SEGMENT_BYTES) {
            current?.remove("words")
        }
        if (payload.toString().toByteArray(StandardCharsets.UTF_8).size > MAX_KARAOKE_SEGMENT_BYTES && output.length() > 1) {
            val keep = JSONArray()
            current?.let(keep::put)
            if (keep.length() == 0) keep.put(output.optJSONObject(0))
            return keep
        }
        return output
    }

    private fun sendKaraokePayload(json: JSONObject) {
        if (destroyed) return
        val bytes = json.toString().toByteArray(StandardCharsets.UTF_8)
        val devices = subscribers.filter { it.address in karaokeSubscribers }
        devices.forEach { device -> if (subscribers.contains(device)) sendStatePayload(device, bytes) }
        if (InternetBridgeProtocol.SUBSCRIBER_ID in karaokeSubscribers) internetBridge?.sendPayloadBytes(bytes)
    }

    private fun updateKaraokeClockTicker() {
        handler.removeCallbacks(karaokeClockTick)
        val browser = libraryBrowser
        if (!destroyed && karaokeSubscribers.isNotEmpty() && isBitChordBrowserPlaybackReady(browser) &&
            checkNotNull(browser).isPlaying && karaokeTimeline != null
        ) handler.postDelayed(karaokeClockTick, KARAOKE_CLOCK_INTERVAL_MS)
    }

    private fun stopKaraokeClockTicker() {
        handler.removeCallbacks(karaokeClockTick)
    }

    private fun removeKaraokeSubscriber(address: String) {
        karaokeSubscribers.remove(address)
        AutoLog.log("karaoke", "subscriber removed; remaining=${karaokeSubscribers.size}")
        if (karaokeSubscribers.isEmpty()) {
            // Invalidate a Media3 request that could otherwise finish while
            // no tablet is subscribed and leave a stale pending marker behind.
            pendingKaraokeIdentity = null
            karaokeRequestGeneration++
            karaokeWindowReplay.reset()
            stopKaraokeClockTicker()
        } else {
            updateKaraokeClockTicker()
        }
    }

    private fun browserPlaybackArtwork(item: Media3Item?, browser: Media3Browser): String? {
        if (!isBitChordBrowserPlaybackReady(browser) || item == null) {
            clearMedia3PlaybackArtwork()
            return null
        }
        val metadata = item.mediaMetadata
        val artworkData = metadata.artworkData
        val artworkUri = metadata.artworkUri?.toString().orEmpty().take(MAX_ARTWORK_URI_KEY_CHARS)
        val sourceKey = listOf(
            item.mediaId.take(MAX_NATIVE_MEDIA_ID_CHARS),
            artworkUri,
            artworkData?.size?.toString().orEmpty(),
            artworkData?.let(System::identityHashCode)?.toString().orEmpty(),
        ).joinToString("\u001f")
        if (sourceKey != media3PlaybackArtworkSourceKey) {
            clearMedia3PlaybackArtwork()
            media3PlaybackArtworkSourceKey = sourceKey
        }
        if (media3PlaybackArtworkCacheKey == sourceKey) return media3PlaybackArtwork
        if (media3PlaybackArtworkPendingKey == sourceKey) return null
        if (media3PlaybackArtworkAttemptedKey == sourceKey &&
            (media3PlaybackArtworkRetryCount > PLAYBACK_ARTWORK_RETRY_DELAYS_MS.size ||
                android.os.SystemClock.elapsedRealtime() < media3PlaybackArtworkRetryAtMs)
        ) return null
        if (artworkData == null && metadata.artworkUri == null) {
            media3PlaybackArtworkAttemptedKey = sourceKey
            media3PlaybackArtworkRetryCount = PLAYBACK_ARTWORK_RETRY_DELAYS_MS.size + 1
            return null
        }

        media3PlaybackArtworkPendingKey = sourceKey
        val generation = media3PlaybackArtworkGeneration
        try {
            artworkExecutor.execute {
                val encoded = runCatching { encodeArtwork(item) }
                    .onFailure { Log.w(TAG, "Couldn't encode BitChord now-playing artwork", it) }
                    .getOrNull()
                handler.post {
                    if (destroyed || generation != media3PlaybackArtworkGeneration ||
                        libraryBrowser !== browser || !isBitChordBrowserPlaybackReady(browser) ||
                        media3PlaybackArtworkSourceKey != sourceKey
                    ) return@post
                    media3PlaybackArtworkPendingKey = null
                    media3PlaybackArtworkAttemptedKey = sourceKey
                    media3PlaybackArtwork = encoded
                    if (encoded != null) {
                        media3PlaybackArtworkRetryRunnable?.let(handler::removeCallbacks)
                        media3PlaybackArtworkRetryRunnable = null
                        media3PlaybackArtworkCacheKey = sourceKey
                        media3PlaybackArtworkRetryCount = 0
                        media3PlaybackArtworkRetryAtMs = 0L
                    } else {
                        scheduleMedia3PlaybackArtworkRetry(browser, sourceKey, generation)
                    }
                    publishBrowserPlayback(browser)
                }
            }
        } catch (_: RejectedExecutionException) {
            media3PlaybackArtworkPendingKey = null
            media3PlaybackArtworkAttemptedKey = sourceKey
            scheduleMedia3PlaybackArtworkRetry(browser, sourceKey, generation)
        }
        return null
    }

    private fun scheduleMedia3PlaybackArtworkRetry(browser: Media3Browser, sourceKey: String, generation: Int) {
        media3PlaybackArtworkRetryCount++
        val delayIndex = media3PlaybackArtworkRetryCount - 1
        if (delayIndex !in PLAYBACK_ARTWORK_RETRY_DELAYS_MS.indices) return
        lateinit var retry: Runnable
        retry = Runnable {
            if (media3PlaybackArtworkRetryRunnable !== retry || destroyed ||
                generation != media3PlaybackArtworkGeneration ||
                media3PlaybackArtworkSourceKey != sourceKey ||
                libraryBrowser !== browser || !isBitChordBrowserPlaybackReady(browser)
            ) return@Runnable
            media3PlaybackArtworkRetryRunnable = null
            publishBrowserPlayback(browser)
        }
        media3PlaybackArtworkRetryAtMs = android.os.SystemClock.elapsedRealtime() + PLAYBACK_ARTWORK_RETRY_DELAYS_MS[delayIndex]
        media3PlaybackArtworkRetryRunnable = retry
        handler.postDelayed(retry, PLAYBACK_ARTWORK_RETRY_DELAYS_MS[delayIndex])
    }

    private fun clearMedia3PlaybackArtwork() {
        media3PlaybackArtworkRetryRunnable?.let(handler::removeCallbacks)
        media3PlaybackArtworkRetryRunnable = null
        media3PlaybackArtworkGeneration++
        media3PlaybackArtworkSourceKey = null
        media3PlaybackArtworkCacheKey = null
        media3PlaybackArtwork = null
        media3PlaybackArtworkPendingKey = null
        media3PlaybackArtworkAttemptedKey = null
        media3PlaybackArtworkRetryCount = 0
        media3PlaybackArtworkRetryAtMs = 0L
    }

    private fun clearNativeCatalogItems() {
        nativeCatalogItems.clear()
        nativeCatalogIds.clear()
        nativeCatalogWireIds.clear()
    }

    private fun rememberNativeMediaId(mediaId: String): String? {
        if (mediaId.isBlank() || mediaId.length > MAX_NATIVE_MEDIA_ID_CHARS) return null
        nativeCatalogWireIds[mediaId]?.let { existingWireId ->
            nativeCatalogIds.remove(existingWireId)
            nativeCatalogIds[existingWireId] = mediaId
            return existingWireId
        }

        val primaryId = if (canUseNativeMediaIdDirectly(mediaId)) {
            mediaId
        } else {
            hashedWireMediaId("SHA-256", mediaId)
        }
        val primaryOwner = nativeCatalogIds[primaryId]
        val wireId = if (primaryOwner != null && primaryOwner != mediaId) {
            hashedWireMediaId("SHA-512", mediaId)
        } else {
            primaryId
        }
        val existingOwner = nativeCatalogIds[wireId]
        if (existingOwner != null && existingOwner != mediaId) {
            Log.w(TAG, "Skipping a BitChord item whose bounded ID collided with another item")
            return null
        }
        nativeCatalogIds.remove(wireId)
        nativeCatalogIds[wireId] = mediaId
        nativeCatalogWireIds[mediaId] = wireId
        trimNativeCatalogIdCache()
        return wireId
    }

    private fun hashedWireMediaId(algorithm: String, mediaId: String): String {
        val digest = MessageDigest.getInstance(algorithm).digest(mediaId.toByteArray(StandardCharsets.UTF_8))
        return (if (algorithm == "SHA-512") "rc2_" else "rc_") +
            Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun trimNativeCatalogIdCache() {
        while (nativeCatalogIds.size > MAX_CACHED_NATIVE_ID_MAPPINGS) {
            val oldestWireId = nativeCatalogIds.keys.firstOrNull() ?: break
            val oldMediaId = nativeCatalogIds.remove(oldestWireId) ?: continue
            nativeCatalogWireIds.remove(oldMediaId)
            nativeCatalogItems.remove(oldestWireId)
        }
    }

    private fun trimNativeCatalogItemCache() {
        while (nativeCatalogItems.size > MAX_CACHED_NATIVE_ITEMS) {
            val oldestWireId = nativeCatalogItems.keys.firstOrNull() ?: break
            nativeCatalogItems.remove(oldestWireId)
            val oldMediaId = nativeCatalogIds.remove(oldestWireId) ?: continue
            nativeCatalogWireIds.remove(oldMediaId)
        }
    }

    private fun resolveNativeMediaId(wireId: String): String? =
        nativeCatalogIds[wireId] ?: wireId.takeIf {
            canUseNativeMediaIdDirectly(it)
        }

    private fun canUseNativeMediaIdDirectly(mediaId: String): Boolean =
        mediaId.length <= MAX_WIRE_MEDIA_ID_CHARS &&
            mediaId != "__root__" &&
            !mediaId.startsWith("search:") &&
            !mediaId.startsWith("rc_") &&
            !mediaId.startsWith("rc2_")

    private fun publishPlayback() {
        val controller = currentController?.takeIf { it.packageName in BridgeProtocol.BITCHORD_PACKAGES }
        val browser = libraryBrowser
        if (isBitChordBrowserPlaybackReady(browser) && (browser?.currentMediaItem != null || controller == null)) {
            publishBrowserPlayback(checkNotNull(browser))
            return
        }
        val metadata = controller?.metadata ?: currentMetadata
        val state = controller?.playbackState
        val playbackError = state?.state == android.media.session.PlaybackState.STATE_ERROR
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        val mediaId = metadata?.getString(MediaMetadata.METADATA_KEY_MEDIA_ID).orEmpty()
        val artwork = encodePlaybackArtwork(metadata)
            ?: RideMediaListener.currentMusicArtwork(mediaId)
        val json = JSONObject()
            .put("kind", "player")
            .put("connected", pairedAddresses.isNotEmpty())
            .put("available", controller != null)
            .put("title", title.take(160))
            .put("artist", artist.take(120))
            .put("isPlaying", state?.state == android.media.session.PlaybackState.STATE_PLAYING)
            .put("playbackError", playbackError)
        if (playbackError) json.put("playbackIssue", "This song couldn't play. Try another selection.")
        sendPlayback(json, metadata?.getString(MediaMetadata.METADATA_KEY_MEDIA_ID), artwork)
    }

    private fun encodePlaybackArtwork(metadata: MediaMetadata?): String? {
        if (metadata == null) {
            clearPlaybackArtwork()
            return null
        }
        val key = playbackArtworkKey(metadata) ?: return null
        if (key == playbackArtworkCacheKey && (playbackArtworkCache != null ||
                android.os.SystemClock.elapsedRealtime() < playbackArtworkRetryAtMs)
        ) return playbackArtworkCache
        if (key == playbackArtworkPendingKey) return null
        // A new track or new image invalidates both completed and queued covers.
        clearPlaybackArtwork()

        val source = listOf(
            MediaMetadata.METADATA_KEY_ALBUM_ART,
            MediaMetadata.METADATA_KEY_ART,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON,
        ).firstNotNullOfOrNull { artKey ->
            runCatching { metadata.getBitmap(artKey) }.getOrNull()
        }
        val artworkUri = listOf(
            MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
            MediaMetadata.METADATA_KEY_ART_URI,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI,
        ).firstNotNullOfOrNull { artKey -> metadata.getString(artKey)?.takeIf(String::isNotBlank) }
        if (source == null && artworkUri.isNullOrBlank()) {
            playbackArtworkCacheKey = key
            playbackArtworkCache = null
            playbackArtworkRetryAtMs = android.os.SystemClock.elapsedRealtime() + PLAYBACK_ARTWORK_RETRY_MS
            return null
        }

        playbackArtworkPendingKey = key
        val generation = playbackArtworkGeneration
        try {
            artworkExecutor.execute {
                val bitmap = source ?: artworkUri?.let(::decodePlaybackArtworkUri)
                val encoded = runCatching { bitmap?.let(::encodePlaybackBitmap) }.getOrNull()
                if (bitmap !== source) bitmap?.recycle()
                handler.post {
                    if (destroyed || generation != playbackArtworkGeneration ||
                        playbackArtworkKey(currentMetadata) != key
                    ) return@post
                    playbackArtworkPendingKey = null
                    playbackArtworkCacheKey = key
                    playbackArtworkCache = encoded
                    playbackArtworkRetryAtMs = android.os.SystemClock.elapsedRealtime() + PLAYBACK_ARTWORK_RETRY_MS
                    publishPlayback()
                }
            }
        } catch (_: RejectedExecutionException) {
            playbackArtworkPendingKey = null
            playbackArtworkCacheKey = key
            playbackArtworkCache = null
            playbackArtworkRetryAtMs = android.os.SystemClock.elapsedRealtime() + PLAYBACK_ARTWORK_RETRY_MS
        }
        return null
    }

    private fun playbackArtworkKey(metadata: MediaMetadata?): String? = metadata?.let {
        listOf(
            it.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
            it.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
            it.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty(),
            it.getString(MediaMetadata.METADATA_KEY_MEDIA_ID).orEmpty(),
            listOf(MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON)
                .firstNotNullOfOrNull { artKey -> runCatching { it.getBitmap(artKey)?.generationId }.getOrNull() }
                ?.toString().orEmpty(),
            listOf(MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_ART_URI, MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
                .firstNotNullOfOrNull { artKey -> it.getString(artKey)?.takeIf(String::isNotBlank) }.orEmpty(),
        ).joinToString("\u001f")
    }

    private fun clearPlaybackArtwork() {
        playbackArtworkCacheKey = null
        playbackArtworkCache = null
        playbackArtworkPendingKey = null
        playbackArtworkRetryAtMs = 0L
        playbackArtworkGeneration++
    }

    private fun decodePlaybackArtworkUri(uriText: String): Bitmap? {
        val uri = runCatching { Uri.parse(uriText) }.getOrNull() ?: return null
        if (uri.scheme !in setOf("content", "file", "android.resource")) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outWidth > 8192 || bounds.outHeight > 8192) return null
            var sampleSize = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= NowPlayingArtworkEncoder.TARGET_EDGE) {
                sampleSize *= 2
            }
            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.RGB_565
                    inScaled = false
                })
            }
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun encodePlaybackBitmap(source: Bitmap): String? = NowPlayingArtworkEncoder.encode(source)

    private fun notifyPassengerRequest(requestId: String, request: String): Pair<Boolean, String> {
        if (request.isBlank()) return false to "The request was empty."
        if (requestId.isBlank()) return false to "The request could not be identified."
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false to "Enable notifications on the phone to receive passenger requests."
        }
        val manager = getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled() || (Build.VERSION.SDK_INT >= 26 &&
                manager.getNotificationChannel(REQUEST_CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE)) {
            return false to "Passenger request notifications are turned off on the phone."
        }
        val notificationId = nextRequestNotificationId++
        val notification = passengerRequestNotification(notificationId, requestId, request)
        try {
            manager.notify(notificationId, notification)
            return true to "Driver notification posted."
        } catch (_: SecurityException) {
            return false to "Enable notifications on the phone to receive passenger requests."
        }
    }

    private fun passengerRequestNotification(
        notificationId: Int,
        requestId: String,
        request: String,
        driverReply: String? = null,
    ): Notification {
        val driver = Person.Builder().setName("Ride Companion").setKey("ride-companion-driver").build()
        val passenger = Person.Builder().setName("Passenger").setKey("passenger-$requestId").build()
        val style = NotificationCompat.MessagingStyle(driver)
            .setConversationTitle("Passenger request")
            .addMessage(NotificationCompat.MessagingStyle.Message(request.take(160), System.currentTimeMillis(), passenger))
        driverReply?.takeIf(String::isNotBlank)?.let { reply ->
            style.addMessage(NotificationCompat.MessagingStyle.Message(reply.take(MAX_DRIVER_REPLY_LENGTH), System.currentTimeMillis(), driver))
        }

        val replyIntent = Intent(this, PixelBridgeService::class.java)
            .setAction(ACTION_PASSENGER_REPLY)
            .putExtra(EXTRA_PASSENGER_REQUEST_ID, requestId)
            .putExtra(EXTRA_PASSENGER_REQUEST_TEXT, request.take(160))
            .putExtra(EXTRA_PASSENGER_NOTIFICATION_ID, notificationId)
        val replyPendingIntent = PendingIntent.getService(
            this,
            notificationId * 2,
            replyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        val replyInput = RemoteInput.Builder(EXTRA_REMOTE_REPLY)
            .setLabel("Reply to passenger")
            .build()
        val replyAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_send,
            "Reply",
            replyPendingIntent,
        )
            .addRemoteInput(replyInput)
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .setShowsUserInterface(false)
            .setAllowGeneratedReplies(true)
            .build()

        val markReadIntent = Intent(this, PixelBridgeService::class.java)
            .setAction(ACTION_MARK_PASSENGER_REQUEST_READ)
            .putExtra(EXTRA_PASSENGER_NOTIFICATION_ID, notificationId)
        val markReadPendingIntent = PendingIntent.getService(
            this,
            notificationId * 2 + 1,
            markReadIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val markReadAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_view,
            "Mark as read",
            markReadPendingIntent,
        )
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ)
            .setShowsUserInterface(false)
            .build()

        return NotificationCompat.Builder(this, REQUEST_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("Passenger request")
            .setContentText(request.take(160))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setStyle(style)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setVibrate(longArrayOf(0, 250, 120, 250))
            .addAction(replyAction)
            .addInvisibleAction(markReadAction)
            .build()
    }

    private fun handlePassengerReply(intent: Intent) {
        val requestId = intent.getStringExtra(EXTRA_PASSENGER_REQUEST_ID).orEmpty().take(48)
        val reply = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(EXTRA_REMOTE_REPLY)
            ?.toString()
            ?.trim()
            ?.take(MAX_DRIVER_REPLY_LENGTH)
            .orEmpty()
        if (requestId.isBlank() || reply.isBlank()) return

        publish(JSONObject()
            .put("kind", "driverReply")
            .put("requestId", requestId)
            .put("message", reply))

        val notificationId = intent.getIntExtra(EXTRA_PASSENGER_NOTIFICATION_ID, -1)
        val originalRequest = intent.getStringExtra(EXTRA_PASSENGER_REQUEST_TEXT).orEmpty()
        if (notificationId >= REQUEST_NOTIFICATION_ID && originalRequest.isNotBlank()) {
            runCatching {
                getSystemService(NotificationManager::class.java).notify(
                    notificationId,
                    passengerRequestNotification(notificationId, requestId, originalRequest, reply),
                )
            }.onFailure { Log.w(TAG, "Couldn't update passenger request notification", it) }
        }
    }

    private fun markPassengerRequestRead(intent: Intent) {
        val notificationId = intent.getIntExtra(EXTRA_PASSENGER_NOTIFICATION_ID, -1)
        if (notificationId >= REQUEST_NOTIFICATION_ID) {
            getSystemService(NotificationManager::class.java).cancel(notificationId)
        }
    }

    private fun publishCatalog(catalog: JSONObject, requestId: String) {
        if (!isCurrentCatalogRequest(requestId)) return
        publish(catalog.put("requestId", requestId.take(48)))
    }

    private fun publishError(message: String, requestId: String? = null) {
        if (!requestId.isNullOrBlank() && !isCurrentCatalogRequest(requestId)) return
        publish(JSONObject().put("kind", "error").put("message", message).apply {
            requestId?.takeIf { it.isNotBlank() }?.let { put("requestId", it.take(48)) }
        })
    }

    private fun beginCatalogRequest(requestId: String) {
        activeCatalogRequestId = requestId.takeIf(String::isNotBlank)
        if (activeNativeSearchPage?.requestId != requestId) activeNativeSearchPage = null
        discardStaleCatalogNotifications(requestId)
        val staleQueries = pendingNativeSearches.filterValues { it.requestId != requestId }.keys.toList()
        staleQueries.forEach { query ->
            pendingNativeSearches.remove(query)
            nativeSearchTimeouts.remove(query)?.let(handler::removeCallbacks)
        }
    }

    private fun cancelCatalogRequest() {
        activeCatalogRequestId = null
        activeCatalogParentId = null
        activeNativeSearchPage = null
        discardStaleCatalogNotifications(null)
        pendingNativeSearches.clear()
        nativeSearchTimeouts.values.forEach(handler::removeCallbacks)
        nativeSearchTimeouts.clear()
    }

    private fun isCurrentCatalogRequest(requestId: String): Boolean =
        !destroyed && requestId.isNotBlank() && requestId == activeCatalogRequestId

    private fun publish(json: JSONObject) {
        if (destroyed) return
        var state = json
        var bytes = state.toString().toByteArray(StandardCharsets.UTF_8)
        if (state.optString("kind") == "catalogArtwork") {
            // Artwork is a follow-up event, not the saved catalog snapshot.
            // Sending the snapshot here would silently discard the cover data.
            subscribers.toList().forEach { device ->
                if (subscribers.contains(device)) sendStatePayload(device, bytes)
            }
            internetBridge?.sendPayloadBytes(bytes)
            return
        }
        if (state.optString("kind") == "catalog") {
            val items = state.optJSONArray("items")
            while (bytes.size > MAX_STATE_BYTES && items != null && items.length() > 1) {
                items.remove(items.length() - 1)
                state.put("pageSize", items.length()).put("hasMore", true)
                bytes = state.toString().toByteArray(StandardCharsets.UTF_8)
            }
            if (bytes.size > MAX_STATE_BYTES) {
                state = JSONObject().put("kind", "error").put("message", "BitChord returned too many results to display. Try a shorter search.")
                bytes = state.toString().toByteArray(StandardCharsets.UTF_8)
            }
        }
        if (state.optString("kind") != "catalogArtwork") {
            lastCatalogState = state
            if (bytes.size <= MAX_NOTIFICATION_BYTES) stateCharacteristic?.value = bytes
        }
        subscribers.toList().forEach(::sendState)
        internetBridge?.sendPayloadBytes(bytes)
    }

    private fun currentStateBytes() = lastCatalogState.toString().toByteArray(StandardCharsets.UTF_8)

    private fun maybeAutoRefreshWeather() {
        if (destroyed || weatherRefreshInFlight) return
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val autoLocation = prefs.getBoolean("weather_auto_location", true)
        val city = prefs.getString("weather_city", "").orEmpty().trim()
        val latitude = prefs.getString("weather_latitude", "").orEmpty().toDoubleOrNull()
        val longitude = prefs.getString("weather_longitude", "").orEmpty().toDoubleOrNull()
        val hasCoordinates = latitude != null && longitude != null &&
            WeatherLocationResolver.isValidCoordinates(latitude, longitude)
        if (!autoLocation && city.isBlank()) return
        if (autoLocation && !hasCoordinates && city.isBlank()) return
        val providerFresh = prefs.getString("weather_provider", "") == WeatherClient.PROVIDER_ID
        val hourlyMissing = prefs.getString("weather_hourly", "").orEmpty().isBlank()
        if (providerFresh && !hourlyMissing && !WeatherClient.shouldAutoRefresh(
                prefs.getLong("weather_updated_at", 0L),
                prefs.getLong("weather_expires_at", 0L),
            )
        ) return
        val now = System.currentTimeMillis()
        if (lastWeatherAttemptAtMs > 0L && now >= lastWeatherAttemptAtMs &&
            now - lastWeatherAttemptAtMs < WEATHER_RETRY_DELAY_MS
        ) return
        lastWeatherAttemptAtMs = now
        weatherRefreshInFlight = true
        try {
            weatherExecutor.execute {
                try {
                    if (destroyed) return@execute
                    val current = when {
                        autoLocation && hasCoordinates -> WeatherClient.forecastForCoordinates(
                            latitude!!,
                            longitude!!,
                            prefs.getString("weather_location_area", "").orEmpty(),
                        )
                        city.isNotBlank() -> {
                            val place = WeatherLocationResolver.geocodeCity(this, city)
                            WeatherClient.forecastForCoordinates(place.latitude, place.longitude, place.area)
                        }
                        else -> return@execute
                    }
                    if (destroyed) return@execute
                    val area = current.optString("area")
                    val summary = current.optString("summary")
                    val tip = current.optString("tip")
                    val updatedAt = current.optLong("updatedAt", System.currentTimeMillis())
                    val forecastJson = WeatherClient.encodeForecast(current.optJSONArray("forecast"))
                    val hourlyJson = WeatherClient.encodeHourly(current.optJSONArray("hourly"))
                    prefs.edit()
                        .putString("weather_area", area)
                        .putString("weather_summary", summary)
                        .putString("weather_tip", tip)
                        .putString("weather_forecast", forecastJson)
                        .putString("weather_hourly", hourlyJson)
                        .putString("weather_provider", WeatherClient.PROVIDER_ID)
                        .putLong("weather_updated_at", updatedAt)
                        .putLong("weather_expires_at", current.optLong("expiresAt", 0L))
                        .apply()
                    AutoLog.log(
                        "weather",
                        "auto refresh ok days=${WeatherClient.parseForecastDays(forecastJson).size} hours=${WeatherClient.parseForecastHours(hourlyJson).size}",
                    )
                } catch (error: Exception) {
                    AutoLog.logThrottled(
                        "weather-auto-fail",
                        "weather",
                        "auto refresh failed: ${error.message ?: error::class.java.simpleName}",
                    )
                } finally {
                    weatherRefreshInFlight = false
                }
            }
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            weatherRefreshInFlight = false
        }
    }

    private fun currentPassengerInfoBytes(): ByteArray {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val weatherUpdatedAt = prefs.getLong("weather_updated_at", 0L)
        val weatherFresh = prefs.getString("weather_provider", "") == WeatherClient.PROVIDER_ID &&
            WeatherClient.isCurrentConditionsFresh(weatherUpdatedAt)
        val weatherForecast = if (weatherFresh) prefs.getString("weather_forecast", "").orEmpty().take(MAX_WEATHER_FORECAST_CHARS) else ""
        val weatherHourly = if (weatherFresh) prefs.getString("weather_hourly", "").orEmpty().take(MAX_WEATHER_FORECAST_CHARS) else ""
        val json = JSONObject()
            .put("kind", "passengerInfo")
            .put(AppVersionHandshake.KEY_APP_VERSION_NAME, BuildConfig.VERSION_NAME)
            .put(AppVersionHandshake.KEY_APP_VERSION_CODE, BuildConfig.VERSION_CODE)
            .put("riderName", PassengerName.normalizeFirstName(
                prefs.getString("current_rider_name", "").orEmpty(),
            ).orEmpty())
            .put("riderNameRevision", prefs.getLong(PREF_RIDER_NAME_REVISION, 0L))
            .put("driverName", prefs.getString("driver_display_name", "Your driver").orEmpty().take(MAX_PROFILE_NAME_CHARS))
            .put("driverNote", prefs.getString("driver_note", "Happy to help with bags or a local recommendation.").orEmpty().take(MAX_PROFILE_TEXT_CHARS))
            .put("driverFavorite", prefs.getString("driver_favorite", "Add a favorite spot").orEmpty().take(MAX_PROFILE_TEXT_CHARS))
            .put("driver_hometown", prefs.getString("driver_hometown", "").orEmpty().take(MAX_PROFILE_TEXT_CHARS))
            .put("driver_favorite_food", prefs.getString("driver_favorite_food", "").orEmpty().take(MAX_PROFILE_TEXT_CHARS))
            .put("driver_hobby", prefs.getString("driver_hobby", "").orEmpty().take(MAX_PROFILE_TEXT_CHARS))
            .put("driver_favorite_team", prefs.getString("driver_favorite_team", "").orEmpty().take(MAX_PROFILE_TEXT_CHARS))
            .put("driver_ask_about", prefs.getString("driver_ask_about", "").orEmpty().take(MAX_PROFILE_TEXT_CHARS))
            .put("driver_tip_goal", prefs.getString("driver_tip_goal", "").orEmpty().take(MAX_PROFILE_TEXT_CHARS))
            .put("driver_tip_venmo", prefs.getString("driver_tip_venmo", "").orEmpty().take(160))
            .put("driver_tip_cashapp", prefs.getString("driver_tip_cashapp", "").orEmpty().take(160))
            .put("driver_tip_zelle", prefs.getString("driver_tip_zelle", "").orEmpty().take(160))
            .put("driver_tip_paypal", prefs.getString("driver_tip_paypal", "").orEmpty().take(160))
            .put("driver_tip_other", prefs.getString("driver_tip_other", "").orEmpty().take(160))
            .put("steadlaneRide", prefs.getString(SteadlaneRideSupport.PREF_STEADLANE_RIDE, "").orEmpty().take(4096))
            .put("weatherArea", if (weatherFresh) prefs.getString("weather_area", "").orEmpty().take(48) else "")
            .put("weatherSummary", if (weatherFresh) prefs.getString("weather_summary", "").orEmpty().take(60) else "")
            .put("weatherTip", if (weatherFresh) prefs.getString("weather_tip", "").orEmpty().take(90) else "")
            .put("weatherForecast", weatherForecast)
            .put("weatherHourly", weatherHourly)
            .put("weatherUpdatedAt", if (weatherFresh) weatherUpdatedAt else 0L)
        return boundedNotificationBytes(
            json,
            listOf(
                "weatherHourly", "weatherForecast", "weatherTip", "weatherSummary", "weatherArea", "weatherUpdatedAt", "driverNote", "driverFavorite", "driverName",
                "driver_tip_goal", "driver_tip_other", "driver_tip_paypal", "driver_tip_zelle", "driver_tip_cashapp", "driver_tip_venmo",
                "driver_ask_about", "driver_favorite_team", "driver_favorite_food", "driver_hobby", "driver_hometown",
                "steadlaneRide",
            ),
            maxBytes = MAX_STATE_BYTES,
        )
    }

    private fun currentDriverPhotoBytes(): ByteArray {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val photoData = prefs
            .getString("driver_profile_photo_data", "").orEmpty()
            .takeIf { it.length <= MAX_PROFILE_PHOTO_BASE64_CHARS }
            .orEmpty()
        return JSONObject()
            .put("kind", "driverPhoto")
            .put("photoData", photoData)
            .put("removed", prefs.getBoolean("driver_profile_photo_removed", false))
            .toString()
            .toByteArray(StandardCharsets.UTF_8)
    }

    private fun currentMusicPicksBytes(): ByteArray {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val picks = JSONArray()
        for (index in 1..3) {
            val defaultLabel = when (index) { 1 -> "Road trip"; 2 -> "Relaxed"; else -> "Throwbacks" }
            val defaultQuery = when (index) { 1 -> "road trip playlist"; 2 -> "relaxing music"; else -> "throwback hits" }
            val label = prefs.getString("music_pick_${index}_label", defaultLabel).orEmpty().trim().take(18)
            val query = prefs.getString("music_pick_${index}_query", defaultQuery).orEmpty().trim().take(36)
            if (label.isNotBlank() && query.isNotBlank()) picks.put(JSONObject().put("label", label).put("query", query))
        }
        return boundedNotificationBytes(JSONObject().put("kind", "musicPicks").put("picks", picks), emptyList())
    }

    private fun currentLocalGuideBytes(): ByteArray {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val items = JSONArray()
        val firstName = prefs.getString("driver_favorite", "Add a favorite spot").orEmpty().trim()
        if (firstName.isNotBlank() && firstName != "Add a favorite spot") {
            items.put(JSONObject().put("title", firstName.take(28)).put("detail", ""))
        }
        for (index in 2..3) {
            val title = prefs.getString("local_pick_${index}_title", "").orEmpty().trim()
            val detail = prefs.getString("local_pick_${index}_note", "").orEmpty().trim()
            if (title.isNotBlank()) items.put(JSONObject().put("title", title.take(28)).put("detail", detail.take(60)))
        }
        return boundedNotificationBytes(JSONObject().put("kind", "localGuide").put("items", items), emptyList())
    }

    private fun boundedNotificationBytes(
        json: JSONObject,
        trimKeys: List<String>,
        maxBytes: Int = MAX_NOTIFICATION_BYTES,
    ): ByteArray {
        val byteLimit = maxBytes.coerceIn(1, MAX_STATE_BYTES)
        var bytes = json.toString().toByteArray(StandardCharsets.UTF_8)
        for (key in trimKeys) {
            var value = json.optString(key)
            while (bytes.size > byteLimit && value.isNotEmpty()) {
                val dropCount = minOf(8, value.codePointCount(0, value.length))
                value = value.substring(0, value.offsetByCodePoints(value.length, -dropCount))
                json.put(key, value)
                bytes = json.toString().toByteArray(StandardCharsets.UTF_8)
            }
        }
        val nestedArray = json.optJSONArray("items") ?: json.optJSONArray("picks")
        val nestedTextKeys = listOf("detail", "query", "label", "title")
        var changed = true
        while (bytes.size > byteLimit && nestedArray != null && changed) {
            changed = false
            for (index in nestedArray.length() - 1 downTo 0) {
                val item = nestedArray.optJSONObject(index) ?: continue
                val key = nestedTextKeys.firstOrNull { item.optString(it).length > 4 } ?: continue
                val value = item.optString(key)
                item.put(key, value.dropLast(minOf(4, value.length)))
                nestedArray.put(index, item)
                bytes = json.toString().toByteArray(StandardCharsets.UTF_8)
                changed = true
                break
            }
        }
        while (bytes.size > byteLimit && nestedArray != null && nestedArray.length() > 0) {
            nestedArray.remove(nestedArray.length() - 1)
            bytes = json.toString().toByteArray(StandardCharsets.UTF_8)
        }
        return if (bytes.size <= byteLimit) bytes else
            JSONObject().put("kind", json.optString("kind")).toString().toByteArray(StandardCharsets.UTF_8)
    }

    private fun publishPassengerInfo() {
        val devices = subscribers.toList()
        devices.forEach(::sendPassengerInfo)
        internetBridge?.sendPayloadBytes(currentPassengerInfoBytes())
    }

    private fun publishDriverPhoto() {
        val bytes = currentDriverPhotoBytes()
        subscribers.toList().forEach { device ->
            if (subscribers.contains(device)) sendStatePayload(device, bytes)
        }
        internetBridge?.sendPayloadBytes(bytes)
    }

    private fun internetHandshakeBytes(): ByteArray? {
        val credentials = InternetBridgeCredentialsStore.loadOrCreate(
            this,
            BuildConfig.MUSIC_REMOTE_RELAY_URL,
        ) ?: return null
        return InternetBridgeProtocol.encodeHandshake(credentials)
            .toString()
            .toByteArray(StandardCharsets.UTF_8)
    }

    private fun sendPassengerInfo(device: BluetoothDevice) {
        if (!subscribers.contains(device)) return
        // Share the internet bridge room over the authenticated Bluetooth link.
        internetHandshakeBytes()?.let { sendStatePayload(device, it) }
        sendStatePayload(device, currentPassengerInfoBytes())
        handler.postDelayed({ if (subscribers.contains(device)) sendStatePayload(device, currentMusicPicksBytes()) }, 260)
        handler.postDelayed({ if (subscribers.contains(device)) sendStatePayload(device, currentLocalGuideBytes()) }, 520)
        handler.postDelayed({ if (subscribers.contains(device)) sendStatePayload(device, currentDriverPhotoBytes()) }, 780)
    }

    private fun sendState(device: BluetoothDevice) {
        if (!isPaired(device)) return
        sendStatePayload(device, currentStateBytes())
    }

    private fun sendStatePayload(device: BluetoothDevice, bytes: ByteArray) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            val payloadCopy = bytes.copyOf()
            handler.post { sendStatePayload(device, payloadCopy) }
            return
        }
        if (!isPaired(device)) return
        if (stateCharacteristic == null) return
        val queue = notificationQueues.getOrPut(device.address) { ArrayDeque() }
        val payload = runCatching { JSONObject(String(bytes, StandardCharsets.UTF_8)) }.getOrNull()
        val kind = payload?.optString("kind").orEmpty()
        val requestId = payload?.optString("requestId")?.takeIf(String::isNotBlank)
        val commandId = payload?.optString("commandId")?.takeIf(String::isNotBlank)
        val expiresAtMs = payload?.optLong("expiresAtMs")?.takeIf { it > 0L }
        val packetLimit = minOf(MAX_NOTIFICATION_BYTES, (mtuByAddress[device.address] ?: MIN_BLE_MTU) - 3)
            .coerceAtLeast(20)
        if (kind == "karaokeClock") {
            queue.removeAll { it !== inFlightNotification?.notification && it.kind == "karaokeClock" }
        } else if (kind == "karaoke") {
            queue.removeAll {
                it !== inFlightNotification?.notification && it.kind in setOf("karaoke", "karaokeClock")
            }
        }
        val packets = ArrayDeque<QueuedNotification>()
        if (bytes.size <= packetLimit) {
            packets.addLast(QueuedNotification(bytes.copyOf(), kind, requestId, commandId, expiresAtMs))
        } else {
            transferSequence = (transferSequence + 1) and 0xffff
            if (transferSequence == 0) transferSequence = 1
            val transferIdText = transferSequence.toString(36)
            val transferId = transferSequence
            val jsonPackets = buildJsonFragmentPackets(bytes, kind, requestId, packetLimit, transferIdText, commandId, expiresAtMs)
            val fragments = jsonPackets ?: buildBinaryFragmentPackets(bytes, kind, requestId, packetLimit, transferId, commandId, expiresAtMs)
            if (fragments == null) {
                publishPixelBridgeStatus("A Bluetooth update could not fit the negotiated connection. Reconnect the tablet and try again.")
                if (kind == "player" || kind == "playerArtwork") schedulePlaybackRecovery(device)
                return
            }
            packets.addAll(fragments)
        }
        if (kind == "driverCommand") {
            if (commandId == null || expiresAtMs == null || expiresAtMs <= System.currentTimeMillis()) {
                Log.w(TAG, "Dropping expired or unidentified tablet reset command")
                return
            }
            prioritizeDriverCommand(device, queue, packets)
            drainNotificationQueue(device)
            return
        }
        if (queue.size + packets.size > MAX_QUEUED_NOTIFICATION_PACKETS) {
            queue.removeAll { it.kind == "catalog" && it.requestId != activeCatalogRequestId }
        }
        if (queue.size + packets.size > MAX_QUEUED_NOTIFICATION_PACKETS) {
            if (kind == "player") {
                queue.removeAll { it !== inFlightNotification?.notification && it.kind in setOf("playerArtwork", "catalogArtwork", "driverPhoto") }
                if (queue.size + packets.size > MAX_QUEUED_NOTIFICATION_PACKETS) {
                    // Preserve command results and reset traffic. Retry a fresh snapshot after congestion.
                    schedulePlaybackRecovery(device)
                    return
                }
            } else if (kind == "requestResult") queue.clear()
            else {
                Log.w(TAG, "Dropping Bluetooth state payload over queue limit: kind=$kind, packets=${packets.size}, queued=${queue.size}")
                if (kind == "player" || kind == "playerArtwork") schedulePlaybackRecovery(device)
                return
            }
        }
        if (packets.size > MAX_QUEUED_NOTIFICATION_PACKETS) {
            Log.w(TAG, "Dropping Bluetooth transfer over queue limit: kind=$kind, packets=${packets.size}")
            if (kind == "player" || kind == "playerArtwork") schedulePlaybackRecovery(device)
            return
        }
        if (kind == "player") {
            // Never interrupt a reset or the packet currently owned by GATT.
            val deferred = queue.filter { it !== inFlightNotification?.notification && it.kind != "driverCommand" }
            queue.removeAll { it !== inFlightNotification?.notification && it.kind != "driverCommand" }
            queue.addAll(packets)
            queue.addAll(deferred)
        } else queue.addAll(packets)
        drainNotificationQueue(device)
    }

    private fun schedulePlaybackRecovery(device: BluetoothDevice) {
        val now = android.os.SystemClock.elapsedRealtime()
        val lastAttempt = lastDroppedPlaybackRecoveryAtMs[device.address] ?: Long.MIN_VALUE
        if (lastAttempt != Long.MIN_VALUE && now - lastAttempt < PLAYBACK_RECOVERY_COOLDOWN_MS) return
        lastDroppedPlaybackRecoveryAtMs[device.address] = now
        handler.postDelayed({
            if (!destroyed && subscribers.contains(device)) refreshTabletPlayback()
        }, PLAYBACK_RECOVERY_DELAY_MS)
    }

    private fun discardStaleCatalogNotifications(activeRequestId: String?) {
        notificationQueues.values.forEach { queue ->
            queue.removeAll { it.kind == "catalog" && it.requestId != activeRequestId }
        }
    }

    private fun prioritizeDriverCommand(
        device: BluetoothDevice,
        queue: ArrayDeque<QueuedNotification>,
        packets: ArrayDeque<QueuedNotification>,
    ) {
        if (packets.isEmpty() || packets.size > MAX_QUEUED_NOTIFICATION_PACKETS) return
        val address = device.address
        notificationRetryRunnables.remove(address)?.let(handler::removeCallbacks)
        val inFlightForDevice = inFlightNotification
            ?.takeIf { it.device.address == address }
            ?.notification
        queue.clear()
        if (inFlightForDevice != null) queue.addLast(inFlightForDevice)
        queue.addAll(packets)
    }

    private fun removeQueuedDriverCommand(commandId: String) {
        notificationQueues.keys.toList().forEach { address ->
            val queue = notificationQueues[address] ?: return@forEach
            queue.removeAll { it.kind == "driverCommand" && it.commandId == commandId }
            if (queue.isEmpty()) notificationQueues.remove(address)
        }
    }

    private fun buildJsonFragmentPackets(
        bytes: ByteArray,
        kind: String,
        requestId: String?,
        packetLimit: Int,
        transferId: String,
        commandId: String?,
        expiresAtMs: Long?,
    ): ArrayDeque<QueuedNotification>? {
        val maximumPart = MAX_PROTOCOL_FRAGMENT_PARTS - 1
        val headerBytes = JSONObject()
            .put("kind", "fragment")
            .put("transferKind", kind)
            .put("transferId", transferId)
            .put("part", maximumPart)
            .put("parts", MAX_PROTOCOL_FRAGMENT_PARTS)
            .put("data", "")
            .toString()
            .toByteArray(StandardCharsets.UTF_8)
            .size
        var chunkSize = (((packetLimit - headerBytes) / 4) * 3).coerceAtMost(MAX_FRAGMENT_BYTES)
        while (chunkSize > 0) {
            val total = (bytes.size + chunkSize - 1) / chunkSize
            if (total > MAX_PROTOCOL_FRAGMENT_PARTS) return null
            val packets = ArrayDeque<QueuedNotification>()
            var fits = true
            for (part in 0 until total) {
                val start = part * chunkSize
                val end = minOf(start + chunkSize, bytes.size)
                val data = Base64.encodeToString(bytes.copyOfRange(start, end), Base64.NO_WRAP)
                val packet = JSONObject()
                    .put("kind", "fragment")
                    .put("transferKind", kind)
                    .put("transferId", transferId)
                    .put("part", part)
                    .put("parts", total)
                    .put("data", data)
                    .toString()
                    .toByteArray(StandardCharsets.UTF_8)
                if (packet.size > packetLimit) {
                    fits = false
                    break
                }
                packets.addLast(QueuedNotification(packet, kind, requestId, commandId, expiresAtMs))
            }
            if (fits) return packets
            chunkSize -= 3
        }
        return null
    }

    private fun buildBinaryFragmentPackets(
        bytes: ByteArray,
        kind: String,
        requestId: String?,
        packetLimit: Int,
        transferId: Int,
        commandId: String?,
        expiresAtMs: Long?,
    ): ArrayDeque<QueuedNotification>? {
        val chunkSize = packetLimit - BINARY_FRAGMENT_HEADER_BYTES
        if (chunkSize <= 0) return null
        val total = (bytes.size + chunkSize - 1) / chunkSize
        if (total !in 1..MAX_BINARY_FRAGMENT_PARTS) return null
        val packets = ArrayDeque<QueuedNotification>()
        BridgeProtocol.binaryTransferStart(transferId, kind)?.let { startFrame ->
            packets.addLast(QueuedNotification(startFrame, kind, requestId, commandId, expiresAtMs))
        }
        for (part in 0 until total) {
            val start = part * chunkSize
            val end = minOf(start + chunkSize, bytes.size)
            val chunk = bytes.copyOfRange(start, end)
            val packet = ByteArray(BINARY_FRAGMENT_HEADER_BYTES + chunk.size)
            packet[0] = BINARY_FRAGMENT_MAGIC_1
            packet[1] = BINARY_FRAGMENT_MAGIC_2
            packet[2] = BINARY_FRAGMENT_VERSION
            packet[3] = (transferId ushr 8).toByte()
            packet[4] = transferId.toByte()
            packet[5] = (part ushr 8).toByte()
            packet[6] = part.toByte()
            packet[7] = (total ushr 8).toByte()
            packet[8] = total.toByte()
            chunk.copyInto(packet, BINARY_FRAGMENT_HEADER_BYTES)
            packets.addLast(QueuedNotification(packet, kind, requestId, commandId, expiresAtMs))
        }
        return packets
    }

    private fun drainNotificationQueue(device: BluetoothDevice) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            handler.post { drainNotificationQueue(device) }
            return
        }
        val address = device.address
        if (inFlightNotification != null || notificationDeliveryBlocked.contains(address) ||
            notificationRetryRunnables.containsKey(address) || !subscribers.contains(device)
        ) return
        val queue = notificationQueues[address]
        val notification = queue?.peekFirst()
        if (notification == null) {
            notificationQueues.remove(address)
            return
        }
        val expiredCommandIds = queue.filter {
            it.kind == "driverCommand" && it.expiresAtMs?.let { expiry -> expiry <= System.currentTimeMillis() } == true
        }.mapNotNull { it.commandId }.toSet()
        if (expiredCommandIds.isNotEmpty()) {
            queue.removeAll { it.commandId in expiredCommandIds }
            val next = queue.peekFirst()
            if (next == null) notificationQueues.remove(address)
            if (next !== notification) {
                drainNotificationQueue(device)
                return
            }
        }
        val timeout = Runnable {
            val active = inFlightNotification
            if (active == null || active.device.address != address || active.notification !== notification) return@Runnable
            inFlightNotification = null
            handleNotificationFailure(device, notification, "delivery confirmation timed out")
        }
        inFlightNotification = InFlightNotification(device, notification, timeout)
        handler.postDelayed(timeout, NOTIFICATION_ACK_TIMEOUT_MS)
        try {
            val currentServer = server
            val characteristic = stateCharacteristic
            if (currentServer == null || characteristic == null) {
                handleNotificationFailure(device, notification, "the GATT server is unavailable")
                return
            }
            if (Build.VERSION.SDK_INT >= 33) {
                val result = currentServer.notifyCharacteristicChanged(device, characteristic, false, notification.bytes)
                if (result != BluetoothStatusCodes.SUCCESS) {
                    handleNotificationFailure(device, notification, "Bluetooth rejected notification ($result)")
                }
            }
            else {
                characteristic.value = notification.bytes
                @Suppress("DEPRECATION")
                if (!currentServer.notifyCharacteristicChanged(device, characteristic, false)) {
                    handleNotificationFailure(device, notification, "Bluetooth rejected the notification")
                }
            }
        } catch (_: SecurityException) {
            handleNotificationFailure(device, notification, "Nearby devices permission was revoked")
        } catch (_: IllegalStateException) {
            handleNotificationFailure(device, notification, "the Bluetooth server is not ready")
        }
    }

    private fun handleNotificationSent(device: BluetoothDevice, status: Int) {
        val active = inFlightNotification ?: return
        if (active.device.address != device.address) return
        handler.removeCallbacks(active.timeout)
        inFlightNotification = null
        if (status == BluetoothGatt.GATT_SUCCESS) {
            val queue = notificationQueues[device.address]
            if (queue?.peekFirst() === active.notification) queue.removeFirst()
            active.notification.retries = 0
            if (queue.isNullOrEmpty()) notificationQueues.remove(device.address)
            handler.postDelayed(::drainNextNotification, NOTIFICATION_SPACING_MS)
        } else {
            handleNotificationFailure(device, active.notification, "Bluetooth reported notification error $status")
        }
    }

    private fun handleNotificationFailure(device: BluetoothDevice, notification: QueuedNotification, reason: String) {
        val active = inFlightNotification
        if (active != null && active.device.address == device.address && active.notification === notification) {
            handler.removeCallbacks(active.timeout)
            inFlightNotification = null
        }
        val queue = notificationQueues[device.address]
        if (queue?.peekFirst() !== notification || !subscribers.contains(device)) {
            drainNextNotification()
            return
        }
        if (notification.retries >= MAX_NOTIFICATION_RETRIES) {
            subscribers.remove(device)
            clearNotificationDevice(device.address)
            cancelUnresponsiveTabletConnection(device)
            publishPixelBridgeStatus("Bluetooth could not deliver an update after repeated attempts ($reason). Reconnect the tablet to resume music updates.")
            drainNextNotification()
            return
        }
        notification.retries++
        val delay = NOTIFICATION_RETRY_DELAYS_MS[(notification.retries - 1).coerceAtMost(NOTIFICATION_RETRY_DELAYS_MS.lastIndex)]
        val retryHolder = arrayOfNulls<Runnable>(1)
        val retry = Runnable {
            if (notificationRetryRunnables[device.address] !== retryHolder[0]) return@Runnable
            notificationRetryRunnables.remove(device.address)
            drainNotificationQueue(device)
        }
        retryHolder[0] = retry
        notificationRetryRunnables[device.address] = retry
        handler.postDelayed(retry, delay)
        drainNextNotification()
    }

    private fun drainNextNotification() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            handler.post(::drainNextNotification)
            return
        }
        if (inFlightNotification != null) return
        subscribers.toList().forEach { device ->
            if (notificationQueues[device.address]?.isNotEmpty() == true) {
                drainNotificationQueue(device)
                if (inFlightNotification != null) return
            }
        }
    }

    private fun clearNotificationDevice(address: String) {
        val active = inFlightNotification
        if (active?.device?.address == address) {
            handler.removeCallbacks(active.timeout)
            inFlightNotification = null
        }
        notificationRetryRunnables.remove(address)?.let(handler::removeCallbacks)
        notificationDeliveryBlocked.remove(address)
        notificationQueues.remove(address)
    }

    @SuppressLint("MissingPermission")
    private fun cancelUnresponsiveTabletConnection(device: BluetoothDevice) {
        if (Build.VERSION.SDK_INT >= 31 &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) return
        try {
            server?.cancelConnection(device)
        } catch (error: SecurityException) {
            Log.w(TAG, "Couldn't close the unresponsive tablet BLE link", error)
        }
    }

    private fun ensureBrowser(
        onUnavailable: (() -> Unit)? = null,
        coalesceKey: String? = null,
        action: () -> Unit,
    ) {
        libraryBrowser?.let { if (it.isConnected) { action(); return } }
        if (coalesceKey != null) {
            val iterator = pendingBrowserActions.iterator()
            while (iterator.hasNext()) {
                if (iterator.next().coalesceKey == coalesceKey) iterator.remove()
            }
        }
        if (pendingBrowserActions.size >= MAX_PENDING_BROWSER_ACTIONS) {
            val superseded = pendingBrowserActions.firstOrNull { it.coalesceKey != null }
            if (superseded != null) pendingBrowserActions.remove(superseded)
            else {
                onUnavailable?.invoke() ?: publishError("BitChord's library is busy. Try that request again.")
                return
            }
        }
        pendingBrowserActions.addLast(PendingBrowserAction(action, onUnavailable, coalesceKey))
        if (browserConnecting) return
        try {
            val preferredPackages = listOfNotNull(currentController?.packageName)
                .filter { it in BridgeProtocol.BITCHORD_PACKAGES } +
                BridgeProtocol.BITCHORD_PACKAGES.filter { it != currentController?.packageName }
            val libraryInterfaces = listOf(MediaLibraryService.SERVICE_INTERFACE, MediaBrowserService.SERVICE_INTERFACE)
            val info = preferredPackages.asSequence()
                .flatMap { packageName ->
                    libraryInterfaces.asSequence().flatMap { serviceInterface ->
                        packageManager.queryIntentServices(
                            Intent(serviceInterface).setPackage(packageName),
                            PackageManager.MATCH_ALL,
                        ).asSequence()
                    }
                }
                .firstOrNull { it.serviceInfo.exported && it.serviceInfo.packageName in BridgeProtocol.BITCHORD_PACKAGES }
                ?.serviceInfo
            if (info == null) {
                failPendingBrowserActions("BitChord for Ride Companion isn't available. Open the compatible app on the phone and try again.")
                return
            }
            val token = SessionToken(this, ComponentName(info.packageName, info.name))
            val future = Media3Browser.Builder(this, token).setListener(browserListener).buildAsync()
            libraryBrowserFuture = future
            browserConnecting = true
            listen(future, { connectedBrowser ->
                if (libraryBrowserFuture !== future) {
                    connectedBrowser.release()
                    return@listen
                }
                if (libraryBrowser !== connectedBrowser) {
                    libraryBrowser?.removeListener(browserPlaybackListener)
                    clearNativeCatalogItems()
                    clearMedia3PlaybackArtwork()
                }
                libraryBrowser = connectedBrowser
                connectedBrowser.addListener(browserPlaybackListener)
                browserConnecting = false
                nativeSearchUnavailableUntilMs = 0L
                Log.i(TAG, "BitChord native library connected: component=${info.name}, search=${connectedBrowser.availableSessionCommands.contains(SessionCommand.COMMAND_CODE_LIBRARY_SEARCH)}, searchResults=${connectedBrowser.availableSessionCommands.contains(SessionCommand.COMMAND_CODE_LIBRARY_GET_SEARCH_RESULT)}, select=${connectedBrowser.isCommandAvailable(Media3Player.COMMAND_SET_MEDIA_ITEM)}, prepare=${connectedBrowser.isCommandAvailable(Media3Player.COMMAND_PREPARE)}, play=${connectedBrowser.isCommandAvailable(Media3Player.COMMAND_PLAY_PAUSE)}")
                publishPlayback()
                val waiting = pendingBrowserActions.toList()
                pendingBrowserActions.clear()
                waiting.forEach { it.run() }
            }, { error ->
                Log.e(TAG, "Opening BitChord's Media3 library failed", error)
                browserConnecting = false
                libraryBrowserFuture = null
                failPendingBrowserActions("BitChord for Ride Companion wouldn't open its music library. Reopen the compatible app on the phone and try again.")
            })
        } catch (error: Exception) {
            Log.e(TAG, "Couldn't create BitChord's Media3 browser", error)
            browserConnecting = false
            libraryBrowserFuture = null
            failPendingBrowserActions("Couldn't connect to BitChord for Ride Companion's music library.")
        }
    }

    private fun failPendingBrowserActions(message: String) {
        val waiting = pendingBrowserActions.toList()
        pendingBrowserActions.clear()
        waiting.forEach { pending ->
            val fallback = pending.onUnavailable
            if (fallback != null) fallback() else publishError(message)
        }
    }

    private fun <T> listen(future: ListenableFuture<T>, onSuccess: (T) -> Unit, onError: (Throwable) -> Unit) {
        future.addListener({
            if (destroyed) return@addListener
            try { onSuccess(future.get()) }
            catch (error: Exception) { onError(error.cause ?: error) }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun browse(parentId: String, offset: Int, requestId: String) {
        if (!isCurrentCatalogRequest(requestId)) return
        if (parentId.startsWith("search:")) {
            search(parentId.removePrefix("search:"), offset, requestId)
            return
        }
        activeCatalogParentId = parentId
        ensureBrowser(action = {
            if (parentId == "__root__") {
                val mediaBrowser = libraryBrowser ?: return@ensureBrowser publishError("BitChord's library is not connected.", requestId)
                listen(mediaBrowser.getLibraryRoot(null), { root ->
                    val rootId = root.value?.mediaId
                    if (root.resultCode != LibraryResult.RESULT_SUCCESS || rootId.isNullOrBlank()) {
                        publishError("BitChord didn't provide a browseable music library.", requestId)
                    } else {
                        val wireRootId = rememberNativeMediaId(rootId)
                        if (wireRootId == null) {
                            publishError("BitChord returned an invalid music library ID.", requestId)
                        } else {
                            loadChildren(rootId, offset, requestId, wireRootId)
                        }
                    }
                }, { error ->
                    Log.e(TAG, "BitChord library root request failed", error)
                    publishError("Couldn't open BitChord's music library.", requestId)
                })
            } else {
                val resolvedParentId = resolveNativeMediaId(parentId)
                if (resolvedParentId == null) {
                    publishError("That music list is no longer available. Browse the library again.", requestId)
                } else {
                    loadChildren(resolvedParentId, offset, requestId, parentId)
                }
            }
        }, onUnavailable = { publishError("BitChord for Ride Companion isn't available. Open the compatible app on the phone and try again.", requestId) }, coalesceKey = "library-request")
    }

    private fun loadChildren(parentId: String, offset: Int, requestId: String, wireParentId: String) {
        if (!isCurrentCatalogRequest(requestId)) return
        activeCatalogParentId = wireParentId
        val mediaBrowser = libraryBrowser ?: run { publishError("BitChord's library is not connected.", requestId); return }
        val safeOffset = offset.coerceIn(0, MAX_BROWSE_OFFSET)
        val count = safeOffset + PAGE_SIZE + 1
        listen(mediaBrowser.getChildren(parentId, 0, count, null), { result ->
            if (result.resultCode != LibraryResult.RESULT_SUCCESS) {
                publishError("BitChord couldn't load that music list.", requestId)
            } else {
                publishItems(wireParentId, result.value.orEmpty(), safeOffset, requestId)
            }
        }, { error ->
            Log.e(TAG, "BitChord music list request failed for $parentId", error)
            publishError("BitChord couldn't load that music list.", requestId)
        })
    }

    private fun search(query: String, offset: Int, requestId: String) {
        if (!isCurrentCatalogRequest(requestId)) return
        if (query.isBlank()) { publishError("Enter an artist, song, album, or playlist.", requestId); return }
        val normalizedQuery = query.trim().take(80)
        activeCatalogParentId = "search:$normalizedQuery"
        val safeOffset = offset.coerceIn(0, MAX_NATIVE_SEARCH_ITEMS - 1)
        // Prefer BitChord's native Android Auto search. If it is unavailable, use a
        // bounded scan of the browsable library and report a clear error if that fails.
        if (System.currentTimeMillis() < nativeSearchUnavailableUntilMs) {
            ensureBrowser(
                action = { fallbackSearch(normalizedQuery, safeOffset, requestId) },
                onUnavailable = {
                    publishError("BitChord's music library isn't available. Open BitChord on the phone and try again.", requestId)
                },
                coalesceKey = "library-request",
            )
            return
        }
        ensureBrowser(action = {
            val mediaBrowser = libraryBrowser ?: run { fallbackSearch(normalizedQuery, safeOffset, requestId); return@ensureBrowser }
            if (!isCurrentCatalogRequest(requestId)) return@ensureBrowser
            if (!mediaBrowser.availableSessionCommands.contains(SessionCommand.COMMAND_CODE_LIBRARY_SEARCH) ||
                !mediaBrowser.availableSessionCommands.contains(SessionCommand.COMMAND_CODE_LIBRARY_GET_SEARCH_RESULT)) {
                Log.w(TAG, "BitChord doesn't expose native search/result commands to Ride Companion")
                nativeSearchUnavailableUntilMs = System.currentTimeMillis() + NATIVE_SEARCH_RETRY_AFTER_MS
                fallbackSearch(normalizedQuery, safeOffset, requestId)
                return@ensureBrowser
            }
            nativeSearchTimeouts.remove(normalizedQuery)?.let(handler::removeCallbacks)
            pendingNativeSearches[normalizedQuery] = PendingNativeSearch(safeOffset, requestId)
            val timeout = Runnable {
                val pending = pendingNativeSearches[normalizedQuery]
                if (pending != null) {
                    Log.w(TAG, "BitChord did not announce native search results for ${normalizedQuery.take(48)}; requesting the result page directly")
                    requestNativeSearchPage(normalizedQuery, pending.offset, pending.requestId)
                }
            }
            nativeSearchTimeouts[normalizedQuery] = timeout
            handler.postDelayed(timeout, NATIVE_SEARCH_TIMEOUT_MS)
            listen(mediaBrowser.search(normalizedQuery, null), { result ->
                if (!isCurrentCatalogRequest(requestId)) return@listen
                if (result.resultCode != LibraryResult.RESULT_SUCCESS) {
                    Log.w(TAG, "BitChord native search request failed for ${normalizedQuery.take(48)}: ${result.resultCode}")
                    fallbackNativeSearch(normalizedQuery)
                }
            }, { error ->
                if (!isCurrentCatalogRequest(requestId)) return@listen
                Log.w(TAG, "BitChord native search request errored for ${normalizedQuery.take(48)}", error)
                fallbackNativeSearch(normalizedQuery)
            })
        }, onUnavailable = { publishError("BitChord for Ride Companion isn't available. Open the compatible app on the phone and try again.", requestId) }, coalesceKey = "library-request")
    }

    private fun fallbackNativeSearch(query: String) {
        nativeSearchUnavailableUntilMs = System.currentTimeMillis() + NATIVE_SEARCH_RETRY_AFTER_MS
        val pending = pendingNativeSearches.remove(query) ?: return
        nativeSearchTimeouts.remove(query)?.let(handler::removeCallbacks)
        if (!isCurrentCatalogRequest(pending.requestId)) return
        fallbackSearch(query, pending.offset, pending.requestId)
    }

    private fun requestNativeSearchPage(query: String, offset: Int, requestId: String) {
        if (!isCurrentCatalogRequest(requestId)) return
        val browser = libraryBrowser
        if (browser == null || !browser.isConnected) {
            publishError("BitChord's music library disconnected during search. Try again.", requestId)
            return
        }
        pendingNativeSearches.remove(query)
        nativeSearchTimeouts.remove(query)?.let(handler::removeCallbacks)
        val safeOffset = offset.coerceIn(0, MAX_NATIVE_SEARCH_ITEMS - 1)
        val requestedCount = (safeOffset + PAGE_SIZE + 1).coerceAtMost(MAX_NATIVE_SEARCH_ITEMS)
        val page = ActiveNativeSearchPage(browser, query, safeOffset, requestId)
        activeNativeSearchPage = page
        listen(browser.getSearchResult(query, 0, requestedCount, null), { result ->
            if (!isCurrentCatalogRequest(requestId) || browser !== libraryBrowser || activeNativeSearchPage !== page) return@listen
            activeNativeSearchPage = null
            if (result.resultCode != LibraryResult.RESULT_SUCCESS) {
                Log.w(TAG, "BitChord direct search page failed: query=${query.take(48)}, result=${result.resultCode}; scanning the library")
                nativeSearchUnavailableUntilMs = System.currentTimeMillis() + NATIVE_SEARCH_RETRY_AFTER_MS
                fallbackSearch(query, safeOffset, requestId)
                return@listen
            }
            val items = result.value.orEmpty()
            if (items.isEmpty()) {
                fallbackSearch(query, offset, requestId)
            } else {
                nativeSearchUnavailableUntilMs = 0L
                Log.i(TAG, "BitChord direct search page returned ${items.size} items for ${query.take(48)}")
                publishItems("search:$query", items, safeOffset, requestId)
            }
        }, { error ->
            if (!isCurrentCatalogRequest(requestId) || browser !== libraryBrowser || activeNativeSearchPage !== page) return@listen
            activeNativeSearchPage = null
            Log.w(TAG, "BitChord direct search page errored for ${query.take(48)}; scanning the library", error)
            nativeSearchUnavailableUntilMs = System.currentTimeMillis() + NATIVE_SEARCH_RETRY_AFTER_MS
            fallbackSearch(query, safeOffset, requestId)
        })
    }

    private fun normalizeCatalogSearchText(value: String): String {
        val decomposed = Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return SEARCH_MARKS.replace(decomposed, "")
            .let { SEARCH_NON_WORD.replace(it, " ") }
            .trim()
    }

    private fun fallbackSearch(query: String, offset: Int, requestId: String) {
        if (!isCurrentCatalogRequest(requestId)) return
        val mediaBrowser = libraryBrowser
        if (mediaBrowser == null || !mediaBrowser.isConnected) {
            publishError("BitChord for Ride Companion isn't connected. Ask your driver to open the compatible app and search again.", requestId)
            return
        }
        Log.i(TAG, "Starting BitChord catalog search for ${query.take(48)}")
        val safeOffset = offset.coerceIn(0, MAX_NATIVE_SEARCH_ITEMS - 1)
        val words = normalizeCatalogSearchText(query).split(' ').filter(String::isNotBlank)
        if (words.isEmpty()) {
            publishError("Enter an artist, song, album, or playlist.", requestId)
            return
        }
        val matches = linkedMapOf<String, Media3Item>()
        val folders = ArrayDeque<SearchFolder>()
        val visited = mutableSetOf<String>()
        var scannedFolders = 0
        var scannedPages = 0
        var scannedItems = 0
        val requiredMatches = (safeOffset + PAGE_SIZE + 1).coerceAtMost(MAX_NATIVE_SEARCH_ITEMS)
        fun hasEnoughMatches() = matches.size >= requiredMatches
        fun finishSearch() {
            if (!isCurrentCatalogRequest(requestId)) return
            Log.i(TAG, "BitChord fallback search finished: ${matches.size} results from $scannedItems items across $scannedFolders folders")
            publishItems("search:$query", matches.values.toList(), safeOffset, requestId)
        }
        fun matchesQuery(item: Media3Item, parentText: String): Boolean {
            val metadata = item.mediaMetadata
            val text = normalizeCatalogSearchText(listOf(
                parentText,
                metadata.title,
                metadata.displayTitle,
                metadata.subtitle,
                metadata.description,
                metadata.artist,
                metadata.albumArtist,
                metadata.albumTitle,
                metadata.genre,
            ).filterNotNull().joinToString(" "))
            val fields = text.split(' ').filter(String::isNotBlank)
            return words.all { word -> fields.any { it.contains(word) } }
        }
        fun addAndQueue(item: Media3Item, parentText: String) {
            val id = item.mediaId.takeIf(String::isNotBlank) ?: return
            val metadata = item.mediaMetadata
            if (matchesQuery(item, parentText)) matches[id] = item
            val itemText = listOf(
                parentText,
                metadata.title,
                metadata.displayTitle,
                metadata.subtitle,
                metadata.artist,
                metadata.albumArtist,
                metadata.albumTitle,
            ).filterNotNull().joinToString(" ")
            val mediaType = mediaType(item)
            val canBrowse = metadata.isBrowsable == true || mediaType in setOf("Album", "Artist", "Playlist")
            if (canBrowse && visited.add(id) && folders.size < MAX_FALLBACK_FOLDERS) {
                folders.addLast(SearchFolder(id, itemText))
            }
        }
        lateinit var scanNextFolder: () -> Unit
        lateinit var scanFolderPage: (SearchFolder, Int, () -> Unit) -> Unit
        scanFolderPage = { folder, page, onComplete ->
            if (!isCurrentCatalogRequest(requestId)) {
                Unit
            } else if (page >= MAX_SEARCH_PAGES || scannedPages >= MAX_FALLBACK_SEARCH_PAGES ||
                scannedItems >= MAX_FALLBACK_SEARCH_ITEMS
            ) {
                Log.w(TAG, "Stopped BitChord search pagination at page $page for ${folder.id.take(80)}")
                onComplete()
            } else {
                scannedPages++
                listen(mediaBrowser.getChildren(folder.id, page, PAGE_SIZE, null), { result ->
                    if (!isCurrentCatalogRequest(requestId)) return@listen
                    val children = result.value.orEmpty()
                    if (result.resultCode == LibraryResult.RESULT_SUCCESS) {
                        if (page == 0) {
                            Log.i(TAG, "BitChord fallback search folder loaded: result=${result.resultCode}, count=${children.size}")
                        }
                        val pageChildren = children.take((MAX_FALLBACK_SEARCH_ITEMS - scannedItems).coerceAtLeast(0))
                        scannedItems += pageChildren.size
                        for (child in pageChildren) {
                            if (hasEnoughMatches()) break
                            addAndQueue(child, folder.parentText)
                        }
                        if (hasEnoughMatches() || pageChildren.size < PAGE_SIZE ||
                            scannedPages >= MAX_FALLBACK_SEARCH_PAGES || scannedItems >= MAX_FALLBACK_SEARCH_ITEMS
                        ) onComplete()
                        else scanFolderPage(folder, page + 1, onComplete)
                    } else {
                        Log.w(TAG, "BitChord search page failed: folder=${folder.id.take(80)}, page=$page, result=${result.resultCode}")
                        onComplete()
                    }
                }, { error ->
                    if (!isCurrentCatalogRequest(requestId)) return@listen
                    Log.w(TAG, "BitChord search page request failed: folder=${folder.id.take(80)}, page=$page", error)
                    onComplete()
                })
            }
        }
        scanNextFolder = {
            if (!isCurrentCatalogRequest(requestId)) {
                Unit
            } else {
                val folder = folders.pollFirst()
                if (hasEnoughMatches() || folder == null || scannedFolders >= MAX_FALLBACK_FOLDERS ||
                scannedPages >= MAX_FALLBACK_SEARCH_PAGES || scannedItems >= MAX_FALLBACK_SEARCH_ITEMS
                ) {
                    finishSearch()
                } else {
                    scannedFolders++
                    scanFolderPage(folder, 0, scanNextFolder)
                }
            }
        }
        listen(mediaBrowser.getLibraryRoot(null), { root ->
            if (!isCurrentCatalogRequest(requestId)) return@listen
            val rootId = root.value?.mediaId
            Log.i(TAG, "BitChord search root result=${root.resultCode}, id=${rootId?.take(80)}")
            if (root.resultCode != LibraryResult.RESULT_SUCCESS || rootId.isNullOrBlank()) {
                publishError("BitChord didn't provide a browsable music library for the search fallback.", requestId)
            } else if (rootId == "empty" || rootId == "ride_companion") {
                Log.w(TAG, "BitChord returned its search-only library root to Ride Companion; catalog fallback scan is not available")
                publishError("BitChord search isn't available from this tablet. Ask your driver to check the compatible app on the phone.", requestId)
            } else {
                scanFolderPage(SearchFolder(rootId, ""), 0, scanNextFolder)
            }
        }, { error ->
            if (!isCurrentCatalogRequest(requestId)) return@listen
            Log.e(TAG, "BitChord search root request failed", error)
            publishError("Couldn't open BitChord's library to search. Try again.", requestId)
        })
    }

    private fun publishItems(parentId: String, all: List<Media3Item>, offset: Int, requestId: String) {
        if (!isCurrentCatalogRequest(requestId)) return
        val pageItems = all.drop(offset).take(PAGE_SIZE)
        val pageWireIds = pageItems.map { item ->
            rememberNativeMediaId(item.mediaId) ?: run {
                Log.w(TAG, "Skipping a BitChord page with an invalid or colliding item ID")
                publishError("BitChord returned an invalid music item. Search again or browse the library.", requestId)
                return
            }
        }
        val rows = JSONArray()
        pageItems.forEachIndexed { index, item ->
            val wireId = pageWireIds[index]
            nativeCatalogItems.remove(wireId)
            nativeCatalogItems[wireId] = item
            trimNativeCatalogItemCache()
            val metadata = item.mediaMetadata
            val title = metadata.title ?: metadata.displayTitle
            val subtitle = metadata.subtitle ?: metadata.artist ?: metadata.albumTitle ?: metadata.description
            if (offset == 0) {
                val artworkUri = metadata.artworkUri
                Log.i(
                    TAG,
                    "BitChord catalog artwork metadata: type=${mediaType(item)}, inline=${metadata.artworkData != null}, uri=${artworkUri?.scheme}://${artworkUri?.authority}${artworkUri?.path}",
                )
            }
            val row = JSONObject()
                .put("id", wireId)
                .put("title", title?.toString().orEmpty().take(44))
                .put("subtitle", subtitle?.toString().orEmpty().take(52))
                .put("type", mediaType(item))
                .put("browsable", metadata.isBrowsable == true || mediaType(item) in setOf("Album", "Artist", "Playlist"))
                .put("playable", metadata.isPlayable == true)
            rows.put(row)
        }
        publish(JSONObject()
            .put("kind", "catalog")
            .put("connected", true)
            .put("parentId", parentId)
            .put("offset", offset)
            .put("hasMore", offset + PAGE_SIZE < all.size)
            .put("pageSize", rows.length())
            .put("items", rows)
            .put("requestId", requestId))
        try {
            artworkExecutor.execute {
                val artwork = arrayOfNulls<String>(pageItems.size)
                for (index in pageItems.indices) {
                    if (!isCurrentCatalogArtworkRequest(parentId, requestId) || Thread.currentThread().isInterrupted) return@execute
                    try { artwork[index] = encodeArtwork(pageItems[index]) }
                    catch (error: Exception) { Log.w(TAG, "Couldn't encode BitChord artwork", error) }
                }
                if (!isCurrentCatalogArtworkRequest(parentId, requestId)) return@execute
                val artworkItems = JSONArray()
                artwork.forEachIndexed { index, encoded ->
                    if (!encoded.isNullOrBlank()) {
                        artworkItems.put(JSONObject()
                            .put("id", pageWireIds[index])
                            .put("artwork", encoded))
                    }
                }
                if (artworkItems.length() == 0) return@execute
                handler.post {
                    if (!isCurrentCatalogArtworkRequest(parentId, requestId)) return@post
                    Log.i(TAG, "BitChord catalog artwork encoded: ${artworkItems.length()}/${pageItems.size} items")
                    publish(JSONObject()
                        .put("kind", "catalogArtwork")
                        .put("parentId", parentId)
                        .put("items", artworkItems)
                        .put("requestId", requestId))
                }
            }
        } catch (_: RejectedExecutionException) {
            // Results are already visible; a busy worker only postpones cover art.
        }
    }

    private fun isCurrentCatalogArtworkRequest(parentId: String, requestId: String): Boolean =
        !destroyed && activeCatalogParentId == parentId && isCurrentCatalogRequest(requestId)

    private fun mediaType(item: Media3Item): String {
        return when (item.mediaMetadata.mediaType) {
            Media3Metadata.MEDIA_TYPE_ALBUM -> "Album"
            Media3Metadata.MEDIA_TYPE_ARTIST -> "Artist"
            Media3Metadata.MEDIA_TYPE_PLAYLIST -> "Playlist"
            else -> if (item.mediaMetadata.isBrowsable == true) "Collection" else "Song"
        }
    }

    private fun encodeArtwork(item: Media3Item): String? {
        val metadata = item.mediaMetadata
        val artworkData = metadata.artworkData
        val remoteCacheKey = metadata.artworkUri
            ?.takeIf { artworkData == null && isTrustedArtworkUri(it) }
            ?.toString()
        if (remoteCacheKey != null) remoteArtworkCache.get(remoteCacheKey)?.let { return it }
        val bitmap = artworkData?.let(::decodeSampledArtwork)
            ?: metadata.artworkUri?.let(::decodeSampledArtwork)
            ?: return null
        if (bitmap.width <= 0 || bitmap.height <= 0) {
            bitmap.recycle()
            return null
        }
        try {
            var targetSize = ARTWORK_EDGE
            var quality = ARTWORK_QUALITY
            var encoded: ByteArray
            while (true) {
                val scale = minOf(1f, targetSize.toFloat() / maxOf(bitmap.width, bitmap.height))
                val width = (bitmap.width * scale).toInt().coerceAtLeast(1)
                val height = (bitmap.height * scale).toInt().coerceAtLeast(1)
                val thumbnail = Bitmap.createScaledBitmap(bitmap, width, height, true)
                val output = ByteArrayOutputStream()
                try {
                    thumbnail.compress(Bitmap.CompressFormat.JPEG, quality, output)
                    encoded = output.toByteArray()
                } finally {
                    if (thumbnail !== bitmap) thumbnail.recycle()
                }
                if (encoded.size <= MAX_ARTWORK_BYTES || targetSize <= MIN_ARTWORK_EDGE) break
                targetSize = (targetSize - 16).coerceAtLeast(MIN_ARTWORK_EDGE)
                quality = (quality - 5).coerceAtLeast(30)
            }
            val encodedArtwork = if (encoded.size <= MAX_ARTWORK_BYTES) Base64.encodeToString(encoded, Base64.NO_WRAP) else null
            if (encodedArtwork != null && remoteCacheKey != null) remoteArtworkCache.put(remoteCacheKey, encodedArtwork)
            return encodedArtwork
        } finally {
            bitmap.recycle()
        }
    }

    private fun decodeSampledArtwork(data: ByteArray): Bitmap? {
        if (data.isEmpty() || data.size > MAX_ARTWORK_DOWNLOAD_BYTES) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        val sampleSize = calculateArtworkSampleSize(bounds.outWidth, bounds.outHeight)
        if (sampleSize == 0) return null
        return BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply {
            inSampleSize = sampleSize
        })
    }

    private fun decodeSampledArtwork(uri: Uri): Bitmap? {
        if (uri.scheme.equals("https", ignoreCase = true)) {
            val imageBytes = downloadRemoteArtwork(uri) ?: return null
            return decodeSampledArtwork(imageBytes)
        }
        if (uri.scheme.equals("http", ignoreCase = true)) {
            Log.w(TAG, "Rejected insecure BitChord artwork URI")
            return null
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        try {
            val boundsStream = contentResolver.openInputStream(uri)
            if (boundsStream == null) {
                Log.w(TAG, "BitChord catalog artwork provider returned no stream (authority=${uri.authority})")
                return null
            }
            boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
            val sampleSize = calculateArtworkSampleSize(bounds.outWidth, bounds.outHeight)
            if (sampleSize == 0) {
                Log.w(TAG, "BitChord catalog artwork had invalid image bounds (authority=${uri.authority})")
                return null
            }
            val imageStream = contentResolver.openInputStream(uri)
            if (imageStream == null) {
                Log.w(TAG, "BitChord catalog artwork stream disappeared between reads (authority=${uri.authority})")
                return null
            }
            return imageStream.use { stream ->
                BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                })
            }
        } catch (error: Exception) {
            Log.w(TAG, "Couldn't read BitChord catalog artwork (scheme=${uri.scheme}, authority=${uri.authority})", error)
            return null
        }
    }

    private fun downloadRemoteArtwork(startUri: Uri): ByteArray? {
        var currentUri = startUri
        repeat(MAX_REMOTE_ARTWORK_REDIRECTS + 1) { redirectCount ->
            if (!isTrustedArtworkUri(currentUri)) {
                Log.w(TAG, "Rejected untrusted BitChord artwork host: ${currentUri.host}")
                return null
            }
            val connection = try {
                URL(currentUri.toString()).openConnection() as? HttpURLConnection
            } catch (error: Exception) {
                Log.w(TAG, "Couldn't open BitChord artwork connection", error)
                return null
            } ?: return null

            try {
                connection.connectTimeout = ARTWORK_CONNECT_TIMEOUT_MS
                connection.readTimeout = ARTWORK_READ_TIMEOUT_MS
                connection.instanceFollowRedirects = false
                connection.useCaches = true
                connection.setRequestProperty("Accept", "image/avif,image/webp,image/png,image/jpeg")
                val status = connection.responseCode
                if (status in 300..399) {
                    val location = connection.getHeaderField("Location") ?: return null
                    if (redirectCount >= MAX_REMOTE_ARTWORK_REDIRECTS) return null
                    currentUri = Uri.parse(URL(URL(currentUri.toString()), location).toExternalForm())
                    return@repeat
                }
                if (status !in 200..299) return null
                val contentType = connection.contentType.orEmpty().substringBefore(';').trim()
                if (!contentType.startsWith("image/", ignoreCase = true)) {
                    Log.w(TAG, "BitChord artwork response was not an image: $contentType")
                    return null
                }
                val declaredLength = connection.contentLengthLong
                if (declaredLength > MAX_ARTWORK_DOWNLOAD_BYTES) return null
                val bytes = ByteArrayOutputStream(
                    if (declaredLength in 1L..MAX_ARTWORK_DOWNLOAD_BYTES.toLong()) declaredLength.toInt() else 8_192,
                )
                connection.inputStream.use { input ->
                    val buffer = ByteArray(8_192)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_ARTWORK_DOWNLOAD_BYTES) {
                            Log.w(TAG, "BitChord artwork exceeded the download limit")
                            return null
                        }
                        bytes.write(buffer, 0, count)
                    }
                }
                return bytes.toByteArray()
            } catch (error: Exception) {
                Log.w(TAG, "Couldn't download BitChord artwork from ${currentUri.host}", error)
                return null
            } finally {
                connection.disconnect()
            }
        }
        return null
    }

    private fun isTrustedArtworkUri(uri: Uri): Boolean {
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (uri.port != -1 && uri.port != 443) return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        return TRUSTED_ARTWORK_HOST_SUFFIXES.any { suffix -> host == suffix || host.endsWith(".$suffix") }
    }

    private fun calculateArtworkSampleSize(width: Int, height: Int): Int {
        if (width <= 0 || height <= 0 || maxOf(width, height) > MAX_ARTWORK_SOURCE_EDGE) return 0
        val longestEdge = maxOf(width, height)
        var sampleSize = 1
        while (longestEdge / (sampleSize * 2) >= ARTWORK_EDGE) sampleSize *= 2
        return sampleSize
    }

    private fun playItem(mediaId: String, requestId: String? = null) {
        val generation = playbackSelectionGeneration
        val selectionRequestId = requestId?.take(48)?.takeIf(String::isNotBlank)
        if (selectionRequestId != null) {
            pendingPlaybackSelectionRequestId = selectionRequestId
            pendingPlaybackSelectionWireId = mediaId
        }
        fun reportFailure(message: String) {
            failPlaybackSelection(selectionRequestId, mediaId, message)
        }
        if (mediaId.isBlank()) {
            reportFailure("Choose a song to play.")
            return
        }
        ensureBrowser(action = {
            if (destroyed || generation != playbackSelectionGeneration) return@ensureBrowser
            val browser = libraryBrowser ?: run {
                reportFailure("BitChord's music library disconnected. Search again and retry.")
                return@ensureBrowser
            }
            if (!isAuthorizedBitChordBrowser(browser)) {
                reportFailure("BitChord's music library disconnected. Search again and retry.")
                return@ensureBrowser
            }
            fun startSelection(item: Media3Item) {
                if (destroyed || generation != playbackSelectionGeneration || !isAuthorizedBitChordBrowser(browser)) return
                if (item.mediaMetadata.isPlayable != true) {
                    reportFailure("Open that collection and choose a song to play.")
                    return
                }
                val expectedMediaId = item.mediaId
                if (expectedMediaId.isBlank() || expectedMediaId.length > MAX_NATIVE_MEDIA_ID_CHARS) {
                    reportFailure("That selection has an invalid music ID. Search again and retry.")
                    return
                }
                try {
                    // BitChord resolves its browse and search result IDs through its Media3
                    // onSetMediaItems path. Use the exact validated item returned by its library.
                    val connectedBrowser = checkNotNull(browser)
                    if (!connectedBrowser.isCommandAvailable(Media3Player.COMMAND_SET_MEDIA_ITEM) ||
                        !connectedBrowser.isCommandAvailable(Media3Player.COMMAND_PREPARE) ||
                        !connectedBrowser.isCommandAvailable(Media3Player.COMMAND_PLAY_PAUSE)
                    ) {
                        reportFailure("BitChord for Ride Companion isn't accepting song selections. Ask your driver to open the compatible app and retry.")
                        return
                    }
                    connectedBrowser.setMediaItem(item)
                    connectedBrowser.prepare()
                    connectedBrowser.play()
                    Log.i(TAG, "Sent BitChord Media3 item-selection request")
                    handler.postDelayed({
                        if (destroyed || generation != playbackSelectionGeneration) return@postDelayed
                        if (!isAuthorizedBitChordBrowser(connectedBrowser) ||
                            !connectedBrowser.isCommandAvailable(Media3Player.COMMAND_GET_CURRENT_MEDIA_ITEM) ||
                            !connectedBrowser.isCommandAvailable(Media3Player.COMMAND_GET_METADATA)
                        ) {
                            reportFailure("BitChord disconnected before the song started. Search again and retry.")
                            return@postDelayed
                        }
                        val currentItem = connectedBrowser.currentMediaItem
                        val playingSelectedItem = isBitChordBrowserPlaybackReady(connectedBrowser) &&
                            connectedBrowser.isPlaying && currentItem != null &&
                            currentItem.mediaId.isNotBlank() && currentItem.mediaId == expectedMediaId
                        if (playingSelectedItem) {
                            if (selectionRequestId == null) {
                                publishBrowserPlayback(connectedBrowser)
                            } else if (pendingPlaybackSelectionRequestId == selectionRequestId &&
                                pendingPlaybackSelectionWireId == mediaId
                            ) {
                                pendingPlaybackSelectionRequestId = null
                                pendingPlaybackSelectionWireId = null
                                publishBrowserPlayback(
                                    connectedBrowser,
                                    selectionRequestId = selectionRequestId,
                                    selectionMediaId = mediaId,
                                )
                                publishPlaybackSelectionSuccess(
                                    requestId = selectionRequestId,
                                    mediaId = mediaId,
                                    revision = playbackSync.revision,
                                )
                            }
                        } else {
                            reportFailure("BitChord didn't start this song. Ask your driver to check BitChord for Ride Companion on the phone.")
                        }
                    }, PLAY_SELECTION_CONFIRM_MS)
                } catch (error: Exception) {
                    Log.e(TAG, "BitChord could not accept a native item selection", error)
                    reportFailure("BitChord couldn't play that selection. Search again and retry.")
                }
            }
            val resolvedMediaId = resolveNativeMediaId(mediaId)
            if (resolvedMediaId == null) {
                reportFailure("That selection is no longer available. Search again and retry.")
                return@ensureBrowser
            }
            val cached = nativeCatalogItems[mediaId]
            if (cached != null) {
                startSelection(cached)
            } else if (browser.availableSessionCommands.contains(SessionCommand.COMMAND_CODE_LIBRARY_GET_ITEM)) {
                listen(browser.getItem(resolvedMediaId), { result ->
                    if (destroyed || generation != playbackSelectionGeneration || !isAuthorizedBitChordBrowser(browser)) return@listen
                    val item = result.value?.takeIf { it.mediaId == resolvedMediaId }
                    if (result.resultCode == LibraryResult.RESULT_SUCCESS && item != null) startSelection(item)
                    else {
                        Log.w(TAG, "BitChord native selected item lookup failed: ${result.resultCode}")
                        reportFailure("That selection is no longer available. Search again and retry.")
                    }
                }, { error ->
                    if (destroyed || generation != playbackSelectionGeneration || !isAuthorizedBitChordBrowser(browser)) return@listen
                    Log.w(TAG, "BitChord native selected item lookup failed", error)
                    reportFailure("BitChord couldn't load that selection. Search again and retry.")
                })
            } else {
                reportFailure("Search again to refresh that song selection.")
            }
        }, onUnavailable = {
            if (!destroyed && generation == playbackSelectionGeneration) {
                reportFailure("BitChord for Ride Companion isn't available. Ask your driver to reopen the compatible app and search again.")
            }
        }, coalesceKey = "play-selection")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            BridgeProtocol.ACTION_RESET_TABLET -> {
                internetBridge?.reconnectNow()
                try {
                    scheduleManualTabletReset()
                } catch (error: Exception) {
                    Log.e(TAG, "Couldn't start the next-passenger reset", error)
                    CrashLog.record(this, "Couldn't start the next-passenger reset on the phone", error)
                    runCatching { publishPixelDriverStatus("The next-passenger reset couldn't start. Tap Next passenger again.") }
                }
            }
            BridgeProtocol.ACTION_UNDO_RESET_TABLET -> undoManualTabletReset()
            BridgeProtocol.ACTION_STEADLANE_RESET_TABLET -> {
                internetBridge?.reconnectNow()
                requestTabletReset(automatic = true, fromSteadlane = true)
            }
            ACTION_SET_RIDER_NAME -> {
                if (bridgeRetryRequired && !bridgeStartInProgress) startBluetoothBridge()
                registerActiveSessionsListener()
                handleManualRiderName(intent)
            }
            ACTION_PASSENGER_REPLY -> {
                if (bridgeRetryRequired && !bridgeStartInProgress) startBluetoothBridge()
                registerActiveSessionsListener()
                handlePassengerReply(intent)
            }
            ACTION_MARK_PASSENGER_REQUEST_READ -> markPassengerRequestRead(intent)
            else -> {
                internetBridge?.reconnectNow()
                if (bridgeRetryRequired && !bridgeStartInProgress) startBluetoothBridge()
                else if (bridgeStartInProgress) publishPixelBridgeStatus("Starting Bluetooth bridge…")
                else publishPixelBridgeStatus(
                    getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
                        .getString("pixel_bridge_status", "Bluetooth bridge is running.")
                        .orEmpty(),
                )
                registerActiveSessionsListener()
                handler.removeCallbacks(steadlanePollRunnable)
                handler.postDelayed(steadlanePollRunnable, 2_000L)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        destroyed = true
        running = false
        val disconnectText = "Not connected to the tablet. Looking for it now."
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
            .putString(PREF_TABLET_CONNECTION_STATUS, disconnectText)
            .putBoolean(PREF_TABLET_CONNECTED, false)
            .apply()
        sendBroadcast(
            Intent(ACTION_TABLET_CONNECTION)
                .setPackage(packageName)
                .putExtra(EXTRA_TABLET_CONNECTION_STATUS, disconnectText),
        )
        getSystemService(NotificationManager::class.java).cancel(TABLET_CONNECTION_NOTIFICATION_ID)
        internetBridge?.close()
        internetBridge = null
        handler.removeCallbacks(weatherPollRunnable)
        weatherExecutor.shutdownNow()
        handler.removeCallbacks(steadlanePollRunnable)
        steadlaneExecutor.shutdownNow()
        karaokeSubscribers.clear()
        stopKaraokeClockTicker()
        handler.removeCallbacks(bluetoothRestartRunnable)
        nativeSearchTimeouts.values.forEach(handler::removeCallbacks)
        nativeSearchTimeouts.clear()
        pendingNativeSearches.clear()
        pendingBrowserActions.clear()
        activeNativeSearchPage = null
        clearNativeCatalogItems()
        pendingPlaybackSelectionAcks.clear()
        playbackSelectionAckRetry?.let(handler::removeCallbacks)
        playbackSelectionAckRetry = null
        lastDroppedPlaybackRecoveryAtMs.clear()
        browserConnecting = false
        clearNotificationTransport()
        handler.removeCallbacksAndMessages(null)
        artworkExecutor.shutdownNow()
        if (rideEndReceiverRegistered) {
            unregisterReceiver(rideEndReceiver)
            rideEndReceiverRegistered = false
        }
        unregisterReceiver(playbackArtworkReceiver)
        if (bluetoothStateReceiverRegistered) {
            unregisterReceiver(bluetoothStateReceiver)
            bluetoothStateReceiverRegistered = false
        }
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(passengerInfoPrefsListener)
        if (activeSessionsListenerRegistered) {
            try { mediaSessionManager?.removeOnActiveSessionsChangedListener(activeSessionsListener) }
            catch (_: SecurityException) { }
            activeSessionsListenerRegistered = false
        }
        stopAdvertisingSafely()
        closeGattServerSafely()
        currentController?.unregisterCallback(mediaCallback)
        libraryBrowser?.removeListener(browserPlaybackListener)
        clearMedia3PlaybackArtwork()
        libraryBrowser?.release()
        libraryBrowser = null
        libraryBrowserFuture?.cancel(true)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        @Volatile private var running = false
        fun isRunning(): Boolean = running
        const val ACTION_BRIDGE_STATUS = "com.ridecompanion.app.action.BRIDGE_STATUS"
        const val EXTRA_BRIDGE_STATUS = "bridge_status"
        const val ACTION_RIDER_NAME_UPDATED = "com.ridecompanion.app.action.RIDER_NAME_UPDATED"
        const val EXTRA_RIDER_NAME = "rider_name"
        const val ACTION_TABLET_CONNECTION = "com.ridecompanion.app.action.TABLET_CONNECTION"
        const val EXTRA_TABLET_CONNECTION_STATUS = "tablet_connection_status"
        const val PREF_TABLET_CONNECTION_STATUS = "tablet_connection_status"
        const val ACTION_CRASH_LOG_UPDATED = "com.ridecompanion.app.action.CRASH_LOG_UPDATED"
        const val ACTION_MUSIC_QR_UPDATED = "com.ridecompanion.app.action.MUSIC_QR_UPDATED"
        const val ACTION_TABLET_STATUS = "com.ridecompanion.app.action.TABLET_STATUS"
        const val ACTION_MANUAL_RESET_COMMITTED = "com.ridecompanion.app.action.MANUAL_RESET_COMMITTED"
        const val PREF_TABLET_CONNECTED = "tablet_connected"
        const val PREF_TABLET_BATTERY_LEVEL = "tablet_battery_level"
        const val PREF_TABLET_BATTERY_CHARGING = "tablet_battery_charging"
        const val PREF_TABLET_BATTERY_UPDATED_AT_MS = "tablet_battery_updated_at_ms"
        const val PREF_PHONE_MUSIC_QR_LINK = "phone_music_qr_link"
        const val PREF_PHONE_MUSIC_QR_EXPIRES_AT_MS = "phone_music_qr_expires_at_ms"
        const val ACTION_EDIT_RIDER_NAME = "com.ridecompanion.app.action.EDIT_RIDER_NAME"
        const val ACTION_SET_RIDER_NAME = "com.ridecompanion.app.action.SET_RIDER_NAME"
        const val EXTRA_SUBMITTED_RIDER_NAME = "submitted_rider_name"
        private const val ACTION_PASSENGER_REPLY = "com.ridecompanion.app.action.PASSENGER_REPLY"
        private const val ACTION_MARK_PASSENGER_REQUEST_READ = "com.ridecompanion.app.action.MARK_PASSENGER_REQUEST_READ"
        private const val EXTRA_PASSENGER_REQUEST_ID = "passenger_request_id"
        private const val EXTRA_PASSENGER_REQUEST_TEXT = "passenger_request_text"
        private const val EXTRA_PASSENGER_NOTIFICATION_ID = "passenger_notification_id"
        private const val EXTRA_REMOTE_REPLY = "passenger_driver_reply"
        private const val EXTRA_REMOTE_RIDER_NAME = "passenger_first_name"
        private const val PREF_CURRENT_RIDER_NAME = "current_rider_name"
        private const val PREF_RIDER_NAME_REVISION = "current_rider_name_revision"
        private const val PREF_LEGACY_MANUAL_RIDER_NAME = "current_rider_name_manual"
        private const val EDIT_RIDER_NAME_ACTION_REQUEST_CODE = 713
        private const val MAX_REMOTE_RIDER_NAME_INPUT_CHARS = 96
        private const val MAX_DRIVER_REPLY_LENGTH = 500
        private const val TAG = "RideCompanion"
        private const val CHANNEL_ID = "ride-companion-bridge"
        private const val REQUEST_CHANNEL_ID = "ride-companion-passenger-requests"
        private const val TABLET_CONNECTION_CHANNEL_ID = "ride-companion-tablet-connection"
        private const val NOTIFICATION_ID = 701
        private const val TABLET_CONNECTION_NOTIFICATION_ID = 700
        private const val REQUEST_NOTIFICATION_ID = 702
        private const val RESET_ACTION_REQUEST_CODE = 712
        private const val UNDO_RESET_ACTION_REQUEST_CODE = 715
        private const val MANUAL_RESET_UNDO_SECONDS = 5
        private const val TABLET_CONNECTION_ACTION_REQUEST_CODE = 714
        private const val REQUEST_RESULT_HOLD_MS = 1_500L
        private const val NATIVE_SEARCH_TIMEOUT_MS = 5_000L
        private const val PLAY_SELECTION_CONFIRM_MS = 10_000L
        private const val KARAOKE_WINDOW_REPLAY_MS = 10_000L
        private const val TABLET_RESET_TIMEOUT_MS = 6_000L
        private const val TABLET_RESET_COMMAND_TTL_MS = 5_000L
        private const val AUTO_RESET_PENDING_MAX_AGE_MS = 5 * 60_000L
        private const val WEATHER_POLL_INTERVAL_MS = 60_000L
        private const val WEATHER_RETRY_DELAY_MS = 5 * 60_000L
        private const val MAX_WEATHER_FORECAST_CHARS = 2_000
        private const val NATIVE_SEARCH_RETRY_AFTER_MS = 5_000L
        private const val PASSENGER_INFO_DELAY_MS = 220L
        private const val PAGE_SIZE = 4
        private const val MAX_NATIVE_SEARCH_ITEMS = 50
        private const val MAX_BROWSE_OFFSET = 512
        private const val MAX_SEARCH_PAGES = 24
        private const val MAX_PENDING_BROWSER_ACTIONS = 8
        private const val MAX_CACHED_NATIVE_ITEMS = 64
        private const val MAX_CACHED_NATIVE_ID_MAPPINGS = 128
        private const val MAX_NATIVE_MEDIA_ID_CHARS = 4_096
        private const val MAX_WIRE_MEDIA_ID_CHARS = 128
        private const val MAX_ARTWORK_URI_KEY_CHARS = 512
        private val PLAYBACK_ACTIONS = setOf("play", "pause", "toggle", "next", "previous", "playItem")
        private const val MAX_PENDING_ARTWORK_JOBS = 4
        private const val MAX_REMOTE_ARTWORK_CACHE_ENTRIES = 24
        private const val MAX_REMOTE_ARTWORK_REDIRECTS = 2
        private const val MAX_KARAOKE_SEGMENT_BYTES = 2_400
        private const val KARAOKE_CLOCK_INTERVAL_MS = 300L
        private const val KARAOKE_RETRY_AFTER_MS = 10_000L
        private const val MAX_KARAOKE_LINE_CHARS = 400
        private const val MAX_KARAOKE_WORDS_PER_LINE = 32
        private const val MAX_KARAOKE_WORD_CHARS = 48
        private const val MAX_KARAOKE_SYLLABLES_PER_WORD = 8
        private const val MAX_ARTWORK_DOWNLOAD_BYTES = 2 * 1_024 * 1_024
        private const val MAX_ARTWORK_SOURCE_EDGE = 16_384
        private const val ARTWORK_CONNECT_TIMEOUT_MS = 2_000
        private const val ARTWORK_READ_TIMEOUT_MS = 2_500
        private val TRUSTED_ARTWORK_HOST_SUFFIXES = setOf("googleusercontent.com", "ytimg.com", "ggpht.com")
        private const val MAX_FALLBACK_FOLDERS = 24
        private const val MAX_FALLBACK_SEARCH_PAGES = 96
        private const val MAX_FALLBACK_SEARCH_ITEMS = 384
        private val SEARCH_MARKS = Regex("\\p{M}+")
        private val SEARCH_NON_WORD = Regex("[^\\p{L}\\p{N}]+")
        private const val MAX_STATE_BYTES = 16_000
        private const val MAX_NOTIFICATION_BYTES = 480
        private const val MAX_PROFILE_PHOTO_BASE64_CHARS = 128 * 1_024
        private const val MAX_PROFILE_NAME_CHARS = 80
        private const val MAX_PROFILE_TEXT_CHARS = 1_000
        private const val MAX_FRAGMENT_BYTES = 280
        private const val NOTIFICATION_SPACING_MS = 24L
        private const val NOTIFICATION_ACK_TIMEOUT_MS = 3_000L
        private const val MAX_NOTIFICATION_RETRIES = 3
        private val NOTIFICATION_RETRY_DELAYS_MS = longArrayOf(150L, 450L, 1_000L)
        private const val MAX_QUEUED_NOTIFICATION_PACKETS = 2_048
        private const val PLAYBACK_RECOVERY_COOLDOWN_MS = 3_000L
        private const val PLAYBACK_RECOVERY_DELAY_MS = 400L
        private const val MAX_PENDING_SELECTION_ACKS = 4
        private const val MAX_SELECTION_ACK_ATTEMPTS = 5
        private const val SELECTION_ACK_RETRY_MS = 1_500L
        private const val MAX_PROTOCOL_FRAGMENT_PARTS = 2_048
        private const val MAX_BINARY_FRAGMENT_PARTS = 65_535
        private const val BINARY_FRAGMENT_MAGIC_1: Byte = 0x52
        private const val BINARY_FRAGMENT_MAGIC_2: Byte = 0x43
        private const val BINARY_FRAGMENT_VERSION: Byte = 0x01
        private const val BINARY_FRAGMENT_HEADER_BYTES = 9
        private const val MIN_BLE_MTU = 23
        private const val MAX_BLE_MTU = 517
        private const val BLUETOOTH_RESTART_DELAY_MS = 750L
        private const val ARTWORK_EDGE = 128
        private const val MIN_ARTWORK_EDGE = 64
        private const val ARTWORK_QUALITY = 60
        private const val MAX_ARTWORK_BYTES = 2_500
        private const val PLAYBACK_ARTWORK_RETRY_MS = 5_000L
        private val PLAYBACK_ARTWORK_RETRY_DELAYS_MS = longArrayOf(5_000L, 15_000L, 45_000L)
    }
}
