package com.ridecompanion.app

import java.io.InputStream
import java.security.MessageDigest

// Consent is held only for the current ad playback. No answer is persisted.
internal enum class AdAccess(val brand: String = "") {
    ORDINARY, RETIRED, MEETMARKET("Meetmarket"), SNIFFIES("Sniffies");

    companion object {
        private data class Fingerprint(val size: Long, val digest: String)

        private val fingerprints = mapOf(
            Fingerprint(967698L, "a05e939224d9c1fde89b57f27f33e36e6badc4c6187ba30bb559b06c52d3deba") to MEETMARKET,
            Fingerprint(1052094L, "d9ec1dd08bdbb40a74dbd1fb72d6a75995322743a31e0bc64c2b5d858647ab55") to SNIFFIES,
            Fingerprint(971870L, "186834844aa26135fb586741c2aa5851eabd79d976e768c33668d7dccf63c6e0") to RETIRED,
            Fingerprint(1057738L, "3ae018c1c938de5f9201fa78fcc629b62cdbbd422b46fbf116c7affc9232ef42") to RETIRED,
            Fingerprint(2559082L, "7a27dd809aa61f38cd60531c1f062b801eb51fb5f892bc8168096d7d1051abec") to RETIRED,
            Fingerprint(2851284L, "7260a33c24d2e9481b78f844f1c9d1110ec29b8eac60fa916528d34b2395e119") to RETIRED,
            Fingerprint(2154891L, "108f015216995f743d8996536468672064d4724154a23f41dd17145788700eb7") to RETIRED,
            Fingerprint(2651461L, "346a4261df026b605ad2c2a09869e3f5647c84a5c9630ac5fe6fd3f15dcff26e") to RETIRED,
            Fingerprint(4075L, "4075d7d04a2e350962ccb631887efae365f55501fedebbb325d82b203af8fc80") to RETIRED,
            Fingerprint(2686197L, "d9976b0db01af40fec70a4c64d1af156b65516a9faca040b6f80b54430437cc3") to RETIRED,
            Fingerprint(461L, "3ab0af611accfd8dfe8daa2ab0a758f7055b0fbe4fdbb96badfe066b670a4502") to RETIRED,
            Fingerprint(452L, "7205bcf4cb73e37050425bc3099b1ee409960a8fbbdaee2c2088cd85b3f55676") to RETIRED,
        )
        private val recognizedSizes = fingerprints.keys.map { it.size }.toSet()
        private const val MAX_IDENTIFICATION_BYTES = 3_000_000L

        private val retiredVisuals = setOf(
            0x0f0f0f01191f1f0fUL.toLong(),
            0x1f3f3f0f01053f1fUL.toLong(),
            0x707e7ff0cfcf8200UL.toLong(),
            0x98dfdfc0c61f0302UL.toLong(),
        )

        fun identify(length: Long, open: () -> InputStream): AdAccess {
            if (length >= 0 && length !in recognizedSizes) return ORDINARY
            val digest = MessageDigest.getInstance("SHA-256")
            var count = 0L
            open().use { input ->
                val buffer = ByteArray(32768)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    count += n
                    if (count > MAX_IDENTIFICATION_BYTES) return ORDINARY
                    digest.update(buffer, 0, n)
                }
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
            return identifyFingerprint(count, hash)
        }

        fun identifyFingerprint(size: Long, digest: String): AdAccess =
            fingerprints[Fingerprint(size, digest.lowercase())] ?: ORDINARY

        fun identifyVisualHash(hash: Long): AdAccess =
            if (retiredVisuals.any { java.lang.Long.bitCount(it xor hash) <= 8 }) RETIRED else ORDINARY

        fun identifyQr(value: String): AdAccess {
            val host = runCatching { java.net.URI(value).host?.lowercase() }.getOrNull()
            return if (host == "meetmarket.io" || host == "www.meetmarket.io" ||
                host == "sniffies.com" || host == "www.sniffies.com"
            ) RETIRED else ORDINARY
        }

        fun identifyName(displayName: String?): AdAccess {
            val name = displayName.orEmpty().lowercase()
            return if ("meetmarket" in name || "sniffies" in name) RETIRED else ORDINARY
        }
    }
}

// One instance per playback. A fresh affirmative action is required each time.
internal class AdAgeCheck(private val campaign: AdAccess) {
    private enum class Stage { PLAYING, ASKING, SHOWING, CLOSED }
    private var stage = Stage.PLAYING

    fun request(): Boolean {
        if (campaign.brand.isEmpty() || stage != Stage.PLAYING) return false
        stage = Stage.ASKING
        return true
    }

    fun confirm(): String? {
        if (stage != Stage.ASKING) return null
        stage = Stage.SHOWING
        return when (campaign) {
            AdAccess.MEETMARKET -> "https://meetmarket.io/about"
            AdAccess.SNIFFIES -> "https://sniffies.com/pages/about-sniffies"
            else -> null
        }
    }

    fun close() { stage = Stage.CLOSED }
}
