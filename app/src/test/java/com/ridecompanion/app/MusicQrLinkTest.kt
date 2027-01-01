package com.ridecompanion.app

import org.junit.Assert.assertEquals
import org.junit.Test

class MusicQrLinkTest {
    @Test
    fun httpsRelayLinkIsAccepted() {
        val link = "https://relay.example/r/abc123?mode=jam#key=secret"
        assertEquals(link, validMusicQrLink("  $link  "))
    }

    @Test
    fun emptyOrUnsafeLinksAreRejected() {
        assertEquals("", validMusicQrLink(""))
        assertEquals("", validMusicQrLink("   "))
        assertEquals("", validMusicQrLink("http://relay.example/r/abc"))
        assertEquals("", validMusicQrLink("javascript:alert(1)"))
        assertEquals("", validMusicQrLink("https://relay.example/" + "a".repeat(600)))
    }
}
