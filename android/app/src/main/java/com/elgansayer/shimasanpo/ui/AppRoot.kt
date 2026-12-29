package com.elgansayer.shimasanpo.ui

import android.graphics.Color as AndroidColor
import android.os.SystemClock
import android.view.KeyEvent
import android.view.KeyboardShortcutInfo
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.elgansayer.shimasanpo.MainActivity
import com.elgansayer.shimasanpo.ui.screens.AboutScreen
import com.elgansayer.shimasanpo.ui.screens.AudioSettingsScreen
import com.elgansayer.shimasanpo.ui.screens.BackupScreen
import com.elgansayer.shimasanpo.ui.screens.BuilderScreen
import com.elgansayer.shimasanpo.ui.screens.DisplayGroup
import com.elgansayer.shimasanpo.ui.screens.DisplayScreen
import com.elgansayer.shimasanpo.ui.screens.DisplaySheetHost
import com.elgansayer.shimasanpo.ui.screens.IslandImportHost
import com.elgansayer.shimasanpo.ui.screens.IslandScreen
import com.elgansayer.shimasanpo.ui.screens.IslandSearchScreen
import com.elgansayer.shimasanpo.ui.screens.IslandsScreen
import com.elgansayer.shimasanpo.ui.screens.OfflineScreen
import com.elgansayer.shimasanpo.ui.screens.PlayerScreen
import com.elgansayer.shimasanpo.ui.screens.PracticeSettingsScreen
import com.elgansayer.shimasanpo.ui.screens.ProgressScreen
import com.elgansayer.shimasanpo.ui.screens.ReviewScreen
import com.elgansayer.shimasanpo.ui.screens.RoutineScreen
import com.elgansayer.shimasanpo.ui.screens.SettingsScreen
import com.elgansayer.shimasanpo.ui.screens.StudyScreen
import com.elgansayer.shimasanpo.ui.screens.VoicesScreen
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.theme.ThemeMode
import com.elgansayer.shimasanpo.ui.words.WordSheetHost
import kotlinx.coroutines.delay
import kotlinx.serialization.json.booleanOrNull

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val TABS = listOf(
    Tab("islands", "Islands", Icons.Filled.Map),
    Tab("study", "Study", Icons.Filled.School),
    Tab("review", "Review", Icons.AutoMirrored.Filled.MenuBook),
    Tab("progress", "Progress", Icons.Filled.Insights),
    Tab("settings", "Settings", Icons.Filled.Settings),
)

@Composable
fun AppRoot(model: AppModel, openPlayer: Int, openRoute: Pair<String, Int>? = null) {
    val learner by model.learner.collectAsStateWithLifecycle()
    val native by model.native.collectAsStateWithLifecycle()
    val nativeReady by model.graph.nativeReady.collectAsStateWithLifecycle()
    val ready by model.ready.collectAsStateWithLifecycle()
    val loadError by model.loadError.collectAsStateWithLifecycle()
    val tokens = ThemeMode.of(native.themeMode, learner.setting("dark")?.booleanOrNull).tokens(isSystemInDarkTheme())
    SystemBarIcons(tokens.dark)
    ShimaSanpoTheme(tokens, learner.settingNumber("fontSize"), native.textScale / 100f, native.display) {
        Surface(Modifier.fillMaxSize(), color = Ri.c.bg) {
            when {
                // Outside the shell's Scaffold, these screens keep clear of the system bars themselves.
                loadError != null -> Box(Modifier.safeDrawingPadding()) {
                    EmptyNote("The course could not be opened. Your progress is still on this phone. Close the app and open it again. If this stays, install the newest version over this one. Do not uninstall the app: that deletes your progress. ($loadError)")
                }
                ready == null || !nativeReady -> Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        ReadingOtter(Modifier.size(104.dp))
                        Text("Opening your islands…", color = Ri.c.textSecondary)
                        Spacer(Modifier.heightIn(min = 16.dp))
                        LinearProgressIndicator(Modifier.width(132.dp), color = Ri.c.primary, trackColor = Ri.c.primaryContainer)
                    }
                }
                else -> WalkStart(welcome = !native.onboardingDone) { first ->
                    if (first) Box(Modifier.safeDrawingPadding()) { VoicesScreen(model, onboarding = true, onBack = {}) }
                    else Shell(model, openPlayer, openRoute)
                }
            }
            DisplaySheetHost(model)
        }
    }
}

