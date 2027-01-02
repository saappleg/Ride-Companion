package com.ridecompanion.app

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month

enum class HolidayEffect {
    CHRISTMAS,
    NEW_YEAR,
    INDEPENDENCE_DAY,
    VALENTINES_DAY,
    ST_PATRICKS_DAY,
    EARTH_DAY,
    HALLOWEEN,
    THANKSGIVING,
}

data class HolidayTap(
    val id: Long,
    val xFraction: Float,
    val yFraction: Float,
)

object HolidayEffects {
    /**
     * Local calendar windows for the passenger display decorations.
     * Christmas Eve and Christmas Day, New Year's Eve through January 2 so the
     * celebration stays on through New Year's Day and the following evening,
     * Independence Day, Valentine's Day, St. Patrick's Day, Earth Day, Halloween,
     * and Thanksgiving (the fourth Thursday of November).
     */
    fun effectFor(date: LocalDate): HolidayEffect? {
        val month = date.month
        val day = date.dayOfMonth
        return when {
            month == Month.DECEMBER && day in 24..25 -> HolidayEffect.CHRISTMAS
            (month == Month.DECEMBER && day == 31) ||
                (month == Month.JANUARY && day in 1..2) -> HolidayEffect.NEW_YEAR
            month == Month.FEBRUARY && day == 14 -> HolidayEffect.VALENTINES_DAY
            month == Month.MARCH && day == 17 -> HolidayEffect.ST_PATRICKS_DAY
            month == Month.APRIL && day == 22 -> HolidayEffect.EARTH_DAY
            month == Month.JULY && day == 4 -> HolidayEffect.INDEPENDENCE_DAY
            month == Month.OCTOBER && day == 31 -> HolidayEffect.HALLOWEEN
            month == Month.NOVEMBER &&
                date.dayOfWeek == DayOfWeek.THURSDAY &&
                day in 22..28 -> HolidayEffect.THANKSGIVING
            else -> null
        }
    }

    /** New Year's Eve greets the incoming year; January greets the current year. */
    fun newYearGreetingYear(date: LocalDate): Int =
        if (date.month == Month.DECEMBER) date.year + 1 else date.year

    fun greeting(effect: HolidayEffect, date: LocalDate): String? =
        if (effect == HolidayEffect.NEW_YEAR) {
            "Happy New Year ${newYearGreetingYear(date)}"
        } else {
            null
        }

    /** A cleared holiday effect stays hidden until the local date changes. */
    fun isDismissedForDate(dismissedDate: String?, date: LocalDate): Boolean =
        !dismissedDate.isNullOrBlank() && dismissedDate.trim() == date.toString()
}
