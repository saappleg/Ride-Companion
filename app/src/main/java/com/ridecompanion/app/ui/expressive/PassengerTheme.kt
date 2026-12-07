package com.ridecompanion.app.ui.expressive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF2D5945),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE9DE),
    onPrimaryContainer = Color(0xFF183626),
    secondary = Color(0xFF526B5B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE5ECE5),
    onSecondaryContainer = Color(0xFF24372B),
    tertiary = Color(0xFF5E6D61),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE4EAE3),
    onTertiaryContainer = Color(0xFF26372B),
    background = Color(0xFFF6F4EE),
    onBackground = Color(0xFF1B211D),
    surface = Color(0xFFFFFEFA),
    onSurface = Color(0xFF1B211D),
    surfaceDim = Color(0xFFDDDDD6),
    surfaceBright = Color(0xFFFFFEFA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9F7F1),
    surfaceContainer = Color(0xFFF3F1EA),
    surfaceContainerHigh = Color(0xFFECEAE3),
    surfaceContainerHighest = Color(0xFFE5E3DC),
    surfaceVariant = Color(0xFFE9E8E1),
    onSurfaceVariant = Color(0xFF48524B),
    outline = Color(0xFF737D75),
    outlineVariant = Color(0xFFC5CCC5),
    error = Color(0xFF9A332C),
    onError = Color.White,
    errorContainer = Color(0xFFF5DAD7),
    onErrorContainer = Color(0xFF5C1714),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA8C9B1),
    onPrimary = Color(0xFF183626),
    primaryContainer = Color(0xFF2C4C39),
    onPrimaryContainer = Color(0xFFD8EBDD),
    secondary = Color(0xFFB9CDBD),
    onSecondary = Color(0xFF293B30),
    secondaryContainer = Color(0xFF3B5042),
    onSecondaryContainer = Color(0xFFD6E5D9),
    tertiary = Color(0xFFBECABD),
    onTertiary = Color(0xFF2D3A30),
    tertiaryContainer = Color(0xFF414F43),
    onTertiaryContainer = Color(0xFFDCE7DC),
    background = Color(0xFF151A17),
    onBackground = Color(0xFFE4E9E3),
    surface = Color(0xFF1E2520),
    onSurface = Color(0xFFE4E9E3),
    surfaceDim = Color(0xFF111713),
    surfaceBright = Color(0xFF3A423D),
    surfaceContainerLowest = Color(0xFF0D120F),
    surfaceContainerLow = Color(0xFF171D19),
    surfaceContainer = Color(0xFF1B221D),
    surfaceContainerHigh = Color(0xFF222A25),
    surfaceContainerHighest = Color(0xFF2B332D),
    surfaceVariant = Color(0xFF38423B),
    onSurfaceVariant = Color(0xFFD0DAD1),
    outline = Color(0xFF8A9A8E),
    outlineVariant = Color(0xFF4B584E),
    error = Color(0xFFFFB4A9),
    onError = Color(0xFF5C1714),
    errorContainer = Color(0xFF792B25),
    onErrorContainer = Color(0xFFFFDAD5),
)

private val ExpressiveShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(36.dp),
)

private val ExpressiveTypography = Typography(
    displayLarge = TextStyle(
        fontSize = 57.sp,
        lineHeight = 64.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.25).sp,
    ),
    displayMedium = TextStyle(
        fontSize = 45.sp,
        lineHeight = 52.sp,
        fontWeight = FontWeight.Medium,
    ),
    displaySmall = TextStyle(
        fontSize = 36.sp,
        lineHeight = 44.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
    ),
    headlineLarge = TextStyle(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.SemiBold),
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold),
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold),
)

/** Ride Companion's expressive M3 theme, retaining its established evergreen and warm neutral palette. */
@Composable
fun RideCompanionExpressiveTheme(
    isDark: Boolean,
    content: @Composable () -> Unit,
) {
    MaterialExpressiveTheme(
        colorScheme = if (isDark) DarkColors else LightColors,
        motionScheme = MotionScheme.expressive(),
        typography = ExpressiveTypography,
        shapes = ExpressiveShapes,
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            content()
        }
    }
}
