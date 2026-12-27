package com.elgansayer.shimasanpo.core.plus

import com.elgansayer.shimasanpo.core.ai.AiAccess
import com.elgansayer.shimasanpo.core.ai.AiFailure
import com.elgansayer.shimasanpo.core.ai.AiService
import com.elgansayer.shimasanpo.core.ai.AiTerms
import com.elgansayer.shimasanpo.core.ai.ChatText
import com.elgansayer.shimasanpo.core.ai.ConsentRecord
import com.elgansayer.shimasanpo.core.playback.SpeechFailure
import com.elgansayer.shimasanpo.core.providers.HttpRequest
import com.elgansayer.shimasanpo.core.providers.HttpResponse
import com.elgansayer.shimasanpo.core.providers.HttpTransport
import com.elgansayer.shimasanpo.core.providers.ProviderEndpoints
import com.elgansayer.shimasanpo.core.providers.ProviderId
import com.elgansayer.shimasanpo.core.providers.ProviderSettings
import com.elgansayer.shimasanpo.core.providers.SpeechProviders
import com.elgansayer.shimasanpo.core.walk.Lang
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PlusTest {
    private val url = "https://plus.example.com"
    private val sent = ArrayList<HttpRequest>()

    private fun server(status: Int, body: ByteArray) = object : HttpTransport {
        override suspend fun execute(request: HttpRequest): HttpResponse { sent += request; return HttpResponse(status, emptyMap(), body) }
    }
    private fun server(status: Int, body: String) = server(status, body.toByteArray())
    private val terms = AiTerms.of(AiService.PLUS)
    private val access = AiAccess(ConsentRecord(true, terms.version, 1), "purchase-token")

    @Test fun billingPeriodsReadAsWords() {
        assertEquals(listOf("month", "3 months", "year", "week"), listOf("P1M", "P3M", "P1Y", "P1W").map(Plus::period))
        assertEquals(listOf("7 days", "1 month"), listOf("P7D", "P1M").map(Plus::length))
        assertEquals("P1M2D", Plus.period("P1M2D"))
    }

    @Test fun textGoesToTheServerWithThePurchaseAsTheKey() = runBlocking {
        val reply = """{"choices":[{"message":{"content":"{\"ttsText\":\"駅\",\"kana\":\"えき\",\"english\":\"station\"}"},"finish_reason":"stop"}]}"""
        assertEquals("駅", ChatText(AiService.PLUS, "plus", url, server(200, reply)).translate("station", Lang.JA, access).japanese)
        val request = sent.single()
        assertEquals("$url/v1/chat/completions", request.url)
        assertEquals("Bearer purchase-token", request.headers["Authorization"])
        assertFalse(request.url.contains("purchase-token"))
        assertEquals("json_schema", Json.parseToJsonElement(request.body!!.decodeToString()).jsonObject["response_format"]!!.jsonObject["type"]!!.jsonPrimitive.content)
    }

    @Test fun speechNamesOnlyTheLanguage() = runBlocking {
        val speech = SpeechProviders(server(200, ByteArray(4800)), ProviderEndpoints(plus = url))
        val config = speech.resolve(ProviderId.PLUS, ProviderSettings(), Lang.JA)
        speech.synthesize(config, "おはよう", 0.9f, "purchase-token")
        val body = Json.parseToJsonElement(sent.single().body!!.decodeToString()).jsonObject.mapValues { it.value.jsonPrimitive.content }
        assertEquals(mapOf("model" to "plus", "voice" to "ja", "input" to "おはよう", "response_format" to "pcm", "speed" to "0.9"), body)
        assertEquals("$url/v1/audio/speech", sent.single().url)
    }

    @Test fun nothingIsSentWithoutASubscriptionOrAgreement() {
        val client = ChatText(AiService.PLUS, "plus", url, server(200, "{}"))
        for (a in listOf(AiAccess(null, "purchase-token"), AiAccess(ConsentRecord(true, terms.version, 1), null))) {
            val e = assertThrows(AiFailure::class.java) { runBlocking { client.translate("station", Lang.JA, a) } }
            assertEquals(AiFailure.Kind.NOT_ALLOWED, e.kind)
        }
        assertThrows(SpeechFailure.Provider::class.java) {
            runBlocking { SpeechProviders(server(200, ""), ProviderEndpoints(plus = url)).let { it.synthesize(it.resolve(ProviderId.PLUS, ProviderSettings(), Lang.JA), "はい", 1f, "") } }
        }
        assertTrue(sent.isEmpty())
    }

    @Test fun refusalsSayWhatToDo() {
        for ((status, words) in listOf(401 to "Check again", 402 to "starts again next month", 504 to "complete answer")) {
            val text = assertThrows(AiFailure::class.java) { runBlocking { ChatText(AiService.PLUS, "plus", url, server(status, "{}")).translate("station", Lang.JA, access) } }
            assertTrue(text.message!!.contains(words))
            assertEquals("not tried again by itself", 1, sent.size)
            val voice = SpeechProviders(server(status, "{}"), ProviderEndpoints(plus = url))
            val spoken = assertThrows(SpeechFailure.Provider::class.java) { runBlocking { voice.synthesize(voice.resolve(ProviderId.PLUS, ProviderSettings(), Lang.JA), "はい", 1f, "t") } }
            assertTrue(spoken.message!!.contains(words))
            assertEquals(2, sent.size)
            sent.clear()
        }
    }

    @Test fun readsTheAllowance() = runBlocking {
        val a = Plus.allowance(url, "t", server(200, """{"until":1,"used":{"text":50,"speech":999},"limit":{"text":200,"speech":1000}}"""))
        assertEquals(listOf(25, 99, 100), listOf(PlusAllowance.percent(a.textUsed, a.textLimit), PlusAllowance.percent(a.speechUsed, a.speechLimit), PlusAllowance.percent(5, 5)))
        assertNull(PlusAllowance.percent(0, 0))
        assertThrows(AiFailure::class.java) { runBlocking { Plus.allowance(url, "t", server(200, "[]")) } }
        assertThrows(AiFailure::class.java) { runBlocking { Plus.allowance(url, "t", server(401, "{}")) } }
        Unit
    }

    @Test fun thePlusServerNeedsHttps() {
        assertThrows(IllegalArgumentException::class.java) { ProviderEndpoints(plus = "http://plus.example.com") }
        assertThrows(IllegalArgumentException::class.java) { ChatText(AiService.PLUS, "plus", "http://plus.example.com") }
    }
}
