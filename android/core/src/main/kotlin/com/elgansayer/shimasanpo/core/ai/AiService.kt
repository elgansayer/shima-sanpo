package com.elgansayer.shimasanpo.core.ai

import com.elgansayer.shimasanpo.core.providers.LocalEndpoint
import java.net.URI

/** One model a service offers, as its own list names it. */
data class AiModel(val id: String, val label: String)

/**
 * Who answers the Coach, the Lab and the AI translator. The learner pays the company directly with
 * their own key, runs [SERVER] on their own computer for nothing, or subscribes to [PLUS] where the
 * build offers it.
 */
enum class AiService(
    /** Kept in settings and consent records; never change one. */
    val id: String,
    val label: String,
    /** SecretStore name of the key. The voices of the same company use the same key. */
    val keyName: String,
    /** Where the learner makes a key. */
    val keyUrl: String?,
    /** Where requests go; empty for the learner's own address. */
    val base: String,
    /** A small, quick model to start with. The learner can choose another. */
    val prefer: Regex?,
) {
    GEMINI("gemini", "Google Gemini", "geminiKey", "https://aistudio.google.com/apikey", "https://generativelanguage.googleapis.com", null),
    OPENAI("openai", "OpenAI", "openaiKey", "https://platform.openai.com/api-keys", "https://api.openai.com/v1", Regex("^gpt-[\\d.]+-mini$")),
    CLAUDE("claude", "Claude (Anthropic)", "claudeKey", "https://platform.claude.com/settings/keys", "https://api.anthropic.com", Regex("haiku")),
    OPENROUTER("openrouter", "OpenRouter", "openrouterKey", "https://openrouter.ai/settings/keys", "https://openrouter.ai/api/v1", Regex("^openai/gpt-[\\d.]+-mini$")),
    MISTRAL("mistral", "Mistral", "mistralKey", "https://console.mistral.ai/api-keys", "https://api.mistral.ai/v1", Regex("^mistral-small-latest$")),
    DEEPSEEK("deepseek", "DeepSeek", "deepseekKey", "https://platform.deepseek.com/api_keys", "https://api.deepseek.com", Regex("flash|chat")),
    GROQ("groq", "Groq", "groqKey", "https://console.groq.com/keys", "https://api.groq.com/openai/v1", Regex("gpt-oss|llama")),
    XAI("xai", "xAI (Grok)", "xaiKey", "https://console.x.ai", "https://api.x.ai/v1", Regex("fast|mini")),
    /** Ollama, LM Studio or any server with the OpenAI chat interface. Its key is optional. */
    SERVER("server", "My own AI server", "aiServerKey", null, "", null),
    /** The developer's server for subscribers. Its key is the Google Play purchase; its address comes with the build. */
    PLUS("plus", "Shima Sanpo Plus", "plusToken", null, "", null);

    val needsKey: Boolean get() = this != SERVER
    /** Gemini uses the model the app was made for and Plus the one it pays for; the others have a list to choose from. */
    val choosesModel: Boolean get() = this != GEMINI && this != PLUS

    companion object {
        fun of(id: String?): AiService = entries.firstOrNull { it.id == id } ?: GEMINI
    }
}

/** Models that can answer with text, the newest first and the service's quick one at the top. */
object AiModels {
    private val NOT_FOR_TEXT = Regex("embed|tts|audio|image|whisper|dall-e|moderation|realtime|transcribe|sora|codex|voxtral|ocr|guard|video", RegexOption.IGNORE_CASE)
    private val DIGITS = Regex("\\d+")

    /** Numbers compare by value, so `gpt-10` is newer than `gpt-9`. */
    private fun sortKey(id: String) = id.lowercase().replace(DIGITS) { it.value.take(12).padStart(12, '0') }

    fun order(models: List<AiModel>, prefer: Regex?): List<AiModel> {
        val sorted = models.filter { !NOT_FOR_TEXT.containsMatchIn(it.id) }.distinctBy { it.id }.sortedByDescending { sortKey(it.id) }
        val first = prefer?.let { p -> sorted.firstOrNull { p.containsMatchIn(it.id) } } ?: return sorted
        return listOf(first) + (sorted - first)
    }
}

/** The address of the learner's own server: HTTPS anywhere, or plain HTTP inside this phone. */
object ServerAddress {
    const val DEFAULT_AI = "http://127.0.0.1:11434"

    /** Without a trailing slash or `/v1`, or null when the app must not send anything there. */
    fun normalise(value: String): String? = LocalEndpoint.normalise(value)?.removeSuffix("/v1") ?: https(value)?.removeSuffix("/v1")

    /** An HTTPS address without credentials, query or fragment; null for anything else. */
    fun https(value: String): String? = try {
        val u = URI(value.trim())
        when {
            u.scheme != "https" || u.host.isNullOrEmpty() || u.userInfo != null || u.rawQuery != null || u.rawFragment != null -> null
            else -> "https://${u.host}${if (u.port >= 0) ":${u.port}" else ""}${(u.rawPath ?: "").trimEnd('/')}"
        }
    } catch (_: Exception) { null }
}
