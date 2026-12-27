package com.elgansayer.shimasanpo.core.ai

import com.elgansayer.shimasanpo.core.providers.MockProviderServer
import com.elgansayer.shimasanpo.core.providers.MockProviderServer.Reply
import com.elgansayer.shimasanpo.core.walk.Lang
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Claude, the OpenAI-style services and the learner's own server against a loopback mock server. */
class AiServicesTest {
    private val server = MockProviderServer()
    private val key = "test-key-123"

    @After fun close() = server.close()

    private fun access(service: AiService, k: String? = key) = AiAccess(ConsentRecord(true, AiTerms.of(service).version, 1L), k)
    private fun json(o: JsonObject, status: Int = 200) = Reply(status, o.toString().toByteArray(), "application/json")
    private fun chat(service: AiService, model: String = "m") = ChatText(service, model, server.base, retryDelaysMs = listOf(1, 1))
    private fun claude() = ClaudeText("claude-test", server.base, retryDelaysMs = listOf(1, 1))

    private val line = """{"kana":"えき は どこ です か。","ttsText":"駅はどこですか。","english":"Where is the station?","note":"どこ asks where."}"""

    private fun chatReply(text: String, finish: String = "stop") = json(buildJsonObject {
        putJsonArray("choices") { addJsonObject { put("finish_reason", finish); putJsonObject("message") { put("content", text) } } }
    })

    private fun claudeReply(text: String, stop: String = "end_turn") = json(buildJsonObject {
        put("stop_reason", stop)
        putJsonArray("content") { addJsonObject { put("type", "thinking"); put("thinking", "") }; addJsonObject { put("type", "text"); put("text", text) } }
    })

    private fun expect(kind: AiFailure.Kind? = null, block: suspend () -> Unit): AiFailure {
        try { runBlocking { block() } } catch (e: AiFailure) {
            if (kind != null) assertEquals(kind, e.kind)
            assertFalse("no key, address or reply in the message: ${e.message}", listOf(key, "127.0.0.1", "secret-body").any { it in e.message!! })
            return e
        }
        fail("expected AiFailure"); throw AssertionError()
    }

