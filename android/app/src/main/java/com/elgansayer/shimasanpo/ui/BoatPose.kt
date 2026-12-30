package com.elgansayer.shimasanpo.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

internal data class BoatPose(
    val x: Float, val y: Float, val width: Float, val height: Float, val tilt: Float, val wake: Float,
)

/** The postcard is 3:1, the player inset 1.6:1 or narrower. Keep the lighthouse in view as the crop changes. */
internal fun boatPose(w: Float, h: Float, position: Float, arrival: Float, velocity: Float): BoatPose {
    val crop = ((3f - w / h) / (3f - 1.6f)).coerceIn(0f, 1f)
    val width = minOf(w * lerp(.25f, .46f, crop), h * .88f)
    val height = width * 384f / 420f
    val start = lerp(.115f, .074f, crop)
    val distance = lerp(.34f, .258f, crop)
    val bob = if (arrival < 1f) sin(arrival * 2f * PI.toFloat()) else 0f
    val launch = if (arrival < 1f) sin(arrival * PI.toFloat()) else 0f
    val wake = (launch + velocity * 2f).coerceIn(-1f, 1f)
    return BoatPose(
        x = w * (start + position * distance) - width * (1f - arrival) * .14f,
        y = h - height * (1.07f + .035f * bob + .035f * abs(wake)),
        width = width, height = height, tilt = -3f * bob - 3f * wake, wake = wake,
    )
}

/** Foam trails the stern as the line changes, including on a backwards seek. */
internal fun DrawScope.drawWake(boat: BoatPose, color: Color) {
    val strength = abs(boat.wake)
    val unit = boat.width
    val direction = if (boat.wake > 0f) -1 else 1
    val x = boat.x + unit * (.5f + direction * .23f)
    val y = boat.y + boat.height * .9f
    val ink = color.copy(alpha = .8f * strength)
    val foam = Path()
    fun ripple(offset: Float, length: Float, depth: Float) {
        val left = x + direction * unit * offset
        val top = y + depth * unit
        val reach = direction * unit * length * strength
        foam.moveTo(left, top)
        foam.quadraticTo(left + reach * .36f, top - unit * .03f, left + reach, top + unit * .025f)
        foam.quadraticTo(left + reach * .32f, top + unit * .014f, left, top + unit * .032f)
        foam.close()
    }
    ripple(.02f, .34f, 0f)
    ripple(.11f, .21f, .054f)
    drawPath(foam, ink)
    drawCircle(ink, .021f * unit * strength, Offset(x + direction * unit * .24f * strength, y - unit * .05f))
}
