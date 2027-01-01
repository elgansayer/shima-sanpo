package com.elgansayer.shimasanpo

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import com.elgansayer.shimasanpo.core.interop.StudyPack
import kotlinx.serialization.json.*
import com.elgansayer.shimasanpo.ui.*
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.words.studyTextStyle
import kotlinx.coroutines.launch

internal class Phrase(source: String = "", translation: String = "") {
    val source = TextFieldState(source)
    val translation = TextFieldState(translation)

    fun line() = if (translation.text.isEmpty()) source.text.toString() else "${source.text}|${translation.text}"

    fun containsList() = source.text.any { it == '|' || it == '\n' || it == '\r' } ||
        translation.text.any { it == '\n' || it == '\r' }
}

/**
 * Keep the actual editing buffers across rotation and language selection. An outgoing field's
 * final callback used to overwrite a just-entered translation with its previous value.
 * A large pasted list stays out of the activity's saved-state Bundle.
 */
internal class IslandDraft : ViewModel() {
    var title by mutableStateOf(TextFieldState())
        private set
    val phrases = mutableStateListOf(Phrase())
    var list by mutableStateOf<TextFieldState?>(null)
        private set

    fun text() = list?.text?.toString() ?: phrases.joinToString("\n") { it.line() }

    val pastedList: Boolean
        get() = list == null && phrases.any { it.containsList() }

    val lineCount: Int
        get() = list?.text?.lineSequence()?.count { it.isNotBlank() } ?: phrases.count { it.source.text.isNotBlank() }

    fun toggleList() {
        val raw = list
        if (raw == null) {
            list = TextFieldState(text())
        } else {
            if (lineCount > StudyPack.MAX_LINES) return
            val pairs = raw.text.lineSequence().filter { it.isNotBlank() }
                .map { Phrase(it.substringBefore('|'), it.substringAfter('|', "")) }.toList()
            phrases.clear()
            phrases.addAll(pairs.ifEmpty { listOf(Phrase()) })
            list = null
        }
    }

    fun clear() {
        title = TextFieldState()
        phrases.clear()
        phrases.add(Phrase())
        list = null
    }

    fun restore(savedTitle: String, savedText: String) {
        title = TextFieldState(savedTitle)
        phrases.clear()
        phrases.add(Phrase())
        list = TextFieldState(savedText)
    }

    fun snapshot(): JsonObject = buildJsonObject {
        put("title", title.text.toString())
        list?.let { put("raw", it.text.toString()) } ?: putJsonArray("phrases") {
            phrases.forEach { phrase -> addJsonObject {
                put("source", phrase.source.text.toString())
                put("meaning", phrase.translation.text.toString())
            } }
        }
    }

    fun restore(snapshot: JsonObject) {
        title = TextFieldState(snapshot["title"]?.jsonPrimitive?.contentOrNull.orEmpty())
        phrases.clear()
        val raw = snapshot["raw"]?.jsonPrimitive?.contentOrNull
        if (raw != null) {
            list = TextFieldState(raw)
        } else {
            list = null
            phrases.addAll(snapshot["phrases"]?.jsonArray.orEmpty().map { item ->
                val row = item.jsonObject
                Phrase(row["source"]?.jsonPrimitive?.contentOrNull.orEmpty(), row["meaning"]?.jsonPrimitive?.contentOrNull.orEmpty())
            }.ifEmpty { listOf(Phrase()) })
        }
    }

    fun setMeaningAt(index: Int, value: String) {
        if (list != null) {
            val rows = list!!.text.toString().lineSequence().toMutableList()
            val target = rows.indices.filter { rows[it].isNotBlank() }.getOrNull(index) ?: return
            rows[target] = rows[target].substringBefore('|') + "|" + value
            list!!.edit { replace(0, length, rows.joinToString("\n")) }
        } else {
            val phrase = phrases.getOrNull(index) ?: return
            phrase.translation.edit { replace(0, length, value) }
        }
    }

    fun canSave(requireTitle: Boolean = true): Boolean {
        if ((requireTitle && title.text.isBlank()) || lineCount !in 1..StudyPack.MAX_LINES || pastedList) return false
        val raw = list
        if (raw != null) return raw.text.lineSequence().all { it.isBlank() || it.substringBefore('|').isNotBlank() }
        return phrases.none { it.source.text.isBlank() && it.translation.text.isNotBlank() }
    }

    fun hasContent(): Boolean = title.text.isNotBlank() || list?.text?.isNotBlank() == true ||
        phrases.any { it.source.text.isNotBlank() || it.translation.text.isNotBlank() }
}

