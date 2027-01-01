package com.elgansayer.shimasanpo.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.round
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri

private val tuckAway = CubicBezierEasing(.28f, 0f, .12f, 1f)
private val travel = BoundsTransform { start, end ->
    keyframes {
        durationMillis = 288
        Rect(end.topLeft, start.size) at 0 using if (start.width > end.width) tuckAway else FastOutSlowInEasing
    }
}

// Lay out the caption at its final width. Reserve the moving picture's actual
// height so its lower edge never overtakes the top of the reading card.
private val followHeight = SharedTransitionScope.PlaceholderSize { target, frame ->
    IntSize(target.width, frame.height)
}

private class WalkTransition(val shared: SharedTransitionScope, val page: AnimatedVisibilityScope) {
    var pictureWidth by mutableIntStateOf(0)
}
private val LocalWalk = staticCompositionLocalOf<WalkTransition?> { null }
private val LocalGreeted = staticCompositionLocalOf { false }

/** Welcome and Home already put the same bay at the top. Switch directly and greet only once. */
@Composable
internal fun WalkStart(welcome: Boolean, content: @Composable SharedTransitionScope.(Boolean) -> Unit) {
    val greeted = remember { welcome }
    SharedTransitionLayout {
        CompositionLocalProvider(LocalGreeted provides greeted) { content(welcome) }
    }
}

@Composable
internal fun joiningFromWelcome(): Boolean = LocalGreeted.current

@Composable
internal fun SharedTransitionScope.WalkDestination(page: AnimatedVisibilityScope, content: @Composable () -> Unit) {
    val walk = remember(this, page) { WalkTransition(this, page) }
    CompositionLocalProvider(LocalWalk provides walk, content = content)
}

/** Carry the caption in beside the trailing edge, always at full contrast. */
@Composable
internal fun Modifier.walkCaption(thumbnailWidth: Dp): Modifier {
    if (Ri.display.reduceMotion) return this
    val walk = LocalWalk.current ?: return this
    val direction = LocalLayoutDirection.current
    return graphicsLayer {
        val inset = (walk.pictureWidth - thumbnailWidth.toPx()).coerceAtLeast(0f)
        translationX = when {
            !walk.shared.isTransitionActive -> 0f
            direction == LayoutDirection.Ltr -> inset
            else -> -inset
        }
    }
}

// A scrolled-away picture would reappear over the learner's text in the overlay.
private class VisiblePicture : SharedTransitionScope.SharedContentConfig {
    var slot: LayoutCoordinates? = null
    var visible by mutableStateOf(true)
    override val SharedTransitionScope.SharedContentState.isEnabled get() = visible
}

@Composable
internal fun Modifier.sharedIsland(islandId: String?, frameHeight: Dp?): Modifier {
    val inset = if (frameHeight == null) Modifier else Modifier.height(frameHeight)
    if (Ri.display.reduceMotion) return this.then(inset)
    val walk = LocalWalk.current ?: return this.then(inset)
    if (islandId == null) return this.then(inset)
    val picture = remember { VisiblePicture() }
    val slot = onPlaced { picture.slot = it }.onGloballyPositioned {
        val bounds = it.boundsInWindow()
        picture.visible = !bounds.isEmpty &&
            bounds.width >= it.size.width - 1 && bounds.height >= it.size.height - 1
    }
    return with(walk.shared) {
        slot.sharedElementWithCallerManagedVisibility(
            rememberSharedContentState(islandId, picture),
            visible = walk.page.transition.targetState == EnterExitState.Visible,
            boundsTransform = travel,
            placeholderSize = if (frameHeight == null) SharedTransitionScope.PlaceholderSize.ContentSize else followHeight,
        ).layout { child, constraints ->
            val image = child.measure(constraints)
            layout(image.width, image.height) {
                // Shared elements spend their initial frames at the old coordinates.
                // Keep the painted top edge inside the new header from the first frame.
                val position = picture.slot?.takeIf { it.isAttached }?.let { anchor ->
                    coordinates?.localPositionOf(anchor, Offset.Zero)
                } ?: Offset.Zero
                image.place(position.round())
            }
        }.then(inset).clip(Radius.md).onSizeChanged { walk.pictureWidth = it.width }
    }
}
