package com.ridecompanion.app.ui.expressive

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Resolves passenger-facing copy through the app's existing English/Spanish string table. */
fun interface PassengerScreenCopy {
    fun text(key: String): String
}

enum class PassengerTab { HOME, MUSIC, COMFORT, FUN, INFO }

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
)

data class PassengerHomeActions(
    val onOpenTab: (PassengerTab) -> Unit,
    val onSearchQuickPick: (PassengerQuickPick) -> Unit,
    val onToggleQuietMode: () -> Unit,
    val onOpenRestMode: () -> Unit,
    val onOpenWifi: () -> Unit,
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
)

data class PassengerComfortActions(
    val onQuickRequest: (PassengerComfortChoice) -> Unit,
    val onPreferenceSelected: (groupId: String, choiceId: String) -> Unit,
    val onSendPreferences: () -> Unit,
    val onClearChoices: () -> Unit,
    val onOpenWifi: () -> Unit,
)

data class PassengerProfileFact(val label: String, val value: String)

data class PassengerWeatherDetail(
    val area: String,
    val summary: String,
    val temperature: String,
    val tip: String,
    val updatedLabel: String,
    val providerCredit: String,
    val disclaimer: String,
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
)

@Composable
fun PassengerHomeScreen(
    state: PassengerHomeUiState,
    copy: PassengerScreenCopy,
    actions: PassengerHomeActions,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 26.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text(
                        listOf(copy.text("Welcome"), state.riderName.trim())
                            .filter(String::isNotBlank)
                            .joinToString(" "),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        copy.text("Please enjoy your ride."),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        copy.text("If you need anything, please ask."),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    if (state.driverName.isNotBlank()) {
                        Text(
                            "${copy.text("You're riding with")} ${state.driverName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    state.welcomeNote.takeIf(String::isNotBlank)?.let {
                        Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Text(
                        copy.text(if (state.musicConnected) "BITCHORD READY" else "PHONE NOT CONNECTED"),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (state.musicConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
        if (state.quickPicks.isNotEmpty()) {
            item { SectionTitle(copy.text("One-tap BitChord picks"), copy.text("Choose a saved search, then tap a result.")) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    state.quickPicks.forEach { pick ->
                        FilledTonalButton(onClick = { actions.onSearchQuickPick(pick) }) {
                            Column {
                                Text(pick.label, style = MaterialTheme.typography.labelLarge)
                                Text(pick.query, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeShortcut(copy, "Music", "Pick a song or playlist", onClick = { actions.onOpenTab(PassengerTab.MUSIC) })
                HomeShortcut(copy, "Comfort", "Share your preferences or request help", onClick = { actions.onOpenTab(PassengerTab.COMFORT) })
                HomeShortcut(copy, "Games & breaks", "Play a quick game or take a quiet break", onClick = { actions.onOpenTab(PassengerTab.FUN) })
                HomeShortcut(copy, "Local tips and ride information", "A little local context for your trip.", onClick = { actions.onOpenTab(PassengerTab.INFO) })
            }
        }
        item {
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
        state.weather?.let { weather ->
            item {
                InfoSection(title = copy.text("Weather near your ride")) {
                    val current = listOf(weather.area, weather.conditions, weather.temperature).filter(String::isNotBlank).joinToString(" · ")
                    Text(current.ifBlank { copy.text("Weather isn't available right now.") }, style = MaterialTheme.typography.titleMedium)
                    weather.tip.takeIf(String::isNotBlank)?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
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
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = actions.onToggleQuietMode, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(copy.text(if (state.quietMode) "Quiet mode on" else "Pause ads this ride"))
                }
                Button(onClick = actions.onOpenRestMode, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(copy.text("Rest mode"))
                }
            }
            if (state.adsPaused) Text(copy.text("Ads are paused for this ride. Your driver can reset for the next passenger from the phone."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HomeShortcut(
    copy: PassengerScreenCopy,
    titleKey: String,
    detailKey: String,
    onClick: () -> Unit,
) {
    val imageRes = when (titleKey) {
        "Music" -> com.ridecompanion.app.R.drawable.ride_music_banner
        "Comfort" -> com.ridecompanion.app.R.drawable.ride_comfort
        "Games & breaks" -> com.ridecompanion.app.R.drawable.ride_fun_banner
        else -> com.ridecompanion.app.R.drawable.ride_info
    }
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Image(
                painter = painterResource(imageRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(width = 124.dp, height = 112.dp),
            )
            Column(
                modifier = Modifier.weight(1f).padding(vertical = 14.dp).padding(end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(copy.text(titleKey), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(copy.text(detailKey), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        item {
            ScreenHeading(copy.text("Music"), copy.text("Search BitChord by song, artist, album, or playlist."))
        }
        item {
            if (!state.phoneConnected && !state.searchDraftOutOfSync) {
                MessageSection(copy.text("Connect the phone to browse BitChord."), isError = true)
            } else if (state.phoneConnected && !state.bitChordReady) {
                MessageSection(copy.text("BitChord session not active"), copy.text("Ask your driver to open BitChord for Ride Companion on the phone."), isError = false)
            }
        }
        state.nowPlaying?.let { nowPlaying ->
            item {
                NowPlayingSection(nowPlaying, copy, actions)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val canSubmitSearch = state.phoneConnected && state.query.isNotBlank() &&
                    (!state.isLoading || state.searchDraftOutOfSync)
                Text(copy.text("Search"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(copy.text("Search songs, artists, albums, or playlists"), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = actions.onQueryChanged,
                        modifier = Modifier.weight(1f).heightIn(min = 58.dp),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { if (canSubmitSearch) actions.onSearch(state.query) },
                        ),
                        label = { Text(copy.text("Search")) },
                        placeholder = { Text(copy.text("Search songs, artists, albums, or playlists")) },
                        shape = MaterialTheme.shapes.large,
                    )
                    Button(
                        onClick = { actions.onSearch(state.query) },
                        enabled = canSubmitSearch,
                        modifier = Modifier.heightIn(min = 56.dp),
                        colors = readableDisabledButtonColors(),
                    ) {
                        Text(copy.text("Search"))
                    }
                }
            }
        }
        if (state.quickPicks.isNotEmpty()) {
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
                if (!state.phoneConnected) {
                    MessageSection(copy.text(state.errorKey ?: "Connect the phone to browse BitChord."), isError = true)
                } else {
                    val messageKey = when {
                        state.query.isNotBlank() -> "Tap Search to load this query."
                        state.results.isNotEmpty() -> "Enter a search to replace these results."
                        else -> "Choose an artist, album, playlist, or song."
                    }
                    MessageSection(copy.text(messageKey))
                }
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
                        MessageSection(copy.text(key), isError = true)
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
            if (state.results.isNotEmpty()) {
                item { Text(state.resultCountLabel.ifBlank { copy.text("Choose an artist, album, playlist, or song.") }, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(state.results, key = { it.id }) { result ->
                    MusicResultRow(result, copy, onClick = { actions.onSelectItem(result) })
                }
                if (state.hasMore) {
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
            } else if (!state.isLoading && state.phoneConnected && state.query.isNotBlank() && !searchFailed) {
                item { MessageSection(copy.text(state.messageKey ?: "No matches. Try another spelling or browse the library.")) }
            } else if (!state.isLoading && state.phoneConnected) {
                item { MessageSection(copy.text(state.messageKey ?: "Choose an artist, album, playlist, or song.")) }
            }
        }
    }
}

@Composable
private fun NowPlayingSection(
    state: PassengerNowPlayingUi,
    copy: PassengerScreenCopy,
    actions: PassengerMusicActions,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Artwork(state.artwork, modifier = Modifier.size(80.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(state.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.artist, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
                state.errorKey?.let { Text(copy.text(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TextButton(
                    onClick = actions.onPrevious,
                    enabled = state.controlsEnabled,
                    modifier = Modifier.semantics { contentDescription = copy.text("Previous track") },
                    colors = readableDisabledTextButtonColors(),
                ) {
                    Text("|◀", style = MaterialTheme.typography.titleMedium)
                }
                Button(
                    onClick = actions.onTogglePlayback,
                    enabled = state.controlsEnabled,
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = copy.text("Play or pause") },
                    colors = readableDisabledButtonColors(),
                ) {
                    Text(if (state.isPlaying) state.pauseLabel else state.playLabel)
                }
                TextButton(
                    onClick = actions.onNext,
                    enabled = state.controlsEnabled,
                    modifier = Modifier.semantics { contentDescription = copy.text("Next track") },
                    colors = readableDisabledTextButtonColors(),
                ) {
                    Text("▶|", style = MaterialTheme.typography.titleMedium)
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
        item.browsable -> copy.text("Browse BitChord")
        else -> copy.text("Selected")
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

@Composable
fun PassengerComfortScreen(
    state: PassengerComfortUiState,
    copy: PassengerScreenCopy,
    actions: PassengerComfortActions,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenHeading(copy.text("Make yourself comfortable"), copy.text("Choose what works for you")) }
        item {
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
                        copy.text("Tap to send"),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (state.isSending) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        state.statusKey?.let { key -> item { MessageSection(copy.text(key), isError = state.statusIsError, announceChanges = true) } }
        state.driverReply?.takeIf(String::isNotBlank)?.let { reply ->
            item {
                InfoSection(copy.text("Your driver replied:")) {
                    Text(reply, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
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
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = actions.onSendPreferences,
                    enabled = !state.isSending && state.preferenceGroups.any { it.selectedChoiceId != null },
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                    colors = readableDisabledButtonColors(),
                ) {
                    Text(copy.text(if (state.isSending) "Sending request to the driver…" else "Send preferences to driver"))
                }
                OutlinedButton(
                    onClick = actions.onClearChoices,
                    enabled = !state.isSending,
                    modifier = Modifier.heightIn(min = 56.dp),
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
                    SettingRow(copy.text("Passenger screen brightness"), "${display.brightnessPercent.toInt()}%") {
                        Slider(
                            value = display.brightnessPercent.coerceIn(0f, 100f),
                            onValueChange = actions.onBrightnessChanged,
                            onValueChangeFinished = actions.onBrightnessChangeFinished,
                            valueRange = 0f..100f,
                            modifier = Modifier.width(220.dp).semantics { contentDescription = copy.text("Screen brightness") },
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
private fun readableDisabledTextButtonColors() = ButtonDefaults.textButtonColors(
    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
)
