package com.ridecompanion.app

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

class WeatherForecastTest {
    companion object {
        private val DAY_SYMBOLS = listOf(
            "rain",
            "clearsky_day",
            "cloudy",
            "partlycloudy_day",
            "rainshowers_day",
            "snow",
            "rainsandthunder",
        )
        private val DAY_HIGHS_C = doubleArrayOf(21.0, 18.0, 17.0, 20.0, 19.0, 14.0, 18.0)
        private val DAY_LOWS_C = doubleArrayOf(10.0, 9.0, 8.0, 8.5, 9.5, 4.0, 7.0)
        private val DAY_RAINS = intArrayOf(40, 0, 10, 5, 30, 20, 60)
        private val START = Instant.parse("2027-01-02T08:00:00Z")
        private val NOW = Instant.parse("2027-01-02T08:30:00Z").toEpochMilli()
        private val UTC = ZoneId.of("UTC")
    }

    private fun metResponse(
        currentSymbol: String = "partlycloudy_day",
        currentTemperature: Any? = 20.0,
        currentPrecipitation: Any? = 0.0,
        includeProbability: Boolean = true,
    ): JSONObject {
        val timeseries = JSONArray()
        val hourlyEnd = START.plusSeconds(30 * 3600L)
        val end = START.plusSeconds(9 * 86400L)
        val startDate = START.atZone(UTC).toLocalDate()
        var cursor = START
        var index = 0
        while (cursor.isBefore(end)) {
            val hourly = cursor.isBefore(hourlyEnd)
            val zoned = cursor.atZone(UTC)
            val dayIndex = ChronoUnit.DAYS.between(startDate, zoned.toLocalDate()).toInt()
            val symbol = when {
                index == 0 -> currentSymbol
                dayIndex in DAY_SYMBOLS.indices -> DAY_SYMBOLS[dayIndex]
                else -> "cloudy"
            }
            val rain = if (dayIndex in DAY_RAINS.indices) DAY_RAINS[dayIndex] else 0
            val high = if (dayIndex in DAY_HIGHS_C.indices) DAY_HIGHS_C[dayIndex] else 15.0
            val low = if (dayIndex in DAY_LOWS_C.indices) DAY_LOWS_C[dayIndex] else 8.0

            val details = JSONObject()
            if (index == 0) {
                if (currentTemperature != null) details.put("air_temperature", currentTemperature)
            } else {
                details.put("air_temperature", if (zoned.hour in 9..15) high else low)
            }
            val data = JSONObject().put(
                "instant",
                JSONObject().put("details", details),
            )
            if (hourly) {
                val next1Details = JSONObject()
                if (index == 0) {
                    if (currentPrecipitation != null) {
                        next1Details.put("precipitation_amount", currentPrecipitation)
                    }
                } else {
                    next1Details.put("precipitation_amount", 0.0)
                }
                if (includeProbability) next1Details.put("probability_of_precipitation", rain)
                data.put(
                    "next_1_hours",
                    JSONObject()
                        .put("summary", JSONObject().put("symbol_code", symbol))
                        .put("details", next1Details),
                )
            }
            val next6Details = JSONObject()
                .put("air_temperature_max", high)
                .put("air_temperature_min", low)
                .put("precipitation_amount", 0.0)
            if (includeProbability) next6Details.put("probability_of_precipitation", rain)
            data.put(
                "next_6_hours",
                JSONObject()
                    .put("summary", JSONObject().put("symbol_code", symbol))
                    .put("details", next6Details),
            )
            timeseries.put(JSONObject().put("time", cursor.toString()).put("data", data))
            cursor = if (hourly) cursor.plusSeconds(3600) else cursor.plusSeconds(6 * 3600)
            index++
        }
        return JSONObject().put(
            "properties",
            JSONObject().put(
                "meta",
                JSONObject()
                    .put("updated_at", "2027-01-02T08:20:00Z")
                    .put("units", JSONObject().put("air_temperature", "celsius")),
            ).put("timeseries", timeseries),
        )
    }

    private fun timeseries(response: JSONObject): JSONArray =
        response.getJSONObject("properties").getJSONArray("timeseries")

