package com.ridecompanion.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

data class WeatherCoordinates(val latitude: Double, val longitude: Double)

/**
 * Reads the phone's approximate location for automatic weather.
 * Call [currentCoordinates] and [resolveAreaName] from a background thread only.
 * Coordinates are never logged.
 */
object WeatherLocationResolver {
    private const val CURRENT_FIX_TIMEOUT_SECONDS = 2L

    fun hasLocationPermission(context: Context): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (coarse) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun currentCoordinates(context: Context): WeatherCoordinates? {
        if (!hasLocationPermission(context)) return null
        val manager = runCatching {
            context.getSystemService(LocationManager::class.java)
        }.getOrNull() ?: return null

        val enabledProviders = runCatching {
            listOf(
                LocationManager.NETWORK_PROVIDER,
                LocationManager.GPS_PROVIDER,
            ).filter { provider ->
                runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
            }
        }.getOrDefault(emptyList())

        if (Build.VERSION.SDK_INT >= 30) {
            for (provider in enabledProviders) {
                val location = runCatching { requestSingleFix(manager, provider) }
                    .getOrNull()
                location?.toCoordinatesOrNull()?.let { return it }
            }
        }

        return freshestLastKnownLocation(manager, enabledProviders)?.toCoordinatesOrNull()
    }

    @RequiresApi(Build.VERSION_CODES.R)
    @SuppressLint("MissingPermission")
    private fun requestSingleFix(manager: LocationManager, provider: String): Location? {
        val latch = CountDownLatch(1)
        val result = AtomicReference<Location?>()
        val cancellation = CancellationSignal()
        try {
            manager.getCurrentLocation(
                provider,
                cancellation,
                { runnable -> runnable.run() },
            ) { location ->
                if (location != null) result.set(location)
                latch.countDown()
            }
            val finished = latch.await(CURRENT_FIX_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            if (!finished) {
                cancellation.cancel()
                return null
            }
            return result.get()
        } catch (_: Exception) {
            cancellation.cancel()
            return null
        }
    }

    @SuppressLint("MissingPermission")
    private fun freshestLastKnownLocation(
        manager: LocationManager,
        enabledProviders: List<String>,
    ): Location? {
        val providers = buildList {
            addAll(enabledProviders)
            if (LocationManager.PASSIVE_PROVIDER !in this) add(LocationManager.PASSIVE_PROVIDER)
        }
        return providers.mapNotNull { provider ->
            runCatching {
                if (!manager.isProviderEnabled(provider)) return@runCatching null
                manager.getLastKnownLocation(provider)
            }.getOrNull()
        }.filter { it.isValidForWeather() }
            .maxByOrNull { it.elapsedRealtimeNanos }
    }

    fun resolveAreaName(context: Context, coordinates: WeatherCoordinates): String {
        if (!isValidCoordinates(coordinates.latitude, coordinates.longitude)) return ""
        return runCatching {
            if (!Geocoder.isPresent()) return@runCatching ""
            val geocoder = Geocoder(context, Locale.getDefault())
            @Suppress("DEPRECATION")
            val addresses: List<Address>? = geocoder.getFromLocation(
                coordinates.latitude,
                coordinates.longitude,
                1,
            )
            val address = addresses?.firstOrNull() ?: return@runCatching ""
            readableAreaName(address)
        }.getOrDefault("")
    }

    private fun readableAreaName(address: Address): String {
        val locality = address.locality?.trim().orEmpty()
        val subAdminArea = address.subAdminArea?.trim().orEmpty()
        val adminArea = address.adminArea?.trim().orEmpty()
        val country = address.countryName?.trim().orEmpty()
        val primary = locality.ifBlank { subAdminArea }.ifBlank { adminArea }
        val parts = mutableListOf<String>()
        if (primary.isNotBlank()) parts += primary
        if (adminArea.isNotBlank() && parts.none { it.equals(adminArea, ignoreCase = true) }) {
            parts += adminArea
        }
        if (parts.isEmpty() && country.isNotBlank()) parts += country
        return parts.joinToString(", ")
    }

    internal fun isValidCoordinates(latitude: Double, longitude: Double): Boolean =
        latitude.isFinite() && longitude.isFinite() &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0

    private fun Location.isValidForWeather(): Boolean =
        isValidCoordinates(latitude, longitude)

    private fun Location.toCoordinatesOrNull(): WeatherCoordinates? =
        if (isValidForWeather()) WeatherCoordinates(latitude, longitude) else null
}
