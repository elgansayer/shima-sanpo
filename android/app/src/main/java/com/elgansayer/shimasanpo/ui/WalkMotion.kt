package com.elgansayer.shimasanpo.ui

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.round
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Space

// Pages switch immediately. Only the matched picture has a travel time.
@Composable
internal fun InstantNavHost(nav: NavHostController, start: String, pages: NavGraphBuilder.() -> Unit) {
    NavHost(
        nav, startDestination = start,
        enterTransition = { EnterTransition.None }, exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None }, popExitTransition = { ExitTransition.None },
        predictivePopEnterTransition = { EnterTransition.None }, predictivePopExitTransition = { ExitTransition.None },
        builder = pages,
    )
}

private val tuckAway = CubicBezierEasing(.22f, 0f, .14f, 1f)
private val travel = BoundsTransform { start, end ->
    // Pin the top edge to the destination. The postcard sits lower than the Player
    // inset, so simply interpolating both rectangles cuts across the sentence card.
    val shrinking = start.width > end.width
    val height = minOf(start.height, end.height)
    val width = minOf(start.width, height * 3)
    keyframes {
        durationMillis = 180
        Rect(end.topLeft, Size(width, height)) at 0 using if (shrinking) tuckAway else FastOutSlowInEasing
    }
}

/** NavHost briefly keeps both entries even without transitions. Never paint two sets of labels. */
internal fun NavGraphBuilder.instantPage(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable(route, arguments) { entry ->
        val page = this
        val visible = transition.targetState == EnterExitState.Visible
        val layer = if (visible) Modifier else Modifier.drawWithContent { }.clearAndSetSemantics { }
        Box(layer, propagateMinConstraints = true) { page.content(entry) }
    }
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

/** Draw the entire caption at full contrast as soon as the picture clears the gutter. */
@Composable
internal fun Modifier.walkCaption(thumbnailWidth: Dp): Modifier {
    val walk = LocalWalk.current ?: return this
    return drawWithContent {
        if (!walk.shared.isTransitionActive || walk.pictureWidth <= (thumbnailWidth + Space.xs).roundToPx()) {
            drawContent()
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
internal fun Modifier.sharedIsland(islandId: String?, insetHeight: Dp?): Modifier {
    val walk = LocalWalk.current ?: return this
    if (islandId == null) return this
    val picture = remember { VisiblePicture() }
    val slot = onPlaced { picture.slot = it }.onGloballyPositioned {
        val bounds = it.boundsInWindow()
        picture.visible = !bounds.isEmpty &&
            bounds.width >= it.size.width - 1 && bounds.height >= it.size.height - 1
    }
    // A full postcard would obscure the playback phase for the first few frames.
    // Fit the boat inside the inset immediately. The crop can still narrow from 3:1.
    val inset = if (insetHeight == null) Modifier else Modifier.wrapContentSize(Alignment.TopStart)
        .sizeIn(maxWidth = insetHeight * 3, maxHeight = insetHeight)
    // The picture can finish independently even when the surrounding page changes in one frame.
    return with(walk.shared) {
        slot.sharedElementWithCallerManagedVisibility(
            rememberSharedContentState(islandId, picture),
            visible = walk.page.transition.targetState == EnterExitState.Visible,
            boundsTransform = travel,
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
