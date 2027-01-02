package com.ridecompanion.app

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlin.math.roundToInt

data class WeatherForecastDay(
    val date: String,
    val highF: Int,
    val lowF: Int,
    val condition: String,
    val rainChance: Int,
)

data class WeatherForecastHour(
    val time: String,
    val temperatureF: Int,
    val condition: String,
    val rainChance: Int,
)

internal data class GeocodedPlace(
    val area: String,
    val latitude: Double,
    val longitude: Double,
)

object WeatherClient {
    const val PROVIDER_ID = "open_meteo"

    fun forecastForCity(city: String, apiKey: String = ""): JSONObject {
        val cleanCity = city.trim()
        if (cleanCity.isBlank()) throw IOException("Set a weather city in the passenger-facing profile first.")
        val cleanKey = apiKey.trim()
        val place = geocodeCity(cleanCity, cleanKey)
        val response = getJson(forecastUrl(place.latitude, place.longitude, cleanKey))
        return parseForecastResponse(response, place.area, System.currentTimeMillis())
    }

    fun forecastForCoordinates(
        latitude: Double,
        longitude: Double,
        area: String = "",
        apiKey: String = "",
    ): JSONObject {
        validateCoordinates(latitude, longitude)
        val cleanKey = apiKey.trim()
        val response = getJson(forecastUrl(latitude, longitude, cleanKey))
        val cleanArea = area.trim().ifBlank { "Current location" }
        return parseForecastResponse(response, cleanArea, System.currentTimeMillis())
    }

    internal fun parseGeocodeResponse(response: JSONObject, fallbackCity: String): GeocodedPlace {
        val first = response.optJSONArray("results")?.optJSONObject(0)
            ?: throw IOException("We couldn't find that city. Check the spelling and try again.")
        val latitude = first.optDouble("latitude", Double.NaN)
        val longitude = first.optDouble("longitude", Double.NaN)
        if (!isValidCoordinates(latitude, longitude)) {
            throw IOException("We couldn't find that city. Check the spelling and try again.")
        }
        val name = first.stringOrBlank("name")
        val admin1 = first.stringOrBlank("admin1")
        val area = listOf(name, admin1)
            .filter(String::isNotBlank)
            .distinct()
            .joinToString(", ")
            .ifBlank { fallbackCity.trim() }
        return GeocodedPlace(area = area, latitude = latitude, longitude = longitude)
    }

    internal fun parseForecastResponse(response: JSONObject, area: String, nowMillis: Long): JSONObject {
        val current = response.optJSONObject("current") ?: throw IOException("Current weather wasn't returned.")
        val temperature = current.optDouble("temperature_2m", Double.NaN)
        if (!temperature.isFinite()) throw IOException("Current weather wasn't returned.")

        val conditionCode = current.optInt("weather_code", -1).takeIf { it in 0..99 } ?: -1
        val precipitation = current.optDouble("precipitation", 0.0)
            .takeIf { it.isFinite() }
            ?.coerceAtLeast(0.0)
            ?: 0.0
        val condition = describeWeather(conditionCode)
        val summary = "${temperature.toInt()}°F · $condition" +
            if (precipitation > 0.0) " · Precipitation now" else ""
        val tip = weatherTip(conditionCode, precipitation, temperature)
        val cleanArea = area.trim().ifBlank { "Current location" }.take(48)

        return JSONObject()
            .put("area", cleanArea)
            .put("summary", summary.take(60))
            .put("tip", tip)
            .put("updatedAt", nowMillis)
            .put("forecast", readApiForecast(response))
            .put("hourly", readApiHourly(response))
    }

    fun encodeForecast(raw: JSONArray?): String {
        if (raw == null) return ""
        val clean = JSONArray()
        for (index in 0 until raw.length()) {
            if (clean.length() >= FORECAST_DAYS) break
            val day = readStoredForecastDay(raw.optJSONObject(index)) ?: continue
            clean.put(forecastDayToJson(day))
        }
        return if (clean.length() == 0) "" else clean.toString()
    }

