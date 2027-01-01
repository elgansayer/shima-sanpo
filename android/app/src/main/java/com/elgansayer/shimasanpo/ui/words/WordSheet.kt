package com.elgansayer.shimasanpo.ui.words

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.material.icons.filled.Add
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import com.elgansayer.shimasanpo.ui.RiSheet
import com.elgansayer.shimasanpo.ui.RiDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.core.words.CutLine
import com.elgansayer.shimasanpo.core.words.GlossedWord
import com.elgansayer.shimasanpo.core.words.LessonExample
import com.elgansayer.shimasanpo.core.words.LessonExamples
import com.elgansayer.shimasanpo.core.words.WordCut
import com.elgansayer.shimasanpo.core.words.WordSplitter
import com.elgansayer.shimasanpo.core.words.LineWord
import com.elgansayer.shimasanpo.core.words.LineWords
import com.elgansayer.shimasanpo.core.words.Piece
import com.elgansayer.shimasanpo.core.words.VocabWord
import com.elgansayer.shimasanpo.core.words.WordIslands
import com.elgansayer.shimasanpo.core.words.WordToSave
import com.elgansayer.shimasanpo.core.words.WordConnections
import com.elgansayer.shimasanpo.core.words.connections
import com.elgansayer.shimasanpo.core.words.matchesInflection
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.Kicker
import com.elgansayer.shimasanpo.ui.LevelTag
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.RiIconButton
import com.elgansayer.shimasanpo.ui.SaveMark
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.Toggle
import com.elgansayer.shimasanpo.ui.islandOf
import com.elgansayer.shimasanpo.ui.line as sourceLine
import com.elgansayer.shimasanpo.ui.lesson.EqualButtons
import com.elgansayer.shimasanpo.ui.screens.kanaOnly
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.filled.Translate
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.buildAnnotatedString
import com.elgansayer.shimasanpo.core.display.WordGap
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import com.elgansayer.shimasanpo.core.ai.AiFailure

/** The window of a tapped word, over whichever screen it was tapped on. */
@Composable
fun WordSheetHost(model: AppModel, openExample: (String, String) -> Unit, openTranslator: () -> Unit) {
    val lookup by model.lookup.collectAsStateWithLifecycle()
    val open = lookup ?: return
    val close = { model.preview.stop(); model.lookup.value = null }
    RiSheet(close, Ri.c.surface1) {
        key(open) {
            WordSheet(model, open, close, { line -> close(); openExample(line.islandId, line.id) }) {
                close()
                openTranslator()
            }
        }
    }
}

/** A line's words with their entries; [complete] once everything on this phone has been looked up. */
private class Found(val line: CutLine?, val complete: Boolean)

/** Course lines come with their words. The learner's own lines are cut here, which takes a moment the first time. */
@Composable
private fun rememberFound(model: AppModel, line: LineShown, data: WordsData?): Found {
    val ready by model.ready.collectAsStateWithLifecycle()
    val content = ready?.content
    val cuts = remember(line) { WordCut.read(line.cuts) }
    val found by produceState(Found(cuts.takeIf { it.isNotEmpty() }?.let { CutLine(it, emptyMap()) }, false), line, data, content) {
        if (data == null) return@produceState
        val cut = if (cuts.isNotEmpty()) withContext(Dispatchers.IO) { CutLine(cuts, content?.glosses(cuts.mapNotNull { it.gloss }).orEmpty()) }
        else withContext(Dispatchers.Default) {
            val splitter = WordSplitter(model.graph.translator.glosses(), data.writing)
            splitter.cut(line.written, line.kana).takeIf { it.isNotEmpty() }?.let { CutLine(it, splitter.glosses) }
        }
        value = Found(cut, true)
    }
    return found
}

