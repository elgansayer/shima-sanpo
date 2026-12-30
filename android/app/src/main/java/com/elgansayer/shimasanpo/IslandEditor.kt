package com.elgansayer.shimasanpo

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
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
import com.elgansayer.shimasanpo.ui.*
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import kotlinx.coroutines.launch

internal class Phrase(source: String = "", translation: String = "") {
    var source by mutableStateOf(source)
    var translation by mutableStateOf(translation)
    fun line() = if (translation.isEmpty()) source else "$source|$translation"
}

/** Preserve a pasted list across rotation and language selection without putting it in a saved-state Bundle. */
internal class IslandDraft : ViewModel() {
    var title by mutableStateOf("")
    val phrases = mutableStateListOf(Phrase())
    var list by mutableStateOf<String?>(null)

    fun text() = list ?: phrases.joinToString("\n") { it.line() }

    // A list pasted into a field must be visible as a list before Save parses its delimiters.
    fun update(phrase: Phrase, original: Boolean, value: String) {
        if (original) phrase.source = value else phrase.translation = value
        if (original && '|' in value || '\n' in value || '\r' in value) list = text()
    }

    val lineCount: Int
        get() = list?.lineSequence()?.count { it.isNotBlank() } ?: phrases.count { it.source.isNotBlank() }

    fun toggleList() {
        val raw = list
        if (raw == null) {
            list = text()
        } else {
            if (lineCount > StudyPack.MAX_LINES) return
            val pairs = raw.lineSequence().filter { it.isNotBlank() }
                .map { Phrase(it.substringBefore('|'), it.substringAfter('|', "")) }.toList()
            phrases.clear()
            phrases.addAll(pairs.ifEmpty { listOf(Phrase()) })
            list = null
        }
    }

    fun clear() {
        title = ""
        phrases.clear()
        phrases.add(Phrase())
        list = null
    }

    fun canSave(): Boolean {
        if (title.isBlank() || lineCount !in 1..StudyPack.MAX_LINES) return false
        val raw = list
        if (raw != null) return raw.lineSequence().all { it.isBlank() || it.substringBefore('|').isNotBlank() }
        return phrases.none { it.source.isBlank() && it.translation.isNotBlank() }
    }
}

@Composable
internal fun IslandEditor(
    draft: IslandDraft, learn: String, meaning: String, busy: Boolean, change: (LanguageTarget) -> Unit,
    close: () -> Unit, save: (String, String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val scroll = rememberLazyListState()
    val input = KeyboardOptions(autoCorrectEnabled = false)
    val next = input.copy(imeAction = ImeAction.Next)
    val raw = draft.list
    val focus = LocalFocusManager.current
    val tooMany = raw != null && draft.lineCount > StudyPack.MAX_LINES
    Column(Modifier.fillMaxWidth()) {
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f, fill = false), state = scroll,
            verticalArrangement = Arrangement.spacedBy(Space.md), contentPadding = PaddingValues(bottom = Space.sm),
        ) {
            item("title") {
                OutlinedTextField(
                    draft.title, { draft.title = it }, Modifier.fillMaxWidth(),
                    singleLine = true, label = { Text(stringResource(R.string.lib_title)) }, keyboardOptions = next, shape = Radius.md,
                )
            }
            if (raw != null) {
                item("languages") {
                    RiCard(padding = 0.dp) {
                        LanguagePair(learn, meaning, LocalResources.current.configuration.locales[0], change)
                    }
                }
                item("list") {
                    OutlinedTextField(
                        raw, { draft.list = it }, Modifier.fillMaxWidth(), minLines = 4, maxLines = 12,
                        label = { Text(stringResource(R.string.lib_lines)) }, keyboardOptions = input, shape = Radius.md,
                        isError = tooMany,
                        supportingText = if (tooMany) {
                            { Text("${draft.lineCount} / ${StudyPack.MAX_LINES}") }
                        } else null,
                    )
                }
            } else {
                itemsIndexed(draft.phrases) { i, phrase ->
                    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        if (draft.phrases.size > 1) Row(verticalAlignment = Alignment.CenterVertically) {
                            val label = stringResource(R.string.lib_line) + " " + (i + 1)
                            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = Ri.c.primary)
                            RiIconButton(stringResource(R.string.lib_remove_line) + " · " + (i + 1), Icons.Filled.Close, {
                                draft.phrases.remove(phrase)
                            })
                        }
                        PhraseField(phrase.source, learn, original = true, change) { draft.update(phrase, true, it) }
                        PhraseField(phrase.translation, meaning, original = false, change) { draft.update(phrase, false, it) }
                    }
                }
            }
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
                }
            }
        }
        // The keyboard can cover most of a short phone. Save stays within thumb reach.
        Row(
            Modifier.fillMaxWidth().padding(vertical = Space.sm),
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuietButton(stringResource(R.string.lib_cancel), close, Modifier.weight(1f))
            PrimaryButton(stringResource(R.string.lib_save), { save(draft.title, draft.text()) }, Modifier.weight(1.65f),
                enabled = !busy && draft.canSave())
        }
    }
}

@Composable
private fun PhraseField(
    text: String, tag: String, original: Boolean, change: (LanguageTarget) -> Unit, update: (String) -> Unit,
) {
    val kind = if (original) LanguageTarget.Learning else LanguageTarget.Meanings
    val language = languageName(tag, LocalResources.current.configuration.locales[0])
    val label = stringResource(if (original) R.string.lib_original else R.string.lib_mean)
    val accent = if (original) Ri.c.blue else Ri.c.violet
    val icon = if (original) Icons.AutoMirrored.Filled.MenuBook else Icons.Filled.Translate
    OutlinedTextField(
        text, update, Modifier.fillMaxWidth(), shape = Radius.md, singleLine = true,
        label = { Text("$label · $language") },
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