    fun parseForecastDays(raw: String?): List<WeatherForecastDay> {
        val text = raw?.trim().orEmpty()
        if (text.isBlank()) return emptyList()
        val array = runCatching { JSONArray(text) }.getOrNull() ?: return emptyList()
        val days = mutableListOf<WeatherForecastDay>()
        for (index in 0 until array.length()) {
            if (days.size >= FORECAST_DAYS) break
            readStoredForecastDay(array.optJSONObject(index))?.let(days::add)
        }
        return days
    }

    fun encodeHourly(raw: JSONArray?): String {
        if (raw == null) return ""
        val clean = JSONArray()
        for (index in 0 until raw.length()) {
            if (clean.length() >= FORECAST_HOURS) break
            val hour = readStoredForecastHour(raw.optJSONObject(index)) ?: continue
            clean.put(forecastHourToJson(hour))
        }
        return if (clean.length() == 0) "" else clean.toString()
    }

    fun parseForecastHours(raw: String?): List<WeatherForecastHour> {
        val text = raw?.trim().orEmpty()
        if (text.isBlank()) return emptyList()
        val array = runCatching { JSONArray(text) }.getOrNull() ?: return emptyList()
        val hours = mutableListOf<WeatherForecastHour>()
        for (index in 0 until array.length()) {
            if (hours.size >= FORECAST_HOURS) break
            readStoredForecastHour(array.optJSONObject(index))?.let(hours::add)
        }
        return hours
    }

    fun shouldAutoRefresh(updatedAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (updatedAtMillis <= 0L) return true
        val ageMillis = nowMillis - updatedAtMillis
        if (ageMillis < 0L) return false
        return ageMillis >= AUTO_REFRESH_INTERVAL_MS
    }

    fun isCurrentConditionsFresh(updatedAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val ageMillis = nowMillis - updatedAtMillis
        return updatedAtMillis > 0L && ageMillis >= 0L && ageMillis < CURRENT_CONDITIONS_MAX_AGE_MS
    }

    internal fun isValidCoordinates(latitude: Double, longitude: Double): Boolean =
        latitude.isFinite() && longitude.isFinite() &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0

    private fun validateCoordinates(latitude: Double, longitude: Double) {
        if (!isValidCoordinates(latitude, longitude)) {
            throw IOException("Weather location isn't valid. Try again.")
        }
    }

    private fun geocodeCity(city: String, apiKey: String): GeocodedPlace {
        val host = if (apiKey.isBlank()) FREE_GEOCODING_URL else CUSTOMER_GEOCODING_URL
        val params = buildList {
            add("name=${encode(city)}")
            add("count=1")
            add("language=en")
            add("format=json")
            if (apiKey.isNotBlank()) add("apikey=${encode(apiKey)}")
        }
        return parseGeocodeResponse(getJson("$host?${params.joinToString("&")}"), city)
    }

