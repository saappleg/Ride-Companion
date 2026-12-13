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
    val brandMarkResourceId: Int,
    val qrResourceId: Int,
    val qrPrompt: String,
    val offerLine: String,
)

internal object BusinessAdCampaigns {
    val all = listOf(
        BusinessAdCampaign(
            slug = "petcare",
            videoResourceName = "business_ad_petcare",
            brand = "Pet Care by Steven",
            headline = "Dog walks & in-home sitting",
            description = "Tell Steven about your pet and their daily routine.",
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
            headline = "See your assigned driver before pickup.",
            description = "Browse profiles and request who you'd like to ride with. Requests depend on availability; after assignment, see their photo, name, and vehicle.",
            url = "https://steadlane.now",
            accentColor = Color.rgb(18, 61, 56),
            brandMarkResourceId = R.drawable.steadlane_campaign_mark,
            qrResourceId = R.drawable.business_ad_steadlane_qr,
            qrPrompt = "Browse driver profiles",
            offerLine = "Know the face behind the wheel.",
        ),
        BusinessAdCampaign(
            slug = "duevinci",
            videoResourceName = "business_ad_duevinci",
            brand = "DueVinci",
            headline = "See what’s due next.",
            description = "Put assignments, classes, and study time in one planner.",
            url = "https://duevinci.tech/",
            accentColor = Color.rgb(67, 56, 202),
            brandMarkResourceId = R.drawable.duevinci_campaign_mark,
            qrResourceId = R.drawable.business_ad_duevinci_qr,
            qrPrompt = "Scan to explore the planner",
            offerLine = "Coursework and study plans",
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
