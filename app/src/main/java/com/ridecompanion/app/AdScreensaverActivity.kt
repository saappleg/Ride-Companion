package com.ridecompanion.app

import android.app.Activity
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.Manifest
import android.net.Uri
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.method.LinkMovementMethod
import android.text.util.Linkify
import android.util.Log
import android.view.Gravity
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.random.Random
import java.util.concurrent.Executors

class AdScreensaverActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val imageDecoder = Executors.newSingleThreadExecutor()
    private lateinit var root: FrameLayout
    private lateinit var image: ImageView
    private lateinit var video: TextureView
    private lateinit var returnControl: TextView
    private var videoSurface: Surface? = null
    private var mediaPlayer: MediaPlayer? = null
    private var pendingVideoUri: Uri? = null
    private var adUris: List<Uri> = emptyList()
    private var currentIndex = 0
    private var imageLoadGeneration = 0
    private var imageReady = false
    private var videoPrepared = false
    private var videoPrepareTimeout: Runnable? = null
    private var lastVideoPosition = 0
    private var lastVideoProgressAt = 0L
    private var activityResumed = false
    private var advanceOnResume = false
    private var displayDimmed = false
    private var presenceMonitor: FrontCameraPresenceMonitor? = null
    private var currentAdUri: Uri? = null
    private var qrCard: View? = null
    private var qrScrim: View? = null
    private var qrRotationHeld = false
    private var errorMessage: View? = null
    private val failedAdUris = mutableSetOf<Uri>()
    private val adDiagnostics = linkedMapOf<Uri, AdDiagnostic>()
    private val dimDisplay = Runnable {
        if (!activityResumed || isFinishing || displayDimmed) return@Runnable
        displayDimmed = true
        applyDisplayBrightness()
    }
    private val refreshDisplayBrightness = object : Runnable {
        override fun run() {
            if (!activityResumed || isFinishing) return
            // A long ad session can cross the driver's night schedule.
            applyDisplayBrightness()
            handler.postDelayed(this, DISPLAY_REFRESH_MS)
        }
    }
    private val bundledBusinessVideoUris by lazy {
        BusinessAdCampaigns.all.map { campaign ->
            Uri.parse("android.resource://$packageName/raw/${campaign.videoResourceName}")
        }.toSet()
    }

    private data class AdDiagnostic(
        val type: String,
        val status: String = STATUS_PENDING,
        val reason: String? = null,
    )
    private val returnToLauncherReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: android.content.Intent?) {
            if (intent?.action == BridgeProtocol.ACTION_RETURN_TO_LAUNCHER) finish()
        }
    }

    private val nextImage = Runnable {
        if (activityResumed && !isFinishing) {
            advanceOnResume = false
            showNext()
        }
    }

    // Poll only while a video is playing. Some vendor decoders stop producing
    // frames without calling either the completion or error callback.
    private val checkVideoProgress = object : Runnable {
        override fun run() {
            val player = mediaPlayer ?: return
            val uri = currentAdUri ?: return
            if (!activityResumed || !videoPrepared || isFinishing) return
            val position = runCatching { player.currentPosition }.getOrNull()
            if (position == null) {
                failAd(uri, "video playback stopped responding")
                return
            }
            val now = SystemClock.elapsedRealtime()
            if (position > lastVideoPosition) {
                lastVideoPosition = position
                lastVideoProgressAt = now
            } else if (now - lastVideoProgressAt >= VIDEO_STALL_TIMEOUT_MS) {
                failAd(uri, "video playback stalled")
                return
            }
            handler.postDelayed(this, VIDEO_PROGRESS_CHECK_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ContextCompat.registerReceiver(
            this,
            returnToLauncherReceiver,
            IntentFilter(BridgeProtocol.ACTION_RETURN_TO_LAUNCHER),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        PassengerDisplaySettings.applyBrightness(window, this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        hideSystemBars()

        adUris = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            .getString("ad_media_uris", "[]")
            .orEmpty()
            .let { raw -> runCatching {
                val array = org.json.JSONArray(raw)
                List(array.length()) { Uri.parse(array.getString(it)) }
            }.getOrDefault(emptyList()) }

        if (adUris.size > 1) {
            val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            val previousStart = prefs.getString("ad_last_start_uri", null)
            val randomStart = Random.nextInt(adUris.size)
            currentIndex = if (adUris[randomStart].toString() == previousStart) {
                (randomStart + 1) % adUris.size
            } else randomStart
            prefs.edit().putString("ad_last_start_uri", adUris[currentIndex].toString()).apply()
        }

        adUris.distinct().forEach { uri ->
            adDiagnostics[uri] = AdDiagnostic(
                type = if (uri in bundledBusinessVideoUris || AdMediaTypes.isVideo(this, uri)) "video" else "image",
            )
        }
        persistPlaybackDiagnostics()

        if (adUris.isEmpty()) {
            finish()
            return
        }

        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        image = ImageView(this).apply {
            // A rider's QR code or contact details may be near the edge.
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.BLACK)
            contentDescription = PassengerStrings.translate(this@AdScreensaverActivity, "Promotional content. Tap to return to ride controls.")
            setOnClickListener { finish() }
        }
        video = TextureView(this).apply {
            setOnClickListener { finish() }
            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(surfaceTexture: android.graphics.SurfaceTexture, width: Int, height: Int) {
                    videoSurface?.release()
                    videoSurface = Surface(surfaceTexture)
                    pendingVideoUri?.let(::startVideoPlayback)
                }

                override fun onSurfaceTextureSizeChanged(surfaceTexture: android.graphics.SurfaceTexture, width: Int, height: Int) {
                    mediaPlayer?.let { fitVideoToView(it.videoWidth, it.videoHeight) }
                }

                override fun onSurfaceTextureDestroyed(surfaceTexture: android.graphics.SurfaceTexture): Boolean {
                    if (::video.isInitialized && video.visibility == View.VISIBLE) pendingVideoUri = currentAdUri
                    releaseMediaPlayer()
                    videoSurface?.release()
                    videoSurface = null
                    return true
                }

                override fun onSurfaceTextureUpdated(surfaceTexture: android.graphics.SurfaceTexture) = Unit
            }
        }
        root.addView(image, FrameLayout.LayoutParams(-1, -1))
        root.addView(video, FrameLayout.LayoutParams(-1, -1))

        returnControl = TextView(this).apply {
            text = "×"
            textSize = 31f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            contentDescription = PassengerStrings.translate(this@AdScreensaverActivity, "Return to ride controls")
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xCC101820.toInt())
                setStroke(dp(1), 0x99FFFFFF.toInt())
            }
            elevation = dp(4).toFloat()
            setOnClickListener { finish() }
        }
        root.addView(returnControl, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.END).apply {
            setMargins(0, dp(14), dp(14), 0)
        })
        setContentView(root)
        showNext()
    }

    private fun showNext() {
        handler.removeCallbacks(nextImage)
        if (adUris.isEmpty()) { finish(); return }
        removeQrCard()
        errorMessage?.let(root::removeView)
        errorMessage = null
        val uri = nextAdUri() ?: run { showAdsUnavailable(); return }
        releaseMediaPlayer()
        pendingVideoUri = null
        currentAdUri = uri
        if (activityResumed) startPresenceDetection()
        if (adDiagnostics[uri]?.type == "video") {
            imageLoadGeneration++
            imageReady = false
            videoPrepared = false
            pendingVideoUri = uri
            image.setImageDrawable(null)
            image.visibility = View.GONE
            video.visibility = View.VISIBLE
            if (activityResumed && videoSurface != null) startVideoPlayback(uri)
        } else {
            imageLoadGeneration++
            val generation = imageLoadGeneration
            imageReady = false
            video.visibility = View.GONE
            image.visibility = View.VISIBLE
            image.scaleType = ImageView.ScaleType.FIT_CENTER
            image.setBackgroundColor(Color.BLACK)
            image.setImageDrawable(null)
            decodeImage(uri, generation)
        }
    }

    private fun decodeImage(uri: Uri, generation: Int) {
        val targetWidth = resources.displayMetrics.widthPixels.coerceAtLeast(1)
        val targetHeight = resources.displayMetrics.heightPixels.coerceAtLeast(1)
        imageDecoder.execute {
            val bitmap = runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

                // Keep enough detail for the display when possible, but cap decoded
                // memory for unusually large rider-selected photos. Use floating
                // point ratios so a dimension smaller than the screen never turns
                // the sample ratio into zero.
                val targetScale = minOf(
                    bounds.outWidth.toDouble() / targetWidth,
                    bounds.outHeight.toDouble() / targetHeight,
                ).coerceAtLeast(1.0)
                var sampleSize = 1
                while (sampleSize <= Int.MAX_VALUE / 2 && sampleSize * 2 <= targetScale) {
                    sampleSize *= 2
                }
                while (sampleSize <= Int.MAX_VALUE / 2 && exceedsDecodeBudget(
                        bounds.outWidth,
                        bounds.outHeight,
                        sampleSize,
                    )
                ) {
                    sampleSize *= 2
                }
                val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            }.getOrNull()

            runOnUiThread {
                if (generation != imageLoadGeneration || isFinishing || isDestroyed) {
                    bitmap?.recycle()
                    return@runOnUiThread
                }
                if (bitmap == null) {
                    failAd(uri, "image could not be opened or decoded")
                    return@runOnUiThread
                }
                image.setImageBitmap(bitmap)
                imageReady = true
                markAdShown(uri)
                if (activityResumed) handler.postDelayed(nextImage, IMAGE_DURATION_MS)
            }
        }
    }

    private fun exceedsDecodeBudget(width: Int, height: Int, sampleSize: Int): Boolean {
        val decodedWidth = (width.toLong() + sampleSize - 1) / sampleSize
        val decodedHeight = (height.toLong() + sampleSize - 1) / sampleSize
        return decodedWidth * decodedHeight > MAX_DECODED_IMAGE_PIXELS ||
            maxOf(decodedWidth, decodedHeight) > MAX_DECODED_IMAGE_EDGE
    }

    private fun advanceOrDefer() {
        if (isFinishing) return
        advanceOnResume = true
        if (activityResumed) handler.post(nextImage)
    }

    private fun startVideoPlayback(uri: Uri) {
        if (!activityResumed || isFinishing) {
            pendingVideoUri = uri
            return
        }
        val surface = videoSurface ?: run {
            pendingVideoUri = uri
            return
        }
        // SurfaceTexture callbacks and onResume can both request a start. Keep
        // the first player and avoid creating two decoders for the same ad.
        if (mediaPlayer != null) return
        releaseMediaPlayer()
        pendingVideoUri = null
        val player = MediaPlayer()
        mediaPlayer = player
        try {
            player.setSurface(surface)
            player.setVolume(0f, 0f)
            player.isLooping = false
            player.setOnPreparedListener { prepared ->
                if (mediaPlayer !== prepared || isFinishing) return@setOnPreparedListener
                cancelVideoPrepareTimeout()
                videoPrepared = true
                fitVideoToView(prepared.videoWidth, prepared.videoHeight)
                if (activityResumed) startPreparedVideo(prepared, uri)
            }
            player.setOnCompletionListener { completed ->
                if (mediaPlayer === completed) {
                    handler.removeCallbacks(checkVideoProgress)
                    videoPrepared = false
                    markAdShown(uri)
                    businessCampaignFor(uri)?.let(::showBusinessQrCard) ?: advanceOrDefer()
                }
            }
            player.setOnErrorListener { failed, what, extra ->
                if (mediaPlayer === failed) {
                    cancelVideoPrepareTimeout()
                    videoPrepared = false
                    failAd(uri, "video decoder error $what/$extra")
                }
                true
            }
            player.setDataSource(this, uri)
            val timeout = Runnable {
                if (mediaPlayer === player && !videoPrepared) {
                    failAd(uri, "video preparation timed out")
                }
            }
            videoPrepareTimeout = timeout
            handler.postDelayed(timeout, VIDEO_PREPARE_TIMEOUT_MS)
            player.prepareAsync()
        } catch (_: Exception) {
            releaseMediaPlayer()
            failAd(uri, "video could not be opened")
        }
    }

    private fun startPreparedVideo(player: MediaPlayer, uri: Uri) {
        if (mediaPlayer !== player || !activityResumed || isFinishing) return
        try {
            if (!player.isPlaying) player.start()
            lastVideoPosition = player.currentPosition
            lastVideoProgressAt = SystemClock.elapsedRealtime()
            handler.removeCallbacks(checkVideoProgress)
            handler.postDelayed(checkVideoProgress, VIDEO_PROGRESS_CHECK_MS)
        } catch (_: Exception) {
            failAd(uri, "Video playback could not start")
        }
    }

    private fun fitVideoToView(videoWidth: Int, videoHeight: Int) {
        if (videoWidth <= 0 || videoHeight <= 0 || video.width <= 0 || video.height <= 0) return
        val viewWidth = video.width.toFloat()
        val viewHeight = video.height.toFloat()
        val fitScale = minOf(viewWidth / videoWidth, viewHeight / videoHeight)
        val transform = Matrix()
        // TextureView already scales the buffer to its own bounds. Transform
        // those view coordinates to preserve the video's aspect ratio.
        transform.setScale(
            videoWidth * fitScale / viewWidth,
            videoHeight * fitScale / viewHeight,
            viewWidth / 2f,
            viewHeight / 2f,
        )
        video.setTransform(transform)
    }

    private fun businessCampaignFor(uri: Uri): BusinessAdCampaign? =
        BusinessAdCampaigns.all.firstOrNull { uri in bundledBusinessVideoUris && uri.lastPathSegment == it.videoResourceName }

    private fun showBusinessQrCard(campaign: BusinessAdCampaign) {
        if (isFinishing) return
        handler.removeCallbacks(nextImage)
        // A face approaching the QR to scan it should not dismiss this card.
        // Touching the close control still returns immediately to the ride.
        presenceMonitor?.stop()
        qrRotationHeld = false
        pendingVideoUri = null
        releaseMediaPlayer()
        video.visibility = View.GONE
        image.scaleType = ImageView.ScaleType.FIT_XY
        image.setImageDrawable(null)
        val shade = intArrayOf(
            Color.rgb(
                (Color.red(campaign.accentColor) * 0.22f).toInt(),
                (Color.green(campaign.accentColor) * 0.22f).toInt(),
                (Color.blue(campaign.accentColor) * 0.22f).toInt(),
            ),
            campaign.accentColor,
        )
        image.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, shade)
        image.visibility = View.VISIBLE
        imageReady = true

        val scrim = View(this).apply {
            setBackgroundColor(0x3A0B1118)
        }
        qrScrim = scrim
        root.addView(scrim, root.childCount - 1, FrameLayout.LayoutParams(-1, -1))
        val card = buildQrCard(campaign)
        val cardOverlay = FrameLayout(this).apply {
            addView(card, FrameLayout.LayoutParams(-1, -1))
        }
        qrCard = cardOverlay
        val landscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val screenWidth = resources.configuration.screenWidthDp
        val cardWidth = minOf(if (landscape) 780 else 620, screenWidth - 32).coerceAtLeast(1)
        val cardHeight = minOf(if (landscape) 390 else 620,
            resources.configuration.screenHeightDp - 72).coerceAtLeast(1)
        root.addView(cardOverlay, FrameLayout.LayoutParams(dp(cardWidth), dp(cardHeight), Gravity.CENTER).apply {
            // Keep the close affordance in a clear corner instead of letting it
            // sit over the top edge of the campaign card on shorter displays.
            topMargin = dp(32)
        })
        returnControl.bringToFront()
        if (activityResumed) handler.postDelayed(nextImage, QR_CARD_DURATION_MS)
    }

    private fun buildQrCard(campaign: BusinessAdCampaign): View = when (campaign.slug) {
        "petcare" -> buildPetCareQrCard(campaign)
        "steadlane" -> buildSteadlaneQrCard(campaign)
        "duevinci" -> buildDueVinciQrCard(campaign)
        "whiskerfield" -> buildWhiskerFieldQrCard(campaign)
        else -> buildPetCareQrCard(campaign)
    }

    /** Pet Care uses a warm printed service-card layout and its real local-care badge. */
    private fun buildPetCareQrCard(campaign: BusinessAdCampaign): View {
        val landscape = isLandscape()
        val card = campaignCard(Color.rgb(255, 250, 239), campaign.accentColor, landscape)
        val intro = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        intro.addView(campaignText("PET CARE BY STEVEN  ·  DOG WALKS · IN-HOME SITTING", 14f, campaign.accentColor, true).apply {
            letterSpacing = .03f
        }, LinearLayout.LayoutParams(0, -2, 1f))
        val copy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        copy.addView(intro)
        copy.addView(campaignText(campaign.headline, 29f, 0xFF342C34.toInt(), true, Typeface.SERIF).apply {
            setPadding(0, dp(14), 0, dp(8))
        }, LinearLayout.LayoutParams(-1, -2))
        copy.addView(campaignText(campaign.description, 17f, 0xFF655C62.toInt()),
            LinearLayout.LayoutParams(-1, -2))
        copy.addView(campaignPill(campaign.offerLine.uppercase(), campaign.accentColor, Color.WHITE),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })
        copy.addView(campaignText(campaign.url.removePrefix("https://").removeSuffix("/"), 15f, 0xFF423942.toInt(), true).apply {
            setPadding(0, dp(10), 0, 0)
        }, LinearLayout.LayoutParams(-1, -2))
        card.addView(campaignCopyContainer(copy), contentParams(landscape, dp(18)))
        card.addView(buildCampaignQrTile(campaign, Color.WHITE, campaign.accentColor, 206, Color.rgb(59, 48, 64)),
            sideTileParams(landscape, dp(242)))
        return card
    }

    /** Steadlane uses its deep green identity and clear ride-request requirements. */
    private fun buildSteadlaneQrCard(campaign: BusinessAdCampaign): View {
        val landscape = isLandscape()
        val card = campaignCard(Color.rgb(248, 250, 248), campaign.accentColor, landscape)
        val copy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        brandRow.addView(campaignText(campaign.brand, 20f, campaign.accentColor, true))
        copy.addView(brandRow)
        copy.addView(campaignText(campaign.headline, 28f, 0xFF172522.toInt(), true).apply {
            setPadding(0, dp(14), 0, dp(8))
        }, LinearLayout.LayoutParams(-1, -2))
        copy.addView(campaignText("Request a ride or ask about recurring weekly service.", 16f, 0xFF445550.toInt()),
            LinearLayout.LayoutParams(-1, -2))
        copy.addView(campaignText(campaign.offerLine, 15f, campaign.accentColor, true).apply {
            setPadding(0, dp(12), 0, 0)
        }, LinearLayout.LayoutParams(-1, -2))
        copy.addView(campaignText(campaign.url.removePrefix("https://").removeSuffix("/"), 15f, campaign.accentColor, true).apply {
            setPadding(0, dp(13), 0, 0)
        }, LinearLayout.LayoutParams(-1, -2))
        card.addView(campaignCopyContainer(copy), contentParams(landscape, dp(18)))
        card.addView(buildCampaignQrTile(campaign, Color.WHITE, campaign.accentColor, 206, campaign.accentColor),
            sideTileParams(landscape, dp(242)))
        return card
    }

    /** DueVinci uses a focused dark planner panel with class, task, and study chips. */
    private fun buildDueVinciQrCard(campaign: BusinessAdCampaign): View {
        val landscape = isLandscape()
        val card = campaignCard(Color.rgb(23, 22, 29), 0xFF8F78FF.toInt(), landscape)
        val copy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        brandRow.addView(campaignText("DueVinci  ·  Student planner", 17f, 0xFFB8A9FF.toInt(), true).apply {
            letterSpacing = .01f
        }, LinearLayout.LayoutParams(0, -2, 1f))
        copy.addView(brandRow)
        copy.addView(campaignText(campaign.headline, 28f, 0xFFF8F6FF.toInt(), true).apply {
            setPadding(0, dp(14), 0, dp(8))
        }, LinearLayout.LayoutParams(-1, -2))
        copy.addView(campaignText(campaign.description, 16f, 0xFFC5C1CE.toInt()),
            LinearLayout.LayoutParams(-1, -2))
        val chips = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(14), 0, 0)
        }
        listOf("CLASS", "TASK", "STUDY").forEachIndexed { index, label ->
            val tint = when (index) { 0 -> 0xFF79D9C1.toInt(); 1 -> 0xFFAB91FF.toInt(); else -> 0xFFF1C16F.toInt() }
            chips.addView(campaignPill(label, 0xFF36333F.toInt(), tint, 12f),
                LinearLayout.LayoutParams(0, -2, 1f).apply { if (index > 0) marginStart = dp(8) })
        }
        copy.addView(chips, LinearLayout.LayoutParams(-1, -2))
        copy.addView(campaignText(campaign.offerLine.uppercase(), 13f, 0xFFB8A9FF.toInt(), true).apply {
            setPadding(0, dp(12), 0, 0)
        }, LinearLayout.LayoutParams(-1, -2))
        card.addView(campaignCopyContainer(copy), contentParams(landscape, dp(18)))
        card.addView(buildCampaignQrTile(campaign, 0xFFF9F8FF.toInt(), 0xFF7056D9.toInt(), 206, 0xFF302B42.toInt()),
            sideTileParams(landscape, dp(242)))
        return card
    }

    /** WhiskerField uses its real cat photo and an editorial three-column composition. */
    private fun buildWhiskerFieldQrCard(campaign: BusinessAdCampaign): View {
        val landscape = isLandscape()
        val card = LinearLayout(this).apply {
            orientation = if (landscape) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF101D19.toInt(), 0xFF19261F.toInt())).apply {
                cornerRadius = dp(26).toFloat()
                setStroke(dp(2), 0xFFE1B976.toInt())
            }
            elevation = dp(12).toFloat()
        }
        val photo = ImageView(this).apply {
            campaign.brandMarkResourceId?.let { setImageResource(it) }
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = if (campaign.brandMarkResourceId == null) null else "Cat relaxing by a window"
            background = GradientDrawable().apply { cornerRadius = dp(18).toFloat() }
            clipToOutline = true
            if (campaign.brandMarkResourceId == null) visibility = View.GONE
        }
        card.addView(photo, if (landscape) LinearLayout.LayoutParams(dp(214), -1)
            else LinearLayout.LayoutParams(-1, dp(120)).apply { bottomMargin = dp(14) })
        val copy = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (landscape) Gravity.CENTER_VERTICAL else Gravity.CENTER_HORIZONTAL
            setPadding(if (landscape) dp(18) else 0, 0, if (landscape) dp(12) else 0, 0)
        }
        copy.addView(campaignText("WHISKERFIELD", 15f, 0xFFE8BB78.toInt(), true))
        copy.addView(campaignText(campaign.headline, 25f, 0xFFFFF8E8.toInt(), false, Typeface.SERIF).apply {
            setPadding(0, dp(11), 0, dp(8))
        }, LinearLayout.LayoutParams(-1, -2))
        copy.addView(campaignText(campaign.description, 15f, 0xFFD4D8C8.toInt()),
            LinearLayout.LayoutParams(-1, -2))
        copy.addView(campaignText(campaign.offerLine, 13f, 0xFFE8BB78.toInt(), true).apply {
            setPadding(0, dp(9), 0, 0)
        }, LinearLayout.LayoutParams(-1, -2))
        copy.addView(campaignText(campaign.url.removePrefix("https://").removeSuffix("/"), 14f, 0xFFE8BB78.toInt(), true).apply {
            setPadding(0, dp(13), 0, 0)
        }, LinearLayout.LayoutParams(-1, -2))
        card.addView(campaignCopyContainer(copy), if (landscape) LinearLayout.LayoutParams(0, -1, 1f)
            else LinearLayout.LayoutParams(-1, 0, 1f).apply { bottomMargin = dp(14) })
        card.addView(buildCampaignQrTile(campaign, 0xFFFFFBF0.toInt(), 0xFF9E482F.toInt(), 190, 0xFF253029.toInt()),
            if (landscape) LinearLayout.LayoutParams(dp(212), -2).apply { marginStart = dp(8) }
            else LinearLayout.LayoutParams(-1, -2))
        return card
    }

    private fun campaignCard(backgroundColor: Int, accentColor: Int, landscape: Boolean) = LinearLayout(this).apply {
        orientation = if (landscape) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(26), dp(24), dp(26), dp(24))
        background = GradientDrawable().apply {
            setColor(backgroundColor)
            cornerRadius = dp(26).toFloat()
            setStroke(dp(2), accentColor)
        }
        elevation = dp(12).toFloat()
    }

    private fun contentParams(landscape: Boolean, gap: Int) =
        if (landscape) LinearLayout.LayoutParams(0, -1, 1f).apply { marginEnd = gap }
        else LinearLayout.LayoutParams(-1, 0, 1f).apply { bottomMargin = gap }

    private fun campaignCopyContainer(copy: View): View =
        ScrollView(this).apply {
            isFillViewport = true
            addView(copy, android.widget.FrameLayout.LayoutParams(-1, -2))
        }

    private fun sideTileParams(landscape: Boolean, width: Int) =
        if (landscape) LinearLayout.LayoutParams(width, -2)
        else LinearLayout.LayoutParams(-1, -2)

    private fun buildCampaignQrTile(
        campaign: BusinessAdCampaign,
        backgroundColor: Int,
        borderColor: Int,
        qrSizeDp: Int,
        textColor: Int,
    ) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(dp(10), dp(10), dp(10), dp(9))
        background = GradientDrawable().apply {
            setColor(backgroundColor)
            cornerRadius = dp(20).toFloat()
            setStroke(dp(2), borderColor)
        }
        val qr = ImageView(this@AdScreensaverActivity).apply {
            setImageResource(campaign.qrResourceId)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "QR code to ${campaign.qrPrompt.lowercase()} at ${campaign.url}"
            isFocusable = true
        }
        val textScale = PassengerDisplaySettings.textScale(this@AdScreensaverActivity)
        val effectiveTextScale = textScale * resources.configuration.fontScale.coerceAtLeast(1f)
        val promptLineHeightDp = (QR_PROMPT_TEXT_SIZE_SP * effectiveTextScale * QR_TEXT_LINE_HEIGHT_MULTIPLIER).toInt() + 1
        val promptHeightDp = promptLineHeightDp * QR_PROMPT_MAX_LINES + QR_PROMPT_VERTICAL_PADDING_DP
        val buttonTextHeightDp = (QR_BUTTON_TEXT_SIZE_SP * effectiveTextScale * QR_TEXT_LINE_HEIGHT_MULTIPLIER * QR_BUTTON_MAX_LINES).toInt() + QR_BUTTON_VERTICAL_PADDING_DP
        val buttonHeightDp = maxOf(QR_BUTTON_HEIGHT_DP, buttonTextHeightDp)
        val tileContentHeightDp = QR_TILE_VERTICAL_PADDING_DP + promptHeightDp + QR_BUTTON_TOP_MARGIN_DP + buttonHeightDp
        val cardHeightDp = (if (isLandscape()) QR_LANDSCAPE_CARD_HEIGHT_DP else QR_PORTRAIT_CARD_HEIGHT_DP)
            .coerceAtMost(resources.configuration.screenHeightDp - QR_CARD_SCREEN_MARGIN_DP)
            .coerceAtLeast(1)
        val campaignContentHeightDp = cardHeightDp - QR_CAMPAIGN_CARD_VERTICAL_PADDING_DP -
            if (campaign.slug == "whiskerfield" && !isLandscape()) WHISKER_PORTRAIT_FIXED_CONTENT_DP else 0
        val availableQrSizeDp = (campaignContentHeightDp - tileContentHeightDp).coerceAtLeast(0)
        val actualQrSize = minOf(qrSizeDp, availableQrSizeDp)
        if (actualQrSize >= MIN_USABLE_QR_SIZE_DP) {
            addView(qr, LinearLayout.LayoutParams(dp(actualQrSize), dp(actualQrSize)))
            addView(TextView(this@AdScreensaverActivity).apply {
                text = campaign.qrPrompt
                textSize = QR_PROMPT_TEXT_SIZE_SP * textScale
                letterSpacing = .02f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(textColor)
                gravity = Gravity.CENTER
                maxLines = QR_PROMPT_MAX_LINES
                setPadding(0, dp(6), 0, dp(2))
            }, LinearLayout.LayoutParams(-1, -2))
            addView(Button(this@AdScreensaverActivity).apply {
                text = PassengerStrings.translate(this@AdScreensaverActivity, "Keep QR on screen")
                contentDescription = text
                textSize = QR_BUTTON_TEXT_SIZE_SP * textScale
                setAllCaps(false)
                setTextColor(textColor)
                maxLines = QR_BUTTON_MAX_LINES
                background = GradientDrawable().apply {
                    setColor(backgroundColor)
                    cornerRadius = dp(12).toFloat()
                    setStroke(dp(1), borderColor)
                }
                setPadding(dp(6), 0, dp(6), 0)
                setOnClickListener {
                    qrRotationHeld = !qrRotationHeld
                    handler.removeCallbacks(nextImage)
                    text = PassengerStrings.translate(this@AdScreensaverActivity,
                        if (qrRotationHeld) "Continue ads" else "Keep QR on screen")
                    contentDescription = text
                    if (!qrRotationHeld && activityResumed) handler.postDelayed(nextImage, QR_CARD_DURATION_MS)
                }
            }, LinearLayout.LayoutParams(-1, dp(buttonHeightDp)).apply { topMargin = dp(QR_BUTTON_TOP_MARGIN_DP) })
        } else {
            addView(TextView(this@AdScreensaverActivity).apply {
                text = "QR code is too small to scan. Visit this address:"
                textSize = QR_FALLBACK_LABEL_TEXT_SIZE_SP * textScale
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(textColor)
                gravity = Gravity.CENTER
                setPadding(0, dp(4), 0, dp(6))
            }, LinearLayout.LayoutParams(-1, -2))
            addView(TextView(this@AdScreensaverActivity).apply {
                setAutoLinkMask(Linkify.WEB_URLS)
                text = campaign.url
                contentDescription = "Campaign website: ${campaign.url}"
                textSize = QR_FALLBACK_URL_TEXT_SIZE_SP * textScale
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(textColor)
                setLinkTextColor(textColor)
                gravity = Gravity.CENTER
                linksClickable = true
                movementMethod = LinkMovementMethod.getInstance()
            }, LinearLayout.LayoutParams(-1, -2))
        }
    }

    private fun campaignText(
        value: String,
        sizeSp: Float,
        color: Int,
        bold: Boolean = false,
        family: Typeface = Typeface.DEFAULT,
    ) = TextView(this).apply {
        text = value
        textSize = sizeSp * PassengerDisplaySettings.textScale(this@AdScreensaverActivity)
        setTextColor(color)
        if (bold || family == Typeface.SERIF) setTypeface(Typeface.create(family, if (bold) Typeface.BOLD else Typeface.NORMAL))
        gravity = if (isLandscape()) Gravity.START else Gravity.CENTER
        includeFontPadding = false
    }

    private fun campaignPill(label: String, backgroundColor: Int, textColor: Int, sizeSp: Float = 12f) =
        TextView(this).apply {
            text = label
            textSize = sizeSp * PassengerDisplaySettings.textScale(this@AdScreensaverActivity)
            gravity = Gravity.CENTER
            maxLines = CAMPAIGN_PILL_MAX_LINES
            minHeight = dp(CAMPAIGN_PILL_MIN_HEIGHT_DP)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(textColor)
            background = GradientDrawable().apply {
                setColor(backgroundColor)
                cornerRadius = dp(16).toFloat()
            }
        }

    private fun isLandscape() =
        resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    private fun removeQrCard() {
        qrCard?.let(root::removeView)
        qrCard = null
        qrScrim?.let(root::removeView)
        qrScrim = null
        qrRotationHeld = false
    }

    private fun releaseMediaPlayer() {
        handler.removeCallbacks(checkVideoProgress)
        cancelVideoPrepareTimeout()
        val oldPlayer = mediaPlayer
        mediaPlayer = null
        videoPrepared = false
        if (oldPlayer != null) {
            runCatching {
                oldPlayer.setOnPreparedListener(null)
                oldPlayer.setOnCompletionListener(null)
                oldPlayer.setOnErrorListener(null)
            }
            runCatching { oldPlayer.reset() }
            runCatching { oldPlayer.release() }
        }
    }

    private fun cancelVideoPrepareTimeout() {
        videoPrepareTimeout?.let(handler::removeCallbacks)
        videoPrepareTimeout = null
    }

    private fun nextAdUri(): Uri? {
        repeat(adUris.size) {
            val candidate = adUris[currentIndex % adUris.size]
            currentIndex++
            if (candidate !in failedAdUris) return candidate
        }
        return null
    }

    private fun markAdShown(uri: Uri) {
        val current = adDiagnostics[uri] ?: return
        if (current.status == STATUS_SHOWN) return
        adDiagnostics[uri] = current.copy(status = STATUS_SHOWN, reason = null)
        persistPlaybackDiagnostics()
    }

    private fun failAd(uri: Uri, reason: String) {
        failedAdUris += uri
        val current = adDiagnostics[uri]
        if (current != null) adDiagnostics[uri] = current.copy(status = STATUS_FAILED, reason = reason)
        Log.w(TAG, "Ad ${adSlot(uri)} failed: $reason")
        persistPlaybackDiagnostics()
        handler.removeCallbacks(nextImage)
        pendingVideoUri = null
        releaseMediaPlayer()
        if (failedAdUris.size >= adUris.distinct().size) showAdsUnavailable() else advanceOrDefer()
    }

    private fun persistPlaybackDiagnostics() {
        val items = org.json.JSONArray()
        adDiagnostics.values.forEachIndexed { index, diagnostic ->
            val item = org.json.JSONObject()
                .put("slot", index + 1)
                .put("type", diagnostic.type)
                .put("status", diagnostic.status)
            diagnostic.reason?.let { item.put("reason", it) }
            items.put(item)
        }
        val shown = adDiagnostics.values.count { it.status == STATUS_SHOWN }
        val failed = adDiagnostics.values.count { it.status == STATUS_FAILED }
        val total = adDiagnostics.size
        val summary = when {
            total == 0 -> "No ads are configured."
            failed == total -> "All $total ad files failed. Replace the failed media, then preview the rotation."
            failed > 0 -> "$shown of $total ad files played; $failed need attention."
            shown > 0 -> "$shown of $total ad files played successfully."
            else -> "Ad rotation ready; no files have been played yet."
        }
        val payload = org.json.JSONObject()
            .put("version", 1)
            .put("updatedAtMillis", System.currentTimeMillis())
            .put("total", total)
            .put("shown", shown)
            .put("failed", failed)
            .put("summary", summary)
            .put("items", items)
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            .edit()
            .putString(PREF_AD_PLAYBACK_DIAGNOSTICS, payload.toString())
            .apply()
    }

    private fun adSlot(uri: Uri) = adDiagnostics.keys.indexOf(uri).takeIf { it >= 0 }?.plus(1) ?: 0

    private fun showAdsUnavailable() {
        if (!::root.isInitialized || isFinishing) return
        handler.removeCallbacks(nextImage)
        removeQrCard()
        releaseMediaPlayer()
        video.visibility = View.GONE
        image.setImageDrawable(null)
        image.visibility = View.GONE
        val message = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(20), dp(28), dp(20))
            addView(TextView(this@AdScreensaverActivity).apply {
                text = PassengerStrings.translate(
                    this@AdScreensaverActivity,
                    "Screensaver ad media failed to load. Ask the driver to check the ad files.",
                )
                textSize = 18f * PassengerDisplaySettings.textScale(this@AdScreensaverActivity)
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
            }, LinearLayout.LayoutParams(-1, -2))
            addView(Button(this@AdScreensaverActivity).apply {
                text = PassengerStrings.translate(this@AdScreensaverActivity, "Return to ride controls")
                setAllCaps(false)
                textSize = 15f * PassengerDisplaySettings.textScale(this@AdScreensaverActivity)
                RideButtonStyle.apply(
                    this@AdScreensaverActivity,
                    this,
                    RideButtonStyle.Variant.PRIMARY,
                    radiusDp = 16,
                )
                setOnClickListener { finish() }
            }, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(18) })
        }
        errorMessage = message
        root.addView(message, FrameLayout.LayoutParams(-1, -1))
    }

    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun applyDisplayBrightness() {
        PassengerDisplaySettings.applyBrightness(window, this)
        if (!displayDimmed) return
        window.attributes = window.attributes.apply {
            screenBrightness = minOf(
                screenBrightness.takeIf { it >= 0f } ?: 1f,
                PassengerDisplaySettings.screensaverDimBrightness(this@AdScreensaverActivity),
            )
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        if (!::video.isInitialized || isFinishing) return
        activityResumed = true
        handler.removeCallbacks(refreshDisplayBrightness)
        refreshDisplayBrightness.run()
        if (qrCard == null) startPresenceDetection()
        if (!displayDimmed) handler.postDelayed(dimDisplay, DIM_AFTER_MS)
        if (advanceOnResume) {
            advanceOnResume = false
            showNext()
        } else if (video.visibility == View.VISIBLE) {
            if (videoPrepared) mediaPlayer?.let { player -> startPreparedVideo(player, currentAdUri ?: return@let) }
            else pendingVideoUri?.let(::startVideoPlayback)
        } else if (imageReady && !qrRotationHeld) {
            handler.removeCallbacks(nextImage)
            handler.postDelayed(nextImage, if (qrCard != null) QR_CARD_DURATION_MS else IMAGE_DURATION_MS)
        }
    }

    private fun startPresenceDetection() {
        if (!activityResumed || isFinishing) return
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        if (prefs.getBoolean("presence_detection_enabled", false) &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        ) {
            val monitor = presenceMonitor ?: FrontCameraPresenceMonitor(this) {
                runOnUiThread {
                    if (activityResumed && qrCard == null && !isFinishing && !isDestroyed) finish()
                }
            }.also { presenceMonitor = it }
            monitor.start()
        }
    }

    override fun onPause() {
        activityResumed = false
        presenceMonitor?.stop()
        handler.removeCallbacks(nextImage)
        handler.removeCallbacks(dimDisplay)
        handler.removeCallbacks(refreshDisplayBrightness)
        if (::video.isInitialized && video.visibility == View.VISIBLE) pendingVideoUri = currentAdUri
        releaseMediaPlayer()
        super.onPause()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(returnToLauncherReceiver) }
        handler.removeCallbacksAndMessages(null)
        imageLoadGeneration++
        imageDecoder.shutdownNow()
        if (::image.isInitialized) image.setImageDrawable(null)
        releaseMediaPlayer()
        videoSurface?.release()
        videoSurface = null
        presenceMonitor?.release()
        presenceMonitor = null
        super.onDestroy()
    }

    companion object {
        const val PREF_AD_PLAYBACK_DIAGNOSTICS = "ad_playback_diagnostics"
        private const val STATUS_PENDING = "pending"
        private const val STATUS_SHOWN = "shown"
        private const val STATUS_FAILED = "failed"
        private const val IMAGE_DURATION_MS = 15_000L
        private const val QR_CARD_DURATION_MS = 15_000L
        private const val DIM_AFTER_MS = 180_000L
        private const val DISPLAY_REFRESH_MS = 60_000L
        private const val VIDEO_PREPARE_TIMEOUT_MS = 30_000L
        private const val VIDEO_PROGRESS_CHECK_MS = 5_000L
        private const val VIDEO_STALL_TIMEOUT_MS = 20_000L
        private const val QR_PROMPT_TEXT_SIZE_SP = 12.5f
        private const val QR_BUTTON_TEXT_SIZE_SP = 12f
        private const val QR_FALLBACK_LABEL_TEXT_SIZE_SP = 13f
        private const val QR_FALLBACK_URL_TEXT_SIZE_SP = 14f
        private const val MIN_USABLE_QR_SIZE_DP = 120
        private const val QR_TEXT_LINE_HEIGHT_MULTIPLIER = 1.3f
        private const val QR_PROMPT_MAX_LINES = 3
        private const val QR_BUTTON_MAX_LINES = 3
        private const val QR_BUTTON_HEIGHT_DP = 48
        private const val QR_BUTTON_TOP_MARGIN_DP = 6
        private const val QR_BUTTON_VERTICAL_PADDING_DP = 8
        private const val QR_PROMPT_VERTICAL_PADDING_DP = 8
        private const val QR_TILE_VERTICAL_PADDING_DP = 19
        private const val QR_LANDSCAPE_CARD_HEIGHT_DP = 390
        private const val QR_PORTRAIT_CARD_HEIGHT_DP = 620
        private const val QR_CARD_SCREEN_MARGIN_DP = 72
        private const val QR_CAMPAIGN_CARD_VERTICAL_PADDING_DP = 48
        private const val WHISKER_PORTRAIT_FIXED_CONTENT_DP = 134
        private const val CAMPAIGN_PILL_MAX_LINES = 2
        private const val CAMPAIGN_PILL_MIN_HEIGHT_DP = 34
        private const val TAG = "RideCompanionAds"
        private const val MAX_DECODED_IMAGE_PIXELS = 4_000_000L
        private const val MAX_DECODED_IMAGE_EDGE = 4_096L
    }
}
