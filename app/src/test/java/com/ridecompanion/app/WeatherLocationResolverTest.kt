package com.ridecompanion.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherLocationResolverTest {
    @Test
    fun validCoordinatesInsideWorldBounds() {
        assertTrue(WeatherLocationResolver.isValidCoordinates(0.0, 0.0))
        assertTrue(WeatherLocationResolver.isValidCoordinates(39.1031, -84.5120))
        assertTrue(WeatherLocationResolver.isValidCoordinates(90.0, 180.0))
        assertTrue(WeatherLocationResolver.isValidCoordinates(-90.0, -180.0))
    }

    @Test
    fun outOfRangeCoordinatesAreRejected() {
        assertFalse(WeatherLocationResolver.isValidCoordinates(90.0001, 0.0))
        assertFalse(WeatherLocationResolver.isValidCoordinates(-90.0001, 0.0))
        assertFalse(WeatherLocationResolver.isValidCoordinates(0.0, 180.0001))
        assertFalse(WeatherLocationResolver.isValidCoordinates(0.0, -180.0001))
    }

    @Test
    fun nonFiniteCoordinatesAreRejected() {
        assertFalse(WeatherLocationResolver.isValidCoordinates(Double.NaN, 0.0))
        assertFalse(WeatherLocationResolver.isValidCoordinates(0.0, Double.NaN))
        assertFalse(WeatherLocationResolver.isValidCoordinates(Double.POSITIVE_INFINITY, 0.0))
        assertFalse(WeatherLocationResolver.isValidCoordinates(0.0, Double.NEGATIVE_INFINITY))
    }
}
