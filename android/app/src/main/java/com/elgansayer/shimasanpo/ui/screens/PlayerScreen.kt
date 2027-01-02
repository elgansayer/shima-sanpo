package com.elgansayer.shimasanpo.ui.screens

import androidx.compose.material.icons.filled.BookmarkBorder
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.walk.ListenOrder
import com.elgansayer.shimasanpo.core.walk.WalkMode
import com.elgansayer.shimasanpo.core.walk.WalkScope
import com.elgansayer.shimasanpo.core.walk.WalkSettings
import com.elgansayer.shimasanpo.playback.Cmd
import com.elgansayer.shimasanpo.playback.PlayerView
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Choices
import com.elgansayer.shimasanpo.ui.EmptyState
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.IslandScene
import com.elgansayer.shimasanpo.ui.LinkRow
import com.elgansayer.shimasanpo.ui.Page
import com.elgansayer.shimasanpo.ui.PresetSlider
import com.elgansayer.shimasanpo.ui.PlayPauseMark
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.ReadingOtter
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.RiIconButton
import com.elgansayer.shimasanpo.ui.ScreenHeader
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.SliderRow
import com.elgansayer.shimasanpo.ui.SpeedSlider
import com.elgansayer.shimasanpo.ui.StarOtter
import com.elgansayer.shimasanpo.ui.Toggle
import com.elgansayer.shimasanpo.ui.display
import com.elgansayer.shimasanpo.ui.islandProgress
import com.elgansayer.shimasanpo.ui.lesson.EqualButtons
import com.elgansayer.shimasanpo.ui.line
import com.elgansayer.shimasanpo.ui.secondsLabel
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.walkCaption
import com.elgansayer.shimasanpo.ui.withSetting
import com.elgansayer.shimasanpo.ui.words.EnglishText
import com.elgansayer.shimasanpo.ui.words.LineText
import com.elgansayer.shimasanpo.ui.words.Picker
import com.elgansayer.shimasanpo.ui.words.asShown
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Guided routines as one choice; the web `walk` fields they map to. */
enum class Routine(val label: String) {
    GUIDED("Guided bilingual"), JA_EN("Japanese → English"), EN_JA("English → Japanese"),
    JA("Japanese only"), EN("English only"), REPEAT("Repeat"), SHADOW("Shadow"), RECALL("Recall");

    fun apply(w: WalkSettings): WalkSettings = when (this) {
        GUIDED -> w.copy(mode = WalkMode.LISTEN, bilingual = true, order = ListenOrder.GUIDED, englishOnly = false)
        JA_EN -> w.copy(mode = WalkMode.LISTEN, bilingual = true, order = ListenOrder.JA_EN, englishOnly = false)
        EN_JA -> w.copy(mode = WalkMode.LISTEN, bilingual = true, order = null, englishOnly = false)
        JA -> w.copy(mode = WalkMode.LISTEN, bilingual = false, englishOnly = false)
        EN -> w.copy(mode = WalkMode.LISTEN, englishOnly = true)
        REPEAT -> w.copy(mode = WalkMode.REPEAT)
        SHADOW -> w.copy(mode = WalkMode.SHADOW)
        RECALL -> w.copy(mode = WalkMode.RECALL)
    }

    companion object {
        fun of(w: WalkSettings): Routine = when (w.mode) {
            WalkMode.REPEAT -> REPEAT
            WalkMode.SHADOW -> SHADOW
            WalkMode.RECALL -> RECALL
            WalkMode.LISTEN -> when {
                w.englishOnly -> EN
                !w.bilingual -> JA
                w.order == ListenOrder.GUIDED -> GUIDED
                w.order == ListenOrder.JA_EN -> JA_EN
                else -> EN_JA
            }
        }
    }
}