/** Status and navigation bar icons follow the app's theme, not the system's. */
@Composable
private fun SystemBarIcons(dark: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    LaunchedEffect(activity, dark) {
        activity.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { dark },
            // The scrims of enableEdgeToEdge's defaults, shown behind three-button navigation.
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.argb(0xe6, 0xFF, 0xFF, 0xFF), AndroidColor.argb(0x80, 0x1b, 0x1b, 0x1b)) { dark },
        )
    }
}

@Composable
private fun SharedTransitionScope.Shell(model: AppModel, openPlayer: Int, openRoute: Pair<String, Int>?) {
    val nav = rememberNavController()
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { model.messages.collect { snack.showSnackbar(it) } }
    LaunchedEffect(openPlayer) { if (openPlayer > 0) nav.navigate("player") { launchSingleTop = true } }
    LaunchedEffect(openRoute) { openRoute?.first?.let { r -> nav.navigate(r) { launchSingleTop = true } } }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "islands"
    // The tab whose stack is showing stays highlighted on the screens opened from it.
    val tab = remember(entry) { TABS.map { it.route }.lastOrNull { r -> runCatching { nav.getBackStackEntry(r) }.isSuccess } ?: "islands" }
    val density = androidx.compose.ui.platform.LocalDensity.current
    // Island focus mode (app.js:604) hides the app's own navigation while the island is open.
    var focus by remember { mutableStateOf(false) }
    LaunchedEffect(route) { if (!route.startsWith("island/")) focus = false }
    // A wide window has room at its side and, on a phone in landscape, none to spare at its bottom:
    // there the bar and the mini player together covered more than half of a line at large text.
    val window = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val width = with(density) { window.width.toDp() }
    val landscape = window.width > window.height
    val wide = width >= 600.dp || (landscape && width >= 480.dp)
    // On a small landscape phone, give the two player columns the width of the rail.
    // The player's Back action always returns to the previous screen.
    val hideTabs = focus || (route == "player" && landscape && width < 600.dp)
    // Switching tabs restores the other tab's saved screens. Tapping the tab that is already open
    // (for example Islands while an island page is showing) returns to that tab's first screen.
    val islands = rememberLazyListState()
    val go: (String) -> Unit = go@{ r ->
        if (r == "islands" && nav.currentDestination?.route == r) {
            // Deep in a long level, tapping the tab again brings back the walk and search.
            islands.requestScrollToItem(0)
            return@go
        }
        // Islands is always at the bottom of the stack and switching tabs pops back to it, so at
        // most one other tab is in the stack: the open tab is the last one found.
        val openTab = TABS.map { it.route }.lastOrNull { t -> runCatching { nav.getBackStackEntry(t) }.isSuccess }
        if (openTab != r || !nav.popBackStack(r, inclusive = false)) {
            nav.navigate(r) { popUpTo("islands") { saveState = true }; launchSingleTop = true; restoreState = true }
        }
    }

    // Skip a long list without changing normal Tab order, slider arrows or text editing.
    val activity = LocalActivity.current as? MainActivity
    DisposableEffect(activity, tab, route, hideTabs) {
        if (!hideTabs) {
            val ctrl = KeyEvent.META_CTRL_ON
            val at = TABS.indexOfFirst { it.route == tab }
            fun step(delta: Int) = go(TABS[Math.floorMod(at + delta, TABS.size)].route)
            activity?.shortcuts = buildMap {
                put(KeyboardShortcutInfo("Next main tab", KeyEvent.KEYCODE_TAB, ctrl)) { step(1) }
                put(KeyboardShortcutInfo("Previous main tab", KeyEvent.KEYCODE_TAB, ctrl or KeyEvent.META_SHIFT_ON)) { step(-1) }
                if (route == "islands") put(KeyboardShortcutInfo("Search from Islands", KeyEvent.KEYCODE_F, ctrl)) {
                    nav.navigate("island-search") { launchSingleTop = true }
                }
            }
        }
        onDispose { activity?.shortcuts = emptyMap() }
    }
    // A focused Compose list can consume Tab before the activity's onKeyDown.
    Row(Modifier.fillMaxSize().onPreviewKeyEvent { activity?.handleShortcut(it.nativeKeyEvent) == true }) {
        if (wide && !hideTabs) {
            RailTabs(tab, go)
            VerticalDivider(color = Ri.c.borderSubtle)
        }
        Scaffold(
            modifier = Modifier.weight(1f),
            containerColor = Ri.c.bg,
            snackbarHost = { SnackbarHost(snack) },
            bottomBar = {
                // A rail has no bottom bar to supply the system navigation inset.
                Column(if (wide || hideTabs) Modifier.navigationBarsPadding() else Modifier) {
                    if (route != "player" && route != "islands" && route != "island-search" && !focus) MiniPlayer(model) { nav.navigate("player") { launchSingleTop = true } }
                    if (!wide && !hideTabs) BoxWithConstraints {
                        // NavigationBar spaces its items 8dp apart; keep 4dp clear of each label's neighbours.
                        val labelStyle = navLabelStyle((maxWidth - 8.dp * (TABS.size - 1)) / TABS.size - 4.dp)
                        NavigationBar(containerColor = Ri.c.surface1) {
                            TABS.forEach { t ->
                                NavigationBarItem(
                                    selected = tab == t.route, onClick = { go(t.route) },
                                    icon = { WithTooltip(t.label) { Icon(t.icon, null) } }, label = { NavLabel(t.label, labelStyle) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Ri.c.onPrimaryContainer, selectedTextColor = Ri.c.primary, indicatorColor = Ri.c.primaryContainer,
                                        unselectedIconColor = Ri.c.textSecondary, unselectedTextColor = Ri.c.textSecondary,
                                    ),
                                )
                            }
                        }
                    }
                }
            },
        ) { pad ->
            Box(Modifier.padding(pad).consumeWindowInsets(pad).trackTouches(model)) {
                Routes(model, nav, islands) { focus = it }
            }
        }
    }
    StudyClock(model, route)
    WordSheetHost(model) { nav.navigate("ai") }
    IslandImportHost(model) { nav.navigate("island/$it") }
}

