package com.ridecompanion.app

import android.Manifest
import android.app.Activity
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** Starts a quick update check on launch and a periodic background check. */
class ReleaseUpdateApplication : Application() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var foregroundActivity: Activity? = null

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit

            override fun onActivityResumed(activity: Activity) {
                foregroundActivity = activity
                if (activity is MainActivity) ReleaseUpdater.maybeCheckOnResume(this@ReleaseUpdateApplication)
                showPendingUpdateIfNeeded()
            }

            override fun onActivityPaused(activity: Activity) {
                if (foregroundActivity === activity) foregroundActivity = null
            }

            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) {
                if (foregroundActivity === activity) foregroundActivity = null
            }
        })
        ReleaseUpdater.ensureNotificationChannel(this)
        ReleaseUpdater.clearAlreadyInstalledUpdate(this)
        ReleaseUpdater.schedule(this)
    }

    internal fun showPendingUpdateIfNeeded() {
        showPendingInstallIfNeeded(manual = false)
    }

    /** Called when a check finishes. Opens the install screen when an update is ready. */
    internal fun onUpdateReady(manual: Boolean) {
        mainHandler.post { showPendingInstallIfNeeded(manual) }
    }

    /** Rechecks a deferred automatic update after the tablet resets between rides. */
    internal fun onRideEnded() {
        mainHandler.post { showPendingInstallIfNeeded(manual = false) }
    }

    private fun showPendingInstallIfNeeded(manual: Boolean) {
        val activity = foregroundActivity as? MainActivity ?: return
        if (activity.isFinishing || activity.isDestroyed) return
        // Keep the ready notification, but do not cover the ride screen or restart
        // the app mid-trip. Manual install requests still open immediately.
        if (!manual && RideSessionGuard.isRideActive(this)) return
        val pending = ReleaseUpdater.pendingApk(this, null) ?: return
        if (!ReleaseUpdater.claimInstallPrompt(this, pending.second, manual)) return
        val updateIntent = UpdateInstallActivity.intent(this, pending.first, pending.second, autoInstall = true)
        runCatching { activity.startActivity(updateIntent) }
            .onFailure { Log.w("RideCompanionUpdater", "Could not open the update install screen", it) }
    }

    internal fun hasForegroundActivity(): Boolean {
        val activity = foregroundActivity ?: return false
        return !activity.isFinishing && !activity.isDestroyed
    }
}

internal object ReleaseUpdater {
    const val ACTION_INSTALL_UPDATE = "com.ridecompanion.app.action.INSTALL_UPDATE"
    const val ACTION_INSTALL_STATUS = "com.ridecompanion.app.action.INSTALL_STATUS"
    const val ACTION_UPDATE_STATUS = "com.ridecompanion.app.action.UPDATE_STATUS"
    const val EXTRA_APK_PATH = "release_apk_path"
    const val EXTRA_VERSION_NAME = "release_version_name"
    const val EXTRA_AUTO_INSTALL = "release_auto_install"