@Composable
fun PlayerScreen(model: AppModel, onBack: () -> Unit, openIsland: (String, String?) -> Unit, openVoices: () -> Unit, openRoutine: () -> Unit) {
    val v by model.player.view.collectAsStateWithLifecycle()
    val s by model.learner.collectAsStateWithLifecycle()
    val native by model.native.collectAsStateWithLifecycle()
    val ready by model.ready.collectAsStateWithLifecycle()
    val content = ready?.content
    val line = ready?.content?.line(s, v.lineId ?: s.walk.id)
    var showTimer by rememberSaveable { mutableStateOf(false) }
    if (!v.ready || line == null) {
        Page("Player", onBack = onBack, actions = { DisplayButton(model) }) {
            EmptyState(
                Icons.Filled.Headphones, "Nothing is playing",
                body = if (s.walk.id != null) "Continue from your bookmark, or open an island and press Play." else "Open an island and press Play to start a listening route.",
                action = if (s.walk.id != null) "Continue from my bookmark" else null,
                onAction = { model.resumeAudio() },
            )
        }
        return
    }

    Column(
        Modifier.fillMaxSize().then(if (showTimer) Modifier.clearAndSetSemantics { } else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val playerWidth = Ri.tuning.contentWidth.takeIf { it > 0 }?.dp ?: 1120.dp
        // Align the title and the top of the picture with Your islands on tall phones.
        // Leave shorter windows and large type all their space for the sentence.
        val window = LocalWindowInfo.current.containerSize
        val roomy = window.height > window.width && with(LocalDensity.current) { window.height.toDp() >= 840.dp }
        val inset = if (roomy && Ri.fontScale <= 1.3f) Space.md else 0.dp
        ScreenHeader("Player", Modifier.padding(vertical = inset), onBack = onBack, maxWidth = playerWidth, actions = {
            DisplayButton(model)
            RiIconButton("Stop", Icons.Filled.Stop, { model.player.stop() })
        })
        BoxWithConstraints(Modifier.widthIn(max = playerWidth).fillMaxWidth().weight(1f)) {
            val sideBySide = when (Ri.tuning.tabletSplit) {
                true -> maxWidth >= 680.dp || maxWidth >= 512.dp && maxWidth > maxHeight
                false -> false
                null -> maxWidth >= 512.dp && maxWidth > maxHeight
            }
            val compact = maxHeight < 500.dp || Ri.fontScale > 1.3f
            val reading = rememberScrollState()
            val scope = rememberCoroutineScope()
            // Moving the line is a request to read it. Automatic playback should never
            // pull a learner away from a tool or the end of a long translation.
            fun showSentence() {
                if (reading.value > 0) scope.launch { reading.animateScrollTo(0) }
            }

            // Only expand the moving bookmark when the sentence and controls still fit.
            // Keep long translations independently scrollable, even with the picture visible.
            val readingWidth = 720.dp
            val sceneWidth = (if (sideBySide) maxWidth else minOf(maxWidth, readingWidth)) - Space.gutter * 2
            val sceneHeight = sceneWidth / 3
            val roomForControls = if (sideBySide) 420.dp else 700.dp
            val showScene = maxWidth >= 600.dp && maxHeight >= sceneHeight + roomForControls &&
                Ri.fontScale <= 1.3f && Ri.jp.heroSp <= 40f
            if (showScene) {
                IslandScene(
                    v.islandProgress,
                    Modifier.align(Alignment.TopCenter).size(sceneWidth, sceneHeight).clip(Radius.md),
                    islandId = v.islandId,
                )
            }
            val body = Modifier.fillMaxSize().padding(top = if (showScene) sceneHeight + Space.md else 0.dp)
            if (sideBySide) {
                val margin = if (maxWidth < 620.dp) Space.sm else Space.gutter
                val side = (maxWidth * .43f).coerceIn(302.dp, 404.dp)
                Row(
                    body.padding(horizontal = margin),
                    horizontalArrangement = Arrangement.spacedBy(Space.md),
                ) {
                    Column(
                        Modifier.weight(1f).verticalScroll(reading).padding(bottom = Space.md),
                        verticalArrangement = Arrangement.spacedBy(Space.md),
                    ) {
                        CurrentLine(model, s, v, line, native.announcePhases, openVoices)
                        CurrentIsland(v, openIsland, thumbnail = !showScene, aboveLine = false)
                    }
                    Column(Modifier.width(side)) {
                        RiCard(padding = 0.dp) { Transport(model, v, compact, ::showSentence) }
                        Column(
                            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = Space.md),
                            verticalArrangement = Arrangement.spacedBy(Space.md),
                        ) {
                            if (compact) LineSlider(model, v, ::showSentence)
                            ListeningTools(model, v, s.walk, openRoutine) { showTimer = true }
                        }
                    }
                }
            } else {
                val lineFirst = compact
                Column(body, horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(
                        Modifier.widthIn(max = readingWidth).weight(1f).verticalScroll(reading)
                            .padding(horizontal = Space.gutter).padding(bottom = Space.xl),
                        verticalArrangement = Arrangement.spacedBy(Space.md),
                    ) {
                        if (!lineFirst) CurrentIsland(v, openIsland, thumbnail = !showScene)
                        CurrentLine(model, s, v, line, native.announcePhases, openVoices)
                        if (lineFirst) CurrentIsland(v, openIsland, thumbnail = !showScene, aboveLine = false)
                        if (compact) LineSlider(model, v, ::showSentence)
                        ListeningTools(model, v, s.walk, openRoutine) { showTimer = true }
                    }
                    HorizontalDivider(color = Ri.c.borderSubtle)
                    Transport(model, v, compact, ::showSentence)
                }
            }
        }
    }
    if (showTimer) WalkTimerSheet(model, v, onDismiss = { showTimer = false })
}

