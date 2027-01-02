package com.elgansayer.shimasanpo

import android.app.Application
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.elgansayer.shimasanpo.core.study.SharedStudy
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.SystemBarIcons
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.theme.ThemeMode
import com.elgansayer.shimasanpo.ui.words.tagged
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class SharedStudyActivity : ComponentActivity() {
    private val preview: SharedStudyPreviewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        val text = if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            runCatching { intent.getCharSequenceExtra(Intent.EXTRA_TEXT) }.getOrNull()
        } else null
        preview.open(SharedStudy.input(intent.action, intent.type, text))
        setContent {
            val native by graph.native.collectAsStateWithLifecycle()
            val colors = ThemeMode.of(native.themeMode, null).tokens(isSystemInDarkTheme(), native.accent, native.tuning.customAccent)
            SystemBarIcons(colors.dark)
            ShimaSanpoTheme(colors, textScale = native.textScale / 100f, display = native.display, density = native.uiDensity, tuning = native.tuning) {
                SharedStudyPreview(preview, ::finish)
            }
        }
    }
}

internal sealed interface StudyPreview {
    data object Unsupported : StudyPreview
    data object TooLong : StudyPreview
    data class Analyzing(val source: String) : StudyPreview
    data class Unavailable(val source: String) : StudyPreview
    data class Ready(val draft: SharedStudy.Draft) : StudyPreview
    data class Saved(val result: SharedStudy.SaveResult) : StudyPreview
}

/** Passage and choices survive rotation in memory. Only an explicit save reaches learner storage. */
internal class SharedStudyPreviewModel(private val app: Application) : AndroidViewModel(app) {
    var state by mutableStateOf<StudyPreview?>(null)
        private set
    var saving by mutableStateOf(false)
        private set
    var saveFailed by mutableStateOf(false)
        private set
    var sentences by mutableStateOf(emptySet<Int>())
        private set
    var words by mutableStateOf(emptySet<Int>())
        private set

    fun open(input: SharedStudy.Input) {
        if (state != null) return
        when (input) {
            SharedStudy.Input.Unsupported -> state = StudyPreview.Unsupported
            SharedStudy.Input.TooLong -> state = StudyPreview.TooLong
            is SharedStudy.Input.Text -> {
                state = StudyPreview.Analyzing(input.source)
                viewModelScope.launch {
                    state = try {
                        StudyPreview.Ready(analyzeSharedStudy(app, input.source))
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        StudyPreview.Unavailable(input.source)
                    }
                }
            }
        }
    }

    fun toggleSentence(start: Int) {
        if (!saving) sentences = if (start in sentences) sentences - start else sentences + start
    }

    fun toggleWord(start: Int) {
        if (!saving) words = if (start in words) words - start else words + start
    }

    fun save() {
        val draft = (state as? StudyPreview.Ready)?.draft ?: return
        if (saving || (sentences.isEmpty() && words.isEmpty())) return
        saving = true
        saveFailed = false
        viewModelScope.launch {
            try {
                state = StudyPreview.Saved(saveSharedStudy(app, draft, sentences, words))
                sentences = emptySet()
                words = emptySet()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                saveFailed = true
            } finally {
                saving = false
            }
        }
    }
}

@Composable
private fun SharedStudyPreview(model: SharedStudyPreviewModel, close: () -> Unit) {
    val state = model.state
    val listState = key(state is StudyPreview.Saved) { rememberLazyListState() }
    BackHandler(enabled = model.saving) {}
    BoxWithConstraints(Modifier.fillMaxSize().background(Ri.c.bg).safeDrawingPadding()) {
        val scrollActions = maxHeight < (200 * Ri.fontScale).dp
        Column(Modifier.fillMaxSize()) {
            if (!scrollActions) StudyTitle(state, model.saving, close, Modifier.padding(horizontal = Space.gutter))
            LazyColumn(
                Modifier.weight(1f),
                state = listState,
                contentPadding = PaddingValues(horizontal = Space.gutter, vertical = Space.md),
                verticalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                if (scrollActions) item { StudyTitle(state, model.saving, close) }
                when (state) {
                    null -> Unit
                    StudyPreview.Unsupported -> item { StudyMessage(stringResource(R.string.shared_study_unsupported)) }
                    StudyPreview.TooLong -> item {
                        StudyMessage(stringResource(R.string.shared_study_too_long, SharedStudy.MAX_LENGTH))
                    }
                    is StudyPreview.Analyzing -> {
                        item { StudyMessage(stringResource(R.string.shared_study_loading)) }
                        item { PassageText(state.source) }
                    }
                    is StudyPreview.Unavailable -> {
                        item { StudyMessage(stringResource(R.string.shared_study_unavailable)) }
                        item { PassageText(state.source) }
                    }
                    is StudyPreview.Ready -> passageChoices(state.draft, model)
                    is StudyPreview.Saved -> item { StudyReceipt(state.result) }
                }
                if (scrollActions) item { StudyActions(state, model, close) }
            }
            if (!scrollActions) StudyActions(state, model, close, Modifier.padding(Space.gutter))
        }
    }
}

