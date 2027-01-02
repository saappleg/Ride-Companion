package com.ridecompanion.app.ui.expressive

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.Image
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Resolves passenger-facing copy through the app's existing English/Spanish string table. */
fun interface PassengerScreenCopy {
    fun text(key: String): String
}

enum class PassengerTab { HOME, MUSIC, COMFORT, FUN, INFO }

data class PassengerSteadlaneRideUi(
    val active: Boolean = false,
    val destination: String = "",
    val etaMinutes: Int = 0,
    val elapsedLabel: String = "",
    val progress: Float = 0.1f,
    val trackingUrl: String = "",
    val routePoints: List<Pair<Double, Double>> = emptyList(),
)

data class PassengerHomeUiState(
    val driverName: String = "",
    val welcomeNote: String = "",
    val riderName: String = "",
    val musicConnected: Boolean = false,
    val quietMode: Boolean = false,
    val adsPaused: Boolean = false,
    val quickPicks: List<PassengerQuickPick> = emptyList(),
    val localRecommendations: List<PassengerLocalRecommendation> = emptyList(),
    val weather: PassengerWeatherUi? = null,
    val phoneConnected: Boolean = true,
    val wifiAvailable: Boolean = true,
    val quickRequestsSending: Boolean = false,
    val steadlaneRide: PassengerSteadlaneRideUi = PassengerSteadlaneRideUi(),
)

data class PassengerQuickPick(val label: String, val query: String)

data class PassengerLocalRecommendation(val title: String, val detail: String)

data class PassengerWeatherUi(
    val area: String = "",
    val conditions: String = "",
    val temperature: String = "",
    val tip: String = "",
    val refreshedLabel: String = "",
    val providerCredit: String = "",
    val disclaimer: String = "",
    val hourly: List<PassengerWeatherHourUi> = emptyList(),
    val forecast: List<PassengerWeatherForecastDay> = emptyList(),
)

enum class PassengerWeatherGlyph {
    CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    STORM,
    SLEET,
    SNOW,
    SNOW_SHOWERS,
    DRIZZLE,
    SHOWERS,
    RAIN,
    UNKNOWN,
}

data class PassengerWeatherHourUi(
    val timeLabel: String,
    val condition: String,
    val temperature: String,
    val rainPercent: Int? = null,
    val glyph: PassengerWeatherGlyph = PassengerWeatherGlyph.UNKNOWN,
)

data class PassengerWeatherForecastDay(
    val dayLabel: String,
    val condition: String,
    val high: String,
    val low: String = "",
    val rainPercent: Int? = null,
    val glyph: PassengerWeatherGlyph = PassengerWeatherGlyph.UNKNOWN,
)

data class PassengerHomeActions(
    val onOpenTab: (PassengerTab) -> Unit,
    val onSearchQuickPick: (PassengerQuickPick) -> Unit,
    val onOpenRestMode: () -> Unit,
    val onOpenWifi: () -> Unit,
    val onOpenKaraoke: () -> Unit = {},
    val onToggleAdsPaused: () -> Unit = {},
    val onQuickComfortRequest: (String) -> Unit = {},
    val onOpenSteadlane: () -> Unit = {},
)

data class PassengerNowPlayingUi(
    val title: String,
    val artist: String,
    val isPlaying: Boolean,
    val artwork: ImageBitmap? = null,
    val controlsEnabled: Boolean = false,
    val errorKey: String? = null,
    val playLabel: String = "Play",
    val pauseLabel: String = "Pause",
)

enum class PassengerMusicCategory(val copyKey: String) {
    ALL("All"), SONGS("Songs"), ARTISTS("Artists"), ALBUMS("Albums"), PLAYLISTS("Playlists");
}

data class PassengerMusicItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val typeLabel: String,
    val artwork: ImageBitmap? = null,
    val browsable: Boolean = false,
    val playable: Boolean = false,
    /** True when the driver bridge has selected this row and is waiting for playback to start. */
    val isStarting: Boolean = false,
    /** The bridge decides whether a mixed browsable/playable item should play or open. */
    val playsOnTap: Boolean = playable && !browsable,
)

data class PassengerMusicUiState(
    val phoneConnected: Boolean = false,
    val bitChordReady: Boolean = false,
    val query: String = "",
    /** True when the query field has changed since the displayed catalog was requested. */
    val searchDraftOutOfSync: Boolean = false,
    val category: PassengerMusicCategory = PassengerMusicCategory.ALL,
    val categoryLabels: Map<PassengerMusicCategory, String> = emptyMap(),
    val nowPlaying: PassengerNowPlayingUi? = null,
    val results: List<PassengerMusicItem> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val showBrowseBack: Boolean = false,
    val resultCountLabel: String = "",
    val messageKey: String? = null,
    val errorKey: String? = null,
    val quickPicks: List<PassengerQuickPick> = emptyList(),
)

data class PassengerMusicActions(
    val onQueryChanged: (String) -> Unit,
    val onSearch: (String) -> Unit,
    val onCategorySelected: (PassengerMusicCategory) -> Unit,
    val onBrowse: () -> Unit,
    val onBrowseBack: () -> Unit,
    val onLoadMore: () -> Unit,
    val onSelectItem: (PassengerMusicItem) -> Unit,
    val onTogglePlayback: () -> Unit,
    val onPrevious: () -> Unit,
    val onNext: () -> Unit,
    val onSearchQuickPick: (PassengerQuickPick) -> Unit,
    val onRetrySearch: () -> Unit,
)

data class PassengerComfortChoice(val id: String, val labelKey: String)

data class PassengerPreferenceGroup(
    val id: String,
    val titleKey: String,
    val choices: List<PassengerComfortChoice>,
    val selectedChoiceId: String? = null,
)

data class PassengerComfortUiState(
    val requests: List<PassengerComfortChoice> = emptyList(),
    val preferenceGroups: List<PassengerPreferenceGroup> = emptyList(),
    val isSending: Boolean = false,
    val statusKey: String? = null,
    val statusIsError: Boolean = false,
    val driverReply: String? = null,
    val phoneConnected: Boolean = true,
    val wifiAvailable: Boolean = true,
)

data class PassengerComfortActions(
    val onQuickRequest: (PassengerComfortChoice) -> Unit,
    val onPreferenceSelected: (groupId: String, choiceId: String) -> Unit,
    val onSendPreferences: () -> Unit,
    val onClearChoices: () -> Unit,
    val onOpenWifi: () -> Unit,
)

data class PassengerProfileFact(val label: String, val value: String)

data class PassengerTipOption(
    val label: String,
    val value: String,
    val qrPayload: String,
)

data class PassengerWeatherDetail(
    val area: String,
    val summary: String,
    val temperature: String,
    val tip: String,
    val updatedLabel: String,
    val providerCredit: String,
    val disclaimer: String,
    val hourly: List<PassengerWeatherHourUi> = emptyList(),
    val forecast: List<PassengerWeatherForecastDay> = emptyList(),
)

