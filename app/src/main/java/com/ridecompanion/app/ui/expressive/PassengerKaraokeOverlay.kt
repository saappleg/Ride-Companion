package com.ridecompanion.app.ui.expressive

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import android.animation.ValueAnimator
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
    artwork: ImageBitmap? = null,
) {
    val foreground = if (isNightMode) Color(0xFFF9F8FF) else Color(0xFF201733)
    val secondary = if (isNightMode) Color(0xFFD1CDE6) else Color(0xFF46375E)
    val accent = if (isNightMode) Color(0xFFFFD77C) else Color(0xFF5621A1)
    val sky = if (isNightMode) listOf(Color(0xFF30205C), Color(0xFF14142E), Color(0xFF093445))
        else listOf(Color(0xFFE9DEFF), Color(0xFFFFF4EE), Color(0xFFC5F5F1))
    val compact = LocalConfiguration.current.screenHeightDp < 520 || LocalDensity.current.fontScale > 1.3f
    Box(modifier = modifier.fillMaxSize().drawBehind {
        drawRect(Brush.linearGradient(sky))
        val glow = if (isNightMode) Color(0xFFBB4DFF) else Color(0xFFA061FF)
        val rim = if (isNightMode) Color(0xFF10E3BC) else Color(0xFF0DB0BF)
        drawRect(Brush.radialGradient(listOf(glow.copy(alpha = .32f), Color.Transparent),
            Offset(size.width * .09f, 0f), size.width * .52f))
        drawRect(Brush.radialGradient(listOf(rim.copy(alpha = .23f), Color.Transparent),
            Offset(size.width, size.height), size.width * .48f))
        // Keep the middle clear for long lyric lines. The arcs are decorative, not audio levels.
        val w = size.width
        val h = size.height
        repeat(13) { index ->
            val t = index / 12f
            val wave = Path().apply {
                moveTo(0f, h * (.60f + .28f * t))
                cubicTo(w * .16f, h * (.96f - .27f * t), w * .24f, h * (.82f + .19f * t), w * .45f, h * 1.03f)
                moveTo(w, h * (.54f + .34f * t))
                cubicTo(w * .83f, h * (1.04f - .42f * t), w * .75f, h * (.73f + .24f * t), w * .56f, h * 1.03f)
            }
            drawPath(wave, Brush.horizontalGradient(listOf(glow, Color.Transparent, rim)),
                alpha = if (isNightMode) .42f else .30f, style = Stroke(width = 1.2.dp.toPx()))
        }
    }) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = if (compact) 12.dp else 24.dp, vertical = if (compact) 6.dp else 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val cover = Modifier.size(if (compact) 52.dp else 84.dp).clip(RoundedCornerShape(16.dp))
                if (artwork != null) {
                    Image(artwork, null, cover, contentScale = ContentScale.Crop)
                } else {
                    Box(cover.background(Brush.linearGradient(listOf(Color(0xFF713DB4), Color(0xFF156582)))),
                        contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_tab_music), null, Modifier.size(32.dp), tint = Color.White)
                    }
                }
                Spacer(Modifier.width(14.dp))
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
                    SyncedKaraokeLines(
                        snapshot = snapshot,
                        copy = copy,
                        foreground = foreground,
                        secondary = secondary,
                        accent = accent,
                        compact = compact,
                    )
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
private fun SyncedKaraokeLines(
    snapshot: KaraokeSnapshot,
    copy: PassengerKaraokeCopy,
    foreground: Color,
    secondary: Color,
    accent: Color,
    compact: Boolean,
) {
    var elapsedRealtimeMs by remember { androidx.compose.runtime.mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val latestSnapshot by rememberUpdatedState(snapshot)
    val reducedMotion = !ValueAnimator.areAnimatorsEnabled()
    LaunchedEffect(snapshot.track, snapshot.isPlaying, snapshot.available, reducedMotion) {
        elapsedRealtimeMs = SystemClock.elapsedRealtime()
        while (latestSnapshot.isPlaying && latestSnapshot.available && !reducedMotion) {
            delay(100L)
            elapsedRealtimeMs = SystemClock.elapsedRealtime()
        }
    }
    val positionMs = KaraokeLyrics.estimatePositionMs(snapshot, elapsedRealtimeMs)
    val activeIndex = KaraokeLyrics.activeLineIndexAt(snapshot.lines, positionMs, snapshot.activeLineIndex)
    val current = KaraokeLyrics.activeLine(snapshot.lines, activeIndex)
    val previous = snapshot.lines.lastOrNull { it.index < activeIndex && it.text.isNotBlank() }
    val next = snapshot.lines.firstOrNull { it.index > activeIndex && it.text.isNotBlank() }

    if (previous != null && !compact) {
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
            text = if (previous == null && next != null) copy.lyricsStartSoon else copy.instrumental,
            color = secondary,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        )
    } else {
        Text(
            text = highlightedLine(current, positionMs, foreground, accent),
            color = foreground,
            fontSize = if (compact) 26.sp else 40.sp,
            lineHeight = if (compact) 32.sp else 50.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        )
        if (current.endMs > current.timeMs) {
            val progress = ((positionMs - current.timeMs).toFloat() / (current.endMs - current.timeMs)).coerceIn(0f, 1f)
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth(.46f).height(5.dp).clip(CircleShape).background(foreground.copy(alpha = .17f))) {
                Box(Modifier.fillMaxWidth(progress).height(5.dp).background(accent))
            }
        }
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
            fontSize = if (compact) 17.sp else 22.sp,
            lineHeight = if (compact) 22.sp else 30.sp,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        )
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