    private const val RELEASE_API = "https://api.github.com/repos/saappleg/Ride-Companion/releases/latest"
    private const val RELEASE_ASSET_PREFIX = "app-release-"
    private const val RELEASE_ASSET_SUFFIX = ".apk"
    private const val NOTIFICATION_CHANNEL_ID = "ride-companion-app-updates"
    private const val NOTIFICATION_ID = 80550
    private const val INSTALL_CONFIRMATION_NOTIFICATION_ID = 80551
    private const val UNIQUE_PERIODIC_WORK = "ride-companion-release-check-daily"
    private const val UNIQUE_LAUNCH_WORK = "ride-companion-release-check-on-launch"
    private const val PREFERENCES = "ride_companion_release_updates"
    private const val KEY_APK_PATH = "pending_apk_path"
    private const val KEY_VERSION_NAME = "pending_version_name"
    private const val KEY_STATUS_STATE = "update_status_state"
    private const val KEY_STATUS_VERSION = "update_status_version"
    private const val KEY_LAST_CHECK_ATTEMPT_MS = "last_check_attempt_ms"
    private const val KEY_AUTO_INSTALL_PROMPTED_VERSION = "auto_install_prompted_version"
    private const val KEY_INSTALL_REQUESTED = "install_requested"
    private const val RESUME_CHECK_INTERVAL_MS = 60L * 60L * 1000L
    private const val PERIODIC_CHECK_HOURS = 6L
    private const val TAG = "RideCompanionUpdater"
    private const val MAX_APK_BYTES = 250L * 1024L * 1024L
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000
    private val SUPPORTED_SIGNER_DIGESTS = setOf(
        "0bc826aa0617155349786f1b0669f8f1e9aaa0613456d21295a0cdfa469e9cde",
        "5389603d33d0972a46fd9a89bead147668147d509268a79416693216f9e5593a",
    )
    internal data class Version(val major: Int, val minor: Int, val patch: Int, val preRelease: String = "") : Comparable<Version> {
        override fun compareTo(other: Version): Int {
            if (major != other.major) return major.compareTo(other.major)
            if (minor != other.minor) return minor.compareTo(other.minor)
            if (patch != other.patch) return patch.compareTo(other.patch)
            if (preRelease == other.preRelease) return 0
            // A release without a suffix is newer than any beta of the same version.
            if (preRelease.isEmpty()) return 1
            if (other.preRelease.isEmpty()) return -1
            val left = preRelease.split('.')
            val right = other.preRelease.split('.')
            for (index in 0 until minOf(left.size, right.size)) {
                val a = left[index]
                val b = right[index]
                if (a == b) continue
                val aNumber = a.toIntOrNull()
                val bNumber = b.toIntOrNull()
                val order = if (aNumber != null && bNumber != null) aNumber.compareTo(bNumber) else a.compareTo(b)
                if (order != 0) return order
            }
            return left.size.compareTo(right.size)
        }

        fun asName(): String = if (preRelease.isEmpty()) "$major.$minor.$patch" else "$major.$minor.$patch-$preRelease"

        companion object {
            private val versionPattern = Regex("^v?(\\d+)\\.(\\d+)\\.(\\d+)(?:-([A-Za-z0-9]+(?:\\.[A-Za-z0-9]+)*))?$")

            fun parse(value: String): Version? {
                val match = versionPattern.matchEntire(value.trim()) ?: return null
                val major = match.groupValues[1].toIntOrNull() ?: return null
                val minor = match.groupValues[2].toIntOrNull() ?: return null
                val patch = match.groupValues[3].toIntOrNull() ?: return null
                return Version(major, minor, patch, match.groupValues[4])
            }
        }
    }

    internal enum class UpdateState { IDLE, CHECKING, DOWNLOADING, READY, UP_TO_DATE, FAILED }

    internal data class UpdateStatus(val state: UpdateState, val versionName: String)

    fun schedule(context: Context) {
        val manager = WorkManager.getInstance(context)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val periodic = PeriodicWorkRequest.Builder(
            ReleaseUpdateWorker::class.java,
            PERIODIC_CHECK_HOURS,
            TimeUnit.HOURS,
        ).setConstraints(constraints).build()
        manager.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            periodic,
        )

