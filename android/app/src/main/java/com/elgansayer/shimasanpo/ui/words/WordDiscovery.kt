package com.elgansayer.shimasanpo.ui.words

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.elgansayer.shimasanpo.BuildConfig
import com.elgansayer.shimasanpo.core.ai.AiReport
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.core.words.CutLine
import com.elgansayer.shimasanpo.core.words.DictionaryDetail
import com.elgansayer.shimasanpo.core.words.JapaneseText
import com.elgansayer.shimasanpo.core.words.LessonExample
import com.elgansayer.shimasanpo.core.words.LessonExamples
import com.elgansayer.shimasanpo.core.words.WordDetails
import com.elgansayer.shimasanpo.core.words.WordCut
import com.elgansayer.shimasanpo.core.words.WordSplitter
import com.elgansayer.shimasanpo.core.words.WordToSave
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.RiDialog
import com.elgansayer.shimasanpo.ui.RiIconButton
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.WebPages
import com.elgansayer.shimasanpo.ui.islandOf
import com.elgansayer.shimasanpo.ui.screens.kanaOnly
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object DictionaryDetails {
    @Volatile var loaded: WordDetails? = null
        private set

    @Synchronized fun load(context: Context): WordDetails = loaded ?: context.assets.open("dictionary/ja-jmdict-common.jsonl.data").use { words ->
        context.assets.open("dictionary/ja-kanjidic2-common.jsonl.data").use { characters ->
            WordDetails(words, characters).also { loaded = it }
        }
    }
}

@Composable
internal fun rememberDictionaryDetails(): WordDetails? {
    val context = LocalContext.current.applicationContext
    val details by produceState(DictionaryDetails.loaded, context) {
        if (value == null) value = withContext(Dispatchers.IO) {
            runCatching { DictionaryDetails.load(context) }
                .onFailure { Log.w("WordDiscovery", "Could not read the bundled dictionary details", it) }
                .getOrNull()
        }
    }
    return details
}

@Composable
internal fun rememberPersonalExamples(model: AppModel, data: WordsData?, state: UserState): LessonExamples? {
    val sentences = remember(state.customSentences) { state.sentences.filterNot { it.isWord } }
    val examples by produceState<LessonExamples?>(null, data, sentences) {
        value = null
        if (data == null || sentences.isEmpty()) return@produceState
        value = withContext(Dispatchers.Default) {
            val splitter = WordSplitter(model.graph.translator.glosses(), data.writing)
            val cuts = sentences.map { it to splitter.cut(it.ttsText, it.kana) }
            val glosses = splitter.glosses
            LessonExamples(cuts.asSequence().map { (line, words) -> line.copy(cuts = WordCut.write(words)) to CutLine(words, glosses) })
        }
    }
    return examples
}

@Composable
internal fun LessonExampleCard(
    model: AppModel, state: UserState, data: WordsData?, examples: List<LessonExample>,
    open: (Sentence) -> Unit,
) {
    if (examples.isEmpty()) return
    RiCard {
        Heading("Lesson examples", style = MaterialTheme.typography.titleSmall)
        examples.forEachIndexed { index, example ->
            val line = example.line
            val island = data?.content?.islandOf(state, line.islandId)
            if (index > 0) HorizontalDivider(color = Ri.c.borderSubtle)
            Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                if (example.inflected) Text("Inflected form", style = MaterialTheme.typography.labelMedium, color = Ri.c.textSecondary)
                LineText(model, state, line.asShown(), tappable = false, romaji = false, highlight = example.at)
                if (line.english.isNotBlank()) EnglishText(line.english, line.id, lineNumber = index + 1)
                Actions {
                    AudioButton("Hear example", { model.preview.line(line, Lang.JA) }, spoken = "Hear example ${index + 1}")
                    if (island != null) QuietButton("Open line in ${island.name}", { open(line) }, spoken = "Open example ${index + 1} in ${island.name}")
                }
            }
        }
    }
}

