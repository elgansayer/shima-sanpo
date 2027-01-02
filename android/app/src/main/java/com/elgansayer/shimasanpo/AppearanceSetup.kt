package com.elgansayer.shimasanpo

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elgansayer.shimasanpo.core.content.parseObject
import com.elgansayer.shimasanpo.data.NativeSettings
import com.elgansayer.shimasanpo.ui.ChipRow
import com.elgansayer.shimasanpo.ui.Choices
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.ReadingOtter
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.ScreenHeader
import com.elgansayer.shimasanpo.ui.SliderRow
import com.elgansayer.shimasanpo.ui.words.Expandable
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.theme.ThemeAccent
import com.elgansayer.shimasanpo.ui.theme.ThemeMode
import com.elgansayer.shimasanpo.ui.theme.UiDensity

@Composable
internal fun DisplaySizeOptions(selected: UiDensity, onSelect: (UiDensity) -> Unit) {
    val title = stringResource(R.string.setup_density)
    Heading(title, style = MaterialTheme.typography.titleMedium)
    Choices(UiDensity.entries.map { it to stringResource(it.label) }, selected, onSelect, group = title)
}

@Composable
internal fun AccentOptions(selected: ThemeAccent?, mode: ThemeMode, onSelect: (ThemeAccent) -> Unit) {
    val title = stringResource(R.string.setup_accent)
    Heading(title, style = MaterialTheme.typography.titleMedium)
    if (mode.supportsAccent) {
        val colors = Ri.c
        ChipRow<ThemeAccent?>(
            ThemeAccent.entries.map { it to stringResource(it.label) }, selected,
            { it?.let(onSelect) }, colors = { it?.swatch(colors) ?: colors.green },
        )
    } else {
        Text(stringResource(R.string.setup_accent_help), color = Ri.c.textSecondary, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun AppearanceSetup(
    native: NativeSettings, japanese: Boolean, saving: Boolean, failed: Boolean, back: () -> Unit,
    skip: () -> Unit, finish: (NativeSettings) -> Unit,
) {
    val saver = Saver<NativeSettings, String>({ it.toJson().toString() }, { NativeSettings.fromJson(parseObject(it), native) })
    var draft by rememberSaveable(stateSaver = saver) { mutableStateOf(native) }
    val change: ChangeNative = { draft = it(draft) }
    val mode = ThemeMode.of(draft.themeMode, null)
    ScreenHeader(stringResource(R.string.setup_appearance), onBack = back.takeUnless { saving })
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Text(stringResource(R.string.setup_help), color = Ri.c.textSecondary)
        if (!saving) QuietButton(stringResource(R.string.setup_skip), skip, Modifier.fillMaxWidth())
        ShimaSanpoTheme(
            mode.tokens(isSystemInDarkTheme(), draft.accent, draft.tuning.customAccent), textScale = draft.textScale / 100f,
            display = draft.display, density = draft.uiDensity, tuning = draft.tuning,
        ) {
            RiCard {
                ReadingOtter(Modifier.size(56.dp))
                Heading(stringResource(R.string.setup_preview), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (japanese) "おはようございます" else stringResource(R.string.lib_continue_lesson),
                    style = if (japanese) Ri.jp.body else MaterialTheme.typography.bodyLarge.copy(
                        fontSize = (16 * Ri.studyScale).sp,
                        lineHeight = (16 * Ri.studyScale * Ri.display.lineGap.factor).sp,
                    ),
                )
                Text(stringResource(R.string.setup_preview_translation), style = Ri.english)
                Surface(
                    Modifier.fillMaxWidth().padding(top = Space.sm).heightIn(min = Ri.control),
                    color = Ri.c.primary, contentColor = Ri.c.onPrimary, shape = Radius.md,
                ) {
                    Box(Modifier.padding(horizontal = Space.card, vertical = Ri.rowPadding), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.lib_listen), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        var custom by rememberSaveable { mutableStateOf(false) }
        PresetChoices(draft, change) { custom = !custom }
        SliderRow(stringResource(R.string.lib_text_size), draft.textScale, NativeSettings.TEXT_SCALE, 5, { "$it%" }) { value ->
            change { it.copy(textScale = value) }
        }
        DisplaySizeOptions(draft.uiDensity) { value -> change { it.copy(uiDensity = value) } }
        if (custom) SizeControls(draft, change, includeFurigana = japanese)
        ThemeChoices(draft, change)
        Expandable("Practice preferences (optional)", initiallyOpen = false) {
            PracticeOptions(draft.practice, japanese) { profile -> change { it.copy(practice = profile) } }
        }
        if (failed) Text(stringResource(R.string.setup_save_error), color = Ri.c.danger)
        PrimaryButton(
            stringResource(R.string.setup_finish), { finish(draft) }, Modifier.fillMaxWidth(), enabled = !saving,
        )
    }
}
