package com.ridecompanion.app

import android.content.Context
import android.util.Log
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.text.Normalizer
import java.util.Locale
import kotlin.random.Random

internal data class TriviaAssetQuestion(
    val id: String,
    val topic: String,
    val prompt: String,
    val answer: String,
)

/** Loads the English-only question/answer set bundled for offline play. */
internal object TriviaAssetRepository {
    private const val TAG = "TriviaAssetRepository"
    private const val ASSET_NAME = "trivia-printable.tsv"
    private const val FORMAT_HEADER = "#ride-companion-trivia-v1"
    private const val MAX_QUESTIONS = 20_000
    private const val MAX_FIELD_LENGTH = 240

    @Volatile
    private var cachedQuestions: List<TriviaAssetQuestion>? = null

    // A seeded deck and its position let the tablet finish every prompt before
    // repeating, without persisting thousands of IDs or guesses.
    data class Draw(val questions: List<TriviaAssetQuestion>, val seed: Long, val nextIndex: Int, val tailIds: Set<String>)

    fun draw(context: Context, seed: Long, nextIndex: Int, tailIds: Set<String>, count: Int): Draw {
        val all = load(context)
        if (all.size < count) return Draw(emptyList(), seed, nextIndex, tailIds)
        var deckSeed = seed
        var tail = tailIds
        fun deck(): List<TriviaAssetQuestion> {
            val (later, first) = all.shuffled(Random(deckSeed)).partition { it.id in tail }
            return first + later
        }
        var cards = deck()
        var index = nextIndex.coerceIn(0, cards.size)
        val round = mutableListOf<TriviaAssetQuestion>()
        while (round.size < count) {
            if (index == cards.size) {
                // Deal the old cycle's final cards at the end of the new deck.
                tail = round.map { it.id }.toSet()
                deckSeed = Random(deckSeed).nextLong()
                cards = deck()
                index = 0
            }
            round += cards[index++]
        }
        return Draw(round, deckSeed, index, tail)
    }

    fun matches(guess: String, answer: String): Boolean {
        fun normalized(text: String): String {
            val words = Normalizer.normalize(text.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
                .replace(DIACRITICS, "").replace(LEADING_ARTICLE, "")
            return buildString {
                words.forEachIndexed { index, character ->
                    if (character.isLetterOrDigit() || (character in "+-./:" &&
                            words.getOrNull(index + 1)?.isDigit() == true)) append(character)
                }
            }
        }
        val key = normalized(guess)
        return key.isNotEmpty() && key == normalized(answer)
    }

    private val DIACRITICS = Regex("\\p{M}+")
    private val LEADING_ARTICLE = Regex("^(a|an|the)\\s+")

    private fun load(context: Context): List<TriviaAssetQuestion> {
        cachedQuestions?.let { return it }
        synchronized(this) {
            cachedQuestions?.let { return it }
            val parsed = try {
                context.applicationContext.assets.open(ASSET_NAME).bufferedReader(StandardCharsets.UTF_8).useLines { lines ->
                    val questions = ArrayList<TriviaAssetQuestion>()
                    val ids = HashSet<String>()
                    val prompts = HashSet<String>()
                    var skipped = 0
                    lines.forEachIndexed { lineIndex, line ->
                        if (lineIndex == 0 && line == FORMAT_HEADER) return@forEachIndexed
                        if (questions.size >= MAX_QUESTIONS) return@forEachIndexed
                        val fields = line.split('\t')
                        if (fields.size != 4) {
                            skipped++
                            return@forEachIndexed
                        }
                        val id = fields[0].trim()
                        val topic = fields[1].trim().ifBlank { PassengerTriviaBank.TOPIC_CLASSIC }
                        val prompt = fields[2].trim().take(MAX_FIELD_LENGTH)
                        val answer = fields[3].trim().take(MAX_FIELD_LENGTH)
                        val promptKey = buildString(prompt.length) {
                            prompt.lowercase(Locale.ROOT).forEach { character ->
                                if (character.isLetterOrDigit()) append(character)
                            }
                        }
                        if (id.isBlank() || prompt.length < 8 || answer.isBlank() ||
                            promptKey.isBlank() || !ids.add(id) || !prompts.add(promptKey)
                        ) {
                            skipped++
                            return@forEachIndexed
                        }
                        questions += TriviaAssetQuestion(id, topic, prompt, answer)
                    }
                    if (skipped > 0) Log.w(TAG, "Skipped $skipped malformed or duplicate trivia rows")
                    questions.toList()
                }
            } catch (error: IOException) {
                Log.e(TAG, "Couldn't read the offline trivia asset", error)
                emptyList()
            }
            if (parsed.isNotEmpty()) cachedQuestions = parsed
            return parsed
        }
    }
}
