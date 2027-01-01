package com.elgansayer.shimasanpo.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import com.elgansayer.shimasanpo.ui.theme.Ri
import kotlin.math.ceil
import kotlin.math.floor

/** Fold the selection into a bead as it crosses other tabs. Start every retarget in flight. */
private data class TabPose(val index: Float, val lift: Float = 0f) {
    fun towards(destination: Int, fraction: Float): TabPose {
        val travel = FastOutSlowInEasing.transform(fraction)
        // Lift early and settle late, clear of any intervening icons.
        val peak = 4f * fraction * (1f - fraction)
        return TabPose(lerp(index, destination.toFloat(), travel), lerp(lift * (1f - fraction), 1f, peak))
    }
}

@Composable
internal fun rememberTabMarker(selected: Int?): TabMarker {
    val marker = remember { TabMarker() }
    val reduceMotion = Ri.display.reduceMotion
    LaunchedEffect(selected, reduceMotion) { if (selected != null) marker.moveTo(selected, reduceMotion) }
    return marker
}

/** Let Material own the touch targets, focus, labels and semantics. Only the ink behind them moves. */
internal class TabMarker {
    private val centres = mutableStateMapOf<Int, Offset>()
    private var origin by mutableStateOf(Offset.Zero)
    private var pose by mutableStateOf<TabPose?>(null)

    suspend fun moveTo(selected: Int, reduceMotion: Boolean = false) {
        // Wait for the restored back stack before choosing our first resting place.
        val end = TabPose(selected.toFloat())
        val start = pose
        if (start == null || reduceMotion) {
            pose = end
            return
        }
        if (start == end) return
        animate(0f, 1f, animationSpec = tween(300, easing = LinearEasing)) { fraction, _ ->
            pose = start.towards(selected, fraction)
        }
    }

    fun Modifier.tabIcon(index: Int) = onGloballyPositioned {
        centres[index] = it.localToRoot(it.size.toSize().center)
    }

    fun Modifier.tabTrack(pill: Color, dot: Color, rail: Boolean = false) =
        onGloballyPositioned { origin = it.localToRoot(Offset.Zero) }.drawBehind {
            val (index, arc) = pose ?: return@drawBehind
            val i = floor(index).toInt()
            val start = centres[i] ?: return@drawBehind
            val end = centres[ceil(index).toInt()] ?: start
            val anchor = lerp(start, end, index - i) - origin
            val cross = when {
                !rail -> Offset(0f, -1f)
                layoutDirection == LayoutDirection.Ltr -> Offset(-1f, 0f)
                else -> Offset(1f, 0f)
            }
            val margin = if (rail) minOf(anchor.x, size.width - anchor.x) else anchor.y
            if (margin <= 0f) return@drawBehind
            // The rail has labels between every two icons. Slip into its outer gutter first.
            val lift = if (rail) (arc * 2.5f).coerceAtMost(1f) else arc
            val bead = if (rail) 3.dp.toPx() else 5.dp.toPx()
            val height = if (rail) 17.dp.toPx() else 16.dp.toPx()
            val radius = lerp(minOf(height, margin), bead, lift)
            val rise = if (rail) (margin - bead - 2.dp.toPx()).coerceAtLeast(0f) * lift
                else minOf(21.dp.toPx() * lift, margin - radius - 3.dp.toPx()).coerceAtLeast(0f)
            val middle = anchor + cross * rise
            val halfWidth = lerp(29.dp.toPx(), bead, lift)
            drawRoundRect(
                color = lerp(pill, dot, lift * lift),
                topLeft = middle - Offset(halfWidth, radius),
                size = Size(halfWidth * 2, radius * 2),
                cornerRadius = CornerRadius(radius),
            )
        }
}