    @Test
    fun forecastResponseParsesSevenDaysAndNextSevenHours() {
        val result = WeatherClient.parseForecastResponse(
            metResponse(),
            "Cincinnati, Ohio",
            NOW,
            UTC,
        )

        assertEquals("Cincinnati, Ohio", result.getString("area"))
        assertEquals("68°F · Partly cloudy", result.getString("summary"))
        assertEquals("No weather note right now.", result.getString("tip"))
        assertEquals(NOW, result.getLong("updatedAt"))
        assertEquals(0L, result.getLong("expiresAt"))

        val forecast = result.getJSONArray("forecast")
        assertEquals(7, forecast.length())
        val first = forecast.getJSONObject(0)
        assertEquals("2027-01-02", first.getString("date"))
        assertEquals(70, first.getInt("highF"))
        assertEquals(50, first.getInt("lowF"))
        assertEquals("Rain", first.getString("condition"))
        assertEquals(40, first.getInt("rainChance"))
        val last = forecast.getJSONObject(6)
        assertEquals("2027-01-08", last.getString("date"))
        assertEquals(64, last.getInt("highF"))
        assertEquals(45, last.getInt("lowF"))
        assertEquals("Thunderstorms", last.getString("condition"))
        assertEquals(60, last.getInt("rainChance"))

        val hourly = result.getJSONArray("hourly")
        assertEquals(WeatherClient.FORECAST_HOURS, hourly.length())
        assertEquals(7, hourly.length())
        val firstHour = hourly.getJSONObject(0)
        assertEquals("09:00", firstHour.getString("time"))
        assertEquals(70, firstHour.getInt("temperatureF"))
        assertEquals("Rain", firstHour.getString("condition"))
        assertEquals(40, firstHour.getInt("rainChance"))
        assertEquals("15:00", hourly.getJSONObject(6).getString("time"))
        for (index in 0 until hourly.length()) {
            val label = hourly.getJSONObject(index).getString("time")
            assertTrue(label != "08:00")
        }
    }

    @Test
    fun hourlyForecastSkipsSixHourStepsAfterShortRange() {
        val response = metResponse()
        val all = timeseries(response)
        val trimmed = JSONArray()
        for (index in 0 until all.length()) {
            val entry = all.getJSONObject(index)
            if (!entry.getJSONObject("data").has("next_1_hours")) break
            trimmed.put(entry)
        }
        response.getJSONObject("properties").put("timeseries", trimmed)

        val hourly = WeatherClient.parseForecastResponse(response, "Cincinnati", NOW, UTC)
            .getJSONArray("hourly")

        assertEquals(7, hourly.length())
        assertEquals("09:00", hourly.getJSONObject(0).getString("time"))
        assertEquals("15:00", hourly.getJSONObject(6).getString("time"))
    }

    @Test
    fun onlyCurrentEntryStillReturnsCurrentConditions() {
        val response = metResponse()
        val all = timeseries(response)
        val onlyFirst = JSONArray().put(all.getJSONObject(0))
        response.getJSONObject("properties").put("timeseries", onlyFirst)

        val result = WeatherClient.parseForecastResponse(response, "Cincinnati", NOW, UTC)

        assertEquals("68°F · Partly cloudy", result.getString("summary"))
        assertEquals(0, result.getJSONArray("hourly").length())
        assertEquals(1, result.getJSONArray("forecast").length())
        assertEquals("2027-01-02", result.getJSONArray("forecast").getJSONObject(0).getString("date"))
    }

    @Test
    fun missingHourlyStillReturnsCurrentConditionsAndWeeklyForecast() {
        val response = metResponse()
        val all = timeseries(response)
        for (index in 0 until all.length()) {
            all.getJSONObject(index).getJSONObject("data").remove("next_1_hours")
        }

        val result = WeatherClient.parseForecastResponse(response, "Cincinnati", NOW, UTC)

        assertEquals("68°F · Partly cloudy", result.getString("summary"))
        assertEquals(0, result.getJSONArray("hourly").length())
        assertEquals(7, result.getJSONArray("forecast").length())
    }

    @Test
    fun forecastResponseRequiresCurrentTemperature() {
        val missing = metResponse(currentTemperature = null)
        val missingError = assertThrows(IOException::class.java) {
            WeatherClient.parseForecastResponse(missing, "Cincinnati", NOW, UTC)
        }
        assertEquals("Current weather wasn't returned.", missingError.message)

        val textTemperature = metResponse(currentTemperature = "warm")
        val textError = assertThrows(IOException::class.java) {
            WeatherClient.parseForecastResponse(textTemperature, "Cincinnati", NOW, UTC)
        }
        assertEquals("Current weather wasn't returned.", textError.message)

        assertThrows(IOException::class.java) {
            WeatherClient.parseForecastResponse(JSONObject(), "Cincinnati", NOW, UTC)
        }
    }