@Composable
private fun CurrentIsland(v: PlayerView, openIsland: (String, String?) -> Unit, thumbnail: Boolean, aboveLine: Boolean = true) {
    val t = Ri.c
    Row(
        Modifier.fillMaxWidth().clip(Radius.md).clickable(role = Role.Button, onClickLabel = "Open this island") { v.islandId?.let { openIsland(it, v.lineId) } }
            .padding(vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val width = if (Ri.fontScale > 1.3f) 64.dp else 96.dp
        if (thumbnail) {
            val height = 60.dp
            IslandScene(
                v.islandProgress,
                Modifier.width(width).clip(Radius.md),
                // In a short window the picture sits below the sentence. Never cross it.
                islandId = v.islandId.takeIf { aboveLine }, frameHeight = height,
            )
        }
        val caption = if (thumbnail && aboveLine) Modifier.walkCaption(width) else Modifier
        Column(Modifier.weight(1f).then(caption).padding(start = Space.md)) {
            Heading(v.islandName, style = MaterialTheme.typography.headlineSmall)
            Text(
                listOfNotNull(v.level.takeIf { it.isNotEmpty() }, v.islandNumber.takeIf { it > 0 }?.let { "Island $it" }).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium, color = t.textSecondary,
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, caption, tint = t.textSecondary)
    }
}

@Composable
private fun CurrentLine(model: AppModel, s: UserState, v: PlayerView, line: Sentence, announce: Boolean, openVoices: () -> Unit) {
    val t = Ri.c
    val romaji = Ri.display.playerRomaji ?: s.settingBool("romaji")
    if (v.error != null) {
        RiCard(highlighted = true) {
            Text("Audio stopped", style = MaterialTheme.typography.titleMedium, color = t.danger)
            Text(v.error, color = t.textPrimary, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Text("Your place is saved.", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(Space.sm))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                PrimaryButton("Retry", { model.player.send(Cmd.RETRY) })
                SecondaryButton("Choose a voice", openVoices)
            }
        }
    }

    if (v.done || v.pauseReason == "SLEEP_TIMER") {
        RiCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                StarOtter(Modifier.size(80.dp))
                Column(Modifier.weight(1f)) {
                    Heading(if (v.done) "End of playlist" else "Walk complete")
                    Text(
                        if (v.done) "You reached the last line of this route." else "Your place is saved. Press Play when you’re ready for the next line.",
                        color = t.textSecondary,
                    )
                }
            }
        }
    }

    if (!v.done && v.error == null) {
        RiCard {
            PhaseLine(v, announce)
            Spacer(Modifier.height(Space.sm))
            val englishOnly = v.englishOnly && v.mode == "listen"
            if (!englishOnly) {
                Box(Modifier.fillMaxWidth().heightIn(min = 112.dp), contentAlignment = Alignment.Center) {
                    if (v.revealJapanese) {
                        LineText(model, s, line.asShown(), style = Ri.jp.hero, center = true, romaji = romaji)
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                            ReadingOtter(Modifier.size(72.dp))
                            Text("Say it in Japanese…", color = t.textPrimary, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                Spacer(Modifier.height(Space.sm))
            }
            Box(Modifier.fillMaxWidth().heightIn(min = if (englishOnly) 112.dp else 0.dp), contentAlignment = Alignment.Center) {
                EnglishText(line.english, line.id, center = true)
            }
            SecondaryButton("Save this line to an island", { model.savingLine.value = line.asShown() }, icon = Icons.Filled.BookmarkBorder)
        }
    }
}

@Composable
private fun ListeningTools(model: AppModel, v: PlayerView, walk: WalkSettings, openRoutine: () -> Unit, openTimer: () -> Unit) {
    val t = Ri.c
    if (!v.done && v.error == null) {
        EqualButtons {
            SecondaryButton("Replay line", { model.player.send(Cmd.REPLAY) }, icon = Icons.Filled.Replay)
            SecondaryButton("Skip pause", { model.player.send(Cmd.SKIP_GAP) }, icon = Icons.Filled.FastForward, enabled = v.inGap)
        }
    }
    RiCard(padding = 0.dp) {
        LinkRow("Sleep timer", timerSummary(v) ?: "Off", Icons.Filled.Timer, t.violet, openTimer)
        HorizontalDivider(color = t.borderSubtle)
        LinkRow("Playback routine", Routine.of(walk).label + " · " + scopeLabel(walk.scope), Icons.Filled.Tune, t.blue, openRoutine)
    }
}

private fun scopeLabel(s: WalkScope) = when (s) { WalkScope.ALL -> "All islands"; WalkScope.LEVEL -> "This level"; WalkScope.ISLAND -> "This island" }

@Composable
private fun PhaseLine(v: PlayerView, announce: Boolean) {
    val t = Ri.c
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(v.inGap, v.snapshotElapsedMs, v.playWhenReady) {
        while (v.inGap && v.playWhenReady) { now = SystemClock.elapsedRealtime(); delay(100) }
        now = SystemClock.elapsedRealtime()
    }
    val label = when {
        v.status == "PREPARING" -> "Preparing audio…"
        v.status == "WAITING_FOR_VOICE" -> "Waiting for the voice…"
        v.status == "PAUSED" || (!v.playWhenReady && v.status != "IDLE") -> if (v.pauseReason == "NOISY") "Paused · headphones disconnected" else if (v.pauseReason.startsWith("FOCUS")) "Paused · another app is using audio" else "Paused"
        v.inGap -> v.clipLabel ?: "Pause"
        v.clipPhase == "title" -> "Island"
        v.clipLang == "ja-JP" -> "Japanese"
        v.clipLang == "en-GB" -> "English"
        else -> "Ready"
    }
    val counting = v.inGap && v.gapMs > 0
    val remaining = v.gapRemainingMs(now)
    val accent = when {
        !v.playWhenReady -> t.violet
        counting -> t.amber
        v.clipLang == "en-GB" -> t.blue
        else -> t.green
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Text(
                label, color = accent.fg, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clip(Radius.sm).background(accent.container).padding(horizontal = Space.sm, vertical = Space.xs)
                    .semantics { if (announce) liveRegion = LiveRegionMode.Polite },
            )
        }
        if (counting) {
            // TalkBack hears the duration once, never the ten visual ticks per second.
            Text(
                "  %.1f s".format(remaining / 1000.0), color = accent.fg, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.clearAndSetSemantics { contentDescription = "${secondsLabel(v.gapMs.toInt())} pause" },
            )
        }
    }
    Box(Modifier.fillMaxWidth().height(Space.sm), contentAlignment = Alignment.Center) {
        if (counting) LinearProgressIndicator(
            progress = { 1f - remaining.toFloat() / v.gapMs }, modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
            color = accent.fg, trackColor = t.borderSubtle,
        )
    }
}

@Composable
private fun Transport(model: AppModel, v: PlayerView, compact: Boolean, showSentence: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Ri.c.surface1), horizontalAlignment = Alignment.CenterHorizontally) {
        if (!compact) LineSlider(model, v, showSentence)
        TransportButtons(model, v, showSentence)
    }
}