@Composable
private fun StudyTitle(state: StudyPreview?, saving: Boolean, close: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
        Heading(stringResource(R.string.shared_study_title), Modifier.weight(1f), MaterialTheme.typography.headlineSmall)
        if (state !is StudyPreview.Saved) {
            SecondaryButton(stringResource(R.string.shared_study_cancel), close, enabled = !saving)
        }
    }
}

private fun LazyListScope.passageChoices(draft: SharedStudy.Draft, model: SharedStudyPreviewModel) {
    item { StudyMessage(stringResource(R.string.shared_study_choose)) }
    var cursor = 0
    for (sentence in draft.sentences) {
        val preceding = draft.source.substring(cursor, sentence.start)
        if (preceding.isNotBlank()) item { PassageText(preceding) }
        cursor = sentence.start + sentence.text.length

        item(key = "sentence-${sentence.start}") {
            RiCard(padding = Space.sm) {
                if (sentence.canSave) {
                    StudyChoice(sentence.start in model.sentences, !model.saving, { model.toggleSentence(sentence.start) }) {
                        Text(stringResource(R.string.shared_study_sentence), color = Ri.c.textSecondary)
                        PassageText(sentence.text)
                    }
                } else {
                    PassageText(sentence.text)
                    StudyMessage(stringResource(R.string.shared_study_sentence_unavailable))
                }
            }
        }
        items(sentence.words, key = { "word-${it.start}" }) { word ->
            StudyChoice(word.start in model.words, !model.saving, { model.toggleWord(word.start) }, Modifier.padding(start = Space.sm)) {
                val surface = draft.source.substring(word.start, word.end)
                PassageText(surface)
                if (surface != word.written) {
                    Text(
                        tagged(stringResource(R.string.selected_text_lookup_dictionary_form, word.written)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ri.c.textSecondary,
                    )
                }
                if (word.reading.isNotBlank() && word.reading != word.written) {
                    Text(tagged(word.reading), style = Ri.jp.reading, color = Ri.c.textSecondary)
                }
                if (Ri.display.englishShown && word.gloss.isNotBlank()) {
                    Text(tagged(word.gloss), style = Ri.english, color = Ri.c.textPrimary)
                }
            }
        }
    }
    val trailing = draft.source.substring(cursor)
    if (trailing.isNotBlank()) item { PassageText(trailing) }
    if (draft.sentences.all { it.words.isEmpty() }) item { StudyMessage(stringResource(R.string.shared_study_no_words)) }
    else item {
        Text(
            stringResource(R.string.selected_text_lookup_source),
            style = MaterialTheme.typography.bodySmall,
            color = Ri.c.textSecondary,
        )
    }
}

@Composable
private fun StudyChoice(
    checked: Boolean,
    enabled: Boolean,
    toggle: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = { toggle() })
            .padding(vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Checkbox(checked, onCheckedChange = null, enabled = enabled)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) { content() }
    }
}

@Composable
private fun PassageText(text: String) {
    Text(tagged(text), style = Ri.jp.body, color = Ri.c.textPrimary)
}

@Composable
private fun StudyMessage(text: String) {
    Text(
        text,
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyLarge,
        color = Ri.c.textSecondary,
    )
}

@Composable
private fun StudyReceipt(result: SharedStudy.SaveResult) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        if (result.added > 0) StudyMessage(
            pluralStringResource(R.plurals.shared_study_added, result.added, result.added),
        )
        if (result.duplicates > 0) StudyMessage(
            pluralStringResource(R.plurals.shared_study_duplicates, result.duplicates, result.duplicates),
        )
        StudyMessage(stringResource(R.string.shared_study_saved_location))
    }
}

@Composable
private fun StudyActions(
    state: StudyPreview?,
    model: SharedStudyPreviewModel,
    close: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        is StudyPreview.Ready -> Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            if (model.saveFailed) StudyMessage(stringResource(R.string.shared_study_save_failed))
            PrimaryButton(
                stringResource(if (model.saving) R.string.shared_study_saving else R.string.shared_study_save),
                model::save,
                Modifier.fillMaxWidth(),
                enabled = !model.saving && (model.sentences.isNotEmpty() || model.words.isNotEmpty()),
            )
        }
        is StudyPreview.Saved -> PrimaryButton(
            stringResource(R.string.shared_study_done), close, modifier.fillMaxWidth(),
        )
        else -> Unit
    }
}