    @Test
    fun malformedHourlyEntriesAreSkippedWithoutShiftingArrays() {
        val response = metResponse()
        val all = timeseries(response)
        all.getJSONObject(2).getJSONObject("data").getJSONObject("instant").getJSONObject("details")
            .put("air_temperature", "warm")
        all.getJSONObject(3).getJSONObject("data").remove("next_1_hours")

        val hourly = WeatherClient.parseForecastResponse(response, "Cincinnati", NOW, UTC)
            .getJSONArray("hourly")

        assertEquals(WeatherClient.FORECAST_HOURS, hourly.length())
        val first = hourly.getJSONObject(0)
        assertEquals("09:00", first.getString("time"))
        assertEquals(70, first.getInt("temperatureF"))
        assertEquals("Rain", first.getString("condition"))
        assertEquals("12:00", hourly.getJSONObject(1).getString("time"))
    }

    @Test
    fun malformedDailyEntriesAreSkipped() {
        val response = metResponse()
        val all = timeseries(response)
        for (index in 0 until all.length()) {
            val entry = all.getJSONObject(index)
            if (entry.getString("time").startsWith("2027-01-04")) {
                entry.getJSONObject("data").getJSONObject("instant").getJSONObject("details")
                    .remove("air_temperature")
            }
        }

        val forecast = WeatherClient.parseForecastResponse(response, "Cincinnati", NOW, UTC)
            .getJSONArray("forecast")

        assertEquals(6, forecast.length())
        assertEquals("2027-01-02", forecast.getJSONObject(0).getString("date"))
        assertEquals("2027-01-03", forecast.getJSONObject(1).getString("date"))
        assertEquals("2027-01-05", forecast.getJSONObject(2).getString("date"))
        assertEquals("2027-01-08", forecast.getJSONObject(5).getString("date"))
    }

    @Test
    fun forecastAndHourlyAreCappedAtSeven() {
        assertEquals(7, WeatherClient.FORECAST_DAYS)
        assertEquals(7, WeatherClient.FORECAST_HOURS)
        val result = WeatherClient.parseForecastResponse(metResponse(), "Cincinnati", NOW, UTC)

        val forecast = result.getJSONArray("forecast")
        assertEquals(7, forecast.length())
        assertEquals("2027-01-02", forecast.getJSONObject(0).getString("date"))
        assertEquals("2027-01-08", forecast.getJSONObject(6).getString("date"))
        assertEquals(7, result.getJSONArray("hourly").length())
    }

    @Test
    fun forecastDaysUseLocalTimeZoneDates() {
        val newYork = ZoneId.of("America/New_York")
        val result = WeatherClient.parseForecastResponse(metResponse(), "Cincinnati", NOW, newYork)

        val forecast = result.getJSONArray("forecast")
        assertEquals(7, forecast.length())
        assertEquals("2027-01-02", forecast.getJSONObject(0).getString("date"))
        assertEquals("2027-01-08", forecast.getJSONObject(6).getString("date"))
        val hourly = result.getJSONArray("hourly")
        assertEquals("04:00", hourly.getJSONObject(0).getString("time"))
    }

    @Test
    fun rainChanceIsClampedToZeroThroughHundred() {
        val response = metResponse()
        val all = timeseries(response)
        all.getJSONObject(1).getJSONObject("data").getJSONObject("next_1_hours")
            .getJSONObject("details").put("probability_of_precipitation", 150)
        all.getJSONObject(2).getJSONObject("data").getJSONObject("next_1_hours")
            .getJSONObject("details").put("probability_of_precipitation", -20)
        for (index in 0 until all.length()) {
            val entry = all.getJSONObject(index)
            if (!entry.getString("time").startsWith("2027-01-03")) continue
            val data = entry.getJSONObject("data")
            data.optJSONObject("next_1_hours")?.optJSONObject("details")
                ?.put("probability_of_precipitation", -20)
            data.optJSONObject("next_6_hours")?.optJSONObject("details")
                ?.put("probability_of_precipitation", -20)
        }

        val result = WeatherClient.parseForecastResponse(response, "Cincinnati", NOW, UTC)

        assertEquals(100, result.getJSONArray("forecast").getJSONObject(0).getInt("rainChance"))
        assertEquals(0, result.getJSONArray("forecast").getJSONObject(1).getInt("rainChance"))
        assertEquals(100, result.getJSONArray("hourly").getJSONObject(0).getInt("rainChance"))
        assertEquals(0, result.getJSONArray("hourly").getJSONObject(1).getInt("rainChance"))
    }