@Composable
private fun WordSheet(
    model: AppModel, open: WordLookup, close: () -> Unit, openExample: (Sentence) -> Unit, openTranslator: () -> Unit,
) {
    val s by model.learner.collectAsStateWithLifecycle()
    val ready by model.ready.collectAsStateWithLifecycle()
    val content = ready?.content
    val data = rememberWordsData(model)
    val personalExamples = rememberPersonalExamples(model, data, s)
    val details = rememberDictionaryDetails()
    val line = open.line
    val tokens by produceState(line.tokens, line, content) {
        if (value.isEmpty() && line.id != null) value = withContext(Dispatchers.IO) { content?.fullSentence(line.id)?.tokens ?: emptyList() }
    }
    val found = rememberFound(model, line, data)
    val words = remember(line, tokens, data, found) {
        found.line?.let { LineWords.single(line.written, line.kana, tokens, data?.writing, it) } ?: LineWords.glossed(line.written, line.kana, tokens, data?.writing)
    }
    var place by remember { mutableIntStateOf(open.at) }
    val at = words.indexOfLast { it.start <= place }.coerceAtLeast(0)
    val selected = words.getOrNull(at) ?: return
    val word = selected.copy(form = selected.form?.takeIf { it.matchesInflection(selected.written, selected.kana) })
    val inside = remember(word, data) { if (word.meaning.isEmpty()) data?.vocab?.inside(word.written, word.kana).orEmpty() else emptyList() }
    var translated by remember(word.start) { mutableStateOf("") }
    val meaning = word.meaning
        .ifEmpty { inside.firstOrNull { it.jp == word.written || LineWords.bare(it.k) == word.kana }?.meaning.orEmpty() }
        .ifEmpty { translated }
    val example = listOf(line.kana, line.english).filter { it.isNotEmpty() }.joinToString(" ")
    // An inflected word is saved as a dictionary has it.
    val saving = word.form?.let { WordToSave(it.base, it.kana, it.meaning, level = line.level, example = example) }
        ?: WordToSave(word.written, word.kana, meaning, word.romaji, word.pos.ifEmpty { "word" }, line.level, example)

    // One height for every word, with the way to the next one in one place above it.
    Column(Modifier.fillMaxWidth().fillMaxHeight(0.9f)) {
        Row(Modifier.padding(start = Space.gutter, end = Space.xs), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(
                if (words.size > 1) "Word ${at + 1} of ${words.size}" else "Word", Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge, color = Ri.c.textPrimary,
            )
            if (words.size > 1) {
                RiIconButton("Previous word", Icons.AutoMirrored.Filled.ArrowBack, { place = words[at - 1].start }, enabled = at > 0, outlined = true)
                RiIconButton("Next word", Icons.AutoMirrored.Filled.ArrowForward, { place = words[at + 1].start }, enabled = at < words.lastIndex, outlined = true)
            }
            RiIconButton("Close", Icons.Filled.Close, close)
        }
        key(word.start) {
            val dictionary = remember(details, saving.written, saving.kana) { details?.lookup(saving.written, saving.kana).orEmpty() }
            val opposites = remember(dictionary) { dictionary.flatMap { it.opposites }.map { it.word } }
            val oppositeKeys = remember(opposites) { opposites.mapTo(hashSetOf()) { wordKey(it.written, it.reading) } }
            val wordList = remember(inside, oppositeKeys) { inside.filter { wordKey(it.jp, it.k) !in oppositeKeys } }
            val connections by produceState<WordConnections?>(null, saving.written, saving.kana, inside, data, opposites) {
                value = null
                value = withContext(Dispatchers.Default) {
                    val alreadyShown = inside + opposites.map { VocabWord("", it.written, it.reading, "") }
                    data?.vocab?.connections(saving.written, saving.kana, alreadyShown)
                }
            }
            val examples by produceState(emptyList<LessonExample>(), saving.written, saving.kana, data, personalExamples) {
                value = withContext(Dispatchers.IO) {
                    val builtIn = data?.lessonExamples?.matching(saving.written, saving.kana).orEmpty()
                    val personal = personalExamples?.matching(saving.written, saving.kana).orEmpty()
                    LessonExamples.select((builtIn.asSequence() + personal).filter {
                        wordKey(it.line.ttsText, it.line.kana) != wordKey(line.written, line.kana)
                    }, original = line.id)
                }
            }
            val source = remember(content, line.id, s.customSentences) { content?.sourceLine(s, line.id) }
            val sourceIds = buildList {
                if (source != null) add("Lesson ${source.id}, reading offset ${word.start}")
                dictionary.forEach { add("JMdict ${it.id}") }
            }
            WordBody(
                model, s, line, word, words.size, meaning, wordList, connections, found.complete, saving,
                source, data, examples, openExample, openTranslator, translated = { translated = it },
            ) {
                DictionaryDetailCards(model, s, dictionary)
                KanjiDetailCard(model, details, saving.written)
                FlagDictionaryEntry(model, saving.written, saving.kana, sourceIds)
            }
        }
    }
}

