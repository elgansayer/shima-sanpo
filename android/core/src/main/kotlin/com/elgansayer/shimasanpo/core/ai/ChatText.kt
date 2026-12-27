package com.elgansayer.shimasanpo.core.ai

import com.elgansayer.shimasanpo.core.providers.HttpRequest
import com.elgansayer.shimasanpo.core.providers.HttpTransport
import com.elgansayer.shimasanpo.core.providers.UrlConnectionTransport
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** Every object closed (`additionalProperties: false`), which OpenAI and Claude require of a schema. */
internal fun closed(schema: JsonElement): JsonElement = when (schema) {
    is JsonObject -> {
        val inner = schema.mapValues { (_, v) -> closed(v) }
        JsonObject(if (AiText.string(schema["type"]) == "object") inner + ("additionalProperties" to JsonPrimitive(false)) else inner)
    }
    is JsonArray -> JsonArray(schema.map(::closed))
    else -> schema
}

private val JSON_TYPE = mapOf("Content-Type" to "application/json")

/** A list reply `{"data": [{"id": …}]}`, the shape every service here uses for its models. */
private fun modelsIn(reply: JsonObject, name: String, prefer: Regex?): List<AiModel> = AiModels.order(
    (reply["data"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }.mapNotNull { m ->
        val id = AiText.string(m["id"])?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        AiModel(id, AiText.string(m[name])?.takeIf { it.isNotBlank() } ?: id)
    },
    prefer,
)

/**
 * Services with the OpenAI chat interface: OpenAI, OpenRouter, Mistral, DeepSeek, Groq, xAI, and
 * the learner's own server (Ollama, LM Studio). The key travels only in the `Authorization` header.
 */
class ChatText(
    service: AiService,
    private val model: String,
    /** The learner's address for [AiService.SERVER]; tests use a loopback mock server. */
    base: String = service.base,
    transport: HttpTransport = UrlConnectionTransport(maxResponseBytes = MAX_REPLY),
    retryDelaysMs: List<Long> = listOf(600, 1200),
    /** The learner's own server may first have to load the model. */
    private val timeoutMs: Int = if (service == AiService.SERVER) 180_000 else 90_000,
) : AiClient(service) {
    private val own = service == AiService.SERVER
    private val base = if (own || service == AiService.PLUS) "$base/v1" else base
    private val http = AiHttp(transport, retryDelaysMs, if (own) "Your AI server" else service.label, own, service == AiService.PLUS)

    init { requireSafe(base) }

    private fun headers(key: String) = if (key.isEmpty()) JSON_TYPE else JSON_TYPE + ("Authorization" to "Bearer $key")

    /** These hold a model to a schema. The others promise only JSON, so the prompt says which. */
    private val takesSchema = own || service == AiService.OPENAI || service == AiService.PLUS

    override suspend fun ask(prompt: String, schema: JsonObject, access: AiAccess, instructions: String): JsonElement {
        val key = access.authorise(service)
        if (model.isBlank()) throw AiFailure("Choose a model for ${service.label} in the AI helper settings first.", AiFailure.Kind.NOT_ALLOWED)
        val shape = closed(schema)
        val body = buildJsonObject {
            put("model", model)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "system")
                    put("content", if (takesSchema) instructions else "$instructions Answer only with JSON that follows this JSON Schema: $shape")
                }
                addJsonObject { put("role", "user"); put("content", prompt) }
            }
            putJsonObject("response_format") {
                if (takesSchema) {
                    put("type", "json_schema")
                    putJsonObject("json_schema") { put("name", "answer"); put("strict", true); put("schema", shape) }
                } else put("type", "json_object")
            }
            if (own) {
                put("stream", false)
                // Thinking would make a small model take minutes for one word.
                put("reasoning_effort", "none")
            }
        }
        val reply = envelope(http.call(HttpRequest("POST", "$base/chat/completions", headers(key), body.toString().toByteArray(Charsets.UTF_8), timeoutMs)), service.label)
        val choice = (reply["choices"] as? JsonArray)?.firstOrNull() as? JsonObject
        if (AiText.string(choice?.get("finish_reason")) == "length") throw AiFailure("The AI response was incomplete. Try a shorter topic or excerpt.")
        return jsonIn(AiText.string((choice?.get("message") as? JsonObject)?.get("content")).orEmpty())
    }

    override suspend fun models(access: AiAccess): List<AiModel> {
        val key = access.authorise(service)
        return modelsIn(envelope(http.call(HttpRequest("GET", "$base/models", headers(key), timeoutMs = 15_000)), service.label), "name", service.prefer)
    }
}

/** Claude through the Messages API with the learner's own key, which travels only in `x-api-key`. */
class ClaudeText(
    private val model: String,
    private val base: String = AiService.CLAUDE.base,
    transport: HttpTransport = UrlConnectionTransport(maxResponseBytes = MAX_REPLY),
    retryDelaysMs: List<Long> = listOf(600, 1200),
    private val timeoutMs: Int = 120_000,
) : AiClient(AiService.CLAUDE) {
    private val http = AiHttp(transport, retryDelaysMs, "Claude")

    init { requireSafe(base) }

    private fun headers(key: String) = JSON_TYPE + mapOf("x-api-key" to key, "anthropic-version" to VERSION)

    override suspend fun ask(prompt: String, schema: JsonObject, access: AiAccess, instructions: String): JsonElement {
        val key = access.authorise(service)
        if (model.isBlank()) throw AiFailure("Choose a Claude model in the AI helper settings first.", AiFailure.Kind.NOT_ALLOWED)
        val body = buildJsonObject {
            put("model", model)
            put("max_tokens", 16_000)
            put("system", instructions)
            putJsonArray("messages") { addJsonObject { put("role", "user"); put("content", prompt) } }
            putJsonObject("output_config") { putJsonObject("format") { put("type", "json_schema"); put("schema", closed(schema)) } }
        }
        val reply = envelope(http.call(HttpRequest("POST", "$base/v1/messages", headers(key), body.toString().toByteArray(Charsets.UTF_8), timeoutMs)), "Claude")
        when (AiText.string(reply["stop_reason"])) {
            "refusal" -> throw AiFailure("Claude did not want to answer this. Change the text, then try again.")
            "max_tokens" -> throw AiFailure("The AI response was incomplete. Try a shorter topic or excerpt.")
            "schema_enforcement_failed" -> throw AiFailure("The AI response was not valid study data. Please try again.")
        }
        val text = (reply["content"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
            .filter { AiText.string(it["type"]) == "text" }.joinToString("") { AiText.string(it["text"]).orEmpty() }
        return jsonIn(text)
    }

    override suspend fun models(access: AiAccess): List<AiModel> {
        val key = access.authorise(service)
        return modelsIn(envelope(http.call(HttpRequest("GET", "$base/v1/models?limit=100", headers(key), timeoutMs = 15_000)), "Claude"), "display_name", service.prefer)
    }

    companion object {
        const val VERSION = "2026-10-21"
    }
}
