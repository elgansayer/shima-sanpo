package com.elgansayer.shimasanpo.ui.screens

import com.elgansayer.shimasanpo.R
import com.elgansayer.shimasanpo.ui.RiSheet
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.display.AppFont
import com.elgansayer.shimasanpo.core.display.DisplaySettings
import com.elgansayer.shimasanpo.core.display.JapaneseFont
import com.elgansayer.shimasanpo.core.display.KanaReading
import com.elgansayer.shimasanpo.core.display.LetterGap
import com.elgansayer.shimasanpo.core.display.LineGap
import com.elgansayer.shimasanpo.core.display.WordGap
import com.elgansayer.shimasanpo.data.NativeSettings
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Choices
import com.elgansayer.shimasanpo.ui.ConfirmDialog
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.RiIconButton
import com.elgansayer.shimasanpo.ui.ScreenHeader
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.PresetSlider
import com.elgansayer.shimasanpo.ui.SliderRow
import com.elgansayer.shimasanpo.ui.Toggle
import com.elgansayer.shimasanpo.ui.androidSelectable
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.theme.ThemeMode
import com.elgansayer.shimasanpo.ui.theme.jaSize
import com.elgansayer.shimasanpo.ui.withCourse
import com.elgansayer.shimasanpo.ui.withSetting
import com.elgansayer.shimasanpo.ui.words.EnglishText
import com.elgansayer.shimasanpo.ui.words.LineShown
import com.elgansayer.shimasanpo.ui.words.LineText
import com.elgansayer.shimasanpo.ui.words.wordGap
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlin.math.roundToInt

/** The display options, grouped: the pages of Settings and the choices at the top of the quick panel. */
enum class DisplayGroup(val label: String, val title: String) {
    TEXT("Text", "Text and size"), JAPANESE("Japanese", "Japanese"), COLOURS("Colours", "Colours")
}

private val SAMPLE = LineShown("駅で友だちと会います。", "えきで ともだちと あいます。", "I’m meeting a friend at the station.", "Eki de tomodachi to aimasu.", cuts = "2/1 -2/1 4/3 -2/1 5")

/** Opens the display options over the screen the learner is reading. */
@Composable
fun DisplayButton(model: AppModel) = RiIconButton("Text and display options", Icons.Filled.FormatSize, { model.displayOpen.value = true })

/** A sample line in the current settings. Its height is fixed, so the slider in use never moves under the finger. */
@Composable
private fun DisplayPreview(model: AppModel, s: UserState, group: DisplayGroup) {
    val window = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val share = if (Ri.fontScale > 1.3f || window < 640.dp) 0.20f else 0.26f
    val t = Ri.c
    Box(
        Modifier.fillMaxWidth().height((window * share).coerceIn(80.dp, 340.dp)).clip(Radius.lg).background(t.surface1).border(1.dp, t.borderStrong, Radius.lg)
            .verticalScroll(rememberScrollState()).padding(Space.card),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            LineText(model, s, SAMPLE, style = Ri.jp.hero, tappable = false)
            if (group != DisplayGroup.JAPANESE) EnglishText(SAMPLE.english, "sample")
        }
    }
}

/** One group of display options as a Settings page: the sample stays in view above the scrolling options. */
@Composable
fun DisplayScreen(model: AppModel, group: DisplayGroup, onBack: () -> Unit) {
    val s by model.learner.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        ScreenHeader(group.title, onBack = onBack)
        Box(Modifier.widthIn(max = 720.dp).padding(horizontal = Space.gutter)) { DisplayPreview(model, s, group) }
        Column(
            Modifier.widthIn(max = 720.dp).fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(start = Space.gutter, end = Space.gutter, top = Space.md, bottom = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) { DisplayOptions(model, s, group) }
    }
}

/** The quick panel behind [DisplayButton]: every display option without leaving the line being read. */
@Composable
fun DisplaySheetHost(model: AppModel) {
    val open by model.displayOpen.collectAsStateWithLifecycle()
    if (!open) return
    val s by model.learner.collectAsStateWithLifecycle()
    val close = { model.displayOpen.value = false }
    var group by rememberSaveable { mutableStateOf(DisplayGroup.TEXT) }
    RiSheet(close, Ri.c.bg) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Space.gutter)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Text and display", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge, color = Ri.c.textPrimary)
                RiIconButton("Close", Icons.Filled.Close, close)
            }
            DisplayPreview(model, s, group)
            Column(
                Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(top = Space.md, bottom = Space.xl),
                verticalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                Choices(DisplayGroup.entries.map { it to it.label }, group, { group = it })
                DisplayOptions(model, s, group)
            }
        }
    }
}

@Composable
private fun DisplayOptions(model: AppModel, s: UserState, group: DisplayGroup) = when (group) {
    DisplayGroup.TEXT -> TextOptions(model)
    DisplayGroup.JAPANESE -> JapaneseOptions(model, s)
    DisplayGroup.COLOURS -> ColourOptions(model, s)
}

