package com.elgansayer.shimasanpo.ui

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.elgansayer.shimasanpo.ui.theme.Ri
import kotlin.math.PI
import kotlin.math.sin

/** Keep the settled appearance immediately when app motion is reduced. */
@Composable
internal fun animateDecoration(value: Float, spec: AnimationSpec<Float>, label: String): State<Float> =
    if (Ri.display.reduceMotion) rememberUpdatedState(value) else animateFloatAsState(value, spec, label = label)

/** Split the play triangle into two bars. The button owns the current action, tooltip and focus. */
@Composable
internal fun PlayPauseMark(playing: Boolean, size: Dp) {
    val pause by animateDecoration(if (playing) 1f else 0f, tween(180), label = "Play or pause")
    val ink = LocalContentColor.current
    val shape = remember { Path() }
    Canvas(Modifier.size(size * Ri.iconScale)) {
        val f = pause
        val left = lerp(8f, 6f, f)
        val right = lerp(19f, 18f, f)
        val seam = lerp(8.5f, 5f, f)
        val tip = lerp(12f, 5f, f)
        shape.apply {
            rewind()
            moveTo(left, 5f)
            lineTo(lerp(13.5f, 10f, f), seam)
            lineTo(lerp(13.5f, 10f, f), 24f - seam)
            lineTo(left, 19f)
            close()
            moveTo(lerp(13.5f, 14f, f), seam)
            lineTo(right, tip)
            lineTo(right, 24f - tip)
            lineTo(lerp(13.5f, 14f, f), 24f - seam)
            close()
        }
        scale(this.size.width / 24f, pivot = Offset.Zero) { drawPath(shape, ink) }
    }
}

@Composable
internal fun FavouriteButton(lineId: String, saved: Boolean, subject: String = "", toggle: () -> Unit) {
    val what = if (subject.isBlank()) "" else " $subject"
    RiIconButton(if (saved) "Remove$what from favourites" else "Add$what to favourites", toggle, tint = Ri.c.warning) {
        key(lineId) { SaveMark(saved, if (saved) Icons.Filled.Star else Icons.Filled.StarBorder) }
    }
}

/** Settle a newly saved mark. Opening a saved item or undoing the save stays quiet. */
@Composable
internal fun SaveMark(saved: Boolean, icon: ImageVector) {
    val progress by animateDecoration(
        if (saved) 1f else 0f, if (saved) tween(320) else snap(), label = "Saved",
    )
    Icon(icon, null, Modifier.size(24.dp * Ri.iconScale).graphicsLayer {
        val lift = if (saved && progress < 1f) sin(progress * PI.toFloat()) else 0f
        scaleX = 1f + .24f * lift
        scaleY = scaleX
        rotationZ = -9f * lift
    })
}

/** Reveal the written answer at once. A tick writes itself, or the light comes on for a hint. */
@Composable
internal fun AnswerMark(correct: Boolean) {
    val entrance by rememberEntrance(420)
    val t = Ri.c
    val ink = if (correct) t.primary else t.amber.fg
    Box(Modifier.size(24.dp)) {
        if (!correct) Icon(Icons.Filled.Lightbulb, null, Modifier.matchParentSize(), tint = ink)
        Canvas(Modifier.matchParentSize()) {
            val f = entrance
            scale(size.width / 24f, pivot = Offset.Zero) {
                if (correct) {
                    drawCircle(ink, 10f, Offset(12f, 12f))
                    val elbow = Offset(10.2f, 16f)
                    val from = Offset(6.8f, 12.6f)
                    val to = Offset(17.4f, 8.8f)
                    val first = (f / .3f).coerceAtMost(1f)
                    val second = ((f - .3f) / .45f).coerceIn(0f, 1f)
                    drawLine(t.onPrimary, from, lerp(from, elbow, first), 2.2f, StrokeCap.Round)
                    if (second > 0f) drawLine(t.onPrimary, elbow, lerp(elbow, to, second), 2.2f, StrokeCap.Round)
                }
                // The upper rays leave the baseline and the text next to the icon clear.
                val phase = ((f - .28f) / .72f).coerceIn(0f, 1f)
                if (phase > 0f && phase < 1f) {
                    val length = 3f * sin(phase * PI.toFloat())
                    val center = Offset(12f, if (correct) 12f else 9f)
                    val radius = (if (correct) 11f else 8f) + 2f * phase
                    for (ray in rays) {
                        drawLine(ink, center + ray * radius, center + ray * (radius + length), 1.6f, StrokeCap.Round)
                    }
                }
            }
        }
    }
}

private val rays = listOf(Offset(-.92f, -.38f), Offset(-.5f, -.866f), Offset(.5f, -.866f), Offset(.92f, -.38f))
