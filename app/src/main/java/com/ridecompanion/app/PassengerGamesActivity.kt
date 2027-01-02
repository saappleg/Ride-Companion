package com.ridecompanion.app

import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ScrollView
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.random.Random

class PassengerGamesActivity : Activity() {
    private val displayHandler = Handler(Looper.getMainLooper())
    private var displayRefreshActive = false
    private var lastRenderedNightMode: Boolean? = null
    private val displayRefresh = object : Runnable {
        override fun run() {
            if (!displayRefreshActive || isFinishing) return
            val nightMode = PassengerDisplaySettings.isNightMode(this@PassengerGamesActivity)
            PassengerDisplaySettings.applyBrightness(window, this@PassengerGamesActivity)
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
    private lateinit var mode: String
    private lateinit var questions: List<Question>
    private var draftField: EditText? = null
    private var submittedGuess = ""
    private lateinit var gameScroll: ScrollView
    private var loadingWorkbook = false
    private var workbookRequest = 0
    private val writeIn get() = selectedTopic == TOPIC_WRITE_IN
    private var selectedTopic = ""
    private var topicPickerVisible = false
    private lateinit var progressLabel: TextView
    private lateinit var scoreLabel: TextView
    private lateinit var questionLabel: TextView
    private lateinit var feedbackLabel: TextView
    private lateinit var answersPanel: LinearLayout
    private lateinit var sourceButton: Button
    private lateinit var questionCard: LinearLayout
    private lateinit var resultCard: LinearLayout
    private lateinit var nextButton: Button
    private var questionIndex = 0
    private var score = 0
    private var answered = false
    private var selectedAnswerIndex = -1
    private var elapsedBeforePause = 0L
    private var activeSince = 0L
    private var roundRecorded = false
    private var pendingScorePrompt = false
    private var resultVisible = false
    private var resultNewBest = false
    private var resultBestPoints = 0
    private var resultBestTotal = 0
    private var resultBestElapsed = 0
    private var resultDurationSeconds = 0
    private var resultPlayerName = "Guest"
    private var scoreNameDialog: AlertDialog? = null
    private var savedNameDraft: Bundle? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PassengerGameUi.prepare(this)
        passengerResetReceiver = registerPassengerResetReceiver(this)
        PassengerDisplaySettings.applyBrightness(window, this)
        mode = if (intent.getStringExtra(EXTRA_MODE) == MODE_BRAIN_BREAK) MODE_BRAIN_BREAK else MODE_TRIVIA
        selectedTopic = intent.getStringExtra(EXTRA_TOPIC).orEmpty()
        if (selectedTopic !in TRIVIA_TOPICS) selectedTopic = ""
        if (!restoreRound(savedInstanceState)) {
            if (mode == MODE_TRIVIA && selectedTopic.isBlank()) showTriviaPicker() else startRound()
        }
    }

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
        if (!roundRecorded && !topicPickerVisible && !loadingWorkbook && activeSince == 0L) activeSince = SystemClock.elapsedRealtime()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) PassengerGameUi.applyFullscreen(window)
    }

    override fun onPause() {
        displayRefreshActive = false
        displayHandler.removeCallbacks(displayRefresh)
        pauseRoundClock()
        super.onPause()
    }

    private fun startRound() {
        topicPickerVisible = false
        val spanish = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).getString("passenger_language", "en") == "es"
        if (mode == MODE_BRAIN_BREAK) selectedTopic = ""
        if (writeIn) {
            loadWriteInRound(spanish)
            return
        }
        val factBank = if (spanish) PassengerTriviaBank.factsSpanish else PassengerTriviaBank.factsEnglish
        val bank = when {
            mode == MODE_BRAIN_BREAK -> if (spanish) brainBreakQuestionsEs else brainBreakQuestions
            selectedTopic == PassengerTriviaBank.TOPIC_CLASSIC -> if (spanish) triviaQuestionsEs else triviaQuestions
            else -> factBank.filter { selectedTopic == PassengerTriviaBank.TOPIC_MIX || it.topic == selectedTopic }.map { item ->
                Question(item.prompt, item.answers, item.correctIndex, item.id, item.topic,
                    item.explanation, item.source, item.subject, item.sourceUrl)
            }
        }
        beginRound(chooseQuestions(bank, if (mode == MODE_BRAIN_BREAK) "recent_brain_break_ids" else "recent_trivia_ids"))
    }

    private fun loadWriteInRound(spanish: Boolean) {
        val request = ++workbookRequest
        loadingWorkbook = true
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(20), dp(20), dp(20))
            setBackgroundColor(PassengerDisplaySettings.backgroundColor(this@PassengerGamesActivity, PAGE))
        }
        val status = label("Opening the question book…", 20f, INK, bold = true).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        root.addView(status)
        root.addView(button("Choose another trivia round", quiet = true) {
            selectedTopic = ""
            showTriviaPicker()
        })
        setContentView(root)
        val app = applicationContext
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val languageCode = if (spanish) "es" else "en"
        val keyPrefix = if (spanish) "trivia_book_es" else "trivia_book"
        val seedKey = "${keyPrefix}_seed"
        val indexKey = "${keyPrefix}_index"
        val tailKey = "${keyPrefix}_tail"
        val seed = prefs.getLong(seedKey, Random.nextLong())
        val cursor = prefs.getInt(indexKey, 0)
        val tail = prefs.getStringSet(tailKey, emptySet()).orEmpty().toSet()
        Thread({
            val draw = TriviaAssetRepository.draw(app, languageCode, seed, cursor, tail, ROUND_LENGTH)
            runOnUiThread {
                if (request != workbookRequest) return@runOnUiThread
                loadingWorkbook = false
                if (isFinishing || isDestroyed || !writeIn || topicPickerVisible) return@runOnUiThread
                if (draw.questions.size < ROUND_LENGTH) {
                    status.text = labelText("The question book couldn’t be opened.")
                    return@runOnUiThread
                }
                prefs.edit().putLong(seedKey, draw.seed)
                    .putInt(indexKey, draw.nextIndex).putStringSet(tailKey, draw.tailIds).apply()
                beginRound(draw.questions.map { Question(it.prompt, listOf(it.answer), 0, it.id, it.topic) })
            }
        }, "trivia-book").start()
    }

    private fun beginRound(dealt: List<Question>) {
        questions = dealt
        questionIndex = 0
        score = 0
        answered = false
        selectedAnswerIndex = -1
        roundRecorded = false
        pendingScorePrompt = false
        resultVisible = false
        elapsedBeforePause = 0L
        activeSince = if (displayRefreshActive) SystemClock.elapsedRealtime() else 0L
        savedNameDraft = null
        buildScreen()
        showQuestion()
    }

    private fun restoreRound(state: Bundle?): Boolean {
        if (state == null || state.getString(STATE_MODE) != mode) return false
        selectedTopic = state.getString(STATE_TOPIC).orEmpty().takeIf { it in TRIVIA_TOPICS }.orEmpty()
        if (mode == MODE_TRIVIA && state.getBoolean(STATE_PICKER_VISIBLE, false)) {
            selectedTopic = ""
            showTriviaPicker()
            return true
        }
        var legacyRevealRound = false
        val restoredQuestions = runCatching {
            val json = JSONArray(state.getString(STATE_QUESTIONS).orEmpty())
            (0 until json.length()).map { index ->
                val row = json.getJSONObject(index)
                legacyRevealRound = legacyRevealRound || row.optBoolean("answerReveal", false)
                val answers = row.getJSONArray("answers")
                Question(
                    row.getString("prompt"),
                    (0 until answers.length()).map { answerIndex -> answers.getString(answerIndex) },
                    row.getInt("correctIndex"),
                    row.optString("id"),
                    row.optString("topic", PassengerTriviaBank.TOPIC_CLASSIC),
                    row.optString("explanation"),
                    row.optString("source"),
                    row.optString("subject"),
                    row.optString("sourceUrl"),
                )
            }
        }.getOrDefault(emptyList())
        if (restoredQuestions.size != ROUND_LENGTH || legacyRevealRound || restoredQuestions.any {
                (if (writeIn) it.answers.size != 1 else it.answers.size < 2) || it.correctIndex !in it.answers.indices
            }
        ) {
            return false
        }
        if (mode == MODE_TRIVIA && selectedTopic.isBlank()) selectedTopic = PassengerTriviaBank.TOPIC_CLASSIC
        questions = restoredQuestions
        questionIndex = state.getInt(STATE_INDEX, 0).coerceIn(0, questions.lastIndex)
        score = state.getInt(STATE_SCORE, 0).coerceIn(0, ROUND_LENGTH)
        elapsedBeforePause = state.getLong(STATE_ELAPSED, 0L).coerceAtLeast(0L)
        activeSince = 0L
        roundRecorded = state.getBoolean(STATE_RECORDED, false)
        pendingScorePrompt = state.getBoolean(STATE_PENDING_PROMPT, false)
        resultVisible = state.getBoolean(STATE_RESULT_VISIBLE, false)
        resultNewBest = state.getBoolean(STATE_NEW_BEST, false)
        resultBestPoints = state.getInt(STATE_BEST_POINTS, 0)
        resultBestTotal = state.getInt(STATE_BEST_TOTAL, ROUND_LENGTH)
        resultBestElapsed = state.getInt(STATE_BEST_ELAPSED, 0)
        resultDurationSeconds = state.getInt(STATE_DURATION, 0)
        resultPlayerName = state.getString(STATE_PLAYER_NAME).orEmpty().ifBlank { "Guest" }
        savedNameDraft = state.getBundle(STATE_NAME_DRAFT)
        val savedSelection = state.getInt(STATE_SELECTION, -1)
        buildScreen()
        if (resultVisible) {
            renderRecordedResults()
        } else {
            showQuestion()
            if (writeIn) {
                draftField?.setText(state.getString(STATE_GUESS).orEmpty())
                if (state.getBoolean(STATE_SUBMITTED)) submitGuess(state.getString(STATE_GUESS).orEmpty(), restore = true)
            } else if (savedSelection in questions[questionIndex].answers.indices) {
                chooseAnswer(savedSelection, restore = true)
            }
            if (pendingScorePrompt) promptForScoreName()
        }
        return true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        val questionJson = JSONArray()
        if (::questions.isInitialized && !loadingWorkbook && !topicPickerVisible) questions.forEach { question ->
            val answers = JSONArray()
            question.answers.forEach { answers.put(it) }
            questionJson.put(JSONObject()
                .put("id", question.id)
                .put("prompt", question.prompt)
                .put("answers", answers)
                .put("correctIndex", question.correctIndex)
                .put("topic", question.topic)
                .put("explanation", question.explanation)
                .put("source", question.source)
                .put("subject", question.subject)
                .put("sourceUrl", question.sourceUrl))
        }
        outState.putString(STATE_GUESS, if (answered) submittedGuess else draftField?.text?.toString())
        outState.putBoolean(STATE_SUBMITTED, answered)
        outState.putString(STATE_MODE, mode)
        outState.putString(STATE_TOPIC, selectedTopic)
        outState.putBoolean(STATE_PICKER_VISIBLE, topicPickerVisible)
        outState.putString(STATE_QUESTIONS, questionJson.toString())
        outState.putInt(STATE_INDEX, questionIndex)
        outState.putInt(STATE_SCORE, score)
        outState.putInt(STATE_SELECTION, selectedAnswerIndex)
        outState.putLong(STATE_ELAPSED, elapsedMillis())
        outState.putBundle(STATE_NAME_DRAFT, PassengerScoreNameDialog.captureDraft(scoreNameDialog))
        outState.putBoolean(STATE_RECORDED, roundRecorded)
        outState.putBoolean(STATE_PENDING_PROMPT, pendingScorePrompt)
        outState.putBoolean(STATE_RESULT_VISIBLE, resultVisible)
        outState.putBoolean(STATE_NEW_BEST, resultNewBest)
        outState.putInt(STATE_BEST_POINTS, resultBestPoints)
        outState.putInt(STATE_BEST_TOTAL, resultBestTotal)
        outState.putInt(STATE_BEST_ELAPSED, resultBestElapsed)
        outState.putInt(STATE_DURATION, resultDurationSeconds)
        outState.putString(STATE_PLAYER_NAME, resultPlayerName)
        super.onSaveInstanceState(outState)
    }

    private fun showTriviaPicker() {
        topicPickerVisible = true
        loadingWorkbook = false
        workbookRequest++
        val spanish = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
            .getString("passenger_language", "en") == "es"
        val facts = if (spanish) PassengerTriviaBank.factsSpanish else PassengerTriviaBank.factsEnglish
        val classicCount = if (spanish) triviaQuestionsEs.size else triviaQuestions.size
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(16), dp(22), dp(18))
            setBackgroundColor(PassengerDisplaySettings.backgroundColor(this@PassengerGamesActivity, PAGE))
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(label("Trivia for the ride", 13f, GREEN, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(button("High scores", quiet = true) {
            startActivity(android.content.Intent(this, PassengerLeaderboardActivity::class.java))
        })
        top.addView(button("Exit", quiet = true) { finish() })
        root.addView(top)

        val scroll = android.widget.ScrollView(this).apply { isFillViewport = true; clipToPadding = false }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, dp(4))
        }
        content.addView(label("Pick a trivia round", 26f, INK, bold = true))
        content.addView(label("Five questions. Learn the story behind each answer.", 15f, MUTED).apply {
            setPadding(0, dp(4), 0, dp(12))
        })
        content.addView(topicChoice(
            PassengerTriviaBank.TOPIC_MIX,
            "${facts.size} ${labelText("sourced questions")} · ${labelText("mixed topics")}",
        ) { selectedTopic = PassengerTriviaBank.TOPIC_MIX; startRound() }, LinearLayout.LayoutParams(-1, -2))

        val topicOptions = listOf(
            PassengerTriviaBank.TOPIC_SPACE to "Planets, moons and space missions",
            PassengerTriviaBank.TOPIC_NATURE to "Deep-sea creatures and animal senses",
            PassengerTriviaBank.TOPIC_PLACES to "Bridges, landmarks and national parks",
            PassengerTriviaBank.TOPIC_CULTURE to "Rare books, maps and early animation",
        )
        topicOptions.forEach { (topic, description) ->
            content.addView(topicChoice(topic, description) {
                selectedTopic = topic
                startRound()
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        }

        content.addView(label("Classic trivia", 12f, GREEN, bold = true).apply {
            setPadding(dp(2), dp(17), 0, dp(8))
        })
        content.addView(topicChoice(
            PassengerTriviaBank.TOPIC_CLASSIC,
            "$classicCount ${labelText("classic questions")} · ${labelText("broad general knowledge")}",
        ) { selectedTopic = PassengerTriviaBank.TOPIC_CLASSIC; startRound() }, LinearLayout.LayoutParams(-1, -2))
        content.addView(topicChoice(TOPIC_WRITE_IN, "Type your answer or pass. Five questions for practice.") {
            selectedTopic = TOPIC_WRITE_IN
            startRound()
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun topicChoice(title: String, detail: String, onClick: () -> Unit) = Button(this).apply {
        text = "${labelText(title)}\n${labelText(detail)}"
        setAllCaps(false)
        textSize = scaled(15f)
        setLineSpacing(dp(2).toFloat(), 1f)
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        val primary = title == PassengerTriviaBank.TOPIC_MIX
        RideButtonStyle.apply(this@PassengerGamesActivity, this,
            if (primary) RideButtonStyle.Variant.PRIMARY else RideButtonStyle.Variant.SECONDARY)
        minHeight = dp(60)
        setPadding(dp(16), dp(8), dp(16), dp(8))
        contentDescription = "${labelText(title)}. ${labelText(detail)}"
        setOnClickListener { onClick() }
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(20), dp(24), dp(24))
            setBackgroundColor(PassengerDisplaySettings.backgroundColor(this@PassengerGamesActivity, PAGE))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = labelText("RIDE COMPANION  ·  ${if (mode == MODE_BRAIN_BREAK) "BRAIN BREAK" else "RIDE TRIVIA"}")
            textSize = scaled(12f)
            letterSpacing = .08f
            setTextColor(PassengerDisplaySettings.textColor(this@PassengerGamesActivity, GREEN))
            setTypeface(typeface, Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(button("Exit", quiet = true) { finish() })
        root.addView(header)

        questionCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
            background = cardBackground(Color.WHITE, LINE)
        }
        val status = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        progressLabel = label("QUESTION", 12f, GREEN, bold = true)
        status.addView(progressLabel, LinearLayout.LayoutParams(0, -2, 1f))
        scoreLabel = label("SCORE 0", 12f, MUTED, bold = true)
        status.addView(scoreLabel)
        questionCard.addView(status)

        questionLabel = label("", 24f, INK, bold = true).apply { setPadding(0, dp(19), 0, dp(16)) }
        questionCard.addView(questionLabel)
        answersPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        questionCard.addView(answersPanel)
        feedbackLabel = label("Choose an answer to continue.", 15f, MUTED).apply { setPadding(0, dp(13), 0, 0) }
        questionCard.addView(feedbackLabel)
        sourceButton = button("Question source", quiet = true) {
            val question = questions[questionIndex]
            AlertDialog.Builder(this).setTitle(labelText(question.source))
                .setMessage(question.sourceUrl)
                .setPositiveButton(android.R.string.ok, null).show().also { dialog ->
                    dialog.window?.let(PassengerGameUi::applyFullscreen)
                }
        }
        questionCard.addView(sourceButton)
        nextButton = button("Next question") { advance() }.apply { visibility = View.GONE }
        resultCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(35), dp(24), dp(35))
            background = cardBackground(Color.WHITE, LINE)
            visibility = View.GONE
        }
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(questionCard, LinearLayout.LayoutParams(-1, -2))
        body.addView(resultCard, LinearLayout.LayoutParams(-1, -2))
        gameScroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            addView(body)
        }
        root.addView(gameScroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(nextButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        setContentView(root)
    }

    private fun showQuestion() {
        val question = questions[questionIndex]
        answered = false
        selectedAnswerIndex = -1
        draftField = null
        submittedGuess = ""
        val spanish = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).getString("passenger_language", "en") == "es"
        progressLabel.text = if (mode == MODE_BRAIN_BREAK) {
            if (spanish) "PREGUNTA ${questionIndex + 1} DE $ROUND_LENGTH" else "QUESTION ${questionIndex + 1} OF $ROUND_LENGTH"
        } else {
            "${labelText(question.topic)}  ·  ${questionIndex + 1}/$ROUND_LENGTH"
        }
        scoreLabel.text = "${labelText("SCORE")} $score"
        questionLabel.text = question.prompt
        feedbackLabel.text = labelText("Choose an answer to continue.")
        feedbackLabel.setTextColor(color(MUTED))
        sourceButton.visibility = View.GONE
        nextButton.text = labelText("Next question")
        nextButton.visibility = View.GONE
        answersPanel.removeAllViews()
        answersPanel.visibility = View.VISIBLE
        gameScroll.post { gameScroll.scrollTo(0, 0) }
        if (writeIn) {
            feedbackLabel.text = ""
            addGuessField()
            questionLabel.announceForAccessibility("${progressLabel.text}. ${question.prompt}")
            return
        }
        question.answers.forEachIndexed { answerIndex, answer ->
            val answerButton = button("${answerIndex + 1}.  $answer", quiet = true) {
                chooseAnswer(answerIndex)
            }.apply {
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                setPadding(dp(18), dp(12), dp(16), dp(12))
                minHeight = dp(64)
                textSize = scaled(17f)
                setSingleLine(false)
                setLineSpacing(dp(2).toFloat(), 1f)
                contentDescription = "${answerIndex + 1}. $answer"
                tag = answerIndex
            }
            answersPanel.addView(answerButton, LinearLayout.LayoutParams(-1, -2).apply {
                if (answerIndex > 0) topMargin = dp(6)
            })
        }
        questionLabel.announceForAccessibility("${progressLabel.text}. ${question.prompt}")
    }

    private fun addGuessField() {
        val field = EditText(this).apply {
            setSingleLine(true)
            filters = arrayOf(android.text.InputFilter.LengthFilter(240))
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE or android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            hint = labelText("Your answer")
            textSize = scaled(18f)
            minHeight = dp(56)
            setPadding(dp(14), dp(6), dp(14), dp(6))
            PassengerDisplaySettings.styleTextInput(this@PassengerGamesActivity, this)
            setOnEditorActionListener { _, action, _ ->
                if (action == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                    checkGuess()
                    true
                } else false
            }
        }
        draftField = field
        answersPanel.addView(field)
        answersPanel.addView(button("Check answer") { checkGuess() })
        answersPanel.addView(button("Pass", quiet = true) { submitGuess("") })
    }

    private fun checkGuess() {
        val field = draftField ?: return
        val guess = field.text.toString().trim()
        if (guess.none(Char::isLetterOrDigit)) {
            field.error = labelText("Enter an answer or tap Pass.")
        } else submitGuess(guess)
    }

    private fun submitGuess(guess: String, restore: Boolean = false) {
        if (answered) return
        answered = true
        submittedGuess = guess
        val answer = questions[questionIndex].answers.single()
        val correct = guess.isNotBlank() && TriviaAssetRepository.matches(guess, answer)
        if (correct && !restore) score++
        draftField?.let {
            (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
                .hideSoftInputFromWindow(it.windowToken, 0)
        }
        draftField = null
        answersPanel.removeAllViews()
        val verdict = when {
            correct -> labelText("That’s right!")
            guess.isEmpty() -> labelText("Passed.")
            else -> "${labelText("Your answer")}: $guess"
        }
        finishAnswer("$verdict\n${labelText("Answer in the book")}: $answer", correct)
    }

    private fun chooseAnswer(index: Int, restore: Boolean = false) {
        if (answered) return
        answered = true
        selectedAnswerIndex = index
        val question = questions[questionIndex]
        val isCorrect = index == question.correctIndex
        if (isCorrect && !restore) score++
        for (choiceIndex in 0 until answersPanel.childCount) {
            val answer = answersPanel.getChildAt(choiceIndex) as? Button ?: continue
            val answerIndex = answer.tag as? Int ?: continue
            answer.isEnabled = false
            val answerFill = when {
                answerIndex == question.correctIndex -> SOFT_GREEN
                answerIndex == index -> SOFT_RED
                else -> Color.WHITE
            }
            if (answerIndex == question.correctIndex || answerIndex == index) {
                val marker = labelText(if (answerIndex == question.correctIndex) "Correct answer" else "Your choice")
                answer.text = "$marker · ${question.answers[answerIndex]}"
                answer.contentDescription = answer.text
            }
            answer.background = RideButtonStyle.surface(this, answerFill, LINE, 18)
            answer.setTextColor(color(if (answerIndex == question.correctIndex) GREEN else INK))
        }
        val correctAnswer = question.answers[question.correctIndex]
        val verdict = if (isCorrect) "${labelText("That’s right!")} $correctAnswer"
            else "${labelText("Your choice")}: ${question.answers[index]}. ${labelText("The answer is")} $correctAnswer."
        val feedback = if (question.explanation.isBlank()) verdict else
            "$verdict\n\n${question.explanation}\n${labelText("Source:")} ${labelText(question.source)}"
        sourceButton.visibility = if (question.sourceUrl.isNotBlank()) View.VISIBLE else View.GONE
        finishAnswer(feedback, isCorrect)
    }

    private fun finishAnswer(feedback: String, isCorrect: Boolean) {
        scoreLabel.text = "${labelText("SCORE")} $score"
        feedbackLabel.text = feedback
        feedbackLabel.setTextColor(color(if (isCorrect) GREEN else MUTED))
        nextButton.text = labelText(if (questionIndex == questions.lastIndex) "See score" else "Next question")
        nextButton.visibility = View.VISIBLE
        nextButton.requestFocus()
        feedbackLabel.announceForAccessibility("$feedback. ${scoreLabel.text}")
        gameScroll.post { gameScroll.smoothScrollTo(0, questionCard.bottom) }
    }

    private fun advance() {
        if (roundRecorded) return
        if (!answered) return
        if (questionIndex < questions.lastIndex) {
            questionIndex++
            showQuestion()
        } else showResults()
    }

    private fun showResults() {
        if (roundRecorded) return
        roundRecorded = true
        pauseRoundClock()
        val durationSeconds = (elapsedBeforePause / 1_000L).toInt().coerceAtLeast(0)
        resultDurationSeconds = durationSeconds
        if (writeIn) {
            resultVisible = true
            renderRecordedResults()
            return
        }
        val game = if (mode == MODE_BRAIN_BREAK) PassengerLeaderboard.BRAIN_BREAK else PassengerLeaderboard.TRIVIA
        if (PassengerLeaderboard.wouldQualify(this, game, score, ROUND_LENGTH, durationSeconds)) {
            pendingScorePrompt = true
            promptForScoreName()
        } else {
            showRecordedResults(game, durationSeconds, "Guest")
        }
    }

    private fun promptForScoreName() {
        val game = if (mode == MODE_BRAIN_BREAK) PassengerLeaderboard.BRAIN_BREAK else PassengerLeaderboard.TRIVIA
        scoreNameDialog = PassengerScoreNameDialog.show(this, savedNameDraft) { name ->
            if (!pendingScorePrompt || resultVisible) return@show
            pendingScorePrompt = false
            showRecordedResults(game, resultDurationSeconds, name)
        }
        savedNameDraft = null
    }

    private fun showRecordedResults(game: String, durationSeconds: Int, playerName: String) {
        if (resultVisible || isFinishing || isDestroyed) return
        val result = PassengerLeaderboard.record(this, game, score, ROUND_LENGTH, durationSeconds, playerName)
        resultVisible = true
        resultNewBest = result.isNewBest
        resultBestPoints = result.best.points
        resultBestTotal = result.best.total
        resultBestElapsed = result.best.elapsedSeconds
        resultDurationSeconds = durationSeconds
        resultPlayerName = playerName
        renderRecordedResults()
    }

    private fun renderRecordedResults() {
        nextButton.visibility = View.GONE
        questionCard.visibility = View.GONE
        gameScroll.post { gameScroll.scrollTo(0, 0) }
        resultCard.removeAllViews()
        resultCard.visibility = View.VISIBLE
        resultCard.addView(label(if (writeIn) "PRACTICE SCORE" else "YOUR RIDE SCORE", 12f, GREEN, bold = true))
        resultCard.addView(label("$score / $ROUND_LENGTH", 40f, INK, bold = true).apply {
            setPadding(0, dp(10), 0, dp(7))
        })
        resultCard.addView(label(resultMessage(), 15f, MUTED))
        if (!writeIn) resultCard.addView(label(
            if (resultNewBest) "New high score!"
            else "${labelText("Top ride score: ")}$resultBestPoints/$resultBestTotal · ${formatTime(resultBestElapsed)}",
            14f,
            GREEN,
            bold = true,
        ).apply { setPadding(0, dp(11), 0, 0) })
        if (!writeIn) resultCard.addView(button("High scores", quiet = true) {
            startActivity(android.content.Intent(this, PassengerLeaderboardActivity::class.java))
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(15) })
        resultCard.addView(button("Play again") { startRound() }, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(8)
        })
        if (mode == MODE_TRIVIA) {
            resultCard.addView(button("Choose another trivia round", quiet = true) {
                selectedTopic = ""
                showTriviaPicker()
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        }
        resultCard.addView(button("Back to ride", quiet = true) { finish() }, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(8)
        })
    }

    private fun resultMessage(): String = labelText(when (score) {
        ROUND_LENGTH -> "Perfect round!"
        in 3 until ROUND_LENGTH -> "Nice run. Want another?"
        else -> "Thanks for playing. Try another round?"
    })

    private fun chooseQuestions(bank: List<Question>, historyKey: String): List<Question> {
        val prefs = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val recent = prefs.getStringSet(historyKey, emptySet()).orEmpty().toMutableSet()
        val pool = bank.shuffled()
        val chosen = mutableListOf<Question>()
        fun drawFrom(candidates: List<Question>) {
            while (chosen.size < ROUND_LENGTH) {
                val eligible = candidates.filter { question ->
                    chosen.none { it.id == question.id || (question.subject.isNotEmpty() && it.subject == question.subject) }
                }
                val next = eligible.minByOrNull { question -> chosen.count { it.topic == question.topic } } ?: break
                chosen += next
            }
        }
        val unseen = pool.filter { it.id !in recent }
        drawFrom(unseen)
        recent.addAll(chosen.map { it.id })
        if (chosen.size < ROUND_LENGTH) {
            val consumed = chosen.size
            // At the end of a cycle, preserve unseen related clues for the next
            // round. Use a different subject to fill the remaining seats.
            if (chosen.size == unseen.size) recent.removeAll(pool.map { it.id }.toSet())
            drawFrom(pool)
            recent.addAll(chosen.drop(consumed).map { it.id })
        }
        prefs.edit().putStringSet(historyKey, recent).apply()
        return chosen.map { question ->
            val correctAnswer = question.answers[question.correctIndex]
            val shuffledAnswers = question.answers.shuffled()
            question.copy(answers = shuffledAnswers, correctIndex = shuffledAnswers.indexOf(correctAnswer))
        }
    }

    private fun formatTime(seconds: Int) = String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)

    private fun label(value: String, size: Float, tint: Int, bold: Boolean = false) = TextView(this).apply {
        text = labelText(value)
        textSize = scaled(size)
        setTextColor(color(tint))
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun button(value: String, quiet: Boolean = false, onClick: () -> Unit) = Button(this).apply {
        text = labelText(value)
        setAllCaps(false)
        textSize = scaled(15f)
        RideButtonStyle.apply(this@PassengerGamesActivity, this, if (quiet) RideButtonStyle.Variant.SECONDARY else RideButtonStyle.Variant.PRIMARY)
        setOnClickListener { onClick() }
    }

    private fun cardBackground(fill: Int, stroke: Int) = GradientDrawable().apply {
        setColor(PassengerDisplaySettings.backgroundColor(this@PassengerGamesActivity, fill))
        cornerRadius = dp(22).toFloat()
        setStroke(dp(1), PassengerDisplaySettings.backgroundColor(this@PassengerGamesActivity, stroke))
    }

    private fun color(value: Int) = PassengerDisplaySettings.textColor(this, value)
    private fun labelText(value: String) = PassengerStrings.translate(this, value)

    private fun scaled(size: Float) = size * PassengerDisplaySettings.textScale(this)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun elapsedMillis(): Long = elapsedBeforePause +
        if (activeSince == 0L) 0L else (SystemClock.elapsedRealtime() - activeSince).coerceAtLeast(0L)

    private fun pauseRoundClock() {
        elapsedBeforePause = elapsedMillis()
        activeSince = 0L
    }

    override fun onDestroy() {
        displayHandler.removeCallbacksAndMessages(null)
        scoreNameDialog?.dismiss()
        scoreNameDialog = null
        passengerResetReceiver?.let { runCatching { unregisterReceiver(it) } }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_MODE = "game_mode"
        const val EXTRA_TOPIC = "game_topic"
        const val MODE_TRIVIA = "trivia"
        const val MODE_BRAIN_BREAK = "brain_break"
        private const val TOPIC_WRITE_IN = "Write-in challenge"
        private val TRIVIA_TOPICS = setOf(
            TOPIC_WRITE_IN,
            PassengerTriviaBank.TOPIC_MIX,
            PassengerTriviaBank.TOPIC_SPACE,
            PassengerTriviaBank.TOPIC_NATURE,
            PassengerTriviaBank.TOPIC_PLACES,
            PassengerTriviaBank.TOPIC_CULTURE,
            PassengerTriviaBank.TOPIC_CLASSIC,
        )
        private const val ROUND_LENGTH = 5
        private const val STATE_GUESS = "trivia_written_guess"
        private const val STATE_SUBMITTED = "trivia_guess_submitted"
        private const val DISPLAY_REFRESH_INTERVAL_MS = 60_000L
        private const val STATE_MODE = "passenger_game_mode"
        private const val STATE_TOPIC = "passenger_game_topic"
        private const val STATE_PICKER_VISIBLE = "passenger_game_topic_picker_visible"
        private const val STATE_QUESTIONS = "passenger_game_questions"
        private const val STATE_INDEX = "passenger_game_index"
        private const val STATE_SCORE = "passenger_game_score"
        private const val STATE_SELECTION = "passenger_game_selection"
        private const val STATE_ELAPSED = "passenger_game_elapsed"
        private const val STATE_NAME_DRAFT = "passenger_game_name_draft"
        private const val STATE_RECORDED = "passenger_game_recorded"
        private const val STATE_PENDING_PROMPT = "passenger_game_pending_prompt"
        private const val STATE_RESULT_VISIBLE = "passenger_game_result_visible"
        private const val STATE_NEW_BEST = "passenger_game_new_best"
        private const val STATE_BEST_POINTS = "passenger_game_best_points"
        private const val STATE_BEST_TOTAL = "passenger_game_best_total"
        private const val STATE_BEST_ELAPSED = "passenger_game_best_elapsed"
        private const val STATE_DURATION = "passenger_game_duration"
        private const val STATE_PLAYER_NAME = "passenger_game_player_name"
        private const val PAGE = 0xFFF4F5EF.toInt()
        private const val INK = 0xFF1C312B.toInt()
        private const val MUTED = 0xFF7E8982.toInt()
        private const val GREEN = 0xFF345F4F.toInt()
        private const val SOFT_GREEN = 0xFFE7F0E8.toInt()
        private const val SOFT_RED = 0xFFF5E7E5.toInt()
        private const val LINE = 0xFFE7EBE4.toInt()

        private data class Question(
            val prompt: String,
            val answers: List<String>,
            val correctIndex: Int,
            val id: String = prompt,
            val topic: String = PassengerTriviaBank.TOPIC_CLASSIC,
            val explanation: String = "",
            val source: String = "",
            val subject: String = "",
            val sourceUrl: String = "",
        )

        private val triviaQuestions = (listOf(
            Question("Which is the largest ocean on Earth?", listOf("Atlantic", "Pacific", "Indian", "Arctic"), 1),
            Question("Which planet is often called the Red Planet?", listOf("Mars", "Venus", "Jupiter", "Mercury"), 0),
            Question("What gas do plants take in from the air?", listOf("Oxygen", "Helium", "Carbon dioxide", "Hydrogen"), 2),
            Question("How many sides does a hexagon have?", listOf("Five", "Six", "Seven", "Eight"), 1),
            Question("Which instrument has keys and pedals?", listOf("Piano", "Violin", "Flute", "Drum"), 0),
            Question("What is the chemical formula for water?", listOf("CO₂", "NaCl", "H₂O", "O₂"), 2),
            Question("Which animal is the largest living mammal?", listOf("African elephant", "Blue whale", "Giraffe", "Polar bear"), 1),
            Question("Which planet is famous for its visible rings?", listOf("Earth", "Saturn", "Mars", "Venus"), 1),
            Question("How many minutes are in one hour?", listOf("30", "45", "60", "90"), 2),
            Question("Which season comes after spring in the Northern Hemisphere?", listOf("Winter", "Summer", "Autumn", "Monsoon"), 1),
            Question("Which continent has the most countries?", listOf("Asia", "Europe", "Africa", "South America"), 2),
            Question("What is the capital of Japan?", listOf("Kyoto", "Tokyo", "Osaka", "Sapporo"), 1),
            Question("Which language is primarily spoken in Brazil?", listOf("Spanish", "Portuguese", "French", "Italian"), 1),
            Question("What is the largest hot desert in the world?", listOf("Gobi", "Sahara", "Mojave", "Kalahari"), 1),
            Question("Which river flows through London?", listOf("Seine", "Thames", "Danube", "Tiber"), 1),
            Question("What is the capital of New Zealand?", listOf("Auckland", "Wellington", "Christchurch", "Hamilton"), 1),
            Question("Which ocean borders California?", listOf("Atlantic", "Indian", "Pacific", "Arctic"), 2),
            Question("What is 9 × 7?", listOf("56", "63", "72", "79"), 1),
            Question("How many degrees are in a right angle?", listOf("45", "90", "180", "360"), 1),
            Question("How many meters are in a kilometer?", listOf("100", "500", "1,000", "10,000"), 2),
            Question("How many months are in a year?", listOf("10", "11", "12", "13"), 2),
            Question("How many days are in a leap year?", listOf("364", "365", "366", "367"), 2),
            Question("At what Celsius temperature does water freeze?", listOf("0°", "10°", "32°", "100°"), 0),
            Question("At sea level, about what Celsius temperature does water boil?", listOf("50°", "90°", "100°", "120°"), 2),
            Question("Which organ pumps blood around the body?", listOf("Lungs", "Heart", "Stomach", "Kidneys"), 1),
            Question("About how many bones are in an adult human body?", listOf("106", "206", "306", "406"), 1),
            Question("What is the largest organ of the human body?", listOf("Liver", "Skin", "Lungs", "Brain"), 1),
            Question("What is a young frog called?", listOf("Larva", "Tadpole", "Fry", "Hatchling"), 1),
            Question("What is a group of lions called?", listOf("A pack", "A pride", "A flock", "A school"), 1),
            Question("How many hearts does an octopus have?", listOf("One", "Two", "Three", "Four"), 2),
            Question("Which mammal lays eggs?", listOf("Platypus", "Dolphin", "Koala", "Elephant"), 0),
            Question("What do honeybees gather from flowers to make honey?", listOf("Nectar", "Pebbles", "Leaves", "Bark"), 0),
            Question("Which instrument is played with a bow and has strings?", listOf("Trumpet", "Violin", "Flute", "Drum"), 1),
            Question("Who painted The Starry Night?", listOf("Claude Monet", "Vincent van Gogh", "Pablo Picasso", "Georgia O’Keeffe"), 1),
            Question("Who wrote Charlotte’s Web?", listOf("E. B. White", "Roald Dahl", "Judy Blume", "Dr. Seuss"), 0),
            Question("Who created the character Sherlock Holmes?", listOf("Agatha Christie", "Arthur Conan Doyle", "Charles Dickens", "Mark Twain"), 1),
            Question("In Greek mythology, who was the god of the sea?", listOf("Apollo", "Hermes", "Poseidon", "Ares"), 2),
            Question("In which country did the ancient Olympic Games begin?", listOf("Italy", "Greece", "Egypt", "Turkey"), 1),
            Question("The Great Pyramid of Giza is in which country?", listOf("Egypt", "Mexico", "India", "Jordan"), 0),
            Question("The Statue of Liberty was a gift from which country?", listOf("Canada", "France", "Spain", "Ireland"), 1),
            Question("The Taj Mahal is in which country?", listOf("Pakistan", "India", "Nepal", "Bangladesh"), 1),
            Question("What is Earth’s natural satellite?", listOf("Mars", "The Moon", "The Sun", "Venus"), 1),
            Question("A light-year measures what?", listOf("Time", "Distance", "Brightness", "Speed"), 1),
            Question("What kind of object is the Sun?", listOf("A planet", "A star", "A moon", "An asteroid"), 1),
            Question("Which planet is closest to the Sun?", listOf("Venus", "Earth", "Mercury", "Mars"), 2),
            Question("What is the name of the galaxy that contains our Solar System?", listOf("Andromeda", "Milky Way", "Whirlpool", "Sombrero"), 1),
            Question("What is the change from liquid water to water vapor called?", listOf("Freezing", "Condensation", "Evaporation", "Melting"), 2),
            Question("What is the chemical symbol for gold?", listOf("Ag", "Au", "Go", "Gd"), 1),
            Question("Which tool is used to measure temperature?", listOf("Compass", "Thermometer", "Barometer", "Ruler"), 1),
            Question("How many colors are traditionally named in a rainbow?", listOf("Five", "Six", "Seven", "Eight"), 2),
            Question("When mixing red and blue paint, which color is usually made?", listOf("Green", "Purple", "Orange", "Brown"), 1),
            Question("How many players from one soccer team are on the field at a time?", listOf("7", "9", "11", "13"), 2),
            Question("How many players from one basketball team are on court at a time?", listOf("4", "5", "6", "7"), 1),
            Question("In tennis, what word means a score of zero?", listOf("Nil", "Love", "Blank", "Duck"), 1),
            Question("How many chess pieces does each player start with?", listOf("12", "14", "16", "18"), 2),
            Question("How many rings appear in the Olympic symbol?", listOf("Four", "Five", "Six", "Seven"), 1),
            Question("Which sport uses a puck?", listOf("Baseball", "Ice hockey", "Tennis", "Rugby"), 1),
            Question("What is a young dog called?", listOf("Kitten", "Puppy", "Calf", "Foal"), 1),
            Question("What is the main ingredient in traditional guacamole?", listOf("Avocado", "Cucumber", "Peas", "Zucchini"), 0),
            Question("What kind of animal is a monarch?", listOf("Moth", "Butterfly", "Beetle", "Dragonfly"), 1),
        ) + PassengerTriviaBank.english.map { Question(it.prompt, it.answers, it.correctIndex) })
            .mapIndexed { index, question -> question.copy(id = "trivia_$index", topic = PassengerTriviaBank.TOPIC_CLASSIC) }

        private val coreBrainBreakQuestions = listOf(
            Question("Which word reads the same backward and forward?", listOf("LEVEL", "TABLE", "PHONE", "MUSIC"), 0),
            Question("What number completes the pattern: 3, 6, 9, 12, …?", listOf("13", "14", "15", "18"), 2),
            Question("Which one does not belong with the shapes?", listOf("Circle", "Square", "Triangle", "Blue"), 3),
            Question("What has keys but cannot open a door?", listOf("A piano", "A map", "A book", "A clock"), 0),
            Question("Which word rhymes with “light”?", listOf("Pool", "Kite", "Book", "Car"), 1),
            Question("A dozen means how many?", listOf("10", "12", "20", "24"), 1),
            Question("Which is a weekday?", listOf("Tuesday", "January", "Summer", "Noon"), 0),
            Question("Which shape has three sides?", listOf("Circle", "Square", "Triangle", "Oval"), 2),
            Question("If you take one apple from a group of four, how many did you take?", listOf("One", "Two", "Three", "Four"), 0),
            Question("Which item is usually used to tell time?", listOf("A clock", "A pillow", "A plate", "A shoe"), 0),
        ).mapIndexed { index, question -> question.copy(id = "brain_$index") }

        private data class BilingualBrainBreak(
            val promptEn: String,
            val answersEn: List<String>,
            val correctIndex: Int,
            val promptEs: String,
            val answersEs: List<String>,
        )

        private val extraBrainBreakQuestions = listOf(
            BilingualBrainBreak("What is half of 18?", listOf("8", "9", "10", "12"), 1, "¿Cuál es la mitad de 18?", listOf("8", "9", "10", "12")),
            BilingualBrainBreak("What is 25 + 17?", listOf("32", "40", "42", "52"), 2, "¿Cuánto es 25 + 17?", listOf("32", "40", "42", "52")),
            BilingualBrainBreak("What is 7 × 8?", listOf("48", "54", "56", "64"), 2, "¿Cuánto es 7 × 8?", listOf("48", "54", "56", "64")),
            BilingualBrainBreak("What is one quarter of 20?", listOf("4", "5", "10", "15"), 1, "¿Cuánto es un cuarto de 20?", listOf("4", "5", "10", "15")),
            BilingualBrainBreak("Three friends share 12 cookies equally. How many does each get?", listOf("3", "4", "6", "9"), 1, "Tres amigos comparten 12 galletas por igual. ¿Cuántas recibe cada uno?", listOf("3", "4", "6", "9")),
            BilingualBrainBreak("It is 9:45. What time will it be in 15 minutes?", listOf("9:50", "10:00", "10:15", "10:30"), 1, "Son las 9:45. ¿Qué hora será en 15 minutos?", listOf("9:50", "10:00", "10:15", "10:30")),
            BilingualBrainBreak("What is 20% of 50?", listOf("5", "10", "20", "25"), 1, "¿Cuánto es el 20 % de 50?", listOf("5", "10", "20", "25")),
            BilingualBrainBreak("What number comes next: 2, 5, 8, 11, …?", listOf("12", "13", "14", "15"), 2, "¿Qué número sigue: 2, 5, 8, 11…?", listOf("12", "13", "14", "15")),
            BilingualBrainBreak("What number comes next: 1, 4, 9, 16, …?", listOf("20", "24", "25", "36"), 2, "¿Qué número sigue: 1, 4, 9, 16…?", listOf("20", "24", "25", "36")),
            BilingualBrainBreak("What number comes next: 3, 5, 8, 12, 17, …?", listOf("21", "22", "23", "24"), 2, "¿Qué número sigue: 3, 5, 8, 12, 17…?", listOf("21", "22", "23", "24")),
            BilingualBrainBreak("What number comes next: 2, 3, 5, 8, 13, …?", listOf("18", "20", "21", "26"), 2, "¿Qué número sigue: 2, 3, 5, 8, 13…?", listOf("18", "20", "21", "26")),
            BilingualBrainBreak("What number comes next: 10, 8, 6, 4, …?", listOf("0", "1", "2", "3"), 2, "¿Qué número sigue: 10, 8, 6, 4…?", listOf("0", "1", "2", "3")),
            BilingualBrainBreak("What number comes next: 1, 2, 4, 8, …?", listOf("10", "12", "14", "16"), 3, "¿Qué número sigue: 1, 2, 4, 8…?", listOf("10", "12", "14", "16")),
            BilingualBrainBreak("What number comes next: 2, 4, 6, 8, …?", listOf("9", "10", "11", "12"), 1, "¿Qué número sigue: 2, 4, 6, 8…?", listOf("9", "10", "11", "12")),
            BilingualBrainBreak("A kilogram of cotton and a kilogram of rice are placed on a scale. Which weighs more?", listOf("Cotton", "Rice", "They weigh the same", "It depends on the bag"), 2, "Pones un kilo de algodón y un kilo de arroz en una balanza. ¿Cuál pesa más?", listOf("El algodón", "El arroz", "Pesan lo mismo", "Depende de la bolsa")),
            BilingualBrainBreak("You take two marbles from a group of five. How many marbles are you holding?", listOf("Two", "Three", "Five", "Seven"), 0, "Tomas dos canicas de un grupo de cinco. ¿Cuántas tienes en la mano?", listOf("Dos", "Tres", "Cinco", "Siete")),
            BilingualBrainBreak("Four cats sit in the four corners of a room. Each cat can see the other three. How many cats are there?", listOf("3", "4", "8", "12"), 1, "Hay cuatro gatos, uno en cada esquina de una habitación. Cada gato ve a los otros tres. ¿Cuántos gatos hay?", listOf("3", "4", "8", "12")),
            BilingualBrainBreak("Three cats each catch one mouse in three minutes. At that pace, how long does one cat take to catch one mouse?", listOf("1 minute", "2 minutes", "3 minutes", "9 minutes"), 2, "Tres gatos atrapan un ratón cada uno en tres minutos. A ese ritmo, ¿cuánto tarda un gato en atrapar un ratón?", listOf("1 minuto", "2 minutos", "3 minutos", "9 minutos")),
            BilingualBrainBreak("How many months have at least 28 days?", listOf("1", "2", "11", "12"), 3, "¿Cuántos meses tienen al menos 28 días?", listOf("1", "2", "11", "12")),
            BilingualBrainBreak("A clock shows exactly 3:00. What is the smaller angle between its hands?", listOf("45°", "90°", "120°", "180°"), 1, "Un reloj marca exactamente las 3:00. ¿Cuál es el ángulo menor entre sus manecillas?", listOf("45°", "90°", "120°", "180°")),
            BilingualBrainBreak("What gets wetter while it dries something else?", listOf("A towel", "A candle", "A mirror", "A book"), 0, "¿Qué se moja más mientras seca otra cosa?", listOf("Una toalla", "Una vela", "Un espejo", "Un libro")),
            BilingualBrainBreak("What has a face and hands but no arms or legs?", listOf("A clock", "A doll", "A chair", "A cloud"), 0, "¿Qué tiene cara y manecillas, pero no brazos ni piernas?", listOf("Un reloj", "Una muñeca", "Una silla", "Una nube")),
            BilingualBrainBreak("What has a neck but no head?", listOf("A bottle", "A scarf", "A tree", "A shoe"), 0, "¿Qué tiene cuello, pero no cabeza?", listOf("Una botella", "Una bufanda", "Un árbol", "Un zapato")),
            BilingualBrainBreak("What has one eye but cannot see?", listOf("A needle", "A camera", "A storm", "A potato"), 0, "¿Qué tiene un ojo, pero no puede ver?", listOf("Una aguja", "Una cámara", "Una tormenta", "Una papa")),
            BilingualBrainBreak("What has many teeth but cannot bite?", listOf("A comb", "A puppy", "A zipper", "A shark"), 0, "¿Qué tiene muchos dientes, pero no puede morder?", listOf("Un peine", "Un cachorro", "Una cremallera", "Un tiburón")),
            BilingualBrainBreak("What gets larger as you take more away from it?", listOf("A hole", "A pile", "A shadow", "A balloon"), 0, "¿Qué se hace más grande cuanto más le quitas?", listOf("Un agujero", "Una pila", "Una sombra", "Un globo")),
            BilingualBrainBreak("What can travel around the world while staying in one corner?", listOf("A stamp", "A suitcase", "A compass", "A suitcase tag"), 0, "¿Qué puede viajar por todo el mundo sin salir de una esquina?", listOf("Un sello", "Una maleta", "Una brújula", "Una etiqueta de equipaje")),
            BilingualBrainBreak("Which object has cities and roads but no buildings or cars?", listOf("A map", "A window", "A clock", "A board game"), 0, "¿Qué objeto tiene ciudades y caminos, pero no edificios ni autos?", listOf("Un mapa", "Una ventana", "Un reloj", "Un juego de mesa")),
            BilingualBrainBreak("Which word is an anagram of ROMA and means love in Spanish?", listOf("AMOR", "ARMO", "MORA", "RAMO"), 0, "¿Qué palabra se forma al ordenar ROMA y significa cariño?", listOf("AMOR", "ARMO", "MORA", "RAMO")),
            BilingualBrainBreak("Which word is the opposite of “early”?", listOf("Soon", "Late", "Quick", "First"), 1, "¿Qué palabra significa lo contrario de “temprano”?", listOf("Pronto", "Tarde", "Rápido", "Primero")),
            BilingualBrainBreak("Hot is to cold as up is to…", listOf("Over", "Down", "High", "Sky"), 1, "Caliente es a frío como arriba es a…", listOf("Encima", "Abajo", "Alto", "Cielo")),
            BilingualBrainBreak("Which one does not belong: whisper, murmur, shout, banana?", listOf("Whisper", "Murmur", "Shout", "Banana"), 3, "¿Cuál no pertenece: susurrar, murmurar, gritar, plátano?", listOf("Susurrar", "Murmurar", "Gritar", "Plátano")),
            BilingualBrainBreak("Which one does not belong: triangle, square, circle, carrot?", listOf("Triangle", "Square", "Circle", "Carrot"), 3, "¿Cuál no pertenece: triángulo, cuadrado, círculo, zanahoria?", listOf("Triángulo", "Cuadrado", "Círculo", "Zanahoria")),
            BilingualBrainBreak("Which item is usually used to write on paper?", listOf("A pencil", "A spoon", "A pillow", "A plate"), 0, "¿Qué objeto se usa normalmente para escribir en papel?", listOf("Un lápiz", "Una cuchara", "Una almohada", "Un plato")),
            BilingualBrainBreak("Which one is a musical instrument: trumpet, ladder, helmet, or pillow?", listOf("Trumpet", "Ladder", "Helmet", "Pillow"), 0, "¿Cuál es un instrumento musical: trompeta, escalera, casco o almohada?", listOf("Trompeta", "Escalera", "Casco", "Almohada")),
            BilingualBrainBreak("Which word completes the pair: glove goes on a hand; sock goes on a…", listOf("Foot", "Head", "Elbow", "Shoulder"), 0, "Completa la relación: el guante va en la mano; el calcetín va en el…", listOf("Pie", "Cabeza", "Codo", "Hombro")),
            BilingualBrainBreak("Which direction is usually at the top of a standard map?", listOf("North", "South", "East", "West"), 0, "¿Qué punto cardinal suele estar en la parte superior de un mapa?", listOf("Norte", "Sur", "Este", "Oeste")),
            BilingualBrainBreak("A train is heading north and turns right. Which direction is it heading?", listOf("West", "East", "South", "North"), 1, "Un tren va hacia el norte y gira a la derecha. ¿Hacia dónde va ahora?", listOf("Oeste", "Este", "Sur", "Norte")),
            BilingualBrainBreak("Which number is the odd one out: 14, 22, 31, 48?", listOf("14", "22", "31", "48"), 2, "¿Qué número es diferente: 14, 22, 31, 48?", listOf("14", "22", "31", "48")),
            BilingualBrainBreak("Which number is even: 17, 23, 36, or 41?", listOf("17", "23", "36", "41"), 2, "¿Qué número es par: 17, 23, 36 o 41?", listOf("17", "23", "36", "41")),
            BilingualBrainBreak("Which shape has six sides?", listOf("Pentagon", "Hexagon", "Octagon", "Triangle"), 1, "¿Qué figura tiene seis lados?", listOf("Pentágono", "Hexágono", "Octágono", "Triángulo")),
        )

        private val brainBreakQuestions = coreBrainBreakQuestions + extraBrainBreakQuestions.mapIndexed { index, pair ->
            Question(pair.promptEn, pair.answersEn, pair.correctIndex, "brain_extra_$index")
        }

        private val coreBrainBreakQuestionsEs = listOf(
            Question("¿Qué palabra se lee igual al revés?", listOf("RECONOCER", "MESA", "TELÉFONO", "MÚSICA"), 0),
            Question("¿Qué número sigue: 3, 6, 9, 12...?", listOf("13", "14", "15", "18"), 2),
            Question("¿Cuál no pertenece al grupo de figuras?", listOf("Círculo", "Cuadrado", "Triángulo", "Azul"), 3),
            Question("¿Qué tiene teclas pero no abre una puerta?", listOf("Un piano", "Un mapa", "Un libro", "Un reloj"), 0),
            Question("¿Qué palabra rima con “canción”?", listOf("Casa", "Corazón", "Mesa", "Luz"), 1),
            Question("¿Cuántas unidades tiene una docena?", listOf("10", "12", "20", "24"), 1),
            Question("¿Cuál es un día de la semana?", listOf("Martes", "Enero", "Verano", "Mediodía"), 0),
            Question("¿Qué figura tiene tres lados?", listOf("Círculo", "Cuadrado", "Triángulo", "Óvalo"), 2),
            Question("Si tomas una manzana de un grupo de cuatro, ¿cuántas tomaste?", listOf("Una", "Dos", "Tres", "Cuatro"), 0),
            Question("¿Qué objeto se usa normalmente para saber la hora?", listOf("Un reloj", "Una almohada", "Un plato", "Un zapato"), 0),
        ).mapIndexed { index, question -> question.copy(id = "brain_$index") }

        private val brainBreakQuestionsEs = coreBrainBreakQuestionsEs + extraBrainBreakQuestions.mapIndexed { index, pair ->
            Question(pair.promptEs, pair.answersEs, pair.correctIndex, "brain_extra_$index")
        }

        private val triviaQuestionsEs = (listOf(
            Question("¿Cuál es el océano más grande de la Tierra?", listOf("Atlántico", "Pacífico", "Índico", "Ártico"), 1),
            Question("¿Qué planeta se conoce como el planeta rojo?", listOf("Marte", "Venus", "Júpiter", "Mercurio"), 0),
            Question("¿Qué gas absorben las plantas del aire?", listOf("Oxígeno", "Helio", "Dióxido de carbono", "Hidrógeno"), 2),
            Question("¿Cuántos lados tiene un hexágono?", listOf("Cinco", "Seis", "Siete", "Ocho"), 1),
            Question("¿Qué instrumento tiene teclas y pedales?", listOf("Piano", "Violín", "Flauta", "Tambor"), 0),
            Question("¿Cuál es la fórmula química del agua?", listOf("CO₂", "NaCl", "H₂O", "O₂"), 2),
            Question("¿Cuál es el mamífero vivo más grande?", listOf("Elefante africano", "Ballena azul", "Jirafa", "Oso polar"), 1),
            Question("¿Qué planeta es famoso por sus anillos?", listOf("Tierra", "Saturno", "Marte", "Venus"), 1),
            Question("¿Cuántos minutos tiene una hora?", listOf("30", "45", "60", "90"), 2),
            Question("¿Qué estación sigue a la primavera en el hemisferio norte?", listOf("Invierno", "Verano", "Otoño", "Monzón"), 1),
            Question("¿Qué continente tiene más países?", listOf("Asia", "Europa", "África", "América del Sur"), 2),
            Question("¿Cuál es la capital de Japón?", listOf("Kioto", "Tokio", "Osaka", "Sapporo"), 1),
            Question("¿Qué idioma se habla principalmente en Brasil?", listOf("Español", "Portugués", "Francés", "Italiano"), 1),
            Question("¿Cuál es el desierto cálido más grande del mundo?", listOf("Gobi", "Sahara", "Mojave", "Kalahari"), 1),
            Question("¿Qué río atraviesa Londres?", listOf("Sena", "Támesis", "Danubio", "Tíber"), 1),
            Question("¿Cuál es la capital de Nueva Zelanda?", listOf("Auckland", "Wellington", "Christchurch", "Hamilton"), 1),
            Question("¿Qué océano bordea California?", listOf("Atlántico", "Índico", "Pacífico", "Ártico"), 2),
            Question("¿Cuánto es 9 × 7?", listOf("56", "63", "72", "79"), 1),
            Question("¿Cuántos grados tiene un ángulo recto?", listOf("45", "90", "180", "360"), 1),
            Question("¿Cuántos metros hay en un kilómetro?", listOf("100", "500", "1.000", "10.000"), 2),
            Question("¿Cuántos meses hay en un año?", listOf("10", "11", "12", "13"), 2),
            Question("¿Cuántos días tiene un año bisiesto?", listOf("364", "365", "366", "367"), 2),
            Question("¿A qué temperatura Celsius se congela el agua?", listOf("0°", "10°", "32°", "100°"), 0),
            Question("Al nivel del mar, ¿a qué temperatura Celsius hierve el agua aproximadamente?", listOf("50°", "90°", "100°", "120°"), 2),
            Question("¿Qué órgano bombea sangre por el cuerpo?", listOf("Pulmones", "Corazón", "Estómago", "Riñones"), 1),
            Question("¿Cuántos huesos tiene aproximadamente el cuerpo adulto?", listOf("106", "206", "306", "406"), 1),
            Question("¿Cuál es el órgano más grande del cuerpo humano?", listOf("Hígado", "Piel", "Pulmones", "Cerebro"), 1),
            Question("¿Cómo se llama una rana joven?", listOf("Larva", "Renacuajo", "Alevín", "Polluelo"), 1),
            Question("¿Cómo se llama un grupo de leones?", listOf("Una manada", "Una bandada", "Un cardumen", "Una colonia"), 0),
            Question("¿Cuántos corazones tiene un pulpo?", listOf("Uno", "Dos", "Tres", "Cuatro"), 2),
            Question("¿Qué mamífero pone huevos?", listOf("Ornitorrinco", "Delfín", "Koala", "Elefante"), 0),
            Question("¿Qué recogen las abejas de las flores para producir miel?", listOf("Néctar", "Piedras", "Hojas", "Corteza"), 0),
            Question("¿Qué instrumento de cuerdas se toca con un arco?", listOf("Trompeta", "Violín", "Flauta", "Tambor"), 1),
            Question("¿Quién pintó La noche estrellada?", listOf("Claude Monet", "Vincent van Gogh", "Pablo Picasso", "Georgia O’Keeffe"), 1),
            Question("¿Quién escribió La telaraña de Carlota?", listOf("E. B. White", "Roald Dahl", "Judy Blume", "Dr. Seuss"), 0),
            Question("¿Quién creó al personaje Sherlock Holmes?", listOf("Agatha Christie", "Arthur Conan Doyle", "Charles Dickens", "Mark Twain"), 1),
            Question("En la mitología griega, ¿quién era el dios del mar?", listOf("Apolo", "Hermes", "Poseidón", "Ares"), 2),
            Question("¿En qué país comenzaron los antiguos Juegos Olímpicos?", listOf("Italia", "Grecia", "Egipto", "Turquía"), 1),
            Question("¿En qué país está la Gran Pirámide de Guiza?", listOf("Egipto", "México", "India", "Jordania"), 0),
            Question("¿Qué país regaló la Estatua de la Libertad?", listOf("Canadá", "Francia", "España", "Irlanda"), 1),
            Question("¿En qué país está el Taj Mahal?", listOf("Pakistán", "India", "Nepal", "Bangladés"), 1),
            Question("¿Cuál es el satélite natural de la Tierra?", listOf("Marte", "La Luna", "El Sol", "Venus"), 1),
            Question("¿Qué mide un año luz?", listOf("Tiempo", "Distancia", "Brillo", "Velocidad"), 1),
            Question("¿Qué tipo de objeto es el Sol?", listOf("Un planeta", "Una estrella", "Una luna", "Un asteroide"), 1),
            Question("¿Qué planeta está más cerca del Sol?", listOf("Venus", "Tierra", "Mercurio", "Marte"), 2),
            Question("¿Cómo se llama la galaxia que contiene nuestro sistema solar?", listOf("Andrómeda", "Vía Láctea", "Remolino", "Sombrero"), 1),
            Question("¿Cómo se llama el cambio de agua líquida a vapor?", listOf("Congelación", "Condensación", "Evaporación", "Fusión"), 2),
            Question("¿Cuál es el símbolo químico del oro?", listOf("Ag", "Au", "Go", "Gd"), 1),
            Question("¿Qué herramienta se usa para medir la temperatura?", listOf("Brújula", "Termómetro", "Barómetro", "Regla"), 1),
            Question("¿Cuántos colores se nombran tradicionalmente en el arcoíris?", listOf("Cinco", "Seis", "Siete", "Ocho"), 2),
            Question("Al mezclar pintura roja y azul, ¿qué color suele resultar?", listOf("Verde", "Morado", "Naranja", "Marrón"), 1),
            Question("¿Cuántos jugadores de un equipo de fútbol están en la cancha a la vez?", listOf("7", "9", "11", "13"), 2),
            Question("¿Cuántos jugadores de un equipo de baloncesto están en la cancha a la vez?", listOf("4", "5", "6", "7"), 1),
            Question("En tenis, ¿qué palabra se usa para un marcador de cero?", listOf("Cero", "Quince", "Treinta", "Ventaja"), 0),
            Question("¿Con cuántas piezas empieza cada jugador de ajedrez?", listOf("12", "14", "16", "18"), 2),
            Question("¿Cuántos aros aparecen en el símbolo olímpico?", listOf("Cuatro", "Cinco", "Seis", "Siete"), 1),
            Question("¿Qué deporte usa un disco llamado puck?", listOf("Béisbol", "Hockey sobre hielo", "Tenis", "Rugby"), 1),
            Question("¿Cómo se llama un perro joven?", listOf("Gatito", "Cachorro", "Ternero", "Potro"), 1),
            Question("¿Cuál es el ingrediente principal del guacamole tradicional?", listOf("Aguacate", "Pepino", "Guisantes", "Calabacín"), 0),
            Question("¿Qué tipo de animal es la mariposa monarca?", listOf("Polilla", "Mariposa", "Escarabajo", "Libélula"), 1),
        ) + PassengerTriviaBank.spanish.map { Question(it.prompt, it.answers, it.correctIndex) })
            .mapIndexed { index, question -> question.copy(id = "trivia_$index", topic = PassengerTriviaBank.TOPIC_CLASSIC) }

    }
}
