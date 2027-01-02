package com.ridecompanion.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HolidayEffectsTest {
    @Test
    fun christmasRunsDecember24And25Only() {
        assertNull(HolidayEffects.effectFor(LocalDate.of(2026, 12, 23)))
        assertEquals(HolidayEffect.CHRISTMAS, HolidayEffects.effectFor(LocalDate.of(2026, 12, 24)))
        assertEquals(HolidayEffect.CHRISTMAS, HolidayEffects.effectFor(LocalDate.of(2026, 12, 25)))
        assertNull(HolidayEffects.effectFor(LocalDate.of(2026, 12, 26)))
        assertNull(HolidayEffects.effectFor(LocalDate.of(2026, 12, 27)))
    }

    @Test
    fun newYearRunsDecember31ThroughJanuary2IncludingTonight() {
        assertEquals(HolidayEffect.NEW_YEAR, HolidayEffects.effectFor(LocalDate.of(2026, 12, 31)))
        assertEquals(HolidayEffect.NEW_YEAR, HolidayEffects.effectFor(LocalDate.of(2027, 1, 1)))
        assertEquals(HolidayEffect.NEW_YEAR, HolidayEffects.effectFor(LocalDate.of(2027, 1, 2)))
        assertEquals(
            "Happy New Year 2027",
            HolidayEffects.greeting(HolidayEffect.NEW_YEAR, LocalDate.of(2027, 1, 2)),
        )
        assertNull(HolidayEffects.effectFor(LocalDate.of(2027, 1, 3)))
    }

    @Test
    fun independenceDayIsJuly4Only() {
        assertNull(HolidayEffects.effectFor(LocalDate.of(2027, 7, 3)))
        assertEquals(HolidayEffect.INDEPENDENCE_DAY, HolidayEffects.effectFor(LocalDate.of(2027, 7, 4)))
        assertNull(HolidayEffects.effectFor(LocalDate.of(2027, 7, 5)))
    }

    @Test
    fun valentinesDayIsFebruary14Only() {
        assertNull(HolidayEffects.effectFor(LocalDate.of(2027, 2, 13)))
        assertEquals(HolidayEffect.VALENTINES_DAY, HolidayEffects.effectFor(LocalDate.of(2027, 2, 14)))
        assertNull(HolidayEffects.effectFor(LocalDate.of(2027, 2, 15)))
    }

    @Test
    fun stPatricksDayIsMarch17Only() {
        assertNull(HolidayEffects.effectFor(LocalDate.of(2027, 3, 16)))
        assertEquals(HolidayEffect.ST_PATRICKS_DAY, HolidayEffects.effectFor(LocalDate.of(2027, 3, 17)))
        assertNull(HolidayEffects.effectFor(LocalDate.of(2027, 3, 18)))
    }

    @Test
    fun earthDayIsApril22Only() {
        assertNull(HolidayEffects.effectFor(LocalDate.of(2027, 4, 21)))
        assertEquals(HolidayEffect.EARTH_DAY, HolidayEffects.effectFor(LocalDate.of(2027, 4, 22)))
        assertNull(HolidayEffects.effectFor(LocalDate.of(2027, 4, 23)))
    }

    @Test
    fun halloweenIsOctober31Only() {
        assertNull(HolidayEffects.effectFor(LocalDate.of(2027, 10, 30)))
        assertEquals(HolidayEffect.HALLOWEEN, HolidayEffects.effectFor(LocalDate.of(2027, 10, 31)))
        assertNull(HolidayEffects.effectFor(LocalDate.of(2027, 11, 1)))
    }

    @Test
    fun thanksgivingIsTheFourthThursdayOfNovember() {
        // 2026: Thursdays are 5, 12, 19, 26.
        assertEquals(HolidayEffect.THANKSGIVING, HolidayEffects.effectFor(LocalDate.of(2026, 11, 26)))
        assertNull(HolidayEffects.effectFor(LocalDate.of(2026, 11, 19)))
        assertNull(HolidayEffects.effectFor(LocalDate.of(2026, 11, 27)))
        // 2027: Thursdays are 4, 11, 18, 25.
        assertEquals(HolidayEffect.THANKSGIVING, HolidayEffects.effectFor(LocalDate.of(2027, 11, 25)))
        assertNull(HolidayEffects.effectFor(LocalDate.of(2027, 11, 18)))
        assertNull(HolidayEffects.effectFor(LocalDate.of(2027, 11, 26)))
        // 2028: Thursdays are 2, 9, 16, 23, 30.
        assertEquals(HolidayEffect.THANKSGIVING, HolidayEffects.effectFor(LocalDate.of(2028, 11, 23)))
        assertNull(HolidayEffects.effectFor(LocalDate.of(2028, 11, 24)))
        assertNull(HolidayEffects.effectFor(LocalDate.of(2028, 11, 30)))
        // 2029: Thursdays are 1, 8, 15, 22, 29.
        assertEquals(HolidayEffect.THANKSGIVING, HolidayEffects.effectFor(LocalDate.of(2029, 11, 22)))
        assertNull(HolidayEffects.effectFor(LocalDate.of(2029, 11, 29)))
    }

    @Test
    fun newYearGreetingYearRollsForwardInDecember() {
        assertEquals(2027, HolidayEffects.newYearGreetingYear(LocalDate.of(2026, 12, 31)))
        assertEquals(2027, HolidayEffects.newYearGreetingYear(LocalDate.of(2027, 1, 1)))
        assertEquals(2027, HolidayEffects.newYearGreetingYear(LocalDate.of(2027, 1, 2)))
        assertEquals(2028, HolidayEffects.newYearGreetingYear(LocalDate.of(2027, 12, 31)))
    }

    @Test
    fun greetingMatchesNewYearAndStaysOffForOtherHolidays() {
        val newYear = LocalDate.of(2027, 1, 1)
        assertEquals("Happy New Year 2027", HolidayEffects.greeting(HolidayEffect.NEW_YEAR, newYear))
        assertEquals(
            "Happy New Year 2027",
            HolidayEffects.greeting(HolidayEffect.NEW_YEAR, LocalDate.of(2026, 12, 31)),
        )
        assertNull(HolidayEffects.greeting(HolidayEffect.CHRISTMAS, LocalDate.of(2026, 12, 25)))
        assertNull(HolidayEffects.greeting(HolidayEffect.INDEPENDENCE_DAY, LocalDate.of(2027, 7, 4)))
        assertNull(HolidayEffects.greeting(HolidayEffect.VALENTINES_DAY, LocalDate.of(2027, 2, 14)))
        assertNull(HolidayEffects.greeting(HolidayEffect.ST_PATRICKS_DAY, LocalDate.of(2027, 3, 17)))
        assertNull(HolidayEffects.greeting(HolidayEffect.EARTH_DAY, LocalDate.of(2027, 4, 22)))
        assertNull(HolidayEffects.greeting(HolidayEffect.HALLOWEEN, LocalDate.of(2027, 10, 31)))
        assertNull(HolidayEffects.greeting(HolidayEffect.THANKSGIVING, LocalDate.of(2027, 11, 25)))
    }

    @Test
    fun dismissedHolidayStaysHiddenForSameDateOnly() {
        val today = LocalDate.of(2027, 1, 2)
        assertFalse(HolidayEffects.isDismissedForDate(null, today))
        assertFalse(HolidayEffects.isDismissedForDate("", today))
        assertFalse(HolidayEffects.isDismissedForDate("   ", today))
        assertTrue(HolidayEffects.isDismissedForDate("2027-01-02", today))
        assertTrue(HolidayEffects.isDismissedForDate(" 2027-01-02 ", today))
        assertFalse(HolidayEffects.isDismissedForDate("2027-01-01", today))
        assertFalse(HolidayEffects.isDismissedForDate("2026-12-31", LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun nonHolidayDatesHaveNoEffectOrGreeting() {
        assertNull(HolidayEffects.effectFor(LocalDate.of(2027, 3, 15)))
        assertNull(HolidayEffects.effectFor(LocalDate.of(2027, 12, 30)))
        assertNull(HolidayEffects.effectFor(LocalDate.of(2027, 6, 30)))
        assertNull(HolidayEffects.effectFor(LocalDate.of(2027, 11, 1)))
    }
}
