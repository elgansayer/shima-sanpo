package com.elgansayer.shimasanpo

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.elgansayer.shimasanpo.data.NativeSettings
import com.elgansayer.shimasanpo.ui.ChipRow
import com.elgansayer.shimasanpo.ui.Choices
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.ScreenHeader
import com.elgansayer.shimasanpo.ui.SliderRow
import com.elgansayer.shimasanpo.ui.screens.libraryLabel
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
internal fun AccentOptions(selected: ThemeAccent, mode: ThemeMode, onSelect: (ThemeAccent) -> Unit) {
    val title = stringResource(R.string.setup_accent)
    Heading(title, style = MaterialTheme.typography.titleMedium)
    if (mode.supportsAccent) {
        val colors = Ri.c
        ChipRow(ThemeAccent.entries.map { it to stringResource(it.label) }, selected, onSelect, colors = { it.swatch(colors) })
    } else {
        Text(stringResource(R.string.setup_accent_help), color = Ri.c.textSecondary, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun AppearanceSetup(
    native: NativeSettings, saving: Boolean, failed: Boolean, back: () -> Unit,
    skip: () -> Unit, finish: (Int, ThemeMode, ThemeAccent, UiDensity) -> Unit,
) {
    val initialTheme = ThemeMode.of(native.themeMode, null)
    val setupThemes = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK) +
        listOfNotNull(initialTheme.takeUnless { it.supportsAccent })
    var theme by rememberSaveable { mutableStateOf(initialTheme) }
    var accent by rememberSaveable { mutableStateOf(native.accent) }
    var uiDensity by rememberSaveable { mutableStateOf(native.uiDensity) }
    var textScale by rememberSaveable { mutableIntStateOf(native.textScale) }
    ScreenHeader(stringResource(R.string.setup_appearance), onBack = back.takeUnless { saving })
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Text(stringResource(R.string.setup_help), color = Ri.c.textSecondary)
        ShimaSanpoTheme(
            theme.tokens(isSystemInDarkTheme(), accent), textScale = textScale / 100f,
            display = native.display, density = uiDensity,
        ) {
            RiCard {
                Heading(stringResource(R.string.setup_preview), style = MaterialTheme.typography.titleMedium)
                Surface(
                    Modifier.fillMaxWidth().padding(top = Space.sm).heightIn(min = Ri.density.control),
                    color = Ri.c.primary, contentColor = Ri.c.onPrimary, shape = Radius.md,
                ) {
                    Box(
                        Modifier.padding(horizontal = Space.card, vertical = Ri.density.rowPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.lib_listen), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        SliderRow(stringResource(R.string.lib_text_size), textScale, NativeSettings.TEXT_SCALE, 5, { "$it%" }) {
            textScale = it
        }
        DisplaySizeOptions(uiDensity) { uiDensity = it }
        val themeTitle = stringResource(R.string.setup_theme)
        Heading(themeTitle, style = MaterialTheme.typography.titleMedium)
        Choices(setupThemes.map { it to stringResource(it.libraryLabel) }, theme, { theme = it }, group = themeTitle)
        AccentOptions(accent, theme) { accent = it }
        if (failed) Text(stringResource(R.string.setup_save_error), color = Ri.c.danger)
        PrimaryButton(
            stringResource(R.string.setup_finish), { finish(textScale, theme, accent, uiDensity) },
            Modifier.fillMaxWidth(), enabled = !saving,
        )
        if (!saving) QuietButton(stringResource(R.string.setup_skip), skip, Modifier.fillMaxWidth())
    }
}