        val launchCheck = OneTimeWorkRequest.Builder(ReleaseUpdateWorker::class.java)
            .setConstraints(constraints)
            .build()
        manager.enqueueUniqueWork(UNIQUE_LAUNCH_WORK, ExistingWorkPolicy.KEEP, launchCheck)
    }

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "App updates",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Lets you know when a Ride Companion update is ready to install."
                setSound(null, null)
                enableVibration(false)
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    @Synchronized
    fun checkForUpdate(context: Context): androidx.work.ListenableWorker.Result {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        preferences.edit().putLong(KEY_LAST_CHECK_ATTEMPT_MS, System.currentTimeMillis()).apply()
        val existingPending = pendingApk(context, null)
        if (existingPending == null) {
            setStatus(context, UpdateState.CHECKING, "")
        } else {
            setStatus(context, UpdateState.READY, existingPending.second)
        }
        cleanupPartialDownloads(context)
        val currentVersion = Version.parse(BuildConfig.VERSION_NAME) ?: return androidx.work.ListenableWorker.Result.success()
        val latestRelease = fetchLatestRelease()
        if (latestRelease == null) {
            markCheckFailed(context)
            return androidx.work.ListenableWorker.Result.retry()
        }
        val releaseVersion = Version.parse(latestRelease.optString("tag_name"))
        if (releaseVersion == null || releaseVersion <= currentVersion || latestRelease.optBoolean("draft") || latestRelease.optBoolean("prerelease")) {
            val pendingVersion = Version.parse(preferences.getString(KEY_VERSION_NAME, "").orEmpty())
            if (pendingVersion != null && pendingVersion > currentVersion) {
                val pending = pendingApk(context, null)
                if (pending != null) {
                    val manualRequested = preferences.getBoolean(KEY_INSTALL_REQUESTED, false)
                    setStatus(context, UpdateState.READY, pending.second)
                    postUpdateNotification(context, pending.first, pending.second)
                    (context.applicationContext as? ReleaseUpdateApplication)?.onUpdateReady(manualRequested)
                    return androidx.work.ListenableWorker.Result.success()
                }
            }
            clearPendingApk(context)
            clearInstallRequest(context)
            setStatus(context, UpdateState.UP_TO_DATE, currentVersion.asName())
            return androidx.work.ListenableWorker.Result.success()
        }

        val signerDigest = installedSignerDigest(context)
            ?.takeIf { it in SUPPORTED_SIGNER_DIGESTS }
            ?: return failCheck(context)
        val assetName = "$RELEASE_ASSET_PREFIX$signerDigest$RELEASE_ASSET_SUFFIX"
        val asset = latestRelease.optJSONArray("assets")
            ?.let { assets -> (0 until assets.length()).mapNotNull { assets.optJSONObject(it) } }
            ?.firstOrNull { it.optString("name") == assetName }
            ?: return failCheck(context)
        val downloadUrl = asset.optString("browser_download_url")
        val assetSize = asset.optLong("size", -1L)
        val expectedDigest = asset.optString("digest").takeIf(String::isNotBlank)
        if (!isReleaseAssetUrl(downloadUrl, assetName) || assetSize <= 0 || assetSize > MAX_APK_BYTES) {
            return failCheck(context)
        }

        val cachedFile = cachedUpdateFile(context, preferences, releaseVersion)
        if (cachedFile == null) {
            setStatus(context, UpdateState.DOWNLOADING, releaseVersion.asName())
            val downloaded = try {
                downloadApk(context, downloadUrl, releaseVersion, signerDigest, assetSize, expectedDigest)
            } catch (_: IOException) {
                markCheckFailed(context)
                return androidx.work.ListenableWorker.Result.retry()
            } catch (_: SecurityException) {
                markCheckFailed(context)
                return androidx.work.ListenableWorker.Result.retry()
            }
            if (downloaded == null || !isValidApk(context, downloaded, releaseVersion)) {
                downloaded?.delete()
                return failCheck(context)
            }
            clearPendingApk(context)
            preferences.edit()
                .putString(KEY_APK_PATH, downloaded.absolutePath)
                .putString(KEY_VERSION_NAME, releaseVersion.asName())
                .apply()
        }

        val apk = cachedFile ?: File(preferences.getString(KEY_APK_PATH, "").orEmpty())
        if (!apk.isFile || !isValidApk(context, apk, releaseVersion)) {
            apk.delete()
            clearPendingApk(context)
            return failCheck(context)
        }
        val manualRequested = preferences.getBoolean(KEY_INSTALL_REQUESTED, false)
        setStatus(context, UpdateState.READY, releaseVersion.asName())
        postUpdateNotification(context, apk, releaseVersion.asName())
        (context.applicationContext as? ReleaseUpdateApplication)?.onUpdateReady(manualRequested)
        return androidx.work.ListenableWorker.Result.success()
    }

    private fun fetchLatestRelease(): JSONObject? {
        val connection = (URL(RELEASE_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "Ride-Companion-Android")
            instanceFollowRedirects = false
        }
        return try {
            val status = connection.responseCode
            if (status == HttpURLConnection.HTTP_NOT_FOUND) return JSONObject()
            if (status != HttpURLConnection.HTTP_OK) return null
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
        } catch (_: IOException) {
            null
        } catch (_: org.json.JSONException) {
            JSONObject()
        } finally {
            connection.disconnect()
        }
    }

    private fun cleanupPartialDownloads(context: Context) {
        File(context.cacheDir, "updates").listFiles()
            ?.filter { it.isFile && it.name.endsWith(".part") }
            ?.forEach { partial ->
                if (!partial.delete()) Log.w(TAG, "Could not remove interrupted update download ${partial.name}")
            }
    }

    private fun isReleaseAssetUrl(value: String, expectedAssetName: String): Boolean {
        val uri = runCatching { Uri.parse(value) }.getOrNull() ?: return false
        return uri.scheme == "https" &&
            uri.host == "github.com" &&
            uri.encodedPath?.startsWith("/saappleg/Ride-Companion/releases/download/") == true &&
            uri.lastPathSegment == expectedAssetName
    }

    @Throws(IOException::class)
    private fun downloadApk(
        context: Context,
        downloadUrl: String,
        version: Version,
        signerDigest: String,
        declaredSize: Long,
        expectedDigest: String?,
    ): File? {
        val updatesDirectory = File(context.cacheDir, "updates")
        if (!updatesDirectory.exists() && !updatesDirectory.mkdirs()) return null
        val target = File(updatesDirectory, "ride-companion-${version.asName()}-$signerDigest.apk")
        val temporary = File(updatesDirectory, "ride-companion-${version.asName()}-$signerDigest.apk.part")
        temporary.delete()

        val connection = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/octet-stream")
            setRequestProperty("User-Agent", "Ride-Companion-Android")
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val contentLength = connection.contentLengthLong
            if (contentLength > MAX_APK_BYTES || (contentLength > 0 && contentLength != declaredSize)) return null

            val digest = MessageDigest.getInstance("SHA-256")
            var downloadedBytes = 0L
            connection.inputStream.buffered().use { input ->
                FileOutputStream(temporary).buffered().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        downloadedBytes += count
                        if (downloadedBytes > MAX_APK_BYTES) return null
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                }
            }
            if (downloadedBytes == 0L || downloadedBytes != declaredSize) return null

            val expectedSha256 = expectedDigest
                ?.takeIf { it.startsWith("sha256:", ignoreCase = true) }
                ?.substringAfter(':')
            if (expectedSha256 != null && digest.digest().toHex() != expectedSha256.lowercase()) return null
            if (target.exists() && !target.delete()) return null
            if (!temporary.renameTo(target)) return null
            return target
        } finally {
            connection.disconnect()
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun ByteArray.toHex(): String = joinToString(separator = "") { byte ->
        (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
    }

    private fun cachedUpdateFile(context: Context, preferences: android.content.SharedPreferences, version: Version): File? {
        val savedVersion = Version.parse(preferences.getString(KEY_VERSION_NAME, "").orEmpty())
        if (savedVersion != version) return null
        val savedPath = preferences.getString(KEY_APK_PATH, null) ?: return null
        val file = runCatching { File(savedPath).canonicalFile }.getOrNull() ?: return null
        val expectedDirectory = File(context.cacheDir, "updates").canonicalFile
        if (file.parentFile != expectedDirectory || !file.isFile || file.length() <= 0L) return null
        return file
    }

    fun isValidApk(context: Context, apk: File, expectedVersion: Version? = null): Boolean {
        if (!apk.isFile || apk.length() <= 0L || apk.length() > MAX_APK_BYTES) return false
        val packageManager = context.packageManager
        val archive = runCatching { packageInfoFromArchive(packageManager, apk) }.getOrNull() ?: return false
        if (archive.packageName != BuildConfig.APPLICATION_ID) return false

        val versionName = archive.versionName ?: return false
        val parsedArchiveVersion = Version.parse(versionName) ?: return false
        if (expectedVersion != null && parsedArchiveVersion != expectedVersion) return false
        val archiveVersionCode = archiveVersionCode(archive)
        if (archiveVersionCode <= BuildConfig.VERSION_CODE.toLong()) return false

        val installed = runCatching { installedPackageInfo(packageManager, context.packageName) }.getOrNull() ?: return false
        val installedSigners = signingCertificateDigests(installed)
        if (installedSigners.size != 1 || installedSigners.single() !in SUPPORTED_SIGNER_DIGESTS) return false
        val updateSigners = signingCertificateDigests(archive)
        return installedSigners == updateSigners
    }

    @Suppress("DEPRECATION")
    private fun packageInfoFromArchive(packageManager: PackageManager, apk: File): PackageInfo? {
        val signatureFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageArchiveInfo(
                apk.absolutePath,
                PackageManager.PackageInfoFlags.of(signatureFlags.toLong()),
            )
        } else {
            packageManager.getPackageArchiveInfo(apk.absolutePath, signatureFlags)
        }
    }

    @Suppress("DEPRECATION")
    private fun installedPackageInfo(packageManager: PackageManager, packageName: String): PackageInfo {
        val signatureFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(signatureFlags.toLong()),
            )
        } else {
            packageManager.getPackageInfo(packageName, signatureFlags)
        }
    }

    @Suppress("DEPRECATION")
    private fun signingCertificateDigests(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return emptySet()
            signingInfo.apkContentsSigners
        } else {
            info.signatures ?: return emptySet()
        }
        return signatures.mapNotNull { signature ->
            MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).toHex()
        }.toSet()
    }

    private fun installedSignerDigest(context: Context): String? {
        val packageInfo = runCatching {
            installedPackageInfo(context.packageManager, context.packageName)
        }.getOrNull() ?: return null
        return signingCertificateDigests(packageInfo).singleOrNull()
    }

    @Suppress("DEPRECATION")
    private fun archiveVersionCode(info: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()
    }

    private fun postUpdateNotification(context: Context, apk: File, versionName: String) {
        if (!canPostUpdateNotification(context)) return

        val openActivity = UpdateInstallActivity.intent(context, apk, versionName, autoInstall = false)
        val openPendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openActivity,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Ride Companion update ready")
            .setContentText("Version $versionName is ready to install.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Version $versionName is ready. Tap to review and install it."))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openPendingIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (error: SecurityException) {
            Log.w(TAG, "Update notification permission was revoked before delivery", error)
        }
    }

    private fun canPostUpdateNotification(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = context.getSystemService(NotificationManager::class.java)
                .getNotificationChannel(NOTIFICATION_CHANNEL_ID)
            if (channel == null || channel.importance == NotificationManager.IMPORTANCE_NONE) return false
        }
        return true
    }

    fun notifyInstallConfirmation(context: Context, confirmationIntent: Intent) {
        if (!canPostUpdateNotification(context)) return
        val pendingIntent = PendingIntent.getActivity(
            context,
            INSTALL_CONFIRMATION_NOTIFICATION_ID,
            Intent(confirmationIntent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Confirm Ride Companion update")
            .setContentText("Tap to continue in Android's installer.")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(INSTALL_CONFIRMATION_NOTIFICATION_ID, notification)
        } catch (error: SecurityException) {
            Log.w(TAG, "Update confirmation notification permission was revoked", error)
        }
    }

    fun pendingApk(context: Context, intent: Intent?): Pair<File, String>? {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val savedPath = preferences.getString(KEY_APK_PATH, null)
        val savedVersion = preferences.getString(KEY_VERSION_NAME, null)
        val path = intent?.getStringExtra(EXTRA_APK_PATH) ?: savedPath ?: return null
        val versionName = intent?.getStringExtra(EXTRA_VERSION_NAME) ?: savedVersion ?: return null
        val version = Version.parse(versionName) ?: return null
        val apk = runCatching { File(path).canonicalFile }.getOrNull() ?: return null
        val expectedDirectory = File(context.cacheDir, "updates").canonicalFile
        if (apk.parentFile != expectedDirectory || !apk.isFile || !isValidApk(context, apk, version)) return null
        return apk to version.asName()
    }

    internal fun currentStatus(context: Context): UpdateStatus {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val state = runCatching {
            UpdateState.valueOf(preferences.getString(KEY_STATUS_STATE, "").orEmpty())
        }.getOrDefault(UpdateState.IDLE)
        if (state == UpdateState.READY && preferences.getString(KEY_APK_PATH, null) == null) {
            return UpdateStatus(UpdateState.IDLE, "")
        }
        return UpdateStatus(state, preferences.getString(KEY_STATUS_VERSION, "").orEmpty())
    }

    private fun setStatus(context: Context, state: UpdateState, versionName: String) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit()
            .putString(KEY_STATUS_STATE, state.name)
            .putString(KEY_STATUS_VERSION, versionName)
            .apply()
        runCatching {
            context.sendBroadcast(Intent(ACTION_UPDATE_STATUS).setPackage(context.packageName))
        }
    }

    private fun markCheckFailed(context: Context) {
        val pending = pendingApk(context, null)
        if (pending != null) {
            setStatus(context, UpdateState.READY, pending.second)
        } else {
            setStatus(context, UpdateState.FAILED, "")
        }
    }

    private fun failCheck(context: Context): androidx.work.ListenableWorker.Result {
        clearInstallRequest(context)
        markCheckFailed(context)
        return androidx.work.ListenableWorker.Result.success()
    }

    /** Starts an update check from driver settings, or returns the install screen for a ready update. */
    fun requestUpdateFromSettings(context: Context): Intent? {
        val pending = pendingApk(context, null)
        if (pending != null) {
            context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_INSTALL_REQUESTED, false)
                .putString(KEY_AUTO_INSTALL_PROMPTED_VERSION, pending.second)
                .apply()
            return UpdateInstallActivity.intent(context, pending.first, pending.second, autoInstall = true)
        }
        markInstallRequested(context)
        setStatus(context, UpdateState.CHECKING, "")
        queueCheck(context)
        return null
    }

    internal fun markInstallRequested(context: Context) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_INSTALL_REQUESTED, true)
            .apply()
    }

    internal fun clearInstallRequest(context: Context) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit()
            .remove(KEY_INSTALL_REQUESTED)
            .apply()
    }

    /** Claims the automatic install prompt for a version, or a manual request from settings. */
    internal fun claimInstallPrompt(context: Context, versionName: String, manual: Boolean): Boolean {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val requested = manual || preferences.getBoolean(KEY_INSTALL_REQUESTED, false)
        if (!requested && preferences.getString(KEY_AUTO_INSTALL_PROMPTED_VERSION, null) == versionName) {
            return false
        }
        preferences.edit()
            .putString(KEY_AUTO_INSTALL_PROMPTED_VERSION, versionName)
            .putBoolean(KEY_INSTALL_REQUESTED, false)
            .apply()
        return true
    }

    fun clearPendingApk(context: Context) {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        preferences.getString(KEY_APK_PATH, null)?.let { path ->
            runCatching { File(path).canonicalFile }.getOrNull()?.let { file ->
                val expectedDirectory = File(context.cacheDir, "updates").canonicalFile
                if (file.parentFile == expectedDirectory) file.delete()
            }
        }
        preferences.edit().remove(KEY_APK_PATH).remove(KEY_VERSION_NAME).apply()
        if (preferences.getString(KEY_STATUS_STATE, null) == UpdateState.READY.name) {
            setStatus(context, UpdateState.IDLE, "")
        }
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun clearAlreadyInstalledUpdate(context: Context) {
        val pendingVersion = Version.parse(
            context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .getString(KEY_VERSION_NAME, "")
                .orEmpty(),
        ) ?: return
        val currentVersion = Version.parse(BuildConfig.VERSION_NAME) ?: return
        if (pendingVersion <= currentVersion) {
            clearPendingApk(context)
            clearInstallRequest(context)
        }
    }

    fun queueCheck(context: Context) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit()
            .putLong(KEY_LAST_CHECK_ATTEMPT_MS, System.currentTimeMillis())
            .apply()
        val request = OneTimeWorkRequest.Builder(ReleaseUpdateWorker::class.java)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_LAUNCH_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    /** Checks for a new release when the app opens, at most once per hour. */
    fun maybeCheckOnResume(context: Context) {
        val lastAttempt = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_CHECK_ATTEMPT_MS, 0L)
        if (System.currentTimeMillis() - lastAttempt < RESUME_CHECK_INTERVAL_MS) return
        queueCheck(context)
    }
}