    private fun forecastUrl(latitude: Double, longitude: Double, apiKey: String): String {
        val host = if (apiKey.isBlank()) FREE_FORECAST_URL else CUSTOMER_FORECAST_URL
        val params = buildList {
            add("latitude=$latitude")
            add("longitude=$longitude")
            add("current=temperature_2m,precipitation,weather_code")
            add("hourly=temperature_2m,weather_code,precipitation_probability")
            add("daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max")
            add("timezone=auto")
            add("forecast_days=$FORECAST_DAYS")
            add("temperature_unit=fahrenheit")
            add("precipitation_unit=inch")
            if (apiKey.isNotBlank()) add("apikey=${encode(apiKey)}")
        }
        return "$host?${params.joinToString("&")}"
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    private fun readApiForecast(response: JSONObject): JSONArray {
        val result = JSONArray()
        val daily = response.optJSONObject("daily") ?: return result
        val times = daily.optJSONArray("time") ?: return result
        val codes = daily.optJSONArray("weather_code")
        val highs = daily.optJSONArray("temperature_2m_max")
        val lows = daily.optJSONArray("temperature_2m_min")
        val rains = daily.optJSONArray("precipitation_probability_max")
        for (index in 0 until times.length()) {
            if (result.length() >= FORECAST_DAYS) break
            val date = times.stringAt(index) ?: continue
            val code = codes.intAt(index)?.takeIf { it in 0..99 } ?: continue
            val high = highs.finiteDoubleAt(index) ?: continue
            val low = lows.finiteDoubleAt(index) ?: continue
            val rain = rains.finiteDoubleAt(index)?.roundToInt()?.coerceIn(0, 100) ?: 0
            result.put(
                forecastDayToJson(
                    WeatherForecastDay(
                        date = date,
                        highF = high.roundToInt(),
                        lowF = low.roundToInt(),
                        condition = describeWeather(code),
                        rainChance = rain,
                    ),
                ),
            )
        }
        return result
    }

    private fun readApiHourly(response: JSONObject): JSONArray {
        val result = JSONArray()
        val hourly = response.optJSONObject("hourly") ?: return result
        val times = hourly.optJSONArray("time") ?: return result
        val temperatures = hourly.optJSONArray("temperature_2m")
        val codes = hourly.optJSONArray("weather_code")
        val rains = hourly.optJSONArray("precipitation_probability")
        val currentTime = response.optJSONObject("current")?.stringOrBlank("time").orEmpty().take(16)
        for (index in 0 until times.length()) {
            if (result.length() >= FORECAST_HOURS) break
            val rawTime = times.stringAt(index) ?: continue
            val slotMinute = rawTime.take(16)
            if (currentTime.isNotBlank()) {
                if (slotMinute.length < 16 || slotMinute <= currentTime) continue
            }
            val label = rawTime.substringAfter('T', "").take(5)
            if (!isValidHourLabel(label)) continue
            val temperature = temperatures.finiteDoubleAt(index) ?: continue
            val code = codes.intAt(index)?.takeIf { it in 0..99 } ?: continue
            val rain = rains.finiteDoubleAt(index)?.roundToInt()?.coerceIn(0, 100) ?: 0
            result.put(
                forecastHourToJson(
                    WeatherForecastHour(
                        time = label,
                        temperatureF = temperature.roundToInt(),
                        condition = describeWeather(code),
                        rainChance = rain,
                    ),
                ),
            )
        }
        return result
    }

    private fun readStoredForecastHour(item: JSONObject?): WeatherForecastHour? {
        if (item == null) return null
        val time = item.stringOrBlank("time")
        val temperature = item.optDouble("temperatureF", Double.NaN)
        val condition = item.stringOrBlank("condition")
        val rain = item.optDouble("rainChance", Double.NaN)
        if (!isValidHourLabel(time) || !temperature.isFinite() || condition.isBlank() || !rain.isFinite()) {
            return null
        }
        return WeatherForecastHour(
            time = time,
            temperatureF = temperature.roundToInt(),
            condition = condition,
            rainChance = rain.roundToInt().coerceIn(0, 100),
        )
    }

    private fun forecastHourToJson(hour: WeatherForecastHour): JSONObject = JSONObject()
        .put("time", hour.time)
        .put("temperatureF", hour.temperatureF)
        .put("condition", hour.condition)
        .put("rainChance", hour.rainChance)

    private fun readStoredForecastDay(item: JSONObject?): WeatherForecastDay? {
        if (item == null) return null
        val date = item.stringOrBlank("date")
        val high = item.optDouble("highF", Double.NaN)
        val low = item.optDouble("lowF", Double.NaN)
        val condition = item.stringOrBlank("condition")
        val rain = item.optDouble("rainChance", Double.NaN)
        if (date.isBlank() || condition.isBlank() || !high.isFinite() || !low.isFinite() || !rain.isFinite()) {
            return null
        }
        return WeatherForecastDay(
            date = date,
            highF = high.roundToInt(),
            lowF = low.roundToInt(),
            condition = condition,
            rainChance = rain.roundToInt().coerceIn(0, 100),
        )
    }

    private fun forecastDayToJson(day: WeatherForecastDay): JSONObject = JSONObject()
        .put("date", day.date)
        .put("highF", day.highF)
        .put("lowF", day.lowF)
        .put("condition", day.condition)
        .put("rainChance", day.rainChance)

    private fun getJson(address: String): JSONObject {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "RideCompanion/1.0")
        }
        try {
            val status = connection.responseCode
            val responseStream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseText = responseStream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (responseText.isBlank()) {
                val message = if (status in 200..299) {
                    "Open-Meteo returned an empty response."
                } else {
                    "Weather service returned error $status."
                }
                throw IOException(message)
            }
            val response = try {
                JSONObject(responseText)
            } catch (_: JSONException) {
                val message = if (status in 200..299) {
                    "Open-Meteo returned an invalid response."
                } else {
                    "Weather service returned error $status."
                }
                throw IOException(message)
            }
            if (status !in 200..299) throw openMeteoError(status, response)
            return response
        } finally {
            connection.disconnect()
        }
    }

    private fun openMeteoError(status: Int, response: JSONObject): IOException {
        val reason = response.stringOrBlank("reason")
        val message = when {
            status == 401 || status == 403 ->
                "The Open-Meteo customer API key wasn't accepted. Check the key in the phone profile."
            status == 429 -> "The weather service is busy right now. Try again in a few minutes."
            reason.isNotBlank() -> "Weather service: $reason"
            else -> "Weather service returned error $status."
        }
        return IOException(message)
    }

    private fun weatherTip(code: Int, precipitation: Double, temperature: Double): String = when {
        code in SNOW_CODES -> "Snow is nearby—watch for slippery steps."
        code in ICE_CODES -> "Icy weather may make steps slippery."
        precipitation > 0.0 -> "Rain is nearby—an umbrella may help."
        temperature >= 85 -> "Warm weather—bring water if needed."
        temperature <= 35 -> "Cold outside—bring a warm layer."
        else -> "No weather note right now."
    }

    private fun describeWeather(code: Int) = when (code) {
        0, 1 -> "Clear"
        2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55, 56, 57 -> "Drizzle"
        61, 63, 65, 66, 67 -> "Rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Rain showers"
        85, 86 -> "Snow showers"
        95, 96, 99 -> "Thunderstorms"
        else -> "Current weather"
    }

    private fun isValidHourLabel(label: String): Boolean {
        if (!HOUR_LABEL_PATTERN.matches(label)) return false
        val hour = label.substring(0, 2).toIntOrNull() ?: return false
        val minute = label.substring(3, 5).toIntOrNull() ?: return false
        return hour in 0..23 && minute in 0..59
    }

    private fun JSONObject.stringOrBlank(name: String): String {
        val value = opt(name) ?: return ""
        if (value == JSONObject.NULL) return ""
        return value.toString().trim()
    }

    private fun JSONArray?.stringAt(index: Int): String? {
        if (this == null || index < 0 || index >= length() || isNull(index)) return null
        return optString(index).trim().takeIf(String::isNotBlank)
    }

    private fun JSONArray?.finiteDoubleAt(index: Int): Double? {
        if (this == null || index < 0 || index >= length() || isNull(index)) return null
        val value = optDouble(index, Double.NaN)
        return value.takeIf { it.isFinite() }
    }

    private fun JSONArray?.intAt(index: Int): Int? {
        if (this == null || index < 0 || index >= length() || isNull(index)) return null
        return optInt(index, -1).takeIf { it >= 0 }
    }

    private val SNOW_CODES = setOf(71, 73, 75, 77, 85, 86)
    private val ICE_CODES = setOf(56, 57, 66, 67, 96, 99)

    const val CURRENT_CONDITIONS_MAX_AGE_MS = 60 * 60 * 1_000L
    const val AUTO_REFRESH_INTERVAL_MS = 20 * 60 * 1_000L
    const val RETRY_INTERVAL_MS = 5 * 60 * 1_000L
    /** Open-Meteo returns up to 7 forecast days with hourly data on the free API. */
    const val FORECAST_DAYS = 7
    const val FORECAST_HOURS = 7
    private val HOUR_LABEL_PATTERN = Regex("^\\d{2}:\\d{2}$")
    private const val FREE_FORECAST_URL = "https://api.open-meteo.com/v1/forecast"
    private const val CUSTOMER_FORECAST_URL = "https://customer-api.open-meteo.com/v1/forecast"
    private const val FREE_GEOCODING_URL = "https://geocoding-api.open-meteo.com/v1/search"
    private const val CUSTOMER_GEOCODING_URL = "https://customer-geocoding-api.open-meteo.com/v1/search"
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 8_000
}