    @Test
    fun missingRainProbabilityShowsZero() {
        val result = WeatherClient.parseForecastResponse(
            metResponse(includeProbability = false),
            "Cincinnati",
            NOW,
            UTC,
        )

        assertEquals(0, result.getJSONArray("forecast").getJSONObject(0).getInt("rainChance"))
        assertEquals(0, result.getJSONArray("hourly").getJSONObject(0).getInt("rainChance"))
    }

    @Test
    fun currentPrecipitationShowsUmbrellaTip() {
        val result = WeatherClient.parseForecastResponse(
            metResponse(currentPrecipitation = 0.2, currentSymbol = "partlycloudy_day"),
            "Cincinnati",
            NOW,
            UTC,
        )

        assertEquals("68°F · Partly cloudy · Precipitation now", result.getString("summary"))
        assertEquals("Rain is nearby—an umbrella may help.", result.getString("tip"))
    }

    @Test
    fun metNorwaySymbolsMapToExistingConditionWords() {
        val expected = mapOf(
            "clearsky_day" to "Clear",
            "fair_night" to "Clear",
            "partlycloudy_day" to "Partly cloudy",
            "cloudy" to "Overcast",
            "fog" to "Foggy",
            "lightrain" to "Drizzle",
            "rain" to "Rain",
            "heavyrain" to "Rain",
            "rainshowers_day" to "Rain showers",
            "lightsnowshowers_night" to "Snow showers",
            "snow" to "Snow",
            "sleet" to "Sleet",
            "rainsandthunder" to "Thunderstorms",
            "unknown_code" to "Current weather",
        )
        for ((symbol, word) in expected) {
            assertEquals(word, WeatherClient.describeWeatherSymbol(symbol))
        }
    }

    @Test
    fun tipsFollowConditionsAndTemperature() {
        fun tipFor(symbol: String, precipitation: Double, temperatureC: Double): String {
            val response = metResponse(
                currentSymbol = symbol,
                currentPrecipitation = precipitation,
                currentTemperature = temperatureC,
            )
            return WeatherClient.parseForecastResponse(response, "Cincinnati", NOW, UTC)
                .getString("tip")
        }

        assertEquals("Snow is nearby—watch for slippery steps.", tipFor("snow", 0.0, 15.6))
        assertEquals("Icy weather may make steps slippery.", tipFor("sleet", 0.0, 15.6))
        assertEquals("Rain is nearby—an umbrella may help.", tipFor("partlycloudy_day", 0.2, 15.6))
        assertEquals("Warm weather—bring water if needed.", tipFor("clearsky_day", 0.0, 32.2))
        assertEquals("Cold outside—bring a warm layer.", tipFor("clearsky_day", 0.0, -6.7))
        assertEquals("No weather note right now.", tipFor("partlycloudy_day", 0.0, 15.6))
    }

    @Test
    fun areaUsesHintFallbackAndStaysBounded() {
        val fallback = WeatherClient.parseForecastResponse(metResponse(), "   ", NOW, UTC)
        assertEquals("Current location", fallback.getString("area"))

        val longArea = "A".repeat(80)
        val bounded = WeatherClient.parseForecastResponse(metResponse(), longArea, NOW, UTC)
        assertEquals(48, bounded.getString("area").length)
        assertEquals("A".repeat(48), bounded.getString("area"))
    }

    @Test
    fun forecastUrlIsMetNorwayWithFourCoordinateDecimals() {
        assertEquals(
            "https://api.met.no/weatherapi/locationforecast/2.0/complete?lat=39.1031&lon=-84.5120",
            WeatherClient.forecastUrl(39.103149, -84.512049),
        )
    }

    @Test
    fun expiresHeaderIsParsedAndExpiredValuesBecomeZero() {
        val now = Instant.parse("2027-01-02T08:30:00Z").toEpochMilli()
        assertEquals(
            Instant.parse("2027-01-02T12:00:00Z").toEpochMilli(),
            WeatherClient.parseExpiresHeader("Sat, 02 Jan 2027 12:00:00 GMT", now),
        )
        assertEquals(0L, WeatherClient.parseExpiresHeader("Sat, 02 Jan 2027 08:00:00 GMT", now))
        assertEquals(0L, WeatherClient.parseExpiresHeader("not a date", now))
        assertEquals(0L, WeatherClient.parseExpiresHeader(null, now))

        val result = WeatherClient.parseForecastResponse(
            metResponse(),
            "Cincinnati",
            NOW,
            UTC,
            expiresAtMillis = 123_456L,
        )
        assertEquals(123_456L, result.getLong("expiresAt"))
    }

