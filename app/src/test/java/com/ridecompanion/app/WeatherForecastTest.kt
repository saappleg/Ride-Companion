package com.ridecompanion.app

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import java.util.Locale

class WeatherForecastTest {
    companion object {
        private val DAY_CODES = intArrayOf(61, 0, 3, 2, 80, 71, 95)
        private val DAY_HIGHS = doubleArrayOf(70.4, 65.0, 62.0, 68.0, 66.0, 58.0, 64.0)
        private val DAY_LOWS = doubleArrayOf(50.6, 48.0, 46.0, 47.0, 49.0, 40.0, 45.0)
        private val DAY_RAINS = intArrayOf(40, 0, 10, 5, 30, 20, 60)
    }

    private fun openMeteoResponse(
        days: Int = 7,
        currentTime: String? = "2027-01-02T20:30",
        currentTemperature: Any? = 68.2,
        currentPrecipitation: Any? = 0.0,
        currentCode: Any? = 2,
    ): JSONObject {
        val startDate = LocalDate.of(2027, 1, 2)
        val dailyTimes = JSONArray()
        val dailyCodes = JSONArray()
        val dailyHighs = JSONArray()
        val dailyLows = JSONArray()
        val dailyRains = JSONArray()
        val hourlyTimes = JSONArray()
        val hourlyTemperatures = JSONArray()
        val hourlyCodes = JSONArray()
        val hourlyRains = JSONArray()
        for (dayIndex in 0 until days) {
            val date = startDate.plusDays(dayIndex.toLong()).toString()
            val pattern = dayIndex % 7
            dailyTimes.put(date)
            dailyCodes.put(DAY_CODES[pattern])
            dailyHighs.put(DAY_HIGHS[pattern])
            dailyLows.put(DAY_LOWS[pattern])
            dailyRains.put(DAY_RAINS[pattern])
            for (hour in 0 until 24) {
                hourlyTimes.put(String.format(Locale.US, "%sT%02d:00", date, hour))
                hourlyTemperatures.put(65.0)
                hourlyCodes.put(3)
                hourlyRains.put(20)
            }
        }
        val current = JSONObject()
        if (currentTime != null) current.put("time", currentTime)
        if (currentTemperature != null) current.put("temperature_2m", currentTemperature)
        if (currentPrecipitation != null) current.put("precipitation", currentPrecipitation)
        if (currentCode != null) current.put("weather_code", currentCode)
        return JSONObject()
            .put("latitude", 39.1)
            .put("longitude", -84.5)
            .put("timezone", "America/New_York")
            .put("current", current)
            .put(
                "hourly",
                JSONObject()
                    .put("time", hourlyTimes)
                    .put("temperature_2m", hourlyTemperatures)
                    .put("weather_code", hourlyCodes)
                    .put("precipitation_probability", hourlyRains),
            )
            .put(
                "daily",
                JSONObject()
                    .put("time", dailyTimes)
                    .put("weather_code", dailyCodes)
                    .put("temperature_2m_max", dailyHighs)
                    .put("temperature_2m_min", dailyLows)
                    .put("precipitation_probability_max", dailyRains),
            )
    }

    @Test
    fun forecastResponseParsesSevenDaysAndNextSevenHours() {
        val now = 1_800_000_000_000L
        val result = WeatherClient.parseForecastResponse(openMeteoResponse(), "Cincinnati, Ohio", now)

        assertEquals("Cincinnati, Ohio", result.getString("area"))
        assertEquals("68°F · Partly cloudy", result.getString("summary"))
        assertEquals("No weather note right now.", result.getString("tip"))
        assertEquals(now, result.getLong("updatedAt"))

        val forecast = result.getJSONArray("forecast")
        assertEquals(7, forecast.length())
        val first = forecast.getJSONObject(0)
        assertEquals("2027-01-02", first.getString("date"))
        assertEquals(70, first.getInt("highF"))
        assertEquals(51, first.getInt("lowF"))
        assertEquals("Rain", first.getString("condition"))
        assertEquals(40, first.getInt("rainChance"))
        val last = forecast.getJSONObject(6)
        assertEquals("2027-01-08", last.getString("date"))
        assertEquals(64, last.getInt("highF"))
        assertEquals(45, last.getInt("lowF"))
        assertEquals("Thunderstorms", last.getString("condition"))
        assertEquals(60, last.getInt("rainChance"))
        assertFalse(first.has("hour"))

        val hourly = result.getJSONArray("hourly")
        assertEquals(WeatherClient.FORECAST_HOURS, hourly.length())
        assertEquals(7, hourly.length())
        val firstHour = hourly.getJSONObject(0)
        assertEquals("21:00", firstHour.getString("time"))
        assertEquals(65, firstHour.getInt("temperatureF"))
        assertEquals("Overcast", firstHour.getString("condition"))
        assertEquals(20, firstHour.getInt("rainChance"))
        assertEquals("03:00", hourly.getJSONObject(6).getString("time"))
    }

