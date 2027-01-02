package com.ridecompanion.app

import android.annotation.SuppressLint

import android.Manifest
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.Base64
import android.util.Log
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.view.ViewConfiguration
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.SeekBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.activity.OnBackPressedCallback
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import com.ridecompanion.app.ui.expressive.PassengerMediaSidePanel
import com.ridecompanion.app.ui.expressive.PassengerCompactNavigationBar
import com.ridecompanion.app.ui.expressive.PassengerCompactNowPlayingBar
import com.ridecompanion.app.ui.expressive.PassengerKaraokeActions
import com.ridecompanion.app.ui.expressive.PassengerKaraokeCopy
import com.ridecompanion.app.ui.expressive.PassengerKaraokeOverlay
import com.ridecompanion.app.ui.expressive.PassengerComfortActions
import com.ridecompanion.app.ui.expressive.PassengerComfortChoice
import com.ridecompanion.app.ui.expressive.PassengerComfortScreen
import com.ridecompanion.app.ui.expressive.PassengerComfortUiState
import com.ridecompanion.app.ui.expressive.PassengerDisplayUiState
import com.ridecompanion.app.ui.expressive.PassengerDockActions
import com.ridecompanion.app.ui.expressive.PassengerDockCopy
import com.ridecompanion.app.ui.expressive.PassengerDockMediaState
import com.ridecompanion.app.ui.expressive.PassengerDockState
import com.ridecompanion.app.ui.expressive.PassengerDockTab
import com.ridecompanion.app.ui.expressive.PassengerSideRail
import com.ridecompanion.app.ui.expressive.PassengerSideRailCopy
import com.ridecompanion.app.ui.expressive.PassengerSideRailState
import com.ridecompanion.app.ui.expressive.PassengerWebApp
import com.ridecompanion.app.ui.expressive.PassengerGameCopy
import com.ridecompanion.app.ui.expressive.PassengerGamesCopy
import com.ridecompanion.app.ui.expressive.PassengerGamesLobby
import com.ridecompanion.app.ui.expressive.PassengerHomeActions
import com.ridecompanion.app.ui.expressive.PassengerHomeScreen
import com.ridecompanion.app.ui.expressive.PassengerHomeUiState
import com.ridecompanion.app.ui.expressive.PassengerInfoActions
import com.ridecompanion.app.ui.expressive.PassengerInfoScreen
import com.ridecompanion.app.ui.expressive.PassengerInfoUiState
import com.ridecompanion.app.ui.expressive.PassengerLocalRecommendation
import com.ridecompanion.app.ui.expressive.PassengerMusicActions
import com.ridecompanion.app.ui.expressive.PassengerMusicCategory
import com.ridecompanion.app.ui.expressive.PassengerMusicItem
import com.ridecompanion.app.ui.expressive.PassengerMusicScreen
import com.ridecompanion.app.ui.expressive.PassengerMusicUiState
import com.ridecompanion.app.ui.expressive.PassengerNowPlayingUi
import com.ridecompanion.app.ui.expressive.PassengerPreferenceGroup
import com.ridecompanion.app.ui.expressive.PassengerProfileFact
import com.ridecompanion.app.ui.expressive.PassengerQuickPick
import com.ridecompanion.app.ui.expressive.PassengerScreenCopy
import com.ridecompanion.app.ui.expressive.PassengerSteadlaneRideUi
import com.ridecompanion.app.ui.expressive.PassengerSteadlaneScreen
import com.ridecompanion.app.ui.expressive.PassengerTab
import com.ridecompanion.app.ui.expressive.PassengerTipOption
import com.ridecompanion.app.ui.expressive.HolidayEffectsOverlay
import com.ridecompanion.app.ui.expressive.PassengerWeatherDetail
import com.ridecompanion.app.ui.expressive.PassengerWeatherForecastDay
import com.ridecompanion.app.ui.expressive.PassengerWeatherGlyph
import com.ridecompanion.app.ui.expressive.PassengerWeatherHourUi
import com.ridecompanion.app.ui.expressive.PassengerWeatherUi
import com.ridecompanion.app.ui.expressive.PassengerWelcomeOverlay
import com.ridecompanion.app.ui.expressive.PassengerWifiScreen
import com.ridecompanion.app.ui.expressive.PassengerWifiUiState
import com.ridecompanion.app.ui.expressive.PhoneConsoleCopy
import com.ridecompanion.app.ui.expressive.PhoneDriverConsole
import com.ridecompanion.app.ui.expressive.PhoneDriverConsoleActions
import com.ridecompanion.app.ui.expressive.PhoneDriverConsoleState
import com.ridecompanion.app.ui.expressive.RideCompanionExpressiveTheme
import org.json.JSONObject
import java.util.concurrent.Executors
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.text.DateFormat
import java.util.Date
import java.util.Calendar

internal enum class PassengerResetCommandDisposition {
    COMPLETED,
    PENDING,
    NEW,
}

internal fun passengerResetCommandDisposition(
    commandId: String,
    completedCommandId: String?,
    pendingCommandId: String?,
    appliedCommandId: String?,
    completedCommandIds: Set<String> = emptySet(),
): PassengerResetCommandDisposition = when {
    commandId == completedCommandId || commandId in completedCommandIds -> PassengerResetCommandDisposition.COMPLETED
    commandId == pendingCommandId || commandId == appliedCommandId -> PassengerResetCommandDisposition.PENDING
    else -> PassengerResetCommandDisposition.NEW
}

internal fun boundedPassengerResetCommandHistory(
    existingCommandIds: Set<String>,
    commandId: String,
    maxEntries: Int = 32,
): Set<String> = (existingCommandIds + commandId)
    .toSortedSet()
    .toList()
    .takeLast(maxEntries.coerceAtLeast(1))
    .toSet()

/**
 * A reset command with a phone-side expiry was already checked by the phone's
 * queue, which drops expired commands. Do not compare it with the tablet clock:
 * the two devices can differ by more than the short command window, which
 * rejected valid resets as expired. Older phone builds without an expiry keep
 * the request-time window.
 */
internal fun passengerResetCommandIsFresh(
    hasExpiry: Boolean,
    commandId: String,
    nowMs: Long,
    legacyMaxAgeMs: Long = 6_000L,
    clockSkewMs: Long = 1_000L,
): Boolean {
    if (hasExpiry) return true
    val issuedAtMs = commandId.toLongOrNull()
    return issuedAtMs != null && issuedAtMs > 0L &&
        issuedAtMs <= nowMs + clockSkewMs &&
        nowMs - issuedAtMs <= legacyMaxAgeMs
}

class MainActivity : ComponentActivity() {
    private var tabletBleClient: TabletBridgeClient? = null
    private var activeWebsiteCleanupCommandId: String? = null
    private val websiteCleanupRequests = linkedMapOf<String, WebsiteCleanupRequest>()
    private val resetCompletionHandler = Handler(Looper.getMainLooper())
    private var passengerTextScaleLevel = 0
    private var playerConnected = false
    private var lastSyncedTabletCrashLog: String? = null
    private var lastSyncedTabletAutoLog: String? = null
    private var lastAutoLogSyncAttemptAtMs = 0L
    private var lastPlaybackUiKey = ""
    private var expressiveScreenLogWindowAtMs = 0L
    private var expressiveScreenRefreshCount = 0
    private var phoneMusicQrLink = ""
    private var phoneMusicQrBitmap: android.graphics.Bitmap? = null
    private var phoneMusicQrImage: androidx.compose.ui.graphics.ImageBitmap? = null
    private val phoneMusicQrHandler = Handler(Looper.getMainLooper())
    private var catalogParent = "__root__"
    private var catalogOffset = 0
    private var catalogPageSize = 4
    private var catalogRequestId: String? = null
    private var catalogLoading = false
    private var catalogHasMore = false
    private var musicSearchDraft = ""
    private var pendingMusicSelectionTitle: String? = null
    private var pendingMusicSelectionRequestId: String? = null
    private var pendingMusicSelectionMediaId: String? = null
    private val pendingPlaybackSelection = PendingPlaybackSelection()
    private var lastBleConnectionGeneration = -1L
    private var lastArtworkRecoveryAtMs = 0L
    private var lastKaraokeRecoveryAtMs = 0L
    private var musicSelectionMessage: String? = null
    private val pendingQueueRequests = linkedMapOf<String, Runnable>()
    private val musicSelectionTimeout = Runnable {
        if (pendingMusicSelectionTitle != null) {
            finishMusicSelection("That song hasn't started yet. Try another result or ask your driver.")
        }
    }
    private val catalogTimeoutHandler = Handler(Looper.getMainLooper())
    private var queueFeedbackMessage: String? = null
    private val queueFeedbackTimeout = Runnable {
        queueFeedbackMessage = null
        updateExpressiveScreens()
    }
    private val catalogTimeout = Runnable {
        if (catalogLoading) {
            val searchTimedOut = catalogParent.startsWith("search:")
            catalogRequestId = null
            setCatalogLoading(false)
            val timeoutMessage = "Music search took too long. Try again or ask your driver."
            if (searchTimedOut) {
                expressiveMusicSearchError = timeoutMessage
                expressiveMusicMessage = null
            } else {
                expressiveMusicMessage = timeoutMessage
            }
            catalogMessage?.text = tr("Music search took too long. Try again or ask your driver.")
            updateExpressiveScreens()
        }
    }
    private val catalogStack = mutableListOf<String>()
    private var catalogFilterBar: LinearLayout? = null
    private val catalogFilterButtons = linkedMapOf<String, Button>()
    private var catalogItems: List<JSONObject> = emptyList()
    private var catalogFilter = "All"
    private var recentSearchPanel: LinearLayout? = null
    private var playControlLabel: TextView? = null
    private var developerPanelDialog: android.app.AlertDialog? = null
    private var updateStatusLabel: TextView? = null
    private var updateActionButton: Button? = null
    private var updateStatusReceiverRegistered = false
    // Dialog windows outlive setContentView(). Keep all tablet dialogs in the
    // current ride, including nested settings, Wi-Fi and song action sheets.
    private val passengerDialogs = java.util.WeakHashMap<android.app.Dialog, Unit>()
    private var passengerGeneration = 0L
    private var brightnessDialog: android.app.AlertDialog? = null
    private var riderNameDialog: android.app.AlertDialog? = null
    private var presenceDetectionSwitch: Switch? = null
    private var presenceDetectionStatus: TextView? = null
    private var pendingPresencePermission = false
    private val selectedPreferences = mutableMapOf<String, String>()
    private val preferenceButtons = mutableMapOf<String, List<Button>>()
    private val preferenceChoiceButtons = mutableListOf<Button>()
    private val preferenceChoiceRows = mutableListOf<LinearLayout>()
    private val quickRequestRows = mutableListOf<LinearLayout>()
    private val homeShortcutRows = mutableListOf<LinearLayout>()
    private val comfortRequestButtons = mutableListOf<Button>()
    private var sendPreferencesButton: Button? = null
    private var preferenceSummaryView: TextView? = null
    private var pendingRequestIsPreferences = false
    private var passengerRoot: View? = null
    private var activePassengerTab = "Home"
    private var phoneTabletPreviewMode = false
    private var phoneTabletPreviewCanvas: PhoneTabletPreviewCanvas? = null
    private var phoneTabletPreviewZoomLabel: TextView? = null
    private val phoneTabletPreviewBackCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            exitPhoneTabletPreview()
        }
    }
    private val karaokeBackCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            setKaraokeMode(false)
        }
    }
    private val welcomeBackCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            dismissRiderWelcome()
        }
    }
    private var renderedNightMode = false
    private var tabContentHost: FrameLayout? = null
    private var tabNavigationBar: View? = null
    private var tabItemsContainer: LinearLayout? = null
    private var compactPassengerTabs = false
    private val tabPages = linkedMapOf<String, View>()
    private val tabPageBuilders = linkedMapOf<String, () -> List<View>>()
    private val expressiveRevision = mutableIntStateOf(0)
    private val expressiveCatalogArtwork = linkedMapOf<String, androidx.compose.ui.graphics.ImageBitmap>()
    private val expressiveCatalogArtworkPending = mutableSetOf<String>()
    private var expressiveProfilePhoto: androidx.compose.ui.graphics.ImageBitmap? = null
    private var expressiveProfilePhotoData: String? = null
    private var expressiveBrightnessPreview: Int? = null
    private var expressiveComfortStatus = "Choose preferences, then send them. Quick requests notify the driver."
    private var expressiveComfortStatusError = false
    private var expressiveDriverReply = ""
    private var expressiveMusicMessage: String? = null
    private var expressiveMusicSearchError: String? = null
    private data class PassengerTabItem(
        val container: LinearLayout,
        val iconChip: FrameLayout,
        val icon: ImageView,
        val label: TextView,
    )
    private val tabItems = linkedMapOf<String, PassengerTabItem>()
    private var connectionLabel: TextView? = null
    private var trackTitle: TextView? = null
    private var trackArtist: TextView? = null
    private var dockTrackTitle: TextView? = null
    private var dockTrackArtist: TextView? = null
    private var dockArtworkView: ImageView? = null
    private var dockArtworkPlaceholder: TextView? = null
    private var musicArtworkView: ImageView? = null
    private var musicArtworkPlaceholder: TextView? = null
    private var dockPlayButton: ImageButton? = null
    private var dockPreviousButton: ImageButton? = null
    private var dockNextButton: ImageButton? = null
    private var mediaPopup: PopupWindow? = null
    private var mediaPopupTitle: TextView? = null
    private var mediaPopupArtist: TextView? = null
    private var mediaPopupIssue: TextView? = null
    private var mediaPopupArtworkView: ImageView? = null
    private var mediaPopupArtworkPlaceholder: TextView? = null
    private var mediaPopupPlayButton: ImageButton? = null
    private var mediaPopupPreviousButton: ImageButton? = null
    private var mediaPopupNextButton: ImageButton? = null
    private var currentTrackTitle = "Choose your music"
    private var currentTrackArtist = "Open Music to browse BitChord"
    private val playbackCursor = PlaybackCursor()
    private var karaokeMode = false
    private var karaokeSubscribed = false
    private var karaokeSnapshot by mutableStateOf(KaraokeSnapshot())
    private var karaokeOverlayView: ComposeView? = null
    private var welcomeOverlayView: ComposeView? = null
    private var holidayEffectView: ComposeView? = null
    private val holidayEffectState = mutableStateOf<HolidayEffect?>(null)
    private val holidayGreetingState = mutableStateOf<String?>(null)
    private val holidayHintState = mutableStateOf("")
    private val holidayTapState = mutableStateOf<HolidayTap?>(null)
    private var holidayTapSequence = 0L
    private var lastHolidayTapAtMs = 0L
    private var welcomeRiderName = ""
    private var guestWifiAvailable = false
    private var currentTrackArtwork = ""
    private var currentTrackArtworkBitmap: android.graphics.Bitmap? = null
    private var remoteNowPlayingArtwork = ""
    private val remoteCatalogArtwork = linkedMapOf<String, String>()
    private var passengerMusicRemoteClient: PassengerMusicRemoteClient? = null
    private var passengerMusicRemoteStatus = PassengerMusicRemoteStatus.DISABLED
    private var passengerMusicRemoteQr: android.graphics.Bitmap? = null
    private var passengerMusicRemoteQrImage: androidx.compose.ui.graphics.ImageBitmap? = null
    private var passengerMusicRemoteLink: String? = null
    private var lastPublishedMusicQr: String? = null
    private var remoteMusicResultOffset = 0
    private var carJamMode = false
    private var carJamSearchActive = false
    private var remoteSessionGeneration = 0
    private val carJamPolicy = CarJamPolicy(android.os.SystemClock::elapsedRealtime)
    private val pendingJamCommandIds = mutableSetOf<String>()
    private val jamQueueCallbacks = mutableMapOf<String, (Boolean?) -> Unit>()
    private var lastPassengerMusicRemoteState: String? = null
    private val processedRemoteMusicCommandResults = linkedMapOf<String, Pair<Boolean, String>>()
    private val passengerMusicRemoteHandler = Handler(Looper.getMainLooper())
    private var stateUpdatePending = false
    private val passengerMusicRemoteStateUpdate = Runnable {
        stateUpdatePending = false
        publishPassengerMusicRemoteState()
    }
    @Volatile private var trackArtworkGeneration = 0
    private var currentTrackPlaying = false
    private var currentTrackPlaybackError = false
    private var brightnessSeekBar: SeekBar? = null
    private var brightnessValueLabel: TextView? = null
    private var transportStatus: TextView? = null
    private var playButton: ImageButton? = null
    private val transportButtons = mutableListOf<ImageButton>()
    private var pairButton: Button? = null
    private var connectionHealthStatus: TextView? = null
    private var searchField: EditText? = null
    private var catalogResults: LinearLayout? = null
    private var catalogMessage: TextView? = null
    private var catalogProgress: android.widget.ProgressBar? = null
    private var catalogBackButton: Button? = null
    private var catalogMoreButton: Button? = null
    private var screensaverStatus: TextView? = null
    private var screensaverDiagnostics: TextView? = null
    private var driverNameView: TextView? = null
    private var driverProfileInitial: TextView? = null
    private var driverProfilePhotoView: ImageView? = null
    private var driverProfileEditorPhotoView: ImageView? = null
    private var driverProfileEditorPhotoPlaceholder: TextView? = null
    private var driverProfileHero: LinearLayout? = null
    private var driverProfileIntro: LinearLayout? = null
    private var driverProfileAboutCard: LinearLayout? = null
    private var driverNoteView: TextView? = null
    private var driverProfileAboutContainer: LinearLayout? = null
    private var weatherView: TextView? = null
    private var weatherCardView: View? = null
    private var weatherTipView: TextView? = null
    private var localGuideContainer: LinearLayout? = null
    private var musicShortcuts: LinearLayout? = null
    private var musicPicksStatusView: TextView? = null
    private var savedMusicPicks: JSONObject? = null
    private var savedLocalGuide: JSONObject? = null
    private var requestStatusView: TextView? = null
    private var pendingRequestId: String? = null
    private var requestTimeoutHandler = Handler(Looper.getMainLooper())
    private val requestTimeout = Runnable {
        if (pendingRequestId != null) {
            setExpressiveComfortStatus("No delivery confirmation. Please tell your driver directly.", isError = true)
            pendingRequestId = null
            pendingRequestIsPreferences = false
            setComfortControlsEnabled(true)
            updateExpressiveScreens()
        }
    }
    private var displayLanguageButton: TextView? = null
    private var displayScaleButton: Button? = null
    private var bottomTextSizeButton: TextView? = null
    private var quietButton: Button? = null
    private var homeQuietButton: Button? = null
    private var quietStatusView: TextView? = null
    private var adsPausedForRide = false
    private val legacyPixelWord = Regex("\\bPixel\\b", RegexOption.IGNORE_CASE)
    private var musicAvailable = false
    private var weatherAreaValue = ""
    private var weatherSummaryValue = ""
    private var weatherTipValue = ""
    private var weatherForecastDays: List<WeatherForecastDay> = emptyList()
    private var weatherForecastHours: List<WeatherForecastHour> = emptyList()
    @Volatile private var localWeatherRefreshInFlight = false
    private val phoneConsoleState = mutableStateOf(
        PhoneDriverConsoleState(
            pairingCode = "",
            accessStatus = "",
            accessLabel = "",
            bridgeStatus = "",
            passengerNotificationStatus = "",
            passengerNotificationLabel = "",
            resetStatus = "",
            automaticResetEnabled = false,
            weatherStatus = "",
        ),
    )
    private val weatherExpiryHandler = Handler(Looper.getMainLooper())
    private val weatherExpiryCheck = Runnable { expirePassengerWeatherIfNeeded() }
    private val weatherPrefsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        if (!isTablet && key in setOf("weather_area", "weather_summary", "weather_tip", "weather_updated_at", "weather_expires_at", "weather_forecast", "weather_hourly", "weather_provider", "weather_city", "weather_auto_location")) {
            phoneConsoleState.value = phoneConsoleState.value.copy(weatherStatus = phoneWeatherStatusText(prefs))
        }
    }
    private var driverProfileValues = mapOf(
        "driver_hometown" to "",
        "driver_favorite_food" to "",
        "driver_hobby" to "",
        "driver_favorite_team" to "",
        "driver_ask_about" to "",
        "driver_tip_goal" to "",
        "driver_tip_venmo" to "",
        "driver_tip_cashapp" to "",
        "driver_tip_zelle" to "",
        "driver_tip_paypal" to "",
        "driver_tip_other" to "",
    )
    private var steadlaneRideState by mutableStateOf(SteadlaneRideState())
    private var pixelResetReceiverRegistered = false
    private var pendingBridgeStartAfterPermissions = false
    private var pendingAutoResetEnable = false
    private var tabletBatteryLevel: Int? = null
    private var tabletBatteryCharging: Boolean? = null
    private var notificationAccessSettingsPending = false
    private var liveUpdatePromotionSettingsUnavailable = false
    private val profileImageExecutor = Executors.newSingleThreadExecutor()
    private val catalogArtworkExecutor = ThreadPoolExecutor(
        1,
        1,
        0L,
        TimeUnit.MILLISECONDS,
        ArrayBlockingQueue<Runnable>(MAX_PENDING_CATALOG_ARTWORK_TASKS),
        ThreadFactory { task ->
            Thread(task, "RideCompanion-Catalog-Artwork").apply {
                priority = Thread.MIN_PRIORITY
                isDaemon = true
            }
        },
        ThreadPoolExecutor.AbortPolicy(),
    )
    private val trackArtworkExecutor = ThreadPoolExecutor(
        1,
        1,
        0L,
        TimeUnit.MILLISECONDS,
        ArrayBlockingQueue<Runnable>(1),
        ThreadFactory { task ->
            Thread(task, "RideCompanion-Now-Playing-Artwork").apply {
                priority = Thread.NORM_PRIORITY
                isDaemon = true
            }
        },
        ThreadPoolExecutor.DiscardOldestPolicy(),
    )
    @Volatile
    private var catalogArtworkGeneration = 0
    private val updateStatusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ReleaseUpdater.ACTION_UPDATE_STATUS) refreshUpdateSettingsUi()
        }
    }
    private val pixelResetStatusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) {
            when (intent?.action) {
                BridgeProtocol.ACTION_RESET_STATUS -> {
                    val undoSeconds = intent.getIntExtra(BridgeProtocol.EXTRA_UNDO_SECONDS, 0).coerceIn(0, 60)
                    phoneConsoleState.value = phoneConsoleState.value.copy(
                        resetStatus = intent.getStringExtra(BridgeProtocol.EXTRA_RESET_STATUS).orEmpty(),
                        currentRiderName = PassengerName.normalizeFirstName(
                            getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
                                .getString("current_rider_name", "").orEmpty(),
                        ).orEmpty(),
                        nextPassengerUndoSeconds = undoSeconds,
                    )
                    refreshReadinessUi()
                }
                PixelBridgeService.ACTION_BRIDGE_STATUS -> {
                    val status = intent.getStringExtra(PixelBridgeService.EXTRA_BRIDGE_STATUS).orEmpty()
                    phoneConsoleState.value = phoneConsoleState.value.copy(
                        bridgeStatus = normalizeLegacyDeviceCopy(status),
                    )
                    refreshReadinessUi()
                }
                PixelBridgeService.ACTION_RIDER_NAME_UPDATED -> {
                    val riderName = PassengerName.normalizeFirstName(
                        intent.getStringExtra(PixelBridgeService.EXTRA_RIDER_NAME).orEmpty(),
                    ).orEmpty()
                    phoneConsoleState.value = phoneConsoleState.value.copy(currentRiderName = riderName)
                }
                PixelBridgeService.ACTION_TABLET_CONNECTION -> {
                    phoneConsoleState.value = phoneConsoleState.value.copy(
                        tabletConnectionStatus = intent.getStringExtra(PixelBridgeService.EXTRA_TABLET_CONNECTION_STATUS).orEmpty(),
                    )
                    refreshReadinessUi()
                }
                PixelBridgeService.ACTION_TABLET_STATUS -> {
                    updateTabletBatteryUi()
                    refreshReadinessUi()
                }
                PixelBridgeService.ACTION_MANUAL_RESET_COMMITTED -> {
                    updateSteadlaneRideUi()
                    updateCurrentRiderNameUi()
                    refreshReadinessUi()
                }
                PixelBridgeService.ACTION_CRASH_LOG_UPDATED -> updateCrashLogUi()
                PixelBridgeService.ACTION_MUSIC_QR_UPDATED -> updatePhoneMusicQrUi()
            }
        }
    }
    private var tabletBatteryReceiverRegistered = false
    private val tabletBatteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (!isTablet || intent?.action != Intent.ACTION_BATTERY_CHANGED) return
            val level = intent.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100)
            val percent = if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else null
            val status = intent.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1)
            val charging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
                status == android.os.BatteryManager.BATTERY_STATUS_FULL
            val changed = percent != tabletBatteryLevel || charging != tabletBatteryCharging
            tabletBatteryLevel = percent
            tabletBatteryCharging = charging
            if (changed) sendTabletStatus()
        }
    }
    private val weatherExecutor = Executors.newSingleThreadExecutor()
    private val adMediaAuditExecutor = Executors.newSingleThreadExecutor()
    private var adMediaAuditGeneration = 0
    private val idleHandler = Handler(Looper.getMainLooper())
    private val nightDisplayHandler = Handler(Looper.getMainLooper())
    private val nightDisplayTick = object : Runnable {
        override fun run() {
            if (!isTablet || isFinishing) return
            refreshNightDisplay(rebuild = true)
            nightDisplayHandler.postDelayed(this, NIGHT_DISPLAY_CHECK_MS)
        }
    }
    private val idleScreensaver = Runnable {
        if (isTablet && !isFinishing && !karaokeMode && welcomeRiderName.isBlank() && !adsPausedForRide && loadAdUris().isNotEmpty()) {
            startActivity(Intent(this, AdScreensaverActivity::class.java))
        }
    }

    private val isTablet: Boolean
        get() = resources.configuration.smallestScreenWidthDp >= 600

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.install(this)
        AutoLog.install(applicationContext)
        AutoLog.log(
            "app",
            "${if (isTablet) "tablet" else "phone app"} start ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
        )
        migrateLegacySecrets()
        if (!isTablet) {
            getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
                .registerOnSharedPreferenceChangeListener(weatherPrefsListener)
        }
        if (isTablet && loadAdUris().isNotEmpty()) auditSelectedAdMedia()
        onBackPressedDispatcher.addCallback(this, phoneTabletPreviewBackCallback)
        onBackPressedDispatcher.addCallback(this, karaokeBackCallback)
        onBackPressedDispatcher.addCallback(this, welcomeBackCallback)
        window.requestFeature(android.view.Window.FEATURE_NO_TITLE)
        renderedNightMode = PassengerDisplaySettings.isNightMode(this)
        if (!isTablet) {
            WindowCompat.enableEdgeToEdge(window)
            applyPhoneSystemBarAppearance()
        }

        if (!isTablet) {
            showPixelSetup()
            handleEditRiderNameIntent(intent)
        } else if (getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
                .getString(DEVELOPER_PIN_HASH_KEY, null).isNullOrBlank()
        ) {
            // The first PIN must be created before handing the tablet to riders.
            showDeveloperPinSetup(initialSetup = true)
        } else {
            showPassengerLauncher()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && (isTablet || phoneTabletPreviewMode)) applyTabletFullscreen()
    }

    @SuppressLint("NewApi")
    private fun applyTabletFullscreen() {
        val controller = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.decorView.windowInsetsController
        } else null
        if (controller != null) {
            controller.systemBarsBehavior =
                android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(
                android.view.WindowInsets.Type.statusBars() or
                    android.view.WindowInsets.Type.navigationBars() or
                    android.view.WindowInsets.Type.captionBar(),
            )
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        }
    }

    @SuppressLint("NewApi")
    private fun restorePhoneSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.decorView.windowInsetsController?.show(
                android.view.WindowInsets.Type.statusBars() or
                    android.view.WindowInsets.Type.navigationBars() or
                    android.view.WindowInsets.Type.captionBar(),
            )
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
                View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
        WindowCompat.enableEdgeToEdge(window)
        applyPhoneSystemBarAppearance()
    }

    private fun applyPhoneSystemBarAppearance() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !renderedNightMode
            isAppearanceLightNavigationBars = !renderedNightMode
        }
    }

    private fun showPhoneTabletPreview() {
        if (isTablet || phoneTabletPreviewMode) return
        phoneTabletPreviewMode = true
        phoneTabletPreviewBackCallback.isEnabled = true
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        savedMusicPicks = runCatching { JSONObject(prefs.getString("tablet_music_picks_payload", "").orEmpty()) }.getOrNull()
        savedLocalGuide = runCatching { JSONObject(prefs.getString("tablet_local_guide_payload", "").orEmpty()) }.getOrNull()
        passengerTextScaleLevel = prefs.getInt(
            "passenger_text_scale_level",
            if (prefs.getBoolean("large_passenger_text", false)) 1 else 0,
        ).coerceIn(0, 2)
        driverProfileValues = DRIVER_PROFILE_KEYS.associateWith { key -> prefs.getString(key, "").orEmpty() }
        steadlaneRideState = SteadlaneRideSupport.decodeJson(
            prefs.getString(SteadlaneRideSupport.PREF_STEADLANE_RIDE, "").orEmpty(),
        )
        adsPausedForRide = prefs.getBoolean("ads_paused_for_ride", prefs.getBoolean("quiet_for_ride", false))
        expressiveDriverReply = prefs.getString(PREF_LAST_DRIVER_REPLY_TEXT, "").orEmpty()
        loadFreshWeather(prefs)
        loadExpressiveProfilePhoto()
        activePassengerTab = "Home"
        val previewRoot = buildPassengerScreen()
        passengerRoot = previewRoot
        setContentView(buildPhoneTabletPreviewShell(previewRoot))
        applyTabletFullscreen()
        window.setSoftInputMode(
            android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or
                android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
        )
        previewRoot.isFocusableInTouchMode = true
        previewRoot.requestFocus()
    }

    private fun exitPhoneTabletPreview() {
        if (!phoneTabletPreviewMode) return
        phoneTabletPreviewMode = false
        phoneTabletPreviewBackCallback.isEnabled = false
        passengerRoot?.let(::disposePassengerCompositions)
        passengerRoot = null
        phoneTabletPreviewCanvas = null
        phoneTabletPreviewZoomLabel = null
        tabContentHost = null
        tabNavigationBar = null
        tabPages.clear()
        tabPageBuilders.clear()
        tabItems.clear()
        restorePhoneSystemBars()
        showPixelSetup()
    }

    private fun disposePassengerCompositions(view: View) {
        if (view is ComposeView) {
            view.disposeComposition()
            return
        }
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) disposePassengerCompositions(view.getChildAt(index))
        }
    }

    private fun showPassengerLauncher() {
        guestWifiAvailable = WifiQrCode.load(this) is WifiCredentialLoad.Configured
        upgradeLegacyBusinessAds()
        ensureDefaultBusinessAdsLoaded()
        ensureAdSpaceHouseAdLoaded()
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        if (!prefs.contains(DISPLAY_DEFAULTS_KEY)) saveDisplayDefaults()
        savedMusicPicks = runCatching { JSONObject(prefs.getString("tablet_music_picks_payload", "").orEmpty()) }.getOrNull()
        savedLocalGuide = runCatching { JSONObject(prefs.getString("tablet_local_guide_payload", "").orEmpty()) }.getOrNull()
        passengerTextScaleLevel = prefs.getInt(
            "passenger_text_scale_level",
            if (prefs.getBoolean("large_passenger_text", false)) 1 else 0,
        ).coerceIn(0, 2)
        loadFreshWeather(prefs)
        adsPausedForRide = prefs.getBoolean("ads_paused_for_ride", prefs.getBoolean("quiet_for_ride", false))
        expressiveDriverReply = prefs.getString(PREF_LAST_DRIVER_REPLY_TEXT, "").orEmpty()
        loadExpressiveProfilePhoto()
        passengerRoot = buildPassengerScreen()
        setContentView(passengerRoot)
        applyTabletFullscreen()
        window.setSoftInputMode(
            android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or
                android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
        )
        passengerRoot?.isFocusableInTouchMode = true
        passengerRoot?.requestFocus()
        applySavedBrightness()
        tabletBleClient = TabletBridgeClient(this) { payload -> renderPlayerState(payload) }
        AutoLog.log("app", "passenger screen ready; table bridge created")
        if (hasBluetoothPermissions(advertise = false)) tabletBleClient?.connectSaved()
        startPassengerMusicRemoteSession()
    }

    private fun buildPassengerScreen(): View {
        lastPlaybackUiKey = ""
        tabPages.clear()
        tabPageBuilders.clear()
        tabItems.clear()
        refreshHolidayEffect()
        val root = FrameLayout(this).apply {
            setBackgroundColor(backgroundColor(PAGE))
        }
        val shell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(backgroundColor(PAGE))
        }
        val contentFrame = FrameLayout(this).apply {
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setBackgroundColor(backgroundColor(PAGE))
        }
        val contentHost = FrameLayout(this).apply {
            setBackgroundColor(backgroundColor(PAGE))
            clipToPadding = false
        }
        tabContentHost = contentHost

        val compact = !phoneTabletPreviewMode && (
            resources.configuration.screenWidthDp < 900 ||
                resources.configuration.screenHeightDp < 520 ||
                (resources.configuration.screenWidthDp < 1120 && PassengerDisplaySettings.textScale(this) >= 1.4f)
            )
        compactPassengerTabs = compact
        val sidePanelWidthDp = when {
            phoneTabletPreviewMode -> 216
            resources.configuration.screenWidthDp < 900 -> 176
            resources.configuration.screenWidthDp < 1200 -> 200
            else -> 224
        }
        val sideRail = ComposeView(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            contentDescription = tr("Bluetooth status, time, and passenger sections")
            setContent {
                val revision = expressiveRevision.intValue
                if (revision >= 0) {
                    val baseDensity = LocalDensity.current
                    val textScale = PassengerDisplaySettings.textScale(this@MainActivity)
                    CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * textScale)) {
                        RideCompanionExpressiveTheme(isDark = PassengerDisplaySettings.isNightMode(this@MainActivity)) {
                            PassengerSideRail(
                                state = PassengerSideRailState(
                                    selectedTab = dockTabFor(activePassengerTab),
                                    phoneConnected = playerConnected,
                                    driverSettingsEnabled = !phoneTabletPreviewMode,
                                ),
                                copy = expressiveSideRailCopy(),
                                enabledWebApps = enabledPassengerWebApps(),
                                onTabSelected = { selected ->
                                    val tab = passengerTabName(selected)
                                    showPassengerTab(tab)
                                },
                                onWebAppSelected = { selected ->
                                    if (!phoneTabletPreviewMode) openPassengerWebApp(selected)
                                },
                                onDriverSettingsSelected = {
                                    if (!phoneTabletPreviewMode) requestDeveloperPanelAccess()
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
        if (!compact) {
            contentFrame.addView(sideRail, FrameLayout.LayoutParams(dp(104), -1, Gravity.START or Gravity.TOP))
        }
        val mediaPanel = ComposeView(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            contentDescription = tr("Now playing and playback controls")
            setContent {
                val revision = expressiveRevision.intValue
                if (revision >= 0) {
                    val media = PassengerDockMediaState(
                        title = tr(currentTrackTitle),
                        artist = tr(currentTrackArtist),
                        artwork = currentTrackArtworkBitmap?.takeIf { !it.isRecycled }?.asImageBitmap(),
                        isPlaying = currentTrackPlaying,
                        controlsEnabled = playerConnected && musicAvailable && !phoneTabletPreviewMode,
                    )
                    val baseDensity = LocalDensity.current
                    val textScale = PassengerDisplaySettings.textScale(this@MainActivity)
                    CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * textScale)) {
                        RideCompanionExpressiveTheme(isDark = PassengerDisplaySettings.isNightMode(this@MainActivity)) {
                            PassengerMediaSidePanel(
                                state = PassengerDockState(
                                    phoneConnected = playerConnected,
                                    media = media,
                                    isNightMode = PassengerDisplaySettings.isNightMode(this@MainActivity),
                                    languageCode = currentLanguageCode(),
                                    compact = compact,
                                    remoteQr = passengerMusicRemoteQrImage.takeIf {
                                        passengerMusicRemoteStatus == PassengerMusicRemoteStatus.CONNECTED
                                    },
                                    remoteStatus = passengerMusicRemoteStatusText(),
                                    remoteHint = passengerMusicRemoteHintText(),
                                    jam = if (carJamMode) com.ridecompanion.app.ui.expressive.TabletJam(
                                        remoteSessionGeneration, carJamPolicy.avatars, carJamPolicy.face("tablet"),
                                        carJamPolicy.requests().map(::jamRow), carJamPolicy.picks().map(::jamRow),
                                        jamResults().map(::jamRow), catalogLoading, ::tabletJamAction,
                                    ) else null,
                                ),
                                copy = expressiveDockCopy(),
                                actions = PassengerDockActions(
                                    onOpenMediaControls = { if (!phoneTabletPreviewMode) showMediaPopup() },
                                    onOpenKaraoke = { if (!phoneTabletPreviewMode) setKaraokeMode(true) },
                                    onPrevious = { if (!phoneTabletPreviewMode) sendControl("previous") },
                                    onTogglePlayback = { if (!phoneTabletPreviewMode) sendControl("toggle") },
                                    onNext = { if (!phoneTabletPreviewMode) sendControl("next") },
                                    onBrightnessNight = { if (!phoneTabletPreviewMode) showBrightnessPicker() },
                                    onTextSize = { if (!phoneTabletPreviewMode) cyclePassengerTextScale() },
                                    onLanguage = { if (!phoneTabletPreviewMode) choosePassengerLanguage() },
                                    onRestMode = {
                                        if (!phoneTabletPreviewMode) startActivity(Intent(this@MainActivity, RestModeActivity::class.java))
                                    },
                                ),
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
        contentFrame.addView(contentHost, FrameLayout.LayoutParams(-1, -1).apply {
            marginStart = if (compact) 0 else dp(112)
            marginEnd = if (compact) 0 else dp(sidePanelWidthDp + 16)
        })
        if (!compact) {
            contentFrame.addView(mediaPanel, FrameLayout.LayoutParams(
                dp(sidePanelWidthDp),
                -1,
                Gravity.END or Gravity.TOP,
            ).apply {
                marginEnd = dp(8)
            })
        }
        karaokeOverlayView = ComposeView(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            visibility = if (karaokeMode) View.VISIBLE else View.GONE
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            contentDescription = tr("Karaoke display")
            setContent {
                val revision = expressiveRevision.intValue
                if (revision >= 0 && karaokeMode) {
                    val baseDensity = LocalDensity.current
                    val textScale = PassengerDisplaySettings.textScale(this@MainActivity)
                    CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * textScale)) {
                        RideCompanionExpressiveTheme(isDark = PassengerDisplaySettings.isNightMode(this@MainActivity)) {
                            PassengerKaraokeOverlay(
                                artwork = currentTrackArtworkBitmap?.takeIf { !it.isRecycled && playerConnected && musicAvailable }?.asImageBitmap(),
                                title = tr(currentTrackTitle),
                                artist = tr(currentTrackArtist),
                                snapshot = karaokeSnapshot,
                                isNightMode = PassengerDisplaySettings.isNightMode(this@MainActivity),
                                controlsEnabled = playerConnected && musicAvailable && !phoneTabletPreviewMode,
                                isPlaying = currentTrackPlaying,
                                copy = passengerKaraokeCopy(),
                                actions = PassengerKaraokeActions(
                                    onClose = { setKaraokeMode(false) },
                                    onRetry = { sendKaraokeSubscription(true) },
                                    onPrevious = { if (!phoneTabletPreviewMode) sendControl("previous") },
                                    onTogglePlayback = { if (!phoneTabletPreviewMode) sendControl("toggle") },
                                    onNext = { if (!phoneTabletPreviewMode) sendControl("next") },
                                ),
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
        contentFrame.addView(karaokeOverlayView, FrameLayout.LayoutParams(-1, -1))
        shell.addView(contentFrame, LinearLayout.LayoutParams(-1, 0, 1f))
        val compactMediaBar = ComposeView(this).apply {
            visibility = if (compact) View.VISIBLE else View.GONE
            setBackgroundColor(Color.TRANSPARENT)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            contentDescription = tr("Now playing and playback controls")
            setContent {
                val revision = expressiveRevision.intValue
                if (revision >= 0) {
                    val media = PassengerDockMediaState(
                        title = tr(currentTrackTitle),
                        artist = tr(currentTrackArtist),
                        artwork = currentTrackArtworkBitmap?.takeIf { !it.isRecycled }?.asImageBitmap(),
                        isPlaying = currentTrackPlaying,
                        controlsEnabled = playerConnected && musicAvailable && !phoneTabletPreviewMode,
                    )
                    val baseDensity = LocalDensity.current
                    val textScale = PassengerDisplaySettings.textScale(this@MainActivity)
                    CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * textScale)) {
                        RideCompanionExpressiveTheme(isDark = PassengerDisplaySettings.isNightMode(this@MainActivity)) {
                            PassengerCompactNowPlayingBar(
                                state = PassengerDockState(
                                    media = media,
                                    isNightMode = PassengerDisplaySettings.isNightMode(this@MainActivity),
                                    languageCode = currentLanguageCode(),
                                    compact = true,
                                    phoneConnected = playerConnected,
                                ),
                                copy = expressiveDockCopy(),
                                actions = PassengerDockActions(
                                    onOpenMediaControls = { if (!phoneTabletPreviewMode) showMediaPopup() },
                                    onOpenKaraoke = { if (!phoneTabletPreviewMode) setKaraokeMode(true) },
                                    onPrevious = { if (!phoneTabletPreviewMode) sendControl("previous") },
                                    onTogglePlayback = { if (!phoneTabletPreviewMode) sendControl("toggle") },
                                    onNext = { if (!phoneTabletPreviewMode) sendControl("next") },
                                    onBrightnessNight = { if (!phoneTabletPreviewMode) showBrightnessPicker() },
                                    onTextSize = { if (!phoneTabletPreviewMode) cyclePassengerTextScale() },
                                    onLanguage = { if (!phoneTabletPreviewMode) choosePassengerLanguage() },
                                    onRestMode = { if (!phoneTabletPreviewMode) startActivity(Intent(this@MainActivity, RestModeActivity::class.java)) },
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
        shell.addView(compactMediaBar, LinearLayout.LayoutParams(-1, -2).apply {
            marginStart = dp(8)
            marginEnd = dp(8)
            bottomMargin = dp(4)
        })

        val compactNavigation = ComposeView(this).apply {
            visibility = if (compact) View.VISIBLE else View.GONE
            setBackgroundColor(Color.TRANSPARENT)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val revision = expressiveRevision.intValue
                if (revision >= 0) {
                    val baseDensity = LocalDensity.current
                    val textScale = PassengerDisplaySettings.textScale(this@MainActivity)
                    CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * textScale)) {
                        RideCompanionExpressiveTheme(isDark = PassengerDisplaySettings.isNightMode(this@MainActivity)) {
                            PassengerCompactNavigationBar(
                                state = PassengerSideRailState(
                                    selectedTab = dockTabFor(activePassengerTab),
                                    phoneConnected = playerConnected,
                                    driverSettingsEnabled = !phoneTabletPreviewMode,
                                ),
                                copy = expressiveSideRailCopy(),
                                onTabSelected = { selected -> showPassengerTab(passengerTabName(selected)) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
        tabNavigationBar = compactNavigation
        tabItemsContainer = null
        shell.addView(compactNavigation, LinearLayout.LayoutParams(-1, -2).apply {
            marginStart = dp(8)
            marginEnd = dp(8)
            bottomMargin = dp(8)
        })

        ViewCompat.setOnApplyWindowInsetsListener(shell) { _, insets ->
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            if (compact) {
                compactMediaBar.visibility = if (imeVisible) View.GONE else View.VISIBLE
                compactNavigation.visibility = if (imeVisible) View.GONE else View.VISIBLE
            } else {
                sideRail.visibility = if (imeVisible) View.GONE else View.VISIBLE
                mediaPanel.visibility = if (imeVisible) View.GONE else View.VISIBLE
                compactMediaBar.visibility = View.GONE
                compactNavigation.visibility = View.GONE
            }
            (contentHost.layoutParams as? FrameLayout.LayoutParams)?.let { params ->
                val sideMargin = if (compact || imeVisible) 0 else dp(112)
                val mediaMargin = if (compact || imeVisible) 0 else dp(sidePanelWidthDp + 16)
                if (params.marginStart != sideMargin || params.marginEnd != mediaMargin) {
                    params.marginStart = sideMargin
                    params.marginEnd = mediaMargin
                    contentHost.layoutParams = params
                }
            }
            insets
        }
        ViewCompat.requestApplyInsets(shell)

        tabPageBuilders["Home"] = { listOf(buildExpressivePage("Home")) }
        tabPageBuilders["Music"] = { listOf(buildExpressivePage("Music")) }
        tabPageBuilders["Comfort"] = { listOf(buildExpressivePage("Comfort")) }
        tabPageBuilders["Fun"] = { listOf(buildExpressivePage("Fun")) }
        tabPageBuilders["Info"] = { listOf(buildExpressivePage("Info")) }
        showPassengerTab(activePassengerTab)
        welcomeOverlayView = ComposeView(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            visibility = if (welcomeRiderName.isNotBlank() && !phoneTabletPreviewMode) View.VISIBLE else View.GONE
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            contentDescription = tr("Welcome screen")
            setContent {
                val revision = expressiveRevision.intValue
                val riderName = welcomeRiderName
                if (revision >= 0 && riderName.isNotBlank() && !phoneTabletPreviewMode) {
                    val baseDensity = LocalDensity.current
                    val textScale = PassengerDisplaySettings.textScale(this@MainActivity)
                    CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * textScale)) {
                        RideCompanionExpressiveTheme(isDark = PassengerDisplaySettings.isNightMode(this@MainActivity)) {
                            PassengerWelcomeOverlay(
                                riderName = riderName,
                                copy = PassengerScreenCopy(::tr),
                                onContinue = { dismissRiderWelcome() },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
        val showHolidayEffect = holidayEffectState.value != null && isTablet && !phoneTabletPreviewMode
        holidayEffectView = ComposeView(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            visibility = if (showHolidayEffect) View.VISIBLE else View.GONE
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val revision = expressiveRevision.intValue
                val effect = holidayEffectState.value
                if (revision >= 0 && effect != null && isTablet && !phoneTabletPreviewMode) {
                    val baseDensity = LocalDensity.current
                    val textScale = PassengerDisplaySettings.textScale(this@MainActivity)
                    CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * textScale)) {
                        RideCompanionExpressiveTheme(isDark = PassengerDisplaySettings.isNightMode(this@MainActivity)) {
                            HolidayEffectsOverlay(
                                effect = effect,
                                greeting = holidayGreetingState.value,
                                hint = holidayHintState.value,
                                tap = holidayTapState.value,
                                isNightMode = PassengerDisplaySettings.isNightMode(this@MainActivity),
                                dismissLabel = tr("Clear effect"),
                                onDismiss = { dismissHolidayEffect() },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
        root.addView(shell, FrameLayout.LayoutParams(-1, -1))
        root.addView(holidayEffectView, FrameLayout.LayoutParams(-1, -1))
        root.addView(welcomeOverlayView, FrameLayout.LayoutParams(-1, -1))
        welcomeBackCallback.isEnabled = isTablet && welcomeRiderName.isNotBlank() && !phoneTabletPreviewMode
        return root
    }

    private fun buildPhoneTabletPreviewShell(content: View): View {
        val shell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(backgroundColor(PAGE))
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        val controls = column().apply {
            setPadding(dp(13), dp(9), dp(13), dp(9))
            background = roundedBackground(SOFT_GREEN, 18, LINE)
        }
        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val description = column().apply {
            addView(text(tr("Tablet preview · read-only"), 15f, INK, bold = true))
            addView(text(tr("16:10 view · taps won't change the tablet"), 12f, MUTED))
        }
        titleRow.addView(description, LinearLayout.LayoutParams(0, -2, 1f))
        titleRow.addView(secondaryButton(tr("Exit preview")) { exitPhoneTabletPreview() }.apply {
            contentDescription = tr("Exit tablet preview")
            textSize = scaled(13f)
        }, LinearLayout.LayoutParams(-2, dp(48)).apply { marginStart = dp(8) })
        controls.addView(titleRow)

        val zoomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, 0)
        }
        zoomRow.addView(secondaryButton("−") {
            phoneTabletPreviewCanvas?.adjustZoom(0.8f)
        }.apply {
            contentDescription = tr("Zoom out of tablet preview")
            textSize = scaled(21f)
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        phoneTabletPreviewZoomLabel = text(tr("Fit · 100%"), 13f, MUTED, bold = true).apply {
            gravity = Gravity.CENTER
            contentDescription = "${tr("Tablet preview zoom")}: 100%"
        }
        zoomRow.addView(phoneTabletPreviewZoomLabel, LinearLayout.LayoutParams(0, dp(48), 1.5f))
        zoomRow.addView(secondaryButton(tr("Fit")) {
            phoneTabletPreviewCanvas?.resetZoom()
        }.apply {
            contentDescription = tr("Fit tablet preview to screen")
        }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(5); marginEnd = dp(5) })
        zoomRow.addView(secondaryButton("+") {
            phoneTabletPreviewCanvas?.adjustZoom(1.25f)
        }.apply {
            contentDescription = tr("Zoom in on tablet preview")
            textSize = scaled(21f)
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        controls.addView(zoomRow)
        controls.addView(text(tr("Pinch to zoom · drag when zoomed"), 12f, MUTED).apply {
            setPadding(0, dp(4), 0, 0)
        })
        shell.addView(controls, LinearLayout.LayoutParams(-1, -2))

        val viewport = FrameLayout(this).apply {
            clipChildren = true
            clipToPadding = true
            setPadding(dp(2), dp(10), dp(2), dp(2))
        }
        val canvas = PhoneTabletPreviewCanvas(this) { zoom -> updatePhoneTabletPreviewZoom(zoom) }
        phoneTabletPreviewCanvas = canvas
        canvas.setContent(content)
        viewport.addView(canvas, FrameLayout.LayoutParams(-1, -1))
        shell.addView(viewport, LinearLayout.LayoutParams(-1, 0, 1f))
        return shell
    }

    private fun updatePhoneTabletPreviewZoom(zoom: Float) {
        val percent = (zoom * 100f).toInt().coerceIn(100, 300)
        phoneTabletPreviewZoomLabel?.text = if (percent == 100) tr("Fit · 100%") else "$percent%"
        phoneTabletPreviewZoomLabel?.contentDescription = "${tr("Tablet preview zoom")}: $percent%"
    }

    private inner class PhoneTabletPreviewCanvas(
        context: Context,
        private val onZoomChanged: (Float) -> Unit,
    ) : FrameLayout(context) {
        private var canvasContent: View? = null
        private var zoom = 1f
        private var fitScale = 1f
        private var translateX = 0f
        private var translateY = 0f
        private var hasInitialLayout = false
        private var scaleGestureActive = false
        private var isPanning = false
        private var downX = 0f
        private var downY = 0f
        private var lastX = 0f
        private var lastY = 0f
        private var lastScaleEventTime = Long.MIN_VALUE
        private var lastScaleEventAction = -1
        private var lastScalePointerCount = -1
        private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                scaleGestureActive = true
                isPanning = false
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                scaleAround(detector.scaleFactor, detector.focusX, detector.focusY)
                return true
            }
        })

        init {
            background = roundedBackground(Color.WHITE, 16, LINE)
            clipToOutline = true
            clipChildren = true
            clipToPadding = true
            elevation = dp(3).toFloat()
            isFocusable = true
        }

        fun setContent(view: View) {
            canvasContent = view
            addView(view, LayoutParams(dp(PREVIEW_CANVAS_WIDTH_DP), dp(PREVIEW_CANVAS_HEIGHT_DP)))
        }

        fun adjustZoom(factor: Float) {
            val next = (zoom * factor).coerceIn(1f, MAX_PREVIEW_ZOOM)
            if (next == zoom) return
            zoom = next
            centerIfFitted()
            applyTransform()
            onZoomChanged(zoom)
        }

        fun resetZoom() {
            zoom = 1f
            translateX = 0f
            translateY = 0f
            centerIfFitted()
            applyTransform()
            onZoomChanged(zoom)
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val width = resolveSize(suggestedMinimumWidth, widthMeasureSpec)
            val height = resolveSize(suggestedMinimumHeight, heightMeasureSpec)
            setMeasuredDimension(width, height)
            canvasContent?.measure(
                MeasureSpec.makeMeasureSpec(dp(PREVIEW_CANVAS_WIDTH_DP), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(dp(PREVIEW_CANVAS_HEIGHT_DP), MeasureSpec.EXACTLY),
            )
        }

        override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
            val content = canvasContent ?: return
            content.layout(0, 0, content.measuredWidth, content.measuredHeight)
            fitScale = minOf(width.toFloat() / content.measuredWidth.coerceAtLeast(1), height.toFloat() / content.measuredHeight.coerceAtLeast(1))
            if (!hasInitialLayout) {
                hasInitialLayout = true
                onZoomChanged(zoom)
            }
            centerIfFitted()
            clampTranslation()
            applyTransform()
        }

        override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                downX = event.x
                downY = event.y
                lastX = event.x
                lastY = event.y
                isPanning = false
            }
            feedScaleDetector(event)
            if (scaleGestureActive || scaleDetector.isInProgress) {
                if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                    scaleGestureActive = false
                }
                return true
            }
            if (event.actionMasked == MotionEvent.ACTION_MOVE && zoom > 1f) {
                val dx = event.x - downX
                val dy = event.y - downY
                if (dx * dx + dy * dy > touchSlop * touchSlop) isPanning = true
            }
            if (isPanning) return true
            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                isPanning = false
            }
            return false
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            feedScaleDetector(event)
            if (scaleGestureActive || scaleDetector.isInProgress) {
                if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                    scaleGestureActive = false
                }
                return true
            }
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = event.x
                    lastY = event.y
                    return true
                }
                MotionEvent.ACTION_MOVE -> if (isPanning) {
                    translateX += event.x - lastX
                    translateY += event.y - lastY
                    lastX = event.x
                    lastY = event.y
                    clampTranslation()
                    applyTransform()
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isPanning = false
                    return true
                }
            }
            return true
        }

        private fun feedScaleDetector(event: MotionEvent) {
            if (event.eventTime == lastScaleEventTime &&
                event.actionMasked == lastScaleEventAction &&
                event.pointerCount == lastScalePointerCount
            ) return
            lastScaleEventTime = event.eventTime
            lastScaleEventAction = event.actionMasked
            lastScalePointerCount = event.pointerCount
            scaleDetector.onTouchEvent(event)
        }

        private fun scaleAround(factor: Float, focusX: Float, focusY: Float) {
            val previousScale = fitScale * zoom
            val contentX = (focusX - translateX) / previousScale.coerceAtLeast(0.01f)
            val contentY = (focusY - translateY) / previousScale.coerceAtLeast(0.01f)
            zoom = (zoom * factor).coerceIn(1f, MAX_PREVIEW_ZOOM)
            val nextScale = fitScale * zoom
            translateX = focusX - contentX * nextScale
            translateY = focusY - contentY * nextScale
            clampTranslation()
            applyTransform()
            onZoomChanged(zoom)
        }

        private fun centerIfFitted() {
            if (zoom <= 1f) {
                val content = canvasContent ?: return
                translateX = (width - content.measuredWidth * fitScale) / 2f
                translateY = (height - content.measuredHeight * fitScale) / 2f
            }
        }

        private fun clampTranslation() {
            val content = canvasContent ?: return
            val scaledWidth = content.measuredWidth * fitScale * zoom
            val scaledHeight = content.measuredHeight * fitScale * zoom
            translateX = if (scaledWidth <= width) (width - scaledWidth) / 2f else translateX.coerceIn(width - scaledWidth, 0f)
            translateY = if (scaledHeight <= height) (height - scaledHeight) / 2f else translateY.coerceIn(height - scaledHeight, 0f)
        }

        private fun applyTransform() {
            val content = canvasContent ?: return
            val scale = fitScale * zoom
            content.pivotX = 0f
            content.pivotY = 0f
            content.scaleX = scale
            content.scaleY = scale
            content.translationX = translateX
            content.translationY = translateY
        }
    }

    private fun buildExpressivePage(tab: String): ComposeView = ComposeView(this).apply {
        setBackgroundColor(backgroundColor(PAGE))
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val revision = expressiveRevision.intValue
            if (revision >= 0) {
                val copy = PassengerScreenCopy(::tr)
                val baseDensity = LocalDensity.current
                val textScale = if (tab == "Fun") 1f else PassengerDisplaySettings.textScale(this@MainActivity)
                CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * textScale)) {
                    RideCompanionExpressiveTheme(isDark = PassengerDisplaySettings.isNightMode(this@MainActivity)) {
                        when (tab) {
                        "Home" -> PassengerHomeScreen(
                            state = expressiveHomeState(),
                            copy = copy,
                            actions = PassengerHomeActions(
                                onOpenTab = { showPassengerTab(passengerTabName(it)) },
                                onSearchQuickPick = { pick ->
                                    if (phoneTabletPreviewMode) {
                                        musicSearchDraft = pick.query
                                        showPassengerTab("Music")
                                    } else {
                                        musicSearchDraft = pick.query
                                        showPassengerTab("Music")
                                        searchMusic(pick.query)
                                    }
                                },
                                onToggleAdsPaused = {
                                    if (!phoneTabletPreviewMode) setAdsPausedForRide(!adsPausedForRide)
                                },
                                onQuickComfortRequest = { request ->
                                    if (!phoneTabletPreviewMode && pendingRequestId == null) {
                                        val message = when (request) {
                                            "Cooler", "Warmer" -> "Cabin temperature: $request"
                                            else -> request
                                        }
                                        sendRiderRequest(message, isPreferences = false)
                                        updateExpressiveScreens()
                                    }
                                },
                                onOpenRestMode = {
                                    if (!phoneTabletPreviewMode) startActivity(Intent(this@MainActivity, RestModeActivity::class.java))
                                },
                                onOpenKaraoke = { if (!phoneTabletPreviewMode) setKaraokeMode(true) },
                                onOpenWifi = { if (!phoneTabletPreviewMode) showWifiShareDialog() },
                                onOpenSteadlane = { if (!phoneTabletPreviewMode) showSteadlaneBookingDialog() },
                            ),
                            modifier = Modifier.fillMaxSize(),
                        )
                        "Music" -> PassengerMusicScreen(
                            state = expressiveMusicState(),
                            copy = copy,
                            actions = PassengerMusicActions(
                                onQueryChanged = { query ->
                                    musicSearchDraft = query.take(MAX_MUSIC_SEARCH_LENGTH)
                                    updateExpressiveScreens()
                                },
                                onSearch = { query ->
                                    if (!phoneTabletPreviewMode) {
                                        musicSearchDraft = query
                                        searchMusic(query)
                                    }
                                },
                                onCategorySelected = { category ->
                                    if (!phoneTabletPreviewMode) {
                                        catalogFilter = when (category) {
                                            PassengerMusicCategory.SONGS -> "Songs"
                                            PassengerMusicCategory.ARTISTS -> "Artists"
                                            PassengerMusicCategory.ALBUMS -> "Albums"
                                            PassengerMusicCategory.PLAYLISTS -> "Playlists"
                                            PassengerMusicCategory.ALL -> "All"
                                        }
                                        renderCatalogItems()
                                    }
                                },
                                onBrowse = { if (!phoneTabletPreviewMode) browseHome() },
                                onBrowseBack = { if (!phoneTabletPreviewMode) browseBack() },
                                onLoadMore = { if (!phoneTabletPreviewMode) moreResults() },
                                onSelectItem = { item -> if (!phoneTabletPreviewMode) selectExpressiveMusicItem(item.id) },
                                onTogglePlayback = { if (!phoneTabletPreviewMode) sendControl("toggle") },
                                onPrevious = { if (!phoneTabletPreviewMode) sendControl("previous") },
                                onNext = { if (!phoneTabletPreviewMode) sendControl("next") },
                                onSearchQuickPick = { pick ->
                                    if (!phoneTabletPreviewMode) {
                                        musicSearchDraft = pick.query
                                        searchMusic(pick.query)
                                    }
                                },
                                onRetrySearch = {
                                    if (!phoneTabletPreviewMode) searchMusic(musicSearchDraft)
                                },
                            ),
                            modifier = Modifier.fillMaxSize(),
                        )
                        "Comfort" -> PassengerComfortScreen(
                            state = expressiveComfortState(),
                            copy = copy,
                            actions = PassengerComfortActions(
                                onQuickRequest = { request ->
                                    if (!phoneTabletPreviewMode && pendingRequestId == null) {
                                        sendRiderRequest(request.id, isPreferences = false)
                                        updateExpressiveScreens()
                                    }
                                },
                                onPreferenceSelected = { group, choice ->
                                    if (!phoneTabletPreviewMode) {
                                        if (selectedPreferences[group] == choice) selectedPreferences.remove(group)
                                        else selectedPreferences[group] = choice
                                        updateExpressiveScreens()
                                    }
                                },
                                onSendPreferences = {
                                    if (!phoneTabletPreviewMode) {
                                        sendSelectedPreferences()
                                        updateExpressiveScreens()
                                    }
                                },
                                onClearChoices = { if (!phoneTabletPreviewMode) clearPassengerSelections() },
                                onOpenWifi = { if (!phoneTabletPreviewMode) showWifiShareDialog() },
                            ),
                            modifier = Modifier.fillMaxSize(),
                        )
                        "Fun" -> PassengerGamesLobby(
                            copy = PassengerGamesCopy.from(this@MainActivity),
                            onTrivia = { if (!phoneTabletPreviewMode) openGame(PassengerGamesActivity.MODE_TRIVIA) },
                            onBrainBreak = { if (!phoneTabletPreviewMode) openGame(PassengerGamesActivity.MODE_BRAIN_BREAK) },
                            onWordScramble = { if (!phoneTabletPreviewMode) openMiniGame(OfflineMiniGamesActivity.MODE_WORD) },
                            onMemoryMatch = { if (!phoneTabletPreviewMode) openMiniGame(OfflineMiniGamesActivity.MODE_MEMORY) },
                            onFindDifferences = { if (!phoneTabletPreviewMode) startActivity(Intent(this@MainActivity, SpotDifferenceActivity::class.java)) },
                            onHighScores = { if (!phoneTabletPreviewMode) openLeaderboard() },
                            modifier = Modifier.fillMaxSize(),
                            textScale = PassengerDisplaySettings.textScale(this@MainActivity),
                        )
                        else -> PassengerInfoScreen(
                            state = expressiveInfoState(),
                            copy = copy,
                            actions = PassengerInfoActions(
                                onToggleLanguage = { if (!phoneTabletPreviewMode) choosePassengerLanguage() },
                                onToggleNightMode = { if (!phoneTabletPreviewMode) toggleExpressiveAppearance() },
                                onBrightnessChanged = { value ->
                                    if (!phoneTabletPreviewMode) {
                                        expressiveBrightnessPreview = value.toInt().coerceIn(20, 100)
                                        setPassengerBrightness(expressiveBrightnessPreview!!, persist = false)
                                        updateExpressiveScreens()
                                    }
                                },
                                onBrightnessChangeFinished = {
                                    if (!phoneTabletPreviewMode) {
                                        expressiveBrightnessPreview?.let { percent ->
                                            getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
                                                .putInt("passenger_brightness", percent).apply()
                                        }
                                        expressiveBrightnessPreview = null
                                        applySavedBrightness()
                                        updateExpressiveScreens()
                                    }
                                },
                                onChangeTextSize = { if (!phoneTabletPreviewMode) cyclePassengerTextScale() },
                                onShowTipQr = { option -> if (!phoneTabletPreviewMode) showTipQrDialog(option) },
                            ),
                            modifier = Modifier.fillMaxSize(),
                        )
                        }
                    }
                }
            }
        }
    }

    private fun addTabPage(tab: String, panels: List<View>) {
        val page: View = if (panels.size == 1 && panels.single() is ComposeView) {
            panels.single()
        } else {
            val content = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(24), dp(16), dp(24), dp(24))
                setBackgroundColor(backgroundColor(PAGE))
            }
            panels.forEachIndexed { index, view -> content.addView(view, panelParams(top = if (index == 0) 0 else 14)) }
            ScrollView(this).apply {
                clipToPadding = false
                isFillViewport = true
                overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
                addView(content)
            }
        }
        tabPages[tab] = page
        tabContentHost?.addView(page, FrameLayout.LayoutParams(-1, -1))
    }

    private fun showPassengerTab(tab: String) {
        if (tab != "Music" && mediaPopup?.isShowing == true) mediaPopup?.dismiss()
        activePassengerTab = tab
        if (!tabPages.containsKey(tab)) {
            val buildPanels = tabPageBuilders[tab] ?: return
            addTabPage(tab, buildPanels())
        }
        tabPages.forEach { (name, page) -> page.visibility = if (name == tab) View.VISIBLE else View.GONE }
        updateExpressiveScreens()
    }

    private fun enabledPassengerWebApps(): Set<PassengerWebApp> {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        return buildSet {
            if (prefs.getBoolean(PREF_PASSENGER_APP_YOUTUBE_ENABLED, true)) add(PassengerWebApp.YOUTUBE)
            if (prefs.getBoolean(PREF_PASSENGER_APP_WEATHER_ENABLED, false)) add(PassengerWebApp.WEATHER)
        }
    }

    private fun openPassengerWebApp(app: PassengerWebApp) {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val (siteId, preferenceKey, enabledByDefault) = when (app) {
            PassengerWebApp.YOUTUBE -> Triple(
                PassengerYoutubeActivity.SITE_ID_YOUTUBE,
                PREF_PASSENGER_APP_YOUTUBE_ENABLED,
                true,
            )
            PassengerWebApp.WEATHER -> Triple(
                PassengerYoutubeActivity.SITE_ID_WEATHER,
                PREF_PASSENGER_APP_WEATHER_ENABLED,
                false,
            )
        }
        if (!prefs.getBoolean(preferenceKey, enabledByDefault)) return

        val unfinishedResetId = prefs.getString(PREF_PENDING_TABLET_RESET_COMMAND_ID, null)
            ?: prefs.getString(PREF_APPLIED_TABLET_RESET_COMMAND_ID, null)
        if (!unfinishedResetId.isNullOrBlank()) {
            finishResetAfterWebsiteCleanup(
                prefs = prefs,
                commandId = unfinishedResetId,
                acknowledgeSuccess = {
                    tabletBleClient?.send(BridgeProtocol.driverCommandResult(unfinishedResetId, succeeded = true))
                    Toast.makeText(this, tr("The previous reset is finishing. Tap the website again in a moment."), Toast.LENGTH_SHORT).show()
                },
                closeActiveWebsite = false,
            )
            return
        }

        activePassengerTab = "Home"
        runCatching {
            startActivity(Intent(this, PassengerYoutubeActivity::class.java).putExtra(
                PassengerYoutubeActivity.EXTRA_SITE_ID,
                siteId,
            ))
        }
            .onFailure {
                showPassengerTab("Home")
                Toast.makeText(this, tr("This website couldn't be opened right now."), Toast.LENGTH_SHORT).show()
            }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(PassengerYoutubeActivity.EXTRA_RETURN_HOME, false)) {
            intent.removeExtra(PassengerYoutubeActivity.EXTRA_RETURN_HOME)
            showPassengerTab("Home")
        }
        handleEditRiderNameIntent(intent)
    }

    private fun updateExpressiveScreens() {
        refreshHolidayEffect()
        val now = SystemClock.elapsedRealtime()
        expressiveScreenRefreshCount++
        if (expressiveScreenLogWindowAtMs == 0L || now - expressiveScreenLogWindowAtMs >= UI_REFRESH_LOG_INTERVAL_MS) {
            val countLabel = if (expressiveScreenRefreshCount > 1) " x$expressiveScreenRefreshCount" else ""
            AutoLog.log("ui", "updateExpressiveScreens$countLabel")
            expressiveScreenLogWindowAtMs = now
            expressiveScreenRefreshCount = 0
        }
        expressiveRevision.intValue++
        schedulePassengerMusicRemoteState()
    }

    private fun startPassengerMusicRemoteSession() {
        if (!isTablet || phoneTabletPreviewMode) return
        val relayUrl = BuildConfig.MUSIC_REMOTE_RELAY_URL
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        stopPassengerMusicRemoteSession()
        if (!prefs.getBoolean(PREF_WEB_MUSIC_ENABLED, true)) return
        carJamMode = prefs.getBoolean(PREF_CAR_JAM_MODE, true)
        val generation = remoteSessionGeneration
        val client = PassengerMusicRemoteClient(
            relayBaseUrl = relayUrl,
            jamMode = carJamMode,
            onStatusChanged = statusChanged@{ status ->
                if (generation != remoteSessionGeneration) return@statusChanged
                passengerMusicRemoteStatus = status
                updateExpressiveScreens()
                publishMusicQrToPhone()
            },
            onPayload = { payload ->
                runOnUiThread {
                    if (generation == remoteSessionGeneration && !isFinishing && !isDestroyed) handlePassengerMusicRemotePayload(payload)
                }
            },
        ).also { passengerMusicRemoteClient = it }

        remoteMusicResultOffset = 0
        lastPassengerMusicRemoteState = null
        val link = runCatching { client.startNewSession() }
            .onFailure { Log.w(TAG, "Could not start the passenger music remote session.", it) }
            .getOrNull()
        AutoLog.log("remote", "new session link=${link != null} mode=${if (carJamMode) "jam" else "legacy"}")
        passengerMusicRemoteLink = link
        // Drop the old QR reference without recycling it: a composition may still
        // draw this bitmap until its next frame, and a recycled bitmap crashes Canvas.
        passengerMusicRemoteQr = null
        passengerMusicRemoteQrImage = null
        if (link != null) {
            runCatching { WifiQrCode.createBitmap(link, size = 400) }
                .onSuccess { bitmap ->
                    passengerMusicRemoteQr = bitmap
                    passengerMusicRemoteQrImage = bitmap.asImageBitmap()
                }
                .onFailure { Log.w(TAG, "Could not create the passenger music remote QR code", it) }
        }
        passengerMusicRemoteStatus = when {
            relayUrl.isBlank() -> PassengerMusicRemoteStatus.DISABLED
            link == null -> PassengerMusicRemoteStatus.DISCONNECTED
            else -> PassengerMusicRemoteStatus.CONNECTING
        }
        updateExpressiveScreens()
        publishMusicQrToPhone()
    }

    private fun stopPassengerMusicRemoteSession() {
        passengerMusicRemoteHandler.removeCallbacks(passengerMusicRemoteStateUpdate)
        stateUpdatePending = false
        carJamMode = false
        remoteSessionGeneration += 1
        passengerMusicRemoteClient?.close()
        passengerMusicRemoteClient = null
        // Let garbage collection free the old QR bitmap after the UI stops drawing it.
        passengerMusicRemoteQr = null
        passengerMusicRemoteQrImage = null
        passengerMusicRemoteLink = null
        passengerMusicRemoteStatus = PassengerMusicRemoteStatus.DISABLED
        lastPassengerMusicRemoteState = null
        remoteMusicResultOffset = 0
        processedRemoteMusicCommandResults.clear()
        localJamCommands.clear()
        pendingJamCommandIds.clear()
        jamQueueCallbacks.clear()
        carJamPolicy.reset()
        carJamSearchActive = false
        updateExpressiveScreens()
        publishMusicQrToPhone()
    }

    private fun renewPassengerMusicRemoteSession() = startPassengerMusicRemoteSession()

    /** Sends the current Jam QR link to the phone so passengers can scan either screen. */
    private fun publishMusicQrToPhone() {
        if (!isTablet || phoneTabletPreviewMode || !playerConnected) return
        val link = passengerMusicRemoteLink.orEmpty()
        val connected = link.isNotBlank() && passengerMusicRemoteStatus == PassengerMusicRemoteStatus.CONNECTED
        val expiresAtMs = if (connected) {
            passengerMusicRemoteClient?.currentSessionExpiresAtSeconds()?.times(1_000L) ?: 0L
        } else 0L
        val payload = JSONObject()
            .put("action", "musicQr")
            .put("link", if (connected) link else "")
            .put("expiresAtMs", expiresAtMs)
            .toString()
        if (payload == lastPublishedMusicQr) return
        if (tabletBleClient?.send(payload.toByteArray(Charsets.UTF_8)) == true) lastPublishedMusicQr = payload
    }

    private fun passengerMusicRemoteStatusText(): String = when (passengerMusicRemoteStatus) {
        PassengerMusicRemoteStatus.DISABLED -> tr("Phone control unavailable. Ask your driver.")
        PassengerMusicRemoteStatus.CONNECTING -> tr("Connecting to the mobile-data music remote…")
        PassengerMusicRemoteStatus.CONNECTED -> tr("Cellular music remote is ready.")
        PassengerMusicRemoteStatus.DISCONNECTED -> tr("Reconnecting to the music remote…")
        PassengerMusicRemoteStatus.SESSION_ENDED -> tr("This music remote has ended. Reset the passenger session to create a new QR.")
        PassengerMusicRemoteStatus.JAM_UNAVAILABLE -> tr("Car Jam relay support could not be verified.")
    }

    private fun passengerMusicRemoteHintText(): String = when {
        passengerMusicRemoteStatus == PassengerMusicRemoteStatus.JAM_UNAVAILABLE ->
            tr("Ask your driver to renew the link or switch Car Jam off for a single-guest music remote.")
        passengerMusicRemoteStatus == PassengerMusicRemoteStatus.SESSION_ENDED ->
            tr("Reset the passenger session to start a fresh phone remote.")
        !playerConnected -> tr("Connect the phone to search and play music.")
        !musicAvailable -> tr("Ask your driver to open BitChord on the phone.")
        BuildConfig.MUSIC_REMOTE_RELAY_URL.isBlank() -> tr("Search and play music on the tablet. Phone remote is unavailable.")
        passengerMusicRemoteStatus != PassengerMusicRemoteStatus.CONNECTED -> tr("The QR appears after the secure connection is ready.")
        passengerMusicRemoteQrImage == null -> tr("The music-control QR code couldn't be created. Reset the passenger session to try again.")
        else -> if (carJamMode) tr("Shared ride search. Your phone uses mobile data; your driver controls playback.") else tr("Your phone uses its own mobile data. No Wi-Fi connection is needed.")
    }

    private fun schedulePassengerMusicRemoteState() {
        if (!isTablet || phoneTabletPreviewMode || passengerMusicRemoteClient == null) return
        if (!stateUpdatePending) {
            stateUpdatePending = true
            passengerMusicRemoteHandler.postDelayed(passengerMusicRemoteStateUpdate, REMOTE_STATE_DEBOUNCE_MS)
        }
    }

    private fun publishPassengerMusicRemoteState(force: Boolean = false) {
        val client = passengerMusicRemoteClient ?: return
        if (!isTablet || phoneTabletPreviewMode || !client.isConnected()) return

        val allItems = if (carJamMode && (!carJamSearchActive || catalogParent == "__root__")) emptyList() else filteredCatalogItems()
        remoteMusicResultOffset = remoteMusicResultOffset.coerceIn(0, allItems.size)
        val pageItems = allItems.drop(remoteMusicResultOffset).take(REMOTE_MUSIC_PAGE_SIZE)
        val encodedItems = org.json.JSONArray()
        var remainingArtworkChars = MAX_REMOTE_ARTWORK_TOTAL_CHARS
        val nowPlayingArtwork = remoteNowPlayingArtwork.takeIf { it.length <= remainingArtworkChars }.orEmpty()
        remainingArtworkChars -= nowPlayingArtwork.length
        pageItems.forEach { item ->
            val key = catalogItemKey(item)
            val mediaId = item.optString("id").ifBlank { key }
            if (key.isBlank() || mediaId.length > MAX_REMOTE_MEDIA_ID_CHARS) return@forEach
            val type = item.optString("type").ifBlank {
                if (item.optBoolean("browsable")) "Collection" else "Song"
            }.take(MAX_REMOTE_TYPE_CHARS)
            val artwork = remoteCatalogArtwork[key].orEmpty().takeIf {
                it.isNotBlank() && it.length <= remainingArtworkChars
            }.orEmpty()
            remainingArtworkChars -= artwork.length
            encodedItems.put(
                JSONObject()
                    .put("id", key)
                    .put("title", item.optString("title").ifBlank { "Untitled" }.take(MAX_REMOTE_TEXT_CHARS))
                    .put("subtitle", item.optString("subtitle").take(MAX_REMOTE_SUBTITLE_CHARS))
                    .put("type", type)
                    .put("artwork", artwork)
                    .put("browsable", item.optBoolean("browsable"))
                    .put("playable", item.optBoolean("playable")),
            )
        }
        val category = when (catalogFilter) {
            "Songs" -> "songs"
            "Artists" -> "artists"
            "Albums" -> "albums"
            "Playlists" -> "playlists"
            else -> "all"
        }
        val connection = when {
            !playerConnected -> "disconnected"
            !musicAvailable -> "waiting"
            else -> "connected"
        }
        val message = when {
            carJamMode && !carJamSearchActive -> ""
            expressiveMusicSearchError != null -> tr(expressiveMusicSearchError.orEmpty())
            musicSelectionMessage != null -> tr(musicSelectionMessage.orEmpty())
            queueFeedbackMessage != null -> tr(queueFeedbackMessage.orEmpty())
            expressiveMusicMessage != null -> tr(expressiveMusicMessage.orEmpty())
            catalogLoading -> tr(if (catalogParent.startsWith("search:")) "Searching music…" else "Loading the music library…")
            pageItems.isEmpty() && catalogItems.isEmpty() && catalogParent.startsWith("search:") ->
                tr("No matches. Try another spelling or browse the library.")
            pageItems.isEmpty() -> tr("No results in this category. Choose All or show more results.")
            else -> ""
        }.take(MAX_REMOTE_MESSAGE_CHARS)
        val state = JSONObject()
            .put("v", REMOTE_PROTOCOL_VERSION)
            .put("type", "state")
            .put(
                "payload",
                JSONObject()
                    .put("language", currentLanguageCode())
                    .put("mode", if (carJamMode) "jam" else "legacy")
                    .put("sharedSearch", carJamMode)
                    .apply {
                        if (carJamMode) {
                            put("rideProfiles", JSONObject(carJamPolicy.profiles().mapKeys { jamAlias(it.key) }))
                            put("rideQueue", org.json.JSONArray().apply {
                                carJamPolicy.requests().forEach { song ->
                                    val voters = carJamPolicy.voters(song.id)
                                    put(JSONObject().put("id", song.id).put("title", song.title)
                                        .put("artist", song.subtitle).put("avatar", carJamPolicy.face(song.guest))
                                        .put("votes", voters.size).put("supporters", org.json.JSONArray(voters.map { jamAlias(it) })))
                                }
                            })
                            put("ridePicks", org.json.JSONArray().apply {
                                carJamPolicy.picks().forEach { song ->
                                    put(JSONObject().put("id", song.id).put("title", song.title).put("artist", song.subtitle))
                                }
                            })
                        }
                    }
                    .put("requests", org.json.JSONArray().apply {
                        if (carJamMode) carJamPolicy.requests().forEach { request -> put(JSONObject()
                            .put("id", request.id).put("title", request.title).put("subtitle", request.subtitle)) }
                    })
                    .put("connection", connection)
                    .put(
                        "nowPlaying",
                        JSONObject()
                            .put("title", currentTrackTitle.take(MAX_REMOTE_TEXT_CHARS))
                            .put("artist", currentTrackArtist.take(MAX_REMOTE_SUBTITLE_CHARS))
                            .put("isPlaying", currentTrackPlaying)
                            .put("artwork", nowPlayingArtwork)
                    )
                    .put("query", if (carJamMode && !carJamSearchActive) "" else musicSearchDraft.take(MAX_MUSIC_SEARCH_LENGTH))
                    .put("category", category)
                    .put("offset", remoteMusicResultOffset)
                    .put("loading", catalogLoading)
                    .put("hasMore", (!carJamMode || carJamSearchActive) && (remoteMusicResultOffset + pageItems.size < allItems.size || catalogHasMore))
                    .put("canGoBack", catalogStack.isNotEmpty() && (!carJamMode || carJamSearchActive))
                    .put("message", message)
                    .put("error", if (carJamMode && !carJamSearchActive) "" else expressiveMusicSearchError?.let { tr(it).take(MAX_REMOTE_MESSAGE_CHARS) }.orEmpty())
                    .put("items", encodedItems),
            )
        val serializedState = state.toString()
        if (!force && serializedState == lastPassengerMusicRemoteState) return
        if (client.send(state)) {
            AutoLog.log("remote", "state sent ${serializedState.length} chars")
            lastPassengerMusicRemoteState = serializedState
        } else if (carJamMode) {
            AutoLog.log("remote", "state send failed ${serializedState.length} chars; retrying without artwork")
            // Confirmed request history must never be lost because artwork pushes
            // the encrypted envelope over its bound. Retrying a state is idempotent.
            val payload = state.optJSONObject("payload") ?: return
            payload.optJSONObject("nowPlaying")?.remove("artwork")
            val items = payload.optJSONArray("items")
            if (items != null) for (index in 0 until items.length()) items.optJSONObject(index)?.remove("artwork")
            if (client.send(state)) {
                AutoLog.log("remote", "state sent without artwork ${serializedState.length} chars")
                lastPassengerMusicRemoteState = serializedState
            } else {
                // Recompute only the latest snapshot when capacity returns. Never replay a request.
                AutoLog.log("remote", "state send failed without artwork; retry in 2s")
                lastPassengerMusicRemoteState = null
                passengerMusicRemoteHandler.removeCallbacks(passengerMusicRemoteStateUpdate)
                stateUpdatePending = true
                passengerMusicRemoteHandler.postDelayed(passengerMusicRemoteStateUpdate, 2000L)
            }
        } else {
            AutoLog.log("remote", "state send failed ${serializedState.length} chars (legacy mode)")
        }
    }

    private fun handlePassengerMusicRemotePayload(payload: JSONObject) {
        val type = payload.optString("type")
        if (type == "command") AutoLog.log("remote", "command action=${payload.optString("action")}")
        else AutoLog.log("remote", "payload $type")
        when (type) {
            "connected" -> {
                lastPassengerMusicRemoteState = null
                publishPassengerMusicRemoteState(force = true)
            }
            "command" -> handlePassengerMusicRemoteCommand(payload)
        }
    }

    private val localJamCommands = mutableSetOf<String>()

    // Keep the browser's random per-room identifier out of the broadcast.
    private fun jamAlias(id: String): String = android.util.Base64.encodeToString(
        java.security.MessageDigest.getInstance("SHA-256").digest(id.toByteArray(Charsets.UTF_8)),
        android.util.Base64.NO_WRAP
    ).take(16)

    private fun jamResults(): List<CarJamPolicy.Request> {
        if (!carJamSearchActive || catalogParent == "__root__" || catalogLoading) return emptyList()
        return catalogItems.mapNotNull { item ->
            val id = item.optString("id")
            val type = item.optString("type").lowercase()
            if (!item.optBoolean("playable") || item.optBoolean("browsable") ||
                type !in setOf("", "song", "track") || id.isBlank() || id.toByteArray().size > 512
            ) null else CarJamPolicy.Request(id, item.optString("title").take(120), item.optString("subtitle").take(120))
        }.take(30)
    }

    private fun jamRow(song: CarJamPolicy.Request) = com.ridecompanion.app.ui.expressive.JamRow(
        song.id, song.title, song.subtitle, carJamPolicy.face(song.guest),
        carJamPolicy.voters(song.id).size, "tablet" in carJamPolicy.voters(song.id)
    )

    private fun tabletJamAction(action: String, value: String) {
        if (!carJamMode || action !in setOf("search", "queue", "vote", "unvote", "avatar")) return
        val id = UUID.randomUUID().toString()
        localJamCommands.add(id)
        handlePassengerMusicRemoteCommand(JSONObject().put("id", id)
            .put("action", action).put("query", value).put("itemId", value), local = true)
    }

    private fun handlePassengerMusicRemoteCommand(command: JSONObject, local: Boolean = false) {
        val commandId = command.optString("id").trim()
        if (commandId.length !in 1..MAX_REMOTE_COMMAND_ID_CHARS ||
            commandId.any { !(it.isLetterOrDigit() || it == '_' || it == '-') }
        ) return
        if (commandId in pendingJamCommandIds) return
        val previousResult = processedRemoteMusicCommandResults[commandId]
        if (previousResult != null) {
            sendPassengerMusicRemoteAck(commandId, previousResult.first, previousResult.second, remember = false)
            return
        }

        val action = command.optString("action").trim().lowercase()
        AutoLog.log("remote", "handle command action=$action local=$local")
        if (carJamMode && !carJamPolicy.allows(action)) {
            sendPassengerMusicRemoteAck(commandId, false, "Car Jam lets you request songs and vote. Your driver controls playback.")
            return
        }
        val actor = if (local) "tablet" else command.optString("rideGuest").takeIf {
            it != "tablet" && carJamMode && carJamPolicy.join(it)
        }.orEmpty()
        if (carJamMode && action in setOf("avatar", "vote", "unvote")) {
            val ok = actor.isNotBlank() && carJamPolicy.react(actor, action, command.optString("itemId"))
            sendPassengerMusicRemoteAck(commandId, ok, if (ok) "Jam updated." else "Unavailable. Try a different choice.")
            if (ok) updateExpressiveScreens()
            return
        }
        if (action == "state") {
            sendPassengerMusicRemoteAck(commandId, true, "Current music shown.")
            publishPassengerMusicRemoteState(force = true)
            return
        }
        if (!playerConnected) {
            sendPassengerMusicRemoteAck(commandId, false, "BitChord isn't connected to the tablet.")
            return
        }

        val pick = if (carJamMode && action == "queue") carJamPolicy.picks().firstOrNull {
            it.id == command.optString("itemId")
        } else null
        if (carJamMode && pick == null && action != "search" && (!carJamSearchActive || catalogParent == "__root__")) {
            sendPassengerMusicRemoteAck(commandId, false, "Search for a song first.")
            return
        }
        if (carJamMode && pick == null && action != "search" && catalogLoading) {
            sendPassengerMusicRemoteAck(commandId, false, "The shared results are changing. Wait for them to finish.")
            return
        }
        when (action) {
            "search" -> {
                if (carJamMode && (catalogLoading || !carJamPolicy.allowSearch())) {
                    sendPassengerMusicRemoteAck(commandId, false, "A shared search is in progress. Please wait a moment.")
                    return
                }
                val query = command.optString("query").trim().replace(Regex("\\s+"), " ")
                    .take(MAX_MUSIC_SEARCH_LENGTH)
                if (query.isBlank()) {
                    sendPassengerMusicRemoteAck(commandId, false, "Enter a song, artist, album, or playlist.")
                    return
                }
                remoteMusicResultOffset = 0
                musicSearchDraft = query
                searchField?.setText(query)
                if (carJamMode) carJamSearchActive = true
                searchMusic(query, rememberSearch = !carJamMode)
                sendPassengerMusicRemoteAck(commandId, true, "Searching BitChord.")
            }
            "category" -> {
                val category = command.optString("category").ifBlank { command.optString("query") }.trim()
                val filter = when (category.lowercase()) {
                    "all" -> "All"
                    "song", "songs" -> "Songs"
                    "artist", "artists" -> "Artists"
                    "album", "albums" -> "Albums"
                    "playlist", "playlists" -> "Playlists"
                    else -> {
                        sendPassengerMusicRemoteAck(commandId, false, "Choose All, songs, artists, albums, or playlists.")
                        return
                    }
                }
                remoteMusicResultOffset = 0
                catalogFilter = filter
                updateCatalogFilterStyles()
                renderCatalogItems()
                updateExpressiveScreens()
                sendPassengerMusicRemoteAck(commandId, true, "Music results updated.")
            }
            "more" -> {
                if (catalogLoading) {
                    sendPassengerMusicRemoteAck(commandId, false, "Music is still loading.")
                    return
                }
                val results = filteredCatalogItems()
                val nextOffset = (remoteMusicResultOffset + REMOTE_MUSIC_PAGE_SIZE).coerceAtMost(results.size)
                if (nextOffset > remoteMusicResultOffset) remoteMusicResultOffset = nextOffset
                if (remoteMusicResultOffset >= results.size && catalogHasMore) {
                    moreResults()
                } else {
                    updateExpressiveScreens()
                }
                sendPassengerMusicRemoteAck(commandId, true, "More results requested.")
            }
            "browseback" -> {
                if (catalogStack.isEmpty()) {
                    sendPassengerMusicRemoteAck(commandId, false, "You're already at the top of the music library.")
                    return
                }
                remoteMusicResultOffset = 0
                browseBack()
                sendPassengerMusicRemoteAck(commandId, true, "Opened the previous music list.")
            }
            "browse" -> {
                val item = findRemoteMusicItem(command.optString("itemId"))
                val id = item?.optString("id").orEmpty()
                if (item == null || id.isBlank() || !item.optBoolean("browsable")) {
                    sendPassengerMusicRemoteAck(commandId, false, "That music collection isn't available now.")
                    return
                }
                remoteMusicResultOffset = 0
                clearMusicSelectionFeedback()
                catalogStack.add(catalogParent)
                sendBrowse(id, 0)
                sendPassengerMusicRemoteAck(commandId, true, "Opening the music collection.")
            }
            "play", "queue" -> {
                val item = pick?.let { JSONObject().put("id", it.id).put("title", it.title)
                    .put("subtitle", it.subtitle).put("type", "song").put("playable", true) }
                    ?: findRemoteMusicItem(command.optString("itemId"))
                val id = item?.optString("id").orEmpty()
                val type = item?.optString("type").orEmpty()
                val isSong = type.equals("song", true) || type.equals("track", true) ||
                    (type.isBlank() && item?.optBoolean("browsable") != true)
                if (item == null || id.isBlank() || !item.optBoolean("playable") || !isSong) {
                    sendPassengerMusicRemoteAck(commandId, false, "Choose a playable song first.")
                    return
                }
                if (carJamMode) {
                    if (id.toByteArray(Charsets.UTF_8).size > 512) {
                        sendPassengerMusicRemoteAck(commandId, false, "This song cannot be requested from a browser.")
                        return
                    }
                    val request = CarJamPolicy.Request(id, item.optString("title").take(120), item.optString("subtitle").take(120), actor.ifBlank { "anonymous" })
                    val candidates = jamResults()
                    val rejection = carJamPolicy.beginRequest(request)
                    if (rejection != null) {
                        sendPassengerMusicRemoteAck(commandId, false, rejection)
                        return
                    }
                    val generation = remoteSessionGeneration
                    pendingJamCommandIds.add(commandId)
                    val sent = queueMusicItem(id) { result ->
                        if (generation == remoteSessionGeneration) {
                            carJamPolicy.finishRequest(id, result)
                            if (result == true) carJamPolicy.suggest(request, candidates)
                            updateExpressiveScreens()
                            pendingJamCommandIds.remove(commandId)
                            sendPassengerMusicRemoteAck(commandId, result == true, when (result) {
                                true -> "Song added to the queue."
                                false -> "That song couldn't be added."
                                null -> "No queue confirmation yet. Ask your driver before requesting again."
                            })
                            publishPassengerMusicRemoteState(force = true)
                        }
                    }
                    if (!sent) {
                        pendingJamCommandIds.remove(commandId)
                        carJamPolicy.finishRequest(id, false)
                        sendPassengerMusicRemoteAck(commandId, false, "Couldn't send the song request. Try again.")
                    }
                    return
                }
                val accepted = if (action == "play") {
                    playMusicItem(id, item.optString("title"))
                } else {
                    queueMusicItem(id)
                }
                val message = when {
                    !accepted -> "Couldn't send the music request. Ask your driver."
                    action == "play" -> "Song request queued for delivery."
                    else -> "Queue request queued for delivery."
                }
                sendPassengerMusicRemoteAck(commandId, accepted, message)
            }
            "previous", "toggle", "next" -> {
                if (!musicAvailable) {
                    sendPassengerMusicRemoteAck(commandId, false, "Music controls are temporarily unavailable.")
                    return
                }
                val queued = sendControl(action)
                sendPassengerMusicRemoteAck(
                    commandId,
                    queued,
                    if (queued) "Playback control queued for delivery."
                    else "Couldn't queue the playback control. Ask your driver.",
                )
            }
            else -> sendPassengerMusicRemoteAck(commandId, false, "That music action isn't supported.")
        }
    }

    private fun findRemoteMusicItem(key: String): JSONObject? =
        key.takeIf { it.isNotBlank() && it.length <= MAX_REMOTE_MEDIA_ID_CHARS }
            ?.let { id -> catalogItems.firstOrNull { catalogItemKey(it) == id } }

    private fun sendPassengerMusicRemoteAck(
        commandId: String,
        ok: Boolean,
        message: String,
        remember: Boolean = true,
    ) {
        AutoLog.log("remote", "ack ${if (ok) "ok" else "failed"}: $message")
        if (localJamCommands.remove(commandId)) {
            if (!ok) Toast.makeText(this, tr(message), Toast.LENGTH_SHORT).show()
            return
        }
        if (remember && commandId.isNotBlank()) {
            processedRemoteMusicCommandResults[commandId] = ok to message
            while (processedRemoteMusicCommandResults.size > MAX_REMOTE_COMMAND_HISTORY) {
                processedRemoteMusicCommandResults.remove(processedRemoteMusicCommandResults.keys.first())
            }
        }
        passengerMusicRemoteClient?.send(
            JSONObject()
                .put("v", REMOTE_PROTOCOL_VERSION)
                .put("type", "ack")
                .put("id", commandId.take(MAX_REMOTE_COMMAND_ID_CHARS))
                .put("ok", ok)
                .put("message", message.take(MAX_REMOTE_MESSAGE_CHARS)),
        )
    }

    private fun encodeRemoteMusicArtwork(source: android.graphics.Bitmap): String {
        val scale = minOf(1f, REMOTE_ARTWORK_MAX_EDGE_PX.toFloat() / maxOf(source.width, source.height).coerceAtLeast(1))
        val width = (source.width * scale).toInt().coerceAtLeast(1)
        val height = (source.height * scale).toInt().coerceAtLeast(1)
        val thumbnail = if (width == source.width && height == source.height) source
        else android.graphics.Bitmap.createScaledBitmap(source, width, height, true)
        return try {
            ByteArrayOutputStream().use { output ->
                if (!thumbnail.compress(android.graphics.Bitmap.CompressFormat.JPEG, REMOTE_ARTWORK_JPEG_QUALITY, output)) return ""
                Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
            }
        } finally {
            if (thumbnail !== source) thumbnail.recycle()
        }
    }

    private fun passengerTabName(tab: PassengerTab): String = when (tab) {
        PassengerTab.HOME -> "Home"
        PassengerTab.MUSIC -> "Music"
        PassengerTab.COMFORT -> "Comfort"
        PassengerTab.FUN -> "Fun"
        PassengerTab.INFO -> "Info"
    }

    private fun passengerTabName(tab: PassengerDockTab): String = when (tab) {
        PassengerDockTab.HOME -> "Home"
        PassengerDockTab.MUSIC -> "Music"
        PassengerDockTab.COMFORT -> "Comfort"
        PassengerDockTab.FUN -> "Fun"
        PassengerDockTab.INFO -> "Info"
    }

    private fun dockTabFor(tab: String): PassengerDockTab = when (tab) {
        "Music" -> PassengerDockTab.MUSIC
        "Comfort" -> PassengerDockTab.COMFORT
        "Fun" -> PassengerDockTab.FUN
        "Info" -> PassengerDockTab.INFO
        else -> PassengerDockTab.HOME
    }

    private fun expressiveDockCopy() = PassengerDockCopy(
        musicOfflineLabel = tr("Music is temporarily unavailable"),
        offlineHint = tr("Try games or rest while we reconnect."),
        nowPlayingDescription = tr("Now playing"),
        openMediaControlsDescription = tr("Open playback controls"),
        previousTrackDescription = tr("Previous track"),
        playDescription = tr("Play music"),
        pauseDescription = tr("Pause music"),
        nextTrackDescription = tr("Next track"),
        brightnessNightDescription = tr("Brightness and night display settings"),
        brightnessShortLabel = tr("Brightness"),
        textSizeDescription = tr("Change passenger text size"),
        textSizeShortLabel = tr("Size"),
        languageDescription = tr("Change passenger language"),
        languageShortLabel = tr("Language"),
        restModeDescription = tr("Rest mode"),
        restModeShortLabel = tr("Rest"),
        moreControlsDescription = tr("More display controls"),
        emptyTrackTitle = tr("Choose your music"),
        emptyTrackArtist = tr("Open Music to browse BitChord"),
        karaokeLabel = tr("Karaoke"),
        karaokeHint = tr("Read along with synced lyrics."),
        remoteTitle = if (carJamMode) tr("Car Jam") else tr("Music remote"),
        remotePrompt = if (passengerMusicRemoteStatus == PassengerMusicRemoteStatus.CONNECTED && passengerMusicRemoteQrImage != null) {
            if (carJamMode) tr("Scan to request songs in Car Jam. No app needed.") else tr("Want to control music with your phone? Scan here.")
        } else "",
        remoteOfflineHint = tr("Your phone uses its own mobile data. No Wi-Fi connection is needed."),
    )

    private fun passengerKaraokeCopy() = PassengerKaraokeCopy(
        heading = tr("Karaoke"),
        closeDescription = tr("Close karaoke"),
        loading = tr("Looking for synced lyrics…"),
        unavailable = tr("Synced lyrics are not available for this song."),
        setupHint = tr("Your driver can check the synced lyrics setup."),
        reconnect = tr("Reconnect the phone to resume lyrics."),
        retryLabel = tr("Try again"),
        lineSynced = tr("Line synced"),
        wordSynced = tr("Word synced"),
        instrumental = tr("Instrumental break"),
        lyricsStartSoon = tr("Lyrics start soon"),
        nextUp = tr("Next up"),
        previousDescription = tr("Previous track"),
        playDescription = tr("Play music"),
        pauseDescription = tr("Pause music"),
        nextDescription = tr("Next track"),
    )

    private fun expressiveSideRailCopy() = PassengerSideRailCopy(
        tabLabels = mapOf(
            PassengerDockTab.HOME to tr("Home"),
            PassengerDockTab.MUSIC to tr("Music"),
            PassengerDockTab.COMFORT to tr("Comfort"),
            PassengerDockTab.FUN to tr("Fun"),
            PassengerDockTab.INFO to tr("Info"),
        ),
        navigationDescription = tr("Passenger sections"),
        bluetoothLabel = tr("Bluetooth"),
        connectedLabel = tr("Connected"),
        disconnectedLabel = tr("Not connected"),
        currentTimeLabel = tr("Current time"),
        appLauncherDescription = tr("Open passenger apps"),
        driverSettingsLabel = tr("Driver settings"),
        emptyAppLauncherMessage = tr("No websites are enabled. Ask your driver to enable one."),
        appLabels = mapOf(
            PassengerWebApp.YOUTUBE to tr("YouTube"),
            PassengerWebApp.WEATHER to tr("Weather"),
        ),
    )

    private fun expressiveHomeState(): PassengerHomeUiState {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val picks = mutableListOf<PassengerQuickPick>()
        val rawPicks = savedMusicPicks?.optJSONArray("picks")
        if (rawPicks != null) for (index in 0 until rawPicks.length()) {
            val item = rawPicks.optJSONObject(index) ?: continue
            val label = item.optString("label").trim()
            val query = item.optString("query").trim()
            if (label.isNotBlank() && query.isNotBlank()) picks += PassengerQuickPick(label, query)
        }
        val recommendations = readExpressiveLocalRecommendations()
        val weather = if (weatherSummaryValue.isBlank()) null else PassengerWeatherUi(
            area = weatherAreaValue,
            conditions = weatherSummaryValue,
            tip = weatherTipValue,
            refreshedLabel = weatherUpdatedLabel(prefs),
            providerCredit = tr("Weather data by MET Norway (CC BY 4.0)"),
            disclaimer = tr("Weather information displayed here is provided for general informational purposes only. Forecasts and conditions are probabilistic and may not be accurate for your specific location or time. This data should not be used as the sole basis for decisions involving personal safety, aviation, marine navigation, emergency planning, or other safety-critical activities. Always consult official meteorological services and relevant authorities for decisions where accuracy is critical."),
            hourly = passengerWeatherHours(),
            forecast = passengerWeatherForecast(),
        )
        return PassengerHomeUiState(
            phoneConnected = playerConnected,
            wifiAvailable = guestWifiAvailable,
            driverName = prefs.getString("driver_display_name", "").orEmpty(),
            riderName = PassengerName.normalizeFirstName(
                prefs.getString("current_rider_name", "").orEmpty(),
            ).orEmpty(),
            welcomeNote = prefs.getString("driver_note", "").orEmpty(),
            musicConnected = playerConnected && musicAvailable,
            quietMode = false,
            adsPaused = adsPausedForRide,
            quickRequestsSending = pendingRequestId != null,
            quickPicks = picks,
            localRecommendations = recommendations,
            weather = weather,
            steadlaneRide = currentPassengerSteadlaneRideUi(),
        )
    }

    private fun currentPassengerSteadlaneRideUi(): PassengerSteadlaneRideUi {
        val state = steadlaneRideState
        if (!state.active) return PassengerSteadlaneRideUi()
        val now = System.currentTimeMillis()
        return PassengerSteadlaneRideUi(
            active = true,
            destination = state.destination,
            etaMinutes = state.etaMinutes,
            elapsedLabel = SteadlaneRideSupport.formatElapsed(state.startedAtMs, now),
            progress = SteadlaneRideSupport.computeProgress(state.startedAtMs, state.etaMinutes, now),
            trackingUrl = state.trackingUrl,
            routePoints = state.routePoints.map { it.lat to it.lng },
        )
    }

    private fun readExpressiveLocalRecommendations(): List<PassengerLocalRecommendation> {
        val items = savedLocalGuide?.optJSONArray("items") ?: return emptyList()
        return buildList {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val title = item.optString("title").trim()
                val detail = item.optString("detail").trim()
                if (title.isNotBlank()) add(PassengerLocalRecommendation(title, detail))
            }
        }
    }

    private fun expressiveMusicState(): PassengerMusicUiState {
        val filtered = filteredCatalogItems()
        val results = filtered.map { item ->
            val title = item.optString("title").ifBlank { "Untitled" }
            val rawType = item.optString("type").ifBlank { if (item.optBoolean("browsable")) "Collection" else "Song" }
            val browsable = item.optBoolean("browsable")
            val playable = item.optBoolean("playable")
            val playsOnTap = playable && (!browsable || rawType.equals("Song", true) || rawType.equals("Track", true))
            val key = catalogItemKey(item)
            PassengerMusicItem(
                id = key,
                title = title,
                subtitle = item.optString("subtitle").ifBlank { tr(rawType) },
                typeLabel = tr(rawType),
                artwork = expressiveCatalogArtwork[key],
                browsable = browsable,
                playable = playable,
                isStarting = pendingMusicSelectionTitle.equals(title, ignoreCase = true),
                playsOnTap = playsOnTap,
            )
        }
        val category = when (catalogFilter) {
            "Songs" -> PassengerMusicCategory.SONGS
            "Artists" -> PassengerMusicCategory.ARTISTS
            "Albums" -> PassengerMusicCategory.ALBUMS
            "Playlists" -> PassengerMusicCategory.PLAYLISTS
            else -> PassengerMusicCategory.ALL
        }
        fun normalizeSearchQuery(value: String) = value.trim().replace(Regex("\\s+"), " ")
        val submittedSearchQuery = catalogParent.removePrefix("search:")
        val searchDraftOutOfSync = catalogParent.startsWith("search:") &&
            !normalizeSearchQuery(musicSearchDraft).equals(normalizeSearchQuery(submittedSearchQuery), ignoreCase = true)
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val quickPicks = mutableListOf<PassengerQuickPick>()
        val picks = savedMusicPicks?.optJSONArray("picks")
        if (picks != null) for (index in 0 until picks.length()) {
            val item = picks.optJSONObject(index) ?: continue
            val label = item.optString("label").trim()
            val query = item.optString("query").trim()
            if (label.isNotBlank() && query.isNotBlank()) quickPicks += PassengerQuickPick(label, query)
        }
        val nowPlaying = PassengerNowPlayingUi(
            title = tr(currentTrackTitle),
            artist = tr(currentTrackArtist),
            isPlaying = currentTrackPlaying,
            artwork = currentTrackArtworkBitmap?.takeIf { !it.isRecycled }?.asImageBitmap(),
            controlsEnabled = playerConnected && musicAvailable,
            errorKey = if (currentTrackPlaybackError) "This song couldn't play. Try another selection." else null,
            playLabel = tr("Play"),
            pauseLabel = tr("Pause"),
        )
        val messageKey = when {
            expressiveMusicMessage != null -> expressiveMusicMessage
            musicSelectionMessage != null -> musicSelectionMessage
            queueFeedbackMessage != null -> queueFeedbackMessage
            catalogLoading -> if (catalogOffset > 0) "Loading more music…" else if (catalogParent.startsWith("search:")) "Searching music…" else "Loading the music library…"
            filtered.isEmpty() && catalogItems.isEmpty() && catalogParent.startsWith("search:") -> "No matches. Try another spelling or browse the library."
            filtered.isEmpty() && catalogItems.isNotEmpty() -> "No results in this category. Choose All or show more results."
            else -> "Choose an artist, album, playlist, or song."
        }
        val appearanceReady = playerConnected && musicAvailable
        return PassengerMusicUiState(
            phoneConnected = playerConnected,
            bitChordReady = appearanceReady,
            query = musicSearchDraft,
            searchDraftOutOfSync = searchDraftOutOfSync,
            category = category,
            categoryLabels = mapOf(
                PassengerMusicCategory.ALL to tr("All"),
                PassengerMusicCategory.SONGS to tr("Songs"),
                PassengerMusicCategory.ARTISTS to tr("Artists"),
                PassengerMusicCategory.ALBUMS to tr("Albums"),
                PassengerMusicCategory.PLAYLISTS to tr("Playlists"),
            ),
            nowPlaying = nowPlaying,
            results = results,
            isLoading = catalogLoading,
            isLoadingMore = catalogLoading && catalogOffset > 0,
            hasMore = catalogHasMore,
            showBrowseBack = catalogStack.isNotEmpty(),
            resultCountLabel = if (results.isNotEmpty()) "${results.size} ${tr("results")}" else "",
            messageKey = messageKey,
            errorKey = expressiveMusicSearchError.takeIf { !searchDraftOutOfSync },
            quickPicks = quickPicks,
        )
    }

    private fun expressiveComfortState(): PassengerComfortUiState {
        fun choices(groupId: String, values: List<String>) = values.map { value ->
            PassengerComfortChoice(value, value)
        }
        val groups = listOf(
            PassengerPreferenceGroup(
                id = "musicStyle",
                titleKey = "Music style",
                choices = choices("musicStyle", listOf("Easy listening", "Upbeat", "Instrumental", "Podcast")),
                selectedChoiceId = selectedPreferences["musicStyle"],
            ),
            PassengerPreferenceGroup(
                id = "conversation",
                titleKey = "Conversation",
                choices = choices("conversation", listOf("Happy to chat", "Quiet ride")),
                selectedChoiceId = selectedPreferences["conversation"],
            ),
            PassengerPreferenceGroup(
                id = "temperature",
                titleKey = "Cabin temperature",
                choices = choices("temperature", listOf("Cooler", "Just right", "Warmer")),
                selectedChoiceId = selectedPreferences["temperature"],
            ),
        )
        val savedReply = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            .getString(PREF_LAST_DRIVER_REPLY_TEXT, "").orEmpty()
        return PassengerComfortUiState(
            phoneConnected = playerConnected,
            wifiAvailable = guestWifiAvailable,
            requests = listOf("Charger", "Luggage help", "Request a stop").map { PassengerComfortChoice(it, it) },
            preferenceGroups = groups,
            isSending = pendingRequestId != null,
            statusKey = if (pendingRequestId != null) "Sending request to the driver…" else expressiveComfortStatus,
            statusIsError = expressiveComfortStatusError,
            driverReply = expressiveDriverReply.ifBlank { savedReply }.takeIf(String::isNotBlank),
        )
    }

    private fun expressiveInfoState(): PassengerInfoUiState {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val facts = buildList {
            val favorite = prefs.getString("driver_favorite", "").orEmpty()
            if (favorite.isNotBlank() && favorite != "Add a favorite spot") add(PassengerProfileFact(tr("Local favorite"), favorite))
            listOf(
                "driver_hometown" to "Hometown",
                "driver_favorite_food" to "Favorite food",
                "driver_hobby" to "Favorite hobby",
                "driver_favorite_team" to "Favorite team or sport",
                "driver_ask_about" to "Ask me about",
                "driver_tip_goal" to "My tips go towards",
            ).forEach { (key, label) ->
                val value = driverProfileValues[key].orEmpty()
                if (value.isNotBlank()) add(PassengerProfileFact(tr(label), value))
            }
        }
        val savedBrightness = expressiveBrightnessPreview
            ?: prefs.getInt("passenger_brightness", 80).coerceIn(20, 100)
        val recommendations = readExpressiveLocalRecommendations()
        val weather = if (weatherSummaryValue.isBlank()) null else PassengerWeatherDetail(
            area = weatherAreaValue,
            summary = weatherSummaryValue,
            temperature = "",
            tip = tr(weatherTipValue),
            updatedLabel = weatherUpdatedLabel(prefs),
            providerCredit = tr("Weather data by MET Norway (CC BY 4.0)"),
            disclaimer = tr("Weather information displayed here is provided for general informational purposes only. Forecasts and conditions are probabilistic and may not be accurate for your specific location or time. This data should not be used as the sole basis for decisions involving personal safety, aviation, marine navigation, emergency planning, or other safety-critical activities. Always consult official meteorological services and relevant authorities for decisions where accuracy is critical."),
            hourly = passengerWeatherHours(),
            forecast = passengerWeatherForecast(),
        )
        return PassengerInfoUiState(
            driverName = prefs.getString("driver_display_name", "").orEmpty(),
            driverNote = prefs.getString("driver_note", "").orEmpty(),
            profilePhoto = expressiveProfilePhoto,
            profileFacts = facts,
            tipGoal = driverProfileValues["driver_tip_goal"].orEmpty().trim(),
            tipOptions = TippingSupport.configuredOptions(driverProfileValues).map { option ->
                PassengerTipOption(option.method.label, option.value, option.qrPayload)
            },
            localRecommendations = recommendations,
            weather = weather,
            display = PassengerDisplayUiState(
                languageLabel = currentLanguageLabel(),
                appearanceLabel = appearanceLabel(),
                brightnessPercent = savedBrightness.toFloat(),
                textSizeLabel = textScaleOptionLabel(),
                nightMode = PassengerDisplaySettings.isNightMode(this),
            ),
        )
    }

    private fun weatherUpdatedLabel(prefs: android.content.SharedPreferences): String {
        val updatedAt = prefs.getLong("weather_updated_at", 0L)
        if (updatedAt <= 0L || !WeatherClient.isCurrentConditionsFresh(updatedAt)) return tr("Weather updated recently")
        val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(updatedAt))
        return "${tr("Updated")} $time · ${tr("Updated automatically")}"
    }

    private fun passengerWeatherHours(): List<PassengerWeatherHourUi> =
        weatherForecastHours.map { hour ->
            PassengerWeatherHourUi(
                timeLabel = hour.time,
                condition = tr(shortWeatherConditionKey(hour.condition)),
                temperature = "${hour.temperatureF}°F",
                rainPercent = hour.rainChance.takeIf { it > 0 },
                glyph = weatherGlyph(hour.condition),
            )
        }

    private fun passengerWeatherForecast(): List<PassengerWeatherForecastDay> =
        weatherForecastDays.mapIndexed { index, day ->
            val dayLabel = when (index) {
                0 -> tr("Today")
                1 -> tr("Tomorrow")
                else -> weekdayShortLabel(day.date)
            }
            PassengerWeatherForecastDay(
                dayLabel = dayLabel,
                condition = tr(shortWeatherConditionKey(day.condition)),
                high = "${day.highF}°F",
                low = "${tr("Low")} ${day.lowF}°F",
                rainPercent = day.rainChance.takeIf { it > 0 },
                glyph = weatherGlyph(day.condition),
            )
        }

    private fun shortWeatherConditionKey(condition: String): String = when (condition) {
        "Overcast" -> "Cloudy"
        "Foggy" -> "Fog"
        "Thunderstorms" -> "Storms"
        "Snow showers" -> "Flurries"
        "Rain showers" -> "Showers"
        "Current weather" -> "Weather"
        else -> condition
    }

    private fun weatherGlyph(condition: String): PassengerWeatherGlyph = when (condition) {
        "Clear" -> PassengerWeatherGlyph.CLEAR
        "Partly cloudy" -> PassengerWeatherGlyph.PARTLY_CLOUDY
        "Overcast" -> PassengerWeatherGlyph.CLOUDY
        "Foggy" -> PassengerWeatherGlyph.FOG
        "Thunderstorms" -> PassengerWeatherGlyph.STORM
        "Sleet" -> PassengerWeatherGlyph.SLEET
        "Snow showers" -> PassengerWeatherGlyph.SNOW_SHOWERS
        "Snow" -> PassengerWeatherGlyph.SNOW
        "Drizzle" -> PassengerWeatherGlyph.DRIZZLE
        "Rain showers" -> PassengerWeatherGlyph.SHOWERS
        "Rain" -> PassengerWeatherGlyph.RAIN
        else -> PassengerWeatherGlyph.UNKNOWN
    }

    private fun weekdayShortLabel(isoDate: String): String {
        val date = runCatching { java.time.LocalDate.parse(isoDate) }.getOrNull() ?: return isoDate
        val key = when (date.dayOfWeek.value) {
            1 -> "Mon"
            2 -> "Tue"
            3 -> "Wed"
            4 -> "Thu"
            5 -> "Fri"
            6 -> "Sat"
            else -> "Sun"
        }
        return tr(key)
    }

    private fun scheduleExpressiveCatalogArtwork(items: List<JSONObject>) {
        items.forEach { item ->
            val key = catalogItemKey(item)
            val encoded = item.optString("artwork")
            if (key.isBlank() || encoded.isBlank() || key in expressiveCatalogArtwork || !expressiveCatalogArtworkPending.add(key)) return@forEach
            try {
                catalogArtworkExecutor.execute {
                    val bitmap = decodeCatalogArtwork(encoded)
                    val remoteArtwork = if (BuildConfig.MUSIC_REMOTE_RELAY_URL.isBlank()) ""
                    else bitmap?.let(::encodeRemoteMusicArtwork).orEmpty()
                    runOnUiThread {
                        expressiveCatalogArtworkPending.remove(key)
                        if (bitmap == null) return@runOnUiThread
                        val stillPresent = catalogItems.any { catalogItemKey(it) == key }
                        if (isFinishing || isDestroyed || !stillPresent) {
                            bitmap.recycle()
                            return@runOnUiThread
                        }
                        if (remoteArtwork.isNotBlank()) {
                            remoteCatalogArtwork[key] = remoteArtwork
                            while (remoteCatalogArtwork.size > MAX_REMOTE_CATALOG_ARTWORK_ITEMS) {
                                remoteCatalogArtwork.remove(remoteCatalogArtwork.keys.first())
                            }
                        }
                        expressiveCatalogArtwork[key] = bitmap.asImageBitmap()
                        while (expressiveCatalogArtwork.size > MAX_EXPRESSIVE_ARTWORK_ITEMS) {
                            expressiveCatalogArtwork.remove(expressiveCatalogArtwork.keys.first())
                        }
                        updateExpressiveScreens()
                    }
                }
            } catch (_: java.util.concurrent.RejectedExecutionException) {
                expressiveCatalogArtworkPending.remove(key)
            }
        }
    }

    private fun loadExpressiveProfilePhoto() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val encoded = prefs.getString(PREF_DRIVER_PROFILE_PHOTO_DATA, "").orEmpty()
            .takeIf { it.length in 1..MAX_PROFILE_PHOTO_BASE64_CHARS }.orEmpty()
        val uriString = prefs.getString(PREF_DRIVER_PHOTO_URI, "").orEmpty()
        val sourceKey = when {
            encoded.isNotBlank() -> "base64:$encoded"
            uriString.isNotBlank() -> "uri:$uriString"
            else -> ""
        }
        if (sourceKey == expressiveProfilePhotoData) return
        expressiveProfilePhotoData = sourceKey
        if (sourceKey.isBlank()) {
            expressiveProfilePhoto = null
            updateExpressiveScreens()
            return
        }
        profileImageExecutor.execute {
            val bitmap = runCatching {
                if (encoded.isNotBlank()) {
                    val bytes = Base64.decode(encoded, Base64.DEFAULT)
                    if (bytes.isEmpty() || bytes.size > MAX_PROFILE_PHOTO_BYTES) return@runCatching null
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outWidth > 8192 || bounds.outHeight > 8192) {
                        return@runCatching null
                    }
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_PROFILE_PHOTO_EDGE_PX) sample *= 2
                    BitmapFactory.decodeByteArray(
                        bytes,
                        0,
                        bytes.size,
                        BitmapFactory.Options().apply {
                            inSampleSize = sample
                            inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
                            inScaled = false
                        },
                    )
                } else {
                    val uri = Uri.parse(uriString)
                    if (Build.VERSION.SDK_INT >= 28) {
                        val source = ImageDecoder.createSource(contentResolver, uri)
                        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                            val ratio = minOf(1f, MAX_PROFILE_PHOTO_EDGE_PX.toFloat() / maxOf(info.size.width, info.size.height).coerceAtLeast(1))
                            decoder.setTargetSize(
                                (info.size.width * ratio).toInt().coerceAtLeast(1),
                                (info.size.height * ratio).toInt().coerceAtLeast(1),
                            )
                            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        }
                    } else {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outWidth > 8192 || bounds.outHeight > 8192) {
                            return@runCatching null
                        }
                        var sample = 1
                        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_PROFILE_PHOTO_EDGE_PX) sample *= 2
                        val options = BitmapFactory.Options().apply {
                            inSampleSize = sample
                            inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
                        }
                        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                    }
                }
            }.getOrNull()
            runOnUiThread {
                val latestPrefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
                val currentEncoded = latestPrefs.getString(PREF_DRIVER_PROFILE_PHOTO_DATA, "").orEmpty()
                    .takeIf { it.length in 1..MAX_PROFILE_PHOTO_BASE64_CHARS }.orEmpty()
                val currentUri = latestPrefs.getString(PREF_DRIVER_PHOTO_URI, "").orEmpty()
                val currentSourceKey = when {
                    currentEncoded.isNotBlank() -> "base64:$currentEncoded"
                    currentUri.isNotBlank() -> "uri:$currentUri"
                    else -> ""
                }
                if (isFinishing || isDestroyed || currentSourceKey != sourceKey || expressiveProfilePhotoData != sourceKey) {
                    bitmap?.recycle()
                    return@runOnUiThread
                }
                expressiveProfilePhoto = bitmap?.asImageBitmap()
                updateExpressiveScreens()
            }
        }
    }

    private fun selectExpressiveMusicItem(key: String) {
        val item = catalogItems.firstOrNull { catalogItemKey(it) == key } ?: return
        val id = item.optString("id")
        val title = item.optString("title").ifBlank { "Untitled" }
        val type = item.optString("type").ifBlank { if (item.optBoolean("browsable")) "Collection" else "Song" }
        val browsable = item.optBoolean("browsable")
        val playable = item.optBoolean("playable")
        val playSelection = playable && (!browsable || type.equals("Song", true) || type.equals("Track", true))
        if (id.isBlank() || (!browsable && !playable)) return
        if (!playerConnected) {
            Toast.makeText(this, tr("Music is unavailable right now."), Toast.LENGTH_SHORT).show()
            return
        }
        if (playSelection) {
            showMusicSelectionDialog(id, title)
        } else if (browsable) {
            clearMusicSelectionFeedback()
            catalogStack.add(catalogParent)
            sendBrowse(id, 0)
        }
    }

    private fun toggleExpressiveAppearance() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val next = if (PassengerDisplaySettings.isNightMode(this)) "light" else "dark"
        prefs.edit().putString(PREF_APPEARANCE, next).apply()
        refreshNightDisplay(rebuild = true)
        updateExpressiveScreens()
    }

    private fun buildMediaWidget(compact: Boolean): View {
        val widget = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(7), dp(5), dp(6), dp(5))
            background = aaRoundedBackground(ANDROID_AUTO_WIDGET, 15, ANDROID_AUTO_BORDER)
            contentDescription = tr("Now playing and playback controls")
            isClickable = true
            isFocusable = true
            setOnClickListener { showMediaPopup() }
        }
        widget.addView(mediaArtworkTile(38, popup = false), LinearLayout.LayoutParams(dp(38), dp(38)))

        val trackInfo = column().apply {
            gravity = Gravity.CENTER_VERTICAL
            dockTrackTitle = text(currentTrackTitle, 13f, ANDROID_AUTO_TEXT, bold = true).apply {
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            dockTrackArtist = text(currentTrackArtist, if (compact) 11f else 12f, ANDROID_AUTO_MUTED).apply {
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            addView(dockTrackTitle)
            addView(dockTrackArtist, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(1) })
            isClickable = true
            isFocusable = true
            contentDescription = tr("Open playback controls")
            isClickable = true
            isFocusable = true
            setOnClickListener { showMediaPopup() }
        }
        widget.addView(trackInfo, LinearLayout.LayoutParams(0, -2, 1f).apply {
            marginStart = dp(8)
            marginEnd = dp(4)
        })

        val playback = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        dockPreviousButton = if (compact) null else aaPlayerButton(R.drawable.ic_skip_previous, "Previous track") {
            sendControl("previous")
        }
        dockPlayButton = aaPlayerButton(R.drawable.ic_play_arrow, "Play music") { sendControl("toggle") }
        dockNextButton = if (compact) null else aaPlayerButton(R.drawable.ic_skip_next, "Next track") {
            sendControl("next")
        }
        listOfNotNull(dockPreviousButton, dockPlayButton, dockNextButton).forEach { button ->
            transportButtons += button
            playback.addView(button, LinearLayout.LayoutParams(dp(48), dp(48)))
        }
        widget.addView(playback, LinearLayout.LayoutParams(-2, -1))
        renderPlaybackUi()
        return widget
    }

    private fun showMediaPopup() {
        val popupAnchor = tabContentHost ?: passengerRoot ?: return
        if (isFinishing || isDestroyed) return
        mediaPopup?.dismiss()

        val popupContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(14))
            background = aaRoundedBackground(ANDROID_AUTO_WIDGET, 20, ANDROID_AUTO_BORDER)
            elevation = dp(12).toFloat()
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(mediaArtworkTile(58, popup = true), LinearLayout.LayoutParams(dp(58), dp(58)))
        val details = column().apply {
            gravity = Gravity.CENTER_VERTICAL
            mediaPopupTitle = text(currentTrackTitle, 18f, ANDROID_AUTO_TEXT, bold = true).apply {
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            mediaPopupArtist = text(currentTrackArtist, 13f, ANDROID_AUTO_MUTED).apply {
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            addView(mediaPopupTitle)
            addView(mediaPopupArtist, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(3) })
        }
        header.addView(details, LinearLayout.LayoutParams(0, -2, 1f).apply {
            marginStart = dp(12)
            marginEnd = dp(8)
        })
        val close = aaActionButton("×", "Close playback controls") { mediaPopup?.dismiss() }.apply {
            textSize = scaled(25f)
            contentDescription = tr("Close playback controls")
        }
        header.addView(close, LinearLayout.LayoutParams(dp(46), dp(46)))
        popupContent.addView(header)

        mediaPopupIssue = text("This song couldn't play. Try another selection.", 13f, ANDROID_AUTO_MUTED).apply {
            visibility = if (currentTrackPlaybackError) View.VISIBLE else View.GONE
            setPadding(0, dp(8), 0, 0)
        }
        popupContent.addView(mediaPopupIssue)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(7), 0, dp(5))
        }
        mediaPopupPreviousButton = aaPlayerButton(R.drawable.ic_skip_previous, "Previous track") {
            sendControl("previous")
        }
        mediaPopupPlayButton = aaPlayerButton(
            if (currentTrackPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow,
            if (currentTrackPlaying) "Pause music" else "Play music",
        ) { sendControl("toggle") }
        mediaPopupNextButton = aaPlayerButton(R.drawable.ic_skip_next, "Next track") {
            sendControl("next")
        }
        controls.addView(mediaPopupPreviousButton, LinearLayout.LayoutParams(dp(58), dp(56)))
        controls.addView(mediaPopupPlayButton, LinearLayout.LayoutParams(dp(76), dp(64)))
        controls.addView(mediaPopupNextButton, LinearLayout.LayoutParams(dp(58), dp(56)))
        popupContent.addView(controls)

        val browse = TextView(this).apply {
            text = tr("Browse songs and playlists")
            textSize = scaled(15f)
            setTextColor(ANDROID_AUTO_BAR)
            gravity = Gravity.CENTER
            minHeight = dp(48)
            background = android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x3FFFFFFF),
                aaRoundedBackground(ANDROID_AUTO_ACCENT, 14),
                aaRoundedBackground(Color.WHITE, 14),
            )
            isClickable = true
            isFocusable = true
            setOnClickListener {
                mediaPopup?.dismiss()
                showPassengerTab("Music")
            }
        }
        popupContent.addView(browse, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })

        val popupWidth = minOf(dp(520), resources.displayMetrics.widthPixels - dp(24)).coerceAtLeast(dp(280))
        mediaPopup = PopupWindow(popupContent, popupWidth, -2, true).apply {
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            isClippingEnabled = true
            elevation = dp(12).toFloat()
            setOnDismissListener {
                mediaPopup = null
                mediaPopupTitle = null
                mediaPopupArtist = null
                mediaPopupIssue = null
                mediaPopupArtworkView = null
                mediaPopupArtworkPlaceholder = null
                mediaPopupPlayButton = null
                mediaPopupPreviousButton = null
                mediaPopupNextButton = null
            }
        }
        mediaPopup?.showAtLocation(popupAnchor, Gravity.CENTER, 0, 0)
        renderPlaybackUi()
    }

    private fun mediaArtworkTile(sizeDp: Int, popup: Boolean, musicPage: Boolean = false): View {
        val tile = FrameLayout(this).apply {
            background = aaRoundedBackground(ANDROID_AUTO_ART_TILE, if (popup) 14 else 11)
            clipToOutline = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val placeholder = TextView(this).apply {
            text = "♫"
            gravity = Gravity.CENTER
            textSize = scaled(if (popup) 27f else 20f)
            setTextColor(ANDROID_AUTO_ACCENT)
        }
        tile.addView(placeholder, FrameLayout.LayoutParams(-1, -1))
        val cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            visibility = if (currentTrackArtworkBitmap == null) View.GONE else View.VISIBLE
            setImageBitmap(currentTrackArtworkBitmap)
        }
        tile.addView(cover, FrameLayout.LayoutParams(-1, -1))
        if (musicPage) {
            musicArtworkView = cover
            musicArtworkPlaceholder = placeholder
        } else if (popup) {
            mediaPopupArtworkView = cover
            mediaPopupArtworkPlaceholder = placeholder
        } else {
            dockArtworkView = cover
            dockArtworkPlaceholder = placeholder
        }
        return tile
    }

    private fun updateTrackArtwork(encoded: String) {
        if (encoded == currentTrackArtwork) return
        AutoLog.log("art", if (encoded.isBlank()) "clear" else "load ${encoded.length} chars")
        currentTrackArtwork = encoded
        val generation = ++trackArtworkGeneration
        // Remove the previous song's cover before decoding the next one.
        currentTrackArtworkBitmap = null
        remoteNowPlayingArtwork = ""
        renderTrackArtworkViews()
        if (encoded.isBlank()) {
            updateExpressiveScreens()
            return
        }
        try {
            trackArtworkExecutor.execute {
                if (generation != trackArtworkGeneration) return@execute
                val bitmap = decodeCatalogArtwork(encoded, targetSizeDp = 160) ?: run {
                    AutoLog.log("art", "decode failed")
                    runOnUiThread { if (generation == trackArtworkGeneration) currentTrackArtwork = "" }
                    return@execute
                }
                val remoteArtwork = if (BuildConfig.MUSIC_REMOTE_RELAY_URL.isBlank()) ""
                else encodeRemoteMusicArtwork(bitmap)
                runOnUiThread {
                    if (isFinishing || isDestroyed || generation != trackArtworkGeneration) {
                        bitmap.recycle()
                    } else {
                        AutoLog.log("art", "bitmap ready ${bitmap.width}x${bitmap.height}")
                        currentTrackArtworkBitmap = bitmap
                        remoteNowPlayingArtwork = remoteArtwork
                        renderTrackArtworkViews()
                        updateExpressiveScreens()
                    }
                }
            }
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            AutoLog.log("art", "decode rejected")
            currentTrackArtwork = "" // Allow the next snapshot to retry.
        }
    }

    private fun renderTrackArtworkViews() {
        val bitmap = currentTrackArtworkBitmap
        listOfNotNull(dockArtworkView, mediaPopupArtworkView, musicArtworkView).forEach { view ->
            view.setImageBitmap(bitmap)
            view.visibility = if (bitmap == null) View.GONE else View.VISIBLE
        }
        listOfNotNull(dockArtworkPlaceholder, mediaPopupArtworkPlaceholder, musicArtworkPlaceholder).forEach { view ->
            view.visibility = if (bitmap == null) View.VISIBLE else View.GONE
        }
    }

    private fun buildBottomDeviceControls(): View = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        val iconButtonWidth = 48
        addView(aaActionButton(if (renderedNightMode) "☾" else "☼", "Brightness and night display settings") {
            showBrightnessPicker()
        }, LinearLayout.LayoutParams(dp(iconButtonWidth), dp(48)))
        bottomTextSizeButton = aaActionButton("Aa", "Change passenger text size") {
            cyclePassengerTextScale()
        }
        bottomTextSizeButton?.contentDescription = currentTextScaleDescription()
        addView(bottomTextSizeButton, LinearLayout.LayoutParams(dp(48), dp(48)))
        displayLanguageButton = aaActionButton(currentLanguageCode(), "Change passenger language") {
            choosePassengerLanguage()
        }
        addView(displayLanguageButton, LinearLayout.LayoutParams(dp(iconButtonWidth), dp(48)))
    }

    private fun aaPlayerButton(icon: Int, description: String, onClick: () -> Unit) = ImageButton(this).apply {
        contentDescription = tr(description)
        setImageResource(icon)
        setColorFilter(ANDROID_AUTO_TEXT)
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        setPadding(dp(8), dp(8), dp(8), dp(8))
        background = android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x3FFFFFFF),
            aaRoundedBackground(Color.TRANSPARENT, 12),
            aaRoundedBackground(Color.WHITE, 12),
        )
        stateListAnimator = null
        isFocusable = true
        isClickable = true
        isEnabled = false
        setOnClickListener { onClick() }
    }

    private fun aaActionButton(label: String, description: String, onClick: () -> Unit) = TextView(this).apply {
        text = label
        contentDescription = tr(description)
        gravity = Gravity.CENTER
        textSize = scaled(if (label == "Aa") 13f else 16f)
        tag = if (label == "Aa") 13f else 16f
        setTextColor(ANDROID_AUTO_TEXT)
        background = android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x3FFFFFFF),
            aaRoundedBackground(Color.TRANSPARENT, 12),
            aaRoundedBackground(Color.WHITE, 12),
        )
        isFocusable = true
        isClickable = true
        setOnClickListener { onClick() }
    }

    private fun aaDivider() = View(this).apply { setBackgroundColor(ANDROID_AUTO_DIVIDER) }

    private fun aaRoundedBackground(fill: Int, radiusDp: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radiusDp).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun buildHomePanel(): View {
        val content = column()
        val shortcutHeight = homeShortcutHeightDp()
        content.addView(photoBanner(R.drawable.ride_home, "Welcome aboard", "Music · comfort · fun", 180,
            "A welcoming car interior."))

        val firstRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        homeShortcutRows += firstRow
        firstRow.addView(photoShortcut(R.drawable.ride_music_banner, "Music", "Browse and choose a song or playlist.", "Music"),
            LinearLayout.LayoutParams(0, dp(shortcutHeight), 1f))
        firstRow.addView(photoShortcut(R.drawable.ride_comfort, "Comfort", "Set ride preferences or request help.", "Comfort"),
            LinearLayout.LayoutParams(0, dp(shortcutHeight), 1f).apply { marginStart = dp(10) })
        content.addView(firstRow, LinearLayout.LayoutParams(-1, dp(shortcutHeight)).apply { topMargin = dp(12) })

        val secondRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        homeShortcutRows += secondRow
        secondRow.addView(photoShortcut(R.drawable.ride_fun_banner, "Fun", "Play a quick game or take a break.", "Fun"),
            LinearLayout.LayoutParams(0, dp(shortcutHeight), 1f))
        secondRow.addView(photoShortcut(R.drawable.ride_info, "Local tips", "Driver notes, weather, and display settings.", "Info"),
            LinearLayout.LayoutParams(0, dp(shortcutHeight), 1f).apply { marginStart = dp(10) })
        content.addView(secondRow, LinearLayout.LayoutParams(-1, dp(shortcutHeight)).apply { topMargin = dp(10) })

        val rideActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        homeQuietButton = secondaryButton(if (adsPausedForRide) "Ads paused" else "Pause ads this ride") {
            setAdsPausedForRide(!adsPausedForRide)
        }.apply {
            contentDescription = tr(if (adsPausedForRide) "Ads paused" else "Pause ads this ride")
        }
        rideActions.addView(homeQuietButton, LinearLayout.LayoutParams(0, dp(50), 1f))
        rideActions.addView(secondaryButton("Rest mode") {
            startActivity(Intent(this, RestModeActivity::class.java))
        }, LinearLayout.LayoutParams(0, dp(50), 1f).apply { marginStart = dp(10) })
        content.addView(rideActions, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(12) })
        return content
    }

    private fun photoBanner(imageRes: Int, title: String, subtitle: String, height: Int, description: String): FrameLayout {
        val banner = FrameLayout(this).apply {
            background = roundedBackground(Color.BLACK, 20)
            clipToOutline = true
            contentDescription = listOfNotNull(
                tr(title),
                subtitle.takeIf(String::isNotBlank)?.let { tr(it) },
                tr(description),
            ).joinToString(". ")
        }
        banner.addView(ImageView(this).apply {
            setImageResource(imageRes)
            scaleType = ImageView.ScaleType.CENTER_CROP
            alpha = if (PassengerDisplaySettings.isNightMode(this@MainActivity)) NIGHT_PHOTO_ALPHA else 1f
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, FrameLayout.LayoutParams(-1, -1))
        banner.addView(View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x00000000, 0xD9000000.toInt()),
            )
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, FrameLayout.LayoutParams(-1, -1))
        val copy = column().apply {
            addView(text(title, 26f, Color.WHITE, bold = true))
            if (subtitle.isNotBlank()) addView(text(subtitle, 14f, Color.WHITE).apply { setPadding(0, dp(3), 0, 0) })
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        banner.addView(copy, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
            setMargins(dp(20), dp(12), dp(18), dp(16))
        })
        return banner.apply { layoutParams = ViewGroup.LayoutParams(-1, dp(height)) }
    }

    private fun photoShortcut(imageRes: Int, title: String, spokenDescription: String, target: String): View = FrameLayout(this).apply {
        val (symbol, action, accent) = when (target) {
            "Music" -> Triple("♫", "Browse music", 0xFF2876CA.toInt())
            "Comfort" -> Triple("✦", "Choose comfort", 0xFF238E91.toInt())
            "Fun" -> Triple("★", "Play now", 0xFF8A53D2.toInt())
            else -> Triple("⌖", "Meet your driver", 0xFFCA7137.toInt())
        }
        background = roundedBackground(Color.BLACK, 18)
        clipToOutline = true
        isClickable = true
        isFocusable = true
        elevation = dp(2).toFloat()
        contentDescription = tr("$title. $spokenDescription")
        setOnClickListener { showPassengerTab(target) }
        addView(ImageView(this@MainActivity).apply {
            setImageResource(imageRes)
            scaleType = ImageView.ScaleType.CENTER_CROP
            alpha = if (PassengerDisplaySettings.isNightMode(this@MainActivity)) NIGHT_PHOTO_ALPHA else 1f
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, FrameLayout.LayoutParams(-1, -1))
        addView(View(this@MainActivity).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x18000000, 0xF0000000.toInt()),
            )
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, FrameLayout.LayoutParams(-1, -1))
        addView(TextView(this@MainActivity).apply {
            text = symbol
            textSize = scaled(24f)
            tag = 24f
            gravity = Gravity.CENTER
            setTextColor(accent)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xF4FFFFFF.toInt())
            }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.START).apply {
            setMargins(dp(12), dp(11), 0, 0)
        })
        val copy = column().apply {
            addView(text(title, 19f, Color.WHITE, bold = true))
            addView(text(spokenDescription, 14f, Color.WHITE).apply {
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(0, dp(3), 0, 0)
            })
            addView(TextView(this@MainActivity).apply {
                text = "${tr(action)}  ›"
                textSize = scaled(13f)
                tag = 13f
                setTextColor(Color.WHITE)
                setTypeface(typeface, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(3), dp(12), dp(3))
                background = roundedBackground(accent, 14)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LinearLayout.LayoutParams(-2, dp(30)).apply { topMargin = dp(6) })
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        addView(copy, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
            setMargins(dp(13), dp(8), dp(13), dp(11))
        })
        foreground = android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x55FFFFFF),
            null,
            roundedBackground(Color.WHITE, 18),
        )
    }

    private fun buildMusicPanel(): View {
        val card = panel()
        card.addView(photoBanner(R.drawable.ride_music_banner, "Choose your music", "Find a song, artist, album, or playlist", 104,
            "A tablet with music choices in a car."))

        val nowPlaying = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = roundedBackground(MUSIC_CARD, 18, MUSIC_BORDER)
        }
        nowPlaying.addView(mediaArtworkTile(52, popup = false, musicPage = true), LinearLayout.LayoutParams(dp(52), dp(52)))
        val nowPlayingCopy = column().apply {
            gravity = Gravity.CENTER_VERTICAL
            trackTitle = text(currentTrackTitle, 17f, Color.WHITE, bold = true).apply {
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            trackArtist = text(currentTrackArtist, 13f, Color.rgb(205, 222, 210)).apply {
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            transportStatus = text("Ready when you are", 11f, Color.rgb(182, 203, 187))
            addView(trackTitle)
            addView(trackArtist, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) })
            addView(transportStatus, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(3) })
        }
        nowPlaying.addView(nowPlayingCopy, LinearLayout.LayoutParams(0, -2, 1f).apply {
            marginStart = dp(12)
            marginEnd = dp(10)
        })
        nowPlaying.addView(secondaryButton("Controls") { showMediaPopup() }.apply {
            contentDescription = tr("Open playback controls")
            setTextColor(ANDROID_AUTO_TEXT)
            background = android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x3FFFFFFF),
                aaRoundedBackground(ANDROID_AUTO_WIDGET, 14, ANDROID_AUTO_BORDER),
                aaRoundedBackground(Color.WHITE, 14),
            )
        }, LinearLayout.LayoutParams(-2, dp(48)))
        card.addView(nowPlaying, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(9) })

        card.addView(text("Search music", 18f, INK, bold = true).apply {
            setPadding(0, dp(18), 0, dp(3))
        })
        card.addView(text("Search BitChord by song, artist, album, or playlist.", 13f, MUTED))

        val searchRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        val searchShell = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), 0, dp(5), 0)
            background = RideButtonStyle.surface(this@MainActivity, Color.WHITE, CATALOG_BORDER, 18)
            minimumHeight = dp(58)
        }
        searchShell.addView(ImageView(this).apply {
            setImageResource(android.R.drawable.ic_menu_search)
            setColorFilter(color(MUTED))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(dp(26), dp(26)).apply { marginStart = dp(3) })
        val clearSearchButton = secondaryButton("×") { searchField?.text?.clear() }.apply {
            contentDescription = tr("Clear search")
            textSize = scaled(21f)
            tag = 21f
            visibility = if (musicSearchDraft.isBlank()) View.GONE else View.VISIBLE
        }
        searchField = EditText(this).apply {
            hint = tr("What do you want to hear?")
            textSize = scaled(16f)
            tag = 16f
            PassengerDisplaySettings.styleTextInput(this@MainActivity, this, preserveBackground = true)
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setPadding(dp(10), 0, dp(5), 0)
            background = android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
            contentDescription = tr("Search BitChord music")
            setOnEditorActionListener { _, actionId, event ->
                val enterPressed = event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_UP
                if (actionId == EditorInfo.IME_ACTION_SEARCH || enterPressed) {
                    searchMusic()
                    true
                } else false
            }
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    musicSearchDraft = s?.toString().orEmpty()
                    clearSearchButton.visibility = if (musicSearchDraft.isBlank()) View.GONE else View.VISIBLE
                    refreshRecentSearches()
                }
                override fun afterTextChanged(s: android.text.Editable?) = Unit
            })
        }
        searchField?.setText(musicSearchDraft)
        searchShell.addView(searchField, LinearLayout.LayoutParams(0, dp(56), 1f))
        searchShell.addView(clearSearchButton, LinearLayout.LayoutParams(dp(48), dp(48)))
        searchRow.addView(searchShell, LinearLayout.LayoutParams(0, dp(60), 1f))
        searchRow.addView(primaryButton("Search") { searchMusic() }.apply {
            textSize = scaled(14f)
            tag = 14f
        }, LinearLayout.LayoutParams(dp(104), dp(60)).apply { marginStart = dp(8) })
        card.addView(searchRow)

        recentSearchPanel = column().apply {
            setPadding(0, dp(10), 0, 0)
            visibility = View.GONE
        }
        card.addView(recentSearchPanel)
        refreshRecentSearches()

        val filterScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            visibility = View.GONE
            setPadding(0, dp(10), 0, dp(2))
        }
        catalogFilterBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        catalogFilterButtons.clear()
        listOf("All", "Songs", "Artists", "Albums", "Playlists").forEach { filter ->
            val filterButton = secondaryButton(filter) { setCatalogFilter(filter) }.apply {
                textSize = scaled(13f)
                tag = 13f
                isSelected = filter == catalogFilter
            }
            catalogFilterButtons[filter] = filterButton
            catalogFilterBar?.addView(filterButton, LinearLayout.LayoutParams(-2, dp(42)).apply {
                if (filter != "All") marginStart = dp(7)
            })
        }
        filterScroll.addView(catalogFilterBar)
        card.addView(filterScroll)
        catalogFilterBar?.tag = filterScroll

        val browseRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(4))
        }
        browseRow.addView(secondaryButton("Browse all music") { browseHome() }, LinearLayout.LayoutParams(0, dp(50), 1f))
        catalogBackButton = secondaryButton("Back") { browseBack() }.apply { isEnabled = false }
        browseRow.addView(catalogBackButton, LinearLayout.LayoutParams(-2, dp(50)).apply { marginStart = dp(8) })
        card.addView(browseRow)

        catalogMessage = text("Start with a search, or browse the music library.", 14f, MUTED).apply {
            setPadding(dp(2), dp(9), dp(2), dp(5))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        catalogProgress = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true
            visibility = View.GONE
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        card.addView(catalogProgress, LinearLayout.LayoutParams(-1, dp(4)).apply { topMargin = dp(6) })
        card.addView(catalogMessage)
        catalogResults = column()
        card.addView(catalogResults)
        catalogMoreButton = secondaryButton("Show more results") { moreResults() }.apply { visibility = View.GONE }
        card.addView(catalogMoreButton, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(8) })

        val pickPanel = column().apply { setPadding(0, dp(18), 0, 0) }
        pickPanel.addView(text("Quick picks", 17f, INK, bold = true))
        pickPanel.addView(text("Tap a saved pick to search the library.", 13f, MUTED).apply {
            setPadding(0, dp(3), 0, dp(8))
        })
        val pickScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            visibility = View.GONE
        }
        musicShortcuts = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        pickScroll.addView(musicShortcuts)
        pickPanel.addView(pickScroll, LinearLayout.LayoutParams(-1, dp(54)))
        musicPicksStatusView = text("Quick picks will appear here when available.", 13f, MUTED)
        pickPanel.addView(musicPicksStatusView)
        card.addView(pickPanel)
        savedMusicPicks?.let(::renderMusicPicks)

        updateConnection(playerConnected)
        renderPlaybackUi()
        catalogBackButton?.isEnabled = catalogStack.isNotEmpty()
        if (catalogItems.isNotEmpty()) {
            filterScroll.visibility = if (catalogParent.startsWith("search:")) View.VISIBLE else View.GONE
            updateCatalogFilterStyles()
            renderCatalogItems()
        }
        setCatalogLoading(catalogLoading)
        if (catalogLoading) catalogMessage?.text = tr(when {
            catalogItems.isNotEmpty() -> "Loading more music…"
            catalogParent.startsWith("search:") -> "Searching music…"
            else -> "Loading the music library…"
        })
        return card
    }

    private fun buildGamesPanel(): View {
        val card = panel()
        val welcome = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF1F4DC2.toInt(), 0xFF2B75D6.toInt(), 0xFF3448B6.toInt()),
            ).apply { cornerRadius = dp(22).toFloat() }
            clipToOutline = true
            contentDescription = tr("Quick games. All games work offline. No Wi-Fi or account needed.")
        }
        welcome.addView(TextView(this).apply {
            text = "✦"
            textSize = scaled(76f)
            tag = 76f
            gravity = Gravity.CENTER
            setTextColor(0x66FFFFFF)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, FrameLayout.LayoutParams(dp(118), dp(118), Gravity.END or Gravity.CENTER_VERTICAL).apply { marginEnd = dp(21) })
        val welcomeCopy = column().apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(text("A LITTLE FUN FOR THE RIDE", 12f, 0xFFDCEBFF.toInt(), bold = true))
            addView(text("Pick a game", 30f, Color.WHITE, bold = true).apply { setPadding(0, dp(2), 0, dp(3)) })
            addView(text("Five quick games and high scores. No Wi-Fi or account needed.", 14f, Color.WHITE))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        welcome.addView(welcomeCopy, FrameLayout.LayoutParams(-1, -1).apply {
            setMargins(dp(22), dp(10), dp(112), dp(10))
        })
        card.addView(welcome, LinearLayout.LayoutParams(-1, dp(144)))
        val gamesRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val night = PassengerDisplaySettings.isNightMode(this)
        val gameColors = if (night) listOf(
            0xFF2855A0.toInt(), 0xFF6740A1.toInt(), 0xFF9A3862.toInt(),
            0xFF176578.toInt(), 0xFF9A5523.toInt(),
        ) else listOf(
            0xFF2467D1.toInt(), 0xFF8650D2.toInt(), 0xFFD24C8C.toInt(),
            0xFF168DA2.toInt(), 0xFFE98B35.toInt(),
        )
        val games = listOf(
            GameChoice("🧠", "Trivia", "Quick questions", gameColors[0]) { openGame(PassengerGamesActivity.MODE_TRIVIA) },
            GameChoice("🌿", "Brain break", "A calm moment", gameColors[1]) { openGame(PassengerGamesActivity.MODE_BRAIN_BREAK) },
            GameChoice("🔤", "Word scramble", "Unscramble words", gameColors[2]) { openMiniGame(OfflineMiniGamesActivity.MODE_WORD) },
            GameChoice("🧩", "Memory match", "Find matching pairs", gameColors[3]) { openMiniGame(OfflineMiniGamesActivity.MODE_MEMORY) },
            GameChoice("👀", "Find differences", "Spot what changed", gameColors[4]) {
                startActivity(Intent(this, SpotDifferenceActivity::class.java))
            },
        )
        val screenWidthDp = resources.displayMetrics.widthPixels / resources.displayMetrics.density
        val tileWidth = ((screenWidthDp - 100f) / games.size).toInt().coerceIn(116, 174)
        games.forEachIndexed { index, game ->
            gamesRow.addView(gameChoiceTile(game), LinearLayout.LayoutParams(dp(tileWidth), -2).apply {
                if (index > 0) marginStart = dp(8)
            })
        }
        val gamesScroll = android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            addView(gamesRow)
        }
        card.addView(gamesScroll, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(7) })
        card.addView(secondaryButton("High scores") { openLeaderboard() }, LinearLayout.LayoutParams(-1, dp(50)).apply {
            topMargin = dp(10)
        })
        return card
    }

    private data class GameChoice(
        val icon: String,
        val title: String,
        val subtitle: String,
        val accent: Int,
        val onClick: () -> Unit,
    )

    private fun gameChoiceTile(choice: GameChoice): View = Button(this).apply {
        val tileText = "${choice.icon}\n${tr(choice.title)}\n${tr(choice.subtitle)}\n${tr("Play")}  ›"
        val styledText = android.text.SpannableString(tileText)
        val iconEnd = tileText.indexOf('\n')
        val titleEnd = tileText.indexOf('\n', iconEnd + 1)
        styledText.setSpan(android.text.style.RelativeSizeSpan(2.1f), 0, iconEnd, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        styledText.setSpan(android.text.style.RelativeSizeSpan(1.1f), iconEnd + 1, titleEnd, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        text = styledText
        textSize = scaled(15f)
        tag = 15f
        setLineSpacing(dp(2).toFloat(), 1f)
        setAllCaps(false)
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(Color.WHITE)
        isSingleLine = false
        minHeight = dp(when (passengerTextScaleLevel) { 1 -> 176; 2 -> 202; else -> 154 })
        minWidth = 0
        setPadding(dp(10), dp(9), dp(10), dp(9))
        val shape = GradientDrawable().apply {
            cornerRadius = dp(19).toFloat()
            setColor(choice.accent)
            setStroke(dp(1), if (PassengerDisplaySettings.isNightMode(this@MainActivity)) 0x887F9AC1.toInt() else 0x44FFFFFF)
        }
        val mask = GradientDrawable().apply {
            cornerRadius = dp(19).toFloat()
            setColor(Color.WHITE)
        }
        backgroundTintList = null
        background = android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x55FFFFFF), shape, mask,
        )
        elevation = dp(2).toFloat()
        stateListAnimator = null
        contentDescription = "${tr(choice.title)}. ${tr(choice.subtitle)}. ${tr("Play")}"
        setOnClickListener { choice.onClick() }
    }

    private fun openGame(mode: String) {
        startActivity(Intent(this, PassengerGamesActivity::class.java).putExtra(PassengerGamesActivity.EXTRA_MODE, mode))
    }

    private fun openMiniGame(mode: String) {
        startActivity(Intent(this, OfflineMiniGamesActivity::class.java).putExtra(OfflineMiniGamesActivity.EXTRA_MODE, mode))
    }

    private fun openLeaderboard() {
        startActivity(Intent(this, PassengerLeaderboardActivity::class.java))
    }

    private fun buildDriverPanel(): View {
        val card = panel()
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        driverProfileValues = DRIVER_PROFILE_KEYS.associateWith { prefs.getString(it, "").orEmpty() }

        val compact = resources.configuration.screenWidthDp < 840
        val hero = LinearLayout(this).apply {
            orientation = if (compact) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            background = roundedBackground(PAGE, 22, LINE)
            clipToOutline = true
        }
        val intro = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(18), dp(22), dp(19))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                if (PassengerDisplaySettings.isNightMode(this@MainActivity)) {
                    intArrayOf(0xFF17234B.toInt(), 0xFF26376D.toInt())
                } else intArrayOf(PROFILE_BLUE, PROFILE_BLUE_LIGHT),
            ).apply { cornerRadius = dp(22).toFloat() }
        }
        intro.addView(text("You're riding with", 16f, Color.WHITE, bold = true).apply {
            gravity = Gravity.CENTER
        })
        val name = text(prefs.getString("driver_display_name", "Your driver").orEmpty(), 29f, Color.WHITE, bold = true).apply {
            gravity = Gravity.CENTER
            maxLines = 2
            setPadding(0, dp(1), 0, dp(13))
        }
        driverNameView = name
        intro.addView(name)
        val avatar = TextView(this).apply {
            text = name.text.toString().trim().firstOrNull()?.uppercase() ?: "R"
            textSize = scaled(42f)
            tag = 42f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0x2AFFFFFF)
                setStroke(dp(3), 0xE6FFFFFF.toInt())
            }
            contentDescription = tr("Driver profile initial")
        }
        driverProfileInitial = avatar
        val portrait = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF475D7B.toInt())
                setStroke(dp(3), 0xE6FFFFFF.toInt())
            }
            clipToOutline = true
            visibility = View.GONE
            contentDescription = tr("Driver profile photo")
        }
        driverProfilePhotoView = portrait
        val avatarFrame = FrameLayout(this).apply {
            addView(avatar, FrameLayout.LayoutParams(-1, -1))
            addView(portrait, FrameLayout.LayoutParams(-1, -1))
        }
        intro.addView(avatarFrame, LinearLayout.LayoutParams(dp(136), dp(136)).apply { bottomMargin = dp(15) })
        loadDriverProfilePhoto()
        driverNoteView = text(prefs.getString("driver_note", "Happy to help with bags or a local recommendation.").orEmpty(), 15f, Color.WHITE).apply {
            gravity = Gravity.CENTER
            setLineSpacing(dp(2).toFloat(), 1f)
            setPadding(dp(4), 0, dp(4), dp(13))
        }
        intro.addView(driverNoteView)
        val perks = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        listOf("♫" to "Music", "✦" to "Comfort", "▦" to "Games").forEachIndexed { index, (icon, label) ->
            val chip = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(8), dp(8), dp(7))
                background = roundedBackground(0x22FFFFFF, 13, 0x55FFFFFF)
                addView(text(icon, 22f, Color.WHITE, bold = true).apply { gravity = Gravity.CENTER })
                addView(text(tr(label), 10f, Color.WHITE, bold = true).apply { gravity = Gravity.CENTER })
            }
            perks.addView(chip, LinearLayout.LayoutParams(0, dp(61), 1f).apply {
                if (index > 0) marginStart = dp(6)
            })
        }
        intro.addView(perks, LinearLayout.LayoutParams(-1, -2))
        driverProfileHero = hero
        driverProfileIntro = intro
        hero.addView(intro, LinearLayout.LayoutParams(0, -1, 0.43f))

        val about = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(20), dp(22), dp(20))
        }
        about.addView(text("About me", 26f, INK, bold = true))
        about.addView(text("A few things that make this ride a little more personal.", 13f, MUTED).apply {
            setPadding(0, dp(2), 0, dp(9))
        })
        driverProfileAboutContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        rebuildDriverProfileAbout()
        about.addView(driverProfileAboutContainer)
        driverProfileAboutCard = about
        hero.addView(about, LinearLayout.LayoutParams(0, -1, 0.57f))
        updateDriverProfileLayout()
        card.addView(hero)

        card.addView(text("Local recommendations", 19f, INK, bold = true).apply {
            setPadding(0, dp(19), 0, dp(8))
        })
        localGuideContainer = column().apply {
            setPadding(dp(13), dp(13), dp(13), dp(13))
            background = roundedBackground(PAGE, 15, LINE)
            addView(localGuideEmptyState())
        }
        val weatherCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(13), dp(12), dp(13), dp(12))
            background = roundedBackground(if (PassengerDisplaySettings.isNightMode(this@MainActivity)) 0xFF263746.toInt() else 0xFFEAF2F8.toInt(), 17)
        }
        weatherCard.addView(TextView(this).apply {
            text = "☀"
            textSize = scaled(24f)
            tag = 24f
            gravity = Gravity.CENTER
            setTextColor(if (PassengerDisplaySettings.isNightMode(this@MainActivity)) 0xFFA5D3FF.toInt() else 0xFF2879B9.toInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (PassengerDisplaySettings.isNightMode(this@MainActivity)) 0xFF344D60.toInt() else 0xFFD5E9F7.toInt())
            }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        val weatherCopy = column().apply {
            addView(text("Weather near your ride", 16f, INK, bold = true))
            val summary = text(weatherCardText(), 14f, MUTED).apply { setPadding(0, dp(3), 0, 0) }
            weatherView = summary
            addView(summary)
            addView(text("Weather data by MET Norway (CC BY 4.0)", 12f, MUTED).apply {
                setPadding(0, dp(4), 0, 0)
            })
            addView(text(
                "Weather information displayed here is provided for general informational purposes only. Forecasts and conditions are probabilistic and may not be accurate for your specific location or time. This data should not be used as the sole basis for decisions involving personal safety, aviation, marine navigation, emergency planning, or other safety-critical activities. Always consult official meteorological services and relevant authorities for decisions where accuracy is critical.",
                12f,
                MUTED,
            ).apply { setPadding(0, dp(4), 0, 0) })
        }
        weatherCard.addView(weatherCopy, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(11) })
        weatherTipView = text(weatherTipValue, 14f, GREEN).apply {
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = roundedBackground(if (PassengerDisplaySettings.isNightMode(this@MainActivity)) 0xFF293C30.toInt() else SOFT_GREEN, 14)
            visibility = if (weatherTipValue.isBlank()) View.GONE else View.VISIBLE
        }
        card.addView(localGuideContainer)
        weatherCardView = weatherCard.apply {
            visibility = if (weatherSummaryValue.isBlank()) View.GONE else View.VISIBLE
        }
        card.addView(weatherCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(11) })
        card.addView(weatherTipView, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(7) })
        savedLocalGuide?.let(::renderLocalGuide)
        return card
    }

    private fun localGuideEmptyState(): View = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(TextView(this@MainActivity).apply {
            text = "⌖"
            textSize = scaled(25f)
            tag = 25f
            gravity = Gravity.CENTER
            setTextColor(if (PassengerDisplaySettings.isNightMode(this@MainActivity)) 0xFFC4ACFF.toInt() else 0xFF7451BC.toInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (PassengerDisplaySettings.isNightMode(this@MainActivity)) 0xFF392F4D.toInt() else 0xFFF0EAFE.toInt())
            }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(dp(46), dp(46)))
        val message = column().apply {
            addView(text("Local favorites", 15f, INK, bold = true))
            addView(text("Your driver hasn't added local recommendations yet.", 13f, MUTED).apply {
                setPadding(0, dp(2), 0, 0)
            })
        }
        addView(message, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(11) })
    }

    private fun chooseDriverPhoto() {
        launchPhotoFilePicker(REQUEST_DRIVER_PHOTO)
    }

    private fun photoPickerIntent(): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val photoPicker = Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*")
            if (photoPicker.resolveActivity(packageManager) != null) return photoPicker
        }
        return photoFilePickerIntent()
    }

    private fun photoFilePickerIntent(): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        type = "image/*"
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
    }

    private fun launchPhotoFilePicker(requestCode: Int) {
        val picker = photoFilePickerIntent()
        if (picker.resolveActivity(packageManager) == null) {
            Toast.makeText(this, "No photo or file picker is available on this device.", Toast.LENGTH_LONG).show()
            return
        }
        startActivityForResult(picker, requestCode)
    }

    private fun managePhotoSources() {
        val settingsIntent = Intent(MediaStore.ACTION_PICK_IMAGES_SETTINGS)
        if (settingsIntent.resolveActivity(packageManager) == null) {
            Toast.makeText(this, "Photo source settings aren't available on this Android version.", Toast.LENGTH_LONG).show()
            return
        }
        startActivity(settingsIntent)
    }

    private fun saveDriverPhoto(uri: Uri) {
        val saved = runCatching {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            true
        }.getOrDefault(false)
        if (!saved) {
            Toast.makeText(this, "Android couldn't keep access to that photo. Choose it again from Photos or Files.", Toast.LENGTH_LONG).show()
            return
        }
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val oldUri = prefs.getString(PREF_DRIVER_PHOTO_URI, null)?.let(Uri::parse)
        prefs.edit().putString(PREF_DRIVER_PHOTO_URI, uri.toString()).apply()
        if (oldUri != null && oldUri != uri) {
            runCatching { contentResolver.releasePersistableUriPermission(oldUri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        loadDriverProfilePhoto()
    }

    private fun choosePassengerProfilePhoto() {
        android.app.AlertDialog.Builder(this)
            .setTitle("Choose a profile photo")
            .setItems(arrayOf("Photos, including Google Photos", "Browse files on this device")) { _, selection ->
                if (selection == 0) {
                    startActivityForResult(photoPickerIntent(), REQUEST_PROFILE_PHOTO)
                } else {
                    launchPhotoFilePicker(REQUEST_PROFILE_PHOTO)
                }
            }
            .show()
    }

    private fun savePassengerProfilePhoto(uri: Uri) {
        profileImageExecutor.execute {
            val encodeResult = runCatching { encodePassengerProfilePhoto(uri) }
            val encoded = encodeResult.getOrNull()
            if (encodeResult.isFailure) {
                val failureType = encodeResult.exceptionOrNull()?.javaClass?.simpleName ?: "unknown"
                android.util.Log.w(TAG, "Profile photo import failed in decoder ($failureType)")
            }
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                if (encoded.isNullOrBlank()) {
                    android.app.AlertDialog.Builder(this)
                        .setTitle("Couldn't use that photo")
                        .setMessage("Try browsing the device files instead. For a Google Photos backup, allow Photo Picker access in Google Photos settings first.")
                        .setPositiveButton("Browse files") { _, _ -> launchPhotoFilePicker(REQUEST_PROFILE_PHOTO) }
                        .setNegativeButton("Cancel", null)
                        .show()
                    return@runOnUiThread
                }
                getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
                    .putString(PREF_DRIVER_PROFILE_PHOTO_DATA, encoded)
                    .putBoolean(PREF_DRIVER_PROFILE_PHOTO_REMOVED, false)
                    .apply()
                refreshDriverProfileEditorPhoto()
                Toast.makeText(this, "Profile photo saved. It will sync when the tablet is connected.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun encodePassengerProfilePhoto(uri: Uri): String? {
        val source = decodePassengerProfilePhoto(uri) ?: return null
        try {
            val cropSide = minOf(source.width, source.height).coerceAtLeast(1)
            val left = (source.width - cropSide) / 2
            val top = (source.height - cropSide) / 2
            val sourceRect = Rect(left, top, left + cropSide, top + cropSide)
            for (size in intArrayOf(640, 512, 384)) {
                val thumbnail = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.RGB_565)
                try {
                    Canvas(thumbnail).apply {
                        drawColor(Color.WHITE)
                        drawBitmap(
                            source,
                            sourceRect,
                            Rect(0, 0, size, size),
                            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
                        )
                    }
                    for (quality in intArrayOf(90, 86, 82, 76, 68, 60)) {
                        val output = ByteArrayOutputStream()
                        if (!thumbnail.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, output)) continue
                        val encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                        if (encoded.length <= MAX_PROFILE_PHOTO_BASE64_CHARS) return encoded
                    }
                } finally {
                    thumbnail.recycle()
                }
            }
        } finally {
            source.recycle()
        }
        return null
    }

    private fun decodePassengerProfilePhoto(uri: Uri): android.graphics.Bitmap? {
        val decodedByImageDecoder = if (Build.VERSION.SDK_INT >= 28) runCatching {
            val imageSource = ImageDecoder.createSource(contentResolver, uri)
            ImageDecoder.decodeBitmap(imageSource) { decoder, info, _ ->
                val maxDimension = maxOf(info.size.width, info.size.height).coerceAtLeast(1)
                val ratio = minOf(1f, 1_280f / maxDimension)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSize(
                    (info.size.width * ratio).toInt().coerceAtLeast(1),
                    (info.size.height * ratio).toInt().coerceAtLeast(1),
                )
            }
        }.getOrNull() else null
        if (decodedByImageDecoder != null) return decodedByImageDecoder

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1_280) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }

    private fun removePassengerProfilePhoto() {
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
            .remove(PREF_DRIVER_PROFILE_PHOTO_DATA)
            .putBoolean(PREF_DRIVER_PROFILE_PHOTO_REMOVED, true)
            .apply()
        refreshDriverProfileEditorPhoto()
        Toast.makeText(this, "Profile photo removed.", Toast.LENGTH_SHORT).show()
    }

    private fun refreshDriverProfileEditorPhoto() {
        val image = driverProfileEditorPhotoView ?: return
        val placeholder = driverProfileEditorPhotoPlaceholder ?: return
        val encoded = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            .getString(PREF_DRIVER_PROFILE_PHOTO_DATA, "").orEmpty()
        if (encoded.isBlank()) {
            image.setImageDrawable(null)
            image.visibility = View.GONE
            placeholder.visibility = View.VISIBLE
            return
        }
        image.visibility = View.INVISIBLE
        placeholder.visibility = View.VISIBLE
        profileImageExecutor.execute {
            val bitmap = runCatching {
                val bytes = Base64.decode(encoded, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
            runOnUiThread {
                if (isFinishing || driverProfileEditorPhotoView !== image) return@runOnUiThread
                val activeEncoded = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
                    .getString(PREF_DRIVER_PROFILE_PHOTO_DATA, "").orEmpty()
                if (activeEncoded != encoded) return@runOnUiThread
                if (bitmap != null) {
                    image.setImageBitmap(bitmap)
                    image.visibility = View.VISIBLE
                    placeholder.visibility = View.GONE
                } else {
                    image.setImageDrawable(null)
                    image.visibility = View.GONE
                    placeholder.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun clearDriverPhoto() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        prefs.getString(PREF_DRIVER_PHOTO_URI, null)?.let { value ->
            runCatching { contentResolver.releasePersistableUriPermission(Uri.parse(value), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        prefs.edit().remove(PREF_DRIVER_PHOTO_URI).apply()
        driverProfilePhotoView?.apply {
            setImageDrawable(null)
            visibility = View.GONE
        }
        driverProfileInitial?.visibility = View.VISIBLE
    }

    private fun loadDriverProfilePhoto() {
        val image = driverProfilePhotoView ?: return
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val encoded = prefs.getString(PREF_DRIVER_PROFILE_PHOTO_DATA, "").orEmpty()
        if (encoded.isNotBlank()) {
            image.visibility = View.INVISIBLE
            profileImageExecutor.execute {
                val bitmap = runCatching {
                    val bytes = Base64.decode(encoded, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }.getOrNull()
                runOnUiThread {
                    if (isFinishing || driverProfilePhotoView !== image) return@runOnUiThread
                    if (prefs.getString(PREF_DRIVER_PROFILE_PHOTO_DATA, "").orEmpty() != encoded) return@runOnUiThread
                    if (bitmap != null) {
                        image.setImageBitmap(bitmap)
                        image.visibility = View.VISIBLE
                        driverProfileInitial?.visibility = View.GONE
                    } else {
                        loadDriverProfilePhotoFromUri(image, prefs.getString(PREF_DRIVER_PHOTO_URI, null).orEmpty())
                    }
                }
            }
            return
        }
        loadDriverProfilePhotoFromUri(image, prefs.getString(PREF_DRIVER_PHOTO_URI, null).orEmpty())
    }

    private fun loadDriverProfilePhotoFromUri(image: ImageView, uriString: String) {
        if (uriString.isBlank()) {
            image.setImageDrawable(null)
            image.visibility = View.GONE
            driverProfileInitial?.visibility = View.VISIBLE
            return
        }
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        image.visibility = View.INVISIBLE
        profileImageExecutor.execute {
            val bitmap = runCatching {
                if (Build.VERSION.SDK_INT >= 28) {
                    val source = ImageDecoder.createSource(contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        val maxDimension = maxOf(info.size.width, info.size.height).coerceAtLeast(1)
                        val ratio = minOf(1f, 640f / maxDimension)
                        decoder.setTargetSize(
                            (info.size.width * ratio).toInt().coerceAtLeast(1),
                            (info.size.height * ratio).toInt().coerceAtLeast(1),
                        )
                    }
                } else {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 640) sample *= 2
                    val options = BitmapFactory.Options().apply { inSampleSize = sample }
                    contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                }
            }.getOrNull()
            runOnUiThread {
                if (isFinishing || driverProfilePhotoView !== image) return@runOnUiThread
                val activeUri = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
                    .getString(PREF_DRIVER_PHOTO_URI, null)
                if (activeUri != uriString) return@runOnUiThread
                if (bitmap != null) {
                    image.setImageBitmap(bitmap)
                    image.visibility = View.VISIBLE
                    driverProfileInitial?.visibility = View.GONE
                } else {
                    image.setImageDrawable(null)
                    image.visibility = View.GONE
                    driverProfileInitial?.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun rebuildDriverProfileAbout() {
        val container = driverProfileAboutContainer ?: return
        container.removeAllViews()
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val rows = buildList {
            add("Local favorite" to prefs.getString("driver_favorite", "").orEmpty())
            add("Hometown" to driverProfileValues["driver_hometown"].orEmpty())
            add("Favorite food" to driverProfileValues["driver_favorite_food"].orEmpty())
            add("Favorite hobby" to driverProfileValues["driver_hobby"].orEmpty())
            add("Favorite team or sport" to driverProfileValues["driver_favorite_team"].orEmpty())
            add("Ask me about" to driverProfileValues["driver_ask_about"].orEmpty())
            add("My tips go towards" to driverProfileValues["driver_tip_goal"].orEmpty())
        }.filter { it.second.isNotBlank() && it.second != "Add a favorite spot" }
        if (rows.isEmpty()) {
            container.addView(text("Your driver hasn't added profile details yet.", 14f, MUTED).apply {
                setPadding(0, dp(7), 0, dp(7))
            })
            return
        }
        rows.forEachIndexed { index, (label, value) ->
            val detail = column().apply {
                setPadding(dp(2), dp(8), dp(2), dp(9))
                addView(text(tr(label), 13f, MUTED, bold = true))
                addView(text(value, 16f, INK, bold = true).apply {
                    setLineSpacing(dp(2).toFloat(), 1f)
                    setPadding(0, dp(3), 0, 0)
                })
            }
            container.addView(detail, LinearLayout.LayoutParams(-1, -2))
            if (index < rows.lastIndex) {
                container.addView(View(this).apply { setBackgroundColor(backgroundColor(LINE)) },
                    LinearLayout.LayoutParams(-1, dp(1)))
            }
        }
    }

    private fun updateDriverProfileLayout() {
        val hero = driverProfileHero ?: return
        val intro = driverProfileIntro ?: return
        val about = driverProfileAboutCard ?: return
        val compact = resources.configuration.screenWidthDp < 840
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val hasAboutDetails = driverProfileValues.values.any(String::isNotBlank) ||
            prefs.getString("driver_favorite", "").orEmpty().isNotBlank()
        if (compact || !hasAboutDetails) {
            hero.orientation = LinearLayout.VERTICAL
            intro.layoutParams = LinearLayout.LayoutParams(-1, -2)
            about.layoutParams = LinearLayout.LayoutParams(-1, -2)
        } else {
            hero.orientation = LinearLayout.HORIZONTAL
            intro.layoutParams = LinearLayout.LayoutParams(0, -1, 0.43f)
            about.layoutParams = LinearLayout.LayoutParams(0, -1, 0.57f)
        }
    }

    private fun buildRestPanel(): View {
        val card = panel()
        card.addView(sectionHeading("Need a quiet moment?", "Dim the screen for a break. Tap it to come back."))
        quietButton = secondaryButton(if (adsPausedForRide) "Ads paused" else "Pause ads this ride") {
            setAdsPausedForRide(!adsPausedForRide)
        }
        card.addView(quietButton, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(11) })
        quietStatusView = text(adsPauseStatusText(), 12f, MUTED).apply { setPadding(0, dp(5), 0, dp(2)) }
        card.addView(quietStatusView)
        card.addView(secondaryButton("Rest mode") {
            startActivity(Intent(this, RestModeActivity::class.java))
        },
            LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(8) })
        return card
    }

    private fun buildDisplayPanel(): View {
        val card = panel()
        card.addView(sectionHeading("Display & language", "Adjust brightness, text size, and passenger language."))
        card.addView(secondaryButton("Night display settings") { showBrightnessPicker() },
            LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(11) })
        displayScaleButton = secondaryButton(textScaleOptionLabel()) {
            cyclePassengerTextScale()
        }
        card.addView(displayScaleButton, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(11) })
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val savedBrightness = prefs.getInt("passenger_brightness", 80).coerceIn(20, 100)
        card.addView(text("Brightness", 14f, INK, bold = true).apply { setPadding(0, dp(15), 0, dp(2)) })
        brightnessValueLabel = text("$savedBrightness%", 12f, MUTED)
        card.addView(brightnessValueLabel)
        val presetRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(7), 0, 0)
        }
        listOf("Night" to 25, "Soft" to 45, "Day" to 75, "Full" to 100).forEachIndexed { index, (label, value) ->
            val preset = secondaryButton(label) { setPassengerBrightness(value, persist = true) }.apply {
                contentDescription = tr("$label brightness, $value percent")
                textSize = scaled(12f)
            }
            presetRow.addView(preset, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                if (index > 0) marginStart = dp(6)
            })
        }
        card.addView(presetRow)
        val seek = SeekBar(this).apply {
            max = 100
            if (Build.VERSION.SDK_INT >= 26) min = 20
            progress = savedBrightness
            contentDescription = tr("Passenger screen brightness")
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar, value: Int, fromUser: Boolean) {
                    if (fromUser) setPassengerBrightness(value, persist = false)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar) {
                    getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit().putInt("passenger_brightness", seekBar.progress).apply()
                    applySavedBrightness()
                }
            })
        }
        brightnessSeekBar = seek
        card.addView(seek, LinearLayout.LayoutParams(-1, dp(48)))
        card.addView(secondaryButton(currentLanguageLabel()) { choosePassengerLanguage() },
            LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(5) })
        return card
    }

    private fun currentLanguageLabel() = if (currentLanguage() == "es") "Language: Español" else "Language: English"

    private fun currentLanguageCode() = if (currentLanguage() == "es") "ES" else "EN"

    private fun currentLanguage() = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).getString("passenger_language", "en") ?: "en"

    private fun choosePassengerLanguage() {
        val labels = arrayOf("English", "Español")
        passengerDialogBuilder()
            .setTitle("Passenger language / Idioma del pasajero")
            .setItems(labels) { _, selected ->
                getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
                    .putString("passenger_language", if (selected == 1) "es" else "en").apply()
                recreate()
            }
            .show()
    }

    private fun setPassengerBrightness(percent: Int, persist: Boolean) {
        val safe = percent.coerceIn(20, 100)
        if (brightnessSeekBar?.progress != safe) brightnessSeekBar?.progress = safe
        if (persist) getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit().putInt("passenger_brightness", safe).apply()
        applySavedBrightness()
    }

    private fun showBrightnessPicker() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(6), dp(22), dp(2))
        }
        val autoDim = Switch(this).apply {
            text = tr("Dim automatically at night")
            setTextColor(color(INK))
            isChecked = prefs.getBoolean(PREF_AUTO_NIGHT_DIM, true)
            setOnCheckedChangeListener { _, enabled ->
                prefs.edit().putBoolean(PREF_AUTO_NIGHT_DIM, enabled).apply()
                refreshNightDisplay(rebuild = true)
            }
        }
        content.addView(autoDim, LinearLayout.LayoutParams(-1, dp(56)))
        content.addView(secondaryButton(appearanceLabel()) {
            brightnessDialog?.dismiss()
            showAppearancePicker()
        },
            LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(6) })
        content.addView(secondaryButton(nightHoursLabel()) {
            brightnessDialog?.dismiss()
            chooseNightHours()
        },
            LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(7) })

        val nightPercentLabel = text("${tr("Night brightness")} · ${PassengerDisplaySettings.nightBrightness(this)}%", 13f, MUTED)
        content.addView(nightPercentLabel, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(13) })
        content.addView(SeekBar(this).apply {
            max = 35
            progress = PassengerDisplaySettings.nightBrightness(this@MainActivity) - 5
            contentDescription = tr("Night screen brightness")
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar, value: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    val percent = (value + 5).coerceIn(5, 40)
                    nightPercentLabel.text = tr("Night brightness") + " · $percent%"
                    prefs.edit().putInt(PREF_NIGHT_BRIGHTNESS, percent).apply()
                    applySavedBrightness()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
            })
        }, LinearLayout.LayoutParams(-1, dp(48)))

        content.addView(text("Screen brightness", 13f, MUTED).apply { setPadding(0, dp(10), 0, dp(2)) })
        listOf("Night · 25%" to 25, "Soft · 45%" to 45, "Day · 75%" to 75, "Full · 100%" to 100).forEach { (label, level) ->
            content.addView(secondaryButton(label) { setPassengerBrightness(level, persist = true) },
                LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(5) })
        }
        val dialog = passengerDialogBuilder()
            .setTitle(tr("Brightness & night display"))
            .setView(content)
            .setPositiveButton(tr("Done"), null)
            .create()
        brightnessDialog = dialog
        dialog.setOnDismissListener { if (brightnessDialog === dialog) brightnessDialog = null }
        dialog.show()
        if (PassengerDisplaySettings.isNightMode(this)) {
            dialog.window?.setBackgroundDrawable(roundedBackground(0xFF141A16.toInt(), 18, 0xFF344139.toInt()))
        }
    }

    private fun applySavedBrightness() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        PassengerDisplaySettings.applyBrightness(window, this)
        val base = prefs.getInt("passenger_brightness", 80).coerceIn(20, 100)
        if (brightnessSeekBar?.progress != base) brightnessSeekBar?.progress = base
        val effective = PassengerDisplaySettings.effectiveBrightness(this)
        brightnessValueLabel?.text = if (PassengerDisplaySettings.isNightDimActive(this)) {
            "${effective ?: PassengerDisplaySettings.nightBrightness(this)}% · automatic"
        } else "${effective ?: base}%"
    }

    private fun appearanceLabel(): String = when (
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).getString(PREF_APPEARANCE, "auto")
    ) {
        "dark" -> tr("Appearance: Always dark")
        "light" -> tr("Appearance: Always light")
        else -> tr("Appearance: Follow night schedule")
    }

    private fun showAppearancePicker() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val modes = arrayOf("Follow night schedule", "Always dark", "Always light")
        val values = arrayOf("auto", "dark", "light")
        val current = values.indexOf(prefs.getString(PREF_APPEARANCE, "auto")).coerceAtLeast(0)
        passengerDialogBuilder()
            .setTitle(tr("Appearance"))
            .setSingleChoiceItems(modes.map(::tr).toTypedArray(), current) { dialog, which ->
                prefs.edit().putString(PREF_APPEARANCE, values[which]).apply()
                refreshNightDisplay(rebuild = true)
                dialog.dismiss()
                showBrightnessPicker()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun nightHoursLabel(): String = "${tr("Night hours")}: ${formatClock(nightStartMinute())}–${formatClock(nightEndMinute())}"

    private fun nightStartMinute() = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        .getInt(PREF_NIGHT_START, 21 * 60).coerceIn(0, 1439)

    private fun nightEndMinute() = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        .getInt(PREF_NIGHT_END, 7 * 60).coerceIn(0, 1439)

    private fun formatClock(minutes: Int): String {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, minutes / 60)
            set(Calendar.MINUTE, minutes % 60)
        }
        return android.text.format.DateFormat.getTimeFormat(this).format(calendar.time)
    }

    private fun chooseNightHours() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val start = nightStartMinute()
        TimePickerDialog(this, timePickerTheme(), { _, hour, minute ->
            prefs.edit().putInt(PREF_NIGHT_START, hour * 60 + minute).apply()
            val end = nightEndMinute()
            TimePickerDialog(this, timePickerTheme(), { _, endHour, endMinute ->
                prefs.edit().putInt(PREF_NIGHT_END, endHour * 60 + endMinute).apply()
                refreshNightDisplay(rebuild = true)
                showBrightnessPicker()
            }, end / 60, end % 60, android.text.format.DateFormat.is24HourFormat(this)).apply {
                passengerDialogs[this] = Unit
                setTitle(tr("Choose when night dimming ends"))
            }.show()
        }, start / 60, start % 60, android.text.format.DateFormat.is24HourFormat(this)).apply {
            passengerDialogs[this] = Unit
            setTitle(tr("Choose when night dimming starts"))
        }.show()
    }

    private fun refreshNightDisplay(rebuild: Boolean) {
        if (!isTablet) return
        val latestNightMode = PassengerDisplaySettings.isNightMode(this)
        val changed = latestNightMode != renderedNightMode
        renderedNightMode = latestNightMode
        window.statusBarColor = backgroundColor(PAGE)
        window.navigationBarColor = backgroundColor(PAGE)
        applySavedBrightness()
        if (changed && rebuild && passengerRoot != null) rebuildPassengerLauncher()
        updateExpressiveScreens()
    }

    private fun loadFreshWeather(prefs: android.content.SharedPreferences) {
        val updatedAt = prefs.getLong("weather_updated_at", 0L)
        val providerFresh = prefs.getString("weather_provider", "") == WeatherClient.PROVIDER_ID
        if (!providerFresh || !WeatherClient.isCurrentConditionsFresh(updatedAt)) {
            clearStoredWeather(prefs)
            weatherAreaValue = ""
            weatherSummaryValue = ""
            weatherTipValue = ""
            weatherForecastDays = emptyList()
            weatherForecastHours = emptyList()
            return
        }
        weatherAreaValue = prefs.getString("weather_area", "").orEmpty()
        weatherSummaryValue = prefs.getString("weather_summary", "").orEmpty()
        weatherTipValue = prefs.getString("weather_tip", "").orEmpty()
        weatherForecastDays = WeatherClient.parseForecastDays(prefs.getString("weather_forecast", ""))
        weatherForecastHours = WeatherClient.parseForecastHours(prefs.getString("weather_hourly", ""))
        scheduleWeatherExpiry(updatedAt)
    }

    private fun clearStoredWeather(prefs: android.content.SharedPreferences) {
        prefs.edit()
            .remove("weather_area")
            .remove("weather_summary")
            .remove("weather_tip")
            .remove("weather_forecast")
            .remove("weather_hourly")
            .remove("weather_updated_at")
            .remove("weather_expires_at")
            .remove("weather_provider")
            .apply()
    }

    private fun phoneWeatherStatusText(prefs: android.content.SharedPreferences): String {
        val updatedAt = prefs.getLong("weather_updated_at", 0L)
        val providerFresh = prefs.getString("weather_provider", "") == WeatherClient.PROVIDER_ID
        return if (providerFresh && WeatherClient.isCurrentConditionsFresh(updatedAt)) {
            "${prefs.getString("weather_area", "").orEmpty()} · ${prefs.getString("weather_summary", "").orEmpty()}"
        } else {
            val place = prefs.getString("weather_city", "").orEmpty().trim().ifBlank {
                if (prefs.getBoolean("weather_auto_location", true)) "Current location" else "Weather city not set"
            }
            "$place · No update yet"
        }
    }

    private fun scheduleWeatherExpiry(updatedAt: Long) {
        weatherExpiryHandler.removeCallbacks(weatherExpiryCheck)
        if (updatedAt <= 0L) return
        val ageMillis = System.currentTimeMillis() - updatedAt
        val remainingMillis = WeatherClient.CURRENT_CONDITIONS_MAX_AGE_MS - ageMillis
        if (ageMillis < 0L || remainingMillis <= 0L) {
            expirePassengerWeatherIfNeeded()
        } else {
            weatherExpiryHandler.postDelayed(weatherExpiryCheck, remainingMillis)
        }
    }

    private fun expirePassengerWeatherIfNeeded() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val updatedAt = prefs.getLong("weather_updated_at", 0L)
        val providerFresh = prefs.getString("weather_provider", "") == WeatherClient.PROVIDER_ID
        if (providerFresh && WeatherClient.isCurrentConditionsFresh(updatedAt)) {
            scheduleWeatherExpiry(updatedAt)
            return
        }
        clearStoredWeather(prefs)
        weatherAreaValue = ""
        weatherSummaryValue = ""
        weatherTipValue = ""
        weatherForecastDays = emptyList()
        weatherForecastHours = emptyList()
        weatherView?.text = weatherCardText()
        weatherCardView?.visibility = View.GONE
        weatherTipView?.text = ""
        weatherTipView?.visibility = View.GONE
        phoneConsoleState.value = phoneConsoleState.value.copy(weatherStatus = phoneWeatherStatusText(prefs))
    }

    private fun weatherCardText(): String = if (weatherSummaryValue.isBlank()) {
        "Weather isn't available right now."
    } else {
        val summary = weatherSummaryValue.split(" · ").joinToString(" · ") { tr(it) }
        listOf(weatherAreaValue, summary).filter(String::isNotBlank).joinToString(" · ")
    }

    private fun buildScreensaverPanel(): View {
        val card = panel()
        card.addView(sectionHeading("Ad screensaver", "Rotate your own promo videos and images when the tablet is idle."))
        screensaverStatus = text("${loadAdUris().size} ad files selected", 12f, MUTED).apply {
            setPadding(0, dp(12), 0, dp(4))
        }
        updateScreensaverStatus()
        card.addView(screensaverStatus)
        screensaverDiagnostics = text("No playback check yet. Preview your ads to check each file.", 12f, MUTED).apply {
            setPadding(dp(11), dp(9), dp(11), dp(9))
            background = roundedBackground(PAGE, 13, LINE)
        }
        updateScreensaverDiagnostics()
        card.addView(screensaverDiagnostics, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        actions.addView(secondaryButton("Choose ads") { chooseAdMedia() }, LinearLayout.LayoutParams(0, dp(48), 1f))
        actions.addView(secondaryButton("Clear ads") { clearAdMedia() }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(8) })
        card.addView(actions)
        card.addView(secondaryButton("Add my business videos") { addBundledBusinessVideos() },
            LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) })
        card.addView(secondaryButton("Preview ad rotation") {
            if (loadAdUris().isEmpty()) {
                Toast.makeText(this, tr("Choose ads before previewing the rotation."), Toast.LENGTH_SHORT).show()
            } else startActivity(Intent(this, AdScreensaverActivity::class.java))
        }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) })
        card.addView(text("Promotional videos play silently so they don't interrupt ride music.", 13f, MUTED).apply {
            setPadding(0, dp(7), 0, dp(2))
        })
        val idleMinutes = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).getInt("screensaver_idle_minutes", 5)
        card.addView(text("Start after inactivity", 15f, INK, bold = true).apply {
            setPadding(0, dp(14), 0, dp(4))
        })
        val delays = android.widget.RadioGroup(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        for (minutes in listOf(2, 5, 10)) {
            val choice = android.widget.RadioButton(this).apply {
                id = View.generateViewId()
                text = "$minutes min"
                textSize = scaled(14f)
                minHeight = dp(52)
                setTextColor(color(INK))
                tag = minutes
            }
            delays.addView(choice, LinearLayout.LayoutParams(0, -2, 1f))
            if (idleMinutes == minutes) delays.check(choice.id)
        }
        delays.setOnCheckedChangeListener { group, id ->
            val minutes = group.findViewById<View>(id)?.tag as? Int ?: return@setOnCheckedChangeListener
            getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
                .putInt("screensaver_idle_minutes", minutes).apply()
            resetIdleTimer()
        }
        card.addView(delays)
        return card
    }

    private fun loadAdUris(): List<String> {
        val raw = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).getString("ad_media_uris", "[]") ?: "[]"
        return runCatching {
            val array = org.json.JSONArray(raw)
            List(array.length()) { index -> array.getString(index) }
        }.getOrDefault(emptyList())
    }

    private fun auditSelectedAdMedia(uris: List<String> = loadAdUris()) {
        val snapshot = uris.distinct()
        if (snapshot.isEmpty()) return
        val generation = ++adMediaAuditGeneration
        adMediaAuditExecutor.execute {
            val retired = snapshot.filter { value ->
                runCatching { AdMediaAudit.identify(applicationContext, Uri.parse(value)) }
                    .getOrDefault(AdAccess.ORDINARY) == AdAccess.RETIRED
            }.toSet()
            if (retired.isEmpty()) return@execute
            runOnUiThread {
                if (isFinishing || isDestroyed || generation != adMediaAuditGeneration) return@runOnUiThread
                val current = loadAdUris()
                val removed = current.filter { it in retired }
                if (removed.isEmpty()) return@runOnUiThread
                val retained = current.filterNot { it in retired }
                getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
                    .putString("ad_media_uris", org.json.JSONArray(retained).toString())
                    .apply()
                removed.forEach { value ->
                    runCatching {
                        contentResolver.releasePersistableUriPermission(
                            Uri.parse(value),
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    }
                }
                updateScreensaverStatus()
                Toast.makeText(
                    this,
                    tr("Older Meetmarket and Sniffies ads were removed from the rotation."),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    private fun updateScreensaverDiagnostics() {
        val output = screensaverDiagnostics ?: return
        val raw = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            .getString(AdScreensaverActivity.PREF_AD_PLAYBACK_DIAGNOSTICS, null)
        val details = runCatching {
            val report = JSONObject(raw ?: return@runCatching null)
            val summary = report.optString("summary").takeIf(String::isNotBlank)
                ?: "Playback check complete."
            val items = report.optJSONArray("items") ?: return@runCatching summary
            val rows = (0 until items.length()).mapNotNull { index ->
                val item = items.optJSONObject(index) ?: return@mapNotNull null
                val status = item.optString("status")
                if (status == "pending") return@mapNotNull null
                val slot = item.optInt("slot", index + 1).coerceAtLeast(1)
                val type = item.optString("type").takeIf(String::isNotBlank) ?: "media"
                val reason = item.optString("reason").takeIf(String::isNotBlank)
                "Ad $slot · $type · $status" + (reason?.let { " · $it" } ?: "")
            }
            (listOf(summary) + rows).joinToString("\n")
        }.getOrNull()
        output.text = details ?: "No playback check yet. Preview your ads to check each file."
    }

    private fun chooseAdMedia() {
        val picker = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(picker, REQUEST_AD_MEDIA)
    }

    private fun addBundledBusinessVideos() {
        val businessVideos = bundledBusinessVideoUris()
        val legacyBusinessAds = legacyBusinessAdUriMap()
        val oldUris = loadAdUris()
        val oldUriSet = oldUris.toSet()
        val preservedUris = oldUris.filterNot { uri ->
            uri in legacyBusinessAds || BusinessAdCampaigns.isRetiredUri(Uri.parse(uri), packageName)
        }
        val mergedUris = (preservedUris + businessVideos).distinct().take(MAX_AD_MEDIA_ITEMS)
        val addedCount = businessVideos.count { it in mergedUris && it !in oldUriSet }
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
            .putString("ad_media_uris", org.json.JSONArray(mergedUris).toString())
            .apply()
        updateScreensaverStatus()
        resetIdleTimer()
        Toast.makeText(
            this,
            if (addedCount > 0) tr("Business videos added to the rotation.")
            else tr("Business videos are already in the rotation or the rotation is full."),
            Toast.LENGTH_SHORT,
        ).show()
    }

    private fun bundledBusinessVideoUris(): List<String> = BusinessAdCampaigns.all.map { campaign ->
        "android.resource://$packageName/raw/${campaign.videoResourceName}"
    }

    private fun legacyBusinessAdUriMap(): Map<String, String> {
        val videosBySlug = BusinessAdCampaigns.all.associate { campaign ->
            campaign.slug to "android.resource://$packageName/raw/${campaign.videoResourceName}"
        }
        return mapOf(
            "android.resource://com.ridecompanion.app/2130968576" to videosBySlug.getValue("petcare"),
            "android.resource://com.ridecompanion.app/2130968577" to videosBySlug.getValue("steadlane"),
            "android.resource://com.ridecompanion.app/2130968578" to videosBySlug.getValue("duevinci"),
            "android.resource://$packageName/${R.drawable.business_ad_petcare}" to videosBySlug.getValue("petcare"),
            "android.resource://$packageName/${R.drawable.business_ad_hytch}" to videosBySlug.getValue("steadlane"),
            "android.resource://$packageName/${R.drawable.business_ad_duevinci}" to videosBySlug.getValue("duevinci"),
            "android.resource://$packageName/raw/business_ad_hytch" to videosBySlug.getValue("steadlane"),
        )
    }

    private fun upgradeLegacyBusinessAds() {
        val oldUris = loadAdUris()
        if (oldUris.isEmpty()) return
        val replacements = legacyBusinessAdUriMap()
        val migrated = oldUris
            .filterNot { uri -> BusinessAdCampaigns.isRetiredUri(Uri.parse(uri), packageName) }
            .map { uri -> replacements[uri] ?: uri }
            .distinct()
        if (migrated == oldUris) return
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
            .putString("ad_media_uris", org.json.JSONArray(migrated).toString())
            .apply()
        updateScreensaverStatus()
    }

    private fun ensureDefaultBusinessAdsLoaded() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        if (prefs.getBoolean("business_ads_auto_seeded", false)) return
        val existing = loadAdUris()
        if (existing.isEmpty()) {
            val businessVideos = bundledBusinessVideoUris()
            prefs.edit()
                .putString("ad_media_uris", org.json.JSONArray(businessVideos).toString())
                .putBoolean("business_ads_auto_seeded", true)
                .apply()
            updateScreensaverStatus()
        } else {
            prefs.edit().putBoolean("business_ads_auto_seeded", true).apply()
        }
    }

    /** Adds the buy-ad-space house ad once to existing rotations; clearing ads stays respected. */
    private fun ensureAdSpaceHouseAdLoaded() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        if (prefs.getBoolean("adspace_house_ad_added_v1", false)) return
        val adspaceUri = bundledBusinessVideoUris().firstOrNull { it.endsWith("/business_ad_adspace") }
        val current = loadAdUris()
        val updated = if (adspaceUri != null && current.isNotEmpty() && adspaceUri !in current && current.size < MAX_AD_MEDIA_ITEMS) {
            current + adspaceUri
        } else current
        val editor = prefs.edit().putBoolean("adspace_house_ad_added_v1", true)
        if (updated != current) {
            editor.putString("ad_media_uris", org.json.JSONArray(updated).toString())
            updateScreensaverStatus()
        }
        editor.apply()
    }

    private fun clearAdMedia() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        loadAdUris().forEach { value ->
            runCatching { contentResolver.releasePersistableUriPermission(Uri.parse(value), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        prefs.edit()
            .putString("ad_media_uris", "[]")
            .putBoolean("business_ads_auto_seeded", true)
            .apply()
        updateScreensaverStatus()
        Toast.makeText(this, "Ad media cleared.", Toast.LENGTH_SHORT).show()
    }

    private fun resetIdleTimer() {
        idleHandler.removeCallbacks(idleScreensaver)
        if (!isTablet || passengerRoot == null || isFinishing || karaokeMode || welcomeRiderName.isNotBlank() || adsPausedForRide) return
        val minutes = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).getInt("screensaver_idle_minutes", 5).coerceIn(1, 60)
        idleHandler.postDelayed(idleScreensaver, minutes * 60_000L)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            resetIdleTimer()
            recordHolidayTap(event.x, event.y)
        }
        return super.dispatchTouchEvent(event)
    }

    private fun refreshHolidayEffect() {
        val today = java.time.LocalDate.now()
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val dismissedDate = prefs.getString("holiday_effect_dismissed_date", null)
        val effect = HolidayEffects.effectFor(today)?.takeUnless {
            HolidayEffects.isDismissedForDate(dismissedDate, today)
        }
        holidayEffectState.value = effect
        holidayGreetingState.value = effect?.let { HolidayEffects.greeting(it, today) }?.let(::tr)
        holidayHintState.value = when (effect) {
            HolidayEffect.CHRISTMAS -> tr("Tap anywhere for snow")
            HolidayEffect.NEW_YEAR, HolidayEffect.INDEPENDENCE_DAY -> tr("Tap anywhere for fireworks")
            HolidayEffect.VALENTINES_DAY -> tr("Tap anywhere for hearts")
            HolidayEffect.ST_PATRICKS_DAY -> tr("Tap anywhere for shamrocks")
            HolidayEffect.EARTH_DAY -> tr("Tap anywhere for leaves")
            HolidayEffect.HALLOWEEN -> tr("Tap anywhere for bats")
            HolidayEffect.THANKSGIVING -> tr("Tap anywhere for autumn leaves")
            null -> ""
        }
        val show = effect != null && isTablet && !phoneTabletPreviewMode
        holidayEffectView?.visibility = if (show) View.VISIBLE else View.GONE
        if (!show) holidayTapState.value = null
    }

    private fun dismissHolidayEffect() {
        if (!isTablet || phoneTabletPreviewMode || holidayEffectState.value == null) return
        val today = java.time.LocalDate.now()
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
            .putString("holiday_effect_dismissed_date", today.toString())
            .apply()
        holidayEffectState.value = null
        holidayGreetingState.value = null
        holidayHintState.value = ""
        holidayTapState.value = null
        holidayEffectView?.visibility = View.GONE
    }

    private fun recordHolidayTap(x: Float, y: Float) {
        if (!isTablet || phoneTabletPreviewMode || holidayEffectState.value == null) return
        val root = passengerRoot ?: return
        if (root.width <= 0 || root.height <= 0) return
        val now = SystemClock.elapsedRealtime()
        if (lastHolidayTapAtMs > 0L && now - lastHolidayTapAtMs < 180L) return
        lastHolidayTapAtMs = now
        holidayTapSequence += 1
        holidayTapState.value = HolidayTap(
            id = holidayTapSequence,
            xFraction = (x / root.width).coerceIn(0f, 1f),
            yFraction = (y / root.height).coerceIn(0f, 1f),
        )
    }

    override fun onResume() {
        super.onResume()
        resetIdleTimer()
        if (isTablet) {
            recoverPendingWebsiteReset()
            tabletBleClient?.reconnectNow()
            refreshNightDisplay(rebuild = true)
            nightDisplayHandler.removeCallbacks(nightDisplayTick)
            nightDisplayHandler.postDelayed(nightDisplayTick, NIGHT_DISPLAY_CHECK_MS)
            refreshTabletConnectionHealth()
            updateScreensaverStatus()
            updateScreensaverDiagnostics()
            sendTabletStatus()
        } else {
            val bridgeStatus = normalizeLegacyDeviceCopy(
                getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
                    .getString("pixel_bridge_status", "Bridge has not been started yet.").orEmpty(),
            )
            phoneConsoleState.value = phoneConsoleState.value.copy(bridgeStatus = bridgeStatus)
            updatePassengerNotificationStatus()
            val notificationAccessEnabled = isNotificationAccessEnabled()
            val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            phoneConsoleState.value = phoneConsoleState.value.copy(weatherStatus = phoneWeatherStatusText(prefs))
            val weatherDue = prefs.getString("weather_provider", "") != WeatherClient.PROVIDER_ID ||
                prefs.getString("weather_hourly", "").orEmpty().isBlank() ||
                WeatherClient.shouldAutoRefresh(
                    prefs.getLong("weather_updated_at", 0L),
                    prefs.getLong("weather_expires_at", 0L),
                )
            if (prefs.getBoolean("weather_auto_location", true) && weatherDue &&
                WeatherLocationResolver.hasLocationPermission(this)
            ) {
                refreshLocalWeather(requestLocationPermission = false)
            }
            val autoResetWasDisabledByRevocation = !notificationAccessEnabled &&
                prefs.getBoolean("auto_reset_enabled", false)
            if (autoResetWasDisabledByRevocation) {
                prefs.edit()
                    .putBoolean("auto_reset_enabled", false)
                    .putBoolean("auto_reset_pending", false)
                    .remove("auto_reset_pending_at_ms")
                    .putString(
                        "tablet_reset_status",
                        "Notification access was turned off. Automatic reset is off; use Next passenger to reset manually.",
                    )
                    .apply()
                pendingAutoResetEnable = false
                phoneConsoleState.value = phoneConsoleState.value.copy(
                    automaticResetEnabled = false,
                    resetStatus = "Notification access was turned off. Automatic reset is off; use Next passenger to reset manually.",
                )
            }
            updateNotificationAccessUi(notificationAccessEnabled)
            updateCurrentRiderNameUi()
            updateLiveUpdatesUi()
            updateCrashLogUi()
            updateTabletConnectionUi()
            updateTabletBatteryUi()
            updatePhoneMusicQrUi()
            updateAppUpdateUi()
            if (notificationAccessSettingsPending) {
                notificationAccessSettingsPending = false
                if (notificationAccessEnabled) {
                    phoneConsoleState.value = phoneConsoleState.value.copy(
                        accessStatus = "Access enabled. Refreshing BitChord status and artwork sync…",
                    )
                    startPixelBridgeFromSetup()
                } else {
                    phoneConsoleState.value = phoneConsoleState.value.copy(
                        accessStatus = "Access is still off. In Android's Notification access list, select Ride Companion and turn on its switch, then return here.",
                    )
                }
            }
            phoneConsoleState.value = phoneConsoleState.value.copy(
                automaticResetEnabled = prefs.getBoolean("auto_reset_enabled", false),
                resetStatus = if (autoResetWasDisabledByRevocation) {
                    "Notification access was turned off. Automatic reset is off; use Next passenger to reset manually."
                } else {
                    prefs.getString("tablet_reset_status", "Tap Next passenger after the rider exits to reset the tablet.").orEmpty()
                },
            )

            refreshReadinessUi()
            if (pendingAutoResetEnable) {
                if (!isNotificationAccessEnabled()) {
                    pendingAutoResetEnable = false
                    phoneConsoleState.value = phoneConsoleState.value.copy(
                        automaticResetEnabled = false,
                    )
                    setPhoneResetStatus("Notification access was not enabled. Ride-end notice reset remains off.")
                } else if (hasBluetoothPermissions(advertise = true)) {
                    pendingAutoResetEnable = false
                    setAutomaticRideEndReset(true)
                } else {
                    requestBluetoothPermissions(advertise = true)
                }
            }
        }
        if (developerPanelDialog?.isShowing == true) refreshUpdateSettingsUi()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!isTablet || phoneTabletPreviewMode || passengerRoot == null) return
        val imeWasVisible = ViewCompat.getRootWindowInsets(passengerRoot!!)
            ?.isVisible(WindowInsetsCompat.Type.ime()) == true
        mediaPopup?.dismiss()
        passengerRoot?.let(::disposePassengerCompositions)
        passengerRoot = buildPassengerScreen()
        setContentView(passengerRoot)
        applyTabletFullscreen()
        window.setSoftInputMode(
            android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
        )
        if (!imeWasVisible) passengerRoot?.clearFocus()
        applySavedBrightness()
        ViewCompat.requestApplyInsets(passengerRoot!!)
    }

    override fun onStart() {
        super.onStart()
        if (!updateStatusReceiverRegistered) {
            ContextCompat.registerReceiver(
                this,
                updateStatusReceiver,
                IntentFilter(ReleaseUpdater.ACTION_UPDATE_STATUS),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            updateStatusReceiverRegistered = true
        }
        if (!isTablet && !pixelResetReceiverRegistered) {
            ContextCompat.registerReceiver(
                this,
                pixelResetStatusReceiver,
                IntentFilter().apply {
                    addAction(BridgeProtocol.ACTION_RESET_STATUS)
                    addAction(PixelBridgeService.ACTION_BRIDGE_STATUS)
                    addAction(PixelBridgeService.ACTION_RIDER_NAME_UPDATED)
                    addAction(PixelBridgeService.ACTION_TABLET_CONNECTION)
                    addAction(PixelBridgeService.ACTION_TABLET_STATUS)
                    addAction(PixelBridgeService.ACTION_MANUAL_RESET_COMMITTED)
                    addAction(PixelBridgeService.ACTION_CRASH_LOG_UPDATED)
                    addAction(PixelBridgeService.ACTION_MUSIC_QR_UPDATED)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            pixelResetReceiverRegistered = true
        }
        if (isTablet && !tabletBatteryReceiverRegistered) {
            ContextCompat.registerReceiver(
                this,
                tabletBatteryReceiver,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_EXPORTED,
            )
            tabletBatteryReceiverRegistered = true
        }
    }

    override fun onPause() {
        idleHandler.removeCallbacks(idleScreensaver)
        nightDisplayHandler.removeCallbacks(nightDisplayTick)
        super.onPause()
    }

    override fun onStop() {
        if (pixelResetReceiverRegistered) {
            unregisterReceiver(pixelResetStatusReceiver)
            pixelResetReceiverRegistered = false
        }
        if (tabletBatteryReceiverRegistered) {
            unregisterReceiver(tabletBatteryReceiver)
            tabletBatteryReceiverRegistered = false
        }
        if (updateStatusReceiverRegistered) {
            unregisterReceiver(updateStatusReceiver)
            updateStatusReceiverRegistered = false
        }
        super.onStop()
    }

    @Deprecated("Deprecated in Android, but required for the system document picker result")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_PROFILE_PHOTO) {
            if (resultCode == RESULT_OK) data?.data?.let(::savePassengerProfilePhoto)
            return
        }
        if (requestCode == REQUEST_DRIVER_PHOTO) {
            if (resultCode == RESULT_OK) data?.data?.let(::saveDriverPhoto)
            return
        }
        if (requestCode != REQUEST_AD_MEDIA || resultCode != RESULT_OK || data == null) return
        val picked = linkedSetOf<Uri>()
        data.data?.let(picked::add)
        data.clipData?.let { clip -> for (index in 0 until clip.itemCount) picked.add(clip.getItemAt(index).uri) }
        if (picked.isEmpty()) return
        val supported = picked.filter { uri -> AdMediaTypes.isSupported(this, uri) }
        if (supported.isEmpty()) {
            Toast.makeText(this, "Choose image or video files.", Toast.LENGTH_LONG).show()
            return
        }
        val accepted = supported.filter { uri ->
            val persisted = runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                true
            }.getOrDefault(false)
            persisted || contentResolver.persistedUriPermissions.any { grant ->
                grant.uri == uri && grant.isReadPermission
            }
        }
        if (accepted.isEmpty()) {
            Toast.makeText(this, "Android couldn't keep access to those files. Choose them again from Files or Photos.", Toast.LENGTH_LONG).show()
            return
        }
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val oldUris = loadAdUris()
        val mergedUris = (oldUris + accepted.map(Uri::toString)).distinct()
        val retainedUris = mergedUris.take(MAX_AD_MEDIA_ITEMS)
        val retainedSet = retainedUris.toSet()
        oldUris.filterNot(retainedSet::contains).forEach { value -> runCatching {
            contentResolver.releasePersistableUriPermission(Uri.parse(value), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } }
        accepted.map(Uri::toString).filterNot(retainedSet::contains).forEach { value -> runCatching {
            contentResolver.releasePersistableUriPermission(Uri.parse(value), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } }
        prefs.edit().putString("ad_media_uris", org.json.JSONArray(retainedUris).toString()).apply()
        auditSelectedAdMedia(retainedUris)
        updateScreensaverStatus()
        resetIdleTimer()
        Toast.makeText(
            this,
            when {
                mergedUris.size > MAX_AD_MEDIA_ITEMS -> "Ad rotation holds up to $MAX_AD_MEDIA_ITEMS files. Extra selections were skipped."
                accepted.size < picked.size -> "${accepted.size} ad files saved. Unsupported files or files without lasting access were skipped."
                else -> "${retainedUris.size} ad files in rotation."
            },
            Toast.LENGTH_SHORT,
        ).show()
    }

    private fun buildComfortPanel(): View {
        val card = panel()
        card.addView(photoBanner(R.drawable.ride_comfort, "Make yourself comfortable", "Choose what works for you", 142,
            "Ride amenities in a clean car interior."))
        card.addView(text("Need something right now?", 19f, INK, bold = true).apply {
            setPadding(dp(1), dp(14), dp(1), dp(2))
        })
        card.addView(text("Tap a request to notify your driver.", 13f, MUTED).apply {
            setPadding(dp(1), 0, dp(1), dp(2))
        })
        addPreferenceGroup(card, "extras", "", listOf("Charger", "Luggage help", "Request a stop"), immediateRequest = true)
        val savedDriverReply = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            .getString(PREF_LAST_DRIVER_REPLY_TEXT, null)
            ?.takeIf(String::isNotBlank)
        requestStatusView = text(
            savedDriverReply?.let { "${tr("Your driver replied:")}\n$it" } ?: "Your driver's reply will show here.",
            14f,
            MUTED,
        ).apply {
            setPadding(dp(13), dp(11), dp(13), dp(11))
            background = roundedBackground(PAGE, 15, LINE)
            contentDescription = tr("Passenger request delivery status")
        }
        card.addView(requestStatusView)

        card.addView(text("Ride preferences", 19f, INK, bold = true).apply {
            setPadding(dp(1), dp(16), dp(1), dp(2))
        })
        card.addView(text("Choose what you prefer, then send the selections together.", 13f, MUTED).apply {
            setPadding(dp(1), 0, dp(1), dp(1))
        })
        addPreferenceGroup(card, "musicStyle", "Music style", listOf("Easy listening", "Upbeat", "Instrumental", "Podcast")) { value, changed ->
            val query = when (value) {
                "Easy listening" -> "easy listening music"
                "Upbeat" -> "upbeat popular music"
                "Instrumental" -> "instrumental music"
                else -> "podcast"
            }
            if (changed && playerConnected) sendMusicSearch(query)
        }
        addPreferenceGroup(card, "conversation", "Conversation", listOf("Happy to chat", "Quiet ride"))
        addPreferenceGroup(card, "temperature", "Cabin temperature", listOf("Cooler", "Just right", "Warmer"))

        preferenceSummaryView = text("No preferences selected yet.", 13f, MUTED).apply {
            setPadding(dp(13), dp(10), dp(13), dp(10))
            background = roundedBackground(PAGE, 14, LINE)
            contentDescription = tr("Selected ride preferences")
        }
        card.addView(preferenceSummaryView, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(12)
        })
        sendPreferencesButton = primaryButton("Send preferences to driver") {
            sendSelectedPreferences()
        }.apply {
            contentDescription = tr("Send your selected ride preferences to the driver")
        }
        card.addView(sendPreferencesButton, LinearLayout.LayoutParams(-1, dp(58)).apply { topMargin = dp(10) })
        comfortRequestButtons += sendPreferencesButton!!

        val finalRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        finalRow.addView(secondaryButton("Clear choices") { clearPassengerSelections() }.also {
            comfortRequestButtons += it
        }, LinearLayout.LayoutParams(-1, dp(48)))
        card.addView(finalRow)
        return card
    }

    private fun addPreferenceGroup(
        parent: LinearLayout,
        group: String,
        title: String,
        choices: List<String>,
        immediateRequest: Boolean = false,
        onChoice: ((String, Boolean) -> Unit)? = null,
    ) {
        val groupCard = column().apply {
            setPadding(dp(13), dp(11), dp(13), dp(13))
            background = roundedBackground(PAGE, 18, LINE)
        }
        if (title.isNotBlank()) {
            groupCard.addView(text(title, 16f, INK, bold = true))
            groupCard.addView(text("Choose one", 12f, MUTED).apply { setPadding(0, dp(1), 0, dp(5)) })
        }
        val grid = column()
        val choiceHeight = preferenceChoiceHeightDp()
        val buttons = choices.map { choice ->
            (if (immediateRequest) comfortRequestButton(choice) else choiceButton(choice)).apply {
                minHeight = dp(choiceHeight)
                setPadding(dp(7), dp(4), dp(7), dp(4))
                textSize = scaled(13f)
                gravity = Gravity.CENTER
                val accessibilityLabel = if (title.isBlank()) when (choice) {
                    "Charger" -> "Request a charger"
                    "Luggage help" -> "Ask for luggage help"
                    else -> "Request a stop"
                } else "$title: $choice"
                contentDescription = tr(accessibilityLabel)
                setOnClickListener {
                    if (pendingRequestId != null) return@setOnClickListener
                    if (immediateRequest) {
                        sendRiderRequest(choice, isPreferences = false)
                    } else {
                        val previous = selectedPreferences[group]
                        selectedPreferences[group] = choice
                        onChoice?.invoke(choice, previous != choice)
                    }
                    updatePreferenceButtons(group, choices)
                    updatePreferenceSummary()
                }
            }
        }
        val rowHeight = if (immediateRequest) quickRequestHeightDp() else choiceHeight
        choices.chunked(2).forEachIndexed { rowIndex, rowChoices ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            if (immediateRequest) quickRequestRows += row else preferenceChoiceRows += row
            rowChoices.forEachIndexed { index, choice ->
                val button = buttons[choices.indexOf(choice)]
                val span = if (rowChoices.size == 1) 2f else 1f
                row.addView(button, LinearLayout.LayoutParams(0, dp(rowHeight), span).apply {
                    if (index > 0) marginStart = dp(8)
                })
            }
            grid.addView(row, LinearLayout.LayoutParams(-1, dp(rowHeight)).apply { if (rowIndex > 0) topMargin = dp(8) })
        }
        preferenceChoiceButtons.addAll(buttons)
        groupCard.addView(grid)
        parent.addView(groupCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(11) })
        if (immediateRequest) comfortRequestButtons.addAll(buttons) else preferenceButtons[group] = buttons
        updatePreferenceButtons(group, choices)
    }

    private fun updatePreferenceButtons(group: String, choices: List<String>) {
        preferenceButtons[group]?.forEachIndexed { index, button ->
            button.isSelected = selectedPreferences[group] == choices[index]
        }
    }

    private fun comfortRequestButton(choice: String): Button {
        val (icon, accent) = when (choice) {
            "Charger" -> "🔌" to if (PassengerDisplaySettings.isNightMode(this)) 0xFF315E9C.toInt() else 0xFF397DD1.toInt()
            "Luggage help" -> "🧳" to if (PassengerDisplaySettings.isNightMode(this)) 0xFF73529E.toInt() else 0xFF8B60C8.toInt()
            else -> "📍" to if (PassengerDisplaySettings.isNightMode(this)) 0xFF8B572C.toInt() else 0xFFD37B36.toInt()
        }
        return Button(this).apply {
            text = "$icon\n${tr(choice)}\n${tr("Notify driver") }  ›"
            textSize = scaled(13f)
            tag = 13f
            setLineSpacing(dp(1).toFloat(), 1f)
            setAllCaps(false)
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            isSingleLine = false
            minWidth = 0
            setPadding(dp(8), dp(5), dp(8), dp(5))
            backgroundTintList = null
            background = android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x55FFFFFF),
                roundedBackground(accent, 17),
                roundedBackground(Color.WHITE, 17),
            )
            elevation = dp(2).toFloat()
            stateListAnimator = null
        }
    }

    private fun updatePreferenceSummary() {
        val labels = listOfNotNull(
            selectedPreferences["musicStyle"]?.let { tr("Music: $it") },
            selectedPreferences["conversation"]?.let { tr(if (it == "Quiet ride") "Quiet ride" else "Happy to chat") },
            selectedPreferences["temperature"]?.let { tr(when (it) {
                "Cooler" -> "Cooler cabin"
                "Warmer" -> "Warmer cabin"
                else -> "Cabin is comfortable"
            }) },
        )
        preferenceSummaryView?.text = if (labels.isEmpty()) tr("No preferences selected yet.")
        else "${tr("Selected preferences")}: ${labels.joinToString(" · ")}"
    }

    private fun sendSelectedPreferences() {
        val music = selectedPreferences["musicStyle"]?.let { "Music: $it" }
        val conversation = selectedPreferences["conversation"]?.let {
            if (it == "Quiet ride") "Quiet ride" else "Happy to chat"
        }
        val temperature = selectedPreferences["temperature"]?.let {
            when (it) {
                "Cooler" -> "Cooler cabin"
                "Warmer" -> "Warmer cabin"
                else -> "Cabin is comfortable"
            }
        }
        val preferences = listOfNotNull(music, conversation, temperature)
        if (preferences.isEmpty()) {
            setExpressiveComfortStatus("Choose at least one preference before sending.")
            return
        }
        sendRiderRequest("Ride preferences: ${preferences.joinToString("; ")}", isPreferences = true)
    }

    private fun setExpressiveComfortStatus(message: String, isError: Boolean = false) {
        expressiveComfortStatus = message
        expressiveComfortStatusError = isError
        requestStatusView?.text = tr(message)
        updateExpressiveScreens()
    }

    private fun setComfortControlsEnabled(enabled: Boolean) {
        comfortRequestButtons.forEach { it.isEnabled = enabled }
        preferenceButtons.values.flatten().forEach { it.isEnabled = enabled }
    }

    private fun renderPlayerState(raw: String) {
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            try {
            val data = try { JSONObject(raw) } catch (_: Exception) { return@runOnUiThread }
            if (isTablet) {
                AutoLog.log("got", AutoLog.payloadSummary(data))
                syncTabletAutoLog()
            }
            val bleGeneration = data.optLong("bleGeneration", -1L)
            if (bleGeneration >= 0L) {
                if (bleGeneration < lastBleConnectionGeneration) {
                    AutoLog.logThrottled(
                        "stale-generation",
                        "got",
                        "stale generation $bleGeneration (at $lastBleConnectionGeneration)",
                    )
                    return@runOnUiThread
                }
                if (bleGeneration > lastBleConnectionGeneration) {
                    val wasConnectedGeneration = lastBleConnectionGeneration >= 0L
                    AutoLog.log("got", "generation $bleGeneration (was $lastBleConnectionGeneration)")
                    lastBleConnectionGeneration = bleGeneration
                    playbackCursor.reset()
                    karaokeSnapshot = KaraokeSnapshot()
                    if (karaokeMode) {
                        // The active transport changed. The phone keeps a separate
                        // karaoke subscriber per link, so subscribe again on the new one.
                        karaokeSubscribed = false
                        val playerPayload = data.optString("kind") == "player"
                        val linkConnected = if (playerPayload) data.optBoolean("connected") else playerConnected
                        if (linkConnected) {
                            AutoLog.log("tablet", "link changed; resubscribing karaoke over the active link")
                            sendKaraokeSubscription(true)
                        }
                    }
                    if (wasConnectedGeneration && pendingMusicSelectionTitle != null) {
                        finishMusicSelection("The phone reconnected before confirming that song. Please try again.")
                    }
                }
            }
            when (data.optString("kind")) {
                "driverCommand" -> if (isTablet) handleDriverCommand(data)
                "transferRecoveryNeeded" -> {
                    val recoveryKind = data.optString("transferKind")
                    AutoLog.log("tablet", "recovery needed: $recoveryKind connected=$playerConnected karaoke=$karaokeMode subscribed=$karaokeSubscribed")
                    if (!playerConnected) return@runOnUiThread
                    val now = SystemClock.elapsedRealtime()
                    when (recoveryKind) {
                        "playerArtwork" -> if (now - lastArtworkRecoveryAtMs >= 5_000L) {
                            lastArtworkRecoveryAtMs = now
                            AutoLog.log("tablet", "send refreshPlayback")
                            tabletBleClient?.send(BridgeProtocol.command("refreshPlayback"))
                        } else AutoLog.logThrottled("playback-recovery-throttled", "tablet", "refreshPlayback throttled")
                        "karaoke" -> if (karaokeMode && karaokeSubscribed && now - lastKaraokeRecoveryAtMs >= 5_000L) {
                            lastKaraokeRecoveryAtMs = now
                            AutoLog.log("tablet", "send refreshKaraoke")
                            tabletBleClient?.send(BridgeProtocol.command("refreshKaraoke"))
                        } else AutoLog.logThrottled("karaoke-recovery-throttled", "tablet", "refreshKaraoke throttled")
                    }
                }
                "musicPicks" -> if (isTablet) renderMusicPicks(data)
                "localGuide" -> if (isTablet) renderLocalGuide(data)
                "driverReply" -> if (isTablet) {
                    val requestId = data.optString("requestId")
                    val message = data.optString("message")
                        .filter { !it.isISOControl() || it == '\n' }
                        .trim()
                        .take(MAX_DRIVER_REPLY_LENGTH)
                    val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
                    if (requestId.isNotBlank() && requestId == prefs.getString(PREF_LAST_RIDER_REQUEST_ID, null) && message.isNotBlank()) {
                        prefs.edit().putString(PREF_LAST_DRIVER_REPLY_TEXT, message).apply()
                        expressiveDriverReply = message
                        setExpressiveComfortStatus("Your driver replied:")
                    }
                }
                "error" -> {
                    val responseRequestId = data.optString("requestId")
                    if (responseRequestId.isNotBlank() && responseRequestId != catalogRequestId) return@runOnUiThread
                    val failedCatalogRequest = catalogLoading &&
                        (responseRequestId.isBlank() || responseRequestId == catalogRequestId)
                    val failedSearchRequest = failedCatalogRequest && catalogParent.startsWith("search:")
                    val message = data.optString("message", "BitChord could not complete that request.")
                    if (failedCatalogRequest) catalogRequestId = null
                    if (failedCatalogRequest || isBluetoothConnectionError(message)) setCatalogLoading(false)
                    val riderMessage = if (isBluetoothConnectionError(message)) {
                        "Music is unavailable right now. Please let your driver know."
                    } else passengerMusicError(message)
                    AutoLog.log("toast", "show: $riderMessage (from: $message)")
                    if (pendingMusicSelectionTitle != null && isBluetoothConnectionError(message)) {
                        finishMusicSelection(riderMessage)
                    }
                    if (isTablet && isBluetoothConnectionError(message)) {
                        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
                            .putString("tablet_pixel_last_error", message)
                            .apply()
                        refreshTabletConnectionHealth()
                    }
                    if (failedSearchRequest) {
                        expressiveMusicSearchError = riderMessage
                        expressiveMusicMessage = null
                    } else {
                        expressiveMusicMessage = riderMessage
                    }
                    catalogMessage?.text = tr(riderMessage)
                    updateExpressiveScreens()
                    Toast.makeText(this, tr(riderMessage), Toast.LENGTH_LONG).show()
                }
                "requestResult" -> {
                    if (data.optString("requestId") == pendingRequestId) {
                        requestTimeoutHandler.removeCallbacks(requestTimeout)
                        val delivered = data.optBoolean("delivered")
                        val resultKey = if (delivered && pendingRequestIsPreferences) "Driver notified of your preferences."
                        else if (delivered) "Driver notified of your request."
                        else "Driver could not be notified. Please ask directly."
                        setExpressiveComfortStatus(resultKey, isError = !delivered)
                        pendingRequestId = null
                        pendingRequestIsPreferences = false
                        setComfortControlsEnabled(true)
                        updateExpressiveScreens()
                    }
                }
                "queueResult" -> {
                    val requestId = data.optString("requestId")
                    val timeout = pendingQueueRequests.remove(requestId) ?: return@runOnUiThread
                    catalogTimeoutHandler.removeCallbacks(timeout)
                    val resultMessage = if (data.optBoolean("added")) {
                        "Song added to the queue."
                    } else {
                        "That song couldn't be added to the queue. Ask your driver if it keeps happening."
                    }
                    jamQueueCallbacks.remove(requestId)?.invoke(data.optBoolean("added"))
                    showQueueFeedback(resultMessage, notify = true)
                }
                "selectionResult" -> {
                    val requestId = data.optString("requestId")
                    val mediaId = data.optString("selectionMediaId")
                    if (data.optBoolean("succeeded") &&
                        requestId == pendingMusicSelectionRequestId &&
                        mediaId == pendingMusicSelectionMediaId
                    ) {
                        val snapshot = data.optJSONObject("playbackSnapshot")
                        if (snapshot != null) {
                            renderPlayerState(
                                JSONObject(snapshot.toString())
                                    .put("kind", "player")
                                    .toString(),
                            )
                        } else {
                            tabletBleClient?.send(BridgeProtocol.command("refreshPlayback"))
                        }
                    } else if (!data.optBoolean("succeeded") &&
                        requestId == pendingMusicSelectionRequestId &&
                        mediaId == pendingMusicSelectionMediaId
                    ) {
                        finishMusicSelection(data.optString("message").ifBlank {
                            "That song couldn't start. Try another selection or ask your driver."
                        })
                    } else if (data.optBoolean("succeeded")) {
                        // A retry may arrive after the matching player snapshot already
                        // completed and cleared its pending UI state. Acknowledge it without
                        // allowing an older selection snapshot to replace newer playback.
                        acknowledgeMusicSelection(requestId, mediaId)
                    }
                }
                "passengerInfo" -> {
                    val name = data.optString("driverName").ifBlank { "Your driver" }
                    val riderName = PassengerName.normalizeFirstName(data.optString("riderName")).orEmpty()
                    val riderNameRevision = data.optLong("riderNameRevision", -1L)
                    val welcomePrefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
                    AppVersionHandshake.storePeerVersion(
                        this,
                        data.optString(AppVersionHandshake.KEY_APP_VERSION_NAME),
                        data.optInt(AppVersionHandshake.KEY_APP_VERSION_CODE, 0),
                    )
                    val showWelcome = isTablet && !phoneTabletPreviewMode && PassengerWelcome.shouldShow(
                        riderName = riderName,
                        revision = riderNameRevision,
                        shownName = welcomePrefs.getString(PassengerWelcome.PREF_SHOWN_NAME, "").orEmpty(),
                        shownRevision = welcomePrefs.getLong(PassengerWelcome.PREF_SHOWN_REVISION, -1L),
                    )
                    val note = data.optString("driverNote").ifBlank { "Happy to help with bags or a local recommendation." }
                    driverProfileValues = DRIVER_PROFILE_KEYS.associateWith { key -> data.optString(key) }
                    val syncedSteadlaneJson = data.optString("steadlaneRide")
                    steadlaneRideState = SteadlaneRideSupport.decodeJson(syncedSteadlaneJson)
                    val weatherUpdatedAt = data.optLong("weatherUpdatedAt", 0L)
                    val weatherFresh = WeatherClient.isCurrentConditionsFresh(weatherUpdatedAt)
                    val weatherForecast = if (weatherFresh) data.optString("weatherForecast") else ""
                    val weatherHourly = if (weatherFresh) data.optString("weatherHourly") else ""
                    weatherAreaValue = if (weatherFresh) data.optString("weatherArea") else ""
                    weatherSummaryValue = if (weatherFresh) data.optString("weatherSummary") else ""
                    weatherTipValue = if (weatherFresh) data.optString("weatherTip") else ""
                    weatherForecastDays = WeatherClient.parseForecastDays(weatherForecast)
                    weatherForecastHours = WeatherClient.parseForecastHours(weatherHourly)
                    welcomePrefs.edit()
                        .putString("current_rider_name", riderName)
                        .putString(PassengerWelcome.PREF_SHOWN_NAME, riderName)
                        .putLong(PassengerWelcome.PREF_SHOWN_REVISION, riderNameRevision)
                        .putString("driver_display_name", name)
                        .putString("driver_note", note)
                        .putString("driver_favorite", data.optString("driverFavorite"))
                        .putString("weather_area", weatherAreaValue)
                        .putString("weather_summary", weatherSummaryValue)
                        .putString("weather_tip", weatherTipValue)
                        .putString("weather_forecast", weatherForecast)
                        .putString("weather_hourly", weatherHourly)
                        .putLong("weather_updated_at", if (weatherFresh) weatherUpdatedAt else 0L)
                        .putString(SteadlaneRideSupport.PREF_STEADLANE_RIDE, syncedSteadlaneJson)
                        .also { editor -> DRIVER_PROFILE_KEYS.forEach { key -> editor.putString(key, driverProfileValues[key].orEmpty()) } }
                        .apply()
                    if (showWelcome) {
                        showRiderWelcome(riderName, riderNameRevision)
                    } else if (riderName.isBlank()) {
                        dismissRiderWelcome()
                    }
                    if (weatherFresh) scheduleWeatherExpiry(weatherUpdatedAt) else weatherExpiryHandler.removeCallbacks(weatherExpiryCheck)
                    driverNameView?.text = name
                    driverProfileInitial?.text = name.trim().firstOrNull()?.uppercase() ?: "R"
                    driverNoteView?.text = note
                    rebuildDriverProfileAbout()
                    updateDriverProfileLayout()
                    weatherView?.text = weatherCardText()
                    weatherCardView?.visibility = if (weatherSummaryValue.isBlank()) View.GONE else View.VISIBLE
                    weatherTipView?.text = tr(weatherTipValue)
                    weatherTipView?.visibility = if (weatherTipValue.isBlank()) View.GONE else View.VISIBLE
                    updateExpressiveScreens()
                    if (riderNameRevision >= 0L) {
                        tabletBleClient?.send(
                            JSONObject()
                                .put("action", "riderNameAck")
                                .put("riderNameRevision", riderNameRevision)
                                .put("riderNamePresent", riderName.isNotBlank())
                                .put(AppVersionHandshake.KEY_APP_VERSION_NAME, BuildConfig.VERSION_NAME)
                                .put(AppVersionHandshake.KEY_APP_VERSION_CODE, BuildConfig.VERSION_CODE)
                                .toString()
                                .toByteArray(Charsets.UTF_8),
                        )
                    }
                    sendTabletStatus()
                    refreshTabletConnectionHealth()
                }
                "driverPhoto" -> if (isTablet) {
                    val photoData = data.optString("photoData")
                    if (photoData.length <= MAX_PROFILE_PHOTO_BASE64_CHARS) {
                        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
                            .putString(PREF_DRIVER_PROFILE_PHOTO_DATA, photoData)
                            .apply()
                        if (data.optBoolean("removed") || photoData.isNotBlank()) clearDriverPhoto()
                        loadDriverProfilePhoto()
                        loadExpressiveProfilePhoto()
                    }
                }
                "catalog" -> {
                    if (data.optString("requestId") != catalogRequestId) return@runOnUiThread
                    updateConnection(data.optBoolean("connected"))
                    renderCatalog(data)
                }
                "catalogArtwork" -> {
                    if (data.optString("parentId") != catalogParent) return@runOnUiThread
                    renderCatalogArtwork(data)
                }
                "playerArtwork" -> {
                    val artworkTrack = data.optLong("track", -1L)
                    val accepted = playerConnected && musicAvailable && playbackCursor.acceptsCover(artworkTrack)
                    AutoLog.log("art", "payload track=$artworkTrack accepted=$accepted")
                    if (accepted) updateTrackArtwork(data.optString("artwork"))
                }
                "karaoke" -> {
                    val snapshot = KaraokeLyrics.parseSegment(data, SystemClock.elapsedRealtime())
                    if (snapshot == null) {
                        AutoLog.logThrottled("karaoke-invalid", "karaoke", "window ignored: invalid payload")
                        return@runOnUiThread
                    }
                    if (!isTablet || !karaokeMode || !playbackCursor.acceptsCover(snapshot.track)) {
                        AutoLog.logThrottled(
                            "karaoke-window-ignored",
                            "karaoke",
                            "window ignored mode=$karaokeMode track=${snapshot.track} current=${playbackCursor.currentTrackId()}",
                        )
                        return@runOnUiThread
                    }
                    karaokeSnapshot = snapshot
                    AutoLog.log(
                        "karaoke",
                        "window applied track=${snapshot.track} available=${snapshot.available} line=${snapshot.activeLineIndex} lines=${snapshot.lines.size}",
                    )
                }
                "karaokeClock" -> {
                    val track = data.optLong("track", -1L)
                    if (!isTablet || !karaokeMode || !playbackCursor.acceptsCover(track)) {
                        AutoLog.logThrottled(
                            "karaoke-clock-ignored",
                            "karaoke",
                            "clock ignored mode=$karaokeMode track=$track current=${playbackCursor.currentTrackId()}",
                        )
                        return@runOnUiThread
                    }
                    karaokeSnapshot = karaokeSnapshot.copy(
                        track = track,
                        activeLineIndex = data.optInt("lineIndex", karaokeSnapshot.activeLineIndex),
                        positionMs = data.optLong("positionMs", karaokeSnapshot.positionMs).coerceAtLeast(0L),
                        sampledAtElapsedRealtimeMs = SystemClock.elapsedRealtime(),
                        isPlaying = data.optBoolean("isPlaying"),
                        playbackSpeed = data.optDouble("playbackSpeed", karaokeSnapshot.playbackSpeed.toDouble())
                            .toFloat().takeIf { it.isFinite() }?.coerceIn(0.1f, 8f) ?: 1f,
                        syncAdjustmentMs = data.optInt("syncAdjustmentMs", karaokeSnapshot.syncAdjustmentMs)
                            .coerceIn(-1_500, 1_500),
                    )
                }
                "player" -> {
                    val connected = data.optBoolean("connected")
                    val statusMessage = data.optString("message").takeIf(String::isNotBlank)
                    val versioned = data.has("revision") && data.has("track") && data.has("available")
                    val hasPlaybackSnapshot = connected && data.has("available") && !data.optBoolean("statusOnly")
                    val track = data.optLong("track", -1L)
                    val revision = data.optLong("revision", -1L)
                    val sameTrack = playbackCursor.acceptsCover(track)

                    // Validate a versioned playback snapshot before touching link status,
                    // persisted health, artwork, or the current passenger-visible state.
                    if (versioned && !playbackCursor.accept(track, revision)) {
                        AutoLog.logThrottled(
                            "player-snapshot-ignored",
                            "player",
                            "ignored stale snapshot track=$track rev=$revision currentTrack=${playbackCursor.currentTrackId()} currentRev=${playbackCursor.currentRevision()}",
                        )
                        return@runOnUiThread
                    }

                    if (isTablet) {
                        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
                        val editor = prefs.edit().putString(
                            "tablet_pixel_connection_status",
                            statusMessage?.let(::normalizeLegacyDeviceCopy)
                                ?: if (connected) "Phone connected." else "Phone not connected.",
                        )
                        if (connected) {
                            editor.putLong("tablet_pixel_last_connected_at_ms", System.currentTimeMillis())
                            editor.remove("tablet_pixel_last_error")
                        }
                        editor.apply()
                    }
                    val wasConnected = playerConnected
                    AutoLog.log("player", "connected=$connected was=$wasConnected snapshot=$hasPlaybackSnapshot versioned=$versioned track=$track rev=$revision sameTrack=$sameTrack")
                    updateConnection(connected)
                    if (isTablet && connected && !wasConnected) {
                        syncTabletCrashLog()
                        syncTabletAutoLog(force = true)
                        publishMusicQrToPhone()
                    }
                    statusMessage?.let { connectionLabel?.text = normalizeLegacyDeviceCopy(it).uppercase() }
                    if (!connected) return@runOnUiThread
                    // Pairing/reconnect messages describe the link, not a new song.
                    if (!hasPlaybackSnapshot) return@runOnUiThread
                    if (!versioned) playbackCursor.reset()
                    if (!sameTrack || !versioned) {
                        karaokeSnapshot = KaraokeSnapshot(
                            track = track,
                            status = if (playerConnected) "" else "disconnected",
                        )
                    }
                    if (karaokeMode && playerConnected && !karaokeSubscribed) {
                        AutoLog.log("tablet", "karaoke mode is on but not subscribed; subscribing")
                        sendKaraokeSubscription(true)
                    }
                    musicAvailable = data.optBoolean("available")
                    transportButtons.forEach { it.isEnabled = musicAvailable }
                    connectionLabel?.text = tr(if (musicAvailable) "BITCHORD READY" else "BITCHORD NOT ACTIVE · OPEN ON PHONE")
                    if (!musicAvailable) {
                        currentTrackTitle = "Music is getting ready"
                        currentTrackArtist = "Your driver may need to start playback."
                        currentTrackPlaying = false
                        currentTrackPlaybackError = false
                    } else {
                        val title = data.optString("title").ifBlank { "BitChord is ready" }
                        val artist = data.optString("artist").ifBlank { "Choose a style below" }
                        currentTrackTitle = title
                        currentTrackArtist = artist
                        currentTrackPlaying = data.optBoolean("isPlaying")
                        currentTrackPlaybackError = data.optBoolean("playbackError")
                        if (!versioned || !sameTrack) updateTrackArtwork(data.optString("artwork"))
                    }
                    if (!musicAvailable) updateTrackArtwork("")
                    val selectionRequestId = data.optString("selectionRequestId")
                    val selectionMediaId = data.optString("selectionMediaId")
                    pendingMusicSelectionTitle?.let { selectedTitle ->
                        if (pendingPlaybackSelection.confirms(selectionRequestId, selectionMediaId, revision) &&
                            (currentTrackPlaying || currentTrackPlaybackError)
                        ) {
                            if (currentTrackPlaying && !currentTrackPlaybackError) {
                                acknowledgeMusicSelection(selectionRequestId, selectionMediaId)
                            }
                            finishMusicSelection(if (currentTrackPlaybackError) {
                                "This song couldn't play. Try another selection."
                            } else "${tr("Selected")} $selectedTitle")
                        }
                    }
                    renderPlaybackUi()
                }
            }
            } catch (error: Exception) {
                Log.e(TAG, "Couldn't handle a tablet bridge payload", error)
                AutoLog.log("error", "payload failed: ${error.javaClass.simpleName}: ${error.message}")
                if (isTablet) CrashLog.record(this, "Couldn't handle a tablet bridge payload", error)
            }
        }
    }

    private fun sendRiderRequest(message: String, isPreferences: Boolean) {
        if (pendingRequestId != null) return
        // An earlier reply must not look like consent to a different request.
        expressiveDriverReply = ""
        clearPassengerReply(clearRequestId = true)
        if (!playerConnected) {
            requestTimeoutHandler.removeCallbacks(requestTimeout)
            pendingRequestId = null
            setExpressiveComfortStatus("Driver could not be reached. Please ask directly.", isError = true)
            return
        }
        val requestId = "${System.currentTimeMillis()}-${(1000..9999).random()}"
        pendingRequestId = requestId
        pendingRequestIsPreferences = isPreferences
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
            .putString(PREF_LAST_RIDER_REQUEST_ID, requestId)
            .remove(PREF_LAST_DRIVER_REPLY_TEXT)
            .apply()
        setComfortControlsEnabled(false)
        setExpressiveComfortStatus("Sending request to the driver…")
        requestTimeoutHandler.removeCallbacks(requestTimeout)
        requestTimeoutHandler.postDelayed(requestTimeout, REQUEST_ACK_TIMEOUT_MS)
        if (tabletBleClient?.send(BridgeProtocol.riderRequest(requestId, message.take(90))) != true) {
            requestTimeoutHandler.removeCallbacks(requestTimeout)
            pendingRequestId = null
            pendingRequestIsPreferences = false
            clearPassengerReply(clearRequestId = true)
            setComfortControlsEnabled(true)
            setExpressiveComfortStatus("Driver could not be reached. Please ask directly.", isError = true)
        }
    }

    private fun updateConnection(connected: Boolean) {
        if (connected != playerConnected) {
            AutoLog.log("tablet", "updateConnection $connected (was $playerConnected)")
        }
        playerConnected = connected
        connectionLabel?.text = tr(
            if (!connected) "PHONE NOT CONNECTED"
            else if (musicAvailable) "BITCHORD READY"
            else "PHONE CONNECTED",
        )
        pairButton?.text = tr(if (connected) "Connected ✓" else "Connect phone")
        pairButton?.isSelected = connected
        if (!connected) {
            musicAvailable = false
            karaokeSubscribed = false
            karaokeSnapshot = KaraokeSnapshot(status = "disconnected")
        }
        transportButtons.forEach { it.isEnabled = connected && musicAvailable }
        if (!connected) {
            if (pendingMusicSelectionTitle != null) {
                finishMusicSelection("Music is unavailable right now. Please let your driver know.")
            }
            catalogRequestId = null
            setCatalogLoading(false)
            if (pendingRequestId != null) {
                requestTimeoutHandler.removeCallbacks(requestTimeout)
                pendingRequestId = null
                pendingRequestIsPreferences = false
                setExpressiveComfortStatus("Driver could not be reached. Please ask directly.", isError = true)
            }
            setComfortControlsEnabled(true)
            currentTrackTitle = "Music is reconnecting"
            currentTrackArtist = "Music still plays through the car audio."
            currentTrackPlaying = false
            currentTrackPlaybackError = false
            updateTrackArtwork("")
        }
        renderPlaybackUi()
        refreshTabletConnectionHealth()
    }

    private fun renderPlaybackUi() {
        val title = tr(currentTrackTitle)
        val artist = tr(currentTrackArtist)
        val statusText = tr(when {
            pendingMusicSelectionTitle != null -> "${tr("Starting")} ${pendingMusicSelectionTitle}…"
            !playerConnected -> "Please ask your driver if it stays unavailable."
            !musicAvailable -> "Music controls are temporarily unavailable"
            currentTrackPlaybackError -> "This song couldn't play. Try another selection."
            currentTrackPlaying -> "Playing through Android Auto"
            else -> "Playback paused"
        })
        val playIcon = if (currentTrackPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow
        val controlsEnabled = playerConnected && musicAvailable
        // Rebuilding every Compose screen on each identical playback snapshot caused
        // the tablet cover and karaoke display to refresh continuously during playback.
        val uiKey = listOf(
            title,
            artist,
            statusText,
            playIcon.toString(),
            controlsEnabled.toString(),
            playerConnected.toString(),
            musicAvailable.toString(),
            currentTrackPlaybackError.toString(),
            pendingMusicSelectionTitle.orEmpty(),
            currentLanguageCode(),
            connectionLabel?.let { System.identityHashCode(it).toString() }.orEmpty(),
            dockPlayButton?.let { System.identityHashCode(it).toString() }.orEmpty(),
        ).joinToString("\u001f")
        if (uiKey == lastPlaybackUiKey) return
        lastPlaybackUiKey = uiKey
        dockTrackTitle?.text = title
        dockTrackArtist?.text = artist
        mediaPopupTitle?.text = title
        mediaPopupArtist?.text = artist
        trackTitle?.text = title
        trackArtist?.text = artist
        transportStatus?.text = statusText
        mediaPopupIssue?.visibility = if (playerConnected && musicAvailable && currentTrackPlaybackError) View.VISIBLE else View.GONE
        dockPlayButton?.setImageResource(playIcon)
        dockPlayButton?.contentDescription = tr(if (currentTrackPlaying) "Pause music" else "Play music")
        mediaPopupPlayButton?.setImageResource(playIcon)
        mediaPopupPlayButton?.contentDescription = tr(if (currentTrackPlaying) "Pause music" else "Play music")
        playButton?.setImageResource(playIcon)
        playButton?.contentDescription = tr(if (currentTrackPlaying) "Pause music" else "Play music")
        playControlLabel?.text = tr(if (currentTrackPlaying) "Pause" else "Play")
        transportButtons.forEach {
            it.isEnabled = controlsEnabled
            it.alpha = if (controlsEnabled) 1f else 0.4f
        }
        listOfNotNull(mediaPopupPreviousButton, mediaPopupPlayButton, mediaPopupNextButton).forEach {
            it.isEnabled = controlsEnabled
            it.alpha = if (controlsEnabled) 1f else 0.4f
        }
        updateExpressiveScreens()
    }

    private fun refreshTabletConnectionHealth() {
        if (!isTablet) return
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val permissionStatus = if (hasBluetoothPermissions(advertise = false)) {
            "Bluetooth permissions: allowed"
        } else {
            "Bluetooth permission needed. Tap Retry phone connection to allow it."
        }
        val currentStatus = when {
            playerConnected -> "Phone connected now."
            else -> normalizeLegacyDeviceCopy(prefs.getString("tablet_pixel_connection_status", "Phone not connected yet.").orEmpty())
        }
        val lastConnectedMs = prefs.getLong("tablet_pixel_last_connected_at_ms", 0L)
        val lastConnected = if (lastConnectedMs > 0L) {
            "Last connected: ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(lastConnectedMs))}"
        } else {
            "Last connected: not yet"
        }
        val lastError = prefs.getString("tablet_pixel_last_error", null)
            ?.takeIf(String::isNotBlank)
            ?.let { "Last issue: ${normalizeLegacyDeviceCopy(it)}" }
        val peer = AppVersionHandshake.readPeerVersion(this)
        val versionLine = AppVersionHandshake.relation(
            localIsPhone = false,
            localName = BuildConfig.VERSION_NAME,
            localCode = BuildConfig.VERSION_CODE,
            remoteName = peer?.name.orEmpty(),
            remoteCode = peer?.code ?: 0,
        ).let { relation ->
            if (relation == AppVersionRelation.MATCH || relation == AppVersionRelation.UNKNOWN) null
            else AppVersionHandshake.mismatchMessage(
                localIsPhone = false,
                localName = BuildConfig.VERSION_NAME,
                localCode = BuildConfig.VERSION_CODE,
                remoteName = peer?.name.orEmpty(),
                remoteCode = peer?.code ?: 0,
            )
        }
        connectionHealthStatus?.text = listOfNotNull(permissionStatus, currentStatus, versionLine, lastConnected, lastError)
            .joinToString("\n")
    }

    private fun isBluetoothConnectionError(message: String): Boolean {
        val normalized = message.lowercase()
        return listOf(
            "bluetooth", "nearby devices", "phone not found", "connect the phone", "phone disconnected", "pairing code",
            // Older tablet builds may still report the former device label during an upgrade.
            "pixel not found", "connect the pixel", "pixel disconnected",
        )
            .any(normalized::contains)
    }

    private fun normalizeLegacyDeviceCopy(message: String): String = legacyPixelWord.replace(message) { match ->
        val prefix = message.substring(0, match.range.first).trimEnd()
        when {
            match.value == "PIXEL" -> "PHONE"
            prefix.isEmpty() || prefix.lastOrNull()?.let { it in ".!?" } == true -> "Phone"
            else -> "phone"
        }
    }

    private fun passengerMusicError(message: String): String {
        val normalized = message.lowercase()
        return when {
            normalized.contains("no readable results") -> "No matches. Try another spelling or browse the library."
            normalized.contains("unlock the phone") || normalized.contains("unlock the pixel") -> "Music search needs your driver's attention. Please ask them for help."
            normalized.contains("on the phone") || normalized.contains("on the pixel") ||
                normalized.contains("search isn't available") || normalized.contains("couldn't open bitchord") ->
                "Music search is temporarily unavailable. Try again or ask your driver for help."
            else -> message
        }
    }

    private fun retryPixelConnection() {
        if (!hasBluetoothPermissions(advertise = false)) {
            requestBluetoothPermissions(advertise = false)
            return
        }
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        if (prefs.getString("tablet_pairing_pin", null).isNullOrBlank()) {
            pairPixel()
            return
        }
        connectionHealthStatus?.text = "Bluetooth permissions: allowed\nLooking for your phone…"
        tabletBleClient?.connectSaved(forceReconnect = true)
    }

    private fun setCatalogFilter(filter: String) {
        catalogFilter = filter
        remoteMusicResultOffset = 0
        updateCatalogFilterStyles()
        renderCatalogItems()
        updateExpressiveScreens()
    }

    private fun updateCatalogFilterStyles() {
        catalogFilterButtons.forEach { (filter, button) ->
            button.isSelected = filter == catalogFilter
            val count = filteredCatalogItems(filter).size
            button.text = if (catalogItems.isEmpty()) tr(filter) else "${tr(filter)} ($count)"
        }
    }

    private fun filteredCatalogItems(filter: String = catalogFilter): List<JSONObject> = when (filter) {
        "Songs" -> catalogItems.filter { item ->
            val type = item.optString("type").lowercase()
            type == "song" || type == "track" || (type.isBlank() && !item.optBoolean("browsable"))
        }
        "Artists" -> catalogItems.filter { it.optString("type").contains("artist", ignoreCase = true) }
        "Albums" -> catalogItems.filter { it.optString("type").contains("album", ignoreCase = true) }
        "Playlists" -> catalogItems.filter { it.optString("type").contains("playlist", ignoreCase = true) }
        else -> catalogItems
    }

    private fun recentMusicSearches(): List<String> {
        val raw = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            .getString(RECENT_SEARCHES_KEY, "[]") ?: "[]"
        return runCatching {
            val array = org.json.JSONArray(raw)
            List(array.length()) { array.optString(it).trim() }.filter(String::isNotBlank).distinctBy { it.lowercase() }
        }.getOrDefault(emptyList())
    }

    private fun refreshRecentSearches() {
        val panel = recentSearchPanel ?: return
        panel.removeAllViews()
        val searches = recentMusicSearches()
        val queryIsBlank = searchField?.text?.toString().isNullOrBlank()
        if (searches.isEmpty() || !queryIsBlank) {
            panel.visibility = View.GONE
            return
        }
        panel.visibility = View.VISIBLE
        panel.addView(text("Recent searches", 13f, MUTED, bold = true).apply {
            setPadding(dp(2), 0, 0, dp(5))
        })
        val scroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        searches.forEachIndexed { index, query ->
            val chip = secondaryButton(query) {
                searchField?.setText(query)
                searchMusic(query)
            }.apply {
                textSize = scaled(13f)
                tag = 13f
                maxLines = 1
            }
            row.addView(chip, LinearLayout.LayoutParams(-2, dp(42)).apply {
                if (index > 0) marginStart = dp(7)
            })
        }
        scroll.addView(row)
        panel.addView(scroll, LinearLayout.LayoutParams(-1, dp(44)))
    }

    private fun saveRecentSearch(query: String) {
        val updated = (listOf(query.trim()) + recentMusicSearches())
            .filter(String::isNotBlank)
            .distinctBy { it.lowercase() }
            .take(8)
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
            .putString(RECENT_SEARCHES_KEY, org.json.JSONArray(updated).toString())
            .apply()
        refreshRecentSearches()
    }

    private fun renderCatalog(data: JSONObject) {
        val responseParent = data.optString("parentId", "__root__")
        val responseOffset = data.optInt("offset", 0)
        val append = responseOffset > 0 && responseParent == catalogParent
        val previousItemCount = catalogItems.size
        catalogParent = responseParent
        if (responseParent.startsWith("search:")) {
            expressiveMusicSearchError = null
            expressiveMusicMessage = null
        }
        catalogOffset = data.optInt("offset", 0)
        catalogPageSize = data.optInt("pageSize", 4).coerceAtLeast(1)
        catalogBackButton?.isEnabled = catalogStack.isNotEmpty()
        val responseItems = data.optJSONArray("items")
        val pageItems = if (responseItems == null) emptyList() else {
            List(responseItems.length()) { index -> responseItems.optJSONObject(index) }
                .filterNotNull()
        }
        Log.i(
            "RideCompanionMusic",
            "BitChord catalog artwork received: ${pageItems.count { it.optString("artwork").isNotBlank() }}/${pageItems.size} items",
        )
        val merged = linkedMapOf<String, JSONObject>()
        if (append) catalogItems.forEach { merged[catalogItemKey(it)] = it }
        pageItems.forEach { merged[catalogItemKey(it)] = it }
        catalogItems = merged.values.toList()
        scheduleExpressiveCatalogArtwork(catalogItems.take(MAX_EXPRESSIVE_ARTWORK_ITEMS))
        catalogHasMore = data.optBoolean("hasMore")
        setCatalogLoading(false)
        if (!catalogParent.startsWith("search:")) catalogFilter = "All"
        val filterScroll = catalogFilterBar?.tag as? View
        filterScroll?.visibility = if (catalogParent.startsWith("search:") && catalogItems.isNotEmpty()) View.VISIBLE else View.GONE
        updateCatalogFilterStyles()
        renderCatalogItems()
        catalogMoreButton?.visibility = if (catalogHasMore) View.VISIBLE else View.GONE

        val shouldLoadMoreSearchResults = catalogParent.startsWith("search:") &&
            catalogHasMore &&
            catalogItems.size < INITIAL_SEARCH_RESULT_COUNT &&
            catalogItems.size > previousItemCount
        if (shouldLoadMoreSearchResults) {
            sendMusicSearch(catalogParent.removePrefix("search:"), catalogOffset + catalogPageSize)
        }
        updateExpressiveScreens()
    }

    private fun finishMusicSelection(message: String) {
        catalogTimeoutHandler.removeCallbacks(musicSelectionTimeout)
        pendingMusicSelectionRequestId?.let(pendingPlaybackSelection::clear)
        pendingMusicSelectionTitle = null
        pendingMusicSelectionRequestId = null
        pendingMusicSelectionMediaId = null
        musicSelectionMessage = tr(message)
        catalogMessage?.text = musicSelectionMessage
        renderPlaybackUi()
    }

    private fun acknowledgeMusicSelection(requestId: String, mediaId: String) {
        if (requestId.isBlank() || mediaId.isBlank()) return
        tabletBleClient?.send(
            BridgeProtocol.command("selectionAck", mediaId, requestId = requestId),
        )
    }

    private fun clearMusicSelectionFeedback() {
        catalogTimeoutHandler.removeCallbacks(musicSelectionTimeout)
        pendingMusicSelectionRequestId?.let(pendingPlaybackSelection::clear)
        pendingMusicSelectionTitle = null
        pendingMusicSelectionRequestId = null
        pendingMusicSelectionMediaId = null
        musicSelectionMessage = null
    }

    private fun showMusicSelectionDialog(mediaId: String, title: String) {
        if (pendingMusicSelectionTitle != null) {
            Toast.makeText(this, tr("Your song request is still starting."), Toast.LENGTH_SHORT).show()
            return
        }
        val generation = passengerGeneration
        passengerDialogBuilder()
            .setTitle(title)
            .setItems(arrayOf(tr("Play song now"), tr("Add to queue"))) { _, choice ->
                if (generation != passengerGeneration) return@setItems
                when (choice) {
                    0 -> playMusicItem(mediaId, title)
                    1 -> queueMusicItem(mediaId)
                }
            }
            .setNegativeButton(tr("Cancel"), null)
            .show()
    }

    private fun playMusicItem(mediaId: String, title: String): Boolean {
        if (!playerConnected) {
            finishMusicSelection("Connect the phone to start this song.")
            return false
        }
        val client = tabletBleClient
        if (client == null) {
            finishMusicSelection("The phone connection isn't ready. Try the song again in a moment.")
            return false
        }
        val requestId = UUID.randomUUID().toString()
        if (!pendingPlaybackSelection.begin(requestId, mediaId, playbackCursor.currentRevision())) return false
        pendingMusicSelectionTitle = title
        pendingMusicSelectionRequestId = requestId
        pendingMusicSelectionMediaId = mediaId
        musicSelectionMessage = "${tr("Starting")} $title…"
        catalogTimeoutHandler.removeCallbacks(musicSelectionTimeout)
        catalogTimeoutHandler.postDelayed(musicSelectionTimeout, 30_000)
        if (!client.send(BridgeProtocol.command("playItem", mediaId, requestId = requestId))) {
            finishMusicSelection("The phone couldn't receive the song request. Reconnect and try again.")
            return false
        }
        updateExpressiveScreens()
        return true
    }

    private fun queueMusicItem(mediaId: String, jamCompletion: ((Boolean?) -> Unit)? = null): Boolean {
        if (!playerConnected) {
            Toast.makeText(this, tr("Music is unavailable right now."), Toast.LENGTH_SHORT).show()
            return false
        }
        val client = tabletBleClient
        if (client == null) {
            showQueueFeedback("The phone connection isn't ready. Try again in a moment.", notify = true)
            return false
        }
        if (pendingQueueRequests.size >= MAX_PENDING_QUEUE_REQUESTS) {
            Toast.makeText(this, tr("Please wait for a queue confirmation before adding another song."), Toast.LENGTH_SHORT).show()
            return false
        }
        val requestId = UUID.randomUUID().toString()
        val timeout = Runnable {
            if (pendingQueueRequests.remove(requestId) != null) {
                jamQueueCallbacks.remove(requestId)?.invoke(null)
                showQueueFeedback("No confirmation from BitChord. Ask your driver if the song was added.", notify = true)
            }
        }
        pendingQueueRequests[requestId] = timeout
        if (jamCompletion != null) jamQueueCallbacks[requestId] = jamCompletion
        catalogTimeoutHandler.postDelayed(timeout, QUEUE_REQUEST_TIMEOUT_MS)
        if (!client.send(BridgeProtocol.command("queueItem", mediaId, requestId = requestId))) {
            catalogTimeoutHandler.removeCallbacks(timeout)
            pendingQueueRequests.remove(requestId)
            jamQueueCallbacks.remove(requestId)
            showQueueFeedback("The phone couldn't receive the queue request. Reconnect and try again.", notify = true)
            return false
        }
        showQueueFeedback("Adding to queue…")
        return true
    }

    private fun showQueueFeedback(message: String, notify: Boolean = false) {
        expressiveMusicMessage = null
        queueFeedbackMessage = message
        catalogTimeoutHandler.removeCallbacks(queueFeedbackTimeout)
        catalogTimeoutHandler.postDelayed(queueFeedbackTimeout, QUEUE_FEEDBACK_DURATION_MS)
        catalogMessage?.text = tr(message)
        updateExpressiveScreens()
        if (notify) Toast.makeText(this, tr(message), Toast.LENGTH_LONG).show()
    }

    private fun clearQueueRequests() {
        pendingQueueRequests.values.forEach(catalogTimeoutHandler::removeCallbacks)
        pendingQueueRequests.clear()
        jamQueueCallbacks.clear()
        catalogTimeoutHandler.removeCallbacks(queueFeedbackTimeout)
        queueFeedbackMessage = null
    }

    private fun catalogItemKey(item: JSONObject): String = item.optString("id").ifBlank {
        listOf(item.optString("title"), item.optString("subtitle"), item.optString("type")).joinToString("\u001f")
    }

    private fun renderCatalogArtwork(data: JSONObject) {
        val responseItems = data.optJSONArray("items") ?: return
        Log.i("RideCompanionMusic", "BitChord artwork update received: ${responseItems.length()} items")
        val artworkById = buildMap {
            for (index in 0 until responseItems.length()) {
                val item = responseItems.optJSONObject(index) ?: continue
                val id = item.optString("id")
                val artwork = item.optString("artwork")
                if (id.isNotBlank() && artwork.isNotBlank()) put(id, artwork)
            }
        }
        if (artworkById.isEmpty()) return
        var updated = false
        catalogItems.forEach { item ->
            val artwork = artworkById[catalogItemKey(item)] ?: return@forEach
            if (item.optString("artwork") != artwork) {
                item.put("artwork", artwork)
                updated = true
            }
        }
        if (!updated) return
        scheduleExpressiveCatalogArtwork(catalogItems.take(MAX_EXPRESSIVE_ARTWORK_ITEMS))
        renderCatalogItems()
        updateExpressiveScreens()
    }

    private fun setCatalogLoading(loading: Boolean) {
        catalogLoading = loading
        catalogTimeoutHandler.removeCallbacks(catalogTimeout)
        catalogProgress?.visibility = if (loading) View.VISIBLE else View.GONE
        catalogMoreButton?.isEnabled = !loading
        catalogMoreButton?.text = tr(if (loading) "Loading more music…" else "Show more results")
        catalogMoreButton?.visibility = if (catalogHasMore) View.VISIBLE else View.GONE
        if (loading) catalogTimeoutHandler.postDelayed(catalogTimeout, 45_000)
        updateExpressiveScreens()
    }

    private fun renderCatalogItems() {
        catalogArtworkGeneration += 1
        val artworkGeneration = catalogArtworkGeneration
        val results = catalogResults ?: run {
            updateExpressiveScreens()
            return
        }
        results.removeAllViews()
        val shownItems = filteredCatalogItems()
        val searching = catalogParent.startsWith("search:")
        catalogMessage?.text = musicSelectionMessage ?: queueFeedbackMessage?.let(::tr) ?: when {
            catalogItems.isEmpty() -> tr(if (searching) "No matches. Try another spelling or browse the library." else "This section is empty. Try another category.")
            shownItems.isEmpty() -> tr("No results in this category. Choose All or show more results.")
            searching -> "${shownItems.size} ${tr("results · tap a song to play now or add to queue; tap a collection to explore.")}"
            else -> tr("Choose an artist, album, playlist, or song.")
        }
        val searchSections = if (searching && catalogFilter == "All") {
            val grouped = shownItems.groupBy(::catalogSection)
            listOf("Songs", "Albums", "Artists", "Playlists", "Collection")
                .mapNotNull { section -> grouped[section]?.let { section to it } }
        } else {
            listOf("" to shownItems)
        }
        var rowIndex = 0
        searchSections.forEach { (section, sectionItems) ->
            if (section.isNotBlank()) {
                val sectionHeader = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(text(section, 16f, INK, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
                    addView(text(sectionItems.size.toString(), 12f, MUTED))
                }
                results.addView(sectionHeader, LinearLayout.LayoutParams(-1, dp(32)).apply {
                    topMargin = if (rowIndex == 0) dp(5) else dp(16)
                })
            }
            sectionItems.forEach { item ->
                val id = item.optString("id")
                val title = item.optString("title").ifBlank { "Untitled" }
                val mediaType = item.optString("type").ifBlank { if (item.optBoolean("browsable")) "Collection" else "Song" }
                val subtitle = item.optString("subtitle").ifBlank { tr(mediaType) }
                val browsable = item.optBoolean("browsable")
                val playable = item.optBoolean("playable")
                val playSelection = playable && (!browsable || mediaType.equals("Song", true) || mediaType.equals("Track", true))
                val actionable = id.isNotBlank() && (browsable || playable)
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(13), dp(10), dp(13), dp(10))
                    background = RideButtonStyle.surface(this@MainActivity, Color.WHITE, CATALOG_BORDER, 17)
                    elevation = dp(2).toFloat()
                    stateListAnimator = null
                    contentDescription = tr("$title, $subtitle, $mediaType")
                    isFocusable = true
                    isClickable = actionable
                    isEnabled = actionable
                    alpha = if (actionable) 1f else 0.55f
                    setOnClickListener {
                        if (!actionable) return@setOnClickListener
                        if (!playerConnected) {
                            Toast.makeText(this@MainActivity, tr("Music is unavailable right now."), Toast.LENGTH_SHORT).show()
                            return@setOnClickListener
                        }
                        if (playSelection) {
                            showMusicSelectionDialog(id, title)
                        } else if (browsable) {
                            clearMusicSelectionFeedback()
                            catalogStack.add(catalogParent)
                            catalogBackButton?.isEnabled = true
                            sendBrowse(id, 0)
                        }
                    }
                }
                val encodedArtwork = item.optString("artwork")
                if (encodedArtwork.isNotBlank()) {
                    val cover = ImageView(this).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        background = roundedBackground(Color.WHITE, 15, CATALOG_BORDER)
                        clipToOutline = true
                        contentDescription = tr("$mediaType cover: $title")
                    }
                    row.addView(cover, LinearLayout.LayoutParams(dp(76), dp(76)))
                    try {
                        catalogArtworkExecutor.execute {
                            if (artworkGeneration != catalogArtworkGeneration) return@execute
                            val bitmap = decodeCatalogArtwork(encodedArtwork) ?: return@execute
                            runOnUiThread {
                                if (!isFinishing && !isDestroyed && artworkGeneration == catalogArtworkGeneration && cover.parent === row) {
                                    cover.setImageBitmap(bitmap)
                                } else bitmap.recycle()
                            }
                        }
                    } catch (_: java.util.concurrent.RejectedExecutionException) {
                        // A departing Activity no longer owns this result cover.
                    }
                } else {
                    val symbol = text(if (browsable && !playSelection) "▤" else "♫", 20f, GREEN, bold = true).apply {
                        gravity = Gravity.CENTER
                        background = roundedBackground(SOFT_GREEN, 15, CATALOG_BORDER)
                    }
                    row.addView(symbol, LinearLayout.LayoutParams(dp(76), dp(76)))
                }
                val copy = column().apply {
                    addView(text(title, 16f, INK, bold = true))
                    addView(text(subtitle, 13f, MUTED))
                    addView(text(tr(mediaType), 12f, GREEN, bold = true))
                }
                row.addView(copy, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(10) })
                row.addView(text(if (browsable && !playSelection) "›" else if (playSelection) "▶" else "", 18f, GREEN, bold = true))
                results.addView(row, LinearLayout.LayoutParams(-1, -2).apply {
                    if (rowIndex > 0) topMargin = dp(9)
                })
                rowIndex++
            }
        }
    }

    private fun catalogSection(item: JSONObject): String = when (item.optString("type").lowercase()) {
        "song", "track" -> "Songs"
        "album" -> "Albums"
        "artist" -> "Artists"
        "playlist" -> "Playlists"
        else -> "Collection"
    }

    private fun decodeCatalogArtwork(encoded: String, targetSizeDp: Int = 76): android.graphics.Bitmap? {
        if (encoded.length !in 4..MAX_CATALOG_ARTWORK_BASE64_CHARS) return null
        return try {
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            if (bytes.isEmpty() || bytes.size > MAX_CATALOG_ARTWORK_BYTES) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outWidth > 8192 || bounds.outHeight > 8192) return null
            val targetPx = dp(targetSizeDp).coerceIn(96, 512)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > targetPx) sample *= 2
            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
                inScaled = false
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun browseHome() {
        carJamSearchActive = false
        if (!playerConnected) return Toast.makeText(this, tr("Music is unavailable right now."), Toast.LENGTH_SHORT).show()
        expressiveMusicSearchError = null
        expressiveMusicMessage = null
        catalogStack.clear()
        remoteMusicResultOffset = 0
        catalogBackButton?.isEnabled = false
        catalogFilter = "All"
        catalogItems = emptyList()
        catalogResults?.removeAllViews()
        catalogFilterBar?.tag?.let { (it as? View)?.visibility = View.GONE }
        updateCatalogFilterStyles()
        catalogMessage?.text = tr("Loading the music library…")
        sendBrowse("__root__", 0)
    }

    private fun browseBack() {
        if (catalogStack.isEmpty()) return
        val parent = catalogStack.removeAt(catalogStack.lastIndex)
        remoteMusicResultOffset = 0
        catalogBackButton?.isEnabled = catalogStack.isNotEmpty()
        sendBrowse(parent, 0)
    }

    private fun moreResults() {
        if (catalogLoading || !catalogHasMore) return
        val nextOffset = catalogOffset + catalogPageSize
        if (catalogParent.startsWith("search:")) sendMusicSearch(catalogParent.removePrefix("search:"), nextOffset)
        else sendBrowse(catalogParent, nextOffset)
    }

    private fun searchMusic(queryOverride: String? = null, rememberSearch: Boolean = true) {
        // A separate tablet-local search is not part of the current guest search.
        if (carJamMode && rememberSearch) carJamSearchActive = false
        val rawQuery = queryOverride?.trim().orEmpty().ifBlank { searchField?.text?.toString()?.trim().orEmpty() }
        val query = rawQuery.replace(Regex("\\s+"), " ").take(MAX_MUSIC_SEARCH_LENGTH)
        if (query.isBlank()) return Toast.makeText(this, tr("Enter a song, artist, album, or playlist."), Toast.LENGTH_SHORT).show()
        if (!playerConnected) return Toast.makeText(this, tr("Music is unavailable right now."), Toast.LENGTH_SHORT).show()
        currentFocus?.let { focused ->
            (getSystemService(INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)
                ?.hideSoftInputFromWindow(focused.windowToken, 0)
            focused.clearFocus()
        }
        remoteMusicResultOffset = 0
        searchField?.let { field ->
            field.setText(query)
            field.clearFocus()
            (getSystemService(INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)
                ?.hideSoftInputFromWindow(field.windowToken, 0)
        }
        catalogStack.clear()
        catalogBackButton?.isEnabled = false
        catalogFilter = "All"
        catalogItems = emptyList()
        catalogResults?.removeAllViews()
        catalogFilterBar?.tag?.let { (it as? View)?.visibility = View.GONE }
        updateCatalogFilterStyles()
        catalogMessage?.text = tr("Searching BitChord for “$query”…")
        expressiveMusicSearchError = null
        expressiveMusicMessage = null
        catalogMoreButton?.visibility = View.GONE
        recentSearchPanel?.visibility = View.GONE
        if (rememberSearch) saveRecentSearch(query)
        sendMusicSearch(query, 0)
    }

    private fun sendBrowse(parentId: String, offset: Int) {
        clearMusicSelectionFeedback()
        expressiveMusicSearchError = null
        expressiveMusicMessage = null
        if (offset == 0) {
            remoteMusicResultOffset = 0
            catalogItems = emptyList()
            catalogHasMore = false
            catalogResults?.removeAllViews()
        }
        catalogParent = parentId
        val requestId = UUID.randomUUID().toString()
        catalogRequestId = requestId
        catalogMessage?.text = tr(if (offset > 0) "Loading more music…" else "Loading the music library…")
        setCatalogLoading(true)
        tabletBleClient?.send(BridgeProtocol.command("browse", parentId, offset, requestId))
    }

    private fun sendMusicSearch(query: String, offset: Int = 0) {
        clearMusicSelectionFeedback()
        expressiveMusicSearchError = null
        expressiveMusicMessage = null
        if (offset == 0) {
            catalogItems = emptyList()
            catalogHasMore = false
            catalogResults?.removeAllViews()
            catalogParent = "search:$query"
        }
        val requestId = UUID.randomUUID().toString()
        catalogRequestId = requestId
        if (offset > 0) catalogMessage?.text = tr("Loading more music…")
        setCatalogLoading(true)
        tabletBleClient?.send(BridgeProtocol.command("search", query, offset, requestId))
    }

    private fun sendControl(action: String): Boolean {
        if (!playerConnected) {
            AutoLog.log("tablet", "control $action refused: phone not connected")
            Toast.makeText(this, tr("Music is unavailable right now."), Toast.LENGTH_SHORT).show()
            return false
        }
        if (!musicAvailable) {
            AutoLog.log("tablet", "control $action refused: music not available")
            Toast.makeText(this, tr("Music controls are temporarily unavailable."), Toast.LENGTH_SHORT).show()
            return false
        }
        val client = tabletBleClient ?: return false
        val sent = client.send(BridgeProtocol.command(action))
        AutoLog.log("tablet", "control $action sent=$sent")
        return sent
    }

    private fun showRiderWelcome(riderName: String, revision: Long) {
        if (!isTablet || phoneTabletPreviewMode || riderName.isBlank()) return
        welcomeRiderName = riderName
        welcomeOverlayView?.visibility = View.VISIBLE
        welcomeBackCallback.isEnabled = true
        resetIdleTimer()
        AutoLog.log("tablet", "welcome show rev=$revision")
        updateExpressiveScreens()
    }

    private fun dismissRiderWelcome() {
        if (welcomeRiderName.isBlank()) return
        welcomeRiderName = ""
        welcomeOverlayView?.visibility = View.GONE
        welcomeBackCallback.isEnabled = false
        resetIdleTimer()
        AutoLog.log("tablet", "welcome dismissed")
        updateExpressiveScreens()
    }

    private fun setKaraokeMode(enabled: Boolean) {
        if (!isTablet || phoneTabletPreviewMode || karaokeMode == enabled) return
        karaokeMode = enabled
        resetIdleTimer()
        karaokeBackCallback.isEnabled = enabled
        if (enabled) {
            karaokeSnapshot = KaraokeSnapshot(
                track = playbackCursor.currentTrackId(),
                status = if (playerConnected) "" else "disconnected",
            )
            if (playerConnected) sendKaraokeSubscription(true)
        } else {
            if (karaokeSubscribed) sendKaraokeSubscription(false)
            karaokeSubscribed = false
            karaokeSnapshot = KaraokeSnapshot()
        }
        karaokeOverlayView?.visibility = if (enabled) View.VISIBLE else View.GONE
        updateExpressiveScreens()
    }

    private fun sendKaraokeSubscription(enabled: Boolean): Boolean {
        val sent = tabletBleClient?.send(BridgeProtocol.karaokeSubscription(enabled)) == true
        if (sent) karaokeSubscribed = enabled
        AutoLog.log("tablet", "karaoke subscribe=$enabled sent=$sent")
        return sent
    }

    private fun renderMusicPicks(data: JSONObject) {
        if (savedMusicPicks !== data) {
            savedMusicPicks = data
            getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
                .putString("tablet_music_picks_payload", data.toString()).apply()
        }
        val row = musicShortcuts
        if (row == null) {
            updateExpressiveScreens()
            return
        }
        row.removeAllViews()
        val picks = data.optJSONArray("picks")
        val validPicks = mutableListOf<Pair<String, String>>()
        if (picks != null) for (index in 0 until picks.length()) {
            val item = picks.optJSONObject(index) ?: continue
            val label = item.optString("label").trim()
            val query = item.optString("query").trim()
            if (label.isNotBlank() && query.isNotBlank()) validPicks += label to query
        }
        validPicks.forEachIndexed { index, (label, query) ->
            val button = secondaryButton(label) { searchMusic(query) }.apply {
                minWidth = dp(72)
                contentDescription = "${tr("Search BitChord for")} $label"
            }
            row.addView(button, LinearLayout.LayoutParams(-2, dp(48)).apply {
                if (index > 0) marginStart = dp(8)
            })
        }
        musicPicksStatusView?.visibility = if (validPicks.isEmpty()) View.VISIBLE else View.GONE
        (row.parent as? View)?.visibility = if (validPicks.isEmpty()) View.GONE else View.VISIBLE
        if (validPicks.isEmpty()) musicPicksStatusView?.text = tr("No quick picks set up yet.")
        updateExpressiveScreens()
    }

    private fun renderLocalGuide(data: JSONObject) {
        if (savedLocalGuide !== data) {
            savedLocalGuide = data
            getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
                .putString("tablet_local_guide_payload", data.toString()).apply()
        }
        val container = localGuideContainer
        if (container == null) {
            updateExpressiveScreens()
            return
        }
        container.removeAllViews()
        val items = data.optJSONArray("items")
        val displayed = mutableListOf<Pair<String, String>>()
        if (items != null) for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val title = item.optString("title").trim()
            val detail = item.optString("detail").trim()
            if (title.isNotBlank()) displayed += title to detail
        }
        if (displayed.isEmpty()) {
            container.addView(localGuideEmptyState())
            return
        }
        displayed.forEachIndexed { index, (title, detail) ->
            val recommendation = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(8), dp(10), dp(8))
                background = roundedBackground(PAGE, 13, LINE)
                addView(TextView(this@MainActivity).apply {
                    text = (index + 1).toString()
                    textSize = scaled(14f)
                    tag = 14f
                    gravity = Gravity.CENTER
                    setTextColor(if (PassengerDisplaySettings.isNightMode(this@MainActivity)) 0xFFE0D6FF.toInt() else 0xFF684AB0.toInt())
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(if (PassengerDisplaySettings.isNightMode(this@MainActivity)) 0xFF3B3153.toInt() else 0xFFEFEAFE.toInt())
                    }
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }, LinearLayout.LayoutParams(dp(34), dp(34)))
                val copy = column().apply {
                    addView(text(title, 15f, INK, bold = true))
                    if (detail.isNotBlank()) addView(text(detail, 13f, MUTED).apply { setPadding(0, dp(2), 0, 0) })
                }
                addView(copy, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(10) })
                contentDescription = listOf(title, detail).filter(String::isNotBlank).joinToString(". ")
            }
            container.addView(recommendation, LinearLayout.LayoutParams(-1, -2).apply {
                if (index > 0) topMargin = dp(6)
            })
        }
        updateExpressiveScreens()
    }

    private fun handleDriverCommand(data: JSONObject) {
        val commandId = data.optString("commandId")
        if (data.optString("action") != "resetForNextPassenger" || commandId.isBlank() || commandId.length > 64) return
        AutoLog.log("tablet", "driver command action=${data.optString("action")} id=${commandId.take(8)}")
        try {
            processPassengerResetCommand(data, commandId)
        } catch (error: Exception) {
            // A failed next-passenger reset must never crash the passenger tablet.
            Log.e(TAG, "Next-passenger reset failed; restoring the passenger screen", error)
            AutoLog.log("tablet", "reset failed: ${error.javaClass.simpleName}: ${error.message}")
            CrashLog.record(this, "Next-passenger reset failed on the tablet", error)
            syncTabletCrashLog()
            syncTabletAutoLog(force = true)
            runCatching { rebuildPassengerLauncher() }
            runCatching {
                tabletBleClient?.send(BridgeProtocol.driverCommandResult(commandId, succeeded = false))
            }
        }
    }

    private fun processPassengerResetCommand(data: JSONObject, commandId: String) {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val acknowledgeSuccess = {
            tabletBleClient?.send(BridgeProtocol.driverCommandResult(commandId, succeeded = true))
            Unit
        }
        val resetDisposition = passengerResetCommandDisposition(
            commandId = commandId,
            completedCommandId = prefs.getString(PREF_LAST_TABLET_RESET_COMMAND_ID, null),
            pendingCommandId = prefs.getString(PREF_PENDING_TABLET_RESET_COMMAND_ID, null),
            appliedCommandId = prefs.getString(PREF_APPLIED_TABLET_RESET_COMMAND_ID, null),
            completedCommandIds = prefs.getStringSet(PREF_COMPLETED_TABLET_RESET_COMMAND_IDS, emptySet()).orEmpty(),
        )
        if (resetDisposition == PassengerResetCommandDisposition.COMPLETED) {
            acknowledgeSuccess()
            return
        }
        if (resetDisposition == PassengerResetCommandDisposition.PENDING) {
            // Never repeat the passenger-state reset on a retry. This preserves
            // any new rider data if the process stopped during browser cleanup.
            prefs.edit().putString(PREF_PENDING_TABLET_RESET_COMMAND_ID, commandId).commit()
            finishResetAfterWebsiteCleanup(prefs, commandId, acknowledgeSuccess, closeActiveWebsite = false)
            return
        }
        // Older phone builds use the request time as commandId. Accept only a
        // recent legacy reset; reconnect snapshots can otherwise replay it.
        val commandIsFresh = passengerResetCommandIsFresh(
            hasExpiry = data.has("expiresAtMs"),
            commandId = commandId,
            nowMs = System.currentTimeMillis(),
        )
        if (!commandIsFresh) {
            tabletBleClient?.send(BridgeProtocol.driverCommandResult(commandId, succeeded = false))
            return
        }
        if (!resetForNextPassenger(commandId)) {
            tabletBleClient?.send(BridgeProtocol.driverCommandResult(commandId, succeeded = false))
            return
        }
        prefs.edit().putString(PREF_PENDING_TABLET_RESET_COMMAND_ID, commandId).commit()
        finishResetAfterWebsiteCleanup(prefs, commandId, acknowledgeSuccess)
    }

    private fun finishResetAfterWebsiteCleanup(
        prefs: android.content.SharedPreferences,
        commandId: String,
        acknowledgeSuccess: () -> Unit,
        closeActiveWebsite: Boolean = true,
    ) {
        val existingRequest = websiteCleanupRequests[commandId]
        if (existingRequest != null) {
            existingRequest.callbacks += acknowledgeSuccess
            if (existingRequest.purgeCompleted) persistWebsiteCleanupCompletion(existingRequest)
            else retryCompletedActiveWebsiteCleanup(exceptCommandId = commandId)
            return
        }
        websiteCleanupRequests[commandId] = WebsiteCleanupRequest(
            prefs = prefs,
            commandId = commandId,
            closeActiveWebsite = closeActiveWebsite,
            callbacks = mutableListOf(acknowledgeSuccess),
        )
        retryCompletedActiveWebsiteCleanup(exceptCommandId = commandId)
        startNextWebsiteCleanup()
    }

    private fun retryCompletedActiveWebsiteCleanup(exceptCommandId: String? = null) {
        val activeCommandId = activeWebsiteCleanupCommandId ?: return
        if (activeCommandId == exceptCommandId) return
        websiteCleanupRequests[activeCommandId]
            ?.takeIf { it.purgeCompleted }
            ?.let(::persistWebsiteCleanupCompletion)
    }

    private fun startNextWebsiteCleanup() {
        if (activeWebsiteCleanupCommandId != null) return
        val request = websiteCleanupRequests.values.firstOrNull() ?: return
        activeWebsiteCleanupCommandId = request.commandId
        val finishReset = {
            request.purgeCompleted = true
            persistWebsiteCleanupCompletion(request)
            Unit
        }
        if (!request.closeActiveWebsite || !PassengerYoutubeActivity.closeForPassengerReset(finishReset)) {
            PassengerYoutubeActivity.clearStoredWebsiteSessionData(finishReset)
        }
    }

    private fun persistWebsiteCleanupCompletion(request: WebsiteCleanupRequest) {
        if (websiteCleanupRequests[request.commandId] !== request) return
        val pendingCommandId = request.prefs.getString(PREF_PENDING_TABLET_RESET_COMMAND_ID, null)
        val appliedCommandId = request.prefs.getString(PREF_APPLIED_TABLET_RESET_COMMAND_ID, null)
        val completedIds = boundedPassengerResetCommandHistory(
            request.prefs.getStringSet(PREF_COMPLETED_TABLET_RESET_COMMAND_IDS, emptySet()).orEmpty(),
            request.commandId,
        )
        val editor = request.prefs.edit()
            .putString(PREF_LAST_TABLET_RESET_COMMAND_ID, request.commandId)
            .putStringSet(PREF_COMPLETED_TABLET_RESET_COMMAND_IDS, completedIds)
        if (pendingCommandId == request.commandId) editor.remove(PREF_PENDING_TABLET_RESET_COMMAND_ID)
        if (appliedCommandId == request.commandId) editor.remove(PREF_APPLIED_TABLET_RESET_COMMAND_ID)
        if (!editor.commit()) {
            if (!request.commitRetryScheduled && request.commitRetryCount < RESET_COMPLETION_MAX_RETRIES) {
                request.commitRetryCount += 1
                request.commitRetryScheduled = true
                val delayMs = RESET_COMPLETION_RETRY_DELAY_MS shl (request.commitRetryCount - 1)
                resetCompletionHandler.postDelayed({
                    request.commitRetryScheduled = false
                    persistWebsiteCleanupCompletion(request)
                }, delayMs)
            }
            return
        }
        websiteCleanupRequests.remove(request.commandId)
        activeWebsiteCleanupCommandId = null
        request.callbacks.toList().forEach { it() }
        startNextWebsiteCleanup()
        resetCompletionHandler.postDelayed({
            (application as? ReleaseUpdateApplication)?.onRideEnded()
        }, 2_500L)
    }

    private data class WebsiteCleanupRequest(
        val prefs: android.content.SharedPreferences,
        val commandId: String,
        val closeActiveWebsite: Boolean,
        val callbacks: MutableList<() -> Unit>,
        var purgeCompleted: Boolean = false,
        var commitRetryCount: Int = 0,
        var commitRetryScheduled: Boolean = false,
    )

    private fun recoverPendingWebsiteReset() {
        retryCompletedActiveWebsiteCleanup()
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val unfinishedResetId = prefs.getString(PREF_PENDING_TABLET_RESET_COMMAND_ID, null)
            ?: prefs.getString(PREF_APPLIED_TABLET_RESET_COMMAND_ID, null)
            ?: return
        finishResetAfterWebsiteCleanup(
            prefs = prefs,
            commandId = unfinishedResetId,
            acknowledgeSuccess = {
                tabletBleClient?.send(BridgeProtocol.driverCommandResult(unfinishedResetId, succeeded = true))
            },
            closeActiveWebsite = false,
        )
    }

    // Keep the driver's existing configuration on upgrade. Passenger changes
    // stay in the active preferences for games and recreation until reset.
    private fun saveDisplayDefaults() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val values = prefs.all
        val defaults = JSONObject()
        DISPLAY_KEYS.forEach { key -> values[key]?.let { defaults.put(key, it) } }
        prefs.edit().putString(DISPLAY_DEFAULTS_KEY, defaults.toString()).apply()
    }

    private fun resetForNextPassenger(commandId: String): Boolean {
        AutoLog.log("tablet", "reset start id=${commandId.take(8)}")
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val defaults = runCatching { JSONObject(prefs.getString(DISPLAY_DEFAULTS_KEY, "{}") ?: "{}") }.getOrNull()
        val edit = prefs.edit()
        if (defaults != null) DISPLAY_KEYS.forEach { key ->
            when (val value = defaults.opt(key)) {
                is Boolean -> edit.putBoolean(key, value)
                is Int -> edit.putInt(key, value)
                is String -> edit.putString(key, value)
                else -> edit.remove(key)
            }
        }
        val resetSaved = edit
            .remove("current_rider_name")
            .remove(PassengerWelcome.PREF_SHOWN_NAME)
            .remove(PassengerWelcome.PREF_SHOWN_REVISION)
            .remove(RECENT_SEARCHES_KEY)
            .putString("passenger_language", DEFAULT_PASSENGER_LANGUAGE)
            .putString(PREF_APPLIED_TABLET_RESET_COMMAND_ID, commandId)
            .commit()
        if (!resetSaved) {
            AutoLog.log("tablet", "reset aborted: preferences not saved")
            return false
        }
        setKaraokeMode(false)
        dismissRiderWelcome()
        passengerGeneration++
        dismissPassengerDialogs()
        expressiveBrightnessPreview = null
        passengerTextScaleLevel = prefs.getInt(
            "passenger_text_scale_level",
            if (prefs.getBoolean("large_passenger_text", false)) 1 else 0,
        ).coerceIn(0, 2)
        refreshNightDisplay(rebuild = false)
        clearMusicSelectionFeedback()
        clearQueueRequests()
        expressiveMusicSearchError = null
        catalogHasMore = false
        setCatalogLoading(false)
        musicSearchDraft = ""
        requestTimeoutHandler.removeCallbacks(requestTimeout)
        pendingRequestId = null
        pendingRequestIsPreferences = false
        clearPassengerReply(clearRequestId = true)
        setComfortControlsEnabled(true)
        catalogRequestId = null
        clearPassengerSelections(showConfirmation = false)
        searchField?.text?.clear()
        catalogItems = emptyList()
        expressiveCatalogArtwork.clear()
        expressiveCatalogArtworkPending.clear()
        remoteCatalogArtwork.clear()
        catalogFilter = "All"
        catalogFilterBar?.tag?.let { (it as? View)?.visibility = View.GONE }
        updateCatalogFilterStyles()
        refreshRecentSearches()
        catalogResults?.removeAllViews()
        catalogStack.clear()
        catalogParent = "__root__"
        catalogOffset = 0
        catalogBackButton?.isEnabled = false
        catalogMoreButton?.visibility = View.GONE
        catalogMessage?.text = tr("Search or browse BitChord to choose music.")
        expressiveMusicMessage = null
        expressiveDriverReply = ""
        setExpressiveComfortStatus("Choose preferences, then send them. Quick requests notify the driver.")
        setAdsPausedForRide(false)
        activePassengerTab = "Home"
        renewPassengerMusicRemoteSession()
        rebuildPassengerLauncher()
        sendBroadcast(Intent(BridgeProtocol.ACTION_RETURN_TO_LAUNCHER).setPackage(packageName))
        AutoLog.log("tablet", "reset done")
        return true
    }

    private fun rebuildPassengerLauncher() {
        mediaPopup?.dismiss()
        passengerRoot?.let(::disposePassengerCompositions)
        passengerRoot = null
        tabContentHost = null
        tabNavigationBar = null
        tabItemsContainer = null
        tabPages.clear()
        tabPageBuilders.clear()
        tabItems.clear()
        preferenceButtons.clear()
        preferenceChoiceButtons.clear()
        preferenceChoiceRows.clear()
        quickRequestRows.clear()
        homeShortcutRows.clear()
        comfortRequestButtons.clear()
        transportButtons.clear()
        connectionLabel = null
        connectionHealthStatus = null
        trackTitle = null
        trackArtist = null
        dockTrackTitle = null
        dockTrackArtist = null
        dockArtworkView = null
        dockArtworkPlaceholder = null
        musicArtworkView = null
        musicArtworkPlaceholder = null
        dockPlayButton = null
        dockPreviousButton = null
        dockNextButton = null
        brightnessSeekBar = null
        brightnessValueLabel = null
        transportStatus = null
        playButton = null
        playControlLabel = null
        pairButton = null
        searchField = null
        catalogResults = null
        catalogMessage = null
        catalogProgress = null
        catalogFilterBar = null
        catalogFilterButtons.clear()
        recentSearchPanel = null
        catalogBackButton = null
        catalogMoreButton = null
        screensaverStatus = null
        driverNameView = null
        driverProfileInitial = null
        driverProfileHero = null
        driverProfileIntro = null
        driverProfileAboutCard = null
        driverNoteView = null
        driverProfileAboutContainer = null
        weatherView = null
        weatherCardView = null
        weatherTipView = null
        localGuideContainer = null
        musicShortcuts = null
        musicPicksStatusView = null
        requestStatusView = null
        displayLanguageButton = null
        displayScaleButton = null
        bottomTextSizeButton = null
        quietButton = null
        homeQuietButton = null
        quietStatusView = null
        sendPreferencesButton = null
        preferenceSummaryView = null
        passengerRoot = buildPassengerScreen()
        setContentView(passengerRoot)
        window.setSoftInputMode(
            android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or
                android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
        )
        passengerRoot?.isFocusableInTouchMode = true
        passengerRoot?.requestFocus()
        applySavedBrightness()
        resetIdleTimer()
    }

    private fun clearPassengerSelections(showConfirmation: Boolean = true) {
        clearPassengerReply(clearRequestId = true)
        selectedPreferences.clear()
        updatePreferenceButtons("musicStyle", listOf("Easy listening", "Upbeat", "Instrumental", "Podcast"))
        updatePreferenceButtons("conversation", listOf("Happy to chat", "Quiet ride"))
        updatePreferenceButtons("temperature", listOf("Cooler", "Just right", "Warmer"))
        updatePreferenceSummary()
        expressiveDriverReply = ""
        setExpressiveComfortStatus("Choose preferences, then send them. Quick requests notify the driver.")
        if (showConfirmation) Toast.makeText(this, "Your selections are cleared.", Toast.LENGTH_SHORT).show()
        updateExpressiveScreens()
    }

    private fun clearPassengerReply(clearRequestId: Boolean = false) {
        val editor = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
            .remove(PREF_LAST_DRIVER_REPLY_TEXT)
        if (clearRequestId) editor.remove(PREF_LAST_RIDER_REQUEST_ID)
        editor.apply()
    }

    private fun adsPauseStatusText() = if (adsPausedForRide) {
        "Ads are paused for this ride. Your driver will reset the tablet for the next passenger."
    } else {
        "Pause the ad screensaver until your driver resets for the next passenger."
    }

    private fun setAdsPausedForRide(enabled: Boolean) {
        adsPausedForRide = enabled
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
            .putBoolean("ads_paused_for_ride", enabled)
            .remove("quiet_for_ride")
            .apply()
        quietButton?.text = tr(if (enabled) "Ads paused" else "Pause ads this ride")
        quietButton?.isSelected = enabled
        homeQuietButton?.text = tr(if (enabled) "Ads paused" else "Pause ads this ride")
        homeQuietButton?.contentDescription = tr(if (enabled) "Ads paused" else "Pause ads this ride")
        homeQuietButton?.isSelected = enabled
        quietStatusView?.text = tr(adsPauseStatusText())
        updateScreensaverStatus()
        if (enabled) idleHandler.removeCallbacks(idleScreensaver) else resetIdleTimer()
        updateExpressiveScreens()
    }

    private fun updateScreensaverStatus() {
        screensaverStatus?.text = if (adsPausedForRide) {
            tr("Ad screensaver paused for this ride")
        } else {
            tr("${loadAdUris().size} ad files selected")
        }
    }

    private fun pairPixel() {
        if (!hasBluetoothPermissions(advertise = false)) {
            requestBluetoothPermissions(advertise = false)
            Toast.makeText(this, tr("Allow Nearby devices, then tap Pair with phone again."), Toast.LENGTH_SHORT).show()
            return
        }
        val input = EditText(this).apply {
            hint = "6-digit code from the phone"
            contentDescription = hint
            inputType = InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_DONE
            filters = arrayOf(android.text.InputFilter.LengthFilter(8))
            setPadding(dp(14), 0, dp(14), 0)
            PassengerDisplaySettings.styleTextInput(this@MainActivity, this, radiusDp = 14)
        }
        passengerDialogBuilder()
            .setTitle("Pair your phone")
            .setMessage("Enter the pairing code shown in Ride Companion on the phone.")
            .setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Connect") { _, _ -> tabletBleClient?.pair(input.text.toString().trim()) }
            .show()
    }

    private fun requestDeveloperPanelAccess(onAuthorized: (() -> Unit)? = null) {
        if (!isTablet || isFinishing || developerPanelDialog?.isShowing == true) return
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        if (prefs.getString(DEVELOPER_PIN_HASH_KEY, null).isNullOrBlank()) {
            // Never let a passenger create a PIN from an active ride.
            Toast.makeText(this, "Restart Ride Companion to finish driver setup.", Toast.LENGTH_LONG).show()
        } else {
            val pinField = developerPinField("Driver PIN")
            passengerDialogBuilder()
                .setTitle("Driver access")
                .setMessage("Enter your driver PIN to open private setup.")
                .setView(pinField)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Unlock") { _, _ ->
                    val expected = prefs.getString(DEVELOPER_PIN_HASH_KEY, null)
                    if (hashDeveloperPin(pinField.text.toString()) == expected) {
                        if (onAuthorized == null) showDeveloperPanel() else onAuthorized()
                    }
                    else Toast.makeText(this, "That PIN didn't match.", Toast.LENGTH_SHORT).show()
                }
                .show()
        }
    }

    private fun showDeveloperPinSetup(initialSetup: Boolean = false) {
        val fields = column().apply { setPadding(0, dp(4), 0, 0) }
        fields.addView(text("Set a 4–8 digit driver PIN before using the tablet with passengers.", 14f, MUTED))
        val pin = developerPinField("Create driver PIN")
        val confirm = developerPinField("Confirm driver PIN")
        fields.addView(pin, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(9) })
        fields.addView(confirm, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(6) })
        val dialog = passengerDialogBuilder()
            .setTitle("Set up driver access")
            .setView(fields)
            .setNegativeButton(if (initialSetup) "Exit" else "Cancel") { _, _ -> if (initialSetup) finish() }
            .setCancelable(!initialSetup)
            .setPositiveButton("Save PIN", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val first = pin.text.toString()
                if (!first.matches(Regex("\\d{4,8}"))) {
                    pin.error = "Use 4 to 8 digits"
                } else if (first != confirm.text.toString()) {
                    confirm.error = "PINs don't match"
                } else {
                    val saved = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
                        .putString(DEVELOPER_PIN_HASH_KEY, hashDeveloperPin(first))
                        .commit()
                    if (!saved) {
                        confirm.error = "Could not save the PIN. Try again."
                        return@setOnClickListener
                    }
                    dialog.dismiss()
                    if (initialSetup) showPassengerLauncher()
                    showDeveloperPanel()
                }
            }
        }
        dialog.show()
    }

    private fun developerPinField(hintText: String) = EditText(this).apply {
        hint = hintText
        contentDescription = hintText
        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        filters = arrayOf(android.text.InputFilter.LengthFilter(8))
        setPadding(dp(14), 0, dp(14), 0)
        PassengerDisplaySettings.styleTextInput(this@MainActivity, this, radiusDp = 14)
    }

    private fun hashDeveloperPin(pin: String): String = java.security.MessageDigest
        .getInstance("SHA-256")
        .digest(pin.toByteArray())
        .joinToString("") { byte -> "%02x".format(byte) }

    private fun showDeveloperPanel() {
        if (!isTablet || isFinishing || developerPanelDialog?.isShowing == true) return
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val content = column().apply { setPadding(dp(20), dp(8), dp(20), dp(18)) }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        fun setting(title: String, icon: Int, body: View, onClose: () -> Unit = {}) {
            val group = column()
            val header = secondaryButton(title) {}.apply {
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                minimumHeight = dp(60)
                textSize = scaled(16f)
                compoundDrawablePadding = dp(12)
                setPadding(dp(16), dp(10), dp(16), dp(10))
            }
            fun showDetails(open: Boolean) {
                body.visibility = if (open) View.VISIBLE else View.GONE
                val arrow = if (open) android.R.drawable.arrow_up_float else android.R.drawable.arrow_down_float
                header.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, arrow, 0)
                header.compoundDrawableTintList = android.content.res.ColorStateList.valueOf(header.currentTextColor)
                androidx.core.view.ViewCompat.setStateDescription(header, tr(if (open) "Expanded" else "Collapsed"))
            }
            showDetails(false)
            header.setOnClickListener {
                val opening = body.visibility != View.VISIBLE
                if (!opening && body.hasFocus()) {
                    (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
                        .hideSoftInputFromWindow(body.windowToken, 0)
                    body.clearFocus()
                }
                if (!opening) onClose()
                showDetails(opening)
                if (opening) scroll.post { scroll.smoothScrollTo(0, group.top) }
            }
            group.addView(header, LinearLayout.LayoutParams(-1, -2))
            group.addView(body, LinearLayout.LayoutParams(-1, -2))
            content.addView(group, panelParams(top = 8))
        }

        val connectionCard = panel()
        connectionCard.addView(sectionHeading("Phone music connection", "On your phone, open Ride Companion and start its bridge."))
        connectionLabel = text("Checking connection…", 15f, INK, bold = true).apply {
            setPadding(0, dp(10), 0, dp(4))
        }
        connectionHealthStatus = text("", 13f, MUTED).apply { setPadding(0, dp(2), 0, dp(9)) }
        connectionCard.addView(connectionLabel)
        connectionCard.addView(connectionHealthStatus)
        pairButton = primaryButton("Pair with phone") { pairPixel() }
        connectionCard.addView(pairButton, LinearLayout.LayoutParams(-1, dp(54)))
        connectionCard.addView(secondaryButton("Retry saved connection") { retryPixelConnection() },
            LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(8) })
        connectionCard.addView(text("If Android asks for Bluetooth access, allow it here. Enter the six-digit code shown on the phone to pair.", 13f, MUTED).apply {
            setPadding(0, dp(9), 0, 0)
        })
        setting("Phone music connection", R.drawable.ic_tab_music, connectionCard)

        val wifiLoad = WifiQrCode.load(this)
        val savedWifi = (wifiLoad as? WifiCredentialLoad.Configured)?.credentials
        val wifiCard = panel()
        wifiCard.addView(sectionHeading("Guest Wi-Fi", "Enter the network riders may use. The password is encrypted on this tablet and is never read from Android Wi-Fi settings."))
        if (wifiLoad == WifiCredentialLoad.Unavailable) {
            wifiCard.addView(text(
                tr("Saved Wi-Fi details couldn't be read. Re-enter the network details and save them again."),
                13f,
                0xFF9A3D20.toInt(),
            ).apply { setPadding(0, dp(8), 0, dp(2)) })
        }
        wifiCard.addView(text("Network name (SSID)", 13f, MUTED, bold = true).apply {
            setPadding(0, dp(11), 0, dp(4))
        })
        val wifiSsid = EditText(this).apply {
            hint = tr("Wi-Fi network name")
            contentDescription = tr("Wi-Fi network name")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            filters = arrayOf(android.text.InputFilter.LengthFilter(64))
            setSingleLine(true)
            setText(savedWifi?.ssid.orEmpty())
            setPadding(dp(14), 0, dp(14), 0)
            PassengerDisplaySettings.styleTextInput(this@MainActivity, this, radiusDp = 14)
        }
        wifiCard.addView(wifiSsid, LinearLayout.LayoutParams(-1, dp(54)))
        wifiCard.addView(text("Password (leave blank for an open network)", 13f, MUTED, bold = true).apply {
            setPadding(0, dp(10), 0, dp(4))
        })
        val wifiPassword = EditText(this).apply {
            hint = tr("Wi-Fi password")
            contentDescription = tr("Wi-Fi password")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            filters = arrayOf(android.text.InputFilter.LengthFilter(64))
            setSingleLine(true)
            transformationMethod = PasswordTransformationMethod.getInstance()
            setText(savedWifi?.password.orEmpty())
            setPadding(dp(14), 0, dp(14), 0)
            PassengerDisplaySettings.styleTextInput(this@MainActivity, this, radiusDp = 14)
        }
        wifiCard.addView(wifiPassword, LinearLayout.LayoutParams(-1, dp(54)))
        wifiSsid.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_NEXT
        wifiPassword.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
        val reveal = android.widget.CheckBox(this).apply {
            text = tr("Show password")
            setTextColor(color(INK))
            minHeight = dp(48)
            setOnCheckedChangeListener { _, visible ->
                val cursor = wifiPassword.selectionEnd
                wifiPassword.transformationMethod = if (visible) null else PasswordTransformationMethod.getInstance()
                wifiPassword.setSelection(cursor.coerceIn(0, wifiPassword.length()))
            }
        }
        wifiCard.addView(reveal)
        wifiCard.addView(primaryButton("Save rider Wi-Fi") {
            val result = runCatching {
                WifiQrCode.save(this, wifiSsid.text.toString(), wifiPassword.text.toString())
            }.getOrNull()
            when (result?.error) {
                WifiQrError.EMPTY_SSID -> wifiSsid.error = tr("Enter a network name.")
                WifiQrError.SSID_TOO_LONG -> wifiSsid.error = tr("Network name must be 32 UTF-8 bytes or fewer.")
                WifiQrError.SSID_CONTROL_CHARACTER -> wifiSsid.error = tr("Network name cannot contain control characters.")
                WifiQrError.PASSWORD_LENGTH -> wifiPassword.error = tr("Use 8–63 password bytes or a 64-character hexadecimal key.")
                WifiQrError.PASSWORD_CONTROL_CHARACTER -> wifiPassword.error = tr("Password cannot contain control characters.")
                WifiQrError.STORAGE_FAILURE -> Toast.makeText(this, tr("Wi-Fi couldn't be saved on this tablet."), Toast.LENGTH_LONG).show()
                null -> {
                    if (result == null) {
                        Toast.makeText(this, tr("Wi-Fi couldn't be saved on this tablet."), Toast.LENGTH_LONG).show()
                    } else {
                        reveal.isChecked = false
                        guestWifiAvailable = true
                        updateExpressiveScreens()
                        Toast.makeText(this, tr("Rider Wi-Fi saved."), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(10) })
        wifiCard.addView(secondaryButton("Remove rider Wi-Fi") {
            passengerDialogBuilder()
                .setTitle(tr("Remove guest Wi-Fi?"))
                .setMessage(tr("Riders will no longer see a Wi-Fi name, password, or connection QR code."))
                .setNegativeButton(tr("Cancel"), null)
                .setPositiveButton(tr("Remove")) { _, _ ->
                    val cleared = WifiQrCode.clear(this)
                    guestWifiAvailable = WifiQrCode.load(this) is WifiCredentialLoad.Configured
                    updateExpressiveScreens()
                    wifiSsid.setText("")
                    reveal.isChecked = false
                    wifiPassword.setText("")
                    Toast.makeText(
                        this,
                        if (cleared) tr("Guest Wi-Fi removed.") else tr("Wi-Fi details couldn't be fully removed. Check the setup again."),
                        if (cleared) Toast.LENGTH_SHORT else Toast.LENGTH_LONG,
                    ).show()
                }
                .show()
        }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(7) })
        setting("Guest Wi-Fi", android.R.drawable.ic_menu_share, wifiCard) { reveal.isChecked = false }

        val websiteAppsCard = panel()
        websiteAppsCard.addView(sectionHeading(
            tr("Passenger website apps"),
            tr("Choose which fixed websites appear in the app launcher. Each one stays inside its approved site."),
        ))
        val youtubeAppSwitch = Switch(this).apply {
            text = tr("YouTube")
            contentDescription = tr("Show YouTube in the passenger app launcher")
            textSize = scaled(15f)
            tag = 15f
            setTextColor(color(INK))
            isChecked = prefs.getBoolean(PREF_PASSENGER_APP_YOUTUBE_ENABLED, true)
            setOnCheckedChangeListener { _, enabled ->
                prefs.edit().putBoolean(PREF_PASSENGER_APP_YOUTUBE_ENABLED, enabled).apply()
                updateExpressiveScreens()
            }
        }
        websiteAppsCard.addView(youtubeAppSwitch, LinearLayout.LayoutParams(-1, dp(54)).apply {
            topMargin = dp(8)
        })
        websiteAppsCard.addView(text(
            tr("Opens YouTube in Ride Companion and blocks other websites."),
            12f,
            MUTED,
        ).apply { setPadding(0, 0, 0, dp(6)) })
        val weatherAppSwitch = Switch(this).apply {
            text = tr("The Weather Channel")
            contentDescription = tr("Show The Weather Channel in the passenger app launcher")
            textSize = scaled(15f)
            tag = 15f
            setTextColor(color(INK))
            isChecked = prefs.getBoolean(PREF_PASSENGER_APP_WEATHER_ENABLED, false)
            setOnCheckedChangeListener { _, enabled ->
                prefs.edit().putBoolean(PREF_PASSENGER_APP_WEATHER_ENABLED, enabled).apply()
                updateExpressiveScreens()
            }
        }
        websiteAppsCard.addView(weatherAppSwitch, LinearLayout.LayoutParams(-1, dp(54)).apply {
            topMargin = dp(4)
        })
        websiteAppsCard.addView(text(
            tr("Weather only requests location when a passenger opens it. Local weather may be unavailable on older Android versions with precise location permission."),
            12f,
            MUTED,
        ).apply { setPadding(0, 0, 0, 0) })
        setting("Passenger website apps", android.R.drawable.ic_menu_compass, websiteAppsCard)
        val jamCard = panel()
        jamCard.addView(sectionHeading("Car Jam", "Passengers can use Car Jam on the tablet or scan the QR code. Up to five phones share searches, requests and votes. Reset the passenger session at drop-off to clear the group and renew the link. Switch off requests-only mode to use the older single-guest remote."))
        val remoteEnabled = Switch(this).apply {
            text = tr("Enable browser music access")
            textSize = scaled(15f)
            tag = 15f
            setTextColor(color(INK))
            isChecked = prefs.getBoolean(PREF_WEB_MUSIC_ENABLED, true)
            setOnCheckedChangeListener { _, enabled ->
                prefs.edit().putBoolean(PREF_WEB_MUSIC_ENABLED, enabled).apply()
                if (enabled) startPassengerMusicRemoteSession() else stopPassengerMusicRemoteSession()
            }
        }
        jamCard.addView(remoteEnabled, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(8) })
        val jamModeSwitch = Switch(this).apply {
            text = tr("Car Jam · requests only")
            textSize = scaled(15f)
            tag = 15f
            setTextColor(color(INK))
            isChecked = prefs.getBoolean(PREF_CAR_JAM_MODE, true)
            setOnCheckedChangeListener { _, enabled ->
                prefs.edit().putBoolean(PREF_CAR_JAM_MODE, enabled).apply()
                startPassengerMusicRemoteSession()
            }
        }
        jamCard.addView(jamModeSwitch, LinearLayout.LayoutParams(-1, dp(54)))
        jamCard.addView(text(tr("Changing these options ends the current guest link. Your guests' shared searches are not saved in recent searches."), 12f, MUTED))
        jamCard.addView(secondaryButton("Renew guest link") { startPassengerMusicRemoteSession() }, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(8) })
        setting("Car Jam", R.drawable.ic_tab_music, jamCard)


        setting("Ad screensaver", android.R.drawable.ic_menu_slideshow, buildScreensaverPanel())
        val displayCard = panel()
        displayCard.addView(sectionHeading(
            "Display defaults",
            "Next passenger restores the saved brightness, appearance, night schedule and text size.",
        ))
        displayCard.addView(secondaryButton("Save current display as default") {
            saveDisplayDefaults()
            Toast.makeText(this, "Display defaults saved.", Toast.LENGTH_SHORT).show()
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        setting("Display defaults", android.R.drawable.ic_menu_view, displayCard)
        val profilePhotoCard = panel()
        profilePhotoCard.addView(sectionHeading("Driver profile photo", "A real photo makes the passenger welcome feel personal."))
        profilePhotoCard.addView(secondaryButton("Choose a driver photo") { chooseDriverPhoto() },
            LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(10) })
        profilePhotoCard.addView(secondaryButton("Remove driver photo") { clearDriverPhoto() },
            LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(7) })
        profilePhotoCard.addView(text("A photo chosen here stays on the tablet. A photo set in About me on the phone takes priority when connected.", 12f, MUTED).apply {
            setPadding(0, dp(7), 0, 0)
        })
        setting("Driver profile photo", android.R.drawable.ic_menu_camera, profilePhotoCard)
        val presenceCard = panel()
        presenceCard.addView(sectionHeading("Wake the ride screen", "Return from ads when someone is in front of the tablet."))
        val presenceStatus = text(
            if (prefs.getBoolean(PRESENCE_DETECTION_ENABLED, false)) "Presence detection is on."
            else "Presence detection is off.",
            13f,
            MUTED,
        ).apply { setPadding(0, dp(9), 0, dp(4)) }
        presenceDetectionStatus = presenceStatus
        presenceCard.addView(presenceStatus)
        val presenceSwitch = Switch(this).apply {
            text = tr("Wake ride controls when a face is detected")
            textSize = scaled(15f)
            tag = 15f
            setTextColor(color(INK))
            isChecked = prefs.getBoolean(PRESENCE_DETECTION_ENABLED, false)
            setOnCheckedChangeListener { button, enabled ->
                if (pendingPresencePermission) return@setOnCheckedChangeListener
                if (enabled) requestPresenceDetection(button as Switch) else {
                    prefs.edit().putBoolean(PRESENCE_DETECTION_ENABLED, false).apply()
                    presenceDetectionStatus?.text = tr("Presence detection is off.")
                }
            }
        }
        presenceDetectionSwitch = presenceSwitch
        presenceCard.addView(presenceSwitch, LinearLayout.LayoutParams(-1, dp(56)).apply { topMargin = dp(4) })
        presenceCard.addView(text(
            "Uses the tablet's front camera only while ads are showing. Face presence is checked on this device; images aren't saved or sent. Android shows its camera privacy indicator while detection is active.",
            12f,
            MUTED,
        ).apply { setPadding(0, dp(3), 0, 0) })
        setting("Wake the ride screen", android.R.drawable.ic_menu_recent_history, presenceCard)
        val scoreCard = panel()
        scoreCard.addView(sectionHeading("Rider score privacy", "High scores stay on the tablet for up to 90 days. Clear them here when you want a fresh board."))
        scoreCard.addView(secondaryButton("Clear all rider high scores") {
            passengerDialogBuilder()
                .setTitle("Clear high scores?")
                .setMessage("This removes saved names and scores for all rider games from this tablet.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear scores") { _, _ ->
                    PassengerLeaderboard.clearAll(this)
                    Toast.makeText(this, "Rider high scores cleared.", Toast.LENGTH_SHORT).show()
                }
                .show()
        }, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(10) })
        setting("Rider score privacy", R.drawable.ic_tab_fun, scoreCard)
        val updatesCard = panel()
        updatesCard.addView(sectionHeading(
            "App updates",
            "Ride Companion checks for updates in the background and downloads new versions automatically. Android asks you to confirm the install.",
        ))
        updateStatusLabel = TextView(this).apply {
            text = updateSettingsStatusText()
            textSize = scaled(14f)
            tag = 14f
            setTextColor(color(INK))
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(10), 0, dp(2))
        }
        updatesCard.addView(updateStatusLabel)
        updatesCard.addView(text(
            "New versions open the install screen automatically. Tap Install update to install a downloaded update now.",
            12f,
            MUTED,
        ).apply { setPadding(0, dp(4), 0, 0) })
        updateActionButton = primaryButton(updateSettingsActionLabel()) {
            requestUpdateFromDriverUi()
        }
        updatesCard.addView(updateActionButton, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(10) })
        setting(tr("App updates"), android.R.drawable.stat_sys_download, updatesCard)
        val logsCard = panel()
        logsCard.addView(sectionHeading(
            tr("Device logs"),
            tr("Share this tablet's saved crash log and activity log without the phone link."),
        ))
        logsCard.addView(secondaryButton(tr("Share tablet logs")) {
            shareTabletLogs()
        }, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(10) })
        setting(tr("Device logs"), android.R.drawable.ic_menu_send, logsCard)
        content.addView(secondaryButton("Change driver PIN") {
            developerPanelDialog?.dismiss()
            showDeveloperPinSetup()
        }, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(12) })

        scroll.addView(content)
        val dialog = passengerDialogBuilder()
            .setTitle(tr("Driver setup"))
            .setView(scroll)
            .setPositiveButton("Done", null)
            .create()
        developerPanelDialog = dialog
        dialog.setOnDismissListener {
            if (developerPanelDialog === dialog) developerPanelDialog = null
            updateStatusLabel = null
            updateActionButton = null
            connectionLabel = null
            connectionHealthStatus = null
            pairButton = null
            screensaverStatus = null
            screensaverDiagnostics = null
            presenceDetectionSwitch = null
            presenceDetectionStatus = null
        }
        dialog.show()
        refreshUpdateSettingsUi()
        refreshTabletConnectionHealth()
        updateConnection(playerConnected)
    }

    private fun showWifiShareDialog() {
        val credentials = when (val wifiLoad = WifiQrCode.load(this)) {
            WifiCredentialLoad.NotConfigured -> {
                passengerDialogBuilder()
                    .setTitle(tr("Guest Wi-Fi"))
                    .setMessage(tr("Your driver hasn't set up guest Wi-Fi yet. Ask them if you need access."))
                    .setPositiveButton(tr("OK"), null)
                    .show()
                return
            }
            WifiCredentialLoad.Unavailable -> {
                passengerDialogBuilder()
                    .setTitle(tr("Guest Wi-Fi"))
                    .setMessage(tr("Guest Wi-Fi details couldn't be read. Ask your driver to check the setup."))
                    .setPositiveButton(tr("OK"), null)
                    .show()
                return
            }
            is WifiCredentialLoad.Configured -> wifiLoad.credentials
        }

        val payload = WifiQrCode.validate(credentials.ssid, credentials.password).payload ?: return
        val qrBitmap = runCatching { WifiQrCode.createBitmap(payload) }.getOrNull()
        if (qrBitmap == null) {
            passengerDialogBuilder()
                .setTitle(tr("Guest Wi-Fi"))
                .setMessage(tr("The Wi-Fi QR code couldn't be created. You can use the network details below."))
                .setPositiveButton(tr("OK"), null)
                .show()
            return
        }

        val dialog = ComponentDialog(this)
        val wifiScreen = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                RideCompanionExpressiveTheme(isDark = PassengerDisplaySettings.isNightMode(this@MainActivity)) {
                    PassengerWifiScreen(
                        state = PassengerWifiUiState(
                            networkName = credentials.ssid,
                            password = credentials.password,
                            qrCode = qrBitmap.asImageBitmap(),
                        ),
                        copy = PassengerScreenCopy(::tr),
                        onClose = dialog::dismiss,
                    )
                }
            }
        }
        dialog.setContentView(wifiScreen)
        dialog.setOnDismissListener {
            passengerDialogs.remove(dialog)
            wifiScreen.disposeComposition()
        }
        if (isTablet) passengerDialogs[dialog] = Unit
        dialog.show()
        dialog.window?.let { wifiWindow ->
            wifiWindow.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
            wifiWindow.setLayout(
                android.view.WindowManager.LayoutParams.MATCH_PARENT,
                android.view.WindowManager.LayoutParams.MATCH_PARENT,
            )
            WindowCompat.setDecorFitsSystemWindows(wifiWindow, false)
            // Keep the first passenger tap available to the dialog instead of waking hidden system bars.
            WindowInsetsControllerCompat(wifiWindow, wifiWindow.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    private fun showSteadlaneBookingDialog() {
        val activeRide = currentPassengerSteadlaneRideUi()
        val trackingQrBitmap = if (activeRide.active && activeRide.trackingUrl.isNotBlank()) {
            runCatching { WifiQrCode.createBitmap(activeRide.trackingUrl) }.getOrNull()
        } else null
        val dialog = ComponentDialog(this)
        val steadlaneScreen = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                RideCompanionExpressiveTheme(isDark = PassengerDisplaySettings.isNightMode(this@MainActivity)) {
                    PassengerSteadlaneScreen(
                        copy = PassengerScreenCopy(::tr),
                        onClose = dialog::dismiss,
                        activeRide = activeRide,
                        trackingQrBitmap = trackingQrBitmap?.asImageBitmap(),
                    )
                }
            }
        }
        dialog.setContentView(steadlaneScreen)
        dialog.setOnDismissListener {
            passengerDialogs.remove(dialog)
            steadlaneScreen.disposeComposition()
        }
        if (isTablet) passengerDialogs[dialog] = Unit
        dialog.show()
        dialog.window?.let { steadlaneWindow ->
            steadlaneWindow.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
            steadlaneWindow.setLayout(
                android.view.WindowManager.LayoutParams.MATCH_PARENT,
                android.view.WindowManager.LayoutParams.MATCH_PARENT,
            )
            WindowCompat.setDecorFitsSystemWindows(steadlaneWindow, false)
            // Keep the first passenger tap available to the dialog instead of waking hidden system bars.
            WindowInsetsControllerCompat(steadlaneWindow, steadlaneWindow.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    private fun showTipQrDialog(option: PassengerTipOption) {
        val qrBitmap = runCatching { WifiQrCode.createBitmap(option.qrPayload) }.getOrNull()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(18), dp(24), dp(8))
        }
        if (qrBitmap != null) {
            container.addView(ImageView(this).apply {
                setImageBitmap(qrBitmap)
                contentDescription = tr("QR code for") + " ${option.label}: ${option.value}"
                scaleType = ImageView.ScaleType.FIT_CENTER
                setBackgroundColor(Color.WHITE)
                setPadding(dp(10), dp(10), dp(10), dp(10))
            }, LinearLayout.LayoutParams(dp(220), dp(220)))
        }
        container.addView(TextView(this).apply {
            text = option.value
            textSize = scaled(18f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(PassengerDisplaySettings.textColor(this@MainActivity, INK))
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(4))
        })
        passengerDialogBuilder()
            .setTitle(tr(option.label))
            .setView(container)
            .setPositiveButton(tr("Done"), null)
            .setOnDismissListener { if (qrBitmap != null && !qrBitmap.isRecycled) qrBitmap.recycle() }
            .show()
    }

    private fun requestPresenceDetection(control: Switch) {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            prefs.edit().putBoolean(PRESENCE_DETECTION_ENABLED, true).apply()
            presenceDetectionStatus?.text = tr("Presence detection is on.")
            return
        }
        pendingPresencePermission = true
        control.isChecked = false
        passengerDialogBuilder()
            .setTitle(tr("On-device presence sensing"))
            .setMessage(tr("Ride Companion checks low-resolution frames from the front camera while ads are showing. Face detection stays on this tablet; frames are not saved or sent. Android will show its camera privacy indicator."))
            .setNegativeButton(tr("Not now")) { _, _ -> pendingPresencePermission = false }
            .setPositiveButton(tr("Continue")) { _, _ ->
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), REQUEST_CAMERA_PRESENCE)
            }
            .setOnCancelListener { pendingPresencePermission = false }
            .show()
    }

    private fun applyTextScale(view: View) {
        if (view is TextView) {
            val baseSize = view.tag as? Float
            if (baseSize != null) view.textSize = scaled(baseSize)
        }
        if (view is ViewGroup) for (index in 0 until view.childCount) applyTextScale(view.getChildAt(index))
    }

    private fun cyclePassengerTextScale() {
        passengerTextScaleLevel = (passengerTextScaleLevel + 1) % 3
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
            .putInt("passenger_text_scale_level", passengerTextScaleLevel)
            .remove("large_passenger_text")
            .apply()
        displayScaleButton?.text = textScaleOptionLabel()
        bottomTextSizeButton?.contentDescription = currentTextScaleDescription()
        passengerRoot?.let(::applyTextScale)
        updateTabNavigationMetrics()
        updateAdaptiveTextLayouts()
        updateExpressiveScreens()
        Toast.makeText(this, textScaleOptionLabel(), Toast.LENGTH_SHORT).show()
        bottomTextSizeButton?.announceForAccessibility(textScaleOptionLabel())
    }

    private fun textScaleOptionLabel(): String = tr(when (passengerTextScaleLevel) {
        1 -> "Text size: Large"
        2 -> "Text size: Extra large"
        else -> "Text size: Standard"
    })

    private fun currentTextScaleDescription() = "${tr("Change passenger text size")}. ${textScaleOptionLabel()}"

    private fun tabLabelHeightDp() = when (passengerTextScaleLevel) {
        1 -> 26
        2 -> 36
        else -> 20
    }

    private fun tabItemHeightDp() = 38 + tabLabelHeightDp()
    private fun tabBarHeightDp() = when {
        compactPassengerTabs -> maxOf(tabItemHeightDp(), 72)
        passengerTextScaleLevel == 2 -> 88
        passengerTextScaleLevel == 1 -> 78
        else -> 72
    }
    private fun tabNavigationItemWidthDp(compact: Boolean) = when {
        compact -> 60
        passengerTextScaleLevel == 2 -> 82
        passengerTextScaleLevel == 1 -> 76
        else -> 70
    }
    private fun tabNavigationWidthDp(compact: Boolean) = tabNavigationItemWidthDp(compact) * 5
    private fun homeShortcutHeightDp() = when (passengerTextScaleLevel) {
        1 -> 174
        2 -> 192
        else -> 158
    }
    private fun preferenceChoiceHeightDp() = when (passengerTextScaleLevel) {
        1 -> 70
        2 -> 82
        else -> 60
    }

    private fun quickRequestHeightDp() = when (passengerTextScaleLevel) {
        1 -> 104
        2 -> 116
        else -> 92
    }

    private fun updateTabNavigationMetrics() {
        tabNavigationBar?.let { navigation ->
            navigation.layoutParams = navigation.layoutParams.apply { height = dp(tabBarHeightDp()) }
        }
        tabItemsContainer?.let { navItems ->
            val itemWidth = tabNavigationItemWidthDp(compactPassengerTabs)
            navItems.layoutParams = navItems.layoutParams.apply { width = dp(tabNavigationWidthDp(compactPassengerTabs)) }
            for (index in 0 until navItems.childCount) {
                navItems.getChildAt(index).layoutParams = navItems.getChildAt(index).layoutParams.apply {
                    width = dp(itemWidth)
                    height = dp(tabItemHeightDp())
                }
            }
        }
        tabItems.values.forEach { item ->
            item.container.layoutParams = item.container.layoutParams.apply { height = dp(tabItemHeightDp()) }
            if (item.label.visibility == View.VISIBLE) {
                item.label.layoutParams = item.label.layoutParams.apply {
                    height = dp(tabLabelHeightDp())
                    (this as? LinearLayout.LayoutParams)?.topMargin = dp(2)
                }
            }
        }
    }

    private fun updateAdaptiveTextLayouts() {
        val shortcutHeight = dp(homeShortcutHeightDp())
        homeShortcutRows.forEach { row ->
            row.layoutParams = row.layoutParams.apply { height = shortcutHeight }
            for (index in 0 until row.childCount) {
                row.getChildAt(index).layoutParams = row.getChildAt(index).layoutParams.apply { height = shortcutHeight }
            }
        }
        val preferenceHeight = dp(preferenceChoiceHeightDp())
        preferenceChoiceRows.forEach { row ->
            row.layoutParams = row.layoutParams.apply { height = preferenceHeight }
            for (index in 0 until row.childCount) {
                (row.getChildAt(index) as? Button)?.let { button ->
                    button.minHeight = preferenceHeight
                    button.layoutParams = button.layoutParams.apply { height = preferenceHeight }
                }
            }
        }
        val requestHeight = dp(quickRequestHeightDp())
        quickRequestRows.forEach { row ->
            row.layoutParams = row.layoutParams.apply { height = requestHeight }
            for (index in 0 until row.childCount) {
                (row.getChildAt(index) as? Button)?.let { button ->
                    button.minHeight = requestHeight
                    button.layoutParams = button.layoutParams.apply { height = requestHeight }
                }
            }
        }
    }

    private fun showPixelSetup() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        if (prefs.getString("tablet_reset_status", null) == "Tablet confirmed it is ready for the next passenger.") {
            prefs.edit().remove("tablet_reset_status").apply()
        }
        loadFreshWeather(prefs)
        val pin = prefs.getString("pairing_pin", null)
            ?: (100000 + kotlin.random.Random.nextInt(900000)).toString().also {
                prefs.edit().putString("pairing_pin", it).apply()
            }
        phoneConsoleState.value = PhoneDriverConsoleState(
            pairingCode = pin,
            accessStatus = "",
            accessLabel = "",
            bridgeStatus = normalizeLegacyDeviceCopy(
                prefs.getString("pixel_bridge_status", "Bridge has not been started yet.").orEmpty(),
            ),
            passengerNotificationStatus = "",
            passengerNotificationLabel = "",
            resetStatus = prefs.getString(
                "tablet_reset_status",
                "Tap Next passenger after the rider exits to reset the tablet.",
            ).orEmpty(),
            automaticResetEnabled = prefs.getBoolean("auto_reset_enabled", false),
            weatherStatus = phoneWeatherStatusText(prefs),
            karaokeSyncAdjustmentMs = prefs.getInt(BridgeProtocol.KARAOKE_SYNC_ADJUSTMENT_MS, 0).coerceIn(-1_500, 1_500),
        )
        updateNotificationAccessUi()
        updateCurrentRiderNameUi()
        updatePassengerNotificationStatus()
        updateLiveUpdatesUi()
        updateCrashLogUi()
        updateTabletConnectionUi()
        updateTabletBatteryUi()
        updatePhoneMusicQrUi()
        updateSteadlaneRideUi()
        updateAppUpdateUi()
        refreshReadinessUi()

        WindowCompat.enableEdgeToEdge(window)
        applyPhoneSystemBarAppearance()
        val console = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                RideCompanionExpressiveTheme(isDark = renderedNightMode) {
                    PhoneDriverConsole(
                        state = phoneConsoleState.value,
                        copy = PhoneConsoleCopy(::tr),
                        actions = PhoneDriverConsoleActions(
                            onPreviewTablet = ::showPhoneTabletPreview,
                            onNotificationAccess = ::explainNotificationAccess,
                            onLiveUpdateSettings = ::openLiveUpdateSettings,
                            onShareCrashLog = ::shareCrashLog,
                            onStartBridge = ::startPixelBridgeFromSetup,
                            onCreatePairingCode = ::createPhonePairingCode,
                            onRequestNotifications = ::requestPassengerNotificationPermission,
                            onAutomaticResetChanged = ::setAutomaticRideEndReset,
                            onNextPassenger = ::resetTabletFromPixel,
                            onEditProfile = ::editPixelDriverProfile,
                            onEditMusicPicks = ::editPixelMusicPicks,
                            onEditLocalGuide = ::editPixelLocalGuide,
                            onRefreshWeather = ::refreshLocalWeather,
                            onKaraokeSyncAdjustmentChanged = ::setKaraokeSyncAdjustment,
                            onResetKaraokeSyncAdjustment = { setKaraokeSyncAdjustment(0) },
                            onEditSteadlaneRide = ::editSteadlaneRide,
                            onEndSteadlaneRide = ::endSteadlaneRide,
                            onConnectSteadlane = ::connectSteadlaneAccount,
                            onSyncSteadlaneNow = ::syncSteadlaneRideNow,
                            onSignOutSteadlane = ::disconnectSteadlaneAccount,
                            onUpdateAction = ::requestUpdateFromDriverUi,
                            onReadinessAction = ::handleReadinessAction,
                            onUndoNextPassenger = ::undoNextPassengerReset,
                        ),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        setContentView(console)
    }

    private fun updateSteadlaneRideUi() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val state = SteadlaneRideSupport.decodeJson(
            prefs.getString(SteadlaneRideSupport.PREF_STEADLANE_RIDE, "").orEmpty(),
        )
        steadlaneRideState = state
        val connected = SteadlaneApiClient.isSignedIn(this)
        val email = SteadlaneApiClient.signedInEmail(this)
        val lastSync = prefs.getString(SteadlaneApiClient.PREF_LAST_SYNC_STATUS, "").orEmpty()
        val status = if (state.active) {
            buildList {
                add(tr("Follow your ride is active"))
                state.destination.takeIf(String::isNotBlank)?.let(::add)
                if (state.etaMinutes > 0) add("${tr("ETA")} ${state.etaMinutes} min")
            }.joinToString(" · ")
        } else if (lastSync.isNotBlank()) {
            lastSync
        } else {
            tr("No Steadlane ride is active right now.")
        }
        phoneConsoleState.value = phoneConsoleState.value.copy(
            steadlaneRideActive = state.active,
            steadlaneRideStatus = status,
            steadlaneAccountConnected = connected,
            steadlaneAccountEmail = email,
        )
    }

    private fun connectSteadlaneAccount() {
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(4))
        }
        val emailInput = EditText(this).apply {
            hint = tr("Steadlane account email")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setText(SteadlaneApiClient.signedInEmail(this@MainActivity))
            isSingleLine = true
        }
        val passwordInput = EditText(this).apply {
            hint = tr("Password")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            isSingleLine = true
        }
        form.addView(emailInput)
        form.addView(passwordInput, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        android.app.AlertDialog.Builder(this)
            .setTitle(tr("Connect Steadlane account"))
            .setMessage(tr("Your password is only used once to sign in and is never saved or sent to the tablet."))
            .setView(form)
            .setNegativeButton(tr("Cancel"), null)
            .setPositiveButton(tr("Sign in")) { _, _ ->
                val email = emailInput.text.toString().trim()
                val password = passwordInput.text.toString()
                Toast.makeText(this, tr("Connecting to Steadlane…"), Toast.LENGTH_SHORT).show()
                Thread({
                    val result = SteadlaneApiClient.signIn(applicationContext, email, password)
                    runOnUiThread {
                        Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
                        updateSteadlaneRideUi()
                        if (result.ok) syncSteadlaneRideNow()
                    }
                }, "steadlane-signin").start()
            }
            .show()
    }

    private fun syncSteadlaneRideNow() {
        Toast.makeText(this, tr("Checking Steadlane for an active ride…"), Toast.LENGTH_SHORT).show()
        Thread({
            val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            val previous = SteadlaneRideSupport.decodeJson(
                prefs.getString(SteadlaneRideSupport.PREF_STEADLANE_RIDE, "").orEmpty(),
            )
            val result = SteadlaneApiClient.fetchActiveRide(applicationContext, previous)
            runOnUiThread {
                if (result == null) {
                    Toast.makeText(this, tr("Could not reach Steadlane right now."), Toast.LENGTH_LONG).show()
                    return@runOnUiThread
                }
                val applied = SteadlaneApiClient.applySyncResultWithEvents(applicationContext, result, previous.active)
                updateCurrentRiderNameUi()
                updateSteadlaneRideUi()
                if (applied.resetForNewSession) {
                    try {
                        ContextCompat.startForegroundService(
                            this@MainActivity,
                            Intent(this@MainActivity, PixelBridgeService::class.java)
                                .setAction(BridgeProtocol.ACTION_STEADLANE_RESET_TABLET),
                        )
                    } catch (_: Exception) {
                        setPhoneResetStatus("Steadlane ride changed, but the reset could not start. Tap Next passenger.")
                    }
                }
                if (result.message.isNotBlank()) Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
            }
        }, "steadlane-sync").start()
    }

    private fun disconnectSteadlaneAccount() {
        SteadlaneApiClient.signOut(applicationContext)
        updateSteadlaneRideUi()
        Toast.makeText(this, tr("Disconnected from Steadlane."), Toast.LENGTH_SHORT).show()
    }

    private fun editSteadlaneRide() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val current = SteadlaneRideSupport.decodeJson(
            prefs.getString(SteadlaneRideSupport.PREF_STEADLANE_RIDE, "").orEmpty(),
        )
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(4))
        }
        val destInput = EditText(this).apply {
            hint = tr("Destination (optional)")
            setText(current.destination)
            isSingleLine = true
        }
        val etaInput = EditText(this).apply {
            hint = tr("ETA in minutes (optional)")
            inputType = InputType.TYPE_CLASS_NUMBER
            if (current.etaMinutes > 0) setText(current.etaMinutes.toString())
            isSingleLine = true
        }
        val urlInput = EditText(this).apply {
            hint = tr("Steadlane tracking link (https://… optional)")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setText(current.trackingUrl)
            isSingleLine = true
        }
        form.addView(destInput)
        form.addView(etaInput, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        form.addView(urlInput, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        android.app.AlertDialog.Builder(this)
            .setTitle(tr("Steadlane · Follow your ride"))
            .setMessage(tr("Start or update the Follow your ride panel on the passenger tablet."))
            .setView(form)
            .setNegativeButton(tr("Cancel"), null)
            .setPositiveButton(tr("Save")) { _, _ ->
                val rawUrl = urlInput.text.toString().trim()
                val normalizedUrl = if (rawUrl.isBlank()) "" else {
                    SteadlaneRideSupport.normalizeTrackingUrl(rawUrl) ?: run {
                        Toast.makeText(this, tr("Enter a valid https:// tracking link."), Toast.LENGTH_LONG).show()
                        return@setPositiveButton
                    }
                }
                val destination = destInput.text.toString().trim().take(SteadlaneRideSupport.MAX_DESTINATION_CHARS)
                val eta = etaInput.text.toString().trim().toIntOrNull()?.coerceIn(0, 360) ?: 0
                val now = System.currentTimeMillis()
                val next = SteadlaneRideState(
                    active = true,
                    trackingUrl = normalizedUrl,
                    destination = destination,
                    etaMinutes = eta,
                    startedAtMs = if (current.active && current.startedAtMs > 0L) current.startedAtMs else now,
                    lastUpdatedAtMs = now,
                    routePoints = if (current.active) current.routePoints else emptyList(),
                )
                prefs.edit().putString(SteadlaneRideSupport.PREF_STEADLANE_RIDE, SteadlaneRideSupport.encodeJson(next)).apply()
                updateSteadlaneRideUi()
                if (normalizedUrl.isBlank()) {
                    val driverName = prefs.getString("driver_display_name", "").orEmpty()
                    Thread({
                        val shareUrl = SteadlaneApiClient.publishShareLink(
                            applicationContext,
                            bookingId = "",
                            status = "in_progress",
                            driverName = driverName,
                            state = next,
                        )
                        if (!shareUrl.isNullOrBlank()) {
                            prefs.edit().putString(
                                SteadlaneRideSupport.PREF_STEADLANE_RIDE,
                                SteadlaneRideSupport.encodeJson(next.copy(trackingUrl = shareUrl)),
                            ).apply()
                            runOnUiThread { updateSteadlaneRideUi() }
                        }
                    }, "steadlane-publish-share").start()
                }
            }
            .show()
    }

    private fun endSteadlaneRide() {
        SteadlaneApiClient.revokeShareLinkAsync(applicationContext)
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
            .remove(SteadlaneRideSupport.PREF_STEADLANE_RIDE)
            .apply()
        updateSteadlaneRideUi()
    }

    private fun createPhonePairingCode() {
        val nextPin = (100000 + kotlin.random.Random.nextInt(900000)).toString()
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
            .putString("pairing_pin", nextPin)
            .putString("pixel_bridge_status", "Pairing cleared. Restart the bridge and enter the new code on the tablet.")
            .remove("paired_addresses")
            .apply()
        stopService(Intent(this, PixelBridgeService::class.java))
        phoneConsoleState.value = phoneConsoleState.value.copy(
            pairingCode = nextPin,
            bridgeStatus = "The previous tablet pairing was cleared. Start the bridge again, then enter the new code on the tablet.",
        )
        refreshReadinessUi()
    }

    private fun setKaraokeSyncAdjustment(value: Int) {
        val adjustment = (value / 100 * 100).coerceIn(-1_500, 1_500)
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
            .putInt(BridgeProtocol.KARAOKE_SYNC_ADJUSTMENT_MS, adjustment)
            .apply()
        phoneConsoleState.value = phoneConsoleState.value.copy(karaokeSyncAdjustmentMs = adjustment)
    }

    private fun requestBluetoothPermissions(advertise: Boolean) {
        val requested = buildList {
            if (Build.VERSION.SDK_INT >= 31) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_SCAN)
                if (advertise) add(Manifest.permission.BLUETOOTH_ADVERTISE)
            } else if (!advertise) {
                add(if (Build.VERSION.SDK_INT >= 29) Manifest.permission.ACCESS_FINE_LOCATION else Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }.filter { ContextCompat.checkSelfPermission(this@MainActivity, it) != PackageManager.PERMISSION_GRANTED }
        if (requested.isEmpty()) return
        val request = { ActivityCompat.requestPermissions(this, requested.toTypedArray(), 90) }
        if (requested.any { ActivityCompat.shouldShowRequestPermissionRationale(this, it) }) {
            passengerDialogBuilder()
                .setTitle(if (advertise) "Allow nearby devices" else "Allow Bluetooth access")
                .setMessage(if (advertise) {
                    "Ride Companion needs Nearby devices access to connect the phone to the passenger tablet. Passenger request alerts are optional and can be enabled separately."
                } else {
                    "Ride Companion needs Bluetooth permission to reconnect this tablet to your phone."
                })
                .setNegativeButton("Not now", null)
                .setPositiveButton("Continue") { _, _ -> request() }
                .show()
        } else request()
    }

    private fun startPixelBridgeFromSetup() {
        if (!hasBluetoothPermissions(advertise = true)) {
            pendingBridgeStartAfterPermissions = true
            requestBluetoothPermissions(advertise = true)
            return
        }
        startPixelBridge()
    }

    private fun startPixelBridge() {
        if (!hasBluetoothPermissions(advertise = true)) {
            phoneConsoleState.value = phoneConsoleState.value.copy(
                bridgeStatus = "Nearby devices access is needed to start the Bluetooth bridge. Tap Start / retry phone bridge after allowing it.",
            )
            return
        }
        try {
            ContextCompat.startForegroundService(this, Intent(this, PixelBridgeService::class.java))
            val resetStatus = if (getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
                    .getBoolean("auto_reset_enabled", false)
            ) {
                "Ride-end notice reset is on. Keep the phone bridge running during rides."
            } else {
                "Tap Next passenger after the rider exits, or optionally enable ride-end notice reset."
            }
            phoneConsoleState.value = phoneConsoleState.value.copy(
                bridgeStatus = "Starting bridge… Pair the tablet when it appears as connected.",
                accessStatus = if (isNotificationAccessEnabled()) {
                    "Notification access is enabled for BitChord status/artwork sync and optional ride-end reset."
                } else {
                    "Bluetooth bridge and BitChord search/playback can work now. Enable notification access separately for richer playback status, artwork, and optional ride-end reset."
                },
            )
            setPhoneResetStatus(resetStatus)
        } catch (_: Exception) {
            phoneConsoleState.value = phoneConsoleState.value.copy(
                bridgeStatus = "Could not start the phone bridge. Check Nearby devices permission and tap Start / retry again.",
            )
        }
    }

    private fun setAutomaticRideEndReset(enabled: Boolean) {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        if (!enabled) {
            pendingAutoResetEnable = false
            prefs.edit()
                .putBoolean("auto_reset_enabled", false)
                .putBoolean("auto_reset_pending", false)
                .remove("auto_reset_pending_at_ms")
                .apply()
            phoneConsoleState.value = phoneConsoleState.value.copy(automaticResetEnabled = false)
            setPhoneResetStatus("Ride-end notice reset is off. Use Next passenger to reset manually.")
            return
        }

        if (!isNotificationAccessEnabled()) {
            pendingAutoResetEnable = true
            phoneConsoleState.value = phoneConsoleState.value.copy(automaticResetEnabled = false)
            setPhoneResetStatus("Allow notification access, then turn ride-end notice reset on again.")
            explainNotificationAccess()
            return
        }
        if (!hasBluetoothPermissions(advertise = true)) {
            pendingAutoResetEnable = true
            phoneConsoleState.value = phoneConsoleState.value.copy(automaticResetEnabled = false)
            setPhoneResetStatus("Allow the Android permissions to finish enabling ride-end notice reset.")
            requestBluetoothPermissions(advertise = true)
            return
        }

        prefs.edit()
            .putBoolean("auto_reset_enabled", true)
            .putBoolean("auto_reset_pending", false)
            .remove("auto_reset_pending_at_ms")
            .apply()
        try {
            ContextCompat.startForegroundService(this, Intent(this, PixelBridgeService::class.java))
            phoneConsoleState.value = phoneConsoleState.value.copy(automaticResetEnabled = true)
            setPhoneResetStatus("Ride-end notice reset is on. Keep the phone bridge running during rides.")
        } catch (_: Exception) {
            pendingAutoResetEnable = false
            prefs.edit()
                .putBoolean("auto_reset_enabled", false)
                .putBoolean("auto_reset_pending", false)
                .remove("auto_reset_pending_at_ms")
                .apply()
            phoneConsoleState.value = phoneConsoleState.value.copy(automaticResetEnabled = false)
            setPhoneResetStatus("Could not start the phone bridge. Start it, then enable ride-end notice reset again.")
        }
    }

    private fun setPhoneResetStatus(status: String, undoSeconds: Int = 0) {
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
            .putString("tablet_reset_status", status)
            .apply()
        phoneConsoleState.value = phoneConsoleState.value.copy(
            resetStatus = status,
            nextPassengerUndoSeconds = undoSeconds.coerceIn(0, 60),
        )
    }

    private fun passengerRequestAlertsEnabled(): Boolean {
        val permissionGranted = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val notificationManager = getSystemService(android.app.NotificationManager::class.java)
        val requestChannelEnabled = Build.VERSION.SDK_INT < 26 ||
            notificationManager.getNotificationChannel("ride-companion-passenger-requests")?.importance !=
            android.app.NotificationManager.IMPORTANCE_NONE
        return permissionGranted && notificationManager.areNotificationsEnabled() && requestChannelEnabled
    }

    private fun liveUpdatesAllowedNow(): Boolean {
        val manager = getSystemService(NotificationManager::class.java)
        val supported = Build.VERSION.SDK_INT >= 36
        val bridgeChannelImportance = manager.getNotificationChannel("ride-companion-bridge")?.importance
        val notificationsEnabled = manager.areNotificationsEnabled() &&
            bridgeChannelImportance != NotificationManager.IMPORTANCE_NONE
        val bridgeChannelAllowsPromotion =
            bridgeChannelImportance == null || bridgeChannelImportance > NotificationManager.IMPORTANCE_MIN
        return supported && manager.canPostPromotedNotifications() && notificationsEnabled && bridgeChannelAllowsPromotion
    }

    private fun requestPassengerNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_PASSENGER_NOTIFICATIONS)
            return
        }
        try {
            startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
        } catch (_: Exception) {
            phoneConsoleState.value = phoneConsoleState.value.copy(
                passengerNotificationStatus = "Open Android Settings → Apps → Ride Companion → Notifications to allow passenger request alerts.",
            )
        }
    }

    private fun updatePassengerNotificationStatus() {
        val enabled = passengerRequestAlertsEnabled()
        phoneConsoleState.value = phoneConsoleState.value.copy(
            passengerNotificationStatus = if (enabled) {
                "Passenger request alerts are available."
            } else {
                "Comfort requests cannot reach you. Allow request notifications on this phone."
            },
            passengerNotificationLabel = if (enabled) {
                "Manage request notifications"
            } else {
                "Allow request notifications"
            },
        )
        refreshReadinessUi()
    }

    private fun explainNotificationAccess() {
        passengerDialogBuilder()
            .setTitle("Turn on notification access")
            .setMessage("Android manages this access in Settings. Find Ride Companion in the Notification access list and turn on its switch, then return here. Ride Companion checks whether access is enabled automatically. Notification access adds BitChord playback-status/artwork sync and optional ride-end reset; tablet search and song playback do not require it. Ride notice text is checked on this phone and is not stored or sent.")
            .setNegativeButton("Not now") { _, _ ->
                pendingAutoResetEnable = false
            }
            .setPositiveButton("Open notification access") { _, _ ->
                notificationAccessSettingsPending = true
                if (!openNotificationListenerSettings()) {
                    notificationAccessSettingsPending = false
                    phoneConsoleState.value = phoneConsoleState.value.copy(
                        accessStatus = "Android couldn't open Notification access. Open Settings → Notifications → Device & app notifications → Ride Companion, then turn on access.",
                    )
                }
            }
            .show()
    }

    private fun openNotificationListenerSettings(): Boolean {
        // OnePlus may accept the per-app detail intent without bringing Settings to
        // the foreground. Open Android's complete listener list first instead.
        try {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            return true
        } catch (_: Exception) { }

        val detailed = if (Build.VERSION.SDK_INT >= 30) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                ComponentName(this, RideMediaListener::class.java),
            )
        } else null
        if (detailed != null) {
            try {
                startActivity(detailed)
                return true
            } catch (_: Exception) { }
        }
        phoneConsoleState.value = phoneConsoleState.value.copy(
            accessStatus = "Android couldn't open Notification access. Open Settings → Notifications → Device & app notifications → Ride Companion, then turn on access.",
        )
        return false
    }

    private fun updateNotificationAccessUi(enabled: Boolean = isNotificationAccessEnabled()) {
        phoneConsoleState.value = phoneConsoleState.value.copy(
            accessStatus = if (enabled) {
                "Enabled. BitChord status/artwork sync and optional ride-end reset are available."
            } else {
                "Off. Tap Enable notification access, select Ride Companion in Android Settings, and turn on its switch."
            },
            accessLabel = if (enabled) "Manage notification access" else "Enable notification access",
        )
        refreshReadinessUi()
    }

    private fun updateLiveUpdatesUi() {
        val manager = getSystemService(NotificationManager::class.java)
        val supported = Build.VERSION.SDK_INT >= 36
        val bridgeChannelImportance = manager.getNotificationChannel("ride-companion-bridge")?.importance
        val notificationsEnabled = manager.areNotificationsEnabled() &&
            bridgeChannelImportance != NotificationManager.IMPORTANCE_NONE
        val bridgeChannelAllowsPromotion =
            bridgeChannelImportance == null || bridgeChannelImportance > NotificationManager.IMPORTANCE_MIN
        val allowed = liveUpdatesAllowedNow()
        phoneConsoleState.value = phoneConsoleState.value.copy(
            liveUpdateStatus = when {
                !supported -> "Live Updates require Android 16 or later. The regular ongoing notification still works on this phone."
                !notificationsEnabled -> "Ride Companion notifications are off. Enable them in Android settings to show the bridge notification and Live Updates."
                !bridgeChannelAllowsPromotion -> "The bridge notification channel is set to minimum importance. Raise it in Android settings to allow Live Updates."
                allowed -> "Live Updates are on. The ride notification stays at the top of Android. Tap Set name in it to add or change the passenger name at any time."
                liveUpdatePromotionSettingsUnavailable -> "This Android build has no dedicated Live Updates settings page. Check app notification settings; the regular bridge notification remains available."
                else -> "Live Updates are not allowed on this phone. Enable them in Android settings if available; the regular Ride Companion notification remains available."
            },
            liveUpdateLabel = when {
                !supported || !notificationsEnabled || !bridgeChannelAllowsPromotion -> "Open notification settings"
                allowed -> "Manage Live Updates"
                liveUpdatePromotionSettingsUnavailable -> "Open notification settings"
                else -> "Enable Live Updates"
            },
        )
        refreshReadinessUi()
    }

    private fun updateTabletConnectionUi() {
        val status = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            .getString(PixelBridgeService.PREF_TABLET_CONNECTION_STATUS, "")
            .orEmpty()
        phoneConsoleState.value = phoneConsoleState.value.copy(tabletConnectionStatus = status)
        refreshReadinessUi()
    }

    private fun sendTabletStatus() {
        if (!isTablet || phoneTabletPreviewMode) return
        val status = JSONObject()
            .put("action", "tabletStatus")
            .put("batteryLevel", tabletBatteryLevel ?: -1)
            .put("batteryCharging", tabletBatteryCharging == true)
            .put(AppVersionHandshake.KEY_APP_VERSION_NAME, BuildConfig.VERSION_NAME)
            .put(AppVersionHandshake.KEY_APP_VERSION_CODE, BuildConfig.VERSION_CODE)
        tabletBleClient?.send(status.toString().toByteArray(Charsets.UTF_8))
    }

    private fun updateTabletBatteryUi() {
        if (isTablet) return
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val level = prefs.getInt(PixelBridgeService.PREF_TABLET_BATTERY_LEVEL, -1).takeIf { it in 0..100 }
        phoneConsoleState.value = phoneConsoleState.value.copy(
            tabletBatteryLevel = level,
            tabletBatteryCharging = if (level != null) {
                prefs.getBoolean(PixelBridgeService.PREF_TABLET_BATTERY_CHARGING, false)
            } else null,
            tabletBatteryUpdatedAtMs = if (level != null) {
                prefs.getLong(PixelBridgeService.PREF_TABLET_BATTERY_UPDATED_AT_MS, 0L)
            } else 0L,
        )
    }

    private fun migrateLegacySecrets() {
        // Weather no longer uses an API key; remove any old weather provider secret.
        SecureSecretStore.remove(this, "open_meteo_api_key")
        SecureSecretStore.remove(this, "weather_api_key")
        listOf(
            SteadlaneApiClient.PREF_ACCESS_TOKEN,
            SteadlaneApiClient.PREF_REFRESH_TOKEN,
            SteadlaneApiClient.PREF_SUPABASE_KEY,
            SteadlaneApiClient.PREF_SHARE_WRITE_TOKEN,
        ).forEach { key -> SecureSecretStore.get(this, key) }
    }

    private fun refreshReadinessUi() {
        if (isTablet || phoneTabletPreviewMode) return
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val peer = AppVersionHandshake.readPeerVersion(this)
        val updateStatus = ReleaseUpdater.currentStatus(this)
        val bridgeRunning = PixelBridgeService.isRunning()
        val batteryLevel = prefs.getInt(PixelBridgeService.PREF_TABLET_BATTERY_LEVEL, -1).takeIf { it in 0..100 }
        val batteryCharging = if (batteryLevel != null) {
            prefs.getBoolean(PixelBridgeService.PREF_TABLET_BATTERY_CHARGING, false)
        } else null
        val powerManager = getSystemService(android.os.PowerManager::class.java)
        val batteryUnrestricted = Build.VERSION.SDK_INT < 23 ||
            powerManager?.isIgnoringBatteryOptimizations(packageName) == true
        val items = DriverReadiness.items(
            ReadinessInputs(
                bridgeRunning = bridgeRunning,
                tabletConnected = bridgeRunning && prefs.getBoolean(PixelBridgeService.PREF_TABLET_CONNECTED, false),
                bluetoothAllowed = hasBluetoothPermissions(advertise = true),
                requestAlertsAllowed = passengerRequestAlertsEnabled(),
                notificationAccessAllowed = isNotificationAccessEnabled(),
                liveUpdatesAllowed = liveUpdatesAllowedNow(),
                batteryUnrestricted = batteryUnrestricted,
                localVersionName = BuildConfig.VERSION_NAME,
                localVersionCode = BuildConfig.VERSION_CODE,
                remoteVersionName = peer?.name.orEmpty(),
                remoteVersionCode = peer?.code ?: 0,
                updateReadyVersion = if (updateStatus.state == ReleaseUpdater.UpdateState.READY) {
                    updateStatus.versionName
                } else "",
                tabletBatteryLevel = batteryLevel,
                tabletBatteryCharging = batteryCharging,
            ),
        )
        phoneConsoleState.value = phoneConsoleState.value.copy(readinessItems = items)
    }

    private fun handleReadinessAction(action: ReadinessAction) {
        when (action) {
            ReadinessAction.NONE -> Unit
            ReadinessAction.START_BRIDGE -> startPixelBridgeFromSetup()
            ReadinessAction.FIX_BLUETOOTH -> requestBluetoothPermissions(advertise = true)
            ReadinessAction.REQUEST_NOTIFICATIONS -> requestPassengerNotificationPermission()
            ReadinessAction.NOTIFICATION_ACCESS -> explainNotificationAccess()
            ReadinessAction.LIVE_UPDATES -> openLiveUpdateSettings()
            ReadinessAction.BATTERY_SETTINGS -> openBatteryOptimizationSettings()
            ReadinessAction.CHECK_UPDATE -> requestUpdateFromDriverUi()
        }
    }

    private fun openBatteryOptimizationSettings() {
        try {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (_: Exception) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:$packageName"),
                    ),
                )
            } catch (_: Exception) {
                phoneConsoleState.value = phoneConsoleState.value.copy(
                    bridgeStatus = "Android couldn't open battery settings. Open Settings → Apps → Ride Companion → Battery and choose Unrestricted.",
                )
            }
        }
    }

    private fun undoNextPassengerReset() {
        try {
            ContextCompat.startForegroundService(
                this,
                Intent(this, PixelBridgeService::class.java).setAction(BridgeProtocol.ACTION_UNDO_RESET_TABLET),
            )
        } catch (_: Exception) {
            setPhoneResetStatus("Could not undo the reset. Tap Next passenger again if needed.")
        }
    }

    private fun updateCrashLogUi() {
        val hasPhoneReport = CrashLog.read(this).isNotBlank()
        val hasTabletReport = CrashLog.readTablet(this).isNotBlank() || CrashLog.readTabletAutoLog(this).isNotBlank()
        phoneConsoleState.value = phoneConsoleState.value.copy(
            crashLogStatus = when {
                hasPhoneReport && hasTabletReport -> "Saved error reports from this phone and the tablet are ready to share."
                hasPhoneReport -> "A saved error report from this phone is ready to share."
                hasTabletReport -> "A saved error report from the tablet is ready to share."
                else -> "No saved app errors. If Ride Companion closes by itself, the last error is saved here for you to share."
            },
        )
    }

    /** Shows the tablet's Jam QR link on the phone so passengers can scan either screen. */
    private fun updatePhoneMusicQrUi() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val link = validMusicQrLink(prefs.getString(PixelBridgeService.PREF_PHONE_MUSIC_QR_LINK, null).orEmpty())
        val expiresAtMs = prefs.getLong(PixelBridgeService.PREF_PHONE_MUSIC_QR_EXPIRES_AT_MS, 0L)
        val now = System.currentTimeMillis()
        val expired = link.isNotBlank() && expiresAtMs in 1 until now
        phoneMusicQrHandler.removeCallbacksAndMessages(null)
        if (link.isBlank() || expired) {
            phoneMusicQrLink = ""
            phoneMusicQrBitmap = null
            phoneMusicQrImage = null
            phoneConsoleState.value = phoneConsoleState.value.copy(
                musicQr = null,
                musicQrStatus = if (expired) "The music QR has expired. Reset the passenger session on the tablet to create a new one."
                else "The music QR appears here when the tablet's music remote is ready.",
            )
            return
        }
        if (link != phoneMusicQrLink || phoneMusicQrImage == null) {
            val bitmap = runCatching { WifiQrCode.createBitmap(link, size = 600) }.getOrNull()
            phoneMusicQrLink = link
            phoneMusicQrBitmap = bitmap
            phoneMusicQrImage = bitmap?.asImageBitmap()
        }
        phoneConsoleState.value = phoneConsoleState.value.copy(
            musicQr = phoneMusicQrImage,
            musicQrStatus = if (phoneMusicQrImage != null) "Scan this code to open the Jam music remote."
            else "The music-control QR code couldn't be created. Reset the passenger session to try again.",
        )
        if (expiresAtMs > now) phoneMusicQrHandler.postDelayed({ updatePhoneMusicQrUi() }, expiresAtMs - now + 500L)
    }

    private fun shareCrashLog() {
        AutoLog.flush()
        val phoneLog = CrashLog.read(this)
        val phoneAutoLog = AutoLog.snapshot()
        val tabletLog = CrashLog.readTablet(this)
        val tabletAutoLog = CrashLog.readTabletAutoLog(this)
        if (phoneLog.isBlank() && phoneAutoLog.isBlank() && tabletLog.isBlank() && tabletAutoLog.isBlank()) {
            updateCrashLogUi()
            return
        }
        val body = buildString {
            append("Ride Companion ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})\n")
            if (phoneLog.isNotBlank()) append("\n=== Phone crash log ===\n").append(phoneLog.trim()).append('\n')
            if (phoneAutoLog.isNotBlank()) append("\n=== Phone activity log ===\n").append(phoneAutoLog.trim()).append('\n')
            if (tabletLog.isNotBlank()) append("\n=== Tablet crash log (synced to this phone) ===\n").append(tabletLog.trim()).append('\n')
            if (tabletAutoLog.isNotBlank()) append("\n=== Tablet activity log (synced to this phone) ===\n").append(tabletAutoLog.trim()).append('\n')
        }
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Ride Companion crash log")
            putExtra(Intent.EXTRA_TEXT, body)
        }
        try {
            startActivity(Intent.createChooser(share, tr("Share crash log")))
        } catch (_: Exception) {
            phoneConsoleState.value = phoneConsoleState.value.copy(
                crashLogStatus = "Android couldn't open the share sheet. Try again.",
            )
        }
    }

    /** Shares this tablet's own logs when the phone link is not available. */
    private fun shareTabletLogs() {
        AutoLog.flush()
        val crashLog = CrashLog.read(this).trim()
        val autoLog = AutoLog.snapshot().trim()
        if (crashLog.isBlank() && autoLog.isBlank()) {
            Toast.makeText(this, tr("No tablet logs are saved yet."), Toast.LENGTH_SHORT).show()
            return
        }
        val body = buildString {
            append("Ride Companion ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) tablet logs\n")
            if (crashLog.isNotBlank()) append("\n=== Tablet crash log ===\n").append(crashLog).append('\n')
            if (autoLog.isNotBlank()) append("\n=== Tablet activity log ===\n").append(autoLog).append('\n')
        }
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Ride Companion tablet logs")
            putExtra(Intent.EXTRA_TEXT, body)
        }
        try {
            startActivity(Intent.createChooser(share, tr("Share tablet logs")))
        } catch (_: Exception) {
            Toast.makeText(this, tr("Android couldn't open the share sheet. Try again."), Toast.LENGTH_SHORT).show()
        }
    }

    /** Sends the tablet's saved crash log to the phone when the link is ready. */
    private fun syncTabletCrashLog() {
        if (!isTablet || phoneTabletPreviewMode) return
        val log = CrashLog.read(this)
        if (log.isBlank() || log == lastSyncedTabletCrashLog) return
        if (tabletBleClient?.sendCrashLog(log) == true) lastSyncedTabletCrashLog = log
    }

    /**
     * Sends the tablet's background activity log to the phone. A forced sync runs
     * right after a link change; other syncs wait so the link is not flooded.
     */
    private fun syncTabletAutoLog(force: Boolean = false) {
        if (!isTablet || phoneTabletPreviewMode) return
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastAutoLogSyncAttemptAtMs < AUTO_LOG_SYNC_INTERVAL_MS) return
        val log = AutoLog.snapshot()
        if (log.isBlank() || log == lastSyncedTabletAutoLog) return
        lastAutoLogSyncAttemptAtMs = now
        if (tabletBleClient?.sendAutoLog(log) == true) {
            lastSyncedTabletAutoLog = log
        } else {
            AutoLog.logThrottled("autolog-sync-failed", "log", "sync failed (${log.length} chars)", 30_000L)
        }
    }

    private fun openLiveUpdateSettings() {
        val manager = getSystemService(NotificationManager::class.java)
        val bridgeChannelImportance = manager.getNotificationChannel("ride-companion-bridge")?.importance
        val useAppNotificationSettings = Build.VERSION.SDK_INT < 36 ||
            !manager.areNotificationsEnabled() ||
            bridgeChannelImportance == NotificationManager.IMPORTANCE_NONE ||
            bridgeChannelImportance == NotificationManager.IMPORTANCE_MIN
        if (!useAppNotificationSettings) {
            try {
                startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
                )
                liveUpdatePromotionSettingsUnavailable = false
                return
            } catch (_: Exception) {
                // Some device builds do not expose the dedicated promotion settings page.
                liveUpdatePromotionSettingsUnavailable = true
            }
        }

        try {
            startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
            )
        } catch (_: Exception) {
            phoneConsoleState.value = phoneConsoleState.value.copy(
                liveUpdateStatus = "Android couldn't open notification settings. Open Settings → Apps → Ride Companion → Notifications.",
                liveUpdateLabel = "Open notification settings",
            )
        }
    }

    /** Opens the passenger name dialog when Set name / Change name is tapped in the ride notification. */
    private fun handleEditRiderNameIntent(intent: Intent?) {
        if (intent?.action != PixelBridgeService.ACTION_EDIT_RIDER_NAME) return
        intent.action = null
        if (isTablet) return
        showPassengerNameDialog()
    }

    private fun showPassengerNameDialog() {
        if (isFinishing || isDestroyed || riderNameDialog?.isShowing == true) return
        val current = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            .getString("current_rider_name", "")
            .orEmpty()
        val input = EditText(this).apply {
            hint = tr("Passenger first name")
            contentDescription = hint
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_VARIATION_PERSON_NAME or
                InputType.TYPE_TEXT_FLAG_CAP_WORDS
            imeOptions = EditorInfo.IME_ACTION_DONE
            filters = arrayOf(InputFilter.LengthFilter(96))
            isSingleLine = true
            setText(current)
            setSelection(text.length)
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(4))
            addView(input, LinearLayout.LayoutParams(-1, -2))
        }
        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle(tr("Passenger first name"))
            .setView(container)
            .setNegativeButton(tr("Cancel"), null)
            .setPositiveButton(tr("Save"), null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val raw = input.text.toString().trim()
                if (PassengerName.normalizeFirstName(raw) == null) {
                    input.error = tr("Enter a passenger first name with at least two letters.")
                    return@setOnClickListener
                }
                val service = Intent(this, PixelBridgeService::class.java)
                    .setAction(PixelBridgeService.ACTION_SET_RIDER_NAME)
                    .putExtra(PixelBridgeService.EXTRA_SUBMITTED_RIDER_NAME, raw)
                try {
                    ContextCompat.startForegroundService(this, service)
                } catch (_: Exception) {
                    Toast.makeText(this, tr("Could not reach the phone bridge. Start it and try again."), Toast.LENGTH_LONG).show()
                }
                dialog.dismiss()
            }
        }
        dialog.setOnDismissListener { riderNameDialog = null }
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId != EditorInfo.IME_ACTION_DONE) return@setOnEditorActionListener false
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE)?.performClick()
            true
        }
        riderNameDialog = dialog
        dialog.show()
    }

    private fun updateCurrentRiderNameUi() {
        val riderName = PassengerName.normalizeFirstName(
            getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
                .getString("current_rider_name", "").orEmpty()
        ).orEmpty()
        phoneConsoleState.value = phoneConsoleState.value.copy(currentRiderName = riderName)
    }

    private fun hasBluetoothPermissions(advertise: Boolean): Boolean {
        val required = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 31) {
            required += Manifest.permission.BLUETOOTH_CONNECT
            required += Manifest.permission.BLUETOOTH_SCAN
            if (advertise) required += Manifest.permission.BLUETOOTH_ADVERTISE
        } else if (!advertise) {
            required += if (Build.VERSION.SDK_INT >= 29) Manifest.permission.ACCESS_FINE_LOCATION else Manifest.permission.ACCESS_COARSE_LOCATION
        }
        return required.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }
    }

    private data class DriverProfileField(
        val key: String,
        val label: String,
        val help: String,
        val maxChars: Int = MAX_DRIVER_PROFILE_FIELD_CHARS,
        val multiline: Boolean = true,
        val inputType: Int = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,
        val defaultValue: String = "",
        val includeInSummary: Boolean = true,
    )

    private data class DriverProfileSection(
        val key: String,
        val title: String,
        val description: String,
        val fields: List<DriverProfileField>,
    )

    private fun bindEditorField(block: LinearLayout, input: EditText, counter: TextView) {
        input.id = View.generateViewId()
        block.getChildAt(0).labelFor = input.id
        val guidance = block.getChildAt(1)
        fun focusChanged(active: Boolean) {
            guidance.visibility = if (active) View.VISIBLE else View.GONE
            counter.visibility = guidance.visibility
        }
        focusChanged(input.hasFocus())
        input.setOnFocusChangeListener { _, focused -> focusChanged(focused) }
        input.minimumHeight = dp(52)
    }

    private fun editPixelDriverProfile() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val sections = listOf(
            DriverProfileSection(
                key = "welcome",
                title = "Welcome",
                description = "Your name and greeting are the first things riders see.",
                fields = listOf(
                    DriverProfileField(
                        key = "driver_display_name",
                        label = "Display name",
                        help = "Use the name you want riders to see.",
                        maxChars = 80,
                        multiline = false,
                        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS,
                        defaultValue = "Your driver",
                    ),
                    DriverProfileField(
                        key = "driver_note",
                        label = "Welcome or helpful note",
                        help = "Write a sentence or a longer introduction. Up to 1,000 characters.",
                        defaultValue = "Happy to help with bags or a local recommendation.",
                    ),
                ),
            ),
            DriverProfileSection(
                key = "about",
                title = "About me",
                description = "Add personal details you’re comfortable sharing with riders.",
                fields = listOf(
                    DriverProfileField("driver_favorite", "Local favorite", "A place, meal, or spot you like.", defaultValue = "Add a favorite spot"),
                    DriverProfileField("driver_hometown", "Hometown", "City, region, or a longer hometown note."),
                    DriverProfileField("driver_favorite_food", "Favorite food", "Add a dish or a little story about it."),
                    DriverProfileField("driver_hobby", "Favorite hobby", "Tell riders what you enjoy doing."),
                    DriverProfileField("driver_favorite_team", "Favorite team or sport", "Share a team, sport, or season you follow."),
                ),
            ),
            DriverProfileSection(
                key = "conversation",
                title = "Conversation starters",
                description = "Give riders something easy to ask about, or share what your tips support.",
                fields = listOf(
                    DriverProfileField("driver_ask_about", "Ask me about", "A topic, interest, or experience you enjoy talking about."),
                    DriverProfileField("driver_tip_goal", "My tips go towards", "Describe the goal that tips help you reach."),
                ),
            ),
            DriverProfileSection(
                key = "tipping",
                title = "Tipping options",
                description = "Add handles, emails, phone numbers, or links so riders can tip easily.",
                fields = TipMethod.entries.map { method ->
                    DriverProfileField(
                        key = method.prefKey,
                        label = method.label,
                        help = method.hint,
                        maxChars = 160,
                        multiline = false,
                    )
                },
            ),
            DriverProfileSection(
                key = "weather",
                title = "Local weather",
                description = "Weather is shown on the tablet. The phone uses its location automatically with MET Norway; no API key or paid plan is needed.",
                fields = listOf(
                    DriverProfileField(
                        key = "weather_city",
                        label = "Weather city (optional)",
                        help = "Leave blank to use this phone's location automatically. Enter a city to override it, such as Cincinnati, OH.",
                        maxChars = 120,
                        multiline = false,
                        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,
                    ),
                ),
            ),
        )
        val summaries = mutableMapOf<String, TextView>()

        fun sectionSummary(section: DriverProfileSection): String {
            val values = if (section.key == "weather") {
                val weatherValues = mutableListOf<String>()
                val city = prefs.getString("weather_city", "").orEmpty().trim()
                if (prefs.getBoolean("weather_auto_location", true)) {
                    weatherValues += "Uses phone location automatically"
                } else if (city.isNotBlank()) {
                    weatherValues += city
                } else {
                    weatherValues += "Weather city not set"
                }
                weatherValues
            } else {
                section.fields.filter { it.includeInSummary }
                    .mapNotNull { field -> prefs.getString(field.key, null)?.trim()?.takeIf(String::isNotBlank) }
                    .toMutableList()
            }
            val joined = values.joinToString(" · ")
            return when {
                joined.isBlank() -> "Add details when you’re ready."
                joined.length <= 180 -> joined
                else -> joined.take(177).trimEnd() + "…"
            }
        }

        fun editSection(section: DriverProfileSection) {
            val form = column().apply { setPadding(dp(4), dp(4), dp(4), dp(8)) }
            val inputs = mutableMapOf<String, EditText>()
            var profilePhotoPreview: ImageView? = null
            if (section.key == "about") {
                val photoBlock = column().apply {
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                    background = roundedBackground(PAGE, 14, LINE)
                }
                photoBlock.addView(text("Profile photo", 15f, INK, bold = true))
                photoBlock.addView(text("Choose a picture to show riders on the tablet. It saves as soon as you choose it. To include backed-up photos, allow Photo Picker in Google Photos > Photos settings > Apps & devices > Google Photos access.", 13f, MUTED).apply {
                    setPadding(0, dp(3), 0, dp(9))
                })
                val photoRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val photoFrame = FrameLayout(this).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(backgroundColor(0xFFE6ECE7.toInt()))
                        setStroke(dp(1), backgroundColor(LINE))
                    }
                    clipToOutline = true
                }
                val placeholder = TextView(this).apply {
                    text = "Add\nphoto"
                    textSize = scaled(13f)
                    gravity = Gravity.CENTER
                    setTextColor(MUTED)
                    contentDescription = "No profile photo selected"
                }
                val preview = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(backgroundColor(0xFFE6ECE7.toInt()))
                        setStroke(dp(1), backgroundColor(LINE))
                    }
                    clipToOutline = true
                    visibility = View.GONE
                    contentDescription = "Driver profile photo preview"
                }
                profilePhotoPreview = preview
                driverProfileEditorPhotoView = preview
                driverProfileEditorPhotoPlaceholder = placeholder
                photoFrame.addView(placeholder, FrameLayout.LayoutParams(-1, -1))
                photoFrame.addView(preview, FrameLayout.LayoutParams(-1, -1))
                photoRow.addView(photoFrame, LinearLayout.LayoutParams(dp(80), dp(80)))
                photoRow.addView(text("Sent to the paired tablet when the bridge is connected.", 13f, MUTED).apply {
                    setPadding(dp(12), 0, 0, 0)
                }, LinearLayout.LayoutParams(0, -2, 1f))
                photoBlock.addView(photoRow)
                val photoActions = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                }
                photoActions.addView(secondaryButton("Choose photo") { choosePassengerProfilePhoto() },
                    LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(5); topMargin = dp(10) })
                photoActions.addView(secondaryButton("Remove photo") { removePassengerProfilePhoto() },
                    LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(5); topMargin = dp(10) })
                photoBlock.addView(photoActions)
                photoBlock.addView(secondaryButton("Manage photo sources") { managePhotoSources() },
                    LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(7) })
                form.addView(photoBlock, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
                refreshDriverProfileEditorPhoto()
            }
            section.fields.forEachIndexed { index, field ->
                val fieldBlock = column().apply {
                    setPadding(dp(12), dp(10), dp(12), dp(12))
                    background = roundedBackground(PAGE, 14, LINE)
                }
                fieldBlock.addView(text(field.label, 15f, INK, bold = true))
                fieldBlock.addView(text(field.help, 13f, MUTED).apply {
                    setPadding(0, dp(3), 0, dp(8))
                })
                val input = EditText(this).apply {
                    setSingleLine(!field.multiline)
                    inputType = if (field.multiline) {
                        field.inputType or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    } else field.inputType
                    val initialValue = if (
                        field.key == "weather_city" && prefs.getBoolean("weather_auto_location", true)
                    ) {
                        ""
                    } else {
                        prefs.getString(field.key, field.defaultValue).orEmpty()
                    }
                    setText(initialValue)
                    hint = field.label
                    textSize = scaled(16f)
                    filters = arrayOf(android.text.InputFilter.LengthFilter(field.maxChars))
                    PassengerDisplaySettings.styleTextInput(this@MainActivity, this, radiusDp = 12)
                    if (field.multiline) {
                        minLines = 3
                        maxLines = 6
                        gravity = Gravity.TOP or Gravity.START
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                    } else {
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(12), 0, dp(12), 0)
                    }
                }
                inputs[field.key] = input
                fieldBlock.addView(input, LinearLayout.LayoutParams(-1, -2))
                val characterCount = text("${input.text.length} / ${field.maxChars}", 13f, MUTED).apply {
                    gravity = Gravity.END
                    contentDescription = "${input.text.length} of ${field.maxChars} characters"
                }
                input.addTextChangedListener(object : android.text.TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        val currentLength = s?.length ?: 0
                        characterCount.text = "$currentLength / ${field.maxChars}"
                        characterCount.contentDescription = "$currentLength of ${field.maxChars} characters"
                    }
                    override fun afterTextChanged(s: android.text.Editable?) = Unit
                })
                bindEditorField(fieldBlock, input, characterCount)
                fieldBlock.addView(characterCount, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
                form.addView(fieldBlock, LinearLayout.LayoutParams(-1, -2).apply {
                    if (index > 0) topMargin = dp(10)
                })
            }
            val editorScroll = ScrollView(this).apply {
                isFillViewport = false
                clipToPadding = false
                addView(form)
                layoutParams = ViewGroup.LayoutParams(
                    -1,
                    dp((resources.configuration.screenHeightDp * 0.44f).toInt().coerceAtLeast(160)),
                )
            }
            fun saveSection() {
                val previousWeatherCity = if (section.key == "weather") {
                    prefs.getString("weather_city", "").orEmpty().trim()
                } else ""
                val previousWeatherAuto = if (section.key == "weather") {
                    prefs.getBoolean("weather_auto_location", true)
                } else true
                val changes = prefs.edit()
                section.fields.forEach { field ->
                    val value = inputs[field.key]?.text?.toString()?.trim().orEmpty()
                    val storedValue = value.ifBlank { field.defaultValue }
                    changes.putString(field.key, storedValue)
                }
                if (section.key == "weather") {
                    val newCity = inputs["weather_city"]?.text?.toString()?.trim().orEmpty()
                    val useAutoLocation = newCity.isBlank()
                    changes.putBoolean("weather_auto_location", useAutoLocation)
                    if (useAutoLocation) {
                        changes.remove("weather_city")
                        changes.remove("weather_latitude")
                        changes.remove("weather_longitude")
                        changes.remove("weather_location_area")
                    }
                }
                changes.apply()
                summaries[section.key]?.text = sectionSummary(section)
                if (section.key == "weather") {
                    val cityChanged = prefs.getString("weather_city", "").orEmpty().trim() != previousWeatherCity
                    val autoChanged = prefs.getBoolean("weather_auto_location", true) != previousWeatherAuto
                    if (cityChanged || autoChanged) {
                        clearStoredWeather(prefs)
                        weatherAreaValue = ""
                        weatherSummaryValue = ""
                        weatherTipValue = ""
                        weatherForecastDays = emptyList()
                        weatherForecastHours = emptyList()
                        weatherView?.text = weatherCardText()
                        weatherCardView?.visibility = View.GONE
                        weatherTipView?.text = ""
                        weatherTipView?.visibility = View.GONE
                    }
                    refreshLocalWeather()
                }
                Toast.makeText(this, "${section.title} saved.", Toast.LENGTH_SHORT).show()
            }

            val editor: android.app.AlertDialog
            if (section.key == "about") {
                var aboutDialog: android.app.AlertDialog? = null
                val aboutContent = column().apply {
                    setPadding(dp(16), dp(4), dp(16), dp(12))
                    addView(text(section.description, 13f, MUTED))
                    editorScroll.layoutParams = LinearLayout.LayoutParams(
                        -1,
                        dp((resources.configuration.screenHeightDp * 0.36f).toInt().coerceAtLeast(150)),
                    ).apply { topMargin = dp(8) }
                    addView(editorScroll)
                    val actions = LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.HORIZONTAL
                    }
                    actions.addView(secondaryButton("Cancel") { aboutDialog?.dismiss() },
                        LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(6) })
                    actions.addView(primaryButton("Save About me") {
                        saveSection()
                        aboutDialog?.dismiss()
                    }, LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginStart = dp(6) })
                    addView(actions, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
                }
                val aboutDialogInstance = passengerDialogBuilder()
                    .setTitle(section.title)
                    .setView(aboutContent)
                    .create()
                aboutDialog = aboutDialogInstance
                aboutDialogInstance.show()
                aboutDialogInstance.window?.setLayout(
                    minOf(dp(560), resources.displayMetrics.widthPixels - dp(32)),
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
                editor = aboutDialogInstance
            } else {
                editor = passengerDialogBuilder()
                    .setTitle(section.title)
                    .setMessage(section.description)
                    .setView(editorScroll)
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Save section") { _, _ -> saveSection() }
                    .show()
            }
            if (profilePhotoPreview != null) {
                editor.setOnDismissListener {
                    if (driverProfileEditorPhotoView === profilePhotoPreview) {
                        driverProfileEditorPhotoView = null
                        driverProfileEditorPhotoPlaceholder = null
                    }
                }
            }
            editor.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }

        val dashboard = column().apply { setPadding(dp(4), dp(4), dp(4), dp(8)) }
        sections.forEachIndexed { index, section ->
            val card = column().apply {
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = roundedBackground(PAGE, 16, LINE)
            }
            card.addView(text(section.title, 17f, INK, bold = true))
            card.addView(text(section.description, 12f, MUTED).apply {
                setPadding(0, dp(3), 0, dp(7))
            })
            val summary = text(sectionSummary(section), 13f, MUTED).apply {
                maxLines = 3
                contentDescription = "${section.title}: ${sectionSummary(section)}"
            }
            summaries[section.key] = summary
            card.addView(summary)
            card.addView(secondaryButton("Edit details") { editSection(section) },
                LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) })
            dashboard.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
                if (index > 0) topMargin = dp(9)
            })
        }
        val dashboardScroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            addView(dashboard)
        }
        val dialog = passengerDialogBuilder()
            .setTitle("Passenger profile settings")
            .setMessage("Choose a section to update. Longer profile fields allow up to 1,000 characters.")
            .setView(dashboardScroll)
            .setNegativeButton("Done", null)
            .create()
        dialog.show()
    }

    private fun resetTabletFromPixel() {
        if (!hasBluetoothPermissions(advertise = true)) {
            requestBluetoothPermissions(advertise = true)
            setPhoneResetStatus("Allow Nearby devices, then tap Next passenger again.")
            return
        }
        setPhoneResetStatus("Preparing the next-passenger reset…")
        try {
            ContextCompat.startForegroundService(
                this,
                Intent(this, PixelBridgeService::class.java).setAction(BridgeProtocol.ACTION_RESET_TABLET),
            )
        } catch (_: Exception) {
            setPhoneResetStatus("Could not reach the phone bridge. Start it and try again.")
        }
    }

    private fun editPixelMusicPicks() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val defaultLabels = listOf("Road trip", "Relaxed", "Throwbacks")
        val defaultQueries = listOf("road trip playlist", "relaxing music", "throwback hits")
        val summaries = mutableMapOf<Int, TextView>()

        fun pickSummary(index: Int): String {
            val label = prefs.getString("music_pick_${index}_label", defaultLabels[index - 1]).orEmpty().trim()
            val query = prefs.getString("music_pick_${index}_query", defaultQueries[index - 1]).orEmpty().trim()
            return if (label.isBlank() || query.isBlank()) {
                "Hidden from riders until both fields are filled in."
            } else {
                "Button: $label\nBitChord search: $query"
            }
        }

        fun editPick(index: Int) {
            val form = column().apply { setPadding(dp(4), dp(4), dp(4), dp(8)) }
            fun field(label: String, help: String, key: String, limit: Int, fallback: String): EditText {
                val fieldBlock = column().apply {
                    setPadding(dp(12), dp(10), dp(12), dp(12))
                    background = roundedBackground(PAGE, 14, LINE)
                }
                fieldBlock.addView(text(label, 15f, INK, bold = true))
                fieldBlock.addView(text(help, 13f, MUTED).apply { setPadding(0, dp(3), 0, dp(8)) })
                val input = EditText(this).apply {
                    setSingleLine(true)
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                    setText(prefs.getString(key, fallback).orEmpty())
                    hint = label
                    textSize = scaled(16f)
                    filters = arrayOf(android.text.InputFilter.LengthFilter(limit))
                    PassengerDisplaySettings.styleTextInput(this@MainActivity, this, radiusDp = 12)
                    setPadding(dp(12), 0, dp(12), 0)
                }
                fieldBlock.addView(input, LinearLayout.LayoutParams(-1, -2))
                val characterCount = text("${input.text.length} / $limit", 13f, MUTED).apply { gravity = Gravity.END }
                input.addTextChangedListener(object : android.text.TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        characterCount.text = "${s?.length ?: 0} / $limit"
                    }
                    override fun afterTextChanged(s: android.text.Editable?) = Unit
                })
                bindEditorField(fieldBlock, input, characterCount)
                fieldBlock.addView(characterCount, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
                form.addView(fieldBlock)
                return input
            }

            val label = field("Button name", "Short text shown to riders.", "music_pick_${index}_label", 18, defaultLabels[index - 1])
            val query = field("BitChord search", "The search Ride Companion sends when a rider taps this pick.", "music_pick_${index}_query", 36, defaultQueries[index - 1])
            form.addView(secondaryButton("Restore original pick") {
                label.setText(defaultLabels[index - 1])
                query.setText(defaultQueries[index - 1])
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
            val editor = passengerDialogBuilder()
                .setTitle("Edit pick $index")
                .setMessage("Set the passenger button and the search it opens.")
                .setView(ScrollView(this).apply { addView(form) })
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save pick") { _, _ ->
                    prefs.edit()
                        .putString("music_pick_${index}_label", label.text.toString().trim())
                        .putString("music_pick_${index}_query", query.text.toString().trim())
                        .apply()
                    summaries[index]?.text = pickSummary(index)
                }
                .show()
            editor.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }

        val dashboard = column().apply { setPadding(dp(4), dp(4), dp(4), dp(8)) }
        (1..3).forEachIndexed { offset, index ->
            val card = column().apply {
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = roundedBackground(PAGE, 16, LINE)
            }
            card.addView(text("Pick $index", 17f, INK, bold = true))
            card.addView(text("A saved BitChord search for riders.", 13f, MUTED).apply {
                setPadding(0, dp(3), 0, dp(7))
            })
            val summary = text(pickSummary(index), 14f, MUTED).apply { maxLines = 3 }
            summaries[index] = summary
            card.addView(summary)
            card.addView(secondaryButton("Edit pick") { editPick(index) },
                LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) })
            dashboard.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
                if (offset > 0) topMargin = dp(9)
            })
        }
        passengerDialogBuilder()
            .setTitle("Quick BitChord picks")
            .setMessage("Choose a pick to update. Riders tap it to search BitChord, then choose a result to play.")
            .setView(ScrollView(this).apply { isFillViewport = true; addView(dashboard) })
            .setNegativeButton("Done", null)
            .show()
    }

    private fun editPixelLocalGuide() {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val summaries = mutableMapOf<Int, TextView>()

        fun recommendationSummary(index: Int): String {
            val title = prefs.getString("local_pick_${index}_title", "").orEmpty().trim()
            val note = prefs.getString("local_pick_${index}_note", "").orEmpty().trim()
            return when {
                title.isBlank() -> "Hidden from riders. Add a title to show this recommendation."
                note.isBlank() -> title
                else -> "$title\n$note"
            }
        }

        fun editRecommendation(index: Int) {
            val form = column().apply { setPadding(dp(4), dp(4), dp(4), dp(8)) }
            fun field(label: String, help: String, key: String, limit: Int): EditText {
                val fieldBlock = column().apply {
                    setPadding(dp(12), dp(10), dp(12), dp(12))
                    background = roundedBackground(PAGE, 14, LINE)
                }
                fieldBlock.addView(text(label, 15f, INK, bold = true))
                fieldBlock.addView(text(help, 13f, MUTED).apply { setPadding(0, dp(3), 0, dp(8)) })
                val input = EditText(this).apply {
                    setSingleLine(true)
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                    setText(prefs.getString(key, "").orEmpty())
                    hint = label
                    textSize = scaled(16f)
                    filters = arrayOf(android.text.InputFilter.LengthFilter(limit))
                    PassengerDisplaySettings.styleTextInput(this@MainActivity, this, radiusDp = 12)
                    setPadding(dp(12), 0, dp(12), 0)
                }
                fieldBlock.addView(input, LinearLayout.LayoutParams(-1, -2))
                val counter = text("${input.text.length} / $limit", 13f, MUTED).apply { gravity = Gravity.END }
                input.addTextChangedListener(object : android.text.TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        counter.text = "${s?.length ?: 0} / $limit"
                    }
                    override fun afterTextChanged(s: android.text.Editable?) = Unit
                })
                bindEditorField(fieldBlock, input, counter)
                fieldBlock.addView(counter, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
                form.addView(fieldBlock)
                return input
            }

            val title = field("Place or tip", "Name a local place or useful suggestion.", "local_pick_${index}_title", 28)
            val note = field("Short detail", "One short note shown below the title.", "local_pick_${index}_note", 60)
            val editor = passengerDialogBuilder()
                .setTitle("Edit recommendation ${index - 1}")
                .setMessage("Add a place or tip riders may find useful.")
                .setView(ScrollView(this).apply { addView(form) })
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save recommendation") { _, _ ->
                    prefs.edit()
                        .putString("local_pick_${index}_title", title.text.toString().trim())
                        .putString("local_pick_${index}_note", note.text.toString().trim())
                        .apply()
                    summaries[index]?.text = recommendationSummary(index)
                }
                .show()
            editor.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }

        val dashboard = column().apply { setPadding(dp(4), dp(4), dp(4), dp(8)) }
        (2..3).forEachIndexed { offset, index ->
            val card = column().apply {
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = roundedBackground(PAGE, 16, LINE)
            }
            card.addView(text("Recommendation ${index - 1}", 17f, INK, bold = true))
            card.addView(text("Optional local help for riders.", 13f, MUTED).apply {
                setPadding(0, dp(3), 0, dp(7))
            })
            val summary = text(recommendationSummary(index), 14f, MUTED).apply { maxLines = 3 }
            summaries[index] = summary
            card.addView(summary)
            card.addView(secondaryButton("Edit details") { editRecommendation(index) },
                LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) })
            dashboard.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
                if (offset > 0) topMargin = dp(9)
            })
        }
        passengerDialogBuilder()
            .setTitle("Local recommendations")
            .setMessage("Choose a recommendation to update. Leave its title blank to hide it from riders.")
            .setView(ScrollView(this).apply { isFillViewport = true; addView(dashboard) })
            .setNegativeButton("Done", null)
            .show()
    }

    private fun refreshLocalWeather(requestLocationPermission: Boolean = true) {
        if (localWeatherRefreshInFlight) return
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val providerFresh = prefs.getString("weather_provider", "") == WeatherClient.PROVIDER_ID
        val storedUpdatedAt = prefs.getLong("weather_updated_at", 0L)
        val storedExpiresAt = prefs.getLong("weather_expires_at", 0L)
        if (providerFresh && !WeatherClient.shouldAutoRefresh(storedUpdatedAt, storedExpiresAt)) {
            phoneConsoleState.value = phoneConsoleState.value.copy(
                weatherStatus = "${phoneWeatherStatusText(prefs)} · Up to date",
            )
            return
        }
        val autoLocation = prefs.getBoolean("weather_auto_location", true)
        val city = prefs.getString("weather_city", "").orEmpty().trim()
        if (!autoLocation && city.isBlank()) {
            phoneConsoleState.value = phoneConsoleState.value.copy(
                weatherStatus = "Enter a weather city or clear it to use this phone's location automatically.",
            )
            return
        }
        val locationAllowed = WeatherLocationResolver.hasLocationPermission(this)
        if (autoLocation && !locationAllowed) {
            if (requestLocationPermission) {
                phoneConsoleState.value = phoneConsoleState.value.copy(
                    weatherStatus = "Allow location access so weather can follow this phone automatically.",
                )
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION),
                    REQUEST_WEATHER_LOCATION,
                )
                return
            }
            if (city.isBlank()) {
                phoneConsoleState.value = phoneConsoleState.value.copy(
                    weatherStatus = "Location permission wasn't granted. Allow location for automatic weather, or enter a city in the weather profile.",
                )
                return
            }
        }
        val useLocation = autoLocation && locationAllowed
        phoneConsoleState.value = phoneConsoleState.value.copy(
            weatherStatus = if (useLocation) "Finding your location for weather…" else "Refreshing weather for $city…",
        )
        localWeatherRefreshInFlight = true
        try {
            weatherExecutor.execute {
                try {
                    val current = if (useLocation) {
                        val coordinates = WeatherLocationResolver.currentCoordinates(this@MainActivity)
                        if (coordinates != null) {
                            val areaHint = WeatherLocationResolver.resolveAreaName(this@MainActivity, coordinates)
                                .ifBlank { "Current location" }
                            prefs.edit()
                                .putString("weather_latitude", coordinates.latitude.toString())
                                .putString("weather_longitude", coordinates.longitude.toString())
                                .putString("weather_location_area", areaHint)
                                .apply()
                            WeatherClient.forecastForCoordinates(
                                coordinates.latitude,
                                coordinates.longitude,
                                areaHint,
                            )
                        } else if (city.isNotBlank()) {
                            val place = WeatherLocationResolver.geocodeCity(this@MainActivity, city)
                            WeatherClient.forecastForCoordinates(place.latitude, place.longitude, place.area)
                        } else {
                            throw java.io.IOException("Location isn't available. Turn on Location and try again, or enter a city in the weather profile.")
                        }
                    } else {
                        val place = WeatherLocationResolver.geocodeCity(this@MainActivity, city)
                        WeatherClient.forecastForCoordinates(place.latitude, place.longitude, place.area)
                    }
                    val area = current.optString("area")
                    val summary = current.optString("summary")
                    val tip = current.optString("tip")
                    val updatedAt = current.optLong("updatedAt", System.currentTimeMillis())
                    val forecastJson = WeatherClient.encodeForecast(current.optJSONArray("forecast"))
                    val forecastDays = WeatherClient.parseForecastDays(forecastJson)
                    val hourlyJson = WeatherClient.encodeHourly(current.optJSONArray("hourly"))
                    val forecastHours = WeatherClient.parseForecastHours(hourlyJson)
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
                    runOnUiThread {
                        weatherAreaValue = area
                        weatherSummaryValue = summary
                        weatherTipValue = tip
                        weatherForecastDays = forecastDays
                        weatherForecastHours = forecastHours
                        weatherView?.text = weatherCardText()
                        weatherCardView?.visibility = if (summary.isBlank()) View.GONE else View.VISIBLE
                        weatherTipView?.text = tr(tip)
                        weatherTipView?.visibility = if (tip.isBlank()) View.GONE else View.VISIBLE
                        scheduleWeatherExpiry(updatedAt)
                        phoneConsoleState.value = phoneConsoleState.value.copy(
                            weatherStatus = "$area · $summary · Updated now",
                        )
                    }
                } catch (error: Exception) {
                    runOnUiThread {
                        phoneConsoleState.value = phoneConsoleState.value.copy(
                            weatherStatus = "Weather unavailable: ${error.message ?: "try again later"}",
                        )
                    }
                } finally {
                    localWeatherRefreshInFlight = false
                }
            }
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            localWeatherRefreshInFlight = false
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CAMERA_PRESENCE) {
            pendingPresencePermission = false
            val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
                .putBoolean(PRESENCE_DETECTION_ENABLED, granted)
                .apply()
            presenceDetectionSwitch?.isChecked = granted
            presenceDetectionStatus?.text = tr(if (granted) "Presence detection is on." else "Camera permission wasn't granted. Presence detection is off.")
            return
        }
        if (requestCode == REQUEST_WEATHER_LOCATION) {
            refreshLocalWeather(requestLocationPermission = false)
            return
        }
        if (requestCode == REQUEST_PASSENGER_NOTIFICATIONS) {
            updatePassengerNotificationStatus()
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                phoneConsoleState.value = phoneConsoleState.value.copy(
                    passengerNotificationStatus = "Comfort requests cannot reach you. Allow request notifications on this phone.",
                )
            }
            refreshReadinessUi()
            return
        }
        if (requestCode != 90) return
        if (isTablet && hasBluetoothPermissions(advertise = false)) tabletBleClient?.connectSaved()
        if (!isTablet && pendingAutoResetEnable) {
            if (hasBluetoothPermissions(advertise = true)) {
                pendingAutoResetEnable = false
                setAutomaticRideEndReset(true)
            } else {
                pendingAutoResetEnable = false
                phoneConsoleState.value = phoneConsoleState.value.copy(automaticResetEnabled = false)
                setPhoneResetStatus("The required permission was not granted. Ride-end notice reset remains off.")
            }
        }
        if (!isTablet && pendingBridgeStartAfterPermissions) {
            pendingBridgeStartAfterPermissions = false
            if (!hasBluetoothPermissions(advertise = true)) {
                phoneConsoleState.value = phoneConsoleState.value.copy(
                    bridgeStatus = "Nearby devices permission was not granted. Allow it, then tap Start / retry phone bridge again.",
                )
            } else startPixelBridge()
        }
        refreshReadinessUi()
    }

    private fun isNotificationAccessEnabled(): Boolean {
        val expected = ComponentName(this, RideMediaListener::class.java)
        if (Build.VERSION.SDK_INT >= 27) {
            return getSystemService(android.app.NotificationManager::class.java)
                .isNotificationListenerAccessGranted(expected)
        }
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        return enabled.split(':').any { flattened -> ComponentName.unflattenFromString(flattened) == expected }
    }

    override fun onDestroy() {
        if (!isTablet) {
            getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
                .unregisterOnSharedPreferenceChangeListener(weatherPrefsListener)
        }
        holidayEffectView = null
        dismissPassengerDialogs()
        mediaPopup?.dismiss()
        resetCompletionHandler.removeCallbacksAndMessages(null)
        catalogTimeoutHandler.removeCallbacksAndMessages(null)
        requestTimeoutHandler.removeCallbacksAndMessages(null)
        idleHandler.removeCallbacksAndMessages(null)
        nightDisplayHandler.removeCallbacksAndMessages(null)
        weatherExpiryHandler.removeCallbacksAndMessages(null)
        phoneMusicQrHandler.removeCallbacksAndMessages(null)
        passengerMusicRemoteHandler.removeCallbacksAndMessages(null)
        passengerMusicRemoteClient?.close()
        passengerMusicRemoteClient = null
        passengerMusicRemoteQr = null
        passengerMusicRemoteQrImage = null
        tabletBleClient?.close()
        if (!weatherExecutor.isShutdown) weatherExecutor.shutdownNow()
        if (!adMediaAuditExecutor.isShutdown) adMediaAuditExecutor.shutdownNow()
        if (!profileImageExecutor.isShutdown) profileImageExecutor.shutdownNow()
        if (!catalogArtworkExecutor.isShutdown) catalogArtworkExecutor.shutdownNow()
        if (!trackArtworkExecutor.isShutdown) trackArtworkExecutor.shutdownNow()
        currentTrackArtworkBitmap?.let {
            currentTrackArtworkBitmap = null
            renderTrackArtworkViews()
            it.recycle()
        }
        super.onDestroy()
    }

    private fun timePickerTheme() = if (PassengerDisplaySettings.isNightMode(this)) {
        android.R.style.Theme_Material_Dialog_Alert
    } else android.R.style.Theme_Material_Light_Dialog_Alert

    private fun dismissPassengerDialogs() {
        val dialogs = passengerDialogs.keys.toList()
        passengerDialogs.clear()
        dialogs.forEach { if (it.isShowing) it.dismiss() }
    }

    private fun passengerDialogBuilder(): android.app.AlertDialog.Builder =
        object : android.app.AlertDialog.Builder(this@MainActivity, timePickerTheme()) {
            override fun create(): android.app.AlertDialog = super.create().also {
                if (isTablet) passengerDialogs[it] = Unit
            }
        }

    private fun sectionHeading(title: String, subtitle: String): View = column().apply {
        addView(text(title, 19f, INK, bold = true))
        addView(text(subtitle, 14f, MUTED).apply { setPadding(0, dp(3), 0, 0) })
    }

    private fun panel() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(19), dp(18), dp(19), dp(19))
        background = roundedBackground(Color.WHITE, 22, LINE)
        elevation = dp(1).toFloat()
        stateListAnimator = null
    }

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun text(value: String, size: Float, tint: Int, bold: Boolean = false): TextView = TextView(this).apply {
        text = tr(value)
        textSize = scaled(size)
        tag = size
        setTextColor(color(tint))
        if (bold) setTypeface(typeface, Typeface.BOLD)
        includeFontPadding = true
    }

    private fun primaryButton(label: String, onClick: () -> Unit) = Button(this).apply {
        text = tr(label)
        setAllCaps(false)
        textSize = scaled(15f)
        tag = 15f
        RideButtonStyle.apply(this@MainActivity, this, RideButtonStyle.Variant.PRIMARY)
        setOnClickListener { onClick() }
    }

    private fun secondaryButton(label: String, onClick: () -> Unit) = Button(this).apply {
        text = tr(label)
        setAllCaps(false)
        textSize = scaled(13f)
        tag = 13f
        RideButtonStyle.apply(this@MainActivity, this, RideButtonStyle.Variant.SECONDARY)
        setOnClickListener { onClick() }
    }

    private fun choiceButton(label: String) = Button(this).apply {
        text = tr(label)
        setAllCaps(false)
        textSize = scaled(13f)
        tag = 13f
        RideButtonStyle.apply(this@MainActivity, this, RideButtonStyle.Variant.SECONDARY)
        setPadding(dp(12), 0, dp(12), 0)
    }

    private fun playerButton(icon: Int, description: String, onClick: () -> Unit) = ImageButton(this).apply {
        contentDescription = tr(description)
        setImageResource(icon)
        setColorFilter(Color.WHITE)
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        setPadding(dp(17), dp(17), dp(17), dp(17))
        background = RideButtonStyle.surface(this@MainActivity, MUSIC_CONTROL, MUSIC_BORDER, radiusDp = 36, rippleColor = 0x44FFFFFF)
        elevation = dp(3).toFloat()
        stateListAnimator = null
        isFocusable = true
        isClickable = true
        isEnabled = false
        setOnClickListener { onClick() }
    }

    private fun transportCell(
        button: ImageButton,
        label: String,
        sizeDp: Int,
        labelView: TextView? = null,
    ) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        addView(button, LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)))
        addView(labelView ?: text(label, 12f, Color.rgb(220, 231, 221), bold = true).apply {
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, dp(24)).apply { topMargin = dp(4) })
    }

    private fun roundedBackground(fill: Int, radiusDp: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(backgroundColor(fill))
        cornerRadius = dp(radiusDp).toFloat()
        if (stroke != null) setStroke(dp(1), backgroundColor(stroke))
    }

    private fun panelParams(top: Int = 14) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }

    private fun scaled(size: Float) = size * PassengerDisplaySettings.textScale(this)
    private fun updateSettingsStatusText(status: ReleaseUpdater.UpdateStatus = ReleaseUpdater.currentStatus(this)): String =
        when (status.state) {
            ReleaseUpdater.UpdateState.CHECKING -> tr("Checking for updates…")
            ReleaseUpdater.UpdateState.DOWNLOADING -> "${tr("Downloading version")} ${status.versionName}…"
            ReleaseUpdater.UpdateState.READY -> "${tr("Version ready to install:")} ${status.versionName}"
            ReleaseUpdater.UpdateState.UP_TO_DATE ->
                "${tr("Ride Companion is up to date.")} ${tr("Installed version:")} ${BuildConfig.VERSION_NAME}"
            ReleaseUpdater.UpdateState.FAILED -> tr("Couldn't check for updates. Connect to the internet and try again.")
            ReleaseUpdater.UpdateState.IDLE -> "${tr("Installed version:")} ${BuildConfig.VERSION_NAME}"
        }

    private fun updateSettingsActionLabel(status: ReleaseUpdater.UpdateStatus = ReleaseUpdater.currentStatus(this)): String =
        tr(if (status.state == ReleaseUpdater.UpdateState.READY) "Install update" else "Check for update")

    private fun updateAppUpdateUi() {
        val status = ReleaseUpdater.currentStatus(this)
        phoneConsoleState.value = phoneConsoleState.value.copy(
            updateStatus = updateSettingsStatusText(status),
            updateActionLabel = updateSettingsActionLabel(status),
            updateActionEnabled = status.state != ReleaseUpdater.UpdateState.CHECKING &&
                status.state != ReleaseUpdater.UpdateState.DOWNLOADING,
        )
        refreshReadinessUi()
    }

    /** Starts an update check, or opens the install screen when a downloaded update is ready. */
    private fun requestUpdateFromDriverUi() {
        val pendingInstall = ReleaseUpdater.requestUpdateFromSettings(this)
        if (pendingInstall != null) {
            startActivity(pendingInstall)
        }
        refreshUpdateSettingsUi()
    }

    private fun refreshUpdateSettingsUi() {
        val status = ReleaseUpdater.currentStatus(this)
        updateStatusLabel?.text = updateSettingsStatusText(status)
        updateActionButton?.let { button ->
            button.text = updateSettingsActionLabel(status)
            button.isEnabled = status.state != ReleaseUpdater.UpdateState.CHECKING &&
                status.state != ReleaseUpdater.UpdateState.DOWNLOADING
        }
        updateAppUpdateUi()
    }

    private fun tr(value: String) = PassengerStrings.translate(this, value)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun color(value: Int) = PassengerDisplaySettings.textColor(this, value)
    private fun backgroundColor(value: Int) = PassengerDisplaySettings.backgroundColor(this, value)

    companion object {
        private const val TAG = "RideCompanionProfile"
        private const val PREVIEW_CANVAS_WIDTH_DP = 1024
        private const val PREVIEW_CANVAS_HEIGHT_DP = 640
        private const val MAX_PREVIEW_ZOOM = 3f
        private const val MAX_CATALOG_ARTWORK_BASE64_CHARS = 4_000_000
        private const val MAX_CATALOG_ARTWORK_BYTES = 3_000_000
        private const val REQUEST_AD_MEDIA = 91
        private const val REQUEST_PASSENGER_NOTIFICATIONS = 92
        private const val REQUEST_DRIVER_PHOTO = 94
        private const val REQUEST_PROFILE_PHOTO = 95
        private const val PREF_DRIVER_PHOTO_URI = "tablet_driver_photo_uri"
        private const val PREF_DRIVER_PROFILE_PHOTO_DATA = "driver_profile_photo_data"
        private const val PREF_DRIVER_PROFILE_PHOTO_REMOVED = "driver_profile_photo_removed"
        private const val MAX_PROFILE_PHOTO_BASE64_CHARS = 128 * 1_024
        private const val MAX_PROFILE_PHOTO_BYTES = 96 * 1_024
        private const val MAX_PROFILE_PHOTO_EDGE_PX = 480
        private const val MAX_EXPRESSIVE_ARTWORK_ITEMS = 50
        private const val REMOTE_PROTOCOL_VERSION = 1
        private const val PREF_WEB_MUSIC_ENABLED = "browser_music_enabled"
        private const val PREF_CAR_JAM_MODE = "browser_music_car_jam"
        private const val REMOTE_MUSIC_PAGE_SIZE = 8
        private const val MAX_REMOTE_CATALOG_ARTWORK_ITEMS = 32
        private const val MAX_REMOTE_MEDIA_ID_CHARS = 2_048
        private const val MAX_REMOTE_COMMAND_ID_CHARS = 64
        private const val MAX_REMOTE_COMMAND_HISTORY = 128
        private const val MAX_REMOTE_TEXT_CHARS = 180
        private const val MAX_REMOTE_SUBTITLE_CHARS = 220
        private const val MAX_REMOTE_TYPE_CHARS = 32
        private const val MAX_REMOTE_MESSAGE_CHARS = 240
        private const val MAX_REMOTE_ARTWORK_TOTAL_CHARS = 48 * 1_024
        private const val REMOTE_ARTWORK_MAX_EDGE_PX = 112
        private const val REMOTE_ARTWORK_JPEG_QUALITY = 68
        private const val REMOTE_STATE_DEBOUNCE_MS = 220L
        private const val UI_REFRESH_LOG_INTERVAL_MS = 5_000L
        private const val AUTO_LOG_SYNC_INTERVAL_MS = 15_000L
        private const val MAX_PENDING_CATALOG_ARTWORK_TASKS = 128
        private const val MAX_AD_MEDIA_ITEMS = 60
        private const val MAX_DRIVER_PROFILE_FIELD_CHARS = 1_000
        private const val DEVELOPER_PIN_HASH_KEY = "tablet_driver_pin_hash"
        private const val RECENT_SEARCHES_KEY = "music_recent_searches"
        private const val MAX_MUSIC_SEARCH_LENGTH = 80
        private const val MAX_PENDING_QUEUE_REQUESTS = 8
        private const val QUEUE_REQUEST_TIMEOUT_MS = 15_000L
        private const val QUEUE_FEEDBACK_DURATION_MS = 6_000L
        // Fill the passenger search with several small Bluetooth pages. Keeping
        // each page small leaves room for album-art bytes in the bridge packet.
        private const val INITIAL_SEARCH_RESULT_COUNT = 12
        private const val PREF_AUTO_NIGHT_DIM = "auto_night_dim_enabled"
        private const val PREF_APPEARANCE = "passenger_appearance"
        private const val PREF_NIGHT_START = "night_start_minute"
        private const val PREF_NIGHT_END = "night_end_minute"
        private const val PREF_NIGHT_BRIGHTNESS = "night_brightness"
        private const val DISPLAY_DEFAULTS_KEY = "driver_display_defaults_v1"
        private val DISPLAY_KEYS = listOf(
            "passenger_brightness", "passenger_text_scale_level", "large_passenger_text",
            PREF_AUTO_NIGHT_DIM, PREF_APPEARANCE, PREF_NIGHT_START, PREF_NIGHT_END, PREF_NIGHT_BRIGHTNESS,
        )
        private const val PRESENCE_DETECTION_ENABLED = "presence_detection_enabled"
        private const val PREF_PASSENGER_APP_YOUTUBE_ENABLED = "passenger_app_youtube_enabled"
        private const val PREF_PASSENGER_APP_WEATHER_ENABLED = "passenger_app_weather_enabled"
        private const val NIGHT_DISPLAY_CHECK_MS = 60_000L
        private const val NIGHT_PHOTO_ALPHA = 0.72f
        private const val REQUEST_CAMERA_PRESENCE = 93
        private const val REQUEST_WEATHER_LOCATION = 96
        private const val DEFAULT_PASSENGER_LANGUAGE = "en"
        private val DRIVER_PROFILE_KEYS = listOf(
            "driver_hometown",
            "driver_favorite_food",
            "driver_hobby",
            "driver_favorite_team",
            "driver_ask_about",
            "driver_tip_goal",
            "driver_tip_venmo",
            "driver_tip_cashapp",
            "driver_tip_zelle",
            "driver_tip_paypal",
            "driver_tip_other",
        )
        private const val PAGE = 0xFFF6F4EE.toInt()
        private const val INK = 0xFF1C312B.toInt()
        private const val MUTED = 0xFF5D6B63.toInt()
        private const val GREEN = 0xFF2D5945.toInt()
        private const val PROFILE_BLUE = 0xFF202EAA.toInt()
        private const val PROFILE_BLUE_LIGHT = 0xFF354ACB.toInt()
        private const val SOFT_GREEN = 0xFFEDF2EB.toInt()
        private const val MUSIC_CARD = 0xFF203B30.toInt()
        private const val MUSIC_CONTROL = 0xFF3D654D.toInt()
        private const val MUSIC_BORDER = 0xFF53705D.toInt()
        private const val ANDROID_AUTO_BAR = 0xFF111619.toInt()
        private const val ANDROID_AUTO_WIDGET = 0xFF252D31.toInt()
        private const val ANDROID_AUTO_ART_TILE = 0xFF39464B.toInt()
        private const val ANDROID_AUTO_BORDER = 0xFF3D494E.toInt()
        private const val ANDROID_AUTO_DIVIDER = 0xFF394449.toInt()
        private const val ANDROID_AUTO_TEXT = 0xFFF4F7F8.toInt()
        private const val ANDROID_AUTO_MUTED = 0xFFB7C1C4.toInt()
        private const val ANDROID_AUTO_ACCENT = 0xFFB5E2BE.toInt()
        private const val ANDROID_AUTO_SELECTED = 0x3348A55F
        private const val LINE = 0xFFE8E6DE.toInt()
        private const val CATALOG_BORDER = 0xFFCCD5CC.toInt()
        private const val REQUEST_ACK_TIMEOUT_MS = 7_000L
        private const val PREF_LAST_RIDER_REQUEST_ID = "tablet_last_rider_request_id"
        private const val PREF_LAST_DRIVER_REPLY_TEXT = "tablet_last_driver_reply_text"
        private const val PREF_LAST_TABLET_RESET_COMMAND_ID = "tablet_last_reset_command_id"
        internal const val PREF_PENDING_TABLET_RESET_COMMAND_ID = "tablet_pending_reset_command_id"
        internal const val PREF_APPLIED_TABLET_RESET_COMMAND_ID = "tablet_applied_reset_command_id"
        private const val PREF_COMPLETED_TABLET_RESET_COMMAND_IDS = "tablet_completed_reset_command_ids"
        private const val RESET_COMPLETION_RETRY_DELAY_MS = 1_000L
        private const val RESET_COMPLETION_MAX_RETRIES = 3
        private const val MAX_DRIVER_REPLY_LENGTH = 500
    }
}
