package com.elgansayer.shimasanpo.core.packs

import com.elgansayer.shimasanpo.core.content.RiJson
import com.elgansayer.shimasanpo.core.content.objects
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.security.MessageDigest

/** The Japanese of one level, recorded once with one voice. tools/voice-packs/build.py makes them. */
data class VoicePack(
    val id: String,
    /** Packs with the same voice are the levels of one choice. */
    val voice: String,
    val name: String,
    val level: String,
    /** The credit the voice's licence asks for; always shown with the voice. */
    val credit: String,
    /** A line this pack can speak, for trying the voice. */
    val sample: String,
    val clips: Int,
    val bytes: Long,
    val sha256: String,
    val url: String,
) {
    companion object {
        private val NAME = Regex("^[a-z0-9][a-z0-9-]{0,79}$")
        private val SHA = Regex("^[0-9a-f]{64}$")

        /** The packs of catalog.json. Every entry must be complete: an address or checksum is never guessed. */
        fun catalog(json: String): List<VoicePack> = RiJson.parseToJsonElement(json).jsonObject["packs"]!!.objects().map(::from).also { packs ->
            require(packs.map { it.id }.toSet().size == packs.size) { "two voice packs share an ID" }
            require(packs.map { it.voice to it.level }.toSet().size == packs.size) { "a voice has two packs for one level" }
        }

        private fun from(o: JsonObject): VoicePack {
            fun text(key: String) = requireNotNull(o[key]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }) { "voice pack without $key" }
            fun number(key: String) = requireNotNull(o[key]?.jsonPrimitive?.longOrNull?.takeIf { it > 0 }) { "voice pack without $key" }
            return VoicePack(
                text("id"), text("voice"), text("name"), text("level"), text("credit"), text("sample"),
                number("clips").toInt(), number("bytes"), text("sha256"), text("url"),
            ).also {
                require(NAME.matches(it.id) && NAME.matches(it.voice)) { "bad voice pack ID ${it.id}" }
                require(SHA.matches(it.sha256)) { "bad checksum for ${it.id}" }
                require(it.url.startsWith("https://")) { "${it.id} must be downloaded over HTTPS" }
            }
        }

        /** The clip of [text] inside a pack. Must match clip_name in tools/voice-packs/build.py. */
        fun clipName(text: String): String =
            MessageDigest.getInstance("SHA-256").digest("ja|$text".toByteArray()).joinToString("") { "%02x".format(it) }.take(32) + ".opus"
    }
}
