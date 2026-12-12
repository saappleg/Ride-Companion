package com.ridecompanion.app

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale

/**
 * Reads only visible Uber/Lyft text that clearly labels a passenger name. The service never
 * performs gestures, captures screenshots, or stores the surrounding screen text.
 */
class RideNameAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var scanScheduled = false
    private var pendingPackage: String? = null
    private var lastScanAtMs = 0L

    private val scanRunnable = Runnable {
        scanScheduled = false
        val expectedPackage = pendingPackage
        pendingPackage = null
        if (expectedPackage != null) {
            lastScanAtMs = SystemClock.uptimeMillis()
            captureVisibleRiderName(expectedPackage)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = serviceInfo.apply {
            packageNames = SUPPORTED_PACKAGES.toTypedArray()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
        ) return

        val sourcePackage = event.packageName?.toString() ?: return
        if (sourcePackage !in SUPPORTED_PACKAGES) return

        pendingPackage = sourcePackage
        if (scanScheduled) return

        val elapsedSinceScan = SystemClock.uptimeMillis() - lastScanAtMs
        val delayMs = (MIN_SCAN_INTERVAL_MS - elapsedSinceScan).coerceAtLeast(0L)
        scanScheduled = true
        handler.postDelayed(scanRunnable, delayMs)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacks(scanRunnable)
        pendingPackage = null
        super.onDestroy()
    }

    private fun captureVisibleRiderName(expectedPackage: String) {
        val root = rootInActiveWindow ?: return
        try {
            if (root.packageName?.toString() != expectedPackage || expectedPackage !in SUPPORTED_PACKAGES) return
            val candidate = findLabeledName(root) ?: return
            val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            if (prefs.getBoolean(PREF_MANUAL_RIDER_NAME, false)) return
            if (prefs.getString(PREF_CURRENT_RIDER_NAME, "").orEmpty() == candidate) return

            prefs.edit().putString(PREF_CURRENT_RIDER_NAME, candidate).apply()
            sendBroadcast(
                Intent(PixelBridgeService.ACTION_RIDER_NAME_UPDATED)
                    .setPackage(packageName)
                    .putExtra(PixelBridgeService.EXTRA_RIDER_NAME, candidate),
            )
        } finally {
            root.recycle()
        }
    }

    private fun findLabeledName(root: AccessibilityNodeInfo): String? {
        var visitedNodes = 0

        fun visit(node: AccessibilityNodeInfo, depth: Int): String? {
            if (depth > MAX_NODE_DEPTH || visitedNodes >= MAX_VISITED_NODES || !node.isVisibleToUser) return null
            visitedNodes += 1

            val nodeText = accessibleText(node)
            findInlineLabeledName(nodeText)?.let { return it }

            val childCount = node.childCount.coerceAtMost(MAX_CHILDREN_PER_NODE)
            val children = ArrayList<AccessibilityNodeInfo>(childCount)
            for (index in 0 until childCount) {
                val child = node.getChild(index) ?: continue
                children += child
            }

            try {
                for (index in children.indices) {
                    if (!isRiderLabel(children[index])) continue
                    val nextSibling = children.getOrNull(index + 1) ?: continue
                    if (!nextSibling.isVisibleToUser) continue
                    normalizeRiderName(accessibleText(nextSibling))?.let { return it }
                }

                for (child in children) {
                    if (visitedNodes >= MAX_VISITED_NODES) break
                    visit(child, depth + 1)?.let { return it }
                }
                return null
            } finally {
                children.forEach { it.recycle() }
            }
        }

        return visit(root, depth = 0)
    }

    private fun accessibleText(node: AccessibilityNodeInfo): String {
        val text = node.text?.toString().orEmpty().take(MAX_NODE_TEXT_CHARS)
        val description = node.contentDescription?.toString().orEmpty().take(MAX_NODE_TEXT_CHARS)
        return when {
            text.isBlank() -> description
            description.isBlank() || description == text -> text
            else -> "$text\n$description"
        }
    }

    private fun findInlineLabeledName(text: String): String? {
        val match = INLINE_LABELED_NAME.find(text) ?: return null
        return normalizeRiderName(match.groupValues.getOrNull(1).orEmpty())
    }

    private fun isRiderLabel(text: String): Boolean {
        val label = text.trim().trimEnd(':', '：').lowercase(Locale.ROOT)
        return label in RIDER_LABELS
    }

    private fun isRiderLabel(node: AccessibilityNodeInfo): Boolean =
        isRiderLabel(node.text?.toString().orEmpty()) ||
            isRiderLabel(node.contentDescription?.toString().orEmpty())

    companion object {
        private const val PREF_CURRENT_RIDER_NAME = "current_rider_name"
        internal const val PREF_MANUAL_RIDER_NAME = "current_rider_name_manual"
        private const val MIN_SCAN_INTERVAL_MS = 500L
        private const val MAX_VISITED_NODES = 160
        private const val MAX_NODE_DEPTH = 10
        private const val MAX_CHILDREN_PER_NODE = 32
        private const val MAX_NODE_TEXT_CHARS = 160

        private val SUPPORTED_PACKAGES = setOf("com.ubercab.driver", "com.lyft.android.driver")
        private val RIDER_LABELS = setOf(
            "rider",
            "passenger",
            "rider name",
            "passenger name",
            "rider's name",
            "passenger's name",
            "rider’s name",
            "passenger’s name",
        )
        private val INLINE_LABELED_NAME = Regex(
            """(?i)\b(?:rider|passenger)(?:['’]s)?(?:[ \t]+name)?[ \t]*(?::|：|[-–—]|\r?\n|[ \t]+is[ \t]+)[ \t]*([^\r\n,;!?]{1,48})""",
        )
        private val NAME_TOKEN = Regex("^[\\p{L}\\p{M}][\\p{L}\\p{M}'’\\-‐‑‒–—]{1,31}$")
        private val WHITESPACE = Regex("\\s+")
        private val NON_NAME_LABELS = setOf(
            "accept", "arrive", "cancel", "decline", "dropoff", "drop-off", "lyft", "name",
            "passenger", "pickup", "pick-up", "request", "rider", "trip", "uber",
        )

        /** Returns only a plausible first-name token; null for labels, controls, and malformed text. */
        internal fun normalizeRiderName(value: String): String? {
            val firstToken = value.trim()
                .split(WHITESPACE, limit = 2)
                .firstOrNull()
                .orEmpty()
                .trimEnd(',', '.', '!', '?', ':', ';', '：')
            if (firstToken.length !in 2..32 || !NAME_TOKEN.matches(firstToken)) return null
            if (firstToken.lowercase(Locale.ROOT) in NON_NAME_LABELS) return null
            return firstToken
        }
    }
}
