package com.ridecompanion.app

import android.content.Context
import android.util.Log
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.Locale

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

    fun load(context: Context): List<TriviaAssetQuestion> {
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
            cachedQuestions = parsed
            return parsed
        }
    }
}
