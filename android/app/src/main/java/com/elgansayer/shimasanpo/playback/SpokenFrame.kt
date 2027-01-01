package com.elgansayer.shimasanpo.playback

import androidx.media3.common.Player
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.tts.DeviceSpeechRenderer

/** Read only on the main thread while a line is displayed. */
internal data class SpokenFrame(
    val id: String?, val text: String, val lang: Lang,
    val position: Long, val duration: Long, val offset: Int?,
)

internal fun Player.spokenFrame(
    renderer: DeviceSpeechRenderer, id: String?, text: String, lang: Lang,
): SpokenFrame? {
    if (playbackState != Player.STATE_READY) return null
    val name = currentMediaItem?.localConfiguration?.uri?.lastPathSegment ?: return null
    val ms = currentPosition.coerceAtLeast(0)
    return SpokenFrame(id, text, lang, ms, duration, renderer.boundary(name, ms))
}
