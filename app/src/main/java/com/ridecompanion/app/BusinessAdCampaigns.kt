package com.ridecompanion.app

import android.graphics.Color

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
            headline = "Care that feels like home.",
            description = "Dog walks, in-home sitting, and photo updates.",
            url = "https://petcarebysteven.me/",
            accentColor = Color.rgb(111, 77, 167),
            brandMarkResourceId = R.drawable.petcare_campaign_badge,
            qrResourceId = R.drawable.business_ad_petcare_qr,
            qrPrompt = "SCAN TO PLAN A MEET & GREET",
            offerLine = "Free first-visit Meet & Greet",
        ),
        BusinessAdCampaign(
            slug = "hytch",
            videoResourceName = "business_ad_hytch",
            brand = "HytchUp with Steven",
            headline = "A local ride, made personal.",
            description = "See rider information and book a ride with Steven.",
            url = "https://steven.hytchup.com/",
            accentColor = Color.rgb(25, 116, 101),
            brandMarkResourceId = R.drawable.hytch_campaign_mark,
            qrResourceId = R.drawable.business_ad_hytch_qr,
            qrPrompt = "SCAN FOR RIDER INFO",
            offerLine = "Rider info · Pickup details · Ride planning",
        ),
        BusinessAdCampaign(
            slug = "duevinci",
            videoResourceName = "business_ad_duevinci",
            brand = "DueVinci",
            headline = "Make room for what’s due.",
            description = "Plan classes, tasks, and study time in one calm place.",
            url = "https://duevinci.tech/",
            accentColor = Color.rgb(103, 71, 192),
            brandMarkResourceId = R.drawable.duevinci_campaign_mark,
            qrResourceId = R.drawable.business_ad_duevinci_qr,
            qrPrompt = "SCAN TO EXPLORE DUEVINCI",
            offerLine = "Classes · Tasks · Study plans",
        ),
        BusinessAdCampaign(
            slug = "whiskerfield",
            videoResourceName = "business_ad_whiskerfield",
            brand = "WhiskerField",
            headline = "For the life you share with a cat",
            description = "A cat community for care notes, stories, and product finds.",
            url = "https://whiskerfield.social/",
            accentColor = Color.rgb(181, 78, 53),
            brandMarkResourceId = R.drawable.whiskerfield_campaign_photo,
            qrResourceId = R.drawable.business_ad_whiskerfield_qr,
            qrPrompt = "SCAN TO VISIT WHISKERFIELD",
            offerLine = "Community · Stories · Care notes",
        ),
    )
}
