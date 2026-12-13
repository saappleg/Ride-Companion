package com.ridecompanion.app

import android.Manifest
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebStorage
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.lang.ref.WeakReference
import java.net.URI
import java.util.Locale
import java.io.ByteArrayInputStream

/** A fixed-site browser that stays in the Ride Companion task. */
class PassengerYoutubeActivity : ComponentActivity() {
    private lateinit var webView: WebView
    private lateinit var progress: ProgressBar
    private lateinit var status: TextView
    private lateinit var statusRow: LinearLayout
    private lateinit var retryButton: Button
    private var resetReceiver: BroadcastReceiver? = null
    private var siteId: String = ""
    @Volatile private var siteEnabledAtLaunch = false
    private var closing = false
    private var locationDisclosureAccepted = false
    private var locationDisclosureDialog: AlertDialog? = null
    private var locationPermissionRequestInFlight = false
    private val pendingGeolocationRequests = mutableListOf<PendingGeolocationRequest>()
    private val closeCompletionCallbacks = mutableListOf<() -> Unit>()
    private val requestWeatherLocation = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        locationPermissionRequestInFlight = false
        val preciseLegacyPermission = hasLegacyPreciseLocationGrant()
        val isGranted = granted && !preciseLegacyPermission && ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        resolvePendingGeolocationRequests(allowed = isGranted)
        if (!isGranted && !isFinishing && !isDestroyed) {
            val message = if (preciseLegacyPermission) {
                "Weather location is unavailable on this Android version because Ride Companion already has precise location access. You can still browse The Weather Channel."
            } else {
                "Location access is off. You can still browse The Weather Channel."
            }
            showStatus(tr(message))
        }
    }

    private data class PendingGeolocationRequest(
        val origin: String,
        val callback: GeolocationPermissions.Callback,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activeActivity = WeakReference(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        siteId = intent.getStringExtra(EXTRA_SITE_ID).orEmpty()
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val unfinishedReset = prefs.getString(MainActivity.PREF_PENDING_TABLET_RESET_COMMAND_ID, null)
            ?: prefs.getString(MainActivity.PREF_APPLIED_TABLET_RESET_COMMAND_ID, null)
        if (!unfinishedReset.isNullOrBlank()) {
            finish()
            return
        }
        registerResetReceiver()
        buildScreen()

        val site = websiteForId(siteId)
        if (site == null) {
            showStatus(tr("This website isn't available."), retry = false)
            return
        }
        if (!isWebsiteEnabled(site)) {
            showStatus(tr("This website is disabled by the driver."), retry = false)
            return
        }
        siteEnabledAtLaunch = true

        configureBrowser()
        webView.clearCache(true)
        webView.clearHistory()
        clearWebsiteSessionData {
            if (isFinishing || isDestroyed || closing) return@clearWebsiteSessionData
            if (canOpenCurrentWebsite()) webView.loadUrl(site.homeUrl)
            else showStatus(currentWebsiteUnavailableMessage(), retry = false)
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (::webView.isInitialized && webView.canGoBack()) webView.goBack()
                else returnToRideCompanionHome()
            }
        })
    }

    override fun onPause() {
        if (::webView.isInitialized) webView.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (::webView.isInitialized) webView.onResume()
    }

    private fun buildScreen() {
        val siteLabel = siteLabel()
        val night = PassengerDisplaySettings.isNightMode(this)
        val canvas = if (night) 0xFF101412.toInt() else 0xFFF1F2EC.toInt()
        val toolbar = if (night) 0xFF1B211E.toInt() else 0xFFFFFFFF.toInt()
        val textColor = if (night) 0xFFF4F5F0.toInt() else 0xFF17211B.toInt()
        val mutedColor = if (night) 0xFFBBC4BE.toInt() else 0xFF5D675F.toInt()
        val accent = 0xFF176B4D.toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(canvas)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setBackgroundColor(toolbar)
        }
        header.addView(actionButton(tr("Done"), night).apply {
            contentDescription = tr("Return to Ride Companion")
            setOnClickListener { returnToRideCompanionHome() }
        }, LinearLayout.LayoutParams(dp(104), dp(48)))
        header.addView(TextView(this).apply {
            text = siteLabel
            setTextColor(textColor)
            textSize = 18f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), 0, dp(8), 0)
        }, LinearLayout.LayoutParams(0, -1, 1f))
        header.addView(actionButton(tr("Reload"), night).apply {
            contentDescription = reloadLabel()
            setOnClickListener {
                if (!canOpenCurrentWebsite()) {
                    showStatus(currentWebsiteUnavailableMessage(), retry = false)
                } else if (::webView.isInitialized) {
                    webView.reload()
                } else {
                    loadSiteHome()
                }
            }
        }, LinearLayout.LayoutParams(dp(104), dp(48)))
        root.addView(header, LinearLayout.LayoutParams(-1, dp(60)))

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressTintList = android.content.res.ColorStateList.valueOf(accent)
            indeterminateTintList = android.content.res.ColorStateList.valueOf(accent)
        }
        root.addView(progress, LinearLayout.LayoutParams(-1, dp(3)))

        val browserHost = FrameLayout(this)
        webView = WebView(this).apply {
            contentDescription = siteLabel
            setBackgroundColor(canvas)
        }
        browserHost.addView(webView, FrameLayout.LayoutParams(-1, -1))
        root.addView(browserHost, LinearLayout.LayoutParams(-1, 0, 1f))

        statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(5), dp(10), dp(5))
            setBackgroundColor(toolbar)
        }
        status = TextView(this).apply {
            setTextColor(mutedColor)
            textSize = 13f
            maxLines = 2
            text = loadingLabel()
            gravity = Gravity.CENTER_VERTICAL
        }
        statusRow.addView(status, LinearLayout.LayoutParams(0, -2, 1f))
        retryButton = actionButton(tr("Try again"), night).apply {
            visibility = View.GONE
            setOnClickListener { loadSiteHome() }
        }
        statusRow.addView(retryButton, LinearLayout.LayoutParams(dp(88), dp(44)))
        root.addView(statusRow, LinearLayout.LayoutParams(-1, dp(54)))

        setContentView(root)
    }

    @Suppress("SetJavaScriptEnabled")
    private fun configureBrowser() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            mediaPlaybackRequiresUserGesture = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = WebSettings.LOAD_DEFAULT
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) safeBrowsingEnabled = true
            setGeolocationEnabled(siteId == SITE_ID_WEATHER)
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progress.progress = newProgress
                progress.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
            }

            override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message?): Boolean = false

            @Suppress("DEPRECATION")
            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback,
            ) {
                val requestedOrigin = origin.orEmpty()
                if (!PassengerWebsiteUrlPolicy.allowsGeolocation(siteId, requestedOrigin)) {
                    callback.invoke(requestedOrigin, false, false)
                    return
                }
                if (hasLegacyPreciseLocationGrant()) {
                    callback.invoke(requestedOrigin, false, false)
                    showStatus(tr("Weather location is unavailable on this Android version because Ride Companion already has precise location access. You can still browse The Weather Channel."), retry = false)
                    return
                }
                pendingGeolocationRequests += PendingGeolocationRequest(requestedOrigin, callback)
                if (locationDisclosureAccepted) {
                    requestWeatherLocationPermission()
                } else {
                    showWeatherLocationDisclosure()
                }
            }
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest,
            ): WebResourceResponse? {
                if (!request.isForMainFrame) return null
                val methodAllowed = PassengerWebsiteUrlPolicy.permitsTopLevelMethod(request.method)
                val allowed = methodAllowed && canOpenCurrentWebsite() &&
                    PassengerWebsiteUrlPolicy.allows(siteId, request.url.toString())
                if (allowed) return null
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        showStatus(
                            if (methodAllowed) blockedNavigationLabel() else tr("This website form can't open in this browser."),
                            retry = false,
                        )
                    }
                }
                return blockedNavigationResponse(methodAllowed)
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest): Boolean {
                if (!request.isForMainFrame) return false
                if (!PassengerWebsiteUrlPolicy.permitsTopLevelMethod(request.method)) {
                    showStatus(tr("This website form can't open in this browser."), retry = false)
                    return true
                }
                if (!isCurrentWebsiteEnabled()) {
                    showStatus(tr("This website is disabled by the driver."), retry = false)
                    return true
                }
                if (PassengerWebsiteUrlPolicy.allows(siteId, request.url.toString())) return false
                showStatus(blockedNavigationLabel())
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                if (closing) return
                if (!url.isNullOrBlank() && url != "about:blank" &&
                    (!canOpenCurrentWebsite() || !PassengerWebsiteUrlPolicy.allows(siteId, url))
                ) {
                    view?.stopLoading()
                    showStatus(blockedNavigationLabel(), retry = false)
                    return
                }
                showStatus(loadingLabel(), retry = false)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (closing) return
                status.visibility = View.GONE
                retryButton.visibility = View.GONE
                statusRow.visibility = View.GONE
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                if (request?.isForMainFrame == true) showStatus(loadErrorLabel())
            }

            override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, response: WebResourceResponse?) {
                if (request?.isForMainFrame == true && (response?.statusCode ?: 200) >= 400) {
                    if (response?.statusCode == 405 && response.reasonPhrase == "Blocked") {
                        showStatus(tr("This website form can't open in this browser."), retry = false)
                    } else if (response?.statusCode == 403 && response.reasonPhrase == "Blocked") {
                        showStatus(blockedNavigationLabel(), retry = false)
                    } else {
                        showStatus(loadErrorLabel())
                    }
                }
            }

            override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: android.net.http.SslError?) {
                handler?.cancel()
                showStatus(loadErrorLabel())
            }

        }
        webView.setDownloadListener { _, _, _, _, _ -> showStatus(blockedNavigationLabel()) }
    }

    private fun showWeatherLocationDisclosure() {
        if (isFinishing || isDestroyed) {
            resolvePendingGeolocationRequests(allowed = false)
            return
        }
        if (locationDisclosureDialog?.isShowing == true) return
        locationDisclosureDialog = AlertDialog.Builder(this)
            .setTitle(tr("Use approximate location?"))
            .setMessage(tr("The Weather Channel receives your approximate location to show local weather. Ride Companion does not store it."))
            .setPositiveButton(tr("Allow location")) { _, _ ->
                locationDisclosureAccepted = true
                requestWeatherLocationPermission()
            }
            .setNegativeButton(tr("Continue without location")) { _, _ ->
                resolvePendingGeolocationRequests(allowed = false)
            }
            .setOnCancelListener { resolvePendingGeolocationRequests(allowed = false) }
            .setOnDismissListener { locationDisclosureDialog = null }
            .show()
    }

    private fun requestWeatherLocationPermission() {
        if (pendingGeolocationRequests.isEmpty()) return
        if (hasLegacyPreciseLocationGrant()) {
            resolvePendingGeolocationRequests(allowed = false)
            showStatus(tr("Weather location is unavailable on this Android version because Ride Companion already has precise location access. You can still browse The Weather Channel."), retry = false)
            return
        }
        val coarsePermission = Manifest.permission.ACCESS_COARSE_LOCATION
        if (ContextCompat.checkSelfPermission(this, coarsePermission) == PackageManager.PERMISSION_GRANTED) {
            resolvePendingGeolocationRequests(allowed = true)
            return
        }
        if (locationPermissionRequestInFlight) return
        locationPermissionRequestInFlight = true
        requestWeatherLocation.launch(coarsePermission)
    }

    private fun resolvePendingGeolocationRequests(allowed: Boolean) {
        val pending = pendingGeolocationRequests.toList()
        pendingGeolocationRequests.clear()
        pending.forEach { request ->
            val canShare = allowed && canOpenCurrentWebsite() &&
                PassengerWebsiteUrlPolicy.allowsGeolocation(siteId, request.origin)
            request.callback.invoke(request.origin, canShare, false)
        }
    }

    private fun isWebsiteEnabled(site: Website): Boolean =
        getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            .getBoolean(site.preferenceKey, site.enabledByDefault)

    private fun isCurrentWebsiteEnabled(): Boolean =
        websiteForId(siteId)?.let(::isWebsiteEnabled) == true

    private fun canOpenCurrentWebsite(): Boolean =
        siteEnabledAtLaunch && isCurrentWebsiteEnabled()

    private fun hasLegacyPreciseLocationGrant(): Boolean =
        android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.R &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun blockedNavigationResponse(methodAllowed: Boolean): WebResourceResponse = WebResourceResponse(
        "text/plain",
        "UTF-8",
        if (methodAllowed) 403 else 405,
        "Blocked",
        hashMapOf(),
        ByteArrayInputStream(ByteArray(0)),
    )

    private fun clearWebsiteSessionData(onCleared: () -> Unit) {
        clearStoredWebsiteSessionData(onCleared)
    }

    private fun registerResetReceiver() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == BridgeProtocol.ACTION_RETURN_TO_LAUNCHER) closeWebsite(returnToHome = false)
            }
        }
        ContextCompat.registerReceiver(
            this,
            receiver,
            IntentFilter(BridgeProtocol.ACTION_RETURN_TO_LAUNCHER),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        resetReceiver = receiver
    }

    private fun currentWebsiteUnavailableMessage(): String =
        if (websiteForId(siteId) == null) tr("This website isn't available.")
        else tr("This website is disabled by the driver.")

    private fun loadSiteHome() {
        val site = websiteForId(siteId) ?: return
        if (!siteEnabledAtLaunch || !isWebsiteEnabled(site)) {
            showStatus(currentWebsiteUnavailableMessage(), retry = false)
            return
        }
        webView.loadUrl(site.homeUrl)
    }

    private fun siteLabel(): String = when (siteId) {
        SITE_ID_YOUTUBE -> tr("YouTube")
        SITE_ID_WEATHER -> tr("The Weather Channel")
        else -> tr("Website unavailable")
    }

    private fun reloadLabel(): String = when (siteId) {
        SITE_ID_YOUTUBE -> tr("Reload YouTube")
        SITE_ID_WEATHER -> tr("Reload The Weather Channel")
        else -> tr("Reload")
    }

    private fun loadingLabel(): String = when (siteId) {
        SITE_ID_YOUTUBE -> tr("Loading YouTube…")
        SITE_ID_WEATHER -> tr("Loading The Weather Channel…")
        else -> tr("Loading website…")
    }

    private fun blockedNavigationLabel(): String = when (siteId) {
        SITE_ID_YOUTUBE -> tr("Only YouTube pages can open here.")
        SITE_ID_WEATHER -> tr("Only Weather Channel pages can open here.")
        else -> tr("This website isn't available.")
    }

    private fun loadErrorLabel(): String = when (siteId) {
        SITE_ID_YOUTUBE -> tr("YouTube couldn't load. Check the connection, then try again.")
        SITE_ID_WEATHER -> tr("The Weather Channel couldn't load. Check the connection, then try again.")
        else -> tr("This website couldn't load. Check the connection, then try again.")
    }

    private fun showStatus(message: String, retry: Boolean = true) {
        statusRow.visibility = View.VISIBLE
        status.text = message
        status.visibility = View.VISIBLE
        retryButton.visibility = if (retry) View.VISIBLE else View.GONE
    }

    private fun tr(value: String): String = PassengerStrings.translate(this, value)

    private fun actionButton(label: String, night: Boolean): Button = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        setTextColor(if (night) 0xFFF5F7F2.toInt() else 0xFF173D2D.toInt())
        minHeight = dp(44)
        minimumHeight = dp(44)
        minWidth = dp(48)
        background = GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(if (night) 0xFF303B35.toInt() else 0xFFE7EEE8.toInt())
            setStroke(dp(1), if (night) 0xFF526057.toInt() else 0xFFCBD7CD.toInt())
        }
        stateListAnimator = null
        elevation = dp(1).toFloat()
    }

    private fun returnToRideCompanionHome() {
        closeWebsite(returnToHome = true)
    }

    private fun closeWebsite(returnToHome: Boolean) {
        if (closing) return
        if (isFinishing || isDestroyed) return
        closeWebsite(returnToHome, null)
    }

    private fun closeWebsite(returnToHome: Boolean, onCompleted: (() -> Unit)?) {
        if (closing) {
            onCompleted?.let(closeCompletionCallbacks::add)
            return
        }
        if (isFinishing || isDestroyed) {
            onCompleted?.invoke()
            return
        }
        closing = true
        onCompleted?.let(closeCompletionCallbacks::add)
        resolvePendingGeolocationRequests(allowed = false)
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.visibility = View.GONE
            webView.loadUrl("about:blank")
            webView.clearHistory()
            webView.clearCache(true)
        }
        showStatus(tr("Closing website…"), retry = false)
        clearWebsiteSessionData {
            if (isFinishing || isDestroyed) return@clearWebsiteSessionData
            if (returnToHome) {
                startActivity(Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra(EXTRA_RETURN_HOME, true)
                })
            }
            finish()
            val callbacks = closeCompletionCallbacks.toList()
            closeCompletionCallbacks.clear()
            callbacks.forEach { it() }
        }
    }

    override fun onDestroy() {
        if (activeActivity?.get() === this) activeActivity = null
        resetReceiver?.let(::unregisterReceiver)
        resetReceiver = null
        locationDisclosureDialog?.dismiss()
        locationDisclosureDialog = null
        resolvePendingGeolocationRequests(allowed = false)
        if (::webView.isInitialized) {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.clearHistory()
            webView.clearCache(true)
            webView.removeAllViews()
            webView.destroy()
        }
        super.onDestroy()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        @Volatile private var activeActivity: WeakReference<PassengerYoutubeActivity>? = null

        const val EXTRA_RETURN_HOME = "com.ridecompanion.app.extra.RETURN_HOME"
        internal const val SITE_ID_YOUTUBE = "youtube"
        internal const val SITE_ID_WEATHER = "weather"
        internal const val EXTRA_SITE_ID = "com.ridecompanion.app.extra.SITE_ID"
        private const val PREF_PASSENGER_APP_YOUTUBE_ENABLED = "passenger_app_youtube_enabled"
        private const val PREF_PASSENGER_APP_WEATHER_ENABLED = "passenger_app_weather_enabled"

        internal fun clearStoredWebsiteSessionData(onCleared: () -> Unit) {
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                val cookieManager = CookieManager.getInstance()
                cookieManager.removeAllCookies {
                    cookieManager.flush()
                    WebStorage.getInstance().deleteAllData()
                    onCleared()
                }
            }
        }

        internal fun closeForPassengerReset(onCompleted: () -> Unit): Boolean {
            val activity = activeActivity?.get() ?: return false
            activity.runOnUiThread { activity.closeWebsite(returnToHome = false, onCompleted = onCompleted) }
            return true
        }
    }

    private data class Website(
        val homeUrl: String,
        val preferenceKey: String,
        val enabledByDefault: Boolean,
    )

    private fun websiteForId(id: String): Website? = when (id) {
        SITE_ID_YOUTUBE -> Website(
            homeUrl = "https://m.youtube.com/",
            preferenceKey = PREF_PASSENGER_APP_YOUTUBE_ENABLED,
            enabledByDefault = true,
        )
        SITE_ID_WEATHER -> Website(
            homeUrl = "https://weather.com/",
            preferenceKey = PREF_PASSENGER_APP_WEATHER_ENABLED,
            enabledByDefault = false,
        )
        else -> null
    }
}