    @Test
    fun hourlyForecastUsesOnlyHoursStrictlyAfterCurrentTime() {
        val response = openMeteoResponse()
        response.getJSONObject("current").put("time", "2027-01-02T22:00")
        val exactHour = WeatherClient.parseForecastResponse(response, "Cincinnati", 123L)
            .getJSONArray("hourly")
        assertEquals(7, exactHour.length())
        assertEquals("23:00", exactHour.getJSONObject(0).getString("time"))
        assertEquals("00:00", exactHour.getJSONObject(1).getString("time"))
        assertEquals("05:00", exactHour.getJSONObject(6).getString("time"))

        response.getJSONObject("current").put("time", "2027-01-02T22:45")
        val midHour = WeatherClient.parseForecastResponse(response, "Cincinnati", 123L)
            .getJSONArray("hourly")
        assertEquals(7, midHour.length())
        assertEquals("23:00", midHour.getJSONObject(0).getString("time"))
        assertEquals("05:00", midHour.getJSONObject(6).getString("time"))
    }

    @Test
    fun hourlyForecastWithoutCurrentTimeStartsWithFirstSlots() {
        val response = openMeteoResponse()
        response.getJSONObject("current").remove("time")

        val hourly = WeatherClient.parseForecastResponse(response, "Cincinnati", 123L)
            .getJSONArray("hourly")

        assertEquals(7, hourly.length())
        assertEquals("00:00", hourly.getJSONObject(0).getString("time"))
        assertEquals("06:00", hourly.getJSONObject(6).getString("time"))
    }

    @Test
    fun missingDailyOrHourlyStillReturnsAvailableConditions() {
        val response = openMeteoResponse()
        response.remove("daily")
        response.remove("hourly")

        val result = WeatherClient.parseForecastResponse(response, "Cincinnati", 123L)

        assertEquals("68°F · Partly cloudy", result.getString("summary"))
        assertEquals(0, result.getJSONArray("forecast").length())
        assertEquals(0, result.getJSONArray("hourly").length())

        val onlyHourlyMissing = openMeteoResponse()
        onlyHourlyMissing.remove("hourly")
        val withForecast = WeatherClient.parseForecastResponse(onlyHourlyMissing, "Cincinnati", 123L)
        assertEquals(7, withForecast.getJSONArray("forecast").length())
        assertEquals(0, withForecast.getJSONArray("hourly").length())
    }

    @Test
    fun forecastResponseRequiresCurrentTemperature() {
        val response = openMeteoResponse(currentTemperature = null)

        assertThrows(IOException::class.java) {
            WeatherClient.parseForecastResponse(response, "Cincinnati", 123L)
        }
        val textTemperature = openMeteoResponse(currentTemperature = "warm")
        val error = assertThrows(IOException::class.java) {
            WeatherClient.parseForecastResponse(textTemperature, "Cincinnati", 123L)
        }
        assertEquals("Current weather wasn't returned.", error.message)
        assertThrows(IOException::class.java) {
            WeatherClient.parseForecastResponse(JSONObject(), "Cincinnati", 123L)
        }
    }

    @Test
    fun malformedHourlyEntriesAreSkippedWithoutShiftingArrays() {
        val response = openMeteoResponse()
        val hourly = response.getJSONObject("hourly")
        hourly.getJSONArray("temperature_2m").put(21, "warm")
        hourly.getJSONArray("time").put(22, "not-a-time")
        hourly.getJSONArray("weather_code").put(23, 150)
        hourly.getJSONArray("temperature_2m").put(24, 71.6)
        hourly.getJSONArray("weather_code").put(24, 61)
        hourly.getJSONArray("precipitation_probability").put(24, 150)

        val result = WeatherClient.parseForecastResponse(response, "Cincinnati", 123L)
            .getJSONArray("hourly")

        assertEquals(WeatherClient.FORECAST_HOURS, result.length())
        val first = result.getJSONObject(0)
        assertEquals("00:00", first.getString("time"))
        assertEquals(72, first.getInt("temperatureF"))
        assertEquals("Rain", first.getString("condition"))
        assertEquals(100, first.getInt("rainChance"))
        assertEquals("06:00", result.getJSONObject(6).getString("time"))
    }