data class PassengerDisplayUiState(
    val languageLabel: String,
    val appearanceLabel: String,
    val brightnessPercent: Float,
    val textSizeLabel: String,
    val nightMode: Boolean,
)

data class PassengerInfoUiState(
    val driverName: String = "",
    val driverNote: String = "",
    val profilePhoto: ImageBitmap? = null,
    val profileFacts: List<PassengerProfileFact> = emptyList(),
    val tipGoal: String = "",
    val tipOptions: List<PassengerTipOption> = emptyList(),
    val localRecommendations: List<PassengerLocalRecommendation> = emptyList(),
    val weather: PassengerWeatherDetail? = null,
    val display: PassengerDisplayUiState? = null,
)

data class PassengerInfoActions(
    val onToggleLanguage: () -> Unit,
    val onToggleNightMode: () -> Unit,
    val onBrightnessChanged: (Float) -> Unit,
    val onBrightnessChangeFinished: () -> Unit,
    val onChangeTextSize: () -> Unit,
    val onShowTipQr: (PassengerTipOption) -> Unit = {},
)

data class PassengerWifiUiState(
    val networkName: String,
    val password: String,
    val qrCode: ImageBitmap,
)

@Composable
fun PassengerWifiScreen(
    state: PassengerWifiUiState,
    copy: PassengerScreenCopy,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var passwordVisible by remember { mutableStateOf(false) }
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    copy.text("Guest Wi-Fi"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { heading() },
                )
                TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(copy.text("Done"))
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val compactHeight = maxHeight < 560.dp
                val qrSize = if (compactHeight) 220.dp else 280.dp
                val wide = maxWidth >= 700.dp
                val content: @Composable () -> Unit = {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        if (wide) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(22.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                WifiQrImage(state.qrCode, qrSize, copy)
                                WifiDetails(state, passwordVisible, { passwordVisible = !passwordVisible }, copy, Modifier.weight(1f))
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                WifiQrImage(state.qrCode, qrSize, copy)
                                WifiDetails(state, passwordVisible, { passwordVisible = !passwordVisible }, copy, Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
                if (wide) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.Center,
                    ) { content() }
                }
            }
        }
    }
}

@Composable
private fun WifiQrImage(bitmap: ImageBitmap, size: androidx.compose.ui.unit.Dp, copy: PassengerScreenCopy) {
    Surface(
        modifier = Modifier.size(size),
        color = Color.White,
        shape = MaterialTheme.shapes.large,
        tonalElevation = 1.dp,
    ) {
        Image(
            bitmap = bitmap,
            contentDescription = copy.text("Wi-Fi QR code to join this network"),
            modifier = Modifier.fillMaxSize().padding(10.dp),
            contentScale = ContentScale.Fit,
        )
    }
}

