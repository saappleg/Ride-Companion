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
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

class OfflineMiniGamesActivity : Activity() {
    private val displayHandler = Handler(Looper.getMainLooper())
    private var displayRefreshActive = false
    private var lastRenderedNightMode: Boolean? = null
    private val displayRefresh = object : Runnable {
        override fun run() {
            if (!displayRefreshActive || isFinishing) return
            val nightMode = PassengerDisplaySettings.isNightMode(this@OfflineMiniGamesActivity)
            PassengerDisplaySettings.applyBrightness(window, this@OfflineMiniGamesActivity)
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
    private var mode = MODE_MEMORY
    private var spanish = false
    private lateinit var content: LinearLayout
    private lateinit var statusLabel: TextView
    private var elapsedBeforePause = 0L
    private var activeSince = 0L
    private var roundComplete = false

    private val handler = Handler(Looper.getMainLooper())
    private val memoryCards = mutableListOf<MemoryCard>()
    private val memoryButtons = mutableListOf<Button>()
    private var memoryMoves = 0
    private var memoryPairs = 0
    private var selectedMemoryIndex = -1
    private var memoryLocked = false
    private var pendingMemoryMismatch = emptyList<Int>()
    private val hideMemoryMismatch = Runnable {
        pendingMemoryMismatch.forEach { index -> memoryCards.getOrNull(index)?.faceUp = false }
        pendingMemoryMismatch = emptyList()
        memoryLocked = false
        memoryCards.indices.forEach(::updateMemoryCard)
    }
    private val wordSelections = mutableListOf<Int>()
    private val usedWordIds = mutableListOf<String>()
    private var wordIndex = 0
    private var wordScore = 0
    private var wordWasCorrect = false
    private var wordAssisted = false
    private var restoredWordFeedback: String? = null
    private var resultVisible = false
    private var resultScore = 0
    private var resultTotal = 0
    private var resultDuration = 0
    private var resultTitle = ""
    private var pendingScorePrompt = false
    private var pendingGame = ""
    private var pendingScore = 0
    private var pendingTotal = 0
    private var pendingDuration = 0
    private var pendingTitle = ""
    private var scoreNameDialog: AlertDialog? = null
    private var savedNameDraft: Bundle? = null
    private lateinit var wordRound: List<WordCard>
    private lateinit var scrambled: List<Char>
    private lateinit var wordTiles: List<Button>
    private lateinit var answerView: TextView
    private lateinit var wordFeedback: TextView
    private lateinit var wordCheckButton: Button

    private data class MemoryCard(val symbol: String, var faceUp: Boolean = false, var matched: Boolean = false)
    private data class WordCard(val id: String, val english: String, val spanish: String, val clueEn: String, val clueEs: String)

    private val words = listOf(
        WordCard("apple", "APPLE", "MANZANA", "A crunchy fruit often used in pie.", "Una fruta crujiente que suele usarse en tartas."),
        WordCard("beach", "BEACH", "PLAYA", "A sandy place beside the sea.", "Un lugar de arena junto al mar."),
        WordCard("cloud", "CLOUD", "NUBE", "A white or gray shape floating in the sky.", "Una forma blanca o gris que flota en el cielo."),
        WordCard("music", "MUSIC", "MÚSICA", "Songs and sounds with rhythm or melody.", "Canciones y sonidos con ritmo o melodía."),
        WordCard("river", "RIVER", "RÍO", "A natural stream of flowing water.", "Una corriente natural de agua."),
        WordCard("smile", "SMILE", "SONRISA", "A happy expression made with your mouth.", "Una expresión alegre que se hace con la boca."),
        WordCard("pizza", "PIZZA", "PIZZA", "A baked dish often topped with cheese.", "Un plato horneado que suele llevar queso."),
        WordCard("tiger", "TIGER", "TIGRE", "A large striped wild cat.", "Un felino salvaje grande con rayas."),
        WordCard("ocean", "OCEAN", "OCÉANO", "A very large body of salt water.", "Una extensión muy grande de agua salada."),
        WordCard("garden", "GARDEN", "JARDÍN", "A place where people grow flowers or vegetables.", "Un lugar donde se cultivan flores o verduras."),
        WordCard("window", "WINDOW", "VENTANA", "An opening in a wall that lets in light.", "Una abertura en una pared que deja entrar luz."),
        WordCard("flower", "FLOWER", "FLOR", "The colorful part of many plants.", "La parte colorida de muchas plantas."),
        WordCard("bottle", "BOTTLE", "BOTELLA", "A container used for drinks.", "Un recipiente que se usa para bebidas."),
        WordCard("planet", "PLANET", "PLANETA", "A large round world that orbits a star.", "Un mundo redondo y grande que gira alrededor de una estrella."),
        WordCard("guitar", "GUITAR", "GUITARRA", "A musical instrument with strings, often played by strumming.", "Un instrumento de cuerdas que suele tocarse rasgueando."),
        WordCard("camera", "CAMERA", "CÁMARA", "A device used to take pictures.", "Un dispositivo que se usa para tomar fotos."),
        WordCard("coffee", "COFFEE", "CAFÉ", "A drink often made from roasted beans.", "Una bebida que suele prepararse con granos tostados."),
        WordCard("orange", "ORANGE", "NARANJA", "A round citrus fruit.", "Una fruta cítrica y redonda."),
        WordCard("pencil", "PENCIL", "LÁPIZ", "A writing tool that can be sharpened.", "Una herramienta para escribir que se puede sacar punta."),
        WordCard("turtle", "TURTLE", "TORTUGA", "A reptile with a protective shell.", "Un reptil con un caparazón protector."),
        WordCard("mountain", "MOUNTAIN", "MONTAÑA", "A very high natural landform.", "Una elevación natural muy alta."),
        WordCard("rainbow", "RAINBOW", "ARCOÍRIS", "A colorful arc that can appear after rain.", "Un arco de colores que puede aparecer después de la lluvia."),
        WordCard("popcorn", "POPCORN", "PALOMITAS", "A snack made from popped corn kernels.", "Un aperitivo hecho de granos de maíz reventados."),
        WordCard("castle", "CASTLE", "CASTILLO", "A large fortified building from long ago.", "Un edificio grande y fortificado de hace mucho tiempo."),
        WordCard("friend", "FRIEND", "AMIGO", "A person you enjoy spending time with.", "Una persona con quien te gusta pasar tiempo."),
        WordCard("family", "FAMILY", "FAMILIA", "A group of people who are related or care for one another.", "Un grupo de personas emparentadas o que se cuidan."),
        WordCard("sunset", "SUNSET", "ATARDECER", "The time when the Sun goes below the horizon.", "El momento en que el Sol baja por debajo del horizonte."),
        WordCard("lantern", "LANTERN", "LINTERNA", "A portable light, often with a handle.", "Una luz portátil, a menudo con un asa."),
        WordCard("train", "TRAIN", "TREN", "A vehicle that travels on rails.", "Un vehículo que viaja sobre rieles."),
        WordCard("airplane", "AIRPLANE", "AVIÓN", "A vehicle that flies people through the sky.", "Un vehículo que transporta personas por el cielo."),
        WordCard("forest", "FOREST", "BOSQUE", "A large area filled with trees.", "Una zona extensa llena de árboles."),
        WordCard("pillow", "PILLOW", "ALMOHADA", "A soft cushion used when sleeping.", "Un cojín suave que se usa para dormir."),
        WordCard("mirror", "MIRROR", "ESPEJO", "A surface that reflects your image.", "Una superficie que refleja tu imagen."),
        WordCard("school", "SCHOOL", "ESCUELA", "A place where students learn.", "Un lugar donde aprenden los estudiantes."),
        WordCard("cookie", "COOKIE", "GALLETA", "A small sweet baked treat.", "Un dulce pequeño que se hornea."),
        WordCard("star", "STAR", "ESTRELLA", "A bright object in the night sky that makes its own light.", "Un objeto brillante del cielo nocturno que produce su propia luz."),
        WordCard("snail", "SNAIL", "CARACOL", "A slow animal that carries a shell.", "Un animal lento que lleva una concha."),
        WordCard("frog", "FROG", "RANA", "A jumping amphibian that often lives near water.", "Un anfibio saltador que suele vivir cerca del agua."),
        WordCard("bird", "BIRD", "PÁJARO", "An animal with feathers, wings, and a beak.", "Un animal con plumas, alas y pico."),
        WordCard("snow", "SNOW", "NIEVE", "Soft white flakes that fall in cold weather.", "Copos blancos y suaves que caen cuando hace frío."),
        WordCard("door", "DOOR", "PUERTA", "A hinged panel used to enter or leave a room.", "Una hoja con bisagras que permite entrar o salir de una habitación."),
        WordCard("bread", "BREAD", "PAN", "A baked food often made from flour and water.", "Un alimento horneado que suele prepararse con harina y agua."),
        WordCard("soap", "SOAP", "JABÓN", "A product used with water to wash.", "Un producto que se usa con agua para lavarse."),
        WordCard("key", "KEY", "LLAVE", "A small object used to unlock a door.", "Un objeto pequeño que se usa para abrir una cerradura."),
        WordCard("dinner", "DINNER", "CENA", "The evening meal.", "La comida de la noche."),
        WordCard("morning", "MORNING", "MAÑANA", "The early part of the day.", "La primera parte del día."),
        WordCard("bicycle", "BICYCLE", "BICICLETA", "A two-wheeled vehicle powered by pedaling.", "Un vehículo de dos ruedas que avanza al pedalear."),
        WordCard("sunshine", "SUNSHINE", "LUZ SOLAR", "Light and warmth that come from the Sun.", "La luz y el calor que vienen del Sol."),
        WordCard("kitchen", "KITCHEN", "COCINA", "A room where food is prepared.", "Una habitación donde se prepara la comida."),
        WordCard("butterfly", "BUTTERFLY", "MARIPOSA", "An insect with colorful wings.", "Un insecto con alas coloridas."),
        WordCard("library", "LIBRARY", "BIBLIOTECA", "A place where people borrow books.", "Un lugar donde se pueden pedir libros prestados."),
        WordCard("strawberry", "STRAWBERRY", "FRESA", "A red fruit with tiny seeds on its outside.", "Una fruta roja con semillas pequeñas por fuera."),
        WordCard("backpack", "BACKPACK", "MOCHILA", "A bag carried on your shoulders.", "Una bolsa que se lleva en la espalda."),
        WordCard("umbrella", "UMBRELLA", "PARAGUAS", "An item opened overhead to stay dry in rain.", "Un objeto que se abre sobre la cabeza para no mojarse."),
        WordCard("ice cream", "ICECREAM", "HELADO", "A frozen dessert often served in a cone.", "Un postre congelado que suele servirse en cono."),
        WordCard("dolphin", "DOLPHIN", "DELFÍN", "A clever sea mammal that breathes air.", "Un mamífero marino inteligente que respira aire."),
        WordCard("pajamas", "PAJAMAS", "PIJAMA", "Clothes worn for sleeping.", "Ropa que se usa para dormir."),
        WordCard("suitcase", "SUITCASE", "MALETA", "A bag used to carry clothes on a trip.", "Una bolsa para llevar ropa durante un viaje."),
        WordCard("lemon", "LEMON", "LIMÓN", "A yellow citrus fruit with a sour taste.", "Una fruta cítrica amarilla de sabor ácido."),
        WordCard("cheese", "CHEESE", "QUESO", "A dairy food often made from milk.", "Un alimento lácteo que suele hacerse con leche."),
        WordCard("island", "ISLAND", "ISLA", "Land surrounded by water.", "Tierra rodeada de agua."),
        WordCard("city", "CITY", "CIUDAD", "A large town with many people and buildings.", "Una población grande con muchas personas y edificios."),
        WordCard("chair", "CHAIR", "SILLA", "A seat with a back, usually for one person.", "Un asiento con respaldo, normalmente para una persona."),
        WordCard("clock", "CLOCK", "RELOJ", "A device that shows the time.", "Un dispositivo que muestra la hora."),
        WordCard("rabbit", "RABBIT", "CONEJO", "A small animal with long ears that can hop.", "Un animal pequeño de orejas largas que puede saltar."),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PassengerGameUi.prepare(this)
        passengerResetReceiver = registerPassengerResetReceiver(this)
        PassengerDisplaySettings.applyBrightness(window, this)
        mode = intent.getStringExtra(EXTRA_MODE).orEmpty().ifBlank { MODE_MEMORY }
        spanish = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE).getString("passenger_language", "en") == "es"
        if (!restoreGame(savedInstanceState)) {
            if (mode == MODE_WORD) startWordRound() else startMemoryRound()
        }
    }

    private fun restoreGame(state: Bundle?): Boolean {
        if (state == null || state.getString(STATE_MODE) != mode) return false
        elapsedBeforePause = state.getLong(STATE_ELAPSED, 0L).coerceAtLeast(0L)
        activeSince = 0L
        roundComplete = state.getBoolean(STATE_COMPLETE, false)
        resultVisible = state.getBoolean(STATE_RESULT_VISIBLE, false)
        resultScore = state.getInt(STATE_RESULT_SCORE, 0)
        resultTotal = state.getInt(STATE_RESULT_TOTAL, 0)
        resultDuration = state.getInt(STATE_RESULT_DURATION, 0)
        resultTitle = state.getString(STATE_RESULT_TITLE).orEmpty()
        pendingScorePrompt = state.getBoolean(STATE_PENDING_PROMPT, false)
        pendingGame = state.getString(STATE_PENDING_GAME).orEmpty()
        pendingScore = state.getInt(STATE_PENDING_SCORE, 0)
        pendingTotal = state.getInt(STATE_PENDING_TOTAL, 0)
        pendingDuration = state.getInt(STATE_PENDING_DURATION, 0)
        pendingTitle = state.getString(STATE_PENDING_TITLE).orEmpty()
        savedNameDraft = state.getBundle(STATE_NAME_DRAFT)
        if (mode == MODE_MEMORY) {
            val symbols = state.getStringArrayList(STATE_MEMORY_SYMBOLS).orEmpty()
            if (symbols.size != 16) return false
            val faceUp = state.getBooleanArray(STATE_MEMORY_FACE_UP) ?: BooleanArray(symbols.size)
            val matched = state.getBooleanArray(STATE_MEMORY_MATCHED) ?: BooleanArray(symbols.size)
            memoryCards.clear()
            symbols.forEachIndexed { index, symbol ->
                memoryCards += MemoryCard(symbol, faceUp.getOrElse(index) { false }, matched.getOrElse(index) { false })
            }
            memoryMoves = state.getInt(STATE_MEMORY_MOVES, 0)
            memoryPairs = state.getInt(STATE_MEMORY_PAIRS, 0)
            selectedMemoryIndex = state.getInt(STATE_MEMORY_SELECTED, -1)
            memoryLocked = state.getBoolean(STATE_MEMORY_LOCKED, false)
            pendingMemoryMismatch = if (memoryLocked) memoryCards.indices.filter {
                memoryCards[it].faceUp && !memoryCards[it].matched
            } else emptyList()
            if (memoryLocked && pendingMemoryMismatch.size != 2) {
                memoryCards.forEach { if (!it.matched) it.faceUp = false }
                selectedMemoryIndex = -1
                memoryLocked = false
                pendingMemoryMismatch = emptyList()
            }
            renderMemoryRound()
        } else {
            val ids = state.getStringArrayList(STATE_WORD_IDS).orEmpty()
            val restoredWords = ids.mapNotNull { id -> words.firstOrNull { it.id == id } }
            if (restoredWords.size != WORD_ROUND_SIZE) return false
            wordRound = restoredWords
            wordIndex = state.getInt(STATE_WORD_INDEX, 0).coerceIn(0, WORD_ROUND_SIZE - 1)
            wordScore = state.getInt(STATE_WORD_SCORE, 0).coerceIn(0, WORD_ROUND_SIZE)
            wordWasCorrect = state.getBoolean(STATE_WORD_CORRECT, false)
            wordAssisted = state.getBoolean(STATE_WORD_ASSISTED, false)
            restoredWordFeedback = state.getString(STATE_WORD_FEEDBACK)
            scrambled = state.getString(STATE_WORD_SCRAMBLED).orEmpty().toList()
            if (scrambled.isEmpty()) scrambled = shuffledLetters(currentWord())
            wordSelections.clear()
            state.getIntArray(STATE_WORD_SELECTIONS)?.forEach { if (it in scrambled.indices) wordSelections += it }
            usedWordIds.clear()
            usedWordIds += state.getStringArrayList(STATE_USED_WORD_IDS).orEmpty()
            buildShell(
                if (spanish) "Palabras revueltas" else "Word scramble",
                tr("Build five words. Earn a point for each first-try answer without help."),
            )
            buildWordRoundPage(preserveState = true)
        }
        if (resultVisible) renderMiniGameResults()
        else if (pendingScorePrompt) promptForSavedScoreName()
        return true
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) PassengerGameUi.applyFullscreen(window)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(STATE_MODE, mode)
        outState.putLong(STATE_ELAPSED, elapsedMillis())
        outState.putBoolean(STATE_COMPLETE, roundComplete)
        outState.putBoolean(STATE_RESULT_VISIBLE, resultVisible)
        outState.putInt(STATE_RESULT_SCORE, resultScore)
        outState.putInt(STATE_RESULT_TOTAL, resultTotal)
        outState.putInt(STATE_RESULT_DURATION, resultDuration)
        outState.putString(STATE_RESULT_TITLE, resultTitle)
        outState.putBoolean(STATE_PENDING_PROMPT, pendingScorePrompt)
        outState.putString(STATE_PENDING_GAME, pendingGame)
        outState.putInt(STATE_PENDING_SCORE, pendingScore)
        outState.putInt(STATE_PENDING_TOTAL, pendingTotal)
        outState.putInt(STATE_PENDING_DURATION, pendingDuration)
        outState.putString(STATE_PENDING_TITLE, pendingTitle)
        outState.putBundle(STATE_NAME_DRAFT, PassengerScoreNameDialog.captureDraft(scoreNameDialog))
        if (mode == MODE_MEMORY) {
            outState.putStringArrayList(STATE_MEMORY_SYMBOLS, ArrayList(memoryCards.map { it.symbol }))
            outState.putBooleanArray(STATE_MEMORY_FACE_UP, BooleanArray(memoryCards.size) { memoryCards[it].faceUp })
            outState.putBooleanArray(STATE_MEMORY_MATCHED, BooleanArray(memoryCards.size) { memoryCards[it].matched })
            outState.putInt(STATE_MEMORY_MOVES, memoryMoves)
            outState.putInt(STATE_MEMORY_PAIRS, memoryPairs)
            outState.putInt(STATE_MEMORY_SELECTED, selectedMemoryIndex)
            outState.putBoolean(STATE_MEMORY_LOCKED, memoryLocked)
        } else if (::wordRound.isInitialized && ::scrambled.isInitialized) {
            outState.putStringArrayList(STATE_WORD_IDS, ArrayList(wordRound.map { it.id }))
            outState.putInt(STATE_WORD_INDEX, wordIndex)
            outState.putInt(STATE_WORD_SCORE, wordScore)
            outState.putBoolean(STATE_WORD_CORRECT, wordWasCorrect)
            outState.putBoolean(STATE_WORD_ASSISTED, wordAssisted)
            outState.putString(STATE_WORD_FEEDBACK, if (::wordFeedback.isInitialized) wordFeedback.text.toString() else restoredWordFeedback)
            outState.putString(STATE_WORD_SCRAMBLED, scrambled.joinToString(""))
            outState.putIntArray(STATE_WORD_SELECTIONS, wordSelections.toIntArray())
            outState.putStringArrayList(STATE_USED_WORD_IDS, ArrayList(usedWordIds))
        }
        super.onSaveInstanceState(outState)
    }