internal object PassengerWebsiteUrlPolicy {
    private val allowedHostsBySite = mapOf(
        PassengerYoutubeActivity.SITE_ID_YOUTUBE to listOf("youtube.com", "youtu.be", "youtube-nocookie.com"),
        PassengerYoutubeActivity.SITE_ID_WEATHER to listOf("weather.com"),
    )

    fun allows(siteId: String, rawUrl: String): Boolean {
        val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return false
        return isAllowedHttpsUri(siteId, uri)
    }

    fun permitsTopLevelMethod(method: String): Boolean = method.equals("GET", ignoreCase = true)

    fun allowsGeolocation(siteId: String, origin: String): Boolean {
        if (siteId != PassengerYoutubeActivity.SITE_ID_WEATHER) return false
        val uri = runCatching { URI(origin) }.getOrNull() ?: return false
        if (!uri.rawPath.isNullOrEmpty() && uri.rawPath != "/") return false
        if (uri.rawQuery != null || uri.rawFragment != null) return false
        return isAllowedHttpsUri(siteId, uri)
    }

    private fun isAllowedHttpsUri(siteId: String, uri: URI): Boolean {
        val allowedRoots = allowedHostsBySite[siteId] ?: return false
        val host = uri.host?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return false
        val isAllowedHost = allowedRoots.any { root -> host == root || host.endsWith(".$root") }
        return uri.isAbsolute && !uri.isOpaque &&
            uri.scheme.equals("https", ignoreCase = true) &&
            (uri.port == -1 || uri.port == 443) && uri.rawUserInfo == null && isAllowedHost
    }
}
