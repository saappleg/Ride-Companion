package com.ridecompanion.app.ui.expressive

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ridecompanion.app.KaraokeLine
import com.ridecompanion.app.KaraokeLyrics
import com.ridecompanion.app.KaraokeSnapshot
import com.ridecompanion.app.R
import kotlinx.coroutines.delay

internal data class PassengerKaraokeCopy(
    val heading: String,
    val closeDescription: String,
    val loading: String,
    val unavailable: String,
    val setupHint: String,
    val reconnect: String,
    val retryLabel: String,
    val lineSynced: String,
    val wordSynced: String,
    val instrumental: String,
    val lyricsStartSoon: String,
    val nextUp: String,
    val previousDescription: String,
    val playDescription: String,
    val pauseDescription: String,
    val nextDescription: String,
)

internal data class PassengerKaraokeActions(
    val onClose: () -> Unit,
    val onRetry: () -> Unit,
    val onPrevious: () -> Unit,
    val onTogglePlayback: () -> Unit,
    val onNext: () -> Unit,
)

@Composable
internal fun PassengerKaraokeOverlay(
    title: String,
    artist: String,
    snapshot: KaraokeSnapshot,
    isNightMode: Boolean,
    controlsEnabled: Boolean,
    isPlaying: Boolean,
    copy: PassengerKaraokeCopy,
    actions: PassengerKaraokeActions,
    modifier: Modifier = Modifier,
) {
    val background = if (isNightMode) Color(0xFF090A10) else Color(0xFFF6F2FA)
    val foreground = if (isNightMode) Color(0xFFF7F4FF) else Color(0xFF211A2B)
    val secondary = if (isNightMode) Color(0xFFC3C0CC) else Color(0xFF625B6C)
    val accent = if (isNightMode) Color(0xFFFFD166) else Color(0xFF5B3AA5)
    var elapsedRealtimeMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(snapshot.sampledAtElapsedRealtimeMs, snapshot.isPlaying) {
        while (true) {
            elapsedRealtimeMs = SystemClock.elapsedRealtime()
            delay(if (snapshot.isPlaying) 45L else 250L)
        }
    }
    val positionMs = KaraokeLyrics.estimatePositionMs(snapshot, elapsedRealtimeMs)
    val current = KaraokeLyrics.activeLine(snapshot.lines, snapshot.activeLineIndex)
    val previous = snapshot.lines.lastOrNull { it.index < snapshot.activeLineIndex && it.text.isNotBlank() }
    val next = snapshot.lines.firstOrNull { it.index > snapshot.activeLineIndex && it.text.isNotBlank() }

    Surface(modifier = modifier.fillMaxSize(), color = background, contentColor = foreground) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = copy.heading,
                        color = accent,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                    )
                    Text(
                        text = title,
                        color = foreground,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = artist,
                        color = secondary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    onClick = actions.onClose,
                    shape = CircleShape,
                    color = foreground.copy(alpha = 0.08f),
                    contentColor = foreground,
                    modifier = Modifier
                        .size(52.dp)
                        .semantics {
                            contentDescription = copy.closeDescription
                            role = Role.Button
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("×", color = foreground, fontSize = 30.sp, lineHeight = 30.sp)
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!snapshot.available) {
                    Text(
                        text = when (snapshot.status) {
                            "unavailable" -> copy.unavailable
                            "disconnected" -> copy.reconnect
                            else -> copy.loading
                        },
                        color = secondary,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    )
                    if (snapshot.status == "unavailable") {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = copy.setupHint,
                            color = secondary,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            onClick = actions.onRetry,
                            shape = RoundedCornerShape(16.dp),
                            color = accent.copy(alpha = 0.13f),
                            contentColor = accent,
                        ) {
                            Text(copy.retryLabel, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
                        }
                    }
                } else {
                    if (previous != null) {
                        Text(
                            text = previous.text,
                            color = secondary,
                            fontSize = 20.sp,
                            lineHeight = 28.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        )
                        Spacer(Modifier.height(18.dp))
                    }

                    if (current == null || current.text.isBlank()) {
                        Text(
                            text = if (next != null) copy.lyricsStartSoon else copy.instrumental,
                            color = secondary,
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        )
                    } else {
                        Text(
                            text = highlightedLine(current, positionMs, foreground, accent),
                            color = foreground,
                            fontSize = 38.sp,
                            lineHeight = 48.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (current.words.isEmpty()) copy.lineSynced else copy.wordSynced,
                            color = secondary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }

                    if (next != null) {
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = copy.nextUp,
                            color = accent,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = next.text,
                            color = secondary,
                            fontSize = 22.sp,
                            lineHeight = 30.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KaraokeControl(
                    icon = R.drawable.ic_skip_previous,
                    description = copy.previousDescription,
                    enabled = controlsEnabled,
                    foreground = foreground,
                    onClick = actions.onPrevious,
                )
                KaraokeControl(
                    icon = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow,
                    description = if (isPlaying) copy.pauseDescription else copy.playDescription,
                    enabled = controlsEnabled,
                    prominent = true,
                    foreground = foreground,
                    accent = accent,
                    onClick = actions.onTogglePlayback,
                )
                KaraokeControl(
                    icon = R.drawable.ic_skip_next,
                    description = copy.nextDescription,
                    enabled = controlsEnabled,
                    foreground = foreground,
                    onClick = actions.onNext,
                )
            }
        }
    }
}

@Composable
private fun KaraokeControl(
    icon: Int,
    description: String,
    enabled: Boolean,
    foreground: Color,
    onClick: () -> Unit,
    prominent: Boolean = false,
    accent: Color = foreground,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(if (prominent) 76.dp else 64.dp)
            .semantics {
                contentDescription = description
                role = Role.Button
            },
    ) {
        Surface(
            shape = CircleShape,
            color = if (prominent) accent.copy(alpha = 0.16f) else Color.Transparent,
            contentColor = if (enabled) (if (prominent) accent else foreground) else foreground.copy(alpha = 0.35f),
        ) {
            Box(modifier = Modifier.size(if (prominent) 64.dp else 52.dp), contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = if (enabled) (if (prominent) accent else foreground) else foreground.copy(alpha = 0.35f),
                    modifier = Modifier.size(if (prominent) 34.dp else 27.dp),
                )
            }
        }
    }
}

private fun highlightedLine(
    line: KaraokeLine,
    positionMs: Long,
    foreground: Color,
    accent: Color,
): AnnotatedString = buildAnnotatedString {
    if (line.words.isEmpty()) {
        withStyle(SpanStyle(color = if (positionMs >= line.timeMs) accent else foreground)) { append(line.text) }
        return@buildAnnotatedString
    }
    var cursor = 0
    line.words.forEach { word ->
        val start = line.text.indexOf(word.text, cursor).takeIf { it >= cursor } ?: return@forEach
        append(line.text.substring(cursor, start))
        val end = (start + word.text.length).coerceAtMost(line.text.length)
        val sung = word.sungCharacterCount(positionMs).coerceIn(0, end - start)
        if (sung > 0) withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold)) {
            append(line.text.substring(start, start + sung))
        }
        if (start + sung < end) withStyle(SpanStyle(color = foreground)) {
            append(line.text.substring(start + sung, end))
        }
        cursor = end
    }
    if (cursor < line.text.length) append(line.text.substring(cursor))
}
