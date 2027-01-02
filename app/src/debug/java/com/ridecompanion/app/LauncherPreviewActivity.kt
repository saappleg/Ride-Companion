package com.ridecompanion.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.ridecompanion.app.ui.expressive.PassengerComfortActions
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
import com.ridecompanion.app.ui.expressive.PassengerCompactNavigationBar
import com.ridecompanion.app.ui.expressive.PassengerCompactNowPlayingBar
import com.ridecompanion.app.ui.expressive.PassengerGamesLobby
import com.ridecompanion.app.ui.expressive.PassengerGamesCopy
import com.ridecompanion.app.ui.expressive.PassengerHomeActions
import com.ridecompanion.app.ui.expressive.PassengerHomeScreen
import com.ridecompanion.app.ui.expressive.PassengerHomeUiState
import com.ridecompanion.app.ui.expressive.PassengerInfoActions
import com.ridecompanion.app.ui.expressive.PassengerInfoScreen
import com.ridecompanion.app.ui.expressive.PassengerInfoUiState
import com.ridecompanion.app.ui.expressive.PassengerKaraokeActions
import com.ridecompanion.app.ui.expressive.PassengerKaraokeCopy
import com.ridecompanion.app.ui.expressive.PassengerKaraokeOverlay
import com.ridecompanion.app.ui.expressive.PassengerLocalRecommendation
import com.ridecompanion.app.ui.expressive.PassengerMediaSidePanel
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
import com.ridecompanion.app.ui.expressive.PassengerWeatherDetail
import com.ridecompanion.app.ui.expressive.PassengerWeatherUi
import com.ridecompanion.app.ui.expressive.PassengerWelcomeOverlay
import com.ridecompanion.app.ui.expressive.PassengerWifiScreen
import com.ridecompanion.app.ui.expressive.PassengerWifiUiState
import com.ridecompanion.app.ui.expressive.PhoneConsoleCopy
import com.ridecompanion.app.ui.expressive.PhoneDriverConsole
import com.ridecompanion.app.ui.expressive.PhoneDriverConsoleActions
import com.ridecompanion.app.ui.expressive.PhoneDriverConsoleState
import com.ridecompanion.app.ui.expressive.RideCompanionExpressiveTheme
import com.ridecompanion.app.ui.expressive.PassengerComfortChoice as ComfortChoice
import org.json.JSONObject