@Composable
private fun LineSlider(model: AppModel, v: PlayerView, showSentence: () -> Unit) {
    val id = v.islandId
    val count = v.islandLineCount
    if (id != null && count > 1 && !v.done && v.error == null) {
        androidx.compose.runtime.key(id, count) {
            SliderRow(
                "Line", v.lineInIsland, 1..count, 1, { "$it of $count" },
                Modifier.widthIn(max = 560.dp).padding(horizontal = Space.gutter), live = false,
                stepControls = {},
                compactValue = if (Ri.fontScale > 1.3f) { n -> "$n / $count" } else null,
            ) {
                model.player.seekInIsland(id, it)
                showSentence()
            }
        }
    }
}

@Composable
private fun TransportButtons(model: AppModel, v: PlayerView, showSentence: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = Space.xs), contentAlignment = Alignment.Center) {
        val compact = maxWidth < 320.dp || Ri.fontScale > 1.3f
        val side = if (compact) 48.dp else 56.dp
        val playSize = if (maxWidth < 256.dp) 48.dp else if (compact) 64.dp else 76.dp
        val islands = v.islandCount > 1
        Row(
            Modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (islands) RiIconButton("Previous island", Icons.Filled.FastRewind, { model.player.send(Cmd.PREVIOUS_ISLAND); showSentence() }, size = side, iconSize = 28.dp)
            RiIconButton("Previous line", Icons.Filled.SkipPrevious, { model.player.previousLine(); showSentence() }, size = side, iconSize = 32.dp)
            RiIconButton(
                when { v.done -> "Play again from the start"; v.playWhenReady -> "Pause"; else -> "Play" },
                { model.player.playPause() }, size = playSize, filled = true,
            ) { PlayPauseMark(v.playWhenReady, 40.dp) }
            RiIconButton("Next line", Icons.Filled.SkipNext, { model.player.nextLine(); showSentence() }, enabled = !v.done, size = side, iconSize = 32.dp)
            if (islands) RiIconButton("Next island", Icons.Filled.FastForward, { model.player.send(Cmd.NEXT_ISLAND); showSentence() }, size = side, iconSize = 28.dp)
        }
    }
}

