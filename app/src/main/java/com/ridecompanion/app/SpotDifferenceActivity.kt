package com.ridecompanion.app

import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class SpotDifferenceActivity : Activity() {
    private val displayHandler = Handler(Looper.getMainLooper())
    private var displayRefreshActive = false
    private var lastRenderedNightMode: Boolean? = null
    private val displayRefresh = object : Runnable {
        override fun run() {
            if (!displayRefreshActive || isFinishing) return
            val nightMode = PassengerDisplaySettings.isNightMode(this@SpotDifferenceActivity)
            PassengerDisplaySettings.applyBrightness(window, this@SpotDifferenceActivity)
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
    private lateinit var scoreLabel: TextView
    private lateinit var hintLabel: TextView
    private lateinit var puzzle: PuzzleView
    private var currentVariant = variants.first()
    private val found = mutableSetOf<Int>()
    private val accessibleDifferenceButtons = mutableListOf<Button>()
    private var puzzleStartedAtMillis = SystemClock.elapsedRealtime()
    private var puzzlePausedAtMillis = 0L
    private var pausedDurationMillis = 0L
    private var puzzleCompleted = false
    private var pendingScorePrompt = false
    private var pendingElapsedSeconds = 0
    private var completionNewBest = false
    private var scoreNameDialog: AlertDialog? = null
    private var restartDialog: AlertDialog? = null
    private var savedNameDraft: Bundle? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PassengerGameUi.prepare(this)
        passengerResetReceiver = registerPassengerResetReceiver(this)
        PassengerDisplaySettings.applyBrightness(window, this)
        currentVariant = savedInstanceState?.getString(STATE_VARIANT)?.let(::variantById)
            ?: chooseNextVariant()
        savedInstanceState?.getIntArray(STATE_FOUND)?.let { found.addAll(it.toList()) }
        puzzleStartedAtMillis = savedInstanceState?.getLong(STATE_STARTED, SystemClock.elapsedRealtime())
            ?: SystemClock.elapsedRealtime()
        puzzlePausedAtMillis = savedInstanceState?.getLong(STATE_PAUSED, 0L) ?: 0L
        pausedDurationMillis = savedInstanceState?.getLong(STATE_PAUSED_DURATION, 0L) ?: 0L
        puzzleCompleted = savedInstanceState?.getBoolean(STATE_COMPLETED, false) ?: false
        pendingScorePrompt = savedInstanceState?.getBoolean(STATE_PENDING_PROMPT, false) ?: false
        pendingElapsedSeconds = savedInstanceState?.getInt(STATE_PENDING_TIME, 0) ?: 0
        completionNewBest = savedInstanceState?.getBoolean(STATE_NEW_BEST, false) ?: false
        savedNameDraft = savedInstanceState?.getBundle(STATE_NAME_DRAFT)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(16))
            setBackgroundColor(PassengerDisplaySettings.backgroundColor(this@SpotDifferenceActivity, PAGE))
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(TextView(this).apply {
            text = tr("Find differences")
            textSize = scaled(21f)
            setTextColor(PassengerDisplaySettings.textColor(this@SpotDifferenceActivity, INK))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(actionButton(tr("High scores")) {
            startActivity(android.content.Intent(this, PassengerLeaderboardActivity::class.java))
        })
        header.addView(actionButton(tr("Exit")) { finish() })
        root.addView(header)
        scoreLabel = TextView(this).apply {
            textSize = scaled(14f)
            setTextColor(PassengerDisplaySettings.textColor(this@SpotDifferenceActivity, GREEN))
            setPadding(0, dp(8), 0, dp(5))
        }
        root.addView(scoreLabel)
        root.addView(TextView(this).apply {
            text = tr("Tap the three differences in the right-hand picture.")
            textSize = scaled(14f)
            setTextColor(PassengerDisplaySettings.textColor(this@SpotDifferenceActivity, MUTED))
        })
        val screenReaderEnabled = getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true
        puzzle = PuzzleView(screenReaderEnabled)
        puzzle.hintIndex = savedInstanceState?.getInt(STATE_HINT, -1) ?: -1
        root.addView(puzzle, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(10); bottomMargin = dp(8) })
        if (screenReaderEnabled) {
            root.addView(TextView(this).apply {
                text = tr("Screen reader controls")
                textSize = scaled(13f)
                setTextColor(PassengerDisplaySettings.textColor(this@SpotDifferenceActivity, GREEN))
                setPadding(0, dp(5), 0, dp(3))
            })
            listOf(
                "Mark the first difference" to "Marca la primera diferencia",
                "Mark the second difference" to "Marca la segunda diferencia",
                "Mark the third difference" to "Marca la tercera diferencia",
            ).forEachIndexed { index, labels ->
                    val label = localize(labels.first, labels.second)
                    val button = actionButton(label) { markFound(index) }
                    button.contentDescription = label
                    button.isEnabled = index !in found
                    accessibleDifferenceButtons += button
                    root.addView(button, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(4) })
                }
        }
        hintLabel = TextView(this).apply {
            textSize = scaled(13f)
            setTextColor(PassengerDisplaySettings.textColor(this@SpotDifferenceActivity, MUTED))
            gravity = Gravity.CENTER
            minHeight = dp(30)
        }
        root.addView(hintLabel)
        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        buttons.addView(actionButton(tr("Hint")) { showHint() }, LinearLayout.LayoutParams(0, dp(50), 1f))
        buttons.addView(actionButton(tr("Play again")) { requestNewPuzzle() }, LinearLayout.LayoutParams(0, dp(50), 1f).apply { marginStart = dp(8) })
        root.addView(buttons)
        root.addView(TextView(this).apply {
            text = tr("Original artwork · no account or connection needed")
            textSize = scaled(11f)
            setTextColor(PassengerDisplaySettings.textColor(this@SpotDifferenceActivity, MUTED))
            gravity = Gravity.CENTER
            setPadding(0, dp(7), 0, 0)
        })
        setContentView(root)
        updateScore()
        if (puzzleCompleted && !pendingScorePrompt) hintLabel.text = completionMessage(completionNewBest, pendingElapsedSeconds)
        if (pendingScorePrompt) promptForScoreName(pendingElapsedSeconds)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(STATE_VARIANT, currentVariant.id)
        outState.putIntArray(STATE_FOUND, found.toIntArray())
        outState.putLong(STATE_STARTED, puzzleStartedAtMillis)
        outState.putLong(STATE_PAUSED, puzzlePausedAtMillis)
        outState.putLong(STATE_PAUSED_DURATION, pausedDurationMillis)
        outState.putBoolean(STATE_COMPLETED, puzzleCompleted)
        outState.putBoolean(STATE_PENDING_PROMPT, pendingScorePrompt)
        outState.putInt(STATE_PENDING_TIME, pendingElapsedSeconds)
        outState.putBoolean(STATE_NEW_BEST, completionNewBest)
        outState.putBundle(STATE_NAME_DRAFT, PassengerScoreNameDialog.captureDraft(scoreNameDialog))
        outState.putInt(STATE_HINT, if (::puzzle.isInitialized) puzzle.hintIndex else -1)
        super.onSaveInstanceState(outState)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) PassengerGameUi.applyFullscreen(window)
    }

    private fun markFound(index: Int) {
        if (index !in 0 until DIFFERENCE_COUNT) return
        if (!found.add(index)) {
            hintLabel.text = tr("You already found that one.")
            return
        }
        puzzle.invalidate()
        accessibleDifferenceButtons.getOrNull(index)?.isEnabled = false
        updateScore()
        if (found.size == DIFFERENCE_COUNT) {
            puzzleCompleted = true
            val now = puzzlePausedAtMillis.takeIf { it > 0L } ?: SystemClock.elapsedRealtime()
            val elapsedSeconds = ((now - puzzleStartedAtMillis - pausedDurationMillis) / 1_000L).toInt().coerceAtLeast(0)
            pendingElapsedSeconds = elapsedSeconds
            val game = PassengerLeaderboard.DIFFERENCES
            if (PassengerLeaderboard.wouldQualify(this, game, DIFFERENCE_COUNT, DIFFERENCE_COUNT, elapsedSeconds)) {
                hintLabel.text = tr("Great eye! You found all three.")
                pendingScorePrompt = true
                pendingElapsedSeconds = elapsedSeconds
                promptForScoreName(elapsedSeconds)
            } else {
                val result = PassengerLeaderboard.record(this, game, DIFFERENCE_COUNT, DIFFERENCE_COUNT, elapsedSeconds)
                completionNewBest = result.isNewBest
                hintLabel.text = completionMessage(result.isNewBest, elapsedSeconds)
                hintLabel.announceForAccessibility(hintLabel.text)
            }
            return
        }
        val message = tr("Found one! Keep looking.")
        hintLabel.text = message
        hintLabel.announceForAccessibility(message)
    }

    private fun completionMessage(isNewBest: Boolean, elapsedSeconds: Int): String {
        val prefix = tr(if (isNewBest) "New fastest time!" else "Puzzle complete in")
        return "$prefix ${formatTime(elapsedSeconds)}"
    }

    private fun promptForScoreName(elapsedSeconds: Int) {
        scoreNameDialog = PassengerScoreNameDialog.show(this, savedNameDraft) { playerName ->
            if (!pendingScorePrompt || !puzzleCompleted) return@show
            pendingScorePrompt = false
            val result = PassengerLeaderboard.record(
                this, PassengerLeaderboard.DIFFERENCES, DIFFERENCE_COUNT, DIFFERENCE_COUNT, elapsedSeconds, playerName,
            )
            completionNewBest = result.isNewBest
            hintLabel.text = completionMessage(result.isNewBest, elapsedSeconds)
            hintLabel.announceForAccessibility(hintLabel.text)
        }
        savedNameDraft = null
    }

    private fun showHint() {
        val next = (0 until DIFFERENCE_COUNT).firstOrNull { it !in found }
        if (next == null) {
            hintLabel.text = tr("All differences found. Play again for another look.")
            return
        }
        puzzle.hintIndex = next
        puzzle.invalidate()
        val difference = currentVariant.differences[next]
        hintLabel.text = localize("Hint: ${difference.hintEn}", "Pista: ${difference.hintEs}")
        hintLabel.announceForAccessibility(hintLabel.text)
    }

    private fun updateScore() {
        scoreLabel.text = tr("Differences found: ${found.size} of $DIFFERENCE_COUNT")
    }

    private fun resetPuzzle() {
        currentVariant = chooseNextVariant()
        found.clear()
        puzzleStartedAtMillis = SystemClock.elapsedRealtime()
        puzzlePausedAtMillis = 0L
        pausedDurationMillis = 0L
        puzzleCompleted = false
        pendingScorePrompt = false
        pendingElapsedSeconds = 0
        completionNewBest = false
        savedNameDraft = null
        accessibleDifferenceButtons.forEach { it.isEnabled = true }
        puzzle.hintIndex = -1
        puzzle.updateContentDescription()
        puzzle.invalidate()
        hintLabel.text = localize("New puzzle. Find three differences in picture B.", "Nuevo rompecabezas. Encuentra tres diferencias en la imagen B.")
        updateScore()
    }

    private fun requestNewPuzzle() {
        if (found.isEmpty() || puzzleCompleted) {
            resetPuzzle()
            return
        }
        restartDialog?.dismiss()
        restartDialog = AlertDialog.Builder(this)
            .setTitle(localize("Start another puzzle?", "¿Empezar otro rompecabezas?"))
            .setMessage(localize("Your current progress will be cleared.", "Se borrará tu progreso actual."))
            .setPositiveButton(localize("New puzzle", "Nuevo rompecabezas")) { _, _ -> resetPuzzle() }
            .setNegativeButton(localize("Keep playing", "Seguir jugando"), null)
            .show()
            .also { dialog -> dialog.window?.let(PassengerGameUi::applyFullscreen) }
    }

    private fun chooseNextVariant(): PuzzleVariant {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val recent = prefs.getStringSet(PREF_RECENT_VARIANTS, emptySet()).orEmpty().toMutableSet()
        var choices = variants.filter { it.id !in recent }
        if (choices.isEmpty()) {
            recent.clear()
            choices = variants.filter { it.id != currentVariant.id }.ifEmpty { variants }
        }
        val selected = choices.random()
        recent.add(selected.id)
        prefs.edit().putStringSet(PREF_RECENT_VARIANTS, recent).apply()
        return selected
    }

    private fun variantById(id: String): PuzzleVariant = variants.firstOrNull { it.id == id } ?: chooseNextVariant()

    private fun actionButton(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        setAllCaps(false)
        textSize = scaled(14f)
        RideButtonStyle.apply(this@SpotDifferenceActivity, this, RideButtonStyle.Variant.PRIMARY)
        setOnClickListener { onClick() }
    }

    private fun tr(value: String) = PassengerStrings.translate(this, value)
    private fun localize(english: String, spanish: String): String =
        if (getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).getString("passenger_language", "en") == "es") spanish else english
    private fun scaled(size: Float) = size * PassengerDisplaySettings.textScale(this)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun formatTime(seconds: Int) = String.format(java.util.Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)

    override fun onPause() {
        displayRefreshActive = false
        displayHandler.removeCallbacks(displayRefresh)
        if (!puzzleCompleted && puzzlePausedAtMillis == 0L) puzzlePausedAtMillis = SystemClock.elapsedRealtime()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        if (puzzlePausedAtMillis > 0L) {
            pausedDurationMillis += SystemClock.elapsedRealtime() - puzzlePausedAtMillis
            puzzlePausedAtMillis = 0L
        }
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

    override fun onDestroy() {
        displayHandler.removeCallbacksAndMessages(null)
        scoreNameDialog?.dismiss()
        restartDialog?.dismiss()
        passengerResetReceiver?.let { runCatching { unregisterReceiver(it) } }
        super.onDestroy()
    }

    private inner class PuzzleView(private val screenReaderEnabled: Boolean) : View(this@SpotDifferenceActivity) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        var hintIndex = -1

        init {
            updateContentDescription()
            isFocusable = true
            isClickable = true
        }

        fun updateContentDescription() {
            contentDescription = if (screenReaderEnabled) {
                localize(
                    "Two pictures show ${currentVariant.sceneEn}. Find the three changes in picture B. Use the screen reader controls below to mark each difference.",
                    "Dos imágenes muestran ${currentVariant.sceneEs}. Encuentra tres cambios en la imagen B. Usa los controles del lector de pantalla para marcar cada diferencia.",
                )
            } else {
                localize(
                    "Two original ${currentVariant.sceneEn} illustrations. Tap differences in the right picture.",
                    "Dos ilustraciones originales de ${currentVariant.sceneEs}. Toca las diferencias en la imagen de la derecha.",
                )
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val outer = dp(4).toFloat()
            val gap = dp(10).toFloat()
            val panelWidth = (width - outer * 2 - gap) / 2f
            val panelHeight = height - outer * 2
            drawScene(canvas, outer, outer, panelWidth, panelHeight, true)
            val right = outer + panelWidth + gap
            drawScene(canvas, right, outer, panelWidth, panelHeight, false)
            drawPanelTag(canvas, outer, outer, "A")
            drawPanelTag(canvas, right, outer, "B")
            val markerInset = dp(5).toFloat()
            for (index in found) {
                val diff = currentVariant.differences.getOrNull(index) ?: continue
                val cx = right + markerInset + (panelWidth - markerInset * 2) * diff.x
                val cy = outer + markerInset + (panelHeight - markerInset * 2) * diff.y
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = dp(5).toFloat()
                paint.color = Color.WHITE
                canvas.drawCircle(cx, cy, dp(19).toFloat(), paint)
                paint.strokeWidth = dp(3).toFloat()
                paint.color = 0xFF145C42.toInt()
                canvas.drawCircle(cx, cy, dp(19).toFloat(), paint)
                paint.style = Paint.Style.FILL
            }
            if (hintIndex >= 0 && hintIndex !in found) {
                val inset = dp(5).toFloat()
                val diff = currentVariant.differences[hintIndex]
                paint.color = Color.RED
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = dp(3).toFloat()
                val cx = right + inset + (panelWidth - inset * 2) * diff.x
                val cy = outer + inset + (panelHeight - inset * 2) * diff.y
                canvas.drawCircle(cx, cy, dp(20).toFloat(), paint)
                paint.style = Paint.Style.FILL
            }
        }

        private fun drawScene(canvas: Canvas, left: Float, top: Float, width: Float, height: Float, reference: Boolean) {
            val radius = dp(18).toFloat()
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            canvas.drawRoundRect(RectF(left, top, left + width, top + height), radius, radius, paint)
            val inset = dp(5).toFloat()
            val sceneWidth = width - inset * 2
            val sceneHeight = height - inset * 2
            canvas.save()
            canvas.translate(left + inset, top + inset)
            canvas.scale(sceneWidth, sceneHeight)
            when (currentVariant.id) {
                "park" -> drawPark(canvas, reference)
                "beach" -> drawBeach(canvas, reference)
                "garden" -> drawGarden(canvas, reference)
                "city" -> drawCity(canvas, reference)
                "space" -> drawSpace(canvas, reference)
                else -> drawSnow(canvas, reference)
            }
            canvas.restore()
        }

        private fun drawPark(canvas: Canvas, reference: Boolean) {
            fill(canvas, SKY); rect(canvas, 0f, .56f, 1f, 1f, GRASS)
            circle(canvas, .80f, .20f, .09f, if (reference) SUN else ORANGE_SUN)
            rect(canvas, .18f, .40f, .27f, .78f, TREE_TRUNK); circle(canvas, .22f, .39f, .17f, TREE_TOP)
            if (reference) circle(canvas, .30f, .45f, .035f, 0xFFDF6348.toInt())
            rect(canvas, .52f, .55f, .90f, .82f, HOUSE)
            triangle(canvas, .46f, .55f, .71f, .37f, .96f, .55f, ROOF)
            rect(canvas, .56f, .62f, .62f, .72f, 0xFFB6DCE7.toInt())
            rect(canvas, .82f, .62f, .88f, .72f, 0xFFB6DCE7.toInt())
            rect(canvas, .69f, .70f, .74f, .82f, if (reference) DOOR else 0xFF4F8F8E.toInt())
            circle(canvas, .73f, .76f, .009f, Color.WHITE)
        }

        private fun drawBeach(canvas: Canvas, reference: Boolean) {
            fill(canvas, 0xFF9AD2E4.toInt()); rect(canvas, 0f, .57f, 1f, .78f, 0xFF54A9BC.toInt())
            rect(canvas, 0f, .78f, 1f, 1f, 0xFFF0D49C.toInt())
            circle(canvas, .78f, .20f, .09f, if (reference) 0xFFFFD166.toInt() else 0xFFF28F55.toInt())
            rect(canvas, .27f, .52f, .30f, .83f, 0xFF9B6A47.toInt())
            triangle(canvas, .12f, .56f, .30f, .23f, .48f, .56f, 0xFFEA6D62.toInt())
            triangle(canvas, .13f, .56f, .30f, .25f, .47f, .56f, if (reference) 0xFFF4C95D.toInt() else 0xFFEA6D62.toInt())
            rect(canvas, .63f, .69f, .85f, .74f, 0xFF7C5840.toInt())
            triangle(canvas, .72f, .39f, .72f, .68f, .88f, .68f, if (reference) Color.WHITE else 0xFFBFCFE8.toInt())
            rect(canvas, .70f, .68f, .73f, .82f, 0xFF795C44.toInt())
        }

        private fun drawGarden(canvas: Canvas, reference: Boolean) {
            fill(canvas, 0xFFB8DDED.toInt()); rect(canvas, 0f, .66f, 1f, 1f, 0xFF8FB783.toInt())
            rect(canvas, .25f, .67f, .47f, .80f, 0xFFB56B4E.toInt())
            rect(canvas, .34f, .45f, .37f, .69f, 0xFF47754F.toInt())
            for ((x, y) in listOf(.31f to .43f, .40f to .43f, .35f to .37f, .35f to .48f)) circle(canvas, x, y, .06f, 0xFFF3A6BA.toInt())
            circle(canvas, .355f, .43f, .028f, if (reference) 0xFFFFD15C.toInt() else 0xFF733F91.toInt())
            circle(canvas, .72f, .36f, .055f, 0xFF735BB5.toInt()); circle(canvas, .78f, .36f, .055f, if (reference) 0xFFFFB3CA.toInt() else 0xFF735BB5.toInt())
            rect(canvas, .57f, .69f, .72f, .82f, 0xFF3E8590.toInt())
            circle(canvas, .72f, .72f, .045f, 0xFF3E8590.toInt())
            if (reference) rect(canvas, .69f, .69f, .80f, .72f, 0xFF3E8590.toInt())
        }

        private fun drawCity(canvas: Canvas, reference: Boolean) {
            fill(canvas, 0xFFB8DAE8.toInt()); rect(canvas, 0f, .80f, 1f, 1f, 0xFF606B69.toInt())
            rect(canvas, .06f, .43f, .34f, .81f, 0xFFBE9C81.toInt())
            rect(canvas, .39f, .31f, .69f, .81f, 0xFF7F9EAA.toInt())
            rect(canvas, .73f, .48f, .96f, .81f, 0xFFD7B877.toInt())
            rect(canvas, .13f, .52f, .22f, .64f, if (reference) 0xFFFFE08A.toInt() else 0xFF385665.toInt())
            rect(canvas, .48f, .42f, .58f, .52f, 0xFFB6DCE7.toInt())
            circle(canvas, .78f, .39f, .055f, 0xFF434D4D.toInt())
            circle(canvas, .78f, .39f, .028f, if (reference) 0xFFE35C52.toInt() else 0xFF71C57D.toInt())
            circle(canvas, .53f, .20f, .10f, Color.WHITE)
            line(canvas, .53f, .20f, .53f, if (reference) .14f else .25f, 0xFF42504B.toInt(), .012f)
            line(canvas, .53f, .20f, .59f, .20f, 0xFF42504B.toInt(), .012f)
        }

        private fun drawSpace(canvas: Canvas, reference: Boolean) {
            fill(canvas, 0xFF17233D.toInt())
            listOf(.10f to .15f, .56f to .15f, .82f to .24f, .14f to .58f, .47f to .72f, .88f to .82f).forEachIndexed { index, p ->
                if (!(index == 2 && !reference)) circle(canvas, p.first, p.second, .018f, 0xFFFFF0B3.toInt())
            }
            circle(canvas, .30f, .40f, .19f, 0xFF6F82C4.toInt())
            if (reference) {
                paint.color = 0xFFD7B7E8.toInt(); paint.style = Paint.Style.STROKE; paint.strokeWidth = .025f
                canvas.drawOval(RectF(.08f, .35f, .52f, .46f), paint); paint.style = Paint.Style.FILL
            }
            triangle(canvas, .64f, .80f, .71f, .48f, .79f, .80f, 0xFFE7E9F2.toInt())
            triangle(canvas, .64f, .72f, .58f, .84f, .68f, .82f, 0xFFE46E5E.toInt())
            triangle(canvas, .75f, .82f, .83f, .84f, .78f, .70f, 0xFFE46E5E.toInt())
            circle(canvas, .71f, .65f, .035f, if (reference) 0xFF69C4D0.toInt() else 0xFFE3AE50.toInt())
        }

        private fun drawSnow(canvas: Canvas, reference: Boolean) {
            fill(canvas, 0xFFB8D3E2.toInt()); rect(canvas, 0f, .76f, 1f, 1f, 0xFFF4F6F3.toInt())
            triangle(canvas, .02f, .78f, .36f, .25f, .68f, .78f, 0xFF8299A6.toInt())
            triangle(canvas, .36f, .78f, .72f, .32f, 1f, .78f, 0xFF9AAEB7.toInt())
            rect(canvas, .59f, .48f, .90f, .80f, 0xFFAA7158.toInt())
            triangle(canvas, .55f, .49f, .75f, .30f, .94f, .49f, 0xFF6B4D49.toInt())
            rect(canvas, .70f, .57f, .80f, .67f, if (reference) 0xFFFFE59A.toInt() else 0xFF465E70.toInt())
            rect(canvas, .84f, .39f, .88f, .50f, 0xFF674C46.toInt())
            circle(canvas, .90f, .28f, .04f, Color.WHITE)
            if (reference) circle(canvas, .94f, .21f, .025f, Color.WHITE)
            circle(canvas, .30f, .68f, .14f, Color.WHITE); circle(canvas, .30f, .46f, .10f, Color.WHITE)
            rect(canvas, .20f, .58f, .40f, .63f, if (reference) 0xFFB64142.toInt() else 0xFF416AA4.toInt())
            circle(canvas, .30f, .45f, .014f, 0xFF273945.toInt()); circle(canvas, .30f, .50f, .014f, 0xFF273945.toInt())
        }

        private fun fill(canvas: Canvas, color: Int) = rect(canvas, 0f, 0f, 1f, 1f, color)
        private fun rect(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, color: Int) {
            paint.color = color; paint.style = Paint.Style.FILL
            canvas.drawRect(left, top, right, bottom, paint)
        }
        private fun circle(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int) {
            paint.color = color; paint.style = Paint.Style.FILL
            canvas.drawCircle(x, y, radius, paint)
        }
        private fun triangle(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float, color: Int) {
            paint.color = color; paint.style = Paint.Style.FILL
            val path = Path().apply { moveTo(x1, y1); lineTo(x2, y2); lineTo(x3, y3); close() }
            canvas.drawPath(path, paint)
        }
        private fun line(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float) {
            paint.color = color; paint.style = Paint.Style.STROKE; paint.strokeWidth = width
            canvas.drawLine(x1, y1, x2, y2, paint); paint.style = Paint.Style.FILL
        }

        private fun drawPanelTag(canvas: Canvas, left: Float, top: Float, tag: String) {
            paint.color = Color.argb(175, 18, 31, 26); paint.style = Paint.Style.FILL
            canvas.drawRoundRect(RectF(left + dp(8), top + dp(8), left + dp(42), top + dp(39)), dp(9).toFloat(), dp(9).toFloat(), paint)
            paint.color = Color.WHITE
            paint.textSize = dp((17f * PassengerDisplaySettings.textScale(this@SpotDifferenceActivity)).toInt()).toFloat()
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText(tag, left + dp(25).toFloat(), top + dp(30).toFloat(), paint)
            paint.textAlign = Paint.Align.LEFT
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action != MotionEvent.ACTION_UP || puzzleCompleted) return true
            val outer = dp(4).toFloat()
            val gap = dp(10).toFloat()
            val inset = dp(5).toFloat()
            val panelWidth = (width - outer * 2 - gap) / 2f
            val panelHeight = height - outer * 2
            val rightX = outer + panelWidth + gap
            if (event.x < rightX) {
                hintLabel.text = tr("Tap picture B to mark a difference.")
                return true
            }
            val x = (event.x - rightX - inset) / (panelWidth - inset * 2)
            val y = (event.y - outer - inset) / (panelHeight - inset * 2)
            val hit = currentVariant.differences.indices.filter { index ->
                val difference = currentVariant.differences[index]
                kotlin.math.abs(x - difference.x) < .14f && kotlin.math.abs(y - difference.y) < .14f
            }.minByOrNull { index ->
                val difference = currentVariant.differences[index]
                val dx = x - difference.x
                val dy = y - difference.y
                dx * dx + dy * dy
            }
            if (hit != null) markFound(hit) else hintLabel.text = tr("Not there yet. Try another spot or tap Hint.")
            return true
        }
    }

    private data class Difference(val x: Float, val y: Float, val hintEn: String, val hintEs: String)
    private data class PuzzleVariant(val id: String, val sceneEn: String, val sceneEs: String, val differences: List<Difference>)

    companion object {
        private const val DIFFERENCE_COUNT = 3
        private const val DISPLAY_REFRESH_INTERVAL_MS = 60_000L
        private const val PREF_RECENT_VARIANTS = "recent_spot_difference_variants"
        private const val STATE_VARIANT = "spot_variant"
        private const val STATE_FOUND = "spot_found"
        private const val STATE_STARTED = "spot_started"
        private const val STATE_PAUSED = "spot_paused"
        private const val STATE_PAUSED_DURATION = "spot_paused_duration"
        private const val STATE_COMPLETED = "spot_completed"
        private const val STATE_HINT = "spot_hint"
        private const val STATE_PENDING_PROMPT = "spot_pending_prompt"
        private const val STATE_PENDING_TIME = "spot_pending_time"
        private const val STATE_NEW_BEST = "spot_new_best"
        private const val STATE_NAME_DRAFT = "spot_name_draft"
        private const val PAGE = 0xFFF4F5EF.toInt()
        private const val INK = 0xFF1C312B.toInt()
        private const val MUTED = 0xFF7E8982.toInt()
        private const val GREEN = 0xFF345F4F.toInt()
        private const val SKY = 0xFFB9DAE8.toInt()
        private const val GRASS = 0xFF8FAF82.toInt()
        private const val TREE_TRUNK = 0xFF866044.toInt()
        private const val TREE_TOP = 0xFF527C5A.toInt()
        private const val HOUSE = 0xFFE5C99B.toInt()
        private const val ROOF = 0xFFAE6D53.toInt()
        private const val DOOR = 0xFF74513F.toInt()
        private const val SUN = 0xFFF1C75B.toInt()
        private const val ORANGE_SUN = 0xFFE98F5E.toInt()
        private val variants = listOf(
            PuzzleVariant("park", "a sunny park", "un parque soleado", listOf(
                Difference(.80f, .20f, "compare the sun", "compara el sol"),
                Difference(.30f, .45f, "look beside the tree", "mira junto al árbol"),
                Difference(.71f, .76f, "compare the house door", "compara la puerta de la casa"),
            )),
            PuzzleVariant("beach", "a beach with an umbrella and sailboat", "una playa con sombrilla y velero", listOf(
                Difference(.78f, .20f, "compare the sun", "compara el sol"),
                Difference(.30f, .42f, "compare the umbrella", "compara la sombrilla"),
                Difference(.78f, .60f, "look at the sailboat", "mira el velero"),
            )),
            PuzzleVariant("garden", "a garden with flowers and a watering can", "un jardín con flores y una regadera", listOf(
                Difference(.355f, .43f, "look at the flower center", "mira el centro de la flor"),
                Difference(.75f, .36f, "compare the butterfly", "compara la mariposa"),
                Difference(.75f, .71f, "look at the watering can", "mira la regadera"),
            )),
            PuzzleVariant("city", "a city street with buildings and a clock", "una calle con edificios y un reloj", listOf(
                Difference(.17f, .58f, "look at the lit building window", "mira la ventana iluminada"),
                Difference(.78f, .39f, "compare the traffic light", "compara el semáforo"),
                Difference(.53f, .20f, "look at the clock hands", "mira las manecillas del reloj"),
            )),
            PuzzleVariant("space", "a space scene with planets and a rocket", "una escena espacial con planetas y un cohete", listOf(
                Difference(.30f, .40f, "compare the planet ring", "compara el anillo del planeta"),
                Difference(.82f, .24f, "look for the missing star", "busca la estrella que falta"),
                Difference(.71f, .65f, "compare the rocket window", "compara la ventana del cohete"),
            )),
            PuzzleVariant("snow", "a snowy scene with a cabin and snowman", "una escena nevada con una cabaña y un muñeco de nieve", listOf(
                Difference(.92f, .24f, "look at the chimney smoke", "mira el humo de la chimenea"),
                Difference(.30f, .61f, "compare the snowman's scarf", "compara la bufanda del muñeco de nieve"),
                Difference(.75f, .62f, "look at the cabin window", "mira la ventana de la cabaña"),
            )),
        )
    }
}
