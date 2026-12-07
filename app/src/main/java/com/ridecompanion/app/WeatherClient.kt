package com.ridecompanion.app

import org.json.JSONObject
import org.json.JSONException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object WeatherClient {
    fun currentForCity(city: String, apiKey: String): JSONObject {
        val cleanCity = city.trim()
        if (cleanCity.isBlank()) throw IOException("Set a weather city in the passenger-facing profile first.")

        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            throw IOException("Add a free WeatherAPI.com API key on the phone to enable weather.")
        }

        val encodedKey = URLEncoder.encode(cleanKey, StandardCharsets.UTF_8.name())
        val encodedCity = URLEncoder.encode(cleanCity, StandardCharsets.UTF_8.name())
        val response = getJson(
            "https://api.weatherapi.com/v1/current.json?key=$encodedKey&q=$encodedCity&aqi=no&lang=en",
        )
        val location = response.optJSONObject("location") ?: throw IOException("Weather location wasn't returned.")
        val current = response.optJSONObject("current") ?: throw IOException("Current weather wasn't returned.")
        val temperature = current.optDouble("temp_f", Double.NaN)
        if (!temperature.isFinite()) throw IOException("Current temperature wasn't returned.")

        val conditionCode = current.optJSONObject("condition")?.optInt("code", -1) ?: -1
        val precipitation = current.optDouble("precip_in", 0.0).coerceAtLeast(0.0)
        val area = listOf(location.optString("name"), location.optString("region"))
            .filter(String::isNotBlank)
            .distinct()
            .joinToString(", ")
            .ifBlank { cleanCity }
        val condition = describeWeather(conditionCode)
        val summary = "${temperature.toInt()}°F · $condition" +
            if (precipitation > 0.0) " · Precipitation now" else ""
        val tip = when {
            conditionCode in SNOW_CONDITION_CODES -> "Snow is nearby—watch for slippery steps."
            conditionCode in HAIL_CONDITION_CODES -> "Icy weather may make steps slippery."
            precipitation > 0.0 -> "Rain is nearby—an umbrella may help."
            temperature >= 85 -> "Warm weather—bring water if needed."
            temperature <= 35 -> "Cold outside—bring a warm layer."
            else -> "No weather note right now."
        }

        return JSONObject()
            .put("area", area.take(48))
            .put("summary", summary.take(60))
            .put("tip", tip)
            .put("updatedAt", System.currentTimeMillis())
    }

    fun isCurrentConditionsFresh(updatedAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val ageMillis = nowMillis - updatedAtMillis
        return updatedAtMillis > 0L && ageMillis >= 0L && ageMillis < CURRENT_CONDITIONS_MAX_AGE_MS
    }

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
                val message = if (status in 200..299) "WeatherAPI returned an empty response." else "Weather service returned error $status."
                throw IOException(message)
            }
            val response = try {
                JSONObject(responseText)
            } catch (_: JSONException) {
                val message = if (status in 200..299) "WeatherAPI returned an invalid response." else "Weather service returned error $status."
                throw IOException(message)
            }
            if (status !in 200..299) throw weatherApiError(status, response)
            return response
        } finally {
            connection.disconnect()
        }
    }

    private fun weatherApiError(status: Int, response: JSONObject): IOException {
        val code = response.optJSONObject("error")?.optInt("code", -1) ?: -1
        val message = when (code) {
            1006 -> "We couldn't find that city. Check the spelling and try again."
            2006 -> "WeatherAPI didn't accept this key. Check the free API key in the phone profile."
            2007 -> "The WeatherAPI free monthly call limit was reached. Try again after it resets."
            2008 -> "WeatherAPI has disabled this key. Check your account or create a new key."
            2009 -> "This key doesn't have access to current weather. Check the WeatherAPI plan."
            else -> "Weather service returned error $status."
        }
        return IOException(message)
    }

    private fun describeWeather(code: Int) = when (code) {
        1000 -> "Clear"
        1003 -> "Partly cloudy"
        1006, 1009 -> "Overcast"
        in HAZE_CONDITION_CODES -> "Hazy"
        1030, 1135, 1147 -> "Foggy"
        1072, 1150, 1153, 1168, 1171 -> "Drizzle"
        1063, 1069, 1180, 1183, 1186, 1189, 1192, 1195, 1198, 1201, 1204, 1207 -> "Rain"
        1240, 1243, 1246, 1249, 1252 -> "Rain showers"
        in HAIL_CONDITION_CODES -> "Hail"
        in SNOW_CONDITION_CODES -> "Snow"
        1255, 1258 -> "Snow showers"
        1087, 1273, 1276, 1279, 1282 -> "Thunderstorms"
        else -> "Current weather"
    }

    private val HAZE_CONDITION_CODES = setOf(1012, 1015, 1018, 1021, 1024, 1027, 1033, 1036, 1039, 1042, 1045, 1048)
    private val SNOW_CONDITION_CODES = setOf(1066, 1114, 1117, 1210, 1213, 1216, 1219, 1222, 1225)
    private val HAIL_CONDITION_CODES = setOf(1237, 1261, 1264)

    const val CURRENT_CONDITIONS_MAX_AGE_MS = 60 * 60 * 1_000L
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 8_000
}