    @Test
    fun malformedDailyEntriesAreSkipped() {
        val response = openMeteoResponse()
        val daily = response.getJSONObject("daily")
        daily.getJSONArray("weather_code").put(0, 150)
        daily.getJSONArray("time").put(1, "")
        daily.getJSONArray("temperature_2m_max").put(2, "hot")
        daily.getJSONArray("temperature_2m_min").put(3, JSONObject.NULL)

        val forecast = WeatherClient.parseForecastResponse(response, "Cincinnati", 123L)
            .getJSONArray("forecast")

        assertEquals(3, forecast.length())
        assertEquals("2027-01-06", forecast.getJSONObject(0).getString("date"))
        assertEquals("Rain showers", forecast.getJSONObject(0).getString("condition"))
        assertEquals(66, forecast.getJSONObject(0).getInt("highF"))
        assertEquals(49, forecast.getJSONObject(0).getInt("lowF"))
        assertEquals(30, forecast.getJSONObject(0).getInt("rainChance"))
        assertEquals("2027-01-08", forecast.getJSONObject(2).getString("date"))
    }

    @Test
    fun forecastAndHourlyAreCappedAtSeven() {
        assertEquals(7, WeatherClient.FORECAST_DAYS)
        assertEquals(7, WeatherClient.FORECAST_HOURS)
        val result = WeatherClient.parseForecastResponse(openMeteoResponse(days = 10), "Cincinnati", 123L)

        val forecast = result.getJSONArray("forecast")
        assertEquals(7, forecast.length())
        assertEquals("2027-01-02", forecast.getJSONObject(0).getString("date"))
        assertEquals("2027-01-08", forecast.getJSONObject(6).getString("date"))
        assertEquals(7, result.getJSONArray("hourly").length())
    }

    @Test
    fun rainChanceIsClampedToZeroThroughHundred() {
        val response = openMeteoResponse()
        val daily = response.getJSONObject("daily").getJSONArray("precipitation_probability_max")
        daily.put(0, 150)
        daily.put(1, -20)
        val hourly = response.getJSONObject("hourly").getJSONArray("precipitation_probability")
        hourly.put(21, 150)
        hourly.put(22, -20)

        val result = WeatherClient.parseForecastResponse(response, "Cincinnati", 123L)

        assertEquals(100, result.getJSONArray("forecast").getJSONObject(0).getInt("rainChance"))
        assertEquals(0, result.getJSONArray("forecast").getJSONObject(1).getInt("rainChance"))
        assertEquals(100, result.getJSONArray("hourly").getJSONObject(0).getInt("rainChance"))
        assertEquals(0, result.getJSONArray("hourly").getJSONObject(1).getInt("rainChance"))
    }

    @Test
    fun currentPrecipitationShowsUmbrellaTip() {
        val response = openMeteoResponse(currentPrecipitation = 0.2, currentCode = 2)

        val result = WeatherClient.parseForecastResponse(response, "Cincinnati", 123L)

        assertEquals("68°F · Partly cloudy · Precipitation now", result.getString("summary"))
        assertEquals("Rain is nearby—an umbrella may help.", result.getString("tip"))
    }

    @Test
    fun wmoCodesMapToExistingConditionWords() {
        val response = openMeteoResponse()
        val codes = response.getJSONObject("daily").getJSONArray("weather_code")
        val expectedCodes = intArrayOf(0, 51, 80, 85, 96, 77, 1)
        expectedCodes.forEachIndexed { index, code -> codes.put(index, code) }

        val forecast = WeatherClient.parseForecastResponse(response, "Cincinnati", 123L)
            .getJSONArray("forecast")

        val expectedWords = listOf(
            "Clear",
            "Drizzle",
            "Rain showers",
            "Snow showers",
            "Thunderstorms",
            "Snow",
            "Clear",
        )
        expectedWords.forEachIndexed { index, word ->
            assertEquals(word, forecast.getJSONObject(index).getString("condition"))
        }
    }

    @Test
    fun tipsFollowConditionsAndTemperature() {
        fun tipFor(code: Int, precipitation: Double, temperature: Double): String {
            val response = openMeteoResponse(
                currentCode = code,
                currentPrecipitation = precipitation,
                currentTemperature = temperature,
            )
            return WeatherClient.parseForecastResponse(response, "Cincinnati", 123L).getString("tip")
        }

        assertEquals("Snow is nearby—watch for slippery steps.", tipFor(71, 0.0, 60.0))
        assertEquals("Icy weather may make steps slippery.", tipFor(66, 0.0, 60.0))
        assertEquals("Rain is nearby—an umbrella may help.", tipFor(2, 0.2, 60.0))
        assertEquals("Warm weather—bring water if needed.", tipFor(0, 0.0, 90.0))
        assertEquals("Cold outside—bring a warm layer.", tipFor(0, 0.0, 20.0))
        assertEquals("No weather note right now.", tipFor(2, 0.0, 60.0))
    }