@Composable
private fun WordBody(
    model: AppModel, s: UserState, line: LineShown, word: GlossedWord, count: Int, meaning: String, inside: List<VocabWord>,
    connections: WordConnections?, complete: Boolean,
    saving: WordToSave, source: Sentence?, data: WordsData?, examples: List<LessonExample>,
    openExample: (Sentence) -> Unit, openTranslator: () -> Unit, translated: (String) -> Unit,
    dictionaryDetails: @Composable () -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = Space.gutter, end = Space.gutter, bottom = Space.xl),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        // Moving to another word reads the new one aloud, with its meaning, as one item.
        Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) { WordFace(s, word, meaning, if (inside.isNotEmpty()) "See the word list below for its meaning." else if (complete) "This phone has no meaning for this word on its own." else "Looking it up…") }
        if (word.romaji.isNotEmpty() && Ri.display.wordRomaji) Romaji(word.romaji)
        if (meaning.isEmpty() && complete) TranslateWord(model, word.written, line.written, openTranslator, translated)
        SaveWord(model, s, saving, meaning.isNotEmpty()) { picking = true }
        EqualButtons {
            SecondaryButton("Hear the word", { model.say("sheet:word", word.kana.ifBlank { word.written }, Lang.JA) }, icon = Icons.AutoMirrored.Filled.VolumeUp)
            if (meaning.isNotEmpty()) SecondaryButton("Hear the English", { model.say("sheet:en", meaning, Lang.EN) }, icon = Icons.AutoMirrored.Filled.VolumeUp)
        }
        PitchAccentDetails(word.written, word.kana)
        if (meaning.isNotBlank()) ShareWord(model, word.written, word.kana, meaning)
        val list = @Composable {
            if (inside.isNotEmpty()) RiCard {
                Heading("From the word list", style = MaterialTheme.typography.titleSmall)
                inside.forEachIndexed { i, w ->
                    if (i > 0) HorizontalDivider(color = Ri.c.borderSubtle)
                    ListWord(model, s, w)
                }
            }
        }
        // Without a meaning of its own, the word list is the answer, so it comes first.
        if (meaning.isEmpty()) list()
        word.phrase?.let { p ->
            if (p.kana != LineWords.bare(line.kana)) RiCard {
                Heading("In this phrase", style = MaterialTheme.typography.titleSmall)
                Column(Modifier.semantics(mergeDescendants = true) {}) {
                    Jp(if (s.kanaOnly()) p.kana else p.written, style = Ri.jp.body)
                    Text(p.meaning, style = Ri.english, color = Ri.c.textSecondary)
                }
            }
        }
        if (count > 1 || line.english != meaning) RiCard {
            Heading("In this line", style = MaterialTheme.typography.titleSmall)
            LineText(model, s, line, highlight = word.start, romaji = false)
            if (line.english.isNotEmpty()) EnglishText(line.english, line.id ?: line.written)
            if (source != null) {
                Actions {
                    AudioButton("Hear this line", { model.preview.line(source, Lang.JA) })
                    data?.content?.islandOf(s, source.islandId)?.let { island ->
                        QuietButton("Open line in ${island.name}", { openExample(source) })
                    }
                }
            }
        }
        LessonExampleCard(model, s, data, examples, openExample)
        if (meaning.isNotEmpty()) list()
        dictionaryDetails()
        if (meaning.isNotBlank()) connections?.let {
            val readingTitle = if (saving.kana == word.kana) "Same reading" else "Same reading as the dictionary form"
            ConnectedWords(model, s, readingTitle, it.sameReading)
            ConnectedWords(model, s, "Shared kanji", it.sharedKanji)
        }
    }
    if (picking) IslandPicker(model, s, saving) { picking = false }
}

