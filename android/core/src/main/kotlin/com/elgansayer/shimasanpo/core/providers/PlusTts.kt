package com.elgansayer.shimasanpo.core.providers

import com.elgansayer.shimasanpo.core.walk.Lang
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The voice of the subscription. The server chooses the model and the speaker for each language. */
class PlusTts(private val http: ProviderHttp, private val endpoints: ProviderEndpoints, private val timeouts: ProviderTimeouts) {

    fun config(lang: Lang) = VoiceConfig(ProviderId.PLUS, "${endpoints.plus}/v1/audio/speech", "plus", if (lang == Lang.EN) "en" else "ja", lang)

    suspend fun synthesize(c: VoiceConfig, text: String, speed: Float, key: String): ProviderAudio {
        val body = buildJsonObject {
            put("model", c.model)
            put("voice", c.voice)
            put("input", text)
            put("response_format", "pcm")
            put("speed", Speech.speedValue(speed))
        }
        val headers = ProviderHttp.JSON_HEADERS + ("Authorization" to "Bearer $key")
        val response = http.call(HttpRequest("POST", c.endpoint, headers, body.toString().toByteArray(), timeouts.synthesisMs), ProviderId.PLUS)
        return ProviderAudioDecoder.fromPcm16(response.body, OpenAiTts.PCM_RATE, 1, ProviderId.PLUS.label)
    }
}