/** A titled card of options, evenly spaced. */
@Composable
internal fun OptionCard(title: String, help: String? = null, content: @Composable ColumnScope.() -> Unit) {
    RiCard {
        Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Column {
                Heading(title, style = MaterialTheme.typography.titleMedium)
                if (help != null) Text(help, style = MaterialTheme.typography.bodyMedium, color = Ri.c.textSecondary)
            }
            content()
        }
    }
}

/** A labelled choice. */
@Composable
internal fun <T> OptionChoice(label: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Ri.c.textPrimary, fontWeight = FontWeight.Medium)
        Choices(options, selected, onSelect, group = label)
    }
}

private val percent: (Int) -> String = { "$it%" }

@Composable
private fun TextOptions(model: AppModel) {
    val native by model.native.collectAsStateWithLifecycle()
    val d = native.display
    OptionCard("Size") {
        // Applied when the finger lifts: this slider changes the size of its own row.
        SliderRow("All app text", native.textScale, NativeSettings.TEXT_SCALE, 5, percent, live = false) { v -> model.native { it.copy(textScale = v) } }
        SliderRow("English translation", d.englishScale, DisplaySettings.PART_SCALE, 10, percent) { v -> model.display { it.copy(englishScale = v) } }
        SliderRow("Romaji", d.romajiScale, DisplaySettings.PART_SCALE, 10, percent) { v -> model.display { it.copy(romajiScale = v) } }
        val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("study", android.content.Context.MODE_PRIVATE)
        var highlight by remember { mutableStateOf(prefs.getBoolean("highlight", true)) }
        Toggle("Highlight spoken words", highlight) { on ->
            highlight = on
            prefs.edit().putBoolean("highlight", on).apply()
        }
        Toggle("Bold text", d.bold) { on -> model.display { it.copy(bold = on) } }
    }
    OptionCard("Motion") { ReduceMotionOption(model) }
    OptionCard("Letters") {
        OptionChoice("Font for English", AppFont.entries.map { it to it.label }, d.appFont) { v -> model.display { it.copy(appFont = v) } }
    }
    OptionCard("English under lines") {
        Toggle("Show English", d.englishShown) { on -> model.display { it.copy(englishShown = on) } }
    }
    Presets(model)
}

@Composable
internal fun ReduceMotionOption(model: AppModel) {
    Toggle(stringResource(R.string.lib_reduce_motion), Ri.display.reduceMotion) { enabled ->
        model.display { it.copy(reduceMotion = enabled) }
    }
}

@Composable
private fun JapaneseOptions(model: AppModel, s: UserState) {
    val d = Ri.display
    val kanji = !s.kanaOnly()
    OptionCard("Size") {
        SliderRow("Japanese text", Ri.jp.chosenSp.roundToInt(), DisplaySettings.JAPANESE_SP, 2, { "$it sp" }) { v ->
            model.display { it.copy(japaneseSp = v) }
            // The website keeps its own, narrower size; follow it as far as it goes.
            model.update { it.withSetting("fontSize", (v / 0.62).roundToInt().coerceIn(30, 68)) }
        }
        SliderRow("Kana reading and furigana", d.readingScale, DisplaySettings.PART_SCALE, 10, percent) { v -> model.display { it.copy(readingScale = v) } }
        OptionChoice("Japanese font", JapaneseFont.entries.map { it to it.label }, d.japaneseFont) { v -> model.display { it.copy(japaneseFont = v) } }
    }
    OptionCard("Spacing") {
        PresetSlider("Between kana", d.letterGap, LetterGap.entries, { it.label }) { v -> model.display { it.copy(letterGap = v) } }
        PresetSlider("Between words", wordGap(s, d), WordGap.entries, { it.label }) { v ->
            // The website knows only spaces or none; the width is this phone's.
            if (v != WordGap.NONE) model.display { it.copy(wordGap = v) }
            model.update { it.withSetting("spacing", v != WordGap.NONE) }
        }
        PresetSlider("Between lines", d.lineGap, LineGap.entries, { it.label }) { v -> model.display { it.copy(lineGap = v) } }
    }
    OptionCard("Kanji and kana") {
        Toggle("Show kanji", kanji) { on -> model.update { it.withCourse("kanji", JsonPrimitive(on)) } }
        if (kanji) OptionChoice("Kana reading", KanaReading.entries.map { it to it.label }, d.kanaReading) { v -> model.display { it.copy(kanaReading = v) } }
    }
    OptionCard("Romaji") {
        val lines = s.settingBool("romaji")
        Toggle("Under lines", lines) { on -> model.update { it.withSetting("romaji", on) } }
        Toggle("In the Player", d.playerRomaji ?: lines) { on -> model.display { it.copy(playerRomaji = on) } }
        Toggle("Word details", d.wordRomaji) { on -> model.display { it.copy(wordRomaji = on) } }
    }
    OptionCard("Words") {
        Toggle("Alternate word colours", d.colourWords) { on -> model.display { it.copy(colourWords = on) } }
        Toggle("Underline words", d.underlineWords) { on -> model.display { it.copy(underlineWords = on) } }
    }
    Presets(model)
}