/** Fictional, debug-only passenger screens used for cloud emulator screenshots. */
class LauncherPreviewActivity : ComponentActivity() {
    private var previewWifiQr: android.graphics.Bitmap? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val screen = intent.getStringExtra(EXTRA_SCREEN).orEmpty().lowercase()
        if (screen == "rest") {
            startActivity(Intent(this, RestModeActivity::class.java))
            finish()
            return
        }
        if (screen == "wifi") {
            val payload = requireNotNull(WifiQrCode.validate("Ride Guest", "preview-only").payload)
            previewWifiQr = WifiQrCode.createBitmap(payload)
        }
        val isDark = intent.getBooleanExtra(EXTRA_DARK, false)
        val textScale = intent.getFloatExtra(EXTRA_TEXT_SCALE, 1f).coerceIn(0.85f, 1.8f)
        val offline = intent.getBooleanExtra(EXTRA_OFFLINE, false)
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).edit()
            .putString("passenger_language", intent.getStringExtra(EXTRA_LANGUAGE)?.takeIf { it == "es" } ?: "en")
            .apply()
        val copy = PassengerScreenCopy { key -> PassengerStrings.translate(this, key) }

        setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * textScale)) {
                RideCompanionExpressiveTheme(isDark = isDark) {
                    Surface(color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
                        BoxWithConstraints(Modifier.fillMaxSize().padding(8.dp)) {
                            val compact = maxWidth < 900.dp || maxHeight < 520.dp || (maxWidth < 1120.dp && textScale >= 1.4f)
                            val dock = dockState(isDark, offline, compact)
                            val railCopy = railCopy()
                            if (screen == "driver" || screen == "driver-connect") {
                                PhoneDriverConsole(
                                    driverState(),
                                    PhoneConsoleCopy { key -> PassengerStrings.translate(this@LauncherPreviewActivity, key) },
                                    driverActions(),
                                    Modifier.fillMaxSize(),
                                    initialSection = if (screen == "driver-connect") "CONNECT" else "OVERVIEW",
                                )
                            } else if (screen == "wifi") {
                                PassengerWifiScreen(
                                    PassengerWifiUiState("Ride Guest", "preview-only", requireNotNull(previewWifiQr).asImageBitmap()),
                                    copy,
                                    onClose = { finish() },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else if (screen == "karaoke") {
                                PreviewPage(screen, isDark, offline, textScale, copy, Modifier.fillMaxSize())
                            } else if (compact) {
                                Column(Modifier.fillMaxSize()) {
                                    Box(Modifier.weight(1f).fillMaxWidth()) {
                                        PreviewPage(screen, isDark, offline, textScale, copy, Modifier.fillMaxSize())
                                    }
                                    if (screen != "now-playing") {
                                        PassengerCompactNowPlayingBar(
                                            state = dock,
                                            copy = dockCopy(),
                                            actions = dockActions(),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        PassengerCompactNavigationBar(
                                            state = PassengerSideRailState(tabFor(screen), !offline),
                                            copy = railCopy,
                                            onTabSelected = {},
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            } else {
                                Row(Modifier.fillMaxSize()) {
                                    PassengerSideRail(
                                        state = PassengerSideRailState(tabFor(screen), !offline),
                                        copy = railCopy,
                                        enabledWebApps = emptySet(),
                                        onTabSelected = {},
                                        onWebAppSelected = {},
                                        onDriverSettingsSelected = {},
                                        modifier = Modifier.fillMaxHeight(),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Box(Modifier.weight(1f).fillMaxHeight()) {
                                        PreviewPage(screen, isDark, offline, textScale, copy, Modifier.fillMaxSize())
                                    }
                                    if (screen != "now-playing") {
                                        Spacer(Modifier.width(8.dp))
                                        PassengerMediaSidePanel(
                                            state = dock,
                                            copy = dockCopy(),
                                            actions = dockActions(),
                                            modifier = Modifier.width(216.dp).fillMaxHeight(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun driverState() = PhoneDriverConsoleState(
        pairingCode = "428615",
        accessStatus = "Notification access is ready.",
        accessLabel = "Manage notifications",
        bridgeStatus = "Phone bridge is running and the tablet is connected.",
        passengerNotificationStatus = "Passenger requests can notify you.",
        passengerNotificationLabel = "Notifications ready",
        resetStatus = "Last passenger reset completed.",
        automaticResetEnabled = true,
        weatherStatus = "Cincinnati · 68° · Updated just now",
        currentRiderName = "Sam",
        liveUpdateStatus = "Ride status is available.",
        liveUpdateLabel = "Manage Live Updates",
    )

    private fun driverActions() = PhoneDriverConsoleActions(
        onPreviewTablet = {}, onNotificationAccess = {}, onLiveUpdateSettings = {}, onStartBridge = {},
        onCreatePairingCode = {}, onRequestNotifications = {}, onAutomaticResetChanged = {},
        onNextPassenger = {}, onEditProfile = {}, onEditMusicPicks = {}, onEditLocalGuide = {}, onRefreshWeather = {},
        onKaraokeSyncAdjustmentChanged = {}, onResetKaraokeSyncAdjustment = {},
    )

    @androidx.compose.runtime.Composable
    private fun PreviewPage(
        screen: String,
        isDark: Boolean,
        offline: Boolean,
        textScale: Float,
        copy: PassengerScreenCopy,
        modifier: Modifier,
    ) {
        when (screen) {
            "music" -> PassengerMusicScreen(musicState(offline), copy, musicActions(), modifier)
            "comfort" -> PassengerComfortScreen(comfortState(offline), copy, comfortActions(), modifier)
            "karaoke" -> PassengerKaraokeOverlay(
                title = "Golden Hour", artist = "JVKE", snapshot = karaokeSnapshot(), isNightMode = isDark,
                controlsEnabled = true, isPlaying = true, copy = karaokeCopy(), actions = karaokeActions(), modifier = modifier,
            )
            "games" -> PassengerGamesLobby(
                copy = PassengerGamesCopy.from(this), onTrivia = {}, onBrainBreak = {}, onWordScramble = {},
                onMemoryMatch = {}, onFindDifferences = {}, onHighScores = {}, modifier = modifier, textScale = textScale,
            )
            "info" -> PassengerInfoScreen(infoState(), copy, infoActions(), modifier)
            "welcome" -> PassengerWelcomeOverlay("Sam", copy, onContinue = {}, modifier = modifier)
            "now-playing" -> PassengerMediaSidePanel(dockState(isDark, offline, compact = false), dockCopy(), dockActions(), modifier)
            else -> PassengerHomeScreen(
                homeState(offline),
                copy,
                PassengerHomeActions(
                    onOpenTab = {}, onSearchQuickPick = {}, onOpenRestMode = {}, onOpenWifi = {},
                    onOpenKaraoke = {}, onToggleAdsPaused = {}, onQuickComfortRequest = {},
                ),
                modifier,
            )
        }
    }

    private fun homeState(offline: Boolean) = PassengerHomeUiState(
        driverName = "Jordan",
        welcomeNote = "Happy to help with bags or local tips.",
        riderName = "Sam",
        musicConnected = !offline,
        quickPicks = listOf(PassengerQuickPick("Road trip", "road trip"), PassengerQuickPick("Relaxed", "relaxed")),
        localRecommendations = listOf(
            PassengerLocalRecommendation("Findlay Market", "A Cincinnati favorite for food and local shops."),
        ),
        weather = PassengerWeatherUi("Cincinnati", "Partly cloudy", "68°", "A light jacket may feel comfortable."),
        phoneConnected = !offline,
        wifiAvailable = true,
    )

    private fun musicState(offline: Boolean) = PassengerMusicUiState(
        phoneConnected = !offline,
        bitChordReady = !offline,
        query = "road trip",
        category = PassengerMusicCategory.SONGS,
        categoryLabels = PassengerMusicCategory.entries.associateWith { it.name.lowercase().replaceFirstChar(Char::uppercase) },
        nowPlaying = PassengerNowPlayingUi("Golden Hour", "JVKE", true, controlsEnabled = !offline),
        results = if (offline) emptyList() else listOf(
            PassengerMusicItem("demo-song-1", "Golden Hour", "JVKE · this is what ____ feels like", "Song", playable = true),
            PassengerMusicItem("demo-album-2", "Harry's House", "Harry Styles · 2022", "Album", browsable = true),
            PassengerMusicItem("demo-song-3", "Sunroof", "Nicky Youre, dazy · 2022", "Song", playable = true),
        ),
        resultCountLabel = "3 results",
        quickPicks = listOf(PassengerQuickPick("Road trip", "road trip"), PassengerQuickPick("Relaxed", "relaxed")),
    )

    private fun musicActions() = PassengerMusicActions(
        onQueryChanged = {}, onSearch = {}, onCategorySelected = {}, onBrowse = {}, onBrowseBack = {},
        onLoadMore = {}, onSelectItem = {}, onTogglePlayback = {}, onPrevious = {}, onNext = {},
        onSearchQuickPick = {}, onRetrySearch = {},
    )

    private fun comfortState(offline: Boolean) = PassengerComfortUiState(
        requests = listOf(
            ComfortChoice("cooler", "Cooler"), ComfortChoice("warmer", "Warmer"),
            ComfortChoice("charger", "Charger"), ComfortChoice("quiet", "Quiet ride"),
            ComfortChoice("stop", "Request a stop"),
        ),
        preferenceGroups = listOf(
            PassengerPreferenceGroup("music", "Music volume", listOf(ComfortChoice("low", "Lower"), ComfortChoice("good", "Just right"))),
        ),
        statusKey = if (offline) "Requests are temporarily unavailable" else "Driver notified of your request.",
        driverReply = if (offline) null else "I'll lower the music now.",
        phoneConnected = !offline,
        wifiAvailable = true,
    )

    private fun comfortActions() = PassengerComfortActions(
        onQuickRequest = {}, onPreferenceSelected = { _, _ -> }, onSendPreferences = {},
        onClearChoices = {}, onOpenWifi = {},
    )

    private fun infoState() = PassengerInfoUiState(
        driverName = "Jordan",
        driverNote = "Welcome aboard. I am happy to help with bags and local recommendations.",
        profileFacts = listOf(PassengerProfileFact("Local favorite", "Findlay Market"), PassengerProfileFact("On the road", "Cincinnati since 2018")),
        localRecommendations = listOf(PassengerLocalRecommendation("Findlay Market", "Food stalls, produce and locally owned shops.")),
        weather = PassengerWeatherDetail("Cincinnati", "Partly cloudy", "68°", "A light jacket may feel comfortable.", "Updated just now", "MET Norway", "Conditions can change."),
        display = PassengerDisplayUiState("English", "Dark", 70f, "Default", true),
    )

    private fun infoActions() = PassengerInfoActions(
        onToggleLanguage = {}, onToggleNightMode = {}, onBrightnessChanged = {},
        onBrightnessChangeFinished = {}, onChangeTextSize = {},
    )

    private fun dockState(isDark: Boolean, offline: Boolean, compact: Boolean) = PassengerDockState(
        media = PassengerDockMediaState(
            title = "Golden Hour",
            artist = "JVKE",
            isPlaying = !offline,
            controlsEnabled = !offline,
        ),
        isNightMode = isDark,
        languageCode = "en",
        compact = compact,
        remoteStatus = if (offline) "Remote is unavailable" else "Connected to the ride remote",
        remoteHint = "Scan with your phone to request a song.",
        phoneConnected = !offline,
    )

    private fun railCopy() = PassengerSideRailCopy(
        tabLabels = mapOf(
            PassengerDockTab.HOME to "Home",
            PassengerDockTab.MUSIC to "Music",
            PassengerDockTab.COMFORT to "Comfort",
            PassengerDockTab.FUN to "Games",
            PassengerDockTab.INFO to "Info",
        ),
        navigationDescription = "Passenger sections",
        bluetoothLabel = "Phone",
        connectedLabel = "Connected",
        disconnectedLabel = "Not connected",
        currentTimeLabel = "Current time",
        appLauncherDescription = "Open passenger apps",
        driverSettingsLabel = "Driver settings",
        emptyAppLauncherMessage = "No websites are enabled.",
        appLabels = mapOf(PassengerWebApp.YOUTUBE to "YouTube", PassengerWebApp.WEATHER to "Weather"),
    )

    private fun tabFor(screen: String) = when (screen) {
        "music" -> PassengerDockTab.MUSIC
        "comfort" -> PassengerDockTab.COMFORT
        "games" -> PassengerDockTab.FUN
        "info" -> PassengerDockTab.INFO
        else -> PassengerDockTab.HOME
    }

    private fun karaokeSnapshot() = KaraokeLyrics.parseSegment(
        JSONObject(
            """{"kind":"karaoke","track":1,"positionMs":15400,"isPlaying":true,"available":true,"lineIndex":1,"lines":[{"index":0,"timeMs":12000,"endMs":15000,"text":"It was just two lovers"},{"index":1,"timeMs":15000,"endMs":18000,"text":"Sittin' in the car"},{"index":2,"timeMs":18000,"endMs":22000,"text":"Listening to 'BLOSSOM'"}]}""",
        ),
        sampledAtElapsedRealtimeMs = android.os.SystemClock.elapsedRealtime(),
    ) ?: KaraokeSnapshot()

    override fun onDestroy() {
        previewWifiQr?.takeUnless { it.isRecycled }?.recycle()
        previewWifiQr = null
        super.onDestroy()
    }

    private fun karaokeCopy() = PassengerKaraokeCopy(
        heading = "KARAOKE", closeDescription = "Close karaoke", loading = "Looking for synced lyrics…",
        unavailable = "Synced lyrics are not available for this song.", setupHint = "Lyrics are provided by BitChord on the driver's phone.",
        reconnect = "Reconnect the phone to resume lyrics.", retryLabel = "Try again", lineSynced = "Line synced",
        wordSynced = "Word synced", instrumental = "Instrumental break", lyricsStartSoon = "Lyrics start soon",
        nextUp = "NEXT UP", previousDescription = "Previous track", playDescription = "Play", pauseDescription = "Pause",
        nextDescription = "Next track",
    )

    private fun dockCopy() = PassengerDockCopy(
        nowPlayingDescription = "Now playing", openMediaControlsDescription = "Open music controls",
        previousTrackDescription = "Previous track", playDescription = "Play", pauseDescription = "Pause",
        nextTrackDescription = "Next track", brightnessNightDescription = "Adjust brightness", brightnessShortLabel = "Light",
        textSizeDescription = "Change text size", textSizeShortLabel = "Text", languageDescription = "Change language",
        languageShortLabel = "Language", restModeDescription = "Rest mode", restModeShortLabel = "Rest",
        moreControlsDescription = "More music controls", emptyTrackTitle = "Nothing playing yet", emptyTrackArtist = "Choose a song",
        karaokeLabel = "Karaoke", karaokeHint = "Read lyrics as the song plays", remoteTitle = "Music remote",
        remotePrompt = "Scan to request music", remoteOfflineHint = "Remote is unavailable", musicOfflineLabel = "Music is temporarily unavailable",
        offlineHint = "Try games or rest while we reconnect.",
    )

    private fun dockActions() = PassengerDockActions(
        onOpenMediaControls = {}, onOpenKaraoke = {}, onPrevious = {}, onTogglePlayback = {}, onNext = {},
        onBrightnessNight = {}, onTextSize = {}, onLanguage = {}, onRestMode = {},
    )

    private fun karaokeActions() = PassengerKaraokeActions(
        onClose = {}, onRetry = {}, onPrevious = {}, onTogglePlayback = {}, onNext = {},
    )

    companion object {
        const val EXTRA_SCREEN = "preview_screen"
        const val EXTRA_DARK = "preview_dark"
        const val EXTRA_TEXT_SCALE = "preview_text_scale"
        const val EXTRA_OFFLINE = "preview_offline"
        const val EXTRA_LANGUAGE = "preview_language"
    }
}
