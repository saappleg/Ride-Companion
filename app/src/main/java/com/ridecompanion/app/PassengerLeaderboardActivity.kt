package com.ridecompanion.app

import android.app.Activity
import android.content.BroadcastReceiver
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.DateFormat
import java.util.Date
import java.util.Locale

class PassengerLeaderboardActivity : Activity() {
    private val displayHandler = Handler(Looper.getMainLooper())
    private var displayRefreshActive = false
    private var lastRenderedNightMode: Boolean? = null
    private val displayRefresh = object : Runnable {
        override fun run() {
            if (!displayRefreshActive || isFinishing) return
            val nightMode = PassengerDisplaySettings.isNightMode(this@PassengerLeaderboardActivity)
            PassengerDisplaySettings.applyBrightness(window, this@PassengerLeaderboardActivity)
            val previous = lastRenderedNightMode
            lastRenderedNightMode = nightMode
            if (previous != null && previous != nightMode) {
                recreate()
                return
            }
            displayHandler.postDelayed(this, DISPLAY_REFRESH_INTERVAL_MS)
        }
    }
    private var passengerResetReceiver: BroadcastReceiver? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PassengerGameUi.prepare(this)
        passengerResetReceiver = registerPassengerResetReceiver(this)
        PassengerDisplaySettings.applyBrightness(window, this)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(18), dp(22), dp(22))
            setBackgroundColor(PassengerDisplaySettings.backgroundColor(this@PassengerLeaderboardActivity, PAGE))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(label("Ride high scores", 24f, INK, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(button("Back to ride") { finish() })
        page.addView(header)
        val spanish = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).getString("passenger_language", "en") == "es"
        val retentionNotice = if (spanish) {
            "Esta tableta es compartida. Los nombres aparecen a futuros pasajeros y las puntuaciones se borran automáticamente después de ${PassengerLeaderboard.RETENTION_DAYS} días."
        } else {
            "This tablet is shared. Names are visible to future riders, and scores are automatically removed after ${PassengerLeaderboard.RETENTION_DAYS} days."
        }
        page.addView(label(retentionNotice, 14f, MUTED).apply {
            setPadding(0, dp(7), 0, dp(16))
        })

        listOf(
            PassengerLeaderboard.TRIVIA to "Ride trivia",
            PassengerLeaderboard.BRAIN_BREAK to "Brain break",
            PassengerLeaderboard.DIFFERENCES to "Find differences · fastest times",
            PassengerLeaderboard.MEMORY_MATCH to "Memory match",
            PassengerLeaderboard.WORD_SCRAMBLE to "Word scramble",
        ).forEach { (game, title) -> page.addView(scoreCard(game, title)) }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(page)
        }
        setContentView(scroll)
    }

    private fun scoreCard(game: String, title: String): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(15), dp(17), dp(15))
            background = roundedCard()
        }
        card.addView(label(title, 18f, INK, bold = true))
        val scores = PassengerLeaderboard.entries(this, game)
        if (scores.isEmpty()) {
            card.addView(label("No scores yet. Play a game to add the first one.", 14f, MUTED).apply {
                setPadding(0, dp(9), 0, 0)
            })
        } else {
            scores.forEachIndexed { index, entry ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(10), 0, dp(8))
                }
                val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                left.addView(label("#${index + 1}", 14f, INK, bold = true))
                val displayName = if (entry.playerName == "Guest") tr("Guest") else entry.playerName
                left.addView(label("$displayName · ${formatDate(entry.achievedAtMillis)}", 12f, MUTED))
                row.addView(left, LinearLayout.LayoutParams(0, -2, 1f))
                val value = if (game == PassengerLeaderboard.DIFFERENCES) {
                    "${formatTime(entry.elapsedSeconds)}  ·  ${entry.points}/${entry.total}"
                } else {
                    "${entry.points}/${entry.total}  ·  ${formatTime(entry.elapsedSeconds)}"
                }
                row.addView(label(value, 15f, GREEN, bold = true))
                card.addView(row)
            }
        }
        return card.apply {
            val params = LinearLayout.LayoutParams(-1, -2)
            params.bottomMargin = dp(12)
            layoutParams = params
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) PassengerGameUi.applyFullscreen(window)
    }

    private fun formatDate(timestamp: Long): String {
        val language = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).getString("passenger_language", "en")
        val locale = if (language == "es") Locale.forLanguageTag("es") else Locale.US
        return DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(timestamp))
    }

    private fun formatTime(seconds: Int): String =
        String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)

    private fun label(value: String, size: Float, tint: Int, bold: Boolean = false) = TextView(this).apply {
        text = tr(value)
        textSize = size * PassengerDisplaySettings.textScale(this@PassengerLeaderboardActivity)
        setTextColor(PassengerDisplaySettings.textColor(this@PassengerLeaderboardActivity, tint))
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun button(value: String, onClick: () -> Unit) = Button(this).apply {
        text = tr(value)
        setAllCaps(false)
        textSize = 13f * PassengerDisplaySettings.textScale(this@PassengerLeaderboardActivity)
        RideButtonStyle.apply(this@PassengerLeaderboardActivity, this, RideButtonStyle.Variant.SECONDARY)
        setOnClickListener { onClick() }
    }

    private fun roundedCard() = GradientDrawable().apply {
        setColor(PassengerDisplaySettings.backgroundColor(this@PassengerLeaderboardActivity, Color.WHITE))
        cornerRadius = dp(20).toFloat()
        setStroke(dp(1), PassengerDisplaySettings.backgroundColor(this@PassengerLeaderboardActivity, LINE))
    }

    private fun tr(value: String) = PassengerStrings.translate(this, value)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onResume() {
        super.onResume()
        val nightMode = PassengerDisplaySettings.isNightMode(this)
        val previous = lastRenderedNightMode
        lastRenderedNightMode = nightMode
        PassengerDisplaySettings.applyBrightness(window, this)
        if (previous != null && previous != nightMode) {
            recreate()
            return
        }
        displayRefreshActive = true
        displayHandler.removeCallbacks(displayRefresh)
        displayHandler.postDelayed(displayRefresh, DISPLAY_REFRESH_INTERVAL_MS)
    }

    override fun onPause() {
        displayRefreshActive = false
        displayHandler.removeCallbacks(displayRefresh)
        super.onPause()
    }

    override fun onDestroy() {
        displayHandler.removeCallbacksAndMessages(null)
        passengerResetReceiver?.let { runCatching { unregisterReceiver(it) } }
        super.onDestroy()
    }

    companion object {
        private const val DISPLAY_REFRESH_INTERVAL_MS = 60_000L
        private const val PAGE = 0xFFF4F5EF.toInt()
        private const val INK = 0xFF1C312B.toInt()
        private const val MUTED = 0xFF7E8982.toInt()
        private const val GREEN = 0xFF345F4F.toInt()
        private const val LINE = 0xFFE7EBE4.toInt()
    }
}
