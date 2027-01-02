package com.ridecompanion.app.ui.expressive

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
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

internal val LightColors = lightColorScheme(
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
    inverseSurface = Color(0xFF2F3531),
    inverseOnSurface = Color(0xFFEFF5EF),
    inversePrimary = Color(0xFFA8C9B1),
    surfaceTint = Color(0xFF2D5945),
    scrim = Color(0xFF000000),
)

internal val DarkColors = darkColorScheme(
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
    inverseSurface = Color(0xFFE4E9E3),
    inverseOnSurface = Color(0xFF1B211D),
    inversePrimary = Color(0xFF2D5945),
    surfaceTint = Color(0xFFA8C9B1),
    scrim = Color(0xFF000000),
)

/** Material 3 Expressive corner scale: 4, 8, 12, 16, 20, 28, 32, and 48dp. */
private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    largeIncreased = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
    extraLargeIncreased = RoundedCornerShape(32.dp),
    extraExtraLarge = RoundedCornerShape(48.dp),
)

private val DisplayLargeStyle = TextStyle(
    fontSize = 57.sp,
    lineHeight = 64.sp,
    fontWeight = FontWeight.Medium,
    letterSpacing = (-0.25).sp,
)
private val DisplayMediumStyle = TextStyle(fontSize = 45.sp, lineHeight = 52.sp, fontWeight = FontWeight.Medium)
private val DisplaySmallStyle = TextStyle(fontSize = 36.sp, lineHeight = 44.sp, fontWeight = FontWeight.SemiBold)
private val HeadlineLargeStyle = TextStyle(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.SemiBold)
private val HeadlineMediumStyle = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold)
private val HeadlineSmallStyle = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold)
private val TitleLargeStyle = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)
private val TitleMediumStyle = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
private val TitleSmallStyle = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
private val BodyLargeStyle = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal)
private val BodyMediumStyle = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal)
private val BodySmallStyle = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal)
private val LabelLargeStyle = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
private val LabelMediumStyle = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
private val LabelSmallStyle = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)

/**
 * Every baseline style has a matching emphasized style one weight step heavier, as the
 * Material 3 type scale requires when a product overrides the baseline styles.
 */
