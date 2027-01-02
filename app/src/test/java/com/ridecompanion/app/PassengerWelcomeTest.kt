package com.ridecompanion.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PassengerWelcomeTest {
    @Test
    fun blankNameNeverShowsWelcome() {
        assertFalse(PassengerWelcome.shouldShow("", revision = 4L, shownName = "Sam", shownRevision = 3L))
        assertFalse(PassengerWelcome.shouldShow("", revision = 4L, shownName = "", shownRevision = -1L))
    }

    @Test
    fun newRevisionShowsWelcomeAndRepeatedPayloadDoesNot() {
        assertTrue(PassengerWelcome.shouldShow("Sam", revision = 4L, shownName = "Sam", shownRevision = 3L))
        assertFalse(PassengerWelcome.shouldShow("Sam", revision = 5L, shownName = "Sam", shownRevision = 5L))
        assertTrue(PassengerWelcome.shouldShow("Sam", revision = 1L, shownName = "", shownRevision = -1L))
    }

    @Test
    fun legacyPayloadComparesNamesWhenRevisionIsMissing() {
        assertTrue(PassengerWelcome.shouldShow("Sam", revision = -1L, shownName = "", shownRevision = -1L))
        assertFalse(PassengerWelcome.shouldShow("Sam", revision = -1L, shownName = "Sam", shownRevision = -1L))
        assertTrue(PassengerWelcome.shouldShow("Alex", revision = -1L, shownName = "Sam", shownRevision = -1L))
    }
}