    @Test fun translatesWithAnOpenAiStyleService() = runBlocking {
        server.handler = { chatReply("```json\n$line\n```") }
        val t = chat(AiService.MISTRAL).translate(" Where is the station? ", Lang.JA, access(AiService.MISTRAL))
        assertEquals("駅はどこですか。", t.japanese)
        assertEquals("えき は どこ です か。", t.kana)
        assertEquals("Where is the station?", t.english)
        val r = server.requests.single()
        assertEquals("/chat/completions", r.rawPath)
        assertEquals("Bearer $key", r.header("authorization"))
        assertEquals("json_object", r.json()["response_format"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        val messages = r.json()["messages"]!!.jsonArray
        assertTrue("the shape is in the prompt", messages[0].jsonObject["content"]!!.jsonPrimitive.content.contains("\"ttsText\""))
        assertTrue(messages[1].jsonObject["content"]!!.jsonPrimitive.content.contains("into Japanese: \"Where is the station?\""))
    }

    @Test fun openAiAndClaudeGetAClosedSchema() = runBlocking {
        server.handler = { chatReply(line) }
        chat(AiService.OPENAI).chat(emptyList(), "N5", access(AiService.OPENAI))
        val format = server.requests.single().json()["response_format"]!!.jsonObject["json_schema"]!!.jsonObject
        assertEquals(JsonPrimitive(false), format["schema"]!!.jsonObject["additionalProperties"])

        server.handler = { claudeReply(line) }
        claude().chat(emptyList(), "N5", access(AiService.CLAUDE))
        val r = server.requests.last()
        assertEquals("/v1/messages", r.rawPath)
        assertEquals(key, r.header("x-api-key"))
        assertEquals("2026-10-21", r.header("anthropic-version"))
        val body = r.json()
        assertNull("this version refuses sampling settings", body["temperature"])
        assertEquals(JsonPrimitive(false), body["output_config"]!!.jsonObject["format"]!!.jsonObject["schema"]!!.jsonObject["additionalProperties"])
    }

    @Test fun nestedObjectsAreClosedToo() {
        val token = closed(AiPrompts.ISLAND_SCHEMA).jsonObject["properties"]!!.jsonObject["sentences"]!!.jsonObject["items"]!!.jsonObject["properties"]!!.jsonObject["tokens"]!!.jsonObject["items"]!!.jsonObject
        assertEquals(JsonPrimitive(false), token["additionalProperties"])
    }

    @Test fun ownServerNeedsNoKeyAndDoesNotThink() = runBlocking {
        server.handler = { r -> if (r.rawPath == "/v1/models") json(buildJsonObject { putJsonArray("data") { addJsonObject { put("id", "nomic-embed-text") }; addJsonObject { put("id", "qwen:8b") } } }) else chatReply("<think>{hm}</think>$line") }
        val own = chat(AiService.SERVER, "qwen:8b")
        assertEquals(listOf(AiModel("qwen:8b", "qwen:8b")), own.models(access(AiService.SERVER, null)))
        assertEquals("Where is the station?", own.word("駅", "駅はどこですか。", access(AiService.SERVER, null)).english)
        val r = server.requests.last()
        assertEquals("/v1/chat/completions", r.rawPath)
        assertNull(r.header("authorization"))
        assertEquals("none", r.json()["reasoning_effort"]!!.jsonPrimitive.content)
    }

    @Test fun modelListsStartWithTheQuickOne() {
        val ids = listOf("gpt-9", "gpt-10", "gpt-5.4-mini", "gpt-4o-mini-tts", "text-embedding-3", "gpt-10")
        assertEquals(listOf("gpt-5.4-mini", "gpt-10", "gpt-9"), AiModels.order(ids.map { AiModel(it, it) }, AiService.OPENAI.prefer).map { it.id })
    }

    @Test fun consentToOneServiceDoesNotOpenAnother() {
        server.handler = { chatReply(line) }
        expect(AiFailure.Kind.NOT_ALLOWED) { chat(AiService.GROQ).translate("Hello", Lang.JA, access(AiService.OPENAI)) }
        expect(AiFailure.Kind.NOT_ALLOWED) { claude().translate("Hello", Lang.JA, access(AiService.GEMINI)) }
        expect(AiFailure.Kind.NOT_ALLOWED) { claude().translate("Hello", Lang.JA, access(AiService.CLAUDE, " ")) }
        expect(AiFailure.Kind.NOT_ALLOWED) { chat(AiService.GROQ, "").translate("Hello", Lang.JA, access(AiService.GROQ)) }
        expect(AiFailure.Kind.INPUT) { claude().translate("  ", Lang.JA, access(AiService.CLAUDE)) }
        assertEquals(0, server.requests.size)
        assertEquals("every service has terms of its own", AiTerms.all.size, AiTerms.all.map { it.version }.toSet().size)
    }

    @Test fun failuresAreExplained() {
        server.handler = { Reply(429, """{"error":{"code":"insufficient_quota","message":"secret-body"}}""".toByteArray()) }
        assertEquals("Your OpenAI account has no credit left.", expect(AiFailure.Kind.PROVIDER) { chat(AiService.OPENAI).translate("Hello", Lang.JA, access(AiService.OPENAI)) }.message)
        assertEquals("an empty account is not asked again", 1, server.requests.size)

        server.handler = { Reply(401, "secret-body".toByteArray()) }
        assertTrue(expect { claude().translate("Hello", Lang.JA, access(AiService.CLAUDE)) }.message!!.startsWith("Claude rejected the API key"))
        server.handler = { claudeReply("", "refusal") }
        assertTrue(expect { claude().translate("Hello", Lang.JA, access(AiService.CLAUDE)) }.message!!.startsWith("Claude did not want"))
        server.handler = { chatReply(line, "length") }
        assertTrue(expect { chat(AiService.XAI).translate("Hello", Lang.JA, access(AiService.XAI)) }.message!!.contains("incomplete"))
        server.close()
        assertTrue(expect { chat(AiService.SERVER).translate("Hello", Lang.JA, access(AiService.SERVER, null)) }.message!!.startsWith("Could not connect to your AI server"))
    }

    @Test fun aBadReadingIsDroppedButTheTranslationStays() = runBlocking {
        server.handler = { claudeReply("""{"kana":"駅はどこ","ttsText":"駅はどこ","english":"Where's the station?","note":"駅 is a station."}""") }
        val t = claude().translate("Where's the station?", Lang.JA, access(AiService.CLAUDE))
        assertNull(t.kana)
        assertEquals("", t.note)
        assertEquals("Where's the station?", t.english)
    }

    @Test fun serverAddresses() {
        assertEquals("https://pc.tail.ts.net:8443/ai", ServerAddress.normalise(" https://pc.tail.ts.net:8443/ai/ "))
        assertEquals("http://127.0.0.1:11434", ServerAddress.normalise("http://127.0.0.1:11434/v1"))
        for (bad in listOf("http://192.168.1.5:11434", "https://user:pw@host", "ftp://host", "pc:11434", "", "https://host/?key=1")) assertNull(bad, ServerAddress.normalise(bad))
    }
}
