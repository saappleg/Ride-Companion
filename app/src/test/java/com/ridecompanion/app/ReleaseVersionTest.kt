package com.ridecompanion.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseVersionTest {
    @Test
    fun betaVersionNamesAreParsed() {
        val beta = ReleaseUpdater.Version.parse("1.0.0-beta")
        assertEquals(ReleaseUpdater.Version(1, 0, 0, "beta"), beta)
        assertEquals("1.0.0-beta", beta?.asName())
    }

    @Test
    fun stableReleaseIsNewerThanBetaAndBetaIsNewerThanOlderBuild() {
        val beta = ReleaseUpdater.Version.parse("v1.0.0-beta")!!
        val stable = ReleaseUpdater.Version.parse("v1.0.0")!!
        val older = ReleaseUpdater.Version.parse("0.5.99")!!
        assertTrue(stable > beta)
        assertTrue(beta > older)
        assertTrue(ReleaseUpdater.Version.parse("1.0.0-beta.2")!! > beta)
        assertTrue(ReleaseUpdater.Version.parse("1.0.0-beta.10")!! > ReleaseUpdater.Version.parse("1.0.0-beta.2")!!)
    }

    @Test
    fun invalidNamesAreRejected() {
        assertNull(ReleaseUpdater.Version.parse("1.0 beta"))
        assertNull(ReleaseUpdater.Version.parse("v1.0"))
        assertNull(ReleaseUpdater.Version.parse("1.0.0-"))
    }
}
