package com.ridecompanion.app.ui.expressive

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.ridecompanion.app.PassengerStrings

data class PassengerGameCopy(
    val title: String,
    val description: String,
    val symbol: String,
)

data class PassengerGamesCopy(
    val eyebrow: String,
    val title: String,
    val description: String,
    val playLabel: String,
    val highScoresLabel: String,
    val games: List<PassengerGameCopy>,
) {
    companion object {
        fun from(context: Context): PassengerGamesCopy {
            fun text(value: String) = PassengerStrings.translate(context, value)

            return PassengerGamesCopy(
                eyebrow = text("A LITTLE FUN FOR THE RIDE"),
                title = text("Pick a game"),
                description = text("Five quick games and high scores. No Wi-Fi or account needed."),
                playLabel = text("Play"),
                highScoresLabel = text("High scores"),
                games = listOf(
                    PassengerGameCopy(text("Trivia"), text("Quick questions"), "🧠"),
                    PassengerGameCopy(text("Brain break"), text("A calm moment"), "🌿"),
                    PassengerGameCopy(text("Word scramble"), text("Unscramble words"), "🔤"),
                    PassengerGameCopy(text("Memory match"), text("Find matching pairs"), "🧩"),
                    PassengerGameCopy(text("Find differences"), text("Spot what changed"), "👀"),
                ),
            )
        }
    }
}

/** A tablet-friendly, offline game chooser. Game state and navigation remain owned by the host. */
@Composable
fun PassengerGamesLobby(
    copy: PassengerGamesCopy,
    onTrivia: () -> Unit,
    onBrainBreak: () -> Unit,
    onWordScramble: () -> Unit,
    onMemoryMatch: () -> Unit,
    onFindDifferences: () -> Unit,
    onHighScores: () -> Unit,
    modifier: Modifier = Modifier,
    textScale: Float = 1f,
) {
    val systemDensity = LocalDensity.current
    val safeTextScale = textScale.coerceIn(0.85f, 1.8f)
    val callbacks = listOf(onTrivia, onBrainBreak, onWordScramble, onMemoryMatch, onFindDifferences)
    val gameCards = copy.games.take(callbacks.size).mapIndexed { index, game ->
        GameCard(game, callbacks[index], copy.playLabel, featured = index == 0)
    }

    CompositionLocalProvider(
        LocalDensity provides Density(
            density = systemDensity.density,
            fontScale = systemDensity.fontScale * safeTextScale,
        ),
    ) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = copy.title,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = copy.description,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                gameCards.forEach { card ->
                    GameChoiceButton(card = card, modifier = Modifier.fillMaxWidth())
                }
            }

            OutlinedButton(
                onClick = onHighScores,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
            ) {
                Text(copy.highScoresLabel, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

private data class GameCard(
    val copy: PassengerGameCopy,
    val onClick: () -> Unit,
    val playLabel: String,
    val featured: Boolean,
)

@Composable
private fun GameChoiceButton(
    card: GameCard,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (card.featured) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = if (card.featured) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val supportColor = if (card.featured) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        onClick = card.onClick,
        modifier = modifier
            .heightIn(min = 78.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "${card.copy.title}. ${card.copy.description}. ${card.playLabel}"
            },
        shape = MaterialTheme.shapes.largeIncreased,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(card.copy.symbol, style = MaterialTheme.typography.headlineSmall)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = card.copy.title,
                    color = contentColor,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = card.copy.description,
                    color = supportColor,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            Text(card.playLabel, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
    }
}
