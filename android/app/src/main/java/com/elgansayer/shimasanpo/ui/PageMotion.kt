package com.elgansayer.shimasanpo.ui

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.elgansayer.shimasanpo.ui.theme.Ri

private const val TurnMillis = 216
private val TurnEasing = CubicBezierEasing(.2f, 0f, .1f, 1f)
// Leave 4dp of the normal 16dp gutter visible even on the first frame of Back.
private val TurnDistance = 12.dp

private val tools = setOf("ai", "voices", "providers", "offline", "backup", "routine", "routine/extras")

private fun NavBackStackEntry.isTool(): Boolean {
    val route = destination.route ?: return false
    return route.startsWith("settings/") || route in tools
}

/** Settings step in from the reading direction. Tabs and Player have their own landmarks. */
@Composable
internal fun WalkNavHost(nav: NavHostController, start: String, pages: NavGraphBuilder.() -> Unit) {
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val step = with(LocalDensity.current) { TurnDistance.roundToPx() } * direction
    val reduceMotion = Ri.display.reduceMotion
    fun turn(distance: Int) = slideInHorizontally(tween(TurnMillis, easing = TurnEasing)) { distance }
    NavHost(
        nav, startDestination = start,
        enterTransition = { if (!reduceMotion && targetState.isTool()) turn(step) else EnterTransition.None },
        popEnterTransition = { if (!reduceMotion && initialState.isTool()) turn(-step) else EnterTransition.None },
        exitTransition = { ExitTransition.None }, popExitTransition = { ExitTransition.None },
        predictivePopEnterTransition = { EnterTransition.None }, predictivePopExitTransition = { ExitTransition.None },
        builder = pages,
    )
}

/** One surface owns the library draft and keyboard. Move only that surface when its depth changes. */
@Composable
internal fun Modifier.libraryTurn(depth: Int): Modifier {
    val level by animateDecoration(
        depth.toFloat(), tween(TurnMillis, easing = TurnEasing), label = "Library depth",
    )
    // Relative placement mirrors both directions in right-to-left menus.
    return offset { IntOffset((TurnDistance * (depth - level)).roundToPx(), 0) }
}

/** An outgoing entry may sit above the new page on Back. Keep its state and size, never its taps. */
internal fun NavGraphBuilder.walkPage(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable(route, arguments) { entry ->
        val page = this
        val visible = transition.targetState == EnterExitState.Visible
        val layer = if (visible) Modifier else Modifier.layout { child, constraints ->
            val size = child.measure(constraints)
            layout(size.width, size.height) { /* Keep the outgoing subtree out of hit testing. */ }
        }.clearAndSetSemantics { }
        Box(layer, propagateMinConstraints = true) { page.content(entry) }
    }
}
