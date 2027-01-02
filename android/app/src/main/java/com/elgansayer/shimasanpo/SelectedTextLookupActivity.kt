package com.elgansayer.shimasanpo

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.core.analysis.AnalysisSpan
import com.elgansayer.shimasanpo.core.analysis.DictionaryEntry
import com.elgansayer.shimasanpo.explain.JapaneseAnalysisRuntime
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.RiIconButton
import com.elgansayer.shimasanpo.ui.SystemBarIcons
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.theme.ThemeMode
import com.elgansayer.shimasanpo.ui.words.japanese
import com.elgansayer.shimasanpo.ui.words.tagged
import java.text.Normalizer
import kotlinx.coroutines.CancellationException

/** An independent, read-only lookup that returns to the caller without opening the walk. */
class SelectedTextLookupActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val input = lookupInput(intent)
        setContent {
            val native by graph.native.collectAsStateWithLifecycle()
            val colors = ThemeMode.of(native.themeMode, null).tokens(isSystemInDarkTheme(), native.accent, native.tuning.customAccent)
            SystemBarIcons(colors.dark)
            ShimaSanpoTheme(colors, textScale = native.textScale / 100f, display = native.display, density = native.uiDensity, tuning = native.tuning) {
                SelectedTextLookup(input, ::finish)
            }
        }
    }
}

private sealed interface LookupInput {
    data class Text(val source: String) : LookupInput
    data class Error(@StringRes val message: Int) : LookupInput
}

private const val MAX_SELECTION_LENGTH = 240

private fun lookupInput(intent: Intent): LookupInput {
    val raw = if (intent.action == Intent.ACTION_PROCESS_TEXT) {
        runCatching { intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT) }.getOrNull()
    } else null
    if (raw == null) return LookupInput.Error(R.string.selected_text_lookup_empty)
    if (raw.length > MAX_SELECTION_LENGTH) return LookupInput.Error(R.string.selected_text_lookup_too_long)
    val source = Normalizer.normalize(raw.toString().trim(), Normalizer.Form.NFKC)
    if (source.length > MAX_SELECTION_LENGTH) return LookupInput.Error(R.string.selected_text_lookup_too_long)
    val hasJapanese = source.codePoints().anyMatch {
        when (Character.UnicodeScript.of(it)) {
            Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA, Character.UnicodeScript.HAN -> true
            else -> false
        }
    }
    return if (hasJapanese) LookupInput.Text(source) else LookupInput.Error(R.string.selected_text_lookup_empty)
}

private sealed interface LookupResult {
    data object Loading : LookupResult
    data object Failed : LookupResult
    data class Entries(val entries: List<DictionaryEntry>) : LookupResult
    data class Words(val words: List<AnalysisSpan>) : LookupResult
}

@Composable
private fun SelectedTextLookup(input: LookupInput, close: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Ri.c.bg).safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = Space.gutter, end = Space.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Heading(stringResource(R.string.selected_text_lookup_title), Modifier.weight(1f))
            RiIconButton(stringResource(R.string.selected_text_lookup_close), Icons.Filled.Close, close)
        }
        when (input) {
            is LookupInput.Error -> LookupMessage(input.message, Modifier.padding(Space.gutter))
            is LookupInput.Text -> LookupResults(input.source)
        }
    }
}

@Composable
private fun LookupResults(source: String) {
    val context = LocalContext.current
    val result by produceState<LookupResult>(LookupResult.Loading, source) {
        value = try {
            val entries = JapaneseAnalysisRuntime.lookupJapaneseWord(context, source)
            if (entries.isNotEmpty()) LookupResult.Entries(entries)
            else LookupResult.Words(JapaneseAnalysisRuntime.analyzeUncached(context, source)
                .filter { it.entry != null || it.meaning != null })
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            LookupResult.Failed
        }
    }
    LazyColumn(
        contentPadding = PaddingValues(horizontal = Space.gutter, vertical = Space.md),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        val state = result
        if (state !is LookupResult.Entries || state.entries.none { it.written == source }) {
            item { Text(tagged(source), style = Ri.jp.body, color = Ri.c.textPrimary) }
        }
        when (state) {
            LookupResult.Loading -> item { LookupMessage(R.string.selected_text_lookup_loading) }
            LookupResult.Failed -> item { LookupMessage(R.string.selected_text_lookup_unavailable) }
            is LookupResult.Entries -> items(state.entries) { entry ->
                LookupCard(entry.written, entry.reading, entry.senses.take(4))
            }
            is LookupResult.Words -> {
                if (state.words.isEmpty()) item { LookupMessage(R.string.selected_text_lookup_no_match) }
                else {
                    item { Heading(stringResource(R.string.selected_text_lookup_words)) }
                    items(state.words) { word ->
                        LookupCard(
                            word.text,
                            word.reading,
                            word.entry?.senses?.take(4) ?: listOfNotNull(word.meaning),
                            word.base.takeUnless { it == word.text },
                        )
                    }
                }
            }
        }
        if (state is LookupResult.Entries || state is LookupResult.Words && state.words.isNotEmpty()) {
            item { Text(stringResource(R.string.selected_text_lookup_source), style = MaterialTheme.typography.bodySmall, color = Ri.c.textSecondary) }
        }
    }
}

@Composable
private fun LookupCard(written: String, reading: String?, senses: List<String>, base: String? = null) {
    RiCard {
        Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Heading(written, style = Ri.jp.body)
            if (!reading.isNullOrBlank() && reading != written) {
                Text(japanese(reading), style = Ri.jp.reading, color = Ri.c.textSecondary)
            }
            if (base != null) {
                Text(tagged(stringResource(R.string.selected_text_lookup_dictionary_form, base)), color = Ri.c.textSecondary)
            }
            for (sense in senses) Text(tagged(sense), style = MaterialTheme.typography.bodyLarge, color = Ri.c.textPrimary)
        }
    }
}

@Composable
private fun LookupMessage(@StringRes message: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(message),
        modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyLarge,
        color = Ri.c.textSecondary,
    )
}