@Composable
private fun ShareWord(model: AppModel, written: String, kana: String, meaning: String) {
    val context = LocalContext.current
    QuietButton("Share word", {
        val word = LineWords.bare(written)
        val reading = LineWords.bare(kana)
        val title = if (reading.isNotEmpty() && word != reading) "$word ($reading)" else word
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "$title\n$meaning")
        }
        try {
            context.startActivity(Intent.createChooser(share, null))
        } catch (_: ActivityNotFoundException) {
            model.toast("No app can share this word.")
        }
    }, icon = Icons.Filled.Share)
}

@Composable
private fun ConnectedWords(model: AppModel, s: UserState, title: String, words: List<VocabWord>) {
    if (words.isEmpty()) return
    RiCard {
        Heading(title, style = MaterialTheme.typography.titleSmall)
        words.forEachIndexed { i, word ->
            if (i > 0) HorizontalDivider(color = Ri.c.borderSubtle)
            ListWord(model, s, word)
        }
    }
}

/** The word large, as the learner reads Japanese, then its other forms and its meaning, or why there is none ([without]). */
@Composable
private fun WordFace(s: UserState, word: GlossedWord, meaning: String, without: String) {
    val kana = s.kanaOnly()
    val pieces = if (kana) listOf(Piece(word.kana)) else word.pieces.map { p -> p.copy(text = p.text.trimEnd('。', '、', '？', '！', '?', '!', '…')) }.filter { it.text.isNotEmpty() }
    WordsText(listOf(LineWord(0, word.kana.length, word.kana, pieces)), if (kana) word.kana else word.written, WordGap.NONE, Ri.jp.hero, ruby = true)
    if (kana && word.written != word.kana) Text(
        buildAnnotatedString { append("Written "); append(japanese(word.written)) }, style = Ri.jp.inline, color = Ri.c.textSecondary,
    )
    Text(
        meaning.ifEmpty { without },
        style = if (meaning.isEmpty()) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.headlineSmall.copy(fontSize = Ri.english.fontSize * 1.25f, lineHeight = Ri.english.lineHeight * 1.25f),
        color = if (meaning.isEmpty()) Ri.c.textSecondary else Ri.c.textPrimary,
    )
    word.form?.let { f ->
        Text(tagged("Dictionary form: " + if (s.kanaOnly() || f.base == f.kana) f.kana else "${f.base} (${f.kana})"), style = MaterialTheme.typography.bodyLarge, color = Ri.c.textSecondary)
    }
}

/** Asks the translator the learner chose for one word, in the sense it has in [sentence]. */
@Composable
private fun TranslateWord(model: AppModel, word: String, sentence: String, openTranslator: () -> Unit, done: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember(word) { mutableStateOf(false) }
    var problem by remember(word) { mutableStateOf<AiFailure?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        SecondaryButton(if (busy) "Translating…" else "Translate this word", {
            busy = true
            problem = null
            scope.launch {
                try { done(model.graph.translator.word(word, sentence).english) } catch (e: CancellationException) { throw e } catch (e: AiFailure) { problem = e } catch (_: Exception) {
                    problem = AiFailure("The translation did not work. Check your connection and the translator settings.", AiFailure.Kind.PROVIDER)
                } finally { busy = false }
            }
        }, Modifier.fillMaxWidth(), icon = Icons.Filled.Translate, enabled = !busy)
        problem?.let {
            Text(it.message.orEmpty(), Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, style = MaterialTheme.typography.bodyLarge, color = Ri.c.danger)
            if (it.kind == AiFailure.Kind.NOT_ALLOWED) QuietButton("Choose a translator", openTranslator)
        }
    }
}