/** Routes whose time on screen counts as practice (prefixes of the destination route). */
private val STUDY_ROUTES = listOf("island/", "course", "coach", "lab", "dictionary", "kanji", "exams", "builder", "review")

/** Remembers the last touch anywhere in the app, without consuming it. */
private fun Modifier.trackTouches(model: AppModel): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(PointerEventPass.Initial)
            model.lastTouchMs = SystemClock.elapsedRealtime()
        }
    }
}

/**
 * Native: practice minutes on study screens. Counts while the app is in front, a study screen is
 * open, the learner touched the screen in the last two minutes or a preview is playing, and the
 * player is not playing (the player counts its own time).
 */
@Composable
private fun StudyClock(model: AppModel, route: String) {
    val study = STUDY_ROUTES.any { route.startsWith(it) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(study) {
        if (!study) return@LaunchedEffect
        model.lastTouchMs = SystemClock.elapsedRealtime()
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var pending = 0.0
            try {
                while (true) {
                    delay(STUDY_TICK_MS)
                    val active = SystemClock.elapsedRealtime() - model.lastTouchMs < STUDY_IDLE_MS || model.preview.playing.value != null
                    if (active && model.player.view.value.status != "PLAYING") pending += STUDY_TICK_MS / 1000.0
                    if (pending >= 30) { model.addStudyTime(pending); pending = 0.0 }
                }
            } finally {
                if (pending > 0) model.addStudyTime(pending)
            }
        }
    }
}

private const val STUDY_TICK_MS = 5_000L
private const val STUDY_IDLE_MS = 120_000L

