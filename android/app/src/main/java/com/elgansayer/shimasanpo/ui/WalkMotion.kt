package com.elgansayer.shimasanpo.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Space

// Clear the old title before the new one arrives. Only the picture travels.
internal val walkExit = fadeOut(tween(120, easing = FastOutLinearInEasing))
internal val walkEnter = fadeIn(tween(170, delayMillis = 120))
private val tuckAway = CubicBezierEasing(.22f, 0f, .14f, 1f)
private val travel = BoundsTransform { start, end ->
    if (start.width > end.width) tween(380, easing = tuckAway) else tween(380)
}

private class WalkTransition(
    val shared: SharedTransitionScope, val page: AnimatedVisibilityScope, val greeting: Boolean = false,
) {
    var pictureWidth by mutableIntStateOf(0)
}
private val LocalWalk = staticCompositionLocalOf<WalkTransition?> { null }
private object WelcomePicture

/** Welcome is outside the navigation stack. Its postcard stays with the learner on the first visit. */
@Composable
internal fun WalkStart(welcome: Boolean, content: @Composable SharedTransitionScope.(Boolean) -> Unit) {
    SharedTransitionLayout {
        AnimatedContent(welcome, transitionSpec = { walkEnter togetherWith walkExit }, label = "Start learning") { first ->
            val greeting = remember { WalkTransition(this@SharedTransitionLayout, this, greeting = true) }
            val joining = first || transition.currentState == EnterExitState.PreEnter
            CompositionLocalProvider(LocalWalk provides greeting.takeIf { joining }) {
                this@SharedTransitionLayout.content(first)
            }
        }
    }
}

@Composable
internal fun joiningFromWelcome(): Boolean = LocalWalk.current?.greeting == true

@Composable
internal fun SharedTransitionScope.WalkDestination(
    page: AnimatedVisibilityScope, islands: Boolean = false, content: @Composable () -> Unit,
) {
    val walk = remember(this, page) { WalkTransition(this, page) }
    // A fast second tap can start Player before Welcome has left. Only the incoming
    // Islands screen may claim the greeting, and it releases that match as soon as it exits.
    val start = LocalWalk.current.takeIf { islands && page.transition.targetState == EnterExitState.Visible }
    CompositionLocalProvider(LocalWalk provides (start ?: walk), content = content)
}

/** Reveal the caption as the picture clears the gutter. Read its actual width only at draw time. */
@Composable
internal fun Modifier.walkCaption(thumbnailWidth: Dp): Modifier {
    val walk = LocalWalk.current ?: return this
    return graphicsLayer {
        val excess = walk.pictureWidth - thumbnailWidth.roundToPx()
        alpha = if (walk.shared.isTransitionActive) (1f - excess / Space.md.toPx()).coerceIn(0f, 1f) else 1f
    }
}

// A scrolled-away picture would reappear over the learner's text in the overlay.
private class VisiblePicture : SharedTransitionScope.SharedContentConfig {
    var visible by mutableStateOf(true)
    override val SharedTransitionScope.SharedContentState.isEnabled get() = visible
}

@Composable
internal fun Modifier.sharedIsland(islandId: String?): Modifier {
    val walk = LocalWalk.current ?: return this
    val key = if (walk.greeting) WelcomePicture else islandId ?: return this
    val picture = remember { VisiblePicture() }
    val slot = onGloballyPositioned {
        val bounds = it.boundsInWindow()
        picture.visible = !bounds.isEmpty &&
            bounds.width >= it.size.width - 1 && bounds.height >= it.size.height - 1
    }
    return with(walk.shared) {
        slot.sharedElement(
            rememberSharedContentState(key, picture), walk.page, boundsTransform = travel,
            clipInOverlayDuringTransition = OverlayClip(Radius.md),
        ).onSizeChanged { walk.pictureWidth = it.width }
    }
}
