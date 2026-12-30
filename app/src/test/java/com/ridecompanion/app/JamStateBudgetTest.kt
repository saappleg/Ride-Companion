package com.ridecompanion.app

import org.junit.Assert.*
import org.junit.Test

class JamStateBudgetTest {
    @Test fun byteBudgetRecoversAfterWindow() {
        var clock = 100L
        val budget = JamStateBudget { clock }
        repeat(25) { assertTrue(budget.reserve(100 * 1024)) }
        assertFalse(budget.reserve(1))
        clock += 60_000
        assertTrue(budget.reserve(128 * 1024))
    }
    @Test fun smallBurstsAreBoundedAndExpireIndividually() {
        var clock = 0L
        val budget = JamStateBudget { clock }
        repeat(200) { assertTrue(budget.reserve(128)); clock++ }
        assertFalse(budget.reserve(128))
        clock = 60000
        assertTrue(budget.reserve(128))
        assertFalse(budget.reserve(128))
    }
}