@Composable
internal fun IslandEditor(
    draft: IslandDraft, learn: String, meaning: String, busy: Boolean, change: (LanguageTarget) -> Unit,
    close: () -> Unit, discard: () -> Unit = close, requiresTitle: Boolean = true, preview: @Composable () -> Unit = {},
    save: (String, String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val scroll = rememberLazyListState()
    val input = KeyboardOptions(autoCorrectEnabled = false)
    val next = input.copy(imeAction = ImeAction.Next)
    val raw = draft.list
    val focus = LocalFocusManager.current
    var confirmDiscard by remember { mutableStateOf(false) }
    val tooMany by remember(draft) { derivedStateOf { draft.list != null && draft.lineCount > StudyPack.MAX_LINES } }
    val ready by remember(draft, requiresTitle) { derivedStateOf { draft.canSave(requiresTitle) } }
    // Expose delimiters before saving a bilingual list pasted into a single field.
    LaunchedEffect(draft) {
        snapshotFlow { draft.pastedList }.collect { if (it && draft.pastedList) draft.toggleList() }
    }
    Column(Modifier.fillMaxWidth()) {
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f, fill = false), state = scroll,
            verticalArrangement = Arrangement.spacedBy(Space.md), contentPadding = PaddingValues(bottom = Space.sm),
        ) {
            if (raw != null) {
                item("list") {
                    OutlinedTextField(
                        raw, Modifier.fillMaxWidth(), lineLimits = TextFieldLineLimits.MultiLine(4, 12),
                        label = { Text(stringResource(R.string.lib_lines)) }, keyboardOptions = input, shape = Radius.md,
                        isError = tooMany,
                        supportingText = if (tooMany) {
                            { Text("${draft.lineCount} / ${StudyPack.MAX_LINES}") }
                        } else null,
                    )
                }
                item("languages") {
                    RiCard(padding = 0.dp) {
                        LanguagePair(learn, meaning, LocalResources.current.configuration.locales[0], change)
                    }
                }
            } else {
                itemsIndexed(draft.phrases.ifEmpty { listOf(Phrase()) }) { i, phrase ->
                    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        if (draft.phrases.size > 1) Row(verticalAlignment = Alignment.CenterVertically) {
                            val label = stringResource(R.string.lib_line) + " " + (i + 1)
                            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = Ri.c.primary)
                            RiIconButton(stringResource(R.string.lib_remove_line) + " · " + (i + 1), Icons.Filled.Close, {
                                draft.phrases.remove(phrase)
                            })
                        }
                        PhraseField(phrase.source, learn, original = true, change)
                        PhraseField(phrase.translation, meaning, original = false, change)
                    }
                }
            }
            if (requiresTitle) item("title") {
                OutlinedTextField(
                    draft.title, Modifier.fillMaxWidth(), lineLimits = TextFieldLineLimits.SingleLine,
                    label = { Text(stringResource(R.string.lib_title)) }, keyboardOptions = next, shape = Radius.md,
                )
            }
            item("preview") { preview() }
            item("format") {
                FlowRow(
                    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    if (raw == null && draft.phrases.size < StudyPack.MAX_LINES) QuietButton(stringResource(R.string.lib_add_line), {
                        focus.clearFocus()
                        draft.phrases.add(Phrase())
                        scope.launch { scroll.scrollToItem(draft.phrases.size) }
                    }, icon = Icons.Filled.Add)
                    if (!tooMany) QuietButton(
                        stringResource(if (raw == null) R.string.lib_edit_list else R.string.lib_edit_pairs),
                        { focus.clearFocus(); draft.toggleList() }, icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                    )
                    if (draft.hasContent()) QuietButton("Discard draft", { focus.clearFocus(); confirmDiscard = true })
                }
            }
        }
        // The keyboard can cover most of a short phone. Save stays within thumb reach.
        Row(
            Modifier.fillMaxWidth().padding(vertical = Space.sm),
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuietButton("Back", close, Modifier.weight(1f))
            PrimaryButton(
                stringResource(R.string.lib_save), { save(draft.title.text.toString(), draft.text()) },
                Modifier.weight(1.65f), enabled = !busy && ready,
            )
        }
    if (confirmDiscard) RiDialog(
        onDismiss = { confirmDiscard = false }, title = "Discard this draft?",
        text = { Text("The sentence and meaning you entered will be removed from this device.") },
        confirmButton = { QuietButton("Keep editing", { confirmDiscard = false }) },
        dismissButton = { PrimaryButton("Discard draft", { confirmDiscard = false; discard() }) },
    )
    }
}

@Composable
private fun PhraseField(
    state: TextFieldState, tag: String, original: Boolean, change: (LanguageTarget) -> Unit,
) {
    val kind = if (original) LanguageTarget.Learning else LanguageTarget.Meanings
    val language = languageName(tag, LocalResources.current.configuration.locales[0])
    val label = stringResource(if (original) R.string.lib_original else R.string.lib_mean)
    val accent = if (original) Ri.c.blue else Ri.c.violet
    val icon = if (original) Icons.AutoMirrored.Filled.MenuBook else Icons.Filled.Translate
    OutlinedTextField(
        state, Modifier.fillMaxWidth(), shape = Radius.md, lineLimits = TextFieldLineLimits.SingleLine,
        label = { Text("$label · $language") },
        textStyle = studyTextStyle(tag, MaterialTheme.typography.bodyLarge),
        leadingIcon = { Icon(icon, null, tint = accent.fg) },
        trailingIcon = {
            RiIconButton(stringResource(R.string.lib_choose) + " · " + label, Icons.Filled.ArrowDropDown, { change(kind) }, state = language)
        },
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = false, hintLocales = LocaleList(tag),
            imeAction = if (original) ImeAction.Next else ImeAction.Done,
        ),
    )
}
