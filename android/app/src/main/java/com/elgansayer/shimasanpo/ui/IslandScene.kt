package com.elgansayer.shimasanpo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.R
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import kotlin.math.sin

/** A large label on a very small phone can otherwise push the first action out of sight. */
@Composable
internal fun showActionFirst(): Boolean {
    val window = LocalWindowInfo.current.containerSize
    val height = with(LocalDensity.current) { window.height.toDp() }
    val short = if (window.width > window.height) height < 360.dp else height < 760.dp
    return short && Ri.fontScale > 1.5f
}

/** Keep the first action next to the view on a landscape phone, above the fold. */
@Composable
internal fun IslandPostcard(
    progress: Float?, modifier: Modifier = Modifier, islandId: String? = null, arrive: Boolean = true,
    content: @Composable () -> Unit,
) {
    RiCard(modifier, padding = 0.dp) {
        if (progress == null) {
            content()
            return@RiCard
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val window = LocalWindowInfo.current.containerSize
            val landscape = window.width > window.height
            val height = with(LocalDensity.current) { window.height.toDp() }
            // On a small phone at large type the illustration can displace the only
            // way into the app. All progress and actions are available in the text.
            if (showActionFirst() || (landscape && maxWidth < 500.dp)) {
                content()
            } else if (landscape && height < 640.dp) {
                // Measure the text first. A longer lesson name or larger font grows the view with it.
                val picture = .36f
                Box(Modifier.matchParentSize()) {
                    IslandScene(progress, Modifier.fillMaxWidth(picture).fillMaxHeight(), islandId, arrive = arrive)
                }
                Box(Modifier.fillMaxWidth().padding(start = maxWidth * picture)) { content() }
            } else {
                val pictureHeight = maxWidth / 3
                Column {
                    IslandScene(progress, Modifier.fillMaxWidth(), islandId, arrive = arrive, frameHeight = pictureHeight)
                    content()
                }
            }
        }
    }
}

/**
 * The boat travels towards the light as the learner advances through an island.
 * The line count is always given in text too. These illustrations are decorative.
 * All motion is finite and follows Android's animator duration scale.
 */
@Composable
internal fun IslandScene(
    progress: Float, modifier: Modifier, islandId: String?, arrive: Boolean = false, frameHeight: Dp? = null,
) {
    val route = progress.coerceIn(0f, 1f)
    val boat = remember(islandId) { Animatable(route) }
    val reduceMotion = Ri.display.reduceMotion
    LaunchedEffect(boat, route, reduceMotion) {
        if (reduceMotion) boat.snapTo(route)
        else if (boat.value != route) boat.animateTo(route, tween(600))
    }
    val arrival = rememberEntrance(850, arrive && (islandId == null || !joiningFromWelcome()))
    val otter = painterResource(R.drawable.otter_boat)
    val foam = if (Ri.c.dark) Ri.c.blue.fg else Ri.c.onPrimary
    val light = if (Ri.c.dark) Ri.c.amber.fg else Ri.c.amber.container
    Box(modifier.sharedIsland(islandId, frameHeight).clipToBounds()) {
        Image(
            painterResource(if (Ri.c.dark) R.drawable.island_night else R.drawable.island_day),
            contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            alignment = BiasAlignment(.44f, 0f),
        )
        // Reframe the original illustration at each size, without stretching it between shapes.
        Canvas(Modifier.matchParentSize()) {
            if (size.isEmpty()) return@Canvas
            val pose = boatPose(size.width, size.height, boat.value, arrival.value, boat.velocity)
            if (arrival.value < 1f) drawBeacon(arrival.value, light, foam)
            if (pose.wake != 0f) drawWake(pose, foam)
            translate(pose.x, pose.y) {
                val hull = Size(pose.width, pose.height)
                rotate(pose.tilt, hull.center) { with(otter) { draw(hull) } }
            }
        }
    }
}