@Composable
private fun SharedTransitionScope.Routes(model: AppModel, nav: NavHostController, islands: LazyListState, onFocusChange: (Boolean) -> Unit) {
    val back: () -> Unit = { nav.popBackStack() }
    fun chooseIsland(id: String, lineId: String? = null) {
        model.ready.value?.content?.let { c ->
            model.update { st -> com.elgansayer.shimasanpo.core.lesson.LessonRules.chooseIsland(st, id, c.linesOf(st, id)) }
        }
        nav.navigate(LineLink.SEARCH.route(id, lineId))
    }
    NavHost(nav, startDestination = "islands") {
        composable(
            "islands",
            enterTransition = { if (initialState.destination.route == "player") walkEnter else null },
            exitTransition = { if (targetState.destination.route == "player") walkExit else null },
        ) {
            this@Routes.WalkDestination(this, islands = true) {
                IslandsScreen(
                    model, list = islands, openIsland = { chooseIsland(it) }, openSearch = { nav.navigate("island-search") },
                    openPlayer = { nav.navigate("player") { launchSingleTop = true } }, openBuilder = { nav.navigate("builder") },
                )
            }
        }
        composable("island-search") { IslandSearchScreen(model, onBack = back, open = ::chooseIsland) }
        composable(
            "island/{id}?entry={entry}",
            arguments = listOf(navArgument("id") { type = NavType.StringType }, navArgument("entry") { type = NavType.StringType; defaultValue = "" }),
        ) { e ->
            IslandScreen(
                model, e.arguments?.getString("id") ?: "", onBack = back,
                openPlayer = { nav.navigate("player") { launchSingleTop = true } }, openVoices = { nav.navigate("voices") },
                entry = e.arguments?.getString("entry")?.takeIf { it.isNotEmpty() }, onFocusChange = onFocusChange,
            )
        }
        composable(
            "player",
            enterTransition = { if (initialState.destination.route == "islands") walkEnter else null },
            exitTransition = { if (targetState.destination.route == "islands") walkExit else null },
        ) {
            this@Routes.WalkDestination(this) {
                PlayerScreen(
                    model, onBack = back, openIsland = { id, line -> nav.navigate(LineLink.PLAYER.route(id, line)) },
                    openVoices = { nav.navigate("voices") }, openRoutine = { nav.navigate("routine") },
                )
            }
        }
        composable("review") {
            ReviewScreen(
                model, openIsland = { nav.navigate(LineLink.REVIEW.route(it.islandId, it.id)) },
                openIslands = { nav.popBackStack("islands", inclusive = false) },
            )
        }
        composable("progress") { ProgressScreen(model, onOpen = { r -> nav.navigate(r) }) }
        composable("study") { StudyScreen(model, open = { nav.navigate(it) }) }
        composable("settings") { SettingsScreen(model, open = { nav.navigate(it) }) }
        for (g in DisplayGroup.entries) composable("settings/${g.name.lowercase()}") { DisplayScreen(model, g, onBack = back) }
        composable("settings/practice") { PracticeSettingsScreen(model, onBack = back) }
        composable("settings/audio") { AudioSettingsScreen(model, onBack = back) }
        composable("settings/about") { AboutScreen(model, onBack = back) }
        composable("voices") { VoicesScreen(model, onboarding = false, onBack = back) }
        composable("backup") { BackupScreen(model, onBack = back) }
        composable("offline") { OfflineScreen(model, onBack = back, open = { nav.navigate(it) }) }
        composable("routine") { RoutineScreen(model, onBack = back) }
        composable("builder") { BuilderScreen(model, onBack = back, openIsland = { id -> nav.popBackStack(); nav.navigate("island/$id") }) }
        extraRoutes(model, nav)
    }
}

