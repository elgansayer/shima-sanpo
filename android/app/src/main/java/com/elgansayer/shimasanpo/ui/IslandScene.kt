package com.elgansayer.shimasanpo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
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
internal fun IslandPostcard(progress: Float?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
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
                    IslandScene(progress, Modifier.fillMaxWidth(picture).fillMaxHeight(), narrow = true)
                }
                Box(Modifier.fillMaxWidth().padding(start = maxWidth * picture)) { content() }
            } else {
                Column {
                    IslandScene(progress, Modifier.fillMaxWidth().aspectRatio(3f), narrow = false)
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
internal fun IslandScene(progress: Float, modifier: Modifier, narrow: Boolean) {
    val travel by animateFloatAsState(progress.coerceIn(0f, 1f), tween(600), label = "Island progress")
    val arrival = remember { Animatable(0f) }
    LaunchedEffect(Unit) { arrival.animateTo(1f, tween(850)) }
    Box(modifier.clipToBounds()) {
        Image(
            painterResource(if (Ri.c.dark) R.drawable.island_night else R.drawable.island_day),
            contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            alignment = if (narrow) BiasAlignment(.44f, 0f) else Alignment.Center,
        )
        Image(
            painterResource(R.drawable.otter_boat), contentDescription = null,
            // In a narrow crop keep the otter below and to the left of the lighthouse.
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(if (narrow) .46f else .25f).aspectRatio(420f / 384f)
                .graphicsLayer {
                    val bob = sin(arrival.value * 2f * Math.PI.toFloat())
                    val offset = if (narrow) .16f + travel * .56f else .46f + travel * 1.36f
                    translationX = size.width * (offset - (1f - arrival.value) * .16f)
                    translationY = -size.height * (.07f + .035f * bob)
                    rotationZ = -3f * bob
                },
        )
    }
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
    val arrival = remember { Animatable(0f) }
    LaunchedEffect(Unit) { arrival.animateTo(1f, tween(780)) }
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
            glint(.12f, .4f, 0f, t.amber.fg)
            glint(.91f, .52f, .12f, t.violet.fg)
            glint(.15f, .85f, .28f, t.blue.fg)
        }
    }
}