@Composable
private fun RoutineEditor(model: AppModel, openExtras: () -> Unit) {
    val s by model.learner.collectAsStateWithLifecycle()
    val w = s.walk
    val routine = Routine.of(w)
    val t = Ri.c
    fun walk(f: (WalkSettings) -> WalkSettings) = model.update { it.copy(walk = f(it.walk)) }
    Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
        Picker("How each line plays", Routine.entries.map { it to it.label }, routine, { r -> walk { r.apply(it) } })
        Text(routineHelp(routine), style = MaterialTheme.typography.bodySmall, color = t.textSecondary)

        SpeedSlider(s.settingNumber("speed")) { v -> model.update { it.withSetting("speed", v) } }
        when (routine) {
            Routine.GUIDED -> {
                TimingSlider("Answer time", WalkSettings.ANSWER_CHOICES, w.answer) { v -> walk { it.copy(answer = v) } }
                TimingSlider("Pause after each clip", WalkSettings.GAP_CHOICES, w.gap) { v -> walk { it.copy(gap = v) } }
            }
            Routine.JA_EN, Routine.EN_JA, Routine.JA -> {
                Label("Japanese plays")
                Choices(listOf(1 to "Once", 2 to "Twice"), w.listenCount, { v -> walk { it.copy(listenCount = v) } }, group = "Japanese plays")
                TimingSlider("Pause after each clip", WalkSettings.GAP_CHOICES, w.gap) { v -> walk { it.copy(gap = v) } }
            }
            Routine.EN -> {
                TimingSlider("Pause after each line", WalkSettings.GAP_CHOICES, w.gap) { v -> walk { it.copy(gap = v) } }
            }
            Routine.REPEAT -> {
                SliderRow("Japanese plays", s.settingNumber("shadowReps").toInt(), 1..5, 1, Int::toString, live = false) { v -> model.update { it.withSetting("shadowReps", v) } }
                TimingSlider("Your turn after each play", (1000..4000 step 500).toList(), s.settingNumber("shadowGap").toInt().takeIf { it != 0 } ?: 2500) { v -> model.update { it.withSetting("shadowGap", v) } }
                Toggle("English first", w.meaning) { on -> walk { it.copy(meaning = on) } }
            }
            Routine.SHADOW -> {
                SliderRow("Japanese plays", s.settingNumber("shadowReps").toInt().coerceAtLeast(2), 2..5, 1, Int::toString, live = false) { v -> model.update { it.withSetting("shadowReps", v) } }
                TimingSlider("Pause between plays", WalkSettings.GAP_CHOICES, w.gap) { v -> walk { it.copy(gap = v) } }
                Toggle("English first", w.meaning) { on -> walk { it.copy(meaning = on) } }
            }
            Routine.RECALL -> {
                TimingSlider("Time to answer", listOf(1500, 2000, 2500, 3000, 3500, 4000), s.settingNumber("handsFreeGap").toInt()) { v -> model.update { it.withSetting("handsFreeGap", v) } }
                Label("Answer plays")
                Choices(listOf(1 to "Once", 2 to "Twice"), s.settingNumber("handsFreeJpReps").toInt(), { v -> model.update { it.withSetting("handsFreeJpReps", v) } }, group = "Answer plays")
            }
        }

        Picker("Route", WalkScope.entries.map { it to scopeLabel(it) }, w.scope, { v -> walk { it.copy(scope = v) } })
        LinkRow("Breaks and extras", null, Icons.Filled.Tune, t.blue, openExtras)
    }
}

