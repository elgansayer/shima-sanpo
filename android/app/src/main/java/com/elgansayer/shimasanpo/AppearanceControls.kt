package com.elgansayer.shimasanpo

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.core.content.edit
import com.elgansayer.shimasanpo.core.content.parseObject
import com.elgansayer.shimasanpo.core.display.LineGap
import com.elgansayer.shimasanpo.data.AppearanceDocument
import com.elgansayer.shimasanpo.data.AppearanceTuning
import com.elgansayer.shimasanpo.data.CardSpacing
import com.elgansayer.shimasanpo.data.IconSize
import com.elgansayer.shimasanpo.data.NativeSettings
import com.elgansayer.shimasanpo.data.PracticeProfile
import com.elgansayer.shimasanpo.data.SidebarPlacement
import com.elgansayer.shimasanpo.ui.Choices
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.PresetSlider
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.SliderRow
import com.elgansayer.shimasanpo.ui.Toggle
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.theme.ThemeAccent
import com.elgansayer.shimasanpo.ui.theme.ThemeMode
import com.elgansayer.shimasanpo.ui.theme.UiDensity
import com.elgansayer.shimasanpo.ui.words.Expandable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal typealias ChangeNative = ((NativeSettings) -> NativeSettings) -> Unit

internal enum class DisplayPreset(
    val label: String, private val density: UiDensity, private val menu: Int, private val study: Int,
    private val scale: Int, private val spacing: CardSpacing, private val lines: LineGap, private val icon: IconSize,
) {
    COMPACT("Compact", UiDensity.COMPACT, 95, 100, 90, CardSpacing.TIGHT, LineGap.COMPACT, IconSize.SMALL),
    COMFORTABLE("Comfortable", UiDensity.STANDARD, 100, 100, 100, CardSpacing.NORMAL, LineGap.COMFORT, IconSize.MEDIUM),
    SPACIOUS("Spacious", UiDensity.LARGE, 110, 115, 105, CardSpacing.RELAXED, LineGap.COMFORT, IconSize.LARGE),
    EASY_READING("Easy Reading", UiDensity.LARGE, 130, 150, 100, CardSpacing.RELAXED, LineGap.EXTRA, IconSize.LARGE);

    fun apply(s: NativeSettings): NativeSettings {
        val aids = if (this == EASY_READING) 130 else 100
        return s.copy(
            textScale = menu, uiDensity = density,
            display = s.display.copy(lineGap = lines, englishScale = aids, readingScale = aids, bold = this == EASY_READING),
            tuning = s.tuning.copy(uiScale = scale, studyScale = study, cardSpacing = spacing.key, icons = icon.key),
        )
    }
}

internal val portableThemeChoices = listOf(
    ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.PAPER, ThemeMode.MIDNIGHT, ThemeMode.OLED,
    ThemeMode.MATCHA, ThemeMode.SAKURA, ThemeMode.OCEAN, ThemeMode.CONTRAST,
)

@Composable
internal fun ChoiceHeading(label: String) = Heading(label, style = MaterialTheme.typography.titleMedium)

/** Profile selection never changes theme, playback, the learning language or other preferences. */
@Composable
internal fun PresetChoices(native: NativeSettings, change: ChangeNative, custom: () -> Unit = {}) {
    val label = "Display preset"
    ChoiceHeading(label)
    val current = DisplayPreset.entries.firstOrNull { it.apply(native) == native }
    Choices<DisplayPreset?>(DisplayPreset.entries.map { it to it.label } + (null to "Custom"), current, { preset ->
        if (preset == null) custom() else change(preset::apply)
    }, group = label)
}

