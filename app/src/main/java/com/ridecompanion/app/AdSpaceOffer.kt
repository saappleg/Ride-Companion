package com.ridecompanion.app

internal data class AdSpacePlan(
    val price: String,
    val period: String,
    val title: String,
    val detail: String,
)

/**
 * The two monthly plans shown by the "buy ad space" house ad and the hosted
 * /advertise page. Kept free of Android types so it can be unit tested.
 */
internal object AdSpaceOffer {
    const val DEFAULT_RELAY_ORIGIN = "https://ride-companion-music-relay.sapplegater.workers.dev"
    const val ADVERTISE_PATH = "/advertise"
    const val BRAND = "Ride Companion Ads"
    const val HEADLINE = "Put your business here."
    const val DESCRIPTION =
        "Advertise to riders on this tablet. Choose a monthly plan and cancel anytime."
    const val QR_PROMPT = "Scan to choose a plan"
    const val OFFER_LINE = ""

    val plans: List<AdSpacePlan> = listOf(
        AdSpacePlan(
            price = "$10",
            period = "/month",
            title = "You provide the ad",
            detail = "Send us the ad to play and we add it to the tablet rotation.",
        ),
        AdSpacePlan(
            price = "$20",
            period = "/month",
            title = "We create the ad",
            detail = "We design the ad for your business, then add it to the rotation.",
        ),
    )

    /** Returns the hosted ad-space page on the configured relay, or the published relay. */
    fun advertiseUrl(relayOrigin: String): String {
        val origin = relayOrigin.trim().trimEnd('/')
        val host = origin.removePrefix("https://")
        val valid = origin.startsWith("https://") && host.contains('.') && !host.contains('/') &&
            host.none { it.isWhitespace() || it.isISOControl() }
        return (if (valid) origin else DEFAULT_RELAY_ORIGIN) + ADVERTISE_PATH
    }

    /** A short address for cards and captions that fits narrow screens. */
    fun displayAddress(url: String): String =
        url.trim().removePrefix("https://").removePrefix("http://").trimEnd('/')
}