/** A single glint in the lantern room, followed by its reflection on the water. */
private fun DrawScope.drawBeacon(phase: Float, light: Color, foam: Color) {
    // Match the Crop and BiasAlignment of both 1440 × 480 paintings, including landscape phones.
    val width = maxOf(size.width, 3f * size.height)
    val height = width / 3f
    val x = width * .785f + (size.width - width) * .72f
    val y = height * .245f + (size.height - height) * .5f
    fun pulse(start: Float, end: Float): Float =
        if (phase in start..end) sin((phase - start) / (end - start) * Math.PI.toFloat()) else 0f
    val glow = pulse(.18f, .94f)
    if (glow > 0f) {
        val center = Offset(x, y)
        val radius = height * .22f * glow
        val lamp = Brush.radialGradient(listOf(light, light.copy(alpha = 0f)), center, radius)
        drawCircle(lamp, radius, center)
        drawGlint(x, y, radius * .42f, light)
    }
    drawGlint(x - height * .036f, size.height * .83f, height * .046f * pulse(.48f, .98f), light)
    drawGlint(x + height * .076f, size.height * .91f, height * .026f * pulse(.68f, 1f), foam)
}

private fun DrawScope.drawGlint(cx: Float, cy: Float, r: Float, ink: Color) {
    if (r <= 0f) return
    val star = Path().apply {
        moveTo(cx, cy - r * 1.5f)
        lineTo(cx + r * .27f, cy - r * .27f)
        lineTo(cx + r, cy)
        lineTo(cx + r * .27f, cy + r * .27f)
        lineTo(cx, cy + r * 1.5f)
        lineTo(cx - r * .27f, cy + r * .27f)
        lineTo(cx - r, cy)
        lineTo(cx - r * .27f, cy - r * .27f)
        close()
    }
    drawPath(star, ink)
}

// A restored screen already had its entrance. Never replay on Back, rotation or list recycling.
@Composable
internal fun rememberEntrance(duration: Int, play: Boolean = true): State<Float> {
    val reduceMotion = Ri.display.reduceMotion
    var seen by rememberSaveable { mutableStateOf(!play || reduceMotion) }
    val arrival = remember { Animatable(if (seen || reduceMotion) 1f else 0f) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            seen = true
            arrival.snapTo(1f)
        } else if (!seen) {
            seen = true
            arrival.animateTo(1f, tween(duration))
        }
    }
    return arrival.asState()
}

@Composable
internal fun ReadingOtter(modifier: Modifier) {
    Image(painterResource(R.drawable.otter_book), contentDescription = null, modifier = modifier)
}

/** A short message and one way forward, with room for a second action on a missed round. */
@Composable
internal fun OtterCard(celebrate: Boolean, content: @Composable ColumnScope.() -> Unit) {
    RiCard {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val picture: @Composable () -> Unit = {
                if (celebrate) StarOtter(Modifier.size(120.dp)) else ReadingOtter(Modifier.size(112.dp))
            }
            val gap = Arrangement.spacedBy(Space.md)
            if (maxWidth >= 500.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
                    picture()
                    Column(Modifier.weight(1f), gap, Alignment.CenterHorizontally, content)
                }
            } else {
                Column(Modifier.fillMaxWidth(), gap, Alignment.CenterHorizontally) {
                    picture()
                    content()
                }
            }
        }
    }
}

@Composable
internal fun StarOtter(modifier: Modifier) {
    val arrival = rememberEntrance(780)
    val t = Ri.c
    Box(modifier) {
        Image(
            painterResource(R.drawable.otter_star), contentDescription = null,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                val lift = sin(arrival.value * Math.PI.toFloat())
                translationY = -size.height * lift * .08f
                rotationZ = 5f * lift
                scaleX = 1f + .06f * lift
                scaleY = scaleX
            },
        )
        // Three little glints rise once. With animations disabled the final frame is still.
        Canvas(Modifier.matchParentSize()) {
            val f = arrival.value
            if (f <= 0f || f >= 1f) return@Canvas
            fun glint(x: Float, y: Float, start: Float, ink: Color) {
                val phase = ((f - start) / .68f).coerceIn(0f, 1f)
                val r = size.minDimension * .052f * sin(phase * Math.PI.toFloat())
                if (r <= 0f) return
                val cx = x * size.width
                val cy = (y - phase * .24f) * size.height
                drawGlint(cx, cy, r, ink)
            }
            glint(.12f, .4f, 0f, t.amber.fg)
            glint(.91f, .52f, .12f, t.violet.fg)
            glint(.15f, .85f, .28f, t.blue.fg)
        }
    }
}
