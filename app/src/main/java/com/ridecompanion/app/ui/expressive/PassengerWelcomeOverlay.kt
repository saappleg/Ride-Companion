package com.ridecompanion.app.ui.expressive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Full-screen passenger welcome shown once when the driver enters a new rider name.
 * The screen is one large tap target that returns the rider to the ride experience.
 */
@Composable
fun PassengerWelcomeOverlay(
    riderName: String,
    copy: PassengerScreenCopy,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val trimmedName = riderName.trim()
    val greeting = if (trimmedName.isBlank()) {
        copy.text("Welcome")
    } else {
        "${copy.text("Welcome")}, $trimmedName"
    }
    val continueLabel = copy.text("Tap here to continue your experience")

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < 520.dp || maxWidth < 820.dp || LocalDensity.current.fontScale > 1.35f
            val horizontalPadding = if (compact) 24.dp else 56.dp
            val verticalPadding = if (compact) 20.dp else 40.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics(mergeDescendants = true) { role = Role.Button }
                    .clickable(role = Role.Button, onClickLabel = continueLabel, onClick = onContinue)
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.Start,
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        Text(
                            text = greeting,
                            style = if (compact) {
                                MaterialTheme.typography.displaySmall
                            } else {
                                MaterialTheme.typography.displayLarge
                            },
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                        Spacer(Modifier.height(if (compact) 12.dp else 20.dp))
                        Text(
                            text = copy.text("Hope you enjoy your ride."),
                            style = if (compact) {
                                MaterialTheme.typography.titleLarge
                            } else {
                                MaterialTheme.typography.headlineSmall
                            },
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.widthIn(max = 560.dp),
                        )
                        Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
                        Text(
                            text = copy.text("If you need anything, please ask."),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.widthIn(max = 560.dp),
                        )
                        Spacer(Modifier.height(if (compact) 20.dp else 32.dp))
                        HorizontalDivider(
                            modifier = Modifier.widthIn(max = 480.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
                        Text(
                            text = continueLabel,
                            style = if (compact) {
                                MaterialTheme.typography.titleMedium
                            } else {
                                MaterialTheme.typography.titleLarge
                            },
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            textDecoration = TextDecoration.Underline,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}