    @Test
    fun encodeAndParseForecastRoundTrip() {
        val raw = JSONArray()
            .put(
                JSONObject()
                    .put("date", "2027-01-02")
                    .put("highF", 70)
                    .put("lowF", 51)
                    .put("condition", "Rain")
                    .put("rainChance", 40),
            )
            .put(JSONObject.NULL)
            .put(JSONObject().put("date", "bad"))
            .put(
                JSONObject()
                    .put("date", "2027-01-03")
                    .put("highF", 65)
                    .put("lowF", 48)
                    .put("condition", "Clear")
                    .put("rainChance", 150),
            )

        val encoded = WeatherClient.encodeForecast(raw)
        val days = WeatherClient.parseForecastDays(encoded)

        assertEquals(2, days.size)
        assertEquals(WeatherForecastDay("2027-01-02", 70, 51, "Rain", 40), days[0])
        assertEquals(WeatherForecastDay("2027-01-03", 65, 48, "Clear", 100), days[1])
        assertEquals(encoded, WeatherClient.encodeForecast(JSONArray(encoded)))
    }

    @Test
    fun encodeForecastCapsEntriesAtSevenDays() {
        val raw = JSONArray()
        for (day in 1..9) {
            raw.put(
                JSONObject()
                    .put("date", String.format(Locale.US, "2027-01-%02d", day))
                    .put("highF", 60 + day)
                    .put("lowF", 40 + day)
                    .put("condition", "Clear")
                    .put("rainChance", 0),
            )
        }

        val days = WeatherClient.parseForecastDays(WeatherClient.encodeForecast(raw))

        assertEquals(7, days.size)
        assertEquals("2027-01-01", days.first().date)
        assertEquals("2027-01-07", days.last().date)
    }

    @Test
    fun encodeAndParseHourlyRoundTrip() {
        val raw = JSONArray()
            .put(JSONObject().put("time", "21:00").put("temperatureF", 65).put("condition", "Clear").put("rainChance", 10))
            .put(JSONObject.NULL)
            .put(JSONObject().put("time", "9pm"))
            .put(JSONObject().put("time", "22:00").put("temperatureF", "warm"))
            .put(JSONObject().put("time", "23:00").put("temperatureF", 64).put("condition", "").put("rainChance", 10))
            .put(JSONObject().put("time", "00:00").put("temperatureF", 63).put("condition", "Rain").put("rainChance", 150))
        for (hour in 1..8) {
            raw.put(
                JSONObject()
                    .put("time", String.format(Locale.US, "%02d:00", hour))
                    .put("temperatureF", 60 + hour)
                    .put("condition", "Clear")
                    .put("rainChance", 0),
            )
        }

        val encoded = WeatherClient.encodeHourly(raw)
        val hours = WeatherClient.parseForecastHours(encoded)

        assertEquals(7, hours.size)
        assertEquals(WeatherForecastHour("21:00", 65, "Clear", 10), hours[0])
        assertEquals(WeatherForecastHour("00:00", 63, "Rain", 100), hours[1])
        assertEquals("05:00", hours[6].time)
        assertEquals(encoded, WeatherClient.encodeHourly(JSONArray(encoded)))
    }

    @Test
    fun encodedAndStoredForecastRejectBlankAndMalformedInput() {
        assertEquals("", WeatherClient.encodeForecast(null))
        assertEquals("", WeatherClient.encodeForecast(JSONArray()))
        assertEquals(
            "",
            WeatherClient.encodeForecast(JSONArray().put("text").put(JSONObject().put("date", ""))),
        )
        assertTrue(WeatherClient.parseForecastDays(null).isEmpty())
        assertTrue(WeatherClient.parseForecastDays("").isEmpty())
        assertTrue(WeatherClient.parseForecastDays("   ").isEmpty())
        assertTrue(WeatherClient.parseForecastDays("{not json").isEmpty())
        assertTrue(WeatherClient.parseForecastDays("[1, \"text\", {}, null]").isEmpty())
        assertEquals("", WeatherClient.encodeHourly(null))
        assertEquals("", WeatherClient.encodeHourly(JSONArray()))
        assertEquals("", WeatherClient.encodeHourly(JSONArray().put("text").put(JSONObject().put("time", ""))))
        assertTrue(WeatherClient.parseForecastHours(null).isEmpty())
        assertTrue(WeatherClient.parseForecastHours("").isEmpty())
        assertTrue(WeatherClient.parseForecastHours("{not json").isEmpty())
        assertTrue(WeatherClient.parseForecastHours("[1, \"text\", {}, null]").isEmpty())
    }