@Composable
internal fun SizeControls(native: NativeSettings, change: ChangeNative, includeFurigana: Boolean) {
    val percent: (Int) -> String = { "$it%" }
    SliderRow("Interface size", native.tuning.uiScale, AppearanceTuning.UI_SCALE, 5, percent, live = false) { n ->
        change { it.copy(tuning = it.tuning.copy(uiScale = n)) }
    }
    SliderRow("Study text", native.tuning.studyScale, AppearanceTuning.STUDY_SCALE, 5, percent, live = false) { n ->
        change { it.copy(tuning = it.tuning.copy(studyScale = n)) }
    }
    SliderRow("Translation text", native.display.englishScale, AppearanceTuning.TRANSLATION_SCALE, 5, percent, live = false) { n ->
        change { it.copy(display = it.display.copy(englishScale = n)) }
    }
    if (includeFurigana) {
        SliderRow("Furigana", native.display.readingScale, AppearanceTuning.FURIGANA_SCALE, 5, percent, live = false) { n ->
            change { it.copy(display = it.display.copy(readingScale = n)) }
        }
    }
    val spacing = listOf(LineGap.COMPACT to "Tight", LineGap.COMFORT to "Normal", LineGap.EXTRA to "Relaxed")
    ChoiceHeading("Line spacing")
    Choices(spacing, native.display.lineGap, { n -> change { it.copy(display = it.display.copy(lineGap = n)) } }, group = "Line spacing")
    ChoiceHeading("Card spacing")
    Choices(CardSpacing.entries.map { it to it.key.replaceFirstChar(Char::uppercase) }, native.tuning.spacing, { n ->
        change { it.copy(tuning = it.tuning.copy(cardSpacing = n.key)) }
    }, group = "Card spacing")
    ChoiceHeading("Icon size")
    Choices(IconSize.entries.map { it to it.key.replaceFirstChar(Char::uppercase) }, native.tuning.iconSize, { n ->
        change { it.copy(tuning = it.tuning.copy(icons = n.key)) }
    }, group = "Icon size")
}

@Composable
internal fun LayoutOptions(native: NativeSettings, change: ChangeNative) {
    ChoiceHeading("Island layout")
    Choices(listOf(false to "List", true to "Grid"), native.tuning.grid, { grid ->
        change { it.copy(tuning = it.tuning.copy(grid = grid)) }
    }, group = "Island layout")
    Toggle("Split view on wide screens", native.tuning.tabletSplit == true) { value ->
        change { it.copy(tuning = it.tuning.copy(tabletSplit = value)) }
    }
    PresetSlider("Content width", native.tuning.contentWidth, listOf(0, 480, 600, 720, 840, 960, 1080, 1200), {
        if (it == 0) "Automatic" else "$it dp"
    }) { value -> change { it.copy(tuning = it.tuning.copy(contentWidth = value)) } }
    ChoiceHeading("Navigation placement")
    val locations = listOf(SidebarPlacement.AUTO to "Automatic", SidebarPlacement.LEADING to "Start",
        SidebarPlacement.TRAILING to "End", SidebarPlacement.BOTTOM to "Bottom")
    Choices(locations, native.tuning.sidebar, { value ->
        change { it.copy(tuning = it.tuning.copy(sidebar = value)) }
    }, group = "Navigation placement")
}

/** Keep section state after navigation away, recreation and restart. */
@Composable
internal fun RememberedAppearanceSection(
    id: String, title: String, initiallyOpen: Boolean = false, reveal: Boolean = false,
    onRevealed: () -> Unit = {}, content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("settings_sections", 0) }
    Expandable(title, prefs.getBoolean(id, initiallyOpen), onExpanded = { open -> prefs.edit { putBoolean(id, open) } },
        revealRequested = reveal, onRevealed = onRevealed, content = content)
}