@Composable
fun RoutineExtrasScreen(model: AppModel, onBack: () -> Unit) {
    val s by model.learner.collectAsStateWithLifecycle()
    val native by model.native.collectAsStateWithLifecycle()
    val w = s.walk
    fun walk(f: (WalkSettings) -> WalkSettings) = model.update { it.copy(walk = f(it.walk)) }
    Page("Breaks and extras", onBack) {
        RiCard {
            PresetSlider(
                "Speaking breaks", w.talkEvery, WalkSettings.TALK_EVERY_CHOICES,
                { if (it == 0) "Off" else "Every $it lines" },
            ) { v -> walk { it.copy(talkEvery = v) } }
            if (w.talkEvery > 0) {
                PresetSlider(
                    "Break length", w.talkSeconds, WalkSettings.TALK_SECONDS_CHOICES,
                    { if (it < 60) "$it s" else "${it / 60} min" },
                ) { v -> walk { it.copy(talkSeconds = v) } }
            }
            Toggle("Extra time for long lines", native.longSentenceTime) { on -> model.native { it.copy(longSentenceTime = on) } }
            Toggle("Include personal islands", w.mix) { on -> walk { it.copy(mix = on) } }
            Toggle("Say island names in English", w.announce) { on -> walk { it.copy(announce = on) } }
        }
    }
}

@Composable
private fun TimingSlider(label: String, values: List<Int>, millis: Int, onChange: (Int) -> Unit) =
    PresetSlider(label, millis, values, ::secondsLabel, onChange)

/** Settings, Playback routine: the Player's routine options, reachable without starting playback. */
@Composable
fun RoutineScreen(model: AppModel, onBack: () -> Unit, openExtras: () -> Unit) {
    Page("Playback routine", onBack) {
        RiCard { RoutineEditor(model, openExtras) }
    }
}

private fun routineHelp(r: Routine) = when (r) {
    Routine.GUIDED -> "Japanese → English → Your turn → Japanese"
    Routine.JA_EN -> "Japanese → English"
    Routine.EN_JA -> "English → Japanese"
    Routine.JA -> "Japanese only"
    Routine.EN -> "Excluded from Japanese listening time."
    Routine.REPEAT -> "Hear the Japanese, then repeat it in the pause."
    Routine.SHADOW -> "Speak along with the Japanese several times."
    Routine.RECALL -> "English → Your turn → Japanese"
}

@Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.labelLarge, color = Ri.c.textPrimary)