/** Every colour theme, each drawn in its own colours. The chosen one also has a tick and a thicker edge. */
@Composable
internal fun ColourOptions(model: AppModel, s: UserState, sample: String = "あ", localize: Boolean = false) {
    val native by model.native.collectAsStateWithLifecycle()
    val t = Ri.c
    val mode = ThemeMode.of(native.themeMode, s.setting("dark")?.booleanOrNull)
    val systemDark = isSystemInDarkTheme()
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        for (m in ThemeMode.entries) {
            val c = m.tokens(systemDark)
            val on = m == mode
            Row(
                Modifier.fillMaxWidth().heightIn(min = 72.dp).clip(Radius.md).background(c.bg)
                    .border(if (on) 3.dp else 1.dp, if (on) t.primary else t.borderStrong, Radius.md)
                    .androidSelectable(on) {
                        model.native { it.copy(themeMode = m.key) }
                        // The website has only light and dark; keep its setting in step for backups.
                        if (m != ThemeMode.SYSTEM) model.update { it.withSetting("dark", c.dark) }
                    }
                    .padding(horizontal = Space.card, vertical = Space.md),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                Text(sample, Modifier.clip(Radius.sm).background(c.primaryContainer).padding(horizontal = Space.md, vertical = Space.xs).clearAndSetSemantics {}, style = MaterialTheme.typography.headlineSmall, color = c.onPrimaryContainer)
                Column(Modifier.weight(1f)) {
                    val label = if (localize) androidx.compose.ui.res.stringResource(m.libraryLabel) else m.label
                    Text(label, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    if (!localize) Text(m.help, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                }
                if (on) Icon(Icons.Filled.Check, null, Modifier.size(28.dp), tint = c.primary)
            }
        }
    }
}

/** One tap to large, bold, widely spaced text, and one back to how the app started. */
@Composable
private fun Presets(model: AppModel) {
    var asking by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    OptionCard("Start from") {
        SecondaryButton("Large and clear", {
            model.display { DisplaySettings.largeAndClear(it) }
            model.native { it.copy(textScale = maxOf(it.textScale, 130)) }
            note = "Large and clear is on. Adjust anything you like."
        }, Modifier.fillMaxWidth(), icon = Icons.Filled.ZoomIn)
        Text("Large, bold and widely spaced, in the two high-legibility fonts.", style = MaterialTheme.typography.bodyMedium, color = Ri.c.textSecondary)
        HorizontalDivider(color = Ri.c.borderSubtle)
        QuietButton("Reset text and Japanese", { asking = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.RestartAlt)
        note?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyLarge, color = Ri.c.textPrimary) }
    }
    if (asking) ConfirmDialog(
        "Reset text and Japanese?", "Sizes, spacing, fonts, kanji, romaji and English go back to how the app started. Your colours and progress stay.", "Reset",
        onConfirm = {
            model.native { it.copy(textScale = 100, display = DisplaySettings()) }
            model.update { it.withSetting("fontSize", 44).withSetting("spacing", true).withSetting("romaji", false).withCourse("kanji", JsonPrimitive(false)) }
            note = "Text and Japanese are back to how the app started."
        },
        onDismiss = { asking = false }, destructive = false,
    )
}

/** The current choices in a few words, for the row that opens each page. */
internal fun displaySummary(group: DisplayGroup, s: UserState, native: NativeSettings): String {
    val d = native.display
    return when (group) {
        DisplayGroup.TEXT -> listOfNotNull("App text ${native.textScale}%", if (d.bold) "bold" else null, if (!d.englishShown) "English hidden" else null)
        DisplayGroup.JAPANESE -> listOfNotNull(
            "Size ${if (d.japaneseSp > 0) d.japaneseSp else jaSize(s.settingNumber("fontSize")).roundToInt()}",
            if (s.kanaOnly()) "kana only" else "kanji", if (s.settingBool("romaji")) "romaji" else null,
        )
        DisplayGroup.COLOURS -> listOf(ThemeMode.of(native.themeMode, s.setting("dark")?.booleanOrNull).label)
    }.joinToString(" · ")
}

private val ThemeMode.libraryLabel: Int get() = when (this) {
    ThemeMode.SYSTEM -> com.elgansayer.shimasanpo.R.string.lib_theme_system
    ThemeMode.LIGHT -> com.elgansayer.shimasanpo.R.string.lib_theme_light
    ThemeMode.DARK -> com.elgansayer.shimasanpo.R.string.lib_theme_dark
    ThemeMode.PAPER -> com.elgansayer.shimasanpo.R.string.lib_theme_paper
    ThemeMode.BLACK -> com.elgansayer.shimasanpo.R.string.lib_theme_black
    ThemeMode.YELLOW -> com.elgansayer.shimasanpo.R.string.lib_theme_yellow
    ThemeMode.CREAM -> com.elgansayer.shimasanpo.R.string.lib_theme_cream
}
