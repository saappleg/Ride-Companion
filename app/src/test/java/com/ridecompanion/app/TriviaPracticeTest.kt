package com.ridecompanion.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TriviaPracticeTest {
    @Test fun spanishPracticeAssetHasVariedValidQuestions() {
        val questions = loadAsset("trivia-practice-es.tsv")
        assertTrue("Expected at least 80 Spanish questions", questions.size >= 80)
        assertEquals(questions.size, questions.map { it.id }.toSet().size)
        assertEquals(questions.size, questions.map { it.prompt.lowercase() }.toSet().size)
        questions.forEach { question ->
            assertTrue(question.id.startsWith("es_"))
            assertTrue(question.prompt.length >= 8)
            assertTrue(question.answer.isNotBlank())
            assertTrue(question.topic.isNotBlank())
            assertTrue(TriviaAssetRepository.matches(question.answer, question.answer))
        }
        assertTrue(questions.map { it.topic }.toSet().size >= 8)
    }

    @Test fun parsesSpanishAssetWithoutSkippingRows() {
        val file = assetFile("trivia-practice-es.tsv")
        val result = file.bufferedReader(Charsets.UTF_8).useLines { TriviaAssetRepository.parseLines(it) }
        assertEquals(0, result.skipped)
        assertTrue(result.questions.size >= 80)
        assertTrue(result.questions.any { it.prompt == "¿Cuál es la capital de España?" && it.answer == "Madrid" })
    }

    @Test fun skipsMalformedAndDuplicateRows() {
        val result = TriviaAssetRepository.parseLines(sequenceOf(
            "#ride-companion-trivia-v1",
            "es_ok\tGeneral\t¿Cuánto es dos más dos?\tcuatro",
            "es_ok\tGeneral\t¿Cuánto es tres más tres?\tseis",
            "es_dup_prompt\tGeneral\t¿Cuánto es dos más dos?\t4",
            "es_short\tGeneral\tCorto\tx",
            "es_fields\tGeneral\tsolo dos campos",
        ))
        assertEquals(1, result.questions.size)
        assertEquals(4, result.skipped)
        assertEquals("es_ok", result.questions.single().id)
    }

    @Test fun selectsAssetByLanguageCode() {
        assertEquals(TriviaAssetRepository.ENGLISH_ASSET, TriviaAssetRepository.assetNameFor("en"))
        assertEquals(TriviaAssetRepository.ENGLISH_ASSET, TriviaAssetRepository.assetNameFor(""))
        assertEquals(TriviaAssetRepository.SPANISH_ASSET, TriviaAssetRepository.assetNameFor("es"))
        assertEquals(TriviaAssetRepository.SPANISH_ASSET, TriviaAssetRepository.assetNameFor("ES-mx"))
    }

    @Test fun matchesSpanishArticlesAndDiacritics() {
        assertTrue(TriviaAssetRepository.matches("la luna", "Luna"))
        assertTrue(TriviaAssetRepository.matches("Luna", "la Luna"))
        assertTrue(TriviaAssetRepository.matches("el oxigeno", "oxígeno"))
        assertTrue(TriviaAssetRepository.matches("unos Andes", "Andes"))
        assertTrue(TriviaAssetRepository.matches("una manzana", "manzana"))
        assertTrue(TriviaAssetRepository.matches("EL OCEANO PACIFICO", "océano Pacífico"))
        assertTrue(TriviaAssetRepository.matches("  ¡Madrid!  ", "madrid"))
        assertFalse(TriviaAssetRepository.matches("casa de la playa", "casa de playa"))
        assertFalse(TriviaAssetRepository.matches("", "Luna"))
    }

    private fun loadAsset(name: String): List<TriviaAssetQuestion> =
        assetFile(name).bufferedReader(Charsets.UTF_8).useLines { TriviaAssetRepository.parseLines(it).questions }

    private fun assetFile(name: String): File {
        val candidates = listOf(
            File("src/main/assets/$name"),
            File("app/src/main/assets/$name"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("Could not find bundled asset $name in ${candidates.map { it.absolutePath }}")
    }
}
