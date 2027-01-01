package com.elgansayer.shimasanpo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.core.interop.StudyPack
import com.elgansayer.shimasanpo.ui.EmptyNote
import com.elgansayer.shimasanpo.ui.IslandPostcard
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiIconButton
import com.elgansayer.shimasanpo.ui.ScreenHeader
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import java.text.Normalizer
import java.util.Locale

internal enum class LanguageTarget(val label: Int) {
    Interface(R.string.lib_ui), Learning(R.string.lib_learn), Meanings(R.string.lib_mean),
    FindCourses(R.string.lib_learn), Create(R.string.lib_learn), First(R.string.lib_choose),
}

internal fun studyLanguageMatches(selected: String, available: String): Boolean {
    if (selected.isBlank() || available.isBlank()) return false
    if (selected.equals(available, true)) return true
    return when {
        '-' !in selected -> selected.equals(available.substringBefore('-'), true)
        '-' !in available -> available.equals(selected.substringBefore('-'), true)
        else -> false
    }
}

internal fun languageName(tag: String, locale: Locale): String =
    Locale.forLanguageTag(tag).getDisplayName(locale).ifBlank { tag }.replaceFirstChar { it.titlecase(locale) }

@Composable
internal fun InterfaceLanguage(ui: Locale, onClick: () -> Unit) {
    val title = stringResource(R.string.lib_ui)
    val name = languageName(ui.toLanguageTag(), ui)
    if (Ri.fontScale > 1.3f) {
        RiIconButton(title, Icons.Filled.Language, onClick, state = name)
    } else {
        TextButton(onClick, Modifier.heightIn(min = 48.dp).widthIn(max = 158.dp)) {
            Icon(Icons.Filled.Language, title, Modifier.size(20.dp))
            Spacer(Modifier.width(Space.sm))
            Text(name, style = MaterialTheme.typography.labelLarge)
        }
    }
}

// Searching "francais" should select French, never create a language tag named "francais".
private val accents = Regex("\\p{Mn}+")
private fun searchText(value: String) =
    Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(accents, "")

private class Language(val tag: String, val name: String, val native: String) {
    val names = searchText("$name\n$native")
}

/** The translated menus are a closed list. Personal study can use any BCP 47 tag. */
@Composable
internal fun LanguagePicker(
    target: LanguageTarget, ui: Locale, value: String, installed: List<String>,
    close: () -> Unit, onInterface: (() -> Unit)? = null, onImport: (() -> Unit)? = null, choose: (String) -> Unit,
) {
    val first = target == LanguageTarget.First
    val menu = target == LanguageTarget.Interface
    val translations = stringArrayResource(R.array.library_languages).toList()
    val languages = remember(menu, ui, value, translations, installed) {
        val tags = if (menu) translations else {
            val common = listOf(value) + installed + translations
            val other = Locale.getISOLanguages().map { Locale.forLanguageTag(it).toLanguageTag() }
            (common + other).filter { it.isNotBlank() }.distinctBy { it.lowercase(Locale.ROOT) }
        }
        tags.map { Language(it, languageName(it, ui), languageName(it, Locale.forLanguageTag(it))) }
    }
    var input by rememberSaveable { mutableStateOf("") }
    var pending by rememberSaveable { mutableStateOf("") }
    val query = input.trim()
    val matches = remember(languages, query, first, ui) {
        val search = searchText(query)
        languages.filter { it.tag.equals(query, true) || it.names.contains(search) }
            .let { results ->
                if (!first) results.sortedByDescending { it.tag.equals(query, true) }
                else {
                    val featured = translations.toSet() + installed
                    val collator = java.text.Collator.getInstance(ui)
                    results.sortedWith(compareByDescending<Language> { it.tag.equals(query, true) }
                        .thenByDescending { it.tag in featured }
                        .thenComparator { a, b -> collator.compare(a.name, b.name) })
                }
            }
    }
    val custom = remember(menu, matches, query) {
        val search = searchText(query)
        val exact = matches.any {
            it.tag.equals(query, true) || searchText(it.name) == search || searchText(it.native) == search
        }
        if (menu || query.isEmpty() || exact) null else runCatching { StudyPack.tag(query) }.getOrNull()
    }
    val scroll = rememberLazyListState()
    LaunchedEffect(query) { scroll.scrollToItem(0) }
    val focus = LocalFocusManager.current
    fun select(tag: String) {
        if (first) {
            pending = tag
            focus.clearFocus()
        } else choose(tag)
    }
    ScreenHeader(
        stringResource(if (first) R.string.app_name else target.label),
        onBack = close.takeUnless { first }, backLabel = stringResource(R.string.lib_close),
    ) {
        if (first && onInterface != null) InterfaceLanguage(ui, onInterface)
    }
    Column(Modifier.fillMaxWidth().fillMaxHeight()) {
        LazyColumn(Modifier.fillMaxWidth().weight(1f), state = scroll) {
            if (first) item("welcome") {
                IslandPostcard(progress = 0f, arrive = false) {
                    Column(Modifier.padding(Space.gutter), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                        Text(stringResource(R.string.lib_choose), style = MaterialTheme.typography.headlineSmall)
                        Text(stringResource(R.string.lib_language_intro), color = Ri.c.textSecondary)
                    }
                }
                Spacer(Modifier.height(Space.sm))
            }
            item("search") {
                OutlinedTextField(
                    input, { input = it }, Modifier.fillMaxWidth().padding(bottom = Space.sm),
                    singleLine = true, keyboardOptions = KeyboardOptions(autoCorrectEnabled = false), label = { Text(stringResource(R.string.lib_code)) },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    placeholder = { Text(if (menu) "Français" else "Español · es-MX") },
                    trailingIcon = if (input.isEmpty()) null else {
                        { RiIconButton(stringResource(R.string.lib_cancel), Icons.Filled.Clear, { input = "" }) }
                    },
                )
            }
            items(matches, key = { "lang/" + it.tag }) { item ->
                val name = if (menu) item.native else item.name
                val detail = if (menu) item.name else item.native
                LanguageRow(name, detail.takeUnless { it == name }, (if (first) pending else value).equals(item.tag, true)) { select(item.tag) }
            }
            if (matches.isEmpty() && custom == null) item("empty") {
                EmptyNote(stringResource(R.string.lib_no_language))
            }
            if (custom != null) item("custom") {
                LanguageRow(languageName(custom, ui), custom, pending == custom) { select(custom) }
            }
        }
        if (first) {
            HorizontalDivider(color = Ri.c.borderSubtle)
            if (pending.isNotBlank()) Text(
                languageName(pending, ui), Modifier.padding(top = Space.sm), color = Ri.c.textSecondary,
            )
            PrimaryButton(
                stringResource(R.string.lib_continue), { choose(pending) },
                Modifier.fillMaxWidth().padding(top = Space.sm), enabled = pending.isNotBlank(),
            )
            if (onImport != null) QuietButton(stringResource(R.string.lib_load), onImport, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun LanguageRow(name: String, detail: String?, active: Boolean, choose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { selected = active }
            .clickable(role = Role.Button, onClick = choose).padding(Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium, color = if (active) Ri.c.primary else Ri.c.textPrimary)
            if (detail != null) Text(detail, color = Ri.c.textSecondary, style = MaterialTheme.typography.bodyMedium)
        }
        if (active) Icon(Icons.Filled.Check, null, tint = Ri.c.primary)
    }
}
