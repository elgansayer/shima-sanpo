package com.elgansayer.shimasanpo.tts.providers

import com.elgansayer.shimasanpo.core.playback.RenderRequest
import com.elgansayer.shimasanpo.core.playback.RenderedClip
import com.elgansayer.shimasanpo.core.playback.SpeechFailure
import com.elgansayer.shimasanpo.core.playback.SpeechRenderer
import com.elgansayer.shimasanpo.core.providers.ProviderId
import com.elgansayer.shimasanpo.core.providers.ProviderRouting
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.packs.VoicePacks
import com.elgansayer.shimasanpo.tts.DeviceSpeechRenderer

/**
 * Chooses the voice for each line.
 *
 * - The provider is used only when the learner chose it (setting `provider` is not "browser")
 *   AND consented to the current consent text. Otherwise every line uses [device].
 * - Japanese lines always go to a Japanese voice: the provider's (Azure refuses non-Japanese
 *   voices) or the device's Japanese voice. English lines never go to a Japanese-only provider.
 * - English lines follow the web's screen-off tracks: a cloud provider reads them with its English
 *   voice. VOICEVOX and AivisSpeech cannot, so English uses the device voice. With
 *   [englishWithProvider] false, English always uses the device voice (the web's live player).
 * - With no provider, a recorded voice ([packVoice]) reads the Japanese its downloaded levels hold.
 *   Everything else, such as English and the learner's own lines, uses [device].
 * - If the provider fails, the failure is thrown to the player. Nothing falls back to another
 *   voice or service on its own.
 */
class RoutedSpeechRenderer(
    private val device: DeviceSpeechRenderer,
    private val provider: ProviderSpeechRenderer,
    private val packs: VoicePacks,
    private val packVoice: suspend () -> String,
    private val englishWithProvider: Boolean = true,
) : SpeechRenderer {

    /** Where [lang] lines go now: a provider, or null for the device voice. */
    suspend fun routeFor(lang: Lang): ProviderId? {
        val p = provider.active() ?: return null
        return ProviderRouting.route(p, consented = true, lang = lang, englishWithProvider = englishWithProvider)
    }

    /** The recorded voice for [lang] lines now, or null. */
    private suspend fun recorded(lang: Lang): String? =
        if (lang == Lang.JA && provider.selected() == null) packVoice().takeIf { packs.name(it) != null } else null

    /** The name of the voice for [lang] lines, or null for the device voice. */
    suspend fun voiceName(lang: Lang): String? = routeFor(lang)?.label ?: recorded(lang)?.let(packs::name)

    override suspend fun render(request: RenderRequest): RenderedClip = try {
        routeFor(request.lang)?.let { provider.render(request, it) }
            ?: recorded(request.lang)?.let { voice -> packs.render(voice, request) }
            ?: device.render(request)
    } catch (_: LinkageError) {
        // A call this version of Android does not have is no Exception. It would end the app, and the
        // player would come back to the same line and end it again.
        throw SpeechFailure.Provider("This voice does not work on this version of Android. Choose another voice in Settings.", false)
    }

    /** Cache keys for [lang] text with the voice [render] would use now. */
    suspend fun keys(lang: Lang, speed: Float): (String) -> String {
        routeFor(lang)?.let { return provider.keys(it, lang, speed) }
        val voice = recorded(lang) ?: return device.keys(lang, speed)
        // A phone without a Japanese voice can still speak every line the recordings hold.
        val rest = try { Result.success(device.keys(lang, speed)) } catch (e: SpeechFailure) { Result.failure(e) }
        return { text -> packs.key(voice, text, speed) ?: rest.getOrThrow()(text) }
    }

    /** Same as [DeviceSpeechRenderer.reset], so existing `graph.renderer.reset()` calls keep working. */
    fun reset() = device.reset()

    override fun pin(keys: Set<String>) {
        // Both renderers normally share one ClipCache; pinning the same set twice is harmless.
        device.pin(keys)
        provider.pin(keys)
    }
}
