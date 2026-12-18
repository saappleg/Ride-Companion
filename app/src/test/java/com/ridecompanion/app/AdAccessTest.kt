package com.ridecompanion.app

import org.junit.Assert.*
import org.junit.Test

class AdAccessTest {
    @Test fun otherMediaCannotReveal() {
        for (type in listOf(AdAccess.ORDINARY, AdAccess.RETIRED)) {
            val gate = AdAgeCheck(type)
            assertFalse(gate.request())
            assertNull(gate.confirm())
        }
    }
    @Test fun declineOrExpiryDiscardsRequest() {
        val gate = AdAgeCheck(AdAccess.SNIFFIES)
        assertTrue(gate.request())
        gate.close()
        assertFalse(gate.request())
        assertNull(gate.confirm())
    }
    @Test fun oneConfirmationPerShowing() {
        for ((type,url) in mapOf(
            AdAccess.MEETMARKET to "https://meetmarket.io/about",
            AdAccess.SNIFFIES to "https://sniffies.com/pages/about-sniffies",
        )) {
            val gate = AdAgeCheck(type)
            assertNull(gate.confirm())
            assertTrue(gate.request())
            assertFalse(gate.request())
            assertEquals(url, gate.confirm())
            assertNull(gate.confirm())
            gate.close()
            assertNull(gate.confirm())
            assertNull(AdAgeCheck(type).confirm())
        }
    }
    @Test fun wrongContentSameLengthDoesNotEnablePrompt() {
        val bytes = ByteArray(967698)
        assertEquals(AdAccess.ORDINARY, AdAccess.identify(bytes.size.toLong()) { bytes.inputStream() })
    }
    @Test fun noReadForUnrelatedSize() {
        assertEquals(AdAccess.ORDINARY, AdAccess.identify(42) { error("unnecessary read") })
    }

    @Test fun exactCurrentExportsMapOnlyToTheirOwnService() {
        assertEquals(
            AdAccess.MEETMARKET,
            AdAccess.identifyFingerprint(967698L, "a05e939224d9c1fde89b57f27f33e36e6badc4c6187ba30bb559b06c52d3deba"),
        )
        assertEquals(
            AdAccess.SNIFFIES,
            AdAccess.identifyFingerprint(1052094L, "d9ec1dd08bdbb40a74dbd1fb72d6a75995322743a31e0bc64c2b5d858647ab55"),
        )
    }

    @Test fun oldExportsAreRetired() {
        assertEquals(
            AdAccess.RETIRED,
            AdAccess.identifyFingerprint(971870L, "186834844aa26135fb586741c2aa5851eabd79d976e768c33668d7dccf63c6e0"),
        )
        assertEquals(
            AdAccess.RETIRED,
            AdAccess.identifyFingerprint(2559082L, "7a27dd809aa61f38cd60531c1f062b801eb51fb5f892bc8168096d7d1051abec"),
        )
        assertEquals(
            AdAccess.RETIRED,
            AdAccess.identifyFingerprint(2154891L, "108f015216995f743d8996536468672064d4724154a23f41dd17145788700eb7"),
        )
    }

    @Test fun posterImagesCannotEnableAdultQrDisclosure() {
        assertEquals(AdAccess.ORDINARY, AdAccess.identifyVisualHash(0x0080f0f0f4f0e3e0UL.toLong()))
        assertEquals(AdAccess.ORDINARY, AdAccess.identifyVisualHash(0x00d0f8fcffff4200UL.toLong()))
        assertEquals(AdAccess.RETIRED, AdAccess.identifyVisualHash(0x1f3f3f0f01053f1fUL.toLong()))
        assertEquals(AdAccess.RETIRED, AdAccess.identifyVisualHash(0x98dfdfc0c61f0302UL.toLong()))
        assertEquals(AdAccess.ORDINARY, AdAccess.identifyVisualHash(0L))
    }

    @Test fun serviceQrAndFilenamesRetireEarlierCopies() {
        assertEquals(AdAccess.RETIRED, AdAccess.identifyQr("https://meetmarket.io/about"))
        assertEquals(AdAccess.RETIRED, AdAccess.identifyQr("https://sniffies.com/pages/about-sniffies"))
        assertEquals(AdAccess.ORDINARY, AdAccess.identifyQr("https://example.com/"))
        assertEquals(AdAccess.RETIRED, AdAccess.identifyName("Meetmarket final (1).jpg"))
        assertEquals(AdAccess.RETIRED, AdAccess.identifyName("sniffies.mp4"))
        assertEquals(AdAccess.ORDINARY, AdAccess.identifyName("cincinnati-skyline.mp4"))
    }
}