    @Test
    fun areaUsesHintFallbackAndStaysBounded() {
        val fallback = WeatherClient.parseForecastResponse(openMeteoResponse(), "   ", 123L)
        assertEquals("Current location", fallback.getString("area"))

        val longArea = "A".repeat(80)
        val bounded = WeatherClient.parseForecastResponse(openMeteoResponse(), longArea, 123L)
        assertEquals(48, bounded.getString("area").length)
        assertEquals("A".repeat(48), bounded.getString("area"))
    }

    @Test
    fun geocodingResponseBuildsAreaAndCoordinates() {
        val response = JSONObject().put(
            "results",
            JSONArray().put(
                JSONObject()
                    .put("name", "Cincinnati")
                    .put("admin1", "Ohio")
                    .put("latitude", 39.1031)
                    .put("longitude", -84.512),
            ),
        )

        val place = WeatherClient.parseGeocodeResponse(response, "Fallback")

        assertEquals("Cincinnati, Ohio", place.area)
        assertEquals(39.1031, place.latitude, 0.0001)
        assertEquals(-84.512, place.longitude, 0.0001)

        val onlyCity = JSONObject().put(
            "results",
            JSONArray().put(
                JSONObject()
                    .put("name", "Cincinnati")
                    .put("admin1", "Cincinnati")
                    .put("latitude", 39.1031)
                    .put("longitude", -84.512),
            ),
        )
        assertEquals("Cincinnati", WeatherClient.parseGeocodeResponse(onlyCity, "Fallback").area)

        val blankName = JSONObject().put(
            "results",
            JSONArray().put(
                JSONObject()
                    .put("name", "")
                    .put("latitude", 39.1031)
                    .put("longitude", -84.512),
            ),
        )
        assertEquals("Fallback", WeatherClient.parseGeocodeResponse(blankName, "Fallback").area)
    }

    @Test
    fun geocodingRejectsMissingOrInvalidResults() {
        val missing = assertThrows(IOException::class.java) {
            WeatherClient.parseGeocodeResponse(JSONObject(), "Cincinnati")
        }
        assertEquals("We couldn't find that city. Check the spelling and try again.", missing.message)

        val invalidCoordinates = JSONObject().put(
            "results",
            JSONArray().put(
                JSONObject()
                    .put("name", "Nowhere")
                    .put("latitude", 999.0)
                    .put("longitude", 0.0),
            ),
        )
        val invalid = assertThrows(IOException::class.java) {
            WeatherClient.parseGeocodeResponse(invalidCoordinates, "Nowhere")
        }
        assertEquals("We couldn't find that city. Check the spelling and try again.", invalid.message)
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
    fun shouldAutoRefreshUsesTwentyMinuteInterval() {
        val now = 1_800_000_000_000L
        val interval = WeatherClient.AUTO_REFRESH_INTERVAL_MS

        assertEquals(20 * 60 * 1_000L, interval)
        assertEquals(5 * 60 * 1_000L, WeatherClient.RETRY_INTERVAL_MS)
        assertTrue(WeatherClient.shouldAutoRefresh(0L, now))
        assertTrue(WeatherClient.shouldAutoRefresh(-1L, now))
        assertFalse(WeatherClient.shouldAutoRefresh(now - interval + 1L, now))
        assertTrue(WeatherClient.shouldAutoRefresh(now - interval, now))
        assertTrue(WeatherClient.shouldAutoRefresh(now - 60 * 60 * 1_000L, now))
        assertFalse(WeatherClient.shouldAutoRefresh(now + 1L, now))
        assertTrue(WeatherClient.shouldAutoRefresh(0L, 1_800_000_000_000L))
    }

    @Test
    fun currentConditionsFreshnessWindowIsOneHour() {
        val now = 1_800_000_000_000L
        val maxAge = WeatherClient.CURRENT_CONDITIONS_MAX_AGE_MS

        assertEquals(60 * 60 * 1_000L, maxAge)
        assertFalse(WeatherClient.isCurrentConditionsFresh(0L, now))
        assertFalse(WeatherClient.isCurrentConditionsFresh(-1L, now))
        assertTrue(WeatherClient.isCurrentConditionsFresh(now, now))
        assertTrue(WeatherClient.isCurrentConditionsFresh(now - maxAge + 1L, now))
        assertFalse(WeatherClient.isCurrentConditionsFresh(now - maxAge, now))
        assertFalse(WeatherClient.isCurrentConditionsFresh(now + 1L, now))
    }

    @Test
    fun weatherInputsAreValidatedBeforeNetwork() {
        val cityError = assertThrows(IOException::class.java) {
            WeatherClient.forecastForCity("   ", "")
        }
        assertEquals("Set a weather city in the passenger-facing profile first.", cityError.message)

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