private val ExpressiveTypography = Typography(
    displayLarge = DisplayLargeStyle,
    displayMedium = DisplayMediumStyle,
    displaySmall = DisplaySmallStyle,
    headlineLarge = HeadlineLargeStyle,
    headlineMedium = HeadlineMediumStyle,
    headlineSmall = HeadlineSmallStyle,
    titleLarge = TitleLargeStyle,
    titleMedium = TitleMediumStyle,
    titleSmall = TitleSmallStyle,
    bodyLarge = BodyLargeStyle,
    bodyMedium = BodyMediumStyle,
    bodySmall = BodySmallStyle,
    labelLarge = LabelLargeStyle,
    labelMedium = LabelMediumStyle,
    labelSmall = LabelSmallStyle,
    displayLargeEmphasized = DisplayLargeStyle.copy(fontWeight = FontWeight.SemiBold),
    displayMediumEmphasized = DisplayMediumStyle.copy(fontWeight = FontWeight.SemiBold),
    displaySmallEmphasized = DisplaySmallStyle.copy(fontWeight = FontWeight.Bold),
    headlineLargeEmphasized = HeadlineLargeStyle.copy(fontWeight = FontWeight.Bold),
    headlineMediumEmphasized = HeadlineMediumStyle.copy(fontWeight = FontWeight.Bold),
    headlineSmallEmphasized = HeadlineSmallStyle.copy(fontWeight = FontWeight.Bold),
    titleLargeEmphasized = TitleLargeStyle.copy(fontWeight = FontWeight.Bold),
    titleMediumEmphasized = TitleMediumStyle.copy(fontWeight = FontWeight.Bold),
    titleSmallEmphasized = TitleSmallStyle.copy(fontWeight = FontWeight.Bold),
    bodyLargeEmphasized = BodyLargeStyle.copy(fontWeight = FontWeight.Medium),
    bodyMediumEmphasized = BodyMediumStyle.copy(fontWeight = FontWeight.Medium),
    bodySmallEmphasized = BodySmallStyle.copy(fontWeight = FontWeight.Medium),
    labelLargeEmphasized = LabelLargeStyle.copy(fontWeight = FontWeight.Bold),
    labelMediumEmphasized = LabelMediumStyle.copy(fontWeight = FontWeight.Bold),
    labelSmallEmphasized = LabelSmallStyle.copy(fontWeight = FontWeight.Bold),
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

// ---------------------------------------------------------------------------------------------
// Extended design tokens. Raw color values stay in this file so feature UI reads named tokens
// that have been contrast-checked against the Material color roles.
// ---------------------------------------------------------------------------------------------

/** White behind QR codes is required for reliable scanning in both themes. */
internal val QrCodeSurface = Color(0xFFFFFFFF)

/**
 * Android Auto inspired charcoal dock palette. Every text pair on [Bar], [Widget], and [Selected]
 * meets WCAG AA 4.5:1, and [Border] and [Selected] meet the 3:1 non-text contrast minimum.
 */
internal object DockColors {
    val Bar = Color(0xFF090B0C)
    val Widget = Color(0xFF202426)
    val ArtworkPlaceholder = Color(0xFF39464B)
    val Border = Color(0xFF627176)
    val Text = Color(0xFFF4F7F8)
    val Muted = Color(0xFFB7C1C4)
    val Accent = Color(0xFFBDEBC6)
    val Selected = Color(0xFF3F674C)
    val Connected = Color(0xFFBDEBC6)
    val Disconnected = Color(0xFFFFB4A9)
    val PlayButton = Color(0xFF3B4244)
    val DisabledPlayButton = Color(0xFF303638)
}

/** Steadlane brand colors used by the ride-following panel and booking screen. */
internal object SteadlaneColors {
    val Evergreen = Color(0xFF123D38)
    val OnDark = Color(0xFF7FD1C4)
    val OnDarkContainer = Color(0xFF63D2C1)
    val InkOnLightCard = Color(0xFF42544F)
    val OnBrand = Color(0xFFFFFFFF)
}

/** Decorative category tones for the Home dashboard tiles; [Ink] passes AA on every tone. */
internal object HomeTileTones {
    val Music = Color(0xFF38CEB4)
    val Comfort = Color(0xFFFFA661)
    val Karaoke = Color(0xFFBE96FF)
    val Games = Color(0xFF7AB7FF)
    val Wifi = Color(0xFF59CADB)
    val Ride = Color(0xFF3A9D8F)
    val Rest = Color(0xFF989FFF)
    val Ink = Color(0xFF102132)
    val BrandBadge = Color(0xFF123D38)
}

/** Home welcome header sky. Both gradients keep white text at 4.5:1 or more across the copy area. */
internal data class HomeHeaderPalette(
    val sky: List<Color>,
    val ink: Color,
    val sun: Color,
    val ridgeFar: Color,
    val ridgeMid: Color,
    val ridgeNear: Color,
)

internal fun homeHeaderPalette(night: Boolean): HomeHeaderPalette = HomeHeaderPalette(
    sky = if (night) {
        listOf(Color(0xFF142B41), Color(0xFF215265), Color(0xFF955C68))
    } else {
        listOf(Color(0xFF11424F), Color(0xFF145A61), Color(0xFF8C4A3A))
    },
    ink = Color(0xFFFFFFFF),
    sun = Color(0xFFFFDEA5),
    ridgeFar = Color(0xFF336178),
    ridgeMid = Color(0xFF173E52),
    ridgeNear = Color(0xFF102E40),
)

/** Karaoke overlay palette. Text and accent pairs pass AA 4.5:1 on every sky stop. */
internal data class KaraokeColors(
    val foreground: Color,
    val secondary: Color,
    val accent: Color,
    val sky: List<Color>,
    val glow: Color,
    val rim: Color,
    val artworkCover: List<Color>,
    val onArtwork: Color,
)

internal fun karaokeColors(isNightMode: Boolean): KaraokeColors = if (isNightMode) {
    KaraokeColors(
        foreground = Color(0xFFF9F8FF),
        secondary = Color(0xFFD1CDE6),
        accent = Color(0xFFFFD77C),
        sky = listOf(Color(0xFF30205C), Color(0xFF14142E), Color(0xFF093445)),
        glow = Color(0xFFBB4DFF),
        rim = Color(0xFF10E3BC),
        artworkCover = listOf(Color(0xFF713DB4), Color(0xFF156582)),
        onArtwork = Color(0xFFFFFFFF),
    )
} else {
    KaraokeColors(
        foreground = Color(0xFF201733),
        secondary = Color(0xFF46375E),
        accent = Color(0xFF5621A1),
        sky = listOf(Color(0xFFE9DEFF), Color(0xFFFFF4EE), Color(0xFFC5F5F1)),
        glow = Color(0xFFA061FF),
        rim = Color(0xFF0DB0BF),
        artworkCover = listOf(Color(0xFF713DB4), Color(0xFF156582)),
        onArtwork = Color(0xFFFFFFFF),
    )
}

/** Blue sky forecast palette. [skyInk] stays at 4.5:1 or more on both sky stops. */
internal data class WeatherSkyPalette(
    val skyTop: Color,
    val skyBottom: Color,
    val skyInk: Color,
    val tile: Color,
    val tileInk: Color,
    val tileMuted: Color,
    val accent: Color,
    val tileBorder: Color,
)

internal fun weatherSkyPalette(night: Boolean): WeatherSkyPalette = if (night) {
    WeatherSkyPalette(
        skyTop = Color(0xFF0D2734),
        skyBottom = Color(0xFF184454),
        skyInk = Color(0xFFFFFFFF),
        tile = Color(0xFF1F4657),
        tileInk = Color(0xFFF2FAFD),
        tileMuted = Color(0xFFBBD7E3),
        accent = Color(0xFF8AD9F5),
        tileBorder = Color(0x73FFFFFF),
    )
} else {
    WeatherSkyPalette(
        skyTop = Color(0xFF155E7E),
        skyBottom = Color(0xFF237494),
        skyInk = Color(0xFFFFFFFF),
        tile = Color(0xFFF4FBFE),
        tileInk = Color(0xFF103545),
        tileMuted = Color(0xFF3F6879),
        accent = Color(0xFF176A93),
        tileBorder = Color(0x73FFFFFF),
    )
}

/** Illustration colors for the drawn weather icons. */
internal object WeatherGlyphColors {
    val CloudOutline = Color(0xFF4F95B8)
    val CloudFill = Color(0xFFF2FBFE)
    val CloudShade = Color(0xFFD2EAF6)
    val RainBlue = Color(0xFF2B8FD3)
    val SnowBlue = Color(0xFF6DB9DF)
    val SunFill = Color(0xFFFFC83D)
    val SunRay = Color(0xFFFF9C2E)
    val SunLight = Color(0xFFFFE59A)
    val BoltFill = Color(0xFFFFC83D)
    val FogBlue = Color(0xFF7FB4CA)
}
