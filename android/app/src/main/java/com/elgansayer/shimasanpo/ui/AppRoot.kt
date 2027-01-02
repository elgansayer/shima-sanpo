package com.elgansayer.shimasanpo.ui

import android.graphics.Color as AndroidColor
import android.net.Uri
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.elgansayer.shimasanpo.MainActivity
import com.elgansayer.shimasanpo.StudyHome
import com.elgansayer.shimasanpo.ui.screens.AboutScreen
import com.elgansayer.shimasanpo.ui.screens.AudioSettingsScreen
import com.elgansayer.shimasanpo.ui.screens.BackupScreen
import com.elgansayer.shimasanpo.ui.screens.BuilderScreen
import com.elgansayer.shimasanpo.ui.screens.DisplayGroup
import com.elgansayer.shimasanpo.ui.screens.DisplayScreen
import com.elgansayer.shimasanpo.ui.screens.DisplaySheetHost
import com.elgansayer.shimasanpo.ui.screens.IslandExportProgress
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
import com.elgansayer.shimasanpo.data.SidebarPlacement
import com.elgansayer.shimasanpo.ui.theme.UiDensity
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.theme.ThemeMode
import com.elgansayer.shimasanpo.ui.words.LineSaveHost
import com.elgansayer.shimasanpo.ui.words.WordSheetHost
import kotlinx.coroutines.delay
import kotlinx.serialization.json.booleanOrNull

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

private val TABS = listOf(
    Tab("islands", com.elgansayer.shimasanpo.R.string.lib_islands, Icons.Filled.Map),
    Tab("create", com.elgansayer.shimasanpo.R.string.lib_create, Icons.Filled.Edit),
    Tab("study", com.elgansayer.shimasanpo.R.string.lib_study, Icons.Filled.School),
    Tab("review", com.elgansayer.shimasanpo.R.string.lib_review, Icons.AutoMirrored.Filled.MenuBook),
    Tab("progress", com.elgansayer.shimasanpo.R.string.lib_progress, Icons.Filled.Insights),
    Tab("settings", com.elgansayer.shimasanpo.R.string.lib_settings, Icons.Filled.Settings),
)

@Composable
fun AppRoot(model: AppModel, openPlayer: Int, openRoute: Pair<String, Int>? = null, changeLanguage: () -> Unit) {
    val learner by model.learner.collectAsStateWithLifecycle()
    val native by model.native.collectAsStateWithLifecycle()
    val nativeReady by model.graph.nativeReady.collectAsStateWithLifecycle()
    val ready by model.ready.collectAsStateWithLifecycle()
    val loadError by model.loadError.collectAsStateWithLifecycle()
    val tokens = ThemeMode.of(native.themeMode, learner.setting("dark")?.booleanOrNull).tokens(isSystemInDarkTheme(), native.accent, native.tuning.customAccent)
    SystemBarIcons(tokens.dark)
    ShimaSanpoTheme(tokens, learner.settingNumber("fontSize"), native.textScale / 100f, native.display, native.uiDensity, native.tuning) {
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
                else -> WalkStart(welcome = false) { Shell(model, openPlayer, openRoute, changeLanguage) }
            }
            DisplaySheetHost(model)
        }
    }
}