    private fun buildShell(title: String, subtitle: String) {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(18))
            setBackgroundColor(PassengerDisplaySettings.backgroundColor(this@OfflineMiniGamesActivity, PAGE))
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(View(this), LinearLayout.LayoutParams(0, dp(48), 1f))
        header.addView(button(if (spanish) "Puntuaciones" else "High scores", quiet = true) {
            startActivity(android.content.Intent(this, PassengerLeaderboardActivity::class.java))
        })
        header.addView(button(if (spanish) "Salir" else "Exit", quiet = true) { finish() })
        page.addView(header)
        val welcome = android.widget.FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(0xFF2D5945.toInt())
                cornerRadius = dp(20).toFloat()
            }
            clipToOutline = true
        }
        val welcomeCopy = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(12))
        }
        welcomeCopy.addView(label(title, 23f, Color.WHITE, true))
        welcomeCopy.addView(label(subtitle, 13f, Color.WHITE).apply { setPadding(0, dp(3), 0, 0) })
        welcome.addView(welcomeCopy, android.widget.FrameLayout.LayoutParams(-1, -2))
        page.addView(welcome, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(7) })
        statusLabel = label("", 15f, GREEN, true).apply {
            setPadding(0, dp(8), 0, dp(8))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        page.addView(statusLabel)
        val scroll = ScrollView(this).apply { isFillViewport = true }
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(page)
    }

    private fun startMemoryRound() {
        handler.removeCallbacksAndMessages(null)
        roundComplete = false
        resultVisible = false
        pendingScorePrompt = false
        elapsedBeforePause = 0L
        activeSince = SystemClock.elapsedRealtime()
        memoryMoves = 0
        memoryPairs = 0
        selectedMemoryIndex = -1
        memoryLocked = false
        pendingMemoryMismatch = emptyList()
        savedNameDraft = null
        memoryCards.clear()
        memoryButtons.clear()
        val symbols = listOf("🌈", "🐳", "🎈", "🌻", "🐢", "🍉", "⭐", "🎵", "🚲", "🍀", "🍕", "🦋", "🌙", "🐝", "🎸", "⛵").shuffled().take(8)
        (symbols + symbols).shuffled().forEach { memoryCards += MemoryCard(it) }
        renderMemoryRound()
    }

    private fun renderMemoryRound() {
        memoryButtons.clear()
        buildShell(
            if (spanish) "Encuentra las parejas" else "Memory match",
            if (spanish) "Encuentra las ocho parejas. Este juego funciona sin conexión." else "Find all eight pairs. This game works offline.",
        )
        val grid = GridLayout(this).apply { columnCount = 4; rowCount = 4; useDefaultMargins = false }
        memoryCards.indices.forEach { index ->
            val tile = button("✦", quiet = true) { flipMemoryCard(index) }.apply {
                textSize = scaled(29f)
                contentDescription = if (spanish) "Carta oculta ${index + 1}" else "Hidden card ${index + 1}"
                minHeight = 0
                minWidth = 0
            }
            memoryButtons += tile
            val params = GridLayout.LayoutParams(
                GridLayout.spec(index / 4, 1f),
                GridLayout.spec(index % 4, 1f),
            ).apply {
                width = 0
                height = dp(70)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            grid.addView(tile, params)
        }
        content.addView(grid)
        memoryCards.indices.forEach(::updateMemoryCard)
        content.addView(label(
            if (spanish) "Toca dos cartas para encontrar la pareja." else "Tap two cards at a time to find a pair.",
            14f,
            MUTED,
        ).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, 0) })
        updateMemoryStatus()
    }

    private fun flipMemoryCard(index: Int) {
        if (memoryLocked || roundComplete) return
        val card = memoryCards.getOrNull(index) ?: return
        if (card.faceUp || card.matched) return
        card.faceUp = true
        updateMemoryCard(index)
        if (selectedMemoryIndex < 0) {
            selectedMemoryIndex = index
            memoryButtons[index].announceForAccessibility(tr("Card %1\$d: %2\$s.", index + 1, symbolName(card.symbol)))
            return
        }
        memoryMoves++
        val first = selectedMemoryIndex
        val second = index
        selectedMemoryIndex = -1
        if (memoryCards[first].symbol == card.symbol) {
            memoryCards[first].matched = true
            card.matched = true
            memoryPairs++
            updateMemoryCard(first)
            updateMemoryCard(second)
            updateMemoryStatus()
            statusLabel.announceForAccessibility(tr("Match found: %1\$s.", symbolName(card.symbol)))
            if (memoryPairs == 8) completeMemoryRound()
        } else {
            memoryLocked = true
            pendingMemoryMismatch = listOf(first, second)
            memoryCards.indices.forEach(::updateMemoryCard)
            updateMemoryStatus()
            statusLabel.announceForAccessibility(tr("Not a match: %1\$s and %2\$s.", symbolName(memoryCards[first].symbol), symbolName(card.symbol)))
            handler.postDelayed(hideMemoryMismatch, MEMORY_REVEAL_MILLIS)
        }
    }

    private fun updateMemoryCard(index: Int) {
        val card = memoryCards[index]
        val tile = memoryButtons[index]
        val revealed = card.faceUp || card.matched
        tile.text = if (revealed) card.symbol else "✦"
        tile.contentDescription = when {
            card.matched -> tr("Card %1\$d, matched: %2\$s", index + 1, symbolName(card.symbol))
            revealed -> tr("Card %1\$d: %2\$s", index + 1, symbolName(card.symbol))
            else -> if (spanish) "Carta oculta ${index + 1}" else "Hidden card ${index + 1}"
        }
        val fill = when {
            card.matched -> SOFT_GREEN
            revealed -> Color.WHITE
            else -> TILE
        }
        tile.background = RideButtonStyle.surface(this, fill, LINE, 14)
        tile.setTextColor(PassengerDisplaySettings.textColor(this, if (card.matched) GREEN else INK))
        tile.isEnabled = !card.matched && !card.faceUp && !memoryLocked && !roundComplete
    }

    private fun updateMemoryStatus() {
        statusLabel.text = if (spanish) "Parejas: $memoryPairs de 8  ·  Intentos: $memoryMoves"
        else "Pairs: $memoryPairs of 8  ·  Moves: $memoryMoves"
    }

    private fun symbolName(symbol: String): String = when (symbol) {
        "🌈" -> if (spanish) "arcoíris" else "rainbow"
        "🐳" -> if (spanish) "ballena" else "whale"
        "🎈" -> if (spanish) "globo" else "balloon"
        "🌻" -> if (spanish) "girasol" else "sunflower"
        "🐢" -> if (spanish) "tortuga" else "turtle"
        "🍉" -> if (spanish) "sandía" else "watermelon"
        "⭐" -> if (spanish) "estrella" else "star"
        "🎵" -> if (spanish) "nota musical" else "music note"
        "🚲" -> tr("bicycle")
        "🍀" -> tr("clover")
        "🍕" -> tr("pizza")
        "🦋" -> tr("butterfly")
        "🌙" -> tr("moon")
        "🐝" -> tr("bee")
        "🎸" -> tr("guitar")
        "⛵" -> tr("sailboat")
        else -> symbol
    }

    private fun completeMemoryRound() {
        if (roundComplete) return
        roundComplete = true
        memoryButtons.forEachIndexed { index, _ -> updateMemoryCard(index) }
        val score = (100 - (memoryMoves - 8).coerceAtLeast(0) * 3).coerceAtLeast(0)
        finishScoredRound(PassengerLeaderboard.MEMORY_MATCH, score, 100, if (spanish) "Encuentra las parejas" else "Memory match")
    }

    private fun startWordRound() {
        roundComplete = false
        resultVisible = false
        pendingScorePrompt = false
        savedNameDraft = null
        elapsedBeforePause = 0L
        activeSince = SystemClock.elapsedRealtime()
        wordIndex = 0
        wordScore = 0
        wordWasCorrect = false
        wordSelections.clear()
        val historyKey = "recent_word_scramble_ids"
        val preferences = getSharedPreferences(BridgeProtocol.PREFS, MODE_PRIVATE)
        val recent = preferences.getStringSet(historyKey, emptySet()).orEmpty().intersect(words.map { it.id }.toSet()).toMutableSet()
        val unseen = words.filter { it.id !in recent }.shuffled()
        wordRound = if (unseen.size >= WORD_ROUND_SIZE) unseen.take(WORD_ROUND_SIZE) else {
            recent.clear()
            unseen + words.filter { candidate -> unseen.none { it.id == candidate.id } }.shuffled().take(WORD_ROUND_SIZE - unseen.size)
        }
        recent.addAll(wordRound.map { it.id })
        preferences.edit().putStringSet(historyKey, recent).apply()
        buildShell(
            if (spanish) "Palabras revueltas" else "Word scramble",
            tr("Build five words. Earn a point for each first-try answer without help."),
        )
        startWordRoundPage()
    }

    private fun currentWord() = if (spanish) wordRound[wordIndex].spanish.replace(" ", "") else wordRound[wordIndex].english

    private fun shuffledLetters(word: String): List<Char> {
        val original = word.uppercase(Locale.ROOT).toList()
        var result = original.shuffled()
        if (result == original && result.size > 1) result = result.drop(1) + result.first()
        return result
    }

    private fun selectWordLetter(index: Int) {
        if (roundComplete || wordWasCorrect) return
        if (index !in wordTiles.indices || index in wordSelections) return
        wordSelections += index
        wordTiles[index].isEnabled = false
        updateAnswerView()
        announceWordAnswer()
    }

    private fun undoWordLetter() {
        if (roundComplete || wordWasCorrect) return
        val index = wordSelections.removeLastOrNull() ?: return
        wordTiles[index].isEnabled = true
        updateAnswerView()
        announceWordAnswer()
    }

    private fun clearWordLetters() {
        if (roundComplete || wordWasCorrect) return
        wordSelections.forEach { wordTiles[it].isEnabled = true }
        wordSelections.clear()
        updateAnswerView()
        announceWordAnswer()
    }

    private fun announceWordAnswer() {
        val selected = wordSelections.map { scrambled[it] }.joinToString(" ")
        answerView.announceForAccessibility(
            if (selected.isBlank()) {
                if (spanish) "No hay letras seleccionadas." else "No letters selected."
            } else {
                if (spanish) "Letras seleccionadas: $selected" else "Letters selected: $selected"
            },
        )
    }

    private fun updateAnswerView() {
        val selected = wordSelections.map { scrambled[it] }.joinToString("  ")
        val spaces = (0 until currentWord().length).joinToString("  ") { "_" }
        answerView.text = selected.ifBlank { spaces }
        wordCheckButton.isEnabled = (wordWasCorrect || wordSelections.size == currentWord().length) && !roundComplete
    }

    private fun checkWord() {
        if (wordSelections.size != currentWord().length || roundComplete || wordWasCorrect) return
        val selected = wordSelections.map { scrambled[it] }.joinToString("")
        if (selected.equals(currentWord(), ignoreCase = true)) {
            wordWasCorrect = true
            if (!wordAssisted) wordScore++
            updateWordStatus()
            wordFeedback.text = if (wordAssisted) {
                tr("Correct! No point for this assisted word.")
            } else tr("Correct! +1 point")
            wordFeedback.setTextColor(PassengerDisplaySettings.textColor(this, GREEN))
            wordTiles.forEach { it.isEnabled = false }
            wordFeedback.announceForAccessibility("${wordFeedback.text}. ${statusLabel.text}")
            wordCheckButton.text = if (wordIndex == WORD_ROUND_SIZE - 1) {
                if (spanish) "Ver puntuación" else "See score"
            } else {
                if (spanish) "Siguiente palabra" else "Next word"
            }
            wordCheckButton.setOnClickListener { advanceWord() }
        } else {
            wordWasCorrect = false
            wordAssisted = true
            wordFeedback.text = tr("Not quite. Try again; this word no longer earns a point.")
            wordFeedback.setTextColor(PassengerDisplaySettings.textColor(this, MUTED))
            wordFeedback.announceForAccessibility(wordFeedback.text)
        }
    }

    private fun advanceWord() {
        if (!wordWasCorrect || roundComplete) return
        if (wordIndex == WORD_ROUND_SIZE - 1) {
            roundComplete = true
            finishScoredRound(PassengerLeaderboard.WORD_SCRAMBLE, wordScore, WORD_ROUND_SIZE,
                if (spanish) "Palabras revueltas" else "Word scramble")
            return
        }
        wordIndex++
        startWordRoundPage()
    }

    private fun startWordRoundPage() {
        // Rebuild a fresh round page while keeping this ride's score and chosen word order.
        wordWasCorrect = false
        wordAssisted = false
        restoredWordFeedback = null
        buildWordRoundPage()
    }

    private fun buildWordRoundPage(preserveState: Boolean = false) {
        val current = wordRound[wordIndex]
        if (!preserveState) {
            wordSelections.clear()
            scrambled = shuffledLetters(currentWord())
        }
        content.removeAllViews()
        val clueCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(16), dp(17), dp(16))
            background = cardBackground(Color.WHITE)
        }
        clueCard.addView(label(if (spanish) "PISTA" else "CLUE", 12f, GREEN, true))
        val clueLabel = label(if (spanish) current.clueEs else current.clueEn, 20f, INK, true).apply {
            setPadding(0, dp(8), 0, 0)
        }
        clueCard.addView(clueLabel)
        content.addView(clueCard)
        answerView = label("", 24f, GREEN, true).apply {
            gravity = Gravity.CENTER
            minHeight = dp(64)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = cardBackground(Color.WHITE)
        }
        content.addView(answerView, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        wordFeedback = label(if (spanish) "Toca las letras en orden." else "Tap the letters in order.", 14f, MUTED).apply {
            gravity = Gravity.CENTER
            minHeight = dp(38)
        }
        content.addView(wordFeedback)
        val lettersPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        content.addView(lettersPanel)
        val buttons = mutableListOf<Button>()
        scrambled.forEachIndexed { index, letter ->
            if (index % 4 == 0) lettersPanel.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(-1, dp(58)).apply { topMargin = dp(4) })
            val row = lettersPanel.getChildAt(lettersPanel.childCount - 1) as LinearLayout
            val tile = button(letter.toString(), quiet = true) { selectWordLetter(index) }.apply {
                textSize = scaled(20f)
                contentDescription = if (spanish) "Letra $letter" else "Letter $letter"
            }
            buttons += tile
            row.addView(tile, LinearLayout.LayoutParams(0, dp(50), 1f).apply {
                if (row.childCount > 0) marginStart = dp(5)
            })
        }
        wordTiles = buttons
        wordSelections.filter { it in wordTiles.indices }.forEach { wordTiles[it].isEnabled = false }
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        controls.addView(button(if (spanish) "Deshacer" else "Undo", quiet = true) { undoWordLetter() },
            LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(button(if (spanish) "Borrar" else "Clear", quiet = true) { clearWordLetters() },
            LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(8) })
        content.addView(controls, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        val help = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        help.addView(button(tr("First letter"), quiet = true) {
            if (!wordWasCorrect && !roundComplete) {
                wordAssisted = true
                wordFeedback.text = tr("It starts with %1\$s. No point for this word.", currentWord().first())
                wordFeedback.announceForAccessibility(wordFeedback.text)
            }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        help.addView(button(tr("Skip"), quiet = true) {
            if (!wordWasCorrect && !roundComplete) {
                wordAssisted = true
                wordWasCorrect = true
                wordTiles.forEach { it.isEnabled = false }
                wordFeedback.text = tr("The word was %1\$s.", currentWord())
                wordFeedback.announceForAccessibility(wordFeedback.text)
                wordCheckButton.isEnabled = true
                wordCheckButton.text = if (wordIndex == WORD_ROUND_SIZE - 1) {
                    if (spanish) "Ver puntuación" else "See score"
                } else if (spanish) "Siguiente palabra" else "Next word"
                wordCheckButton.setOnClickListener { advanceWord() }
            }
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(8) })
        content.addView(help, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        wordCheckButton = button(if (spanish) "Comprobar palabra" else "Check word") { checkWord() }
        content.addView(wordCheckButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(9) })
        restoredWordFeedback?.let { feedback ->
            wordFeedback.text = feedback
            wordFeedback.setTextColor(PassengerDisplaySettings.textColor(this, if (wordWasCorrect) GREEN else MUTED))
        }
        if (wordWasCorrect) {
            wordTiles.forEach { it.isEnabled = false }
            wordCheckButton.text = if (wordIndex == WORD_ROUND_SIZE - 1) {
                if (spanish) "Ver puntuación" else "See score"
            } else {
                if (spanish) "Siguiente palabra" else "Next word"
            }
            wordCheckButton.setOnClickListener { advanceWord() }
        }
        updateWordStatus()
        updateAnswerView()
        restoredWordFeedback = null
        clueLabel.announceForAccessibility("${if (spanish) "Pista" else "Clue"}. ${clueLabel.text}")
    }

    private fun updateWordStatus() {
        statusLabel.text = if (spanish) "Palabra ${wordIndex + 1} de $WORD_ROUND_SIZE  ·  Aciertos: $wordScore"
        else "Word ${wordIndex + 1} of $WORD_ROUND_SIZE  ·  Score: $wordScore"
    }

    private fun finishScoredRound(game: String, score: Int, total: Int, gameTitle: String) {
        elapsedBeforePause = elapsedMillis()
        activeSince = 0L
        val elapsedSeconds = (elapsedMillis() / 1_000L).toInt().coerceAtLeast(0)
        pendingGame = game
        pendingScore = score
        pendingTotal = total
        pendingDuration = elapsedSeconds
        pendingTitle = gameTitle
        val save = { name: String ->
            if (!resultVisible && !isFinishing && !isDestroyed) {
                pendingScorePrompt = false
                PassengerLeaderboard.record(this, game, score, total, elapsedSeconds, name)
                showMiniGameResults(score, total, elapsedSeconds, gameTitle)
            }
        }
        if (PassengerLeaderboard.wouldQualify(this, game, score, total, elapsedSeconds)) {
            pendingScorePrompt = true
            scoreNameDialog = PassengerScoreNameDialog.show(this, onName = save)
        } else save("Guest")
    }

    private fun promptForSavedScoreName() {
        scoreNameDialog = PassengerScoreNameDialog.show(this, savedNameDraft) { name ->
            if (!pendingScorePrompt || resultVisible) return@show
            pendingScorePrompt = false
            PassengerLeaderboard.record(this, pendingGame, pendingScore, pendingTotal, pendingDuration, name)
            showMiniGameResults(pendingScore, pendingTotal, pendingDuration, pendingTitle)
        }
        savedNameDraft = null
    }

    private fun showMiniGameResults(score: Int, total: Int, elapsedSeconds: Int, gameTitle: String) {
        resultVisible = true
        resultScore = score
        resultTotal = total
        resultDuration = elapsedSeconds
        resultTitle = gameTitle
        renderMiniGameResults()
    }

    private fun renderMiniGameResults() {
        content.removeAllViews()
        content.gravity = Gravity.CENTER
        content.addView(label(if (spanish) "¡Buen trabajo!" else "Nice work!", 28f, INK, true).apply { gravity = Gravity.CENTER })
        content.addView(label("$resultScore / $resultTotal", 42f, GREEN, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(5))
        })
        content.addView(label(
            if (spanish) "${formatTime(resultDuration)} · Puntuación guardada en esta tableta." else "${formatTime(resultDuration)} · Score saved on this tablet.",
            15f,
            MUTED,
        ).apply { gravity = Gravity.CENTER })
        content.addView(button(if (spanish) "Puntuaciones" else "High scores", quiet = true) {
            startActivity(android.content.Intent(this, PassengerLeaderboardActivity::class.java))
        }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(20) })
        content.addView(button(if (spanish) "Jugar otra vez" else "Play again") {
            if (mode == MODE_WORD) startWordRound() else startMemoryRound()
        }, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(9) })
        content.addView(button(if (spanish) "Volver al viaje" else "Back to ride", quiet = true) { finish() },
            LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) })
        statusLabel.text = resultTitle
    }

    private fun elapsedMillis(): Long = elapsedBeforePause +
        if (activeSince == 0L) 0L else SystemClock.elapsedRealtime() - activeSince

    override fun onPause() {
        displayRefreshActive = false
        displayHandler.removeCallbacks(displayRefresh)
        handler.removeCallbacks(hideMemoryMismatch)
        if (activeSince != 0L) {
            elapsedBeforePause += SystemClock.elapsedRealtime() - activeSince
            activeSince = 0L
        }
        super.onPause()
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
        if (!roundComplete && activeSince == 0L) activeSince = SystemClock.elapsedRealtime()
        if (memoryLocked) handler.postDelayed(hideMemoryMismatch, MEMORY_REVEAL_MILLIS)
    }

    private fun label(value: String, size: Float, tint: Int, bold: Boolean = false) = TextView(this).apply {
        text = value
        textSize = scaled(size)
        setTextColor(PassengerDisplaySettings.textColor(this@OfflineMiniGamesActivity, tint))
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun button(value: String, quiet: Boolean = false, onClick: () -> Unit) = Button(this).apply {
        text = value
        setAllCaps(false)
        textSize = scaled(14f)
        RideButtonStyle.apply(this@OfflineMiniGamesActivity, this,
            if (quiet) RideButtonStyle.Variant.SECONDARY else RideButtonStyle.Variant.PRIMARY)
        setOnClickListener { onClick() }
    }

    private fun cardBackground(fill: Int) = GradientDrawable().apply {
        setColor(PassengerDisplaySettings.backgroundColor(this@OfflineMiniGamesActivity, fill))
        cornerRadius = dp(18).toFloat()
        setStroke(dp(1), PassengerDisplaySettings.backgroundColor(this@OfflineMiniGamesActivity, LINE))
    }

    private fun formatTime(seconds: Int) = String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
    private fun tr(value: String, vararg args: Any): String =
        String.format(Locale.ROOT, PassengerStrings.translate(this, value), *args)
    private fun scaled(size: Float) = size * PassengerDisplaySettings.textScale(this)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        displayHandler.removeCallbacksAndMessages(null)
        handler.removeCallbacksAndMessages(null)
        scoreNameDialog?.dismiss()
        scoreNameDialog = null
        passengerResetReceiver?.let { runCatching { unregisterReceiver(it) } }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_MODE = "mini_game_mode"
        const val MODE_MEMORY = "memory"
        const val MODE_WORD = "word"
        private const val DISPLAY_REFRESH_INTERVAL_MS = 60_000L
        private const val STATE_MODE = "mini_mode"
        private const val STATE_ELAPSED = "mini_elapsed"
        private const val STATE_COMPLETE = "mini_complete"
        private const val STATE_RESULT_VISIBLE = "mini_result_visible"
        private const val STATE_RESULT_SCORE = "mini_result_score"
        private const val STATE_RESULT_TOTAL = "mini_result_total"
        private const val STATE_RESULT_DURATION = "mini_result_duration"
        private const val STATE_RESULT_TITLE = "mini_result_title"
        private const val STATE_PENDING_PROMPT = "mini_pending_prompt"
        private const val STATE_PENDING_GAME = "mini_pending_game"
        private const val STATE_PENDING_SCORE = "mini_pending_score"
        private const val STATE_PENDING_TOTAL = "mini_pending_total"
        private const val STATE_PENDING_DURATION = "mini_pending_duration"
        private const val STATE_PENDING_TITLE = "mini_pending_title"
        private const val STATE_NAME_DRAFT = "mini_name_draft"
        private const val MEMORY_REVEAL_MILLIS = 1800L
        private const val STATE_MEMORY_SYMBOLS = "mini_memory_symbols"
        private const val STATE_MEMORY_FACE_UP = "mini_memory_face_up"
        private const val STATE_MEMORY_MATCHED = "mini_memory_matched"
        private const val STATE_MEMORY_MOVES = "mini_memory_moves"
        private const val STATE_MEMORY_PAIRS = "mini_memory_pairs"
        private const val STATE_MEMORY_SELECTED = "mini_memory_selected"
        private const val STATE_MEMORY_LOCKED = "mini_memory_locked"
        private const val STATE_WORD_IDS = "mini_word_ids"
        private const val STATE_WORD_INDEX = "mini_word_index"
        private const val STATE_WORD_SCORE = "mini_word_score"
        private const val STATE_WORD_CORRECT = "mini_word_correct"
        private const val STATE_WORD_ASSISTED = "mini_word_assisted"
        private const val STATE_WORD_FEEDBACK = "mini_word_feedback"
        private const val STATE_WORD_SCRAMBLED = "mini_word_scrambled"
        private const val STATE_WORD_SELECTIONS = "mini_word_selections"
        private const val STATE_USED_WORD_IDS = "mini_used_word_ids"
        private const val WORD_ROUND_SIZE = 5
        private const val PAGE = 0xFFF4F5EF.toInt()
        private const val INK = 0xFF1C312B.toInt()
        private const val MUTED = 0xFF7E8982.toInt()
        private const val GREEN = 0xFF345F4F.toInt()
        private const val SOFT_GREEN = 0xFFE7F0E8.toInt()
        private const val TILE = 0xFFE8EFE9.toInt()
        private const val LINE = 0xFFE7EBE4.toInt()
    }
}
