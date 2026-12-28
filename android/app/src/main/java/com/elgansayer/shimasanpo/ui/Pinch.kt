package com.elgansayer.shimasanpo.ui

import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.data.NativeSettings
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import kotlin.math.abs
import kotlin.math.roundToInt

/** The app text size, in percent, after two fingers spread by [zoom]: a step of the slider that sets the same size. */
internal fun pinched(from: Int, zoom: Float): Int = ((from * zoom / STEP).roundToInt() * STEP).coerceIn(NativeSettings.TEXT_SCALE)
private const val STEP = 5
/** Fingers that only rest on the screen, or scroll it together, do not change the size. */
private const val SLOP = 0.08f

/**
 * Two fingers change the size of all app text, as they do in a photo or a web page. The new size shows
 * while the fingers move and is applied when they lift, so the text does not jump under them. The
 * slider in the display options does the same for anyone who cannot pinch.
 */
@Composable
fun PinchToResize(model: AppModel, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val native by model.native.collectAsStateWithLifecycle()
    val now by rememberUpdatedState(native.textScale)
    var draft by remember { mutableStateOf<Int?>(null) }
    Box(
        if (!native.display.pinch) modifier else modifier.pointerInput(Unit) {
            awaitEachGesture {
                var zoom = 1f
                var pinching = false
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.changes.count { it.pressed } < 2) { if (pinching) event.changes.forEach { it.consume() }; continue }
                    zoom *= event.calculateZoom()
                    val apart = event.calculateCentroidSize(useCurrent = false)
                    if (abs(zoom - 1f) > SLOP && abs(zoom - 1f) * apart > viewConfiguration.touchSlop) pinching = true
                    if (pinching) {
                        draft = pinched(now, zoom)
                        event.changes.forEach { it.consume() }
                    }
                } while (event.changes.any { it.pressed })
                draft?.let { size -> model.native { it.copy(textScale = size) } }
                draft = null
            }
        },
    ) {
        content()
        draft?.let { size ->
            Text(
                "Text size $size%",
                Modifier.align(Alignment.Center).clip(Radius.lg).background(Ri.c.textPrimary).border(2.dp, Ri.c.bg, Radius.lg).padding(horizontal = Space.xl, vertical = Space.lg),
                style = MaterialTheme.typography.headlineMedium, color = Ri.c.bg,
            )
        }
    }
}