/** Status and navigation bar icons follow the app's theme, not the system's. */
@Composable
internal fun SystemBarIcons(dark: Boolean) {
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
private fun SharedTransitionScope.Shell(
    model: AppModel, openPlayer: Int, openRoute: Pair<String, Int>?, changeLanguage: () -> Unit,
) {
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
    var examFocus by remember { mutableStateOf(false) }
    LaunchedEffect(route) { if (!route.startsWith("island/")) focus = false }
    val window = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val width = with(density) { window.width.toDp() }
    val landscape = window.width > window.height
    // Leave room for the sentence. Back returns to the screen that opened the player.
    val hideTabs = focus || (route == "exams" && examFocus) || (route == "player" &&
        (width < 600.dp && landscape || with(density) { window.height.toDp() } < 640.dp || Ri.fontScale > 1.3f))
    // Switching tabs restores the other tab's saved screens. Tapping the tab that is already open
    // (for example Islands while an island page is showing) returns to that tab's first screen.
    val islands = rememberLazyListState()
    val draftNavigation = remember { DraftNavigation() }
    val go: (String) -> Unit = go@{ r ->
        if (r == "islands" && nav.currentDestination?.route == r) {
            // Deep in a long level, tapping the tab again brings back the walk and search.
            islands.requestScrollToItem(0)
            return@go
        }
        draftNavigation.leave(nav.currentBackStackEntry) {
            // Islands stays at the bottom, with at most one other tab in the active stack.
            val openTab = TABS.map { it.route }.lastOrNull { t -> runCatching { nav.getBackStackEntry(t) }.isSuccess }
            if (openTab != r || !nav.popBackStack(r, inclusive = false)) {
                nav.navigate(r) { popUpTo("islands") { saveState = true }; launchSingleTop = true; restoreState = true }
            }
        }
    }

    // Skip a long list without changing normal Tab order, slider arrows or text editing.
    val activity = LocalActivity.current as? MainActivity
    val shortcutLabels = TABS.map { androidx.compose.ui.res.stringResource(it.label) }
    DisposableEffect(activity, tab, route, hideTabs, shortcutLabels) {
        if (!hideTabs) {
            val ctrl = KeyEvent.META_CTRL_ON
            val at = TABS.indexOfFirst { it.route == tab }
            fun step(delta: Int) = go(TABS[Math.floorMod(at + delta, TABS.size)].route)
            activity?.shortcuts = buildMap {
                put(KeyboardShortcutInfo("Next main tab", KeyEvent.KEYCODE_TAB, ctrl)) { step(1) }
                put(KeyboardShortcutInfo("Previous main tab", KeyEvent.KEYCODE_TAB, ctrl or KeyEvent.META_SHIFT_ON)) { step(-1) }
                TABS.forEachIndexed { i, target ->
                    put(KeyboardShortcutInfo(shortcutLabels[i], KeyEvent.KEYCODE_1 + i, ctrl)) { go(target.route) }
                }
                if (route == "islands") put(KeyboardShortcutInfo("Search from Islands", KeyEvent.KEYCODE_F, ctrl)) {
                    nav.navigate("island-search") { launchSingleTop = true }
                }
            }
        }
        onDispose { activity?.shortcuts = emptyMap() }
    }
    LearningScaffold(
        tab, go, hideTabs,
        modifier = Modifier.onPreviewKeyEvent { activity?.handleShortcut(it.nativeKeyEvent) == true },
        snack = snack,
        bottomContent = { IslandExportProgress(model) },
    ) { pad ->
        PinchToResize(model, Modifier.padding(pad).consumeWindowInsets(pad).imePadding().trackTouches(model)) {
            CompositionLocalProvider(LocalDraftNavigation provides draftNavigation) {
                Routes(model, nav, islands, changeLanguage, onExamFocusChange = { examFocus = it }) { focus = it }
            }
        }
    }
    StudyClock(model, route)
    WordSheetHost(model, openExample = { island, line -> nav.navigate(LineLink.EXAMPLE.route(island, line)) }) { nav.navigate("ai") }
    LineSaveHost(model)
    IslandImportHost(model) { nav.navigate("island/$it") }
}

/** Shared navigation and insets for the built-in Japanese course and downloaded language packs. */
@Composable
internal fun LearningScaffold(
    tab: String, go: (String) -> Unit, hideTabs: Boolean = false,
    modifier: Modifier = Modifier, snack: SnackbarHostState? = null,
    bottomContent: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val density = LocalDensity.current
    val window = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val width = with(density) { window.width.toDp() }
    val wideWindow = width >= 600.dp || (window.width > window.height && width >= 480.dp)
    val wide = wideWindow && Ri.tuning.sidebar != SidebarPlacement.BOTTOM
    val trailing = Ri.tuning.sidebar == SidebarPlacement.TRAILING
    val marker = rememberTabMarker(TABS.indexOfFirst { it.route == tab })
    Row(modifier.fillMaxSize()) {
        if (wide && !hideTabs && !trailing) {
            marker.RailTabs(tab, go)
            VerticalDivider(color = Ri.c.borderSubtle)
        }
        Scaffold(
            modifier = Modifier.weight(1f),
            containerColor = Ri.c.bg,
            snackbarHost = { if (snack != null) SnackbarHost(snack) },
            bottomBar = {
                Column(if (wide || hideTabs) Modifier.navigationBarsPadding() else Modifier) {
                    bottomContent()
                    if (!wide && !hideTabs) marker.BottomTabs(tab, go)
                }
            },
            content = content,
        )
        if (wide && !hideTabs && trailing) {
            VerticalDivider(color = Ri.c.borderSubtle)
            marker.RailTabs(tab, go)
        }
    }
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
private fun SharedTransitionScope.Routes(
    model: AppModel, nav: NavHostController, islands: LazyListState,
    changeLanguage: () -> Unit, onExamFocusChange: (Boolean) -> Unit, onFocusChange: (Boolean) -> Unit,
) {
    val back: () -> Unit = { nav.popBackStack() }
    fun chooseIsland(id: String, lineId: String? = null) {
        model.ready.value?.content?.let { c ->
            model.update { st -> com.elgansayer.shimasanpo.core.lesson.LessonRules.chooseIsland(st, id, c.linesOf(st, id)) }
        }
        nav.navigate(LineLink.SEARCH.route(id, lineId))
    }
    WalkNavHost(nav, "islands") {
        walkPage("islands") {
            this@Routes.WalkDestination(this) {
                IslandsScreen(
                    model, list = islands, openIsland = { chooseIsland(it) }, openSearch = { nav.navigate("island-search") },
                    openPlayer = { nav.navigate("player") { launchSingleTop = true } }, openBuilder = { nav.navigate("builder") },
                )
            }
        }
        walkPage(
            "island-search?query={query}&study={study}&terms={terms}",
            arguments = listOf(
                navArgument("query") { type = NavType.StringType; defaultValue = "" },
                navArgument("study") { type = NavType.StringType; defaultValue = "" },
                navArgument("terms") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { e ->
            IslandSearchScreen(
                model, onBack = back, open = ::chooseIsland, initialQuery = e.arguments?.getString("query").orEmpty(),
                occurrenceStudyLanguage = e.arguments?.getString("study").orEmpty(),
                occurrenceTerms = e.arguments?.getString("terms").orEmpty().split('\u001f').filter(String::isNotBlank),
            )
        }
        walkPage(
            "island/{id}?entry={entry}",
            arguments = listOf(navArgument("id") { type = NavType.StringType }, navArgument("entry") { type = NavType.StringType; defaultValue = "" }),
        ) { e ->
            IslandScreen(
                model, e.arguments?.getString("id") ?: "", onBack = back,
                openPlayer = { nav.navigate("player") { launchSingleTop = true } }, openVoices = { nav.navigate("voices") },
                entry = e.arguments?.getString("entry")?.takeIf { it.isNotEmpty() }, onFocusChange = onFocusChange,
                onSearchWord = { study, terms ->
                    val encodedTerms = Uri.encode(terms.joinToString("\u001f"))
                    nav.navigate("island-search?query=${Uri.encode(terms.firstOrNull().orEmpty())}&study=${Uri.encode(study)}&terms=$encodedTerms")
                },
            )
        }
        walkPage("player") {
            this@Routes.WalkDestination(this) {
                PlayerScreen(
                    model, onBack = back, openIsland = { id, line -> nav.navigate(LineLink.PLAYER.route(id, line)) },
                    openVoices = { nav.navigate("voices") }, openRoutine = { nav.navigate("routine") },
                )
            }
        }
        walkPage("review") {
            ReviewScreen(
                model, openIsland = { nav.navigate(LineLink.REVIEW.route(it.islandId, it.id)) },
                openIslands = { nav.popBackStack("islands", inclusive = false) },
            )
        }
        walkPage("progress") { ProgressScreen(model, onOpen = { r -> nav.navigate(r) }) }
        walkPage("study") { StudyScreen(model, open = { nav.navigate(it) }) }
        walkPage("settings") { SettingsScreen(model, open = { nav.navigate(it) }, changeLanguage = changeLanguage) }
        for (g in DisplayGroup.entries) walkPage("settings/${g.name.lowercase()}") { DisplayScreen(model, g, onBack = back) }
        walkPage("settings/practice") { PracticeSettingsScreen(model, onBack = back, openLessons = { nav.navigate("settings/lessons") }) }
        walkPage("settings/lessons") {
            Page("Island lessons", onBack = back) { com.elgansayer.shimasanpo.ui.lesson.LessonSettingsSection(model) }
        }
        walkPage("settings/audio") { AudioSettingsScreen(model, onBack = back) }
        walkPage("settings/about") { AboutScreen(model, onBack = back) }
        walkPage("settings/menu-language") { com.elgansayer.shimasanpo.CourseInterfacePicker(back) }
        walkPage("settings/library-data") {
            StudyHome(null, clear = {}, japanese = { }, model = model, closeLibraryData = back)
        }
        walkPage("voices") { VoicesScreen(model, onboarding = false, onBack = back) }
        walkPage("backup") { BackupScreen(model, onBack = back) }
        walkPage("offline") { OfflineScreen(model, onBack = back, open = { nav.navigate(it) }) }
        walkPage("routine") { RoutineScreen(model, onBack = back, openExtras = { nav.navigate("routine/extras") }) }
        walkPage("routine/extras") { com.elgansayer.shimasanpo.ui.screens.RoutineExtrasScreen(model, back) }
        walkPage("create") { StudyHome(null, clear = {}, japanese = { }, startCreate = true, model = model) }
        walkPage("builder") { BuilderScreen(model, onBack = back, openIsland = { id -> nav.popBackStack(); nav.navigate("island/$id") }) }
        extraRoutes(model, nav, onExamFocusChange)
    }
}

@Composable
fun MiniPlayer(model: AppModel, open: () -> Unit) {
    val v by model.player.view.collectAsStateWithLifecycle()
    if (!v.playWhenReady || !v.ready || v.lineId == null) return
    val t = Ri.c
    HorizontalDivider(color = t.borderSubtle)
    Row(
        Modifier.fillMaxWidth().background(t.surface1).clickable(role = Role.Button, onClickLabel = "Open the player", onClick = open)
            .padding(start = Space.lg, end = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            v.islandName.ifEmpty { "Player" }, Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall, color = t.textPrimary,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        RiIconButton("Pause", model.player::pause, tint = t.primary) {
            PlayPauseMark(v.playWhenReady, 24.dp)
        }
        RiIconButton("Next line", Icons.Filled.SkipNext, { model.player.nextLine() }, enabled = !v.done)
    }
}

@Composable
private fun TabMarker.BottomTabs(tab: String, go: (String) -> Unit) {
    BoxWithConstraints(Modifier.background(Ri.c.surface1)) {
        // NavigationBar spaces its items 8dp apart; keep 4dp clear of each label's neighbours.
        val labels = TABS.map { androidx.compose.ui.res.stringResource(it.label) }
        val labelStyle = navLabelStyle((maxWidth - 8.dp * (TABS.size - 1)) / TABS.size - 4.dp, labels)
        NavigationBar(
            modifier = Modifier.tabTrack(Ri.c.primaryContainer, Ri.c.primary),
            containerColor = Color.Transparent,
        ) {
            TABS.forEachIndexed { index, t ->
                NavigationBarItem(
                    selected = tab == t.route, onClick = { go(t.route) },
                    alwaysShowLabel = Ri.density != UiDensity.COMPACT || Ri.fontScale > 1.3f,
                    icon = { WithTooltip(labels[index]) { Icon(t.icon, null, Modifier.size(24.dp * Ri.iconScale).tabIcon(index)) } },
                    label = { NavLabel(labels[index], labelStyle) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Ri.c.onPrimaryContainer, selectedTextColor = Ri.c.primary, indicatorColor = Color.Transparent,
                        unselectedIconColor = Ri.c.textSecondary, unselectedTextColor = Ri.c.textSecondary,
                    ),
                )
            }
        }
    }
}

/** Fit all five destinations on a short phone, allowing the rail to scroll in a smaller window. */
@Composable
private fun TabMarker.RailTabs(tab: String, go: (String) -> Unit) {
    NavigationRail(containerColor = Ri.c.surface1) {
        BoxWithConstraints {
            val slot = (maxHeight / TABS.size).coerceAtLeast(48.dp)
            val compact = slot < 60.dp
            val labels = TABS.map { androidx.compose.ui.res.stringResource(it.label) }
            val labelStyle = navLabelStyle(if (compact) 54.dp else 72.dp, labels)
            // Leave room for the label and the selected indicator even at a 320dp window height.
            val iconSize = (slot - 34.dp).coerceIn(18.dp, 24.dp)
            Column(
                Modifier.verticalScroll(rememberScrollState()).tabTrack(Ri.c.primaryContainer, Ri.c.primary, rail = true),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TABS.forEachIndexed { index, t ->
                    NavigationRailItem(
                        modifier = Modifier.heightIn(max = slot),
                        selected = tab == t.route, onClick = { go(t.route) },
                        icon = { WithTooltip(labels[index]) { Icon(t.icon, null, Modifier.tabIcon(index).size(iconSize)) } },
                        label = { NavLabel(labels[index], labelStyle) },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = Ri.c.onPrimaryContainer, selectedTextColor = Ri.c.primary, indicatorColor = Color.Transparent,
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
private fun navLabelStyle(itemWidth: Dp, labels: List<String>): TextStyle {
    val base = MaterialTheme.typography.labelMedium
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(base, itemWidth, density, labels) {
        val maxPx = with(density) { itemWidth.roundToPx() }
        fun fits(size: Float) = labels.all {
            measurer.measure(it, base.copy(fontSize = size.sp), softWrap = false, maxLines = 1).size.width <= maxPx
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