@Composable
internal fun DictionaryDetailCards(model: AppModel, state: UserState, details: List<DictionaryDetail>) {
    val counters = details.flatMap { it.counters }.distinct()
    if (counters.isNotEmpty()) RiCard {
        Heading("Counters", style = MaterialTheme.typography.titleSmall)
        counters.forEach { gloss -> Text(gloss, style = Ri.english, color = Ri.c.textSecondary) }
        DictionaryCredit("JMdict", "EDRDG", "https://www.edrdg.org/jmdict/j_jmdict.html", spoken = "JMdict counters attribution")
    }
    val opposites = details.flatMap { it.opposites }.groupBy { wordKey(it.word.written, it.word.reading) }.values
    if (opposites.isNotEmpty()) RiCard {
        Heading("Opposites", style = MaterialTheme.typography.titleSmall)
        opposites.forEachIndexed { index, options ->
            if (index > 0) HorizontalDivider(color = Ri.c.borderSubtle)
            val word = options.first().word
            val meaning = options.flatMap { it.word.glosses }.distinct().joinToString(", ")
            val sense = options.map { it.sense }.distinct().joinToString(", ")
            Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        if (state.kanaOnly()) WordTitle(word.reading, word.written) else WordTitle(word.written, word.reading)
                        Text(meaning, style = Ri.english, color = Ri.c.textSecondary)
                        Text("Opposite in the sense of “$sense”", style = MaterialTheme.typography.bodyMedium, color = Ri.c.textSecondary)
                    }
                    RiIconButton("Hear ${word.reading}", Icons.AutoMirrored.Filled.VolumeUp, { model.say("jmdict:${word.id}", word.reading, Lang.JA) })
                    SaveWordIcon(model, state, WordToSave(word.written, word.reading, meaning))
                }
                FlagDictionaryEntry(model, word.written, word.reading, options.flatMap {
                    listOf("JMdict ${it.word.id}", "JMdict source ${it.sourceId}")
                }.distinct())
            }
        }
        DictionaryCredit("JMdict", "EDRDG", "https://www.edrdg.org/jmdict/j_jmdict.html", spoken = "JMdict opposites attribution")
    }
}

@Composable
internal fun KanjiDetailCard(model: AppModel, details: WordDetails?, written: String) {
    val kanji = JapaneseText.codePoints(written).distinct().mapNotNull { char ->
        details?.kanji?.get(char)?.let { char to it }
    }
    if (kanji.isEmpty()) return
    RiCard {
        Heading("Kanji", style = MaterialTheme.typography.titleSmall)
        kanji.forEachIndexed { index, (char, detail) ->
            if (index > 0) HorizontalDivider(color = Ri.c.borderSubtle)
            Jp(char, style = Ri.jp.body)
            if (detail.meanings.isNotEmpty()) Text(detail.meanings.joinToString(", "), style = Ri.english, color = Ri.c.textSecondary)
            if (detail.on.isNotEmpty()) Text(tagged("On readings · ${detail.on.joinToString("、")}"), color = Ri.c.textSecondary)
            if (detail.kun.isNotEmpty()) Text(tagged("Kun readings · ${detail.kun.joinToString("、")}"), color = Ri.c.textSecondary)
            FlagDictionaryEntry(model, char, "", listOf("KANJIDIC2 U+${char.codePointAt(0).toString(16).uppercase()}"))
        }
        DictionaryCredit("KANJIDIC2", "EDRDG and Jim Breen", "https://www.edrdg.org/wiki/KANJIDIC_Project.html", spoken = "KANJIDIC2 attribution")
    }
}

@Composable
private fun DictionaryCredit(source: String, credit: String, url: String, spoken: String) {
    val context = LocalContext.current
    QuietButton("$source · $credit · CC BY-SA 4.0", { WebPages.open(context, url) }, spoken = spoken)
}

@Composable
internal fun FlagDictionaryEntry(model: AppModel, written: String, reading: String, sourceIds: List<String>) {
    if (sourceIds.isEmpty()) return
    val context = LocalContext.current
    var open by remember(written, reading) { mutableStateOf(false) }
    val name = if (reading.isBlank() || reading == written) written else "$written ($reading)"
    QuietButton("Flag incorrect entry", { open = true }, icon = Icons.Outlined.Flag, spoken = "Flag incorrect entry for $name")
    if (!open) return
    val source = sourceIds.joinToString("\n")
    val report = "$name\n\nSource IDs\n$source\n\nApp version ${BuildConfig.VERSION_NAME}\n\nWhat needs correcting?"
    RiDialog(
        onDismiss = { open = false },
        title = "Flag incorrect entry",
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text(tagged(name))
                Text(source)
                Text("Review and send your report on GitHub. Submitted reports are public.")
            }
        },
        confirmButton = {
            SecondaryButton("Open report", {
                val url = Uri.parse(AiReport.ISSUES).buildUpon()
                    .appendQueryParameter("title", "Word discovery correction")
                    .appendQueryParameter("body", report).build().toString()
                if (!WebPages.open(context, url)) {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Word discovery correction", report))
                    model.toast("Report copied. No browser was found.")
                }
                open = false
            })
        },
        dismissButton = { QuietButton("Cancel", { open = false }) },
    )
}

internal fun wordKey(written: String, reading: String) = JapaneseText.fold(written) to JapaneseText.fold(reading)
