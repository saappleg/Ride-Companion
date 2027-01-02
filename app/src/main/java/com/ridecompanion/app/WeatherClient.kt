package com.ridecompanion.app

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlin.math.abs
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
    const val PROVIDER_ID = "met_no"

    fun forecastForCoordinates(
        latitude: Double,
        longitude: Double,
        area: String = "",
    ): JSONObject {
        validateCoordinates(latitude, longitude)
        val response = getJson(forecastUrl(latitude, longitude))
        val cleanArea = area.trim().ifBlank { "Current location" }
        return parseForecastResponse(
            response = response.body,
            area = cleanArea,
            nowMillis = System.currentTimeMillis(),
            zoneId = ZoneId.systemDefault(),
            expiresAtMillis = response.expiresAtMillis,
        )
    }

    internal fun forecastUrl(latitude: Double, longitude: Double): String =
        String.format(Locale.US, "%s?lat=%.4f&lon=%.4f", FORECAST_URL, latitude, longitude)

    internal fun parseForecastResponse(
        response: JSONObject,
        area: String,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        expiresAtMillis: Long = 0L,
    ): JSONObject {
        val timeseries = response.optJSONObject("properties")?.optJSONArray("timeseries")
            ?: throw IOException("Current weather wasn't returned.")
        val current = timeseries.optJSONObject(0)?.let(::parseEntry)
            ?: throw IOException("Current weather wasn't returned.")
        val entries = mutableListOf(current)
        for (index in 1 until timeseries.length()) {
            timeseries.optJSONObject(index)?.let(::parseEntry)?.let(entries::add)
        }

        val temperatureF = celsiusToF(current.temperatureC)
        val symbol = current.symbolCode()
        val precipitation = current.precipitationAmount()
        val condition = describeWeatherSymbol(symbol)
        val summary = "${temperatureF.roundToInt()}°F · $condition" +
            if (precipitation > 0.0) " · Precipitation now" else ""
        val tip = weatherTip(symbol, precipitation, temperatureF)
        val cleanArea = area.trim().ifBlank { "Current location" }.take(48)

        return JSONObject()
            .put("area", cleanArea)
            .put("summary", summary.take(60))
            .put("tip", tip)
            .put("updatedAt", nowMillis)
            .put("expiresAt", expiresAtMillis.coerceAtLeast(0L))
            .put("forecast", readApiForecast(entries, nowMillis, zoneId))
            .put("hourly", readApiHourly(entries, zoneId))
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

    /**
     * MET Norway asks clients to wait for the response's Expires time before repeating
     * the same request, with at least 30 minutes for Nordic locations and 3 hours for
     * the rest of the world. If no Expires time is stored, use the 3-hour fallback.
     */
    fun refreshDueAt(updatedAtMillis: Long, expiresAtMillis: Long): Long {
        if (updatedAtMillis <= 0L) return 0L
        val minimum = updatedAtMillis + MIN_REFRESH_INTERVAL_MS
        val providerExpiry = if (expiresAtMillis > updatedAtMillis) {
            expiresAtMillis
        } else {
            updatedAtMillis + AUTO_REFRESH_INTERVAL_MS
        }
        return maxOf(minimum, providerExpiry)
    }

    fun shouldAutoRefresh(
        updatedAtMillis: Long,
        expiresAtMillis: Long = 0L,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        if (updatedAtMillis <= 0L) return true
        if (nowMillis < updatedAtMillis) return false
        return nowMillis >= refreshDueAt(updatedAtMillis, expiresAtMillis)
    }

    fun isCurrentConditionsFresh(
        updatedAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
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

    internal fun describeWeatherSymbol(raw: String): String {
        val code = normalizedSymbol(raw)
        return when {
            code.startsWith("clearsky") || code.startsWith("fair") -> "Clear"
            code.startsWith("partlycloudy") -> "Partly cloudy"
            code == "cloudy" -> "Overcast"
            code.startsWith("fog") -> "Foggy"
            code.contains("thunder") -> "Thunderstorms"
            code.contains("sleet") -> "Sleet"
            code.contains("snow") && code.contains("showers") -> "Snow showers"
            code.contains("snow") -> "Snow"
            code == "lightrain" || code == "lightrainshowers" -> "Drizzle"
            code.contains("rain") && code.contains("showers") -> "Rain showers"
            code.contains("rain") -> "Rain"
            else -> "Current weather"
        }
    }

    internal fun parseExpiresHeader(value: String?, nowMillis: Long): Long {
        val text = value?.trim().orEmpty()
        if (text.isBlank()) return 0L
        val parsed = runCatching {
            ZonedDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
        }.getOrNull() ?: return 0L
        return parsed.takeIf { it > nowMillis } ?: 0L
    }

    private fun readApiHourly(entries: List<ForecastEntry>, zoneId: ZoneId): JSONArray {
        val result = JSONArray()
        val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
        for (entry in entries.drop(1)) {
            if (result.length() >= FORECAST_HOURS) break
            val next1 = entry.next1 ?: continue
            val symbol = next1.symbolCode()
            if (symbol.isBlank()) continue
            val probability = next1.probability()
                ?: entry.precipitationProbability()
                ?: 0.0
            val label = timeFormat.format(entry.time.atZone(zoneId))
            result.put(
                forecastHourToJson(
                    WeatherForecastHour(
                        time = label,
                        temperatureF = celsiusToF(entry.temperatureC).roundToInt(),
                        condition = describeWeatherSymbol(symbol),
                        rainChance = probability.roundToInt().coerceIn(0, 100),
                    ),
                ),
            )
        }
        return result
    }

    private fun readApiForecast(
        entries: List<ForecastEntry>,
        nowMillis: Long,
        zoneId: ZoneId,
    ): JSONArray {
        val result = JSONArray()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val lastDate = today.plusDays((FORECAST_DAYS - 1).toLong())
        val days = LinkedHashMap<LocalDate, DayAccumulator>()
        for (entry in entries) {
            val zoned = entry.time.atZone(zoneId)
            val date = zoned.toLocalDate()
            if (date < today || date > lastDate) continue
            val accumulator = days.getOrPut(date) { DayAccumulator() }
            accumulator.considerTemperature(entry.temperatureC)
            val period = entry.next6?.optJSONObject("details")
            period?.finiteDouble("air_temperature_max")?.let(accumulator::considerTemperature)
            period?.finiteDouble("air_temperature_min")?.let(accumulator::considerTemperature)
            val symbol = entry.symbolCode()
            if (symbol.isNotBlank()) {
                val minutes = zoned.hour * 60 + zoned.minute
                val distanceFromNoon = abs(minutes - 12 * 60)
                if (accumulator.representativeSymbol == null ||
                    distanceFromNoon < accumulator.representativeDistance
                ) {
                    accumulator.representativeSymbol = symbol
                    accumulator.representativeDistance = distanceFromNoon
                }
            }
            entry.precipitationProbability()?.let(accumulator::considerRain)
        }
        for ((date, accumulator) in days) {
            if (result.length() >= FORECAST_DAYS) break
            val low = accumulator.lowC ?: continue
            val high = accumulator.highC ?: continue
            result.put(
                forecastDayToJson(
                    WeatherForecastDay(
                        date = date.toString(),
                        highF = celsiusToF(high).roundToInt(),
                        lowF = celsiusToF(low).roundToInt(),
                        condition = describeWeatherSymbol(accumulator.representativeSymbol.orEmpty()),
                        rainChance = accumulator.rainChance.roundToInt().coerceIn(0, 100),
                    ),
                ),
            )
        }
        return result
    }

    private fun parseEntry(item: JSONObject): ForecastEntry? {
        val time = parseInstant(item.stringOrBlank("time")) ?: return null
        val data = item.optJSONObject("data") ?: return null
        val details = data.optJSONObject("instant")?.optJSONObject("details") ?: return null
        val temperature = details.optDouble("air_temperature", Double.NaN)
        if (!temperature.isFinite()) return null
        return ForecastEntry(
            time = time,
            temperatureC = temperature,
            next1 = data.optJSONObject("next_1_hours"),
            next6 = data.optJSONObject("next_6_hours"),
            next12 = data.optJSONObject("next_12_hours"),
        )
    }

    private fun parseInstant(value: String): Instant? {
        if (value.isBlank()) return null
        return runCatching { Instant.parse(value) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(value).toInstant() }.getOrNull()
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

    private fun getJson(address: String): ForecastHttpResponse {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Accept-Encoding", "gzip")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val status = connection.responseCode
            val encoding = connection.contentEncoding.orEmpty()
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.let { raw ->
                val decoded = if (encoding.equals("gzip", true)) GZIPInputStream(raw) else raw
                decoded.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            }.orEmpty()
            if (status !in 200..299) throw metNoError(status)
            if (responseText.isBlank()) throw IOException("MET Norway returned an empty response.")
            val body = try {
                JSONObject(responseText)
            } catch (_: JSONException) {
                throw IOException("MET Norway returned an invalid response.")
            }
            val expiresAtMillis = parseExpiresHeader(
                connection.getHeaderField("Expires"),
                System.currentTimeMillis(),
            )
            return ForecastHttpResponse(body, expiresAtMillis)
        } finally {
            connection.disconnect()
        }
    }

    private fun metNoError(status: Int): IOException = IOException(
        when (status) {
            403 -> "The weather service refused the request. Try again later."
            404 -> "Weather data isn't available for this location."
            429 -> "The weather service is busy right now. Try again in a few minutes."
            else -> "Weather service returned error $status."
        },
    )

    private fun weatherTip(symbol: String, precipitation: Double, temperatureF: Double): String {
        val code = normalizedSymbol(symbol)
        return when {
            code.contains("snow") -> "Snow is nearby—watch for slippery steps."
            code.contains("sleet") -> "Icy weather may make steps slippery."
            precipitation > 0.0 -> "Rain is nearby—an umbrella may help."
            temperatureF >= 85 -> "Warm weather—bring water if needed."
            temperatureF <= 35 -> "Cold outside—bring a warm layer."
            else -> "No weather note right now."
        }
    }

    private fun normalizedSymbol(symbol: String): String {
        val code = symbol.trim().lowercase(Locale.US)
        return code.removeSuffix("_day").removeSuffix("_night").removeSuffix("_polartwilight")
    }

    private fun celsiusToF(celsius: Double): Double = celsius * 9.0 / 5.0 + 32.0

    private fun JSONObject.stringOrBlank(name: String): String {
        val value = opt(name) ?: return ""
        if (value == JSONObject.NULL) return ""
        return value.toString().trim()
    }

    private fun JSONObject.finiteDouble(name: String): Double? =
        optDouble(name, Double.NaN).takeIf { it.isFinite() }

    private fun JSONObject.symbolCode(): String =
        optJSONObject("summary")?.stringOrBlank("symbol_code").orEmpty()

    private fun JSONObject.probability(): Double? =
        optJSONObject("details")?.finiteDouble("probability_of_precipitation")
            ?.coerceIn(0.0, 100.0)

    private fun isValidHourLabel(label: String): Boolean {
        if (!HOUR_LABEL_PATTERN.matches(label)) return false
        val hour = label.substring(0, 2).toIntOrNull() ?: return false
        val minute = label.substring(3, 5).toIntOrNull() ?: return false
        return hour in 0..23 && minute in 0..59
    }

    private data class ForecastHttpResponse(
        val body: JSONObject,
        val expiresAtMillis: Long,
    )

    private data class ForecastEntry(
        val time: Instant,
        val temperatureC: Double,
        val next1: JSONObject?,
        val next6: JSONObject?,
        val next12: JSONObject?,
    ) {
        fun symbolCode(): String {
            val one = next1?.optJSONObject("summary")?.optString("symbol_code")?.trim().orEmpty()
            if (one.isNotBlank()) return one
            val six = next6?.optJSONObject("summary")?.optString("symbol_code")?.trim().orEmpty()
            if (six.isNotBlank()) return six
            return next12?.optJSONObject("summary")?.optString("symbol_code")?.trim().orEmpty()
        }

        fun precipitationAmount(): Double {
            val one = next1?.optJSONObject("details")
                ?.optDouble("precipitation_amount", Double.NaN)
                ?.takeIf { it.isFinite() }
            if (one != null) return one.coerceAtLeast(0.0)
            val six = next6?.optJSONObject("details")
                ?.optDouble("precipitation_amount", Double.NaN)
                ?.takeIf { it.isFinite() }
            return six?.coerceAtLeast(0.0) ?: 0.0
        }

        fun precipitationProbability(): Double? {
            fun read(block: JSONObject?): Double? {
                val value = block?.optJSONObject("details")
                    ?.optDouble("probability_of_precipitation", Double.NaN)
                return if (value != null && value.isFinite()) value.coerceIn(0.0, 100.0) else null
            }
            return read(next1) ?: read(next6) ?: read(next12)
        }
    }

    private class DayAccumulator {
        var highC: Double? = null
        var lowC: Double? = null
        var representativeSymbol: String? = null
        var representativeDistance: Int = Int.MAX_VALUE
        var rainChance: Double = 0.0

        fun considerTemperature(value: Double) {
            if (!value.isFinite()) return
            val currentHigh = highC
            val currentLow = lowC
            highC = if (currentHigh == null) value else maxOf(currentHigh, value)
            lowC = if (currentLow == null) value else minOf(currentLow, value)
        }

        fun considerRain(value: Double) {
            if (!value.isFinite()) return
            rainChance = maxOf(rainChance, value.coerceIn(0.0, 100.0))
        }
    }

    const val CURRENT_CONDITIONS_MAX_AGE_MS = 6 * 60 * 60 * 1_000L
    const val AUTO_REFRESH_INTERVAL_MS = 3 * 60 * 60 * 1_000L
    const val MIN_REFRESH_INTERVAL_MS = 30 * 60 * 1_000L
    const val RETRY_INTERVAL_MS = 5 * 60 * 1_000L
    /** MET Norway provides about nine days of forecast data; the app shows today plus six days. */
    const val FORECAST_DAYS = 7
    const val FORECAST_HOURS = 7
    private val HOUR_LABEL_PATTERN = Regex("^\\d{2}:\\d{2}$")
    private const val FORECAST_URL = "https://api.met.no/weatherapi/locationforecast/2.0/complete"
    private val USER_AGENT =
        "RideCompanion/${BuildConfig.VERSION_NAME} github.com/saappleg/Ride-Companion"
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 8_000
}