@Composable
private fun WifiDetails(
    state: PassengerWifiUiState,
    passwordVisible: Boolean,
    onTogglePassword: () -> Unit,
    copy: PassengerScreenCopy,
    modifier: Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(copy.text("Scan this QR code to join. Or use the network name and password below."), style = MaterialTheme.typography.bodyLarge)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(copy.text("Network name"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(state.networkName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
        if (state.password.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(copy.text("Password"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        if (passwordVisible) state.password else "••••••••••••",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics {
                            stateDescription = copy.text(if (passwordVisible) "Password revealed" else "Password hidden")
                        },
                    )
                }
                TextButton(onClick = onTogglePassword, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(copy.text(if (passwordVisible) "Hide password" else "Show password"))
                }
            }
        } else {
            Text(copy.text("This is an open network. No password is required."), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
fun PassengerHomeScreen(
    state: PassengerHomeUiState,
    copy: PassengerScreenCopy,
    actions: PassengerHomeActions,
    modifier: Modifier = Modifier,
) {
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val compactHome = LocalConfiguration.current.screenWidthDp < 600 || screenHeightDp < 520 || (screenHeightDp < 640 && fontScale >= 1.4f)

    val tileHeight = if (compactHome) 64.dp else (screenHeightDp * 0.19f).coerceIn(96f, 184f).dp
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = if (compactHome) 12.dp else 16.dp,
            vertical = if (compactHome) 8.dp else 12.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(if (compactHome) 8.dp else 10.dp),
    ) {
        item { PassengerHomeHeader(state = state, copy = copy, compactHeight = compactHome) }
        if (state.steadlaneRide.active) {
            item {
                FollowYourRidePanel(
                    ride = state.steadlaneRide,
                    copy = copy,
                    onClick = actions.onOpenSteadlane,
                )
            }
        }
        item {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = when {
                    maxWidth < 312.dp -> 1
                    maxWidth >= (if (compactHome) 660.dp else 600.dp) -> 3
                    else -> 2
                }
                val dashboardActions = buildList {
                    add(HomeDashboardAction("Music", iconResource = com.ridecompanion.app.R.drawable.ic_tab_music) {
                        actions.onOpenTab(PassengerTab.MUSIC)
                    })
                    add(HomeDashboardAction("Comfort", iconResource = com.ridecompanion.app.R.drawable.ic_tab_comfort) {
                        actions.onOpenTab(PassengerTab.COMFORT)
                    })
                    add(HomeDashboardAction("Karaoke", glyph = "♫", onClick = actions.onOpenKaraoke))
                    add(HomeDashboardAction("Games & breaks", iconResource = com.ridecompanion.app.R.drawable.ic_tab_fun) {
                        actions.onOpenTab(PassengerTab.FUN)
                    })
                    if (state.wifiAvailable) {
                        add(HomeDashboardAction("Guest Wi-Fi", glyph = "Wi", onClick = actions.onOpenWifi))
                    }
                    add(HomeDashboardAction("Rest mode", glyph = "☾", onClick = actions.onOpenRestMode))
                    add(
                        HomeDashboardAction(
                            "Enjoyed this ride?",
                            iconResource = com.ridecompanion.app.R.drawable.steadlane_campaign_mark,
                            brandMark = true,
                            onClick = actions.onOpenSteadlane,
                        ),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(if (compactHome) 6.dp else 8.dp)) {
                    dashboardActions.chunked(columns).forEach { group ->
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = tileHeight).height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            group.forEach { action ->
                                HomeDashboardCard(
                                    action = action,
                                    copy = copy,
                                    tileHeight = tileHeight,
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Text(copy.text("Quick requests"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Cooler", "Warmer", "Quiet ride", "Charger").forEach { request ->
                        FilterChip(
                            selected = false,
                            onClick = { actions.onQuickComfortRequest(request) },
                            enabled = state.phoneConnected && !state.quickRequestsSending,
                            modifier = Modifier.heightIn(min = 48.dp),
                            label = { Text(copy.text(request)) },
                        )
                    }
                    FilterChip(
                        selected = state.adsPaused,
                        onClick = actions.onToggleAdsPaused,
                        modifier = Modifier.heightIn(min = 48.dp),
                        label = { Text(copy.text(if (state.adsPaused) "Resume ads" else "Pause ads this ride")) },
                    )
                }
                if (state.adsPaused) {
                    Text(
                        copy.text("Ads are paused for this ride."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (state.phoneConnected && state.quickPicks.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(copy.text("Music picks"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val count = when {
                            maxWidth >= 580.dp -> 3
                            maxWidth >= 350.dp -> 2
                            else -> 1
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.quickPicks.chunked(count).forEach { picks ->
                                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    picks.forEach { pick ->
                                        Card(
                                            onClick = { actions.onSearchQuickPick(pick) },
                                            modifier = Modifier.weight(1f).fillMaxHeight(),
                                            shape = RoundedCornerShape(18.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                                        ) {
                                            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(pick.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                    Text(pick.query, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                }
                                                Text("↗", style = MaterialTheme.typography.titleLarge)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        state.weather?.let { weather ->
            item {
                InfoSection(title = copy.text("Weather near your ride")) {
                    val current = listOf(weather.area, weather.conditions, weather.temperature).filter(String::isNotBlank).joinToString(" · ")
                    Text(current.ifBlank { copy.text("Weather isn't available right now.") }, style = MaterialTheme.typography.titleMedium)
                    weather.tip.takeIf(String::isNotBlank)?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                    WeatherForecastList(weather.hourly, weather.forecast, copy)
                    weather.refreshedLabel.takeIf(String::isNotBlank)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    weather.providerCredit.takeIf(String::isNotBlank)?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    weather.disclaimer.takeIf(String::isNotBlank)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
        if (state.localRecommendations.isNotEmpty()) {
            item { SectionTitle(copy.text("Local favorites"), copy.text("A little local context for your trip.")) }
            items(state.localRecommendations) { recommendation ->
                InfoSection(title = recommendation.title) { Text(recommendation.detail, style = MaterialTheme.typography.bodyLarge) }
            }
        }
    }
}

@Composable
private fun PassengerHomeHeader(
    state: PassengerHomeUiState,
    copy: PassengerScreenCopy,
    compactHeight: Boolean,
    modifier: Modifier = Modifier,
) {
    val greeting = if (state.riderName.isBlank()) {
        copy.text("Welcome aboard")
    } else {
        "${copy.text("Welcome")}, ${state.riderName.trim()}"
    }
    val welcomeDetail = when {
        state.driverName.isNotBlank() -> buildString {
            append(copy.text("You're riding with"))
            append(' ')
            append(state.driverName.trim())
            state.welcomeNote.trim().takeIf(String::isNotBlank)?.let {
                append(" · ")
                append(it)
            }
        }
        state.welcomeNote.isNotBlank() -> state.welcomeNote.trim()
        else -> copy.text("Please enjoy your ride.")
    }
    val weatherLine = state.weather?.let { weather ->
        listOf(weather.area, weather.conditions, weather.temperature)
            .filter(String::isNotBlank)
            .joinToString(" · ")
    }.orEmpty()

    val night = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val sky = if (night) listOf(Color(0xFF142B41), Color(0xFF215265), Color(0xFF955C68))
        else listOf(Color(0xFF124555), Color(0xFF15696F), Color(0xFFE79C73))
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(Brush.horizontalGradient(sky))
            .drawBehind {
                val w = size.width
                val h = size.height
                drawCircle(Color(0xFFFFDEA5), minOf(h * .23f, w * .048f), Offset(w * .87f, h * .42f))
                fun ridge(y: Float, tone: Color) {
                    val path = Path().apply {
                        moveTo(w * .54f, h)
                        cubicTo(w * .70f, h * .91f, w * .73f, h * y, w * .85f, h * (y + .19f))
                        quadraticTo(w * .93f, h * (y + .3f), w, h * y)
                        lineTo(w, h)
                        close()
                    }
                    drawPath(path, tone)
                }
                ridge(.38f, Color(0xFF336178))
                ridge(.57f, Color(0xFF173E52))
                ridge(.71f, Color(0xFF102E40))
            }
            .padding(horizontal = if (compactHeight) 14.dp else 22.dp, vertical = if (compactHeight) 6.dp else 20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(greeting, Modifier.fillMaxWidth(.77f).semantics { heading() }, color = Color.White,
            style = if (compactHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(welcomeDetail, Modifier.fillMaxWidth(.73f), color = Color.White,
            style = MaterialTheme.typography.bodyMedium, maxLines = if (compactHeight) 1 else 2, overflow = TextOverflow.Ellipsis)
        if (weatherLine.isNotBlank()) {
            Text(weatherLine, Modifier.fillMaxWidth(.73f), color = Color.White, style = MaterialTheme.typography.labelMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private data class HomeDashboardAction(
    val labelKey: String,
    val iconResource: Int? = null,
    val glyph: String? = null,
    val brandMark: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
private fun HomeDashboardCard(
    action: HomeDashboardAction,
    copy: PassengerScreenCopy,
    tileHeight: Dp,
    modifier: Modifier,
) {
    val (tone, hint) = when (action.labelKey) {
        "Music" -> Color(0xFF38CEB4) to "Find a song"
        "Comfort" -> Color(0xFFFFA661) to "Temperature & more"
        "Karaoke" -> Color(0xFFBE96FF) to "Sing along"
        "Games & breaks" -> Color(0xFF7AB7FF) to "Pick a game"
        "Guest Wi-Fi" -> Color(0xFF59CADB) to "Connect your phone"
        "Enjoyed this ride?" -> Color(0xFF3A9D8F) to "Click here to book with me directly."
        else -> Color(0xFF989FFF) to "Dim the screen"
    }
    val night = MaterialTheme.colorScheme.surface.luminance() < .5f
    val ink = MaterialTheme.colorScheme.onSurface
    val compact = tileHeight < 90.dp
    Card(
        onClick = action.onClick,
        modifier = modifier.heightIn(min = tileHeight),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().background(Brush.horizontalGradient(
                listOf(tone.copy(alpha = if (night) .21f else .28f), tone.copy(alpha = .06f))
            )).padding(horizontal = if (compact) 10.dp else 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 14.dp),
        ) {
            Box(Modifier.size(if (compact) 28.dp else 48.dp).background(if (action.brandMark) Color(0xFF123D38) else tone, CircleShape), contentAlignment = Alignment.Center) {
                val iconInk = Color(0xFF102132)
                if (action.iconResource != null && action.brandMark) {
                    Image(
                        painterResource(action.iconResource),
                        contentDescription = null,
                        modifier = Modifier.size(if (compact) 20.dp else 32.dp),
                        contentScale = ContentScale.Fit,
                    )
                } else if (action.iconResource != null) {
                    Icon(painterResource(action.iconResource), null, Modifier.size(24.dp), tint = iconInk)
                } else {
                    Text(action.glyph.orEmpty(), color = iconInk, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium, maxLines = 1)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(copy.text(action.labelKey), color = ink,
                    style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!compact) Text(copy.text(hint), color = ink.copy(alpha = .82f), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun PassengerMusicScreen(
    state: PassengerMusicUiState,
    copy: PassengerScreenCopy,
    actions: PassengerMusicActions,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenHeading(copy.text("Music"), copy.text("Search songs, artists, albums, or playlists")) }
        if (!state.phoneConnected) {
            item {
                MessageSection(copy.text("Music is temporarily unavailable"), copy.text("Try games or rest while we reconnect."), announceChanges = true)
            }
            return@LazyColumn
        }
        state.nowPlaying?.errorKey?.let { error ->
            item { MessageSection(copy.text(error), isError = true, announceChanges = true) }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val canSubmitSearch = state.phoneConnected && state.query.isNotBlank() &&
                    (!state.isLoading || state.searchDraftOutOfSync)
                val focus = LocalFocusManager.current
                val submit: () -> Unit = {
                    if (canSubmitSearch) {
                        focus.clearFocus()
                        actions.onSearch(state.query)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = actions.onQueryChanged,
                        modifier = Modifier.weight(1f).heightIn(min = 58.dp),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { submit() },
                        ),
                        label = { Text(copy.text("Search")) },
                        shape = MaterialTheme.shapes.large,
                    )
                    Button(
                        onClick = submit,
                        enabled = canSubmitSearch,
                        modifier = Modifier.heightIn(min = 56.dp),
                        colors = readableDisabledButtonColors(),
                    ) {
                        Text(copy.text("Search"))
                    }
                }
            }
        }
        if (state.phoneConnected && state.quickPicks.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(copy.text("One-tap BitChord picks"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        state.quickPicks.forEach { pick ->
                            FilterChip(selected = false, onClick = { actions.onSearchQuickPick(pick) }, label = { Text(pick.label) })
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                PassengerMusicCategory.entries.forEach { category ->
                    FilterChip(
                        selected = state.category == category,
                        onClick = { actions.onCategorySelected(category) },
                        label = { Text(state.categoryLabels[category] ?: copy.text(category.copyKey)) },
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                    onClick = actions.onBrowse,
                    enabled = state.phoneConnected,
                    colors = readableDisabledTonalButtonColors(),
                ) {
                    Text(copy.text("Browse BitChord"))
                }
                if (state.showBrowseBack) OutlinedButton(onClick = actions.onBrowseBack) { Text(copy.text("Back")) }
            }
        }
        if (state.searchDraftOutOfSync) {
            item {
                MessageSection(copy.text(if (state.query.isNotBlank()) "Tap Search to load this query." else "Choose an artist, album, playlist, or song."))
            }
        } else {
            if (state.isLoading) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(copy.text(if (state.isLoadingMore) "Loading more music…" else "Searching music…"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            val searchFailed = state.phoneConnected && state.query.isNotBlank() && state.errorKey != null
            state.errorKey?.takeIf { state.phoneConnected }?.let { key ->
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MessageSection(copy.text(key), isError = true, announceChanges = true)
                        if (state.query.isNotBlank()) {
                            OutlinedButton(
                                onClick = actions.onRetrySearch,
                                enabled = !state.isLoading,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            ) {
                                Text(copy.text("Try search again"))
                            }
                        }
                    }
                }
            }
            if (!state.isLoading && state.results.isNotEmpty() && !searchFailed) {
                state.messageKey?.takeUnless { it == "Choose an artist, album, playlist, or song." }?.let { feedback ->
                    item { MessageSection(copy.text(feedback), announceChanges = true) }
                }
            }
            if (state.results.isNotEmpty()) {
                item { Text(state.resultCountLabel.ifBlank { copy.text("Choose an artist, album, playlist, or song.") }, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(state.results, key = { it.id }) { result ->
                    MusicResultRow(result, copy, onClick = { actions.onSelectItem(result) })
                }
            } else if (!state.isLoading && state.phoneConnected && state.query.isNotBlank() && !searchFailed) {
                item { MessageSection(copy.text(state.messageKey ?: "No matches. Try another spelling or browse the library.")) }
            } else if (!state.isLoading && state.phoneConnected) {
                item { MessageSection(copy.text(state.messageKey ?: "Choose an artist, album, playlist, or song.")) }
            }
            if (state.hasMore && !searchFailed && !state.searchDraftOutOfSync) {
                item {
                    FilledTonalButton(
                        onClick = actions.onLoadMore,
                        enabled = !state.isLoading,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                        colors = readableDisabledTonalButtonColors(),
                    ) {
                        Text(copy.text(if (state.isLoadingMore) "Loading more music…" else "More results"))
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicResultRow(item: PassengerMusicItem, copy: PassengerScreenCopy, onClick: () -> Unit) {
    val canSelect = !item.isStarting && item.id.isNotBlank() && (item.browsable || item.playable)
    val actionLabel = when {
        item.isStarting -> copy.text("Starting")
        item.playsOnTap -> copy.text("Play")
        item.browsable -> copy.text("Open")
        else -> copy.text("Unavailable")
    }
    val actionColor = when {
        item.isStarting -> MaterialTheme.colorScheme.tertiary
        canSelect -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(
        onClick = onClick,
        enabled = canSelect,
        modifier = Modifier.semantics {
            if (item.isStarting) stateDescription = copy.text("Starting")
        },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    ) {
        Row(modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Artwork(item.artwork, modifier = Modifier.size(72.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(item.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item.typeLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            if (item.isStarting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = actionColor,
                    strokeWidth = 2.dp,
                )
            }
            Text(actionLabel, style = MaterialTheme.typography.labelLarge, color = actionColor)
        }
    }
}

@Composable
private fun Artwork(artwork: ImageBitmap?, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.clip(RoundedCornerShape(16.dp)),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        if (artwork != null) {
            Image(artwork, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text("♫", style = MaterialTheme.typography.headlineMedium)
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun PassengerComfortScreen(
    state: PassengerComfortUiState,
    copy: PassengerScreenCopy,
    actions: PassengerComfortActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        val reply = state.driverReply?.takeIf(String::isNotBlank)
        val status = state.statusKey?.takeUnless {
            it == "Choose preferences, then send them. Quick requests notify the driver." ||
                (reply != null && it == "Your driver replied:")
        }
        if (state.phoneConnected && (status != null || reply != null)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp)
                    .heightIn(max = 164.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                status?.let { MessageSection(copy.text(it), isError = state.statusIsError, announceChanges = true) }
                reply?.let { MessageSection(copy.text("Your driver replied:"), it, announceChanges = true) }
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { ScreenHeading(copy.text("Make yourself comfortable"), copy.text("Choose what works for you")) }
            if (state.wifiAvailable) item {
                FilledTonalButton(
                    onClick = actions.onOpenWifi,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 66.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(copy.text("Need Wi-Fi? Tap here"), style = MaterialTheme.typography.titleMedium)
                        Text(copy.text("See the network name, password, and QR code."), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (!state.phoneConnected) {
                item { MessageSection(copy.text("Requests are temporarily unavailable"), copy.text("Please ask your driver directly."), announceChanges = true) }
                return@LazyColumn
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(copy.text("Need a hand?"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text(copy.text("These requests go to your driver right away."), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(state.requests, key = { it.id }) { request ->
                Card(
                    onClick = { actions.onQuickRequest(request) },
                    enabled = !state.isSending,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(copy.text(request.labelKey), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            copy.text(if (state.isSending) "Please wait" else "Tap to send"),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (state.isSending) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(copy.text("Ride preferences"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text(copy.text("Choose one option in any section, then send your preferences together."), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(state.preferenceGroups, key = { it.id }) { group ->
                InfoSection(group.titleKey.takeIf(String::isNotBlank)?.let(copy::text) ?: copy.text("Choose one")) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        group.choices.forEach { choice ->
                            FilterChip(
                                selected = group.selectedChoiceId == choice.id,
                                onClick = { actions.onPreferenceSelected(group.id, choice.id) },
                                enabled = !state.isSending,
                                label = { Text(copy.text(choice.labelKey)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    disabledSelectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                ),
                            )
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = actions.onSendPreferences,
                        enabled = !state.isSending && state.preferenceGroups.any { it.selectedChoiceId != null },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        colors = readableDisabledButtonColors(),
                    ) {
                        Text(copy.text(if (state.isSending) "Sending request to the driver…" else "Send preferences to driver"))
                    }
                    OutlinedButton(
                        onClick = actions.onClearChoices,
                        enabled = !state.isSending,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        Text(copy.text("Clear choices"))
                    }
                }
            }
        }
    }
}

@Composable
fun PassengerInfoScreen(
    state: PassengerInfoUiState,
    copy: PassengerScreenCopy,
    actions: PassengerInfoActions,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenHeading(copy.text("Meet your driver"), copy.text("A few things that make this ride a little more personal.")) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Row(modifier = Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    ProfilePortrait(state.profilePhoto, state.driverName)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(copy.text("You're riding with"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(state.driverName.ifBlank { copy.text("Your driver") }, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                        Text(state.driverNote.ifBlank { copy.text("Your driver hasn't added profile details yet.") }, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
        if (state.profileFacts.isNotEmpty()) {
            item { SectionTitle(copy.text("About me"), copy.text("A few things that make this ride a little more personal.")) }
            item {
                InfoSection {
                    state.profileFacts.forEachIndexed { index, fact ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Text(fact.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(fact.value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                        }
                        if (index != state.profileFacts.lastIndex) HorizontalDivider()
                    }
                }
            }
        }
        if (state.tipOptions.isNotEmpty()) {
            item { SectionTitle(copy.text("Tip options"), copy.text("Tap Show QR to scan on your phone.")) }
            item {
                InfoSection {
                    state.tipGoal.takeIf(String::isNotBlank)?.let { goal ->
                        Text(
                            "${copy.text("My tips go towards")}: $goal",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider()
                    }
                    state.tipOptions.forEachIndexed { index, option ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(copy.text(option.label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(option.value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            }
                            FilledTonalButton(
                                onClick = { actions.onShowTipQr(option) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(copy.text("Show QR"))
                            }
                        }
                        if (index != state.tipOptions.lastIndex) HorizontalDivider()
                    }
                }
            }
        }
        item { SectionTitle(copy.text("Local recommendations"), copy.text("A little local context for your trip.")) }
        if (state.localRecommendations.isEmpty()) {
            item { MessageSection(copy.text("Your driver hasn't added local recommendations yet.")) }
        } else {
            items(state.localRecommendations) { recommendation ->
                InfoSection(title = recommendation.title) { Text(recommendation.detail, style = MaterialTheme.typography.bodyLarge) }
            }
        }
        state.weather?.let { weather ->
            item {
                InfoSection(title = copy.text("Local weather")) {
                    Text(listOf(weather.area, weather.summary, weather.temperature).filter(String::isNotBlank).joinToString(" · "), style = MaterialTheme.typography.titleLarge)
                    weather.tip.takeIf(String::isNotBlank)?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                    WeatherForecastList(weather.hourly, weather.forecast, copy)
                    Text(weather.updatedLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(weather.providerCredit, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(weather.disclaimer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        state.display?.let { display ->
            item {
                InfoSection(title = copy.text("Display & language")) {
                    SettingRow(copy.text("Appearance"), display.appearanceLabel) {
                        Switch(checked = display.nightMode, onCheckedChange = { actions.onToggleNightMode() }, modifier = Modifier.semantics { contentDescription = copy.text("Appearance") })
                    }
                    HorizontalDivider()
                    SettingRow(copy.text("Change passenger language"), display.languageLabel) {
                        TextButton(onClick = actions.onToggleLanguage) { Text(display.languageLabel) }
                    }
                    HorizontalDivider()
                    Column(Modifier.fillMaxWidth()) {
                        Text(copy.text("Passenger screen brightness") + " · ${display.brightnessPercent.toInt()}%", style = MaterialTheme.typography.titleMedium)
                        Slider(
                            value = display.brightnessPercent.coerceIn(0f, 100f),
                            onValueChange = actions.onBrightnessChanged,
                            onValueChangeFinished = actions.onBrightnessChangeFinished,
                            valueRange = 20f..100f,
                            modifier = Modifier.fillMaxWidth().semantics { contentDescription = copy.text("Screen brightness") },
                        )
                    }
                    HorizontalDivider()
                    SettingRow(copy.text("Change passenger text size"), display.textSizeLabel) {
                        TextButton(onClick = actions.onChangeTextSize) { Text(display.textSizeLabel) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfilePortrait(photo: ImageBitmap?, driverName: String) {
    Surface(
        modifier = Modifier.size(136.dp).clip(CircleShape),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        if (photo != null) {
            Image(photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(driverName.trim().firstOrNull()?.uppercase() ?: "R", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SettingRow(title: String, value: String, control: @Composable () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        control()
    }
}

@Composable
private fun ScreenHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
        Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MessageSection(message: String, supporting: String? = null, isError: Boolean = false, announceChanges: Boolean = false) {
    val color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    val contentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
    val statusSemantics = if (announceChanges) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier
    Surface(modifier = statusSemantics, shape = RoundedCornerShape(18.dp), color = color, contentColor = contentColor) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(message, style = MaterialTheme.typography.titleMedium)
            supporting?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun InfoSection(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            title?.let { Text(it, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() }) }
            content()
        }
    }
}

private enum class WeatherForecastMode { HOURLY, WEEKLY }

private data class WeatherSkyPalette(
    val skyTop: Color,
    val skyBottom: Color,
    val tile: Color,
    val tileInk: Color,
    val tileMuted: Color,
    val accent: Color,
)

@Composable
private fun weatherSkyPalette(): WeatherSkyPalette {
    val night = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return if (night) {
        WeatherSkyPalette(
            skyTop = Color(0xFF0D2734),
            skyBottom = Color(0xFF184454),
            tile = Color(0xFF1F4657),
            tileInk = Color(0xFFF2FAFD),
            tileMuted = Color(0xFFBBD7E3),
            accent = Color(0xFF8AD9F5),
        )
    } else {
        WeatherSkyPalette(
            skyTop = Color(0xFF155E7E),
            skyBottom = Color(0xFF2B87A4),
            tile = Color(0xFFF4FBFE),
            tileInk = Color(0xFF103545),
            tileMuted = Color(0xFF3F6879),
            accent = Color(0xFF176A93),
        )
    }
}

@Composable
private fun WeatherForecastList(
    hourly: List<PassengerWeatherHourUi>,
    forecast: List<PassengerWeatherForecastDay>,
    copy: PassengerScreenCopy,
    modifier: Modifier = Modifier,
) {
    if (hourly.isEmpty() && forecast.isEmpty()) return
    var mode by rememberSaveable { mutableStateOf(WeatherForecastMode.WEEKLY) }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider()
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = mode == WeatherForecastMode.HOURLY,
                onClick = { mode = WeatherForecastMode.HOURLY },
                label = { Text(copy.text("Hourly")) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
            FilterChip(
                selected = mode == WeatherForecastMode.WEEKLY,
                onClick = { mode = WeatherForecastMode.WEEKLY },
                label = { Text(copy.text("Weekly")) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
        if (mode == WeatherForecastMode.HOURLY) {
            if (hourly.isEmpty()) {
                Text(
                    copy.text("Hourly forecast isn't available right now."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                WeatherSkyPanel(copy.text("Next 7 hours")) { palette ->
                    HourlyForecastStrip(hourly, copy, palette)
                }
            }
        } else {
            if (forecast.isEmpty()) {
                Text(
                    copy.text("Weekly forecast isn't available right now."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                WeatherSkyPanel(copy.text("Weekly forecast")) { palette ->
                    WeeklyForecastTiles(forecast, copy, palette)
                }
            }
        }
    }
}

@Composable
private fun WeatherSkyPanel(
    title: String,
    content: @Composable ColumnScope.(WeatherSkyPalette) -> Unit,
) {
    val palette = weatherSkyPalette()
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(listOf(palette.skyTop, palette.skyBottom)))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            title,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        content(palette)
    }
}

@Composable
private fun WeeklyForecastTiles(
    days: List<PassengerWeatherForecastDay>,
    copy: PassengerScreenCopy,
    palette: WeatherSkyPalette,
) {
    val gap = 8.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val minTileWidth = 92.dp
        val fitAll = maxWidth >= minTileWidth * days.size.toFloat() + gap * (days.size - 1).coerceAtLeast(0).toFloat()
        if (fitAll) {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                days.forEach { day ->
                    WeeklyForecastTile(day, copy, palette, Modifier.weight(1f).fillMaxHeight())
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                days.forEach { day ->
                    WeeklyForecastTile(day, copy, palette, Modifier.width(102.dp).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun WeeklyForecastTile(
    day: PassengerWeatherForecastDay,
    copy: PassengerScreenCopy,
    palette: WeatherSkyPalette,
    modifier: Modifier = Modifier,
) {
    val description = buildList {
        add(day.dayLabel)
        add("${copy.text("High")} ${day.high}")
        if (day.low.isNotBlank()) add(day.low)
        add(day.condition)
        day.rainPercent?.let { add("${copy.text("Rain")} $it%") }
    }.joinToString(", ")
    Surface(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        shape = RoundedCornerShape(18.dp),
        color = palette.tile,
        contentColor = palette.tileInk,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                day.dayLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            WeatherGlyphArt(day.glyph, Modifier.size(52.dp))
            Text(
                day.high,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            if (day.low.isNotBlank()) {
                Text(
                    day.low,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.tileMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                day.condition,
                style = MaterialTheme.typography.bodySmall,
                color = palette.tileInk.copy(alpha = 0.86f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.weight(1f))
            if (day.rainPercent != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    RainDropGlyph(palette.accent, Modifier.size(10.dp))
                    Text(
                        "${day.rainPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent,
                    )
                }
            } else {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun HourlyForecastStrip(
    hours: List<PassengerWeatherHourUi>,
    copy: PassengerScreenCopy,
    palette: WeatherSkyPalette,
) {
    val gap = 4.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fitAll = maxWidth >= 68.dp * hours.size.toFloat() + gap * (hours.size - 1).coerceAtLeast(0).toFloat()
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = palette.tile,
            contentColor = palette.tileInk,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
        ) {
            if (fitAll) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    hours.forEach { hour ->
                        HourlyForecastColumn(hour, copy, palette, Modifier.weight(1f))
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    hours.forEach { hour ->
                        HourlyForecastColumn(hour, copy, palette, Modifier.width(72.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun HourlyForecastColumn(
    hour: PassengerWeatherHourUi,
    copy: PassengerScreenCopy,
    palette: WeatherSkyPalette,
    modifier: Modifier = Modifier,
) {
    val description = buildList {
        add(hour.timeLabel)
        add(hour.condition)
        add(hour.temperature)
        hour.rainPercent?.let { add("${copy.text("Rain")} $it%") }
    }.joinToString(", ")
    Column(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            hour.timeLabel,
            style = MaterialTheme.typography.labelMedium,
            color = palette.tileMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        WeatherGlyphArt(hour.glyph, Modifier.size(38.dp))
        Text(
            hour.temperature,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        if (hour.rainPercent != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                RainDropGlyph(palette.accent, Modifier.size(9.dp))
                Text(
                    "${hour.rainPercent}%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.accent,
                )
            }
        } else {
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun RainDropGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val drop = Path().apply {
            moveTo(w * 0.5f, 0f)
            cubicTo(w * 0.72f, h * 0.32f, w, h * 0.55f, w * 0.5f, h)
            cubicTo(0f, h * 0.55f, w * 0.28f, h * 0.32f, w * 0.5f, 0f)
            close()
        }
        drawPath(drop, color)
    }
}

@Composable
private fun WeatherGlyphArt(glyph: PassengerWeatherGlyph, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val u = minOf(w, h)
        val cloudOutline = Color(0xFF4F95B8)
        val cloudFill = Color(0xFFF2FBFE)
        val cloudShade = Color(0xFFD2EAF6)
        val rainBlue = Color(0xFF2B8FD3)
        val snowBlue = Color(0xFF6DB9DF)
        val sunFill = Color(0xFFFFC83D)
        val sunRay = Color(0xFFFF9C2E)
        val sunLight = Color(0xFFFFE59A)
        val boltFill = Color(0xFFFFC83D)
        val fogBlue = Color(0xFF7FB4CA)

        fun drawSun(cx: Float, cy: Float, radius: Float) {
            val inner = radius * 1.35f
            val outer = radius * 1.82f
            for (i in 0 until 8) {
                val angle = (i * 45.0) * Math.PI / 180.0
                val dx = kotlin.math.cos(angle).toFloat()
                val dy = kotlin.math.sin(angle).toFloat()
                drawLine(
                    color = sunRay,
                    start = Offset(cx + dx * inner, cy + dy * inner),
                    end = Offset(cx + dx * outer, cy + dy * outer),
                    strokeWidth = u * 0.07f,
                    cap = StrokeCap.Round,
                )
            }
            drawCircle(sunFill, radius, Offset(cx, cy))
            drawCircle(sunLight, radius * 0.38f, Offset(cx - radius * 0.28f, cy - radius * 0.28f))
        }

        fun drawCloud(cx: Float, top: Float, scale: Float) {
            val cw = u * 0.72f * scale
            val ch = u * 0.28f * scale
            val left = cx - cw / 2f
            fun body(color: Color, grow: Float) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left - grow, top + ch * 0.26f - grow),
                    size = Size(cw + grow * 2f, ch * 0.78f + grow * 2f),
                    cornerRadius = CornerRadius(ch * 0.39f + grow, ch * 0.39f + grow),
                )
                drawCircle(color, u * 0.21f * scale + grow, Offset(left + cw * 0.32f, top + ch * 0.16f))
                drawCircle(color, u * 0.16f * scale + grow, Offset(left + cw * 0.63f, top + ch * 0.27f))
            }
            body(cloudOutline, u * 0.028f)
            body(cloudFill, 0f)
            drawRoundRect(
                color = cloudShade,
                topLeft = Offset(left + cw * 0.16f, top + ch * 0.62f),
                size = Size(cw * 0.70f, ch * 0.24f),
                cornerRadius = CornerRadius(ch * 0.12f, ch * 0.12f),
            )
        }

        fun drawRain(cx: Float, top: Float, count: Int, length: Float) {
            val spread = u * 0.18f
            for (i in 0 until count) {
                val offset = (i - (count - 1) / 2f) * spread
                drawLine(
                    color = rainBlue,
                    start = Offset(cx + offset + u * 0.035f, top),
                    end = Offset(cx + offset - u * 0.035f, top + length),
                    strokeWidth = u * 0.07f,
                    cap = StrokeCap.Round,
                )
            }
        }

        fun drawSnow(cx: Float, top: Float, count: Int) {
            val spread = u * 0.19f
            for (i in 0 until count) {
                val offset = (i - (count - 1) / 2f) * spread
                val cy = top + if (i % 2 == 0) 0f else u * 0.06f
                drawCircle(snowBlue, u * 0.05f, Offset(cx + offset, cy))
                drawCircle(cloudFill, u * 0.025f, Offset(cx + offset - u * 0.015f, cy - u * 0.015f))
            }
        }

        when (glyph) {
            PassengerWeatherGlyph.CLEAR -> drawSun(w * 0.5f, h * 0.5f, u * 0.20f)
            PassengerWeatherGlyph.PARTLY_CLOUDY -> {
                drawSun(w * 0.34f, h * 0.34f, u * 0.16f)
                drawCloud(w * 0.55f, h * 0.42f, 0.86f)
            }
            PassengerWeatherGlyph.CLOUDY -> {
                drawCloud(w * 0.43f, h * 0.27f, 0.74f)
                drawCloud(w * 0.55f, h * 0.43f, 0.86f)
            }
            PassengerWeatherGlyph.FOG -> {
                drawCloud(w * 0.5f, h * 0.23f, 0.84f)
                for (i in 0 until 3) {
                    val y = h * (0.66f + i * 0.095f)
                    val inset = u * (0.14f + i * 0.05f)
                    drawLine(
                        color = fogBlue,
                        start = Offset(w * 0.18f + inset, y),
                        end = Offset(w * 0.82f - inset, y),
                        strokeWidth = u * 0.055f,
                        cap = StrokeCap.Round,
                    )
                }
            }
            PassengerWeatherGlyph.STORM -> {
                drawCloud(w * 0.5f, h * 0.27f, 0.9f)
                val bolt = Path().apply {
                    moveTo(w * 0.54f, h * 0.48f)
                    lineTo(w * 0.40f, h * 0.70f)
                    lineTo(w * 0.50f, h * 0.70f)
                    lineTo(w * 0.43f, h * 0.92f)
                    lineTo(w * 0.65f, h * 0.62f)
                    lineTo(w * 0.53f, h * 0.62f)
                    lineTo(w * 0.61f, h * 0.48f)
                    close()
                }
                drawPath(bolt, boltFill)
            }
            PassengerWeatherGlyph.SLEET -> {
                drawCloud(w * 0.5f, h * 0.27f, 0.88f)
                drawRain(w * 0.42f, h * 0.70f, 1, u * 0.17f)
                drawSnow(w * 0.58f, h * 0.78f, 1)
            }
            PassengerWeatherGlyph.SNOW -> {
                drawCloud(w * 0.5f, h * 0.27f, 0.88f)
                drawSnow(w * 0.5f, h * 0.76f, 3)
            }
            PassengerWeatherGlyph.SNOW_SHOWERS -> {
                drawSun(w * 0.31f, h * 0.31f, u * 0.13f)
                drawCloud(w * 0.53f, h * 0.38f, 0.82f)
                drawSnow(w * 0.53f, h * 0.78f, 3)
            }
            PassengerWeatherGlyph.DRIZZLE -> {
                drawCloud(w * 0.5f, h * 0.30f, 0.88f)
                drawRain(w * 0.45f, h * 0.72f, 2, u * 0.12f)
            }
            PassengerWeatherGlyph.SHOWERS -> {
                drawSun(w * 0.31f, h * 0.31f, u * 0.13f)
                drawCloud(w * 0.53f, h * 0.38f, 0.82f)
                drawRain(w * 0.53f, h * 0.72f, 2, u * 0.16f)
            }
            PassengerWeatherGlyph.RAIN -> {
                drawCloud(w * 0.5f, h * 0.27f, 0.88f)
                drawRain(w * 0.5f, h * 0.70f, 3, u * 0.18f)
            }
            PassengerWeatherGlyph.UNKNOWN -> drawCloud(w * 0.5f, h * 0.33f, 0.86f)
        }
    }
}

@Composable
private fun readableDisabledButtonColors() = ButtonDefaults.buttonColors(
    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun readableDisabledTonalButtonColors() = ButtonDefaults.filledTonalButtonColors(
    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
fun FollowYourRidePanel(
    ride: PassengerSteadlaneRideUi,
    copy: PassengerScreenCopy,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = Color(0xFF123D38)
    val accentBright = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF63D2C1) else accent
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier.size(34.dp).background(accent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painterResource(com.ridecompanion.app.R.drawable.steadlane_campaign_mark),
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                            contentScale = ContentScale.Fit,
                        )
                    }
                    Column {
                        Text(
                            copy.text("Follow your ride"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = accentBright,
                        )
                        val detail = buildList {
                            ride.destination.takeIf(String::isNotBlank)?.let(::add)
                            if (ride.etaMinutes > 0) add("${copy.text("ETA")} ${ride.etaMinutes} min")
                            ride.elapsedLabel.takeIf(String::isNotBlank)?.let(::add)
                        }.joinToString(" · ")
                        Text(
                            detail.ifBlank { copy.text("Steadlane ride in progress") },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    copy.text("View") + " →",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = accentBright,
                )
            }
            SteadlaneRidePathCanvas(
                progress = ride.progress,
                routePoints = ride.routePoints,
                lineColor = accentBright,
                trackColor = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.fillMaxWidth().height(42.dp),
            )
        }
    }
}

@Composable
fun SteadlaneRidePathCanvas(
    progress: Float,
    routePoints: List<Pair<Double, Double>>,
    lineColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val padX = 16.dp.toPx()
        val padY = 10.dp.toPx()
        val usableW = (w - padX * 2).coerceAtLeast(1f)
        val usableH = (h - padY * 2).coerceAtLeast(1f)
        if (routePoints.size >= 2) {
            val minLat = routePoints.minOf { it.first }
            val maxLat = routePoints.maxOf { it.first }
            val minLng = routePoints.minOf { it.second }
            val maxLng = routePoints.maxOf { it.second }
            val spanLat = (maxLat - minLat).coerceAtLeast(0.0001)
            val spanLng = (maxLng - minLng).coerceAtLeast(0.0001)
            val coords = routePoints.map { (lat, lng) ->
                val x = padX + ((lng - minLng) / spanLng).toFloat() * usableW
                val y = padY + (1f - ((lat - minLat) / spanLat).toFloat()) * usableH
                androidx.compose.ui.geometry.Offset(x, y)
            }
            for (i in 0 until coords.lastIndex) {
                drawLine(lineColor, coords[i], coords[i + 1], strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
            }
            drawCircle(trackColor, radius = 6.dp.toPx(), center = coords.first())
            drawCircle(lineColor, radius = 8.dp.toPx(), center = coords.last())
            drawCircle(Color.White, radius = 3.5.dp.toPx(), center = coords.last())
        } else {
            val y = h / 2f
            val start = androidx.compose.ui.geometry.Offset(padX, y)
            val end = androidx.compose.ui.geometry.Offset(w - padX, y)
            val clamped = progress.coerceIn(0.05f, 0.96f)
            val current = androidx.compose.ui.geometry.Offset(padX + usableW * clamped, y)
            drawLine(trackColor, start, end, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
            drawLine(lineColor, start, current, strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(lineColor, radius = 5.dp.toPx(), center = start)
            drawCircle(trackColor, radius = 5.dp.toPx(), center = end)
            drawCircle(lineColor, radius = 9.dp.toPx(), center = current)
            drawCircle(Color.White, radius = 4.dp.toPx(), center = current)
        }
    }
}

@Composable
fun PassengerSteadlaneScreen(
    copy: PassengerScreenCopy,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    activeRide: PassengerSteadlaneRideUi = PassengerSteadlaneRideUi(),
    trackingQrBitmap: ImageBitmap? = null,
) {
    val landscape = LocalConfiguration.current.screenWidthDp >= 560
    val accent = Color(0xFF123D38)
    val accentText = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF7FD1C4) else accent
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.size(48.dp).background(accent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painterResource(com.ridecompanion.app.R.drawable.steadlane_campaign_mark),
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                            contentScale = ContentScale.Fit,
                        )
                    }
                    Text(
                        if (activeRide.active) copy.text("Follow your ride") else "Steadlane",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentText,
                    )
                }
                FilledTonalButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(copy.text("Close"))
                }
            }
            if (activeRide.active) {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    activeRide.destination.ifBlank { copy.text("Steadlane ride in progress") },
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                val meta = buildList {
                                    if (activeRide.etaMinutes > 0) add("${copy.text("ETA")} ${activeRide.etaMinutes} min")
                                    activeRide.elapsedLabel.takeIf(String::isNotBlank)?.let { add("${copy.text("Elapsed")} $it") }
                                }.joinToString(" · ")
                                if (meta.isNotBlank()) {
                                    Text(meta, style = MaterialTheme.typography.titleMedium, color = accentText)
                                }
                                SteadlaneRidePathCanvas(
                                    progress = activeRide.progress,
                                    routePoints = activeRide.routePoints,
                                    lineColor = accentText,
                                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                                    modifier = Modifier.fillMaxWidth().height(92.dp),
                                )
                                if (activeRide.trackingUrl.isNotBlank()) {
                                    Text(
                                        activeRide.trackingUrl,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    if (trackingQrBitmap != null) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = Color.White,
                                tonalElevation = 2.dp,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                                ) {
                                    Image(
                                        trackingQrBitmap,
                                        contentDescription = copy.text("QR code for") + " ${activeRide.trackingUrl}",
                                        modifier = Modifier.size(156.dp),
                                        contentScale = ContentScale.Fit,
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            copy.text("Share this ride for safety"),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = accent,
                                        )
                                        Text(
                                            copy.text("Scan on your phone to follow this ride or share the link with someone you trust."),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color(0xFF42544F),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                SteadlaneInfoCopy(copy = copy, accentText = accentText, modifier = Modifier.weight(1f))
                                SteadlaneQrCard(copy = copy, accent = accent)
                            }
                        }
                    }
                }
            } else if (landscape) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SteadlaneInfoCopy(copy = copy, accentText = accentText, modifier = Modifier.weight(1f))
                    SteadlaneQrCard(copy = copy, accent = accent)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    item { SteadlaneInfoCopy(copy = copy, accentText = accentText, modifier = Modifier.fillMaxWidth()) }
                    item { SteadlaneQrCard(copy = copy, accent = accent) }
                }
            }
        }
    }
}

@Composable
private fun SteadlaneInfoCopy(
    copy: PassengerScreenCopy,
    accentText: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            copy.text("Enjoyed this ride?"),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            copy.text("Book your next ride directly with Steven. Uber and Lyft are still available when you need them."),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Text(
                copy.text("The driver you already know, for your next trip."),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = accentText,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }
        Text(
            "steadlane.now",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = accentText,
        )
    }
}

@Composable
private fun SteadlaneQrCard(
    copy: PassengerScreenCopy,
    accent: Color,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.White,
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Image(
                painterResource(com.ridecompanion.app.R.drawable.business_ad_steadlane_qr),
                contentDescription = copy.text("QR code for") + " Steadlane: https://steadlane.now",
                modifier = Modifier.size(216.dp),
                contentScale = ContentScale.Fit,
            )
            Text(
                copy.text("Scan to book with Steven"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
    }
}
