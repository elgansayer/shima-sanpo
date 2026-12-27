package com.elgansayer.shimasanpo.core.ai

import com.elgansayer.shimasanpo.core.providers.HttpRequest
import com.elgansayer.shimasanpo.core.providers.HttpResponse
import com.elgansayer.shimasanpo.core.providers.HttpTransport
import com.elgansayer.shimasanpo.core.providers.UrlConnectionTransport
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * Gemini text generation for the Coach and Lab (engine.js 495-544): the Interactions API with a
 * JSON schema, `store: false`, temperature 0.5 and a 60 second limit. The key travels only in the
 * `x-goog-api-key` header. Nothing is sent unless [AiAccess] allows it.
 */
class GeminiText(
    transport: HttpTransport = UrlConnectionTransport(maxResponseBytes = AiClient.MAX_REPLY),
    /** Production is HTTPS; tests use a loopback mock server. */
    private val base: String = "https://generativelanguage.googleapis.com",
    retryDelaysMs: List<Long> = listOf(600, 1200),
    private val timeoutMs: Int = 60_000,
    private val model: String = DEFAULT_MODEL,
) : AiClient(AiService.GEMINI) {
    init { requireSafe(base) }

    private val http = AiHttp(transport, retryDelaysMs, "Gemini")
    val endpoint: String get() = "$base/v1beta/interactions"

    /** engine.js 498-501: the request body and headers. */
    fun request(prompt: String, schema: JsonObject, key: String, instructions: String = AiPrompts.INSTRUCTIONS): HttpRequest {
        val body = buildJsonObject {
            put("model", model)
            put("store", false)
            put("system_instruction", instructions)
            put("input", prompt)
            putJsonObject("response_format") {
                put("type", "text")
                put("mime_type", "application/json")
                put("schema", schema)
            }
            putJsonObject("generation_config") {
                put("temperature", 0.5)
                put("max_output_tokens", 14000)
                put("thinking_level", "low")
            }
        }
        val headers = mapOf("Content-Type" to "application/json", "x-goog-api-key" to key, "Api-Revision" to API_REVISION)
        return HttpRequest("POST", endpoint, headers, body.toString().toByteArray(Charsets.UTF_8), timeoutMs)
    }

    /** engine.js 502-507: the model's text output, parsed as JSON. */
    fun parse(response: HttpResponse): JsonElement {
        val data = try {
            Json.parseToJsonElement(response.body.toString(Charsets.UTF_8)) as? JsonObject
        } catch (_: Exception) { null } ?: throw AiFailure("Gemini returned a reply this app could not read. Please try again.")
        val status = AiText.string(data["status"])
        if (status == "incomplete" || status == "failed") throw AiFailure("The AI response was incomplete. Try a shorter topic or excerpt.")
        val raw = (data["steps"] as? JsonArray).orEmpty()
            .mapNotNull { it as? JsonObject }
            .filter { AiText.string(it["type"]) == "model_output" }
            .flatMap { (it["content"] as? JsonArray).orEmpty() }
            .mapNotNull { it as? JsonObject }
            .filter { AiText.string(it["type"]) == "text" }
            .joinToString("") { AiText.string(it["text"]).orEmpty() }
        if (raw.isEmpty()) throw AiFailure("The AI returned no usable response. Please try again.")
        return try { Json.parseToJsonElement(raw) } catch (_: Exception) {
            throw AiFailure("The AI response was not valid study data. Please try again.")
        }
    }

    override suspend fun ask(prompt: String, schema: JsonObject, access: AiAccess, instructions: String): JsonElement {
        val key = access.authorise(service)
        return parse(http.call(request(prompt, schema, key, instructions)))
    }

    companion object {
        /** engine.js 517 `defaults.textModel`. */
        const val DEFAULT_MODEL = "gemini-3.8-flash"
        const val API_REVISION = "2026-05-20"
    }
}
