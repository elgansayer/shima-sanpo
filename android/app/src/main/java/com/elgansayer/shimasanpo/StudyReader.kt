package com.elgansayer.shimasanpo

import android.content.Context
import com.elgansayer.shimasanpo.core.progress.ProgressState
import com.elgansayer.shimasanpo.core.time.Days
import android.content.Intent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elgansayer.shimasanpo.core.interop.*
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.core.display.KanaReading
import com.elgansayer.shimasanpo.ui.words.LineText
import com.elgansayer.shimasanpo.ui.words.WordSheet
import kotlinx.coroutines.*

@Composable
internal fun Reader(island: StudyIsland, meaning: String, strings: Context, activities: Set<String>) {
    val context = LocalContext.current
    fun label(id: Int) = strings.getString(id)
    val prefs = remember { context.getSharedPreferences("study", Context.MODE_PRIVATE) }
    val translation = "@" + meaning.lowercase()
    val speaking by StudySpeech.state.collectAsState()
    var index by remember { mutableIntStateOf(prefs.getInt(island.key, 0).coerceIn(island.items.indices)) }
    val library = remember { Library(context) }
    val schedule = remember(island, meaning) { StudyReviews(island, meaning) }
    var progress by remember(schedule) { mutableStateOf<ProgressState?>(null) }
    LaunchedEffect(schedule) {
        progress = withContext(Dispatchers.IO) { schedule.load(library.reviews()) }
    }
    fun today() = Days.of(System.currentTimeMillis())
    var review by remember { mutableStateOf(false) }
    var answer by remember(index, review) { mutableStateOf(false) }
    val display = Ri.display
    val language = island.items.first().forms.getValue("text").language
    val primaryKey = "main/$language"
    var mainSize by remember { mutableIntStateOf(prefs.getInt("mainSize", display.japaneseSp.takeIf { it > 0 } ?: 30)) }
    var aidSize by remember { mutableIntStateOf(prefs.getInt("aidSize", 21)) }
    var options by remember { mutableStateOf(false) }
    var inspect by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var primary by remember { mutableStateOf(prefs.getString(primaryKey, prefs.getString("main", "text"))!!) }
    var speed by remember { mutableFloatStateOf(StudySpeech.speed) }
    val flags = remember { mutableStateMapOf<String, Boolean>() }
    fun enabled(key: String) = flags[key] ?: prefs.getBoolean(key, when (key) {
        "ruby" -> display.kanaReading == KanaReading.ABOVE
        "spacing", "markers" -> false
        "linereading" -> display.kanaReading != KanaReading.OFF
        "wordlatin" -> display.wordRomaji
        "linemeaning" -> display.englishShown
        else -> true
    })
    val line = island.items[index]
    val main = primary.takeIf { it in line.forms } ?: "text"
    LaunchedEffect(speaking.cue) { speaking.cue?.let { if (it.line in island.items.indices) index = it.line } }
    LaunchedEffect(index) { prefs.edit().putInt(island.key, index).apply() }
    fun walk(start: Int) {
        StudySpeech.pending = (start..island.items.lastIndex).flatMap { i ->
            listOf("text", translation).mapNotNull { key -> island.items[i].forms[key]?.let { Cue(i, key, it) } }
        }
        context.startForegroundService(Intent(context, StudySpeech::class.java))
    }
    fun move(delta: Int) {
        val playing = speaking.cue != null && !speaking.paused
        StudySpeech.current?.finish()
        index = (index + delta + island.items.size) % island.items.size
        answer = false
        if (playing) walk(index)
    }
    fun grade(correct: Boolean) {
        val next = schedule.grade(progress ?: return, index, correct, today())
        library.grade(schedule.key(index), next.record(schedule.ids[index]))
        progress = next
        move(schedule.next(next, today(), index) - index)
    }
    @Composable fun toggle(key: String, title: String) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Checkbox(enabled(key), {
                flags[key] = it
                prefs.edit().putBoolean(key, it).apply()
            })
            Text(title)
        }
    }
    @Composable fun forms(area: String, token: Map<String, IntRange>? = null, reveal: Boolean = false) {
        val first = if (token == null || main in token) main else token.keys.firstOrNull { !it.startsWith("@") } ?: "text"
        val ruby = area == "line" && first == "text" && enabled("ruby") && enabled("linereading") && line.canShowRuby()
        for (key in (listOf(first) + line.forms.keys).distinct()) {
            if (ruby && key == "kana") continue
            val form = line.forms.getValue(key)
            if (key.startsWith("@") && key != translation || token != null && key !in token) continue
            val aid = when {
                key == translation -> "meaning"
                form.latin -> "latin"
                else -> "reading"
            }
            if (key != first && !enabled(area + aid) && !(reveal && key == translation)) continue
            val text = token?.get(key)?.let { form.text.substring(it) } ?: form.text
            if (area == "line") {
                val cue = speaking.cue
                val active = if (enabled("highlight") && cue?.line == index && cue.speech == line.forms[cue.form])
                    line.highlight(cue.form, speaking.offset, key) else null
                val size = when {
                    key == first -> mainSize.sp
                    key == translation -> (aidSize * display.englishScale / 100f).sp
                    form.latin -> (aidSize * display.romajiScale / 100f).sp
                    else -> (aidSize * display.readingScale / 100f).sp
                }
                LineText(line, key, active, size, enabled("spacing"), enabled("markers"), ruby && key == first) {
                    StudySpeech.current?.pause()
                    inspect = key to it
                }
            } else Text(text, fontSize = 22.sp)
        }
        if (translation !in (token?.keys ?: line.forms.keys)) {
            val gloss = line.gloss(token, translation)
            if (gloss == null) Text(label(R.string.lib_missing) + " · " + meaning)
            else if (enabled(area+"meaning") || reveal) Text(gloss)
        }
    }
    Text("${index + 1} / ${island.items.size}")
    if (review && !answer) {
        Text(line.forms[translation]?.text ?: line.forms.getValue("text").text, fontSize = 26.sp)
        Action(label(R.string.lib_show)) { answer = true }
    } else {
        forms("line")
        if (review) Row {
            Action(label(R.string.lib_again)) { grade(false) }
            Action(label(R.string.lib_known)) { grade(true) }
        }
        if ("walk" in activities) Row {
            Button(onClick = {
                when {
                    speaking.cue == null -> walk(index)
                    speaking.paused -> StudySpeech.current?.play()
                    else -> StudySpeech.current?.pause()
                }
            }) { Text(label(if (speaking.cue == null) R.string.lib_listen else if (speaking.paused) R.string.lib_resume else R.string.lib_pause)) }
            Action("$speed×") {
                speed = when (speed) { 1f -> 0.75f; 0.75f -> 1.25f; else -> 1f }
                StudySpeech.speed = speed
                StudySpeech.current?.rate(speed)
            }
        }
    }
    if (speaking.duration > 0) com.elgansayer.shimasanpo.ui.SliderRow(
        label(R.string.lib_listen), speaking.position / 100, 0..(speaking.duration / 100).coerceAtLeast(1), 1,
        { "${it / 10.0} s" }, live = false, buttonStep = 10,
    ) { StudySpeech.current?.seek(it * 100) }
    speaking.missing?.let { Text(label(R.string.lib_voice) + " · " + it) }
    Row {
        Action("←") { move(-1) }
        Action(label(R.string.lib_next)) { move(1) }
        if ("review" in activities && progress != null) Action(label(if (review) R.string.lib_close else R.string.lib_review)) {
            StudySpeech.current?.finish()
            if (!review) index = schedule.next(requireNotNull(progress), today(), -1)
            review = !review
        }
    }
    Action(label(R.string.lib_display)) { options = !options }
    if (options) {
        val tracks = listOfNotNull(line.forms["text"], line.forms[translation]).filter { it.audio != null }.map { it.language }.toSet()
        StudyVoices(strings, setOf(line.forms.getValue("text").language, meaning).filter { it.isNotBlank() }.toSet(), tracks)
        line.forms.filterKeys { !it.startsWith("@") }.forEach { (key, form) ->
            Action((if (key == main) "✓ " else "") + if (key == "text") label(R.string.lib_original) else form.name) {
                primary = key
                prefs.edit().putString(primaryKey, key).apply()
            }
        }
        com.elgansayer.shimasanpo.ui.SliderRow(label(R.string.lib_original), mainSize, 16..48, 1, { "$it sp" }) {
            mainSize = it
            prefs.edit().putInt("mainSize", it).apply()
        }
        com.elgansayer.shimasanpo.ui.SliderRow(label(R.string.lib_reading), aidSize, 14..40, 1, { "$it sp" }) {
            aidSize = it
            prefs.edit().putInt("aidSize", it).apply()
        }
        toggle("highlight", label(R.string.lib_highlight))
        if (line.spans.size > 1) {
            toggle("spacing", label(R.string.lib_spacing))
            toggle("markers", label(R.string.lib_markers))
        }
        if (main == "text" && line.canShowRuby()) toggle("ruby", label(R.string.lib_ruby))
        for (area in listOf("line", "word", "sentence")) {
            Text(label(when(area) { "word" -> R.string.lib_word; "line" -> R.string.lib_line; else -> R.string.lib_sentence }))
            if (line.forms.any { (k,v) -> k != main && !k.startsWith("@") && !v.latin }) toggle(area+"reading", label(R.string.lib_reading))
            if (line.forms.any { (k,v) -> k != main && v.latin }) toggle(area+"latin", label(R.string.lib_latin))
            if (translation in line.forms) toggle(area+"meaning", label(R.string.lib_mean) + " · " + meaning)
        }
    }
    inspect?.let { (key, at) ->
        val token = line.token(key, at)?.takeIf { span ->
            span.containsKey("text") && (span.containsKey(translation) || line.gloss(span, translation) != null ||
                translation !in line.forms)
        }
        val area = if (token == null) "sentence" else "word"
        val tapped = line.forms.getValue(key)
        val sample = token?.get(key)?.let { tapped.word(it) } ?: tapped
        WordSheet({ inspect = null }) {
            var reveal by remember { mutableStateOf(false) }
            forms(area, token, reveal)
            if (token == null && at >= 0) Text(label(R.string.lib_sentence))
            if (!enabled(area+"meaning") && !reveal && translation in line.forms) Action(label(R.string.lib_show)) { reveal = true }
            Action(label(R.string.lib_listen) + " · " + sample.language) {
                val service = StudySpeech.current
                if (service == null) {
                    StudySpeech.pending = listOf(Cue(index, key, sample))
                    context.startForegroundService(Intent(context, StudySpeech::class.java))
                } else service.play(sample)
            }
            Action(label(R.string.lib_close)) { inspect = null }
        }
    }
}