@Composable
fun MiniPlayer(model: AppModel, open: () -> Unit) {
    val v by model.player.view.collectAsStateWithLifecycle()
    if (!v.ready || v.lineId == null || (v.status == "IDLE" && !v.playWhenReady)) return
    val s by model.learner.collectAsStateWithLifecycle()
    if (v.beforeFirstListen(s)) return
    val t = Ri.c
    HorizontalDivider(color = t.borderSubtle)
    Row(
        Modifier.fillMaxWidth().background(t.surface1).clickable(role = Role.Button, onClickLabel = "Open the player", onClick = open)
            .padding(start = Space.lg, end = Space.xs, top = Space.sm, bottom = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IslandArtwork(islandColor(null, v.level), v.level, Modifier.size(48.dp))
        Spacer(Modifier.width(Space.md))
        Column(Modifier.weight(1f)) {
            Text(v.islandName.ifEmpty { "Island player" }, style = MaterialTheme.typography.titleSmall, color = t.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                when {
                    v.done -> "End of playlist"
                    v.error != null -> "Audio stopped"
                    v.pauseReason == "SLEEP_TIMER" -> "Walk complete"
                    v.playWhenReady && v.inGap -> v.clipLabel ?: "Pause"
                    else -> "Line ${v.lineInIsland} of ${v.islandLineCount}"
                },
                style = MaterialTheme.typography.bodyMedium, color = t.textSecondary, maxLines = 1,
            )
        }
        RiIconButton(if (v.playWhenReady) "Pause" else "Play", { model.player.playPause() }, tint = t.primary) {
            PlayPauseMark(v.playWhenReady, 24.dp)
        }
        RiIconButton("Next line", Icons.Filled.SkipNext, { model.player.nextLine() }, enabled = !v.done)
    }
}

/** Fit all five destinations on a short phone, allowing the rail to scroll in a smaller window. */
@Composable
private fun RailTabs(tab: String, go: (String) -> Unit) {
    NavigationRail(containerColor = Ri.c.surface1) {
        BoxWithConstraints {
            val slot = (maxHeight / TABS.size).coerceAtLeast(48.dp)
            val compact = slot < 60.dp
            val labelStyle = navLabelStyle(if (compact) 54.dp else 72.dp)
            // Leave room for the label and the selected indicator even at a 320dp window height.
            val iconSize = (slot - 34.dp).coerceIn(18.dp, 24.dp)
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                TABS.forEach { t ->
                    NavigationRailItem(
                        modifier = Modifier.heightIn(max = slot),
                        selected = tab == t.route, onClick = { go(t.route) },
                        icon = { WithTooltip(t.label) { Icon(t.icon, null, Modifier.size(iconSize)) } },
                        label = { NavLabel(t.label, labelStyle) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = Ri.c.onPrimaryContainer, selectedTextColor = Ri.c.primary, indicatorColor = Ri.c.primaryContainer,
                            unselectedIconColor = Ri.c.textSecondary, unselectedTextColor = Ri.c.textSecondary,
                        ),
                    )
                }
            }
        }
    }
}

/**
 * One label size for every tab: the largest, up to labelMedium, at which the longest label fits
 * [itemWidth] on one line. Shrinking each label on its own left the tabs at uneven sizes.
 */
@Composable
private fun navLabelStyle(itemWidth: Dp): TextStyle {
    val base = MaterialTheme.typography.labelMedium
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(base, itemWidth, density) {
        val maxPx = with(density) { itemWidth.roundToPx() }
        fun fits(size: Float) = TABS.all {
            measurer.measure(it.label, base.copy(fontSize = size.sp), softWrap = false, maxLines = 1).size.width <= maxPx
        }
        var size = base.fontSize.value
        if (!fits(size)) {
            // At 200% on a 320dp phone even an 8sp minimum cuts off Progress and Settings.
            // Measure the actual font, including bold, and keep the largest size that fits.
            var upper = size
            size = with(density) { minOf(8f, 11.dp.toSp().value) }
            while (upper - size > 0.125f) {
                val candidate = (size + upper) / 2
                if (fits(candidate)) size = candidate else upper = candidate
            }
        }
        base.copy(fontSize = size.sp, lineHeight = (size * 1.25f).sp)
    }
}

/** A navigation label on one line, at the size every tab shares. TalkBack reads the full label. */
@Composable
private fun NavLabel(text: String, style: TextStyle) {
    Text(text, style = style, maxLines = 1, softWrap = false)
}