class ReleaseUpdateWorker(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {
    override fun doWork(): Result = ReleaseUpdater.checkForUpdate(applicationContext)
}

/** Stages the verified update and asks Android's package installer to confirm it. */
class UpdateInstallActivity : Activity() {
    private lateinit var statusText: TextView
    private lateinit var installButton: Button
    private var waitingForInstallPermission = false
    private var autoInstallRequested = false
    private var autoInstallStarted = false
    private var apkFile: File? = null
    private var versionName: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        waitingForInstallPermission = savedInstanceState?.getBoolean(STATE_WAITING_FOR_PERMISSION) == true
        autoInstallRequested = savedInstanceState == null &&
            intent.getBooleanExtra(ReleaseUpdater.EXTRA_AUTO_INSTALL, false)
        val pending = ReleaseUpdater.pendingApk(this, intent)
        if (pending != null) {
            apkFile = pending.first
            versionName = pending.second
        }
        showContent()
        if (autoInstallRequested) {
            window.decorView.post { startRequestedInstall() }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(STATE_WAITING_FOR_PERMISSION, waitingForInstallPermission)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        if (!waitingForInstallPermission) {
            if (::installButton.isInitialized && !installButton.isEnabled && apkFile != null) {
                installButton.isEnabled = true
                statusText.text = "The update wasn't installed. Tap Install update to try again."
            }
            return
        }
        waitingForInstallPermission = false
        if (canInstallPackages()) {
            installUpdate()
        } else {
            statusText.text = "Allow Ride Companion to install updates on the system screen, then tap Install update again."
        }
    }

    private fun showContent() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(28), dp(24), dp(28), dp(24))
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(root, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }

        val title = TextView(this).apply {
            text = if (apkFile == null) "Update unavailable" else "Ride Companion update"
            textSize = 26f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(0xFF17211B.toInt())
            maxWidth = dp(620)
        }
        root.addView(title, fullWidthParams(bottom = dp(12)))

        statusText = TextView(this).apply {
            textSize = 17f
            setTextColor(0xFF3E4A43.toInt())
            maxWidth = dp(620)
            text = versionName?.let { "Version $it is ready to install. Android will ask you to confirm the update." }
                ?: "The downloaded update is no longer available. Connect to the internet and reopen Ride Companion to check again."
        }
        root.addView(statusText, fullWidthParams(bottom = dp(28)))

        installButton = Button(this).apply {
            text = if (apkFile == null) "Check again" else "Install update"
            minHeight = dp(52)
            isEnabled = true
            setOnClickListener {
                if (apkFile == null) {
                    ReleaseUpdater.markInstallRequested(this@UpdateInstallActivity)
                    ReleaseUpdater.queueCheck(this@UpdateInstallActivity)
                    finish()
                } else if (canInstallPackages()) {
                    installUpdate()
                } else {
                    requestInstallPermission()
                }
            }
        }
        root.addView(installButton, fullWidthParams(bottom = dp(12)))

        val laterButton = Button(this).apply {
            text = "Later"
            minHeight = dp(48)
            setOnClickListener { finish() }
        }
        root.addView(laterButton, fullWidthParams())
        setContentView(scroll)
    }

    private fun startRequestedInstall() {
        if (autoInstallStarted || isFinishing || isDestroyed) return
        autoInstallStarted = true
        if (apkFile == null) return
        if (canInstallPackages()) installUpdate() else requestInstallPermission()
    }

    private fun requestInstallPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            statusText.text = "This Android version cannot install updates from Ride Companion."
            return
        }
        waitingForInstallPermission = true
        val settingsIntent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:$packageName"),
        )
        try {
            startActivity(settingsIntent)
        } catch (_: Exception) {
            waitingForInstallPermission = false
            statusText.text = "Open Android Settings and allow Ride Companion to install unknown apps, then tap Install update again."
        }
    }

    private fun canInstallPackages(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || packageManager.canRequestPackageInstalls()

    private fun installUpdate() {
        val apk = apkFile ?: return
        val expectedVersion = versionName ?: return
        if (!ReleaseUpdater.isValidApk(this, apk, ReleaseUpdater.Version.parse(expectedVersion))) {
            ReleaseUpdater.clearPendingApk(this)
            apkFile = null
            versionName = null
            statusText.text = "The update file did not pass verification. Reopen Ride Companion while online to check again."
            installButton.isEnabled = false
            installButton.text = "Update unavailable"
            return
        }

        if (!canInstallPackages()) {
            requestInstallPermission()
            return
        }

        val installer = packageManager.packageInstaller
        val sessionParams = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(packageName)
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
            }
        }
        var sessionId = -1
        var commitStarted = false
        try {
            sessionId = installer.createSession(sessionParams)
            installer.openSession(sessionId).use { session ->
                FileInputStream(apk).buffered().use { input ->
                    session.openWrite("ride-companion.apk", 0L, apk.length()).use { output ->
                        input.copyTo(output, bufferSize = COPY_BUFFER_SIZE)
                        session.fsync(output)
                    }
                }

                val statusIntent = Intent(this, UpdateInstallStatusReceiver::class.java)
                    .setAction(ReleaseUpdater.ACTION_INSTALL_STATUS)
                    .setPackage(packageName)
                val statusPendingIntentFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
                val statusPendingIntent = PendingIntent.getBroadcast(
                    this,
                    sessionId,
                    statusIntent,
                    statusPendingIntentFlags,
                )
                session.commit(statusPendingIntent.intentSender)
                commitStarted = true
            }
            installButton.isEnabled = false
            statusText.text = "Android is preparing the update. Confirm it in the system installer to continue."
        } catch (error: Exception) {
            if (sessionId >= 0 && !commitStarted) {
                try {
                    installer.abandonSession(sessionId)
                } catch (cleanupError: Exception) {
                    error.addSuppressed(cleanupError)
                }
            }
            Log.w(TAG, "Could not stage the Ride Companion update", error)
            statusText.text = "Android couldn't prepare this update. Check storage and install permission, then try again."
            installButton.isEnabled = true
        }
    }

    private fun fullWidthParams(bottom: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = bottom
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val STATE_WAITING_FOR_PERMISSION = "waiting_for_install_permission"
        private const val COPY_BUFFER_SIZE = 64 * 1024
        private const val TAG = "RideCompanionUpdater"

        fun intent(context: Context, apk: File, versionName: String, autoInstall: Boolean): Intent =
            Intent(context, UpdateInstallActivity::class.java)
                .setAction(ReleaseUpdater.ACTION_INSTALL_UPDATE)
                .putExtra(ReleaseUpdater.EXTRA_APK_PATH, apk.absolutePath)
                .putExtra(ReleaseUpdater.EXTRA_VERSION_NAME, versionName)
                .putExtra(ReleaseUpdater.EXTRA_AUTO_INSTALL, autoInstall)
    }
}

/** Handles PackageInstaller status callbacks and forwards only its requested user-confirmation UI. */
class UpdateInstallStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReleaseUpdater.ACTION_INSTALL_STATUS) return

        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmationIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT) as? Intent
                }
                if (confirmationIntent == null) {
                    Log.e(TAG, "PackageInstaller requested user action without a confirmation intent")
                    return
                }
                val updateApplication = context.applicationContext as? ReleaseUpdateApplication
                if (updateApplication?.hasForegroundActivity() == true) {
                    try {
                        context.startActivity(Intent(confirmationIntent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (error: Exception) {
                        Log.e(TAG, "Could not open PackageInstaller's confirmation screen", error)
                        ReleaseUpdater.notifyInstallConfirmation(context, confirmationIntent)
                    }
                } else {
                    ReleaseUpdater.notifyInstallConfirmation(context, confirmationIntent)
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                ReleaseUpdater.clearInstallRequest(context)
                ReleaseUpdater.clearPendingApk(context)
                Log.i(TAG, "Ride Companion update installed")
            }

            else -> {
                val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
                Log.w(TAG, "PackageInstaller update status $status: $message")
            }
        }
    }

    private companion object {
        const val TAG = "RideCompanionUpdater"
    }
}