/** Saves the word to the Words island, or takes it off again, and offers the learner's other islands. */
@Composable
private fun SaveWord(model: AppModel, s: UserState, word: WordToSave, known: Boolean, pick: () -> Unit) {
    if (!known) return
    val saved = WordIslands.find(s, word) != null
    val home = WordIslands.homeName(s)
    var problem by remember(word) { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        if (saved) SecondaryButton("Saved to $home", { problem = model.toggleWord(word) }, Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, icon = Icons.Filled.Bookmark, selected = true)
        else PrimaryButton("Save to $home", { problem = model.toggleWord(word) }, Modifier.fillMaxWidth(), icon = Icons.Filled.BookmarkBorder)
        problem?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, style = MaterialTheme.typography.bodyLarge, color = Ri.c.danger) }
        QuietButton("Choose islands", pick)
    }
}

/** A dictionary word with its own save and listen buttons. */
@Composable
private fun ListWord(model: AppModel, s: UserState, w: VocabWord) {
    Row(Modifier.fillMaxWidth().padding(vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            if (s.kanaOnly()) WordTitle(w.k, w.jp) else WordTitle(w.jp, w.k)
            Text(w.meaning, style = Ri.english, color = Ri.c.textSecondary)
            LevelTag(w.level)
        }
        RiIconButton("Hear ${w.k}", Icons.AutoMirrored.Filled.VolumeUp, { model.say("sheet:${w.id}", w.k, Lang.JA) })
        SaveWordIcon(model, s, w.toSave())
    }
}

internal fun VocabWord.toSave() = WordToSave(jp, k, meaning, level = level)

/** A bookmark that saves [word] to the Words island. */
@Composable
internal fun SaveWordIcon(model: AppModel, s: UserState, word: WordToSave) {
    val saved = WordIslands.find(s, word) != null
    val home = WordIslands.homeName(s)
    val name = if (word.written == word.kana) LineWords.bare(word.kana) else "${word.written} (${LineWords.bare(word.kana)})"
    RiIconButton(
        if (saved) "Remove $name from $home" else "Save $name to $home",
        { model.toggleWord(word)?.let(model::toast) }, tint = Ri.c.primary, state = if (saved) "Saved" else "Not saved",
    ) {
        key(word) { SaveMark(saved, if (saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder) }
    }
}

/** Every personal island with a switch for this word, and a way to start another. */
@Composable
private fun IslandPicker(model: AppModel, s: UserState, word: WordToSave, close: () -> Unit) {
    var problem by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    val add = { problem = model.saveWordToNew(word, name); if (problem == null) { adding = false; name = "" } }
    val islands = listOf(WordIslands.ID to WordIslands.homeName(s)) + s.islands.filter { it.id != WordIslands.ID }.map { it.id to it.name }
    RiDialog(
        onDismiss = close,
        title = "Islands for this word",
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for ((id, name) in islands) Toggle(name, WordIslands.find(s, word, id) != null) { problem = model.toggleWord(word, id) }
                if (adding) {
                    OutlinedTextField(
                        name, { name = it.take(120); problem = null }, Modifier.fillMaxWidth().padding(vertical = Space.sm), label = { Text("Island name") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { add() }),
                    )
                    SecondaryButton("Make and save", add, Modifier.fillMaxWidth(), enabled = name.isNotBlank())
                } else QuietButton("New island", { adding = true }, icon = Icons.Filled.Add)
                problem?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, style = MaterialTheme.typography.bodyLarge, color = Ri.c.danger) }
            }
        },
        confirmButton = { PrimaryButton("Done", close) },
    )
}

@Composable
internal fun WordSheet(close: () -> Unit, body: @Composable () -> Unit) {
    RiSheet(close, Ri.c.surface1) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Space.gutter),
            verticalArrangement = Arrangement.spacedBy(Space.xs),
        ) {
            body()
        }
    }
}