    @Test
    fun shouldAutoRefreshWaitsForExpiresAndMinimumInterval() {
        val now = 1_800_000_000_000L
        val minimum = WeatherClient.MIN_REFRESH_INTERVAL_MS
        val fallback = WeatherClient.AUTO_REFRESH_INTERVAL_MS

        assertEquals(30 * 60 * 1_000L, minimum)
        assertEquals(3 * 60 * 60 * 1_000L, fallback)
        assertEquals(5 * 60 * 1_000L, WeatherClient.RETRY_INTERVAL_MS)

        assertTrue(WeatherClient.shouldAutoRefresh(0L, 0L, now))
        assertTrue(WeatherClient.shouldAutoRefresh(-1L, 0L, now))
        assertFalse(WeatherClient.shouldAutoRefresh(now - minimum + 1L, 0L, now))
        assertFalse(WeatherClient.shouldAutoRefresh(now - 60 * 60 * 1_000L, 0L, now))
        assertTrue(WeatherClient.shouldAutoRefresh(now - fallback, 0L, now))
        assertTrue(WeatherClient.shouldAutoRefresh(now - fallback - 1L, 0L, now))
        assertFalse(WeatherClient.shouldAutoRefresh(now - minimum + 1L, now + 5_000L, now))
        assertTrue(WeatherClient.shouldAutoRefresh(now - minimum, now - 1L, now))
        assertFalse(WeatherClient.shouldAutoRefresh(now - 2 * 60 * 60 * 1_000L, now + 30 * 60 * 1_000L, now))
        assertTrue(WeatherClient.shouldAutoRefresh(now - 2 * 60 * 60 * 1_000L, now - 1L, now))
        assertFalse(WeatherClient.shouldAutoRefresh(now + 1L, 0L, now))
    }

    @Test
    fun currentConditionsFreshnessWindowIsSixHours() {
        val now = 1_800_000_000_000L
        val maxAge = WeatherClient.CURRENT_CONDITIONS_MAX_AGE_MS

        assertEquals(6 * 60 * 60 * 1_000L, maxAge)
        assertFalse(WeatherClient.isCurrentConditionsFresh(0L, now))
        assertFalse(WeatherClient.isCurrentConditionsFresh(-1L, now))
        assertTrue(WeatherClient.isCurrentConditionsFresh(now, now))
        assertTrue(WeatherClient.isCurrentConditionsFresh(now - maxAge + 1L, now))
        assertFalse(WeatherClient.isCurrentConditionsFresh(now - maxAge, now))
        assertFalse(WeatherClient.isCurrentConditionsFresh(now + 1L, now))
    }

    @Test
    fun weatherInputsAreValidatedBeforeNetwork() {
        val coordinatesError = assertThrows(IOException::class.java) {
            WeatherClient.forecastForCoordinates(Double.NaN, 0.0)
        }
        assertEquals("Weather location isn't valid. Try again.", coordinatesError.message)
        assertThrows(IOException::class.java) { WeatherClient.forecastForCoordinates(90.1, 0.0) }
        assertThrows(IOException::class.java) { WeatherClient.forecastForCoordinates(0.0, 180.1) }
        assertThrows(IOException::class.java) { WeatherClient.forecastForCoordinates(0.0, -180.1) }
        assertThrows(IOException::class.java) { WeatherClient.forecastForCoordinates(0.0, Double.POSITIVE_INFINITY) }

        assertTrue(WeatherClient.isValidCoordinates(39.1031, -84.512))
        assertTrue(WeatherClient.isValidCoordinates(-90.0, -180.0))
        assertTrue(WeatherClient.isValidCoordinates(90.0, 180.0))
        assertFalse(WeatherClient.isValidCoordinates(Double.NaN, 0.0))
        assertFalse(WeatherClient.isValidCoordinates(0.0, Double.NaN))
        assertFalse(WeatherClient.isValidCoordinates(90.001, 0.0))
        assertFalse(WeatherClient.isValidCoordinates(0.0, 180.001))
    }
}
