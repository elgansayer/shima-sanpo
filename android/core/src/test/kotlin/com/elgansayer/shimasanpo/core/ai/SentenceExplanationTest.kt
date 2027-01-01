package com.elgansayer.shimasanpo.core.ai

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotNull
import org.junit.Test

class SentenceExplanationTest {
    private val sentence = "帰ったら電話してね。"

    @Test fun validatesStructuredExplanationAndExactSourceSpans() {
        val result = SentenceExplanationResults.parse(Json.parseToJsonElement("""{
            "naturalMeaning":"When you get home, call me, okay?",
            "structure":"The first clause sets the time for the request.",
            "grammar":[
              {"text":"帰ったら","explanation":"The past form plus たら means when here.","sourceStart":0,"sourceEnd":4},
              {"text":"電話して","explanation":"A casual request to call.","sourceStart":4,"sourceEnd":8},
              {"text":"ね","explanation":"Softens the request.","sourceStart":8,"sourceEnd":9}],
            "register":"Casual and friendly."
        }"""), sentence)
        assertEquals("When you get home, call me, okay?", result.naturalMeaning)
        assertEquals(sentence.substring(0, 4), result.grammar[0].text)
        assertEquals(sentence.substring(4, 8), result.grammar[1].text)
        assertEquals(sentence.substring(8, 9), result.grammar[2].text)
    }

    @Test fun rejectsMalformedOrForgedSourceSpans() {
        val forged = """{"naturalMeaning":"ok","structure":"ok","grammar":[{"text":"帰る","explanation":"x","sourceStart":0,"sourceEnd":2}]}"""
        assertThrows(AiFailure::class.java) { SentenceExplanationResults.parse(Json.parseToJsonElement(forged), sentence) }
        val missing = """{"naturalMeaning":"ok","structure":"ok","grammar":[]}"""
        assertThrows(AiFailure::class.java) { SentenceExplanationResults.parse(Json.parseToJsonElement(missing), sentence) }
    }

    @Test fun rejectsSurrogatePairSplitOffsets() {
        val source = "A😀B"
        val json = """{"naturalMeaning":"ok","structure":"ok","grammar":[{"text":"😀","explanation":"emoji","sourceStart":1,"sourceEnd":2}]}"""
        assertThrows(AiFailure::class.java) { SentenceExplanationResults.parse(Json.parseToJsonElement(json), source) }
    }

    @Test fun rejectsLongSourceInsteadOfChangingItsOffsets() {
        assertThrows(AiFailure::class.java) { SentenceExplanationPrompt.make("x".repeat(1201), "ja", "en", null) }
    }

    @Test fun sendsOnlySelectedSentenceLanguagesAndOptionalMeaning() {
        val prompt = SentenceExplanationPrompt.make(sentence, "ja", "fr", "Tu rentres, appelle-moi.")
        assertTrue(prompt.contains("\"sentence\":\"$sentence\""))
        assertTrue(prompt.contains("\"studyLanguage\":\"ja\""))
        assertTrue(prompt.contains("\"meaningLanguage\":\"fr\""))
        assertTrue(prompt.contains("\"suppliedMeaning\":\"Tu rentres, appelle-moi.\""))
        assertTrue(prompt.contains("natural translation of the sentence into meaningLanguage"))
        assertTrue(prompt.contains("empty when not relevant"))
        assertTrue(prompt.contains("sentence-ending particles or softening"))
        assertTrue(prompt.contains("sourceStart/sourceEnd as zero-based UTF-16 offsets"))
        assertFalse(prompt.contains("Do not translate or alter the source sentence"))
        assertFalse(prompt.contains("island"))
        assertFalse(prompt.contains("credential"))
        val schema = SentenceExplanationPrompt.SCHEMA["required"]!!.toString()
        assertTrue(schema.contains("register"))
        assertTrue(schema.contains("ambiguity"))
        assertNotNull(SentenceExplanationPrompt.SCHEMA.toString())
        assertTrue(SentenceExplanationPrompt.make("  $sentence  ", "ja", "en", null).contains("\"sentence\":\"  $sentence  \""))
    }

    @Test fun preservesCancellationAndRequiresAiAccessBeforeTransport() {
        val consent = AiTerms.gemini
        val denied = AiAccess(null, "")
        val client = object : AiClient(AiService.GEMINI) {
            override suspend fun ask(prompt: String, schema: kotlinx.serialization.json.JsonObject, access: AiAccess, instructions: String): kotlinx.serialization.json.JsonElement {
                access.authorise(service)
                throw kotlinx.coroutines.CancellationException("test")
            }
        }
        kotlinx.coroutines.runBlocking {
            assertThrows(AiFailure::class.java) { kotlinx.coroutines.runBlocking { client.explainSentence(sentence, "ja", "en", null, denied) } }
            val allowed = AiAccess(ConsentRecord(true, consent.version, 1), "test-key")
            assertThrows(kotlinx.coroutines.CancellationException::class.java) { kotlinx.coroutines.runBlocking { client.explainSentence(sentence, "ja", "en", null, allowed) } }
        }
    }
}