@Composable
internal fun PracticeOptions(profile: PracticeProfile, japanese: Boolean, onChange: (PracticeProfile) -> Unit) {
    ChoiceHeading("Learning level")
    val levels = listOf("" to "Not sure", "beginner" to "Beginner", "intermediate" to "Intermediate", "advanced" to "Advanced") +
        if (japanese) listOf("n5" to "N5", "n4" to "N4", "n3" to "N3", "n2" to "N2") else emptyList()
    Choices(levels, profile.level.takeIf { key -> levels.any { it.first == key } }.orEmpty(), {
        onChange(profile.copy(level = it))
    }, group = "Learning level")
    ChoiceHeading("Main goal")
    Choices(listOf("" to "No preference", "listening" to "Listening", "reading" to "Reading", "review" to "Review"),
        profile.goal, { onChange(profile.copy(goal = it)) }, group = "Main goal")
    PresetSlider("Daily practice", profile.minutes, PracticeProfile.MINUTES, { if (it == 0) "Off" else "$it min" }) {
        onChange(profile.copy(minutes = it))
    }
}

@Composable
internal fun ThemeChoices(native: NativeSettings, change: ChangeNative, extraThemes: Boolean = false) {
    val mode = ThemeMode.of(native.themeMode, null)
    val options = if (extraThemes) ThemeMode.entries.toList() else portableThemeChoices
    ChoiceHeading(stringResource(R.string.setup_theme))
    Choices((options + mode).distinct().map { it to it.displayLabel() }, mode, {
        change { current -> current.copy(themeMode = it.key) }
    }, group = stringResource(R.string.setup_theme))
    AccentOptions(native.accent.takeUnless { native.tuning.customAccent != null }, mode) { value ->
        change { it.copy(accent = value, tuning = it.tuning.copy(customAccent = null)) }
    }
    if (mode.supportsAccent) {
        var hex by rememberSaveable(native.tuning.customAccent) { mutableStateOf(native.tuning.customAccent.orEmpty()) }
        val valid = AppearanceTuning.ACCENT_HEX.matches(hex)
        OutlinedTextField(
            hex, { hex = it.take(7) }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("Custom accent (#RRGGBB)") }, isError = hex.isNotEmpty() && !valid,
        )
        SecondaryButton("Apply custom accent", { change { it.copy(tuning = it.tuning.copy(customAccent = hex)) } }, enabled = valid)
    }
}

@Composable
internal fun AppearanceTransfer(native: NativeSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf<String?>(null) }
    val export = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            result = try {
                val bytes = AppearanceDocument.encode(native).toString().encodeToByteArray()
                withContext(Dispatchers.IO) { requireNotNull(context.contentResolver.openOutputStream(uri)).use { it.write(bytes) } }
                "Appearance exported"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                "Could not export appearance"
            }
        }
    }
    val import = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            result = try {
                val document = withContext(Dispatchers.IO) {
                    requireNotNull(context.contentResolver.openInputStream(uri)).use {
                        val bytes = ByteArray(AppearanceDocument.MAX_BYTES + 1)
                        var count = 0
                        while (count < bytes.size) {
                            val read = it.read(bytes, count, bytes.size - count)
                            if (read < 0) break
                            count += read
                        }
                        require(count < bytes.size)
                        parseObject(bytes.decodeToString(endIndex = count))
                    }
                }
                context.graph.prefs.update { AppearanceDocument.decode(document, it) }
                "Appearance imported"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                "Could not import appearance. Choose a valid appearance JSON file."
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        SecondaryButton("Export appearance", { export.launch("shima-appearance.json") }, Modifier.fillMaxWidth())
        SecondaryButton("Import appearance", { import.launch(arrayOf("application/json", "text/plain")) }, Modifier.fillMaxWidth())
        result?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
    }
}

@Composable
private fun ThemeMode.displayLabel(): String = when (this) {
    ThemeMode.SYSTEM -> stringResource(R.string.lib_theme_system)
    ThemeMode.LIGHT -> stringResource(R.string.lib_theme_light)
    ThemeMode.DARK -> stringResource(R.string.lib_theme_dark)
    ThemeMode.PAPER -> stringResource(R.string.lib_theme_paper)
    ThemeMode.BLACK -> stringResource(R.string.lib_theme_black)
    ThemeMode.YELLOW -> stringResource(R.string.lib_theme_yellow)
    ThemeMode.CREAM -> stringResource(R.string.lib_theme_cream)
    else -> label
}
