package com.ridecompanion.app.ui.expressive

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the Material color roles and the extended design tokens against WCAG AA regressions.
 * UI tests cannot run on CI here, so these token-level checks keep contrast verified on the JVM.
 */
class ThemeContrastTest {
    private val failures = mutableListOf<String>()

    private fun contrast(foreground: Color, background: Color): Double {
        val first = foreground.luminance().toDouble()
        val second = background.luminance().toDouble()
        return (maxOf(first, second) + 0.05) / (minOf(first, second) + 0.05)
    }

    private fun requireContrast(
        label: String,
        foreground: Color,
        background: Color,
        minimum: Double,
    ) {
        val ratio = contrast(foreground, background)
        if (ratio < minimum) {
            failures += "$label: %.2f:1 (needs %.1f:1)".format(ratio, minimum)
        }
    }

    private fun verify(name: String, block: () -> Unit) {
        block()
        assertTrue("$name contrast failures:\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    private fun checkRoles(scheme: ColorScheme) {
        requireContrast("onPrimary on primary", scheme.onPrimary, scheme.primary, TEXT_AA)
        requireContrast("onPrimaryContainer on primaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer, TEXT_AA)
        requireContrast("onSecondary on secondary", scheme.onSecondary, scheme.secondary, TEXT_AA)
        requireContrast("onSecondaryContainer on secondaryContainer", scheme.onSecondaryContainer, scheme.secondaryContainer, TEXT_AA)
        requireContrast("onTertiary on tertiary", scheme.onTertiary, scheme.tertiary, TEXT_AA)
        requireContrast("onTertiaryContainer on tertiaryContainer", scheme.onTertiaryContainer, scheme.tertiaryContainer, TEXT_AA)
        requireContrast("onBackground on background", scheme.onBackground, scheme.background, TEXT_AA)
        requireContrast("onSurface on surface", scheme.onSurface, scheme.surface, TEXT_AA)
        requireContrast("onSurfaceVariant on surfaceVariant", scheme.onSurfaceVariant, scheme.surfaceVariant, TEXT_AA)
        requireContrast("onError on error", scheme.onError, scheme.error, TEXT_AA)
        requireContrast("onErrorContainer on errorContainer", scheme.onErrorContainer, scheme.errorContainer, TEXT_AA)
        requireContrast("inverseOnSurface on inverseSurface", scheme.inverseOnSurface, scheme.inverseSurface, TEXT_AA)
        requireContrast("inversePrimary on inverseSurface", scheme.inversePrimary, scheme.inverseSurface, TEXT_AA)
        val surfaces = listOf(
            "surfaceDim" to scheme.surfaceDim,
            "surfaceBright" to scheme.surfaceBright,
            "surfaceContainerLowest" to scheme.surfaceContainerLowest,
            "surfaceContainerLow" to scheme.surfaceContainerLow,
            "surfaceContainer" to scheme.surfaceContainer,
            "surfaceContainerHigh" to scheme.surfaceContainerHigh,
            "surfaceContainerHighest" to scheme.surfaceContainerHighest,
        )
        for ((label, surface) in surfaces) {
            requireContrast("onSurface on $label", scheme.onSurface, surface, TEXT_AA)
            requireContrast("onSurfaceVariant on $label", scheme.onSurfaceVariant, surface, TEXT_AA)
            requireContrast("primary on $label", scheme.primary, surface, TEXT_AA)
            requireContrast("error on $label", scheme.error, surface, TEXT_AA)
        }
        requireContrast("primary on secondaryContainer", scheme.primary, scheme.secondaryContainer, TEXT_AA)
        requireContrast("onSecondaryContainer on secondaryContainer", scheme.onSecondaryContainer, scheme.secondaryContainer, TEXT_AA)
    }

    @Test
    fun materialColorRolesMeetAaContrastInBothThemes() = verify("Material color roles") {
        checkRoles(LightColors)
        checkRoles(DarkColors)
        requireContrast("onPrimaryContainer on primaryContainer (light)", LightColors.onPrimaryContainer, LightColors.primaryContainer, TEXT_AA)
        requireContrast("onPrimaryContainer on primaryContainer (dark)", DarkColors.onPrimaryContainer, DarkColors.primaryContainer, TEXT_AA)
    }

    @Test
    fun homeHeaderKeepsTextReadableAcrossTheCopyArea() = verify("Home header") {
        for (night in listOf(false, true)) {
            val palette = homeHeaderPalette(night)
            // Copy uses up to 77% of the header width; sample the gradient across that span.
            for (step in 0..100) {
                val sample = gradientAt(palette.sky, step / 100f * COPY_WIDTH_FRACTION)
                requireContrast("header ink (night=$night) at ${step}%", palette.ink, sample, TEXT_AA)
            }
        }
    }

    @Test
    fun dockPaletteMeetsContrastOnCharcoalSurfaces() = verify("Dock") {
        for (foreground in listOf("Text" to DockColors.Text, "Muted" to DockColors.Muted, "Accent" to DockColors.Accent)) {
            requireContrast("${foreground.first} on Bar", foreground.second, DockColors.Bar, TEXT_AA)
            requireContrast("${foreground.first} on Widget", foreground.second, DockColors.Widget, TEXT_AA)
        }
        requireContrast("Connected on Bar", DockColors.Connected, DockColors.Bar, TEXT_AA)
        requireContrast("Disconnected on Bar", DockColors.Disconnected, DockColors.Bar, TEXT_AA)
        requireContrast("Text on Selected", DockColors.Text, DockColors.Selected, TEXT_AA)
        requireContrast("Accent on Selected", DockColors.Accent, DockColors.Selected, TEXT_AA)
        requireContrast("Selected on Bar", DockColors.Selected, DockColors.Bar, NON_TEXT_AA)
        requireContrast("Border on Bar", DockColors.Border, DockColors.Bar, NON_TEXT_AA)
        requireContrast("Border on Widget", DockColors.Border, DockColors.Widget, NON_TEXT_AA)
        requireContrast("Accent border on Selected", DockColors.Accent, DockColors.Selected, NON_TEXT_AA)
    }

    @Test
    fun karaokePaletteMeetsContrastOnEverySkyStop() = verify("Karaoke") {
        for (night in listOf(false, true)) {
            val palette = karaokeColors(night)
            for ((index, stop) in palette.sky.withIndex()) {
                requireContrast("foreground on sky[$index] (night=$night)", palette.foreground, stop, TEXT_AA)
                requireContrast("secondary on sky[$index] (night=$night)", palette.secondary, stop, TEXT_AA)
                requireContrast("accent on sky[$index] (night=$night)", palette.accent, stop, TEXT_AA)
            }
        }
    }

    @Test
    fun weatherPaletteMeetsContrastOnSkyAndTiles() = verify("Weather") {
        for (night in listOf(false, true)) {
            val palette = weatherSkyPalette(night)
            requireContrast("skyInk on skyTop (night=$night)", palette.skyInk, palette.skyTop, TEXT_AA)
            requireContrast("skyInk on skyBottom (night=$night)", palette.skyInk, palette.skyBottom, TEXT_AA)
            requireContrast("tileInk on tile (night=$night)", palette.tileInk, palette.tile, TEXT_AA)
            requireContrast("tileMuted on tile (night=$night)", palette.tileMuted, palette.tile, TEXT_AA)
            requireContrast("accent on tile (night=$night)", palette.accent, palette.tile, TEXT_AA)
        }
    }

    @Test
    fun homeTileTonesKeepInkReadable() = verify("Home tile tones") {
        val tones = listOf(
            "Music" to HomeTileTones.Music,
            "Comfort" to HomeTileTones.Comfort,
            "Karaoke" to HomeTileTones.Karaoke,
            "Games" to HomeTileTones.Games,
            "Wifi" to HomeTileTones.Wifi,
            "Ride" to HomeTileTones.Ride,
            "Rest" to HomeTileTones.Rest,
        )
        for ((label, tone) in tones) {
            requireContrast("$label ink", HomeTileTones.Ink, tone, TEXT_AA)
        }
    }

    @Test
    fun steadlaneColorsMeetContrastOnTheirSurfaces() = verify("Steadlane") {
        requireContrast("Evergreen on QR surface", SteadlaneColors.Evergreen, QrCodeSurface, TEXT_AA)
        requireContrast("InkOnLightCard on QR surface", SteadlaneColors.InkOnLightCard, QrCodeSurface, TEXT_AA)
        requireContrast("Evergreen on light surfaceContainerHigh", SteadlaneColors.Evergreen, LightColors.surfaceContainerHigh, TEXT_AA)
        requireContrast("OnDark on dark surface", SteadlaneColors.OnDark, DarkColors.surface, TEXT_AA)
        requireContrast("OnDarkContainer on dark surfaceContainerHigh", SteadlaneColors.OnDarkContainer, DarkColors.surfaceContainerHigh, TEXT_AA)
    }

    private fun gradientAt(stops: List<Color>, fraction: Float): Color {
        val clamped = fraction.coerceIn(0f, 1f)
        val scaled = clamped * (stops.size - 1)
        val index = scaled.toInt().coerceAtMost(stops.size - 2)
        val local = scaled - index
        val start = stops[index]
        val end = stops[index + 1]
        return Color(
            red = start.red + (end.red - start.red) * local,
            green = start.green + (end.green - start.green) * local,
            blue = start.blue + (end.blue - start.blue) * local,
            alpha = 1f,
        )
    }

    private companion object {
        const val TEXT_AA = 4.5
        const val NON_TEXT_AA = 3.0
        const val COPY_WIDTH_FRACTION = 0.77f
    }
}
