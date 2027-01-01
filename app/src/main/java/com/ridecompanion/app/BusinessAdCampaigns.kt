package com.ridecompanion.app

import android.graphics.Color
import android.net.Uri

internal data class BusinessAdCampaign(
    val slug: String,
    val videoResourceName: String,
    val brand: String,
    val headline: String,
    val description: String,
    val url: String,
    val accentColor: Int,
    val brandMarkResourceId: Int?,
    val qrResourceId: Int?,
    val qrPrompt: String,
    val offerLine: String,
    val plans: List<AdSpacePlan> = emptyList(),
)

internal object BusinessAdCampaigns {
    val all = listOf(
        BusinessAdCampaign(
            slug = "petcare",
            videoResourceName = "business_ad_petcare",
            brand = "Pet Care by Steven",
            headline = "Care for the routine they know.",
            description = "Dog walking and in-home sitting, shaped around your pet's routine.",
            url = "https://petcarebysteven.me/",
            accentColor = Color.rgb(79, 70, 229),
            brandMarkResourceId = R.drawable.petcare_campaign_badge,
            qrResourceId = R.drawable.business_ad_petcare_qr,
            qrPrompt = "Scan to request a care plan",
            offerLine = "Free 30-minute Meet & Greet for new clients",
        ),
        BusinessAdCampaign(
            slug = "steadlane",
            videoResourceName = "business_ad_steadlane",
            brand = "Steadlane",
            headline = "Enjoyed this ride?",
            description = "Book your next ride directly with Steven. Uber and Lyft are still available when you need them.",
            url = "https://steadlane.now",
            accentColor = Color.rgb(18, 61, 56),
            brandMarkResourceId = R.drawable.steadlane_campaign_mark,
            qrResourceId = R.drawable.business_ad_steadlane_qr,
            qrPrompt = "Scan to book with Steven",
            offerLine = "The driver you already know, for your next trip.",
        ),
        BusinessAdCampaign(
            slug = "duevinci",
            videoResourceName = "business_ad_duevinci",
            brand = "DueVinci",
            headline = "Keeps the next step clear.",
            description = "Organize classes, build a study plan, and track grades in one planner.",
            url = "https://duevinci.tech/",
            accentColor = Color.rgb(67, 56, 202),
            brandMarkResourceId = R.drawable.duevinci_campaign_mark,
            qrResourceId = R.drawable.business_ad_duevinci_qr,
            qrPrompt = "Scan to explore the planner",
            offerLine = "Classes · Study plan · Grades · Offline",
        ),
        BusinessAdCampaign(
            slug = "adspace",
            videoResourceName = "business_ad_adspace",
            brand = AdSpaceOffer.BRAND,
            headline = AdSpaceOffer.HEADLINE,
            description = AdSpaceOffer.DESCRIPTION,
            url = AdSpaceOffer.advertiseUrl(BuildConfig.MUSIC_REMOTE_RELAY_URL),
            accentColor = Color.rgb(45, 89, 69),
            brandMarkResourceId = null,
            qrResourceId = null,
            qrPrompt = AdSpaceOffer.QR_PROMPT,
            offerLine = AdSpaceOffer.OFFER_LINE,
            plans = AdSpaceOffer.plans,
        ),
    )

    fun isRetiredUri(uri: Uri, packageName: String): Boolean =
        uri.scheme == "android.resource" && uri.authority == packageName &&
            uri.pathSegments in retiredResourcePaths

    private val retiredResourcePaths = setOf(
        listOf("raw", "business_ad_whiskerfield"),
        listOf("drawable", "business_ad_whiskerfield"),
        // Older installs stored numeric IDs. Match the historical values even when
        // the current APK assigns those IDs to different resources.
        listOf("2130968579"),
        listOf(0x7f050006.toString()),
        listOf(0x7f090003.toString()),
    )
}
