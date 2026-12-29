package com.elgansayer.shimasanpo

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elgansayer.shimasanpo.core.interop.*
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import com.elgansayer.shimasanpo.ui.words.LineText
import com.elgansayer.shimasanpo.ui.words.WordSheet
import kotlinx.coroutines.*
import java.io.File
import java.util.Locale

@Composable
private fun Action(label: String, run: () -> Unit) {
    OutlinedButton(onClick = run) { Text(label) }
}

@Composable
fun StudyHome(incoming: android.net.Uri?, clear: () -> Unit, japanese: () -> Unit) = ShimaSanpoTheme {
    val context = LocalContext.current
    val store = remember { Library(context) }
    val prefs = remember { context.getSharedPreferences("library", Context.MODE_PRIVATE) }
    fun get(key: String, fallback: String) = prefs.getString(key, fallback)!!
    fun put(key: String, value: String) = prefs.edit().putString(key, value).apply()
    var ui by remember { mutableStateOf(get("ui", "en")) }
    var learn by remember { mutableStateOf(get("learn", "")) }
    var meaning by remember { mutableStateOf(get("meaning", "")) }
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    val strings = remember(ui, config) {
        context.createConfigurationContext(Configuration(config).apply { setLocale(Locale.forLanguageTag(ui)) })
    }
    fun label(id: Int) = strings.getString(id)
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var packs by remember { mutableStateOf(emptyList<Pair<File, StudyPack>>()) }
    var courses by remember { mutableStateOf(emptyList<Course>()) }
    var browsed by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Course?>(null) }
    var selected by remember { mutableStateOf<Pair<StudyPack, StudyIsland>?>(null) }
    var creating by remember { mutableStateOf(false) }
    var hasJapanese by remember { mutableStateOf(store.japanese.exists()) }
    fun work(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = ""
        scope.launch {
            try {
                block()
                packs = withContext(Dispatchers.IO) { store.packs() }
                hasJapanese = store.japanese.exists()
            } catch (e: Exception) {
                error = label(R.string.lib_error) + " · " + e.javaClass.simpleName
            } finally { busy = false }
        }
    }
    LaunchedEffect(Unit) { work { courses = withContext(Dispatchers.IO) { store.cached() } } }
    fun importPack(uri: android.net.Uri?) {
        if (uri != null) work {
            val pack = withContext(Dispatchers.IO) {
                StudyPack.read(context.contentResolver.openInputStream(uri)!!.use { it.bounded() }).also(store::save)
            }
            learn = pack.language
            put("learn", learn)
        }
    }
    val importer = rememberLauncherForActivityResult(OpenDocument()) { importPack(it) }
    if (incoming != null && !busy) com.elgansayer.shimasanpo.ui.RiDialog(clear, label(R.string.lib_load),
        text = { Text(label(R.string.import_pack)) },
        confirmButton = { Action(label(R.string.lib_load)) { clear(); importPack(incoming) } },
        dismissButton = { Action(label(R.string.lib_cancel), clear) })
    val exporter = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        val pack = selected?.first
        if (uri != null && pack != null) work {
            withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)!!.bufferedWriter().use { it.write(pack.source.toString()) } }
        }
    }
    fun close() {
        StudySpeech.current?.finish()
        selected = null
        creating = false
    }
    BackHandler(selected != null || creating) { close() }
    var choosing by remember { mutableStateOf(false) }
    val tags = remember { context.resources.getStringArray(R.array.library_languages).toList() }
    if (choosing) com.elgansayer.shimasanpo.ui.RiDialog({ choosing = false }, "🌐", text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            tags.forEach { tag ->
                val locale = Locale.forLanguageTag(tag)
                Action(locale.getDisplayName(locale)) { ui = tag; put("ui", tag); choosing = false }
            }
        }
    }, confirmButton = { Action(label(R.string.lib_close)) { choosing = false } })
    CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides
        if (ui in setOf("ar", "ur")) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row {
                Text("Shima Sanpo", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                Action("🌐") { choosing = true }
                Action(if (ui == "en") "Français" else "English") {
                    ui = if (ui == "en") "fr" else "en"
                    put("ui", ui)
                }
            }
            if (busy) LinearProgressIndicator()
            if (error.isNotEmpty()) Text(error)

            val open = selected
            if (open != null) {
                Row {
                    Action(label(R.string.lib_close), ::close)
                    Action(label(R.string.lib_export)) { exporter.launch("island-pack.json") }
                }
                Text("${open.second.name} · ${open.first.language} → $meaning")
                Reader(open.second, meaning, strings, open.first.activities)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(learn, { learn = it; put("learn", it); browsed = false }, Modifier.weight(1f),
                        label = { Text(label(R.string.lib_learn)) }, placeholder = { Text("es") }, singleLine = true)
                    OutlinedTextField(meaning, { meaning = it; put("meaning", it) }, Modifier.weight(1f),
                        label = { Text(label(R.string.lib_mean)) }, placeholder = { Text("fr") }, singleLine = true)
                }
                if (creating) {
                    var name by remember { mutableStateOf("") }
                    var lines by remember { mutableStateOf("") }
                    OutlinedTextField(name, { name = it }, label = { Text(label(R.string.lib_title)) })
                    OutlinedTextField(lines, { lines = it }, minLines = 4, label = { Text(label(R.string.lib_lines)) })
                    Button(onClick = { work {
                        withContext(Dispatchers.IO) { store.save(StudyPack.create(learn, meaning, name, lines)) }
                        creating = false
                    } }) { Text(label(R.string.lib_save)) }
                    Action(label(R.string.lib_cancel), ::close)
                } else {
                    Row {
                        Button(onClick = { creating = true }) { Text(label(R.string.lib_create)) }
                        Action(label(R.string.lib_load)) { importer.launch(arrayOf("*/*")) }
                    }
                    for ((file, pack) in packs) if (pack.language.equals(learn, true) || learn.isEmpty()) {
                        for (island in pack.islands) Action("${island.name} · ${pack.language}") { selected = pack to island }
                        if (file.parentFile == store.courses) Action(label(R.string.lib_delete)) { work { check(file.delete()) } }
                    }
                    if (hasJapanese) {
                        Action(label(R.string.lib_japan), japanese)
                        Action(label(R.string.lib_delete) + " · ja") { work { check(store.japanese.delete()) } }
                    }
                    if (learn.isNotBlank()) Action(label(R.string.lib_courses)) {
                        browsed = true
                        work { courses = withContext(Dispatchers.IO) { store.refresh() } }
                    }
                    if (browsed) {
                        val matches = courses.filter { it.language.equals(learn, true) }
                        if (!busy && matches.isEmpty()) Text(label(R.string.lib_empty))
                        matches.forEach { course -> Action(course.title) { confirm = course } }
                    }
                }
            }
        }
    }
    }
    confirm?.let { course ->
        com.elgansayer.shimasanpo.ui.RiDialog({ confirm = null }, course.title,
            text = { Text(label(R.string.lib_mean) + " · " + course.meanings.joinToString() + "\n" + java.text.NumberFormat.getInstance(Locale.forLanguageTag(ui)).format(course.size) + " B") },
            confirmButton = { Action(label(R.string.lib_download)) {
                confirm = null
                work { withContext(Dispatchers.IO) { store.install(course) } }
            } }, dismissButton = { Action(label(R.string.lib_cancel)) { confirm = null } })
    }
}

@Composable
private fun Reader(island: StudyIsland, meaning: String, strings: Context, activities: Set<String>) {
    val context = LocalContext.current
    fun label(id: Int) = strings.getString(id)
    val prefs = remember { context.getSharedPreferences("study", Context.MODE_PRIVATE) }
    val translation = "@" + meaning.lowercase()
    val speaking by StudySpeech.state.collectAsState()
    var index by remember { mutableIntStateOf(prefs.getInt(island.key, 0).coerceIn(island.items.indices)) }
    var review by remember { mutableStateOf(false) }
    var answer by remember(index, review) { mutableStateOf(false) }
    var mainSize by remember { mutableIntStateOf(prefs.getInt("mainSize", 30)) }
    var aidSize by remember { mutableIntStateOf(prefs.getInt("aidSize", 21)) }
    var options by remember { mutableStateOf(false) }
    var inspect by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var primary by remember { mutableStateOf(prefs.getString("main", "text")!!) }
    var speed by remember { mutableFloatStateOf(StudySpeech.speed) }
    val flags = remember { mutableStateMapOf<String, Boolean>() }
    fun enabled(key: String) = flags[key] ?: prefs.getBoolean(key, true)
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
        for (key in (listOf(first) + line.forms.keys).distinct()) {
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
                LineText(text, active, if (key == first) mainSize.sp else aidSize.sp) {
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
        if (review) Action(label(R.string.lib_known)) {
            prefs.edit().putBoolean("known/${island.key}/${line.key}", true).apply()
            move(1)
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
        if ("review" in activities) Action(label(if (review) R.string.lib_close else R.string.lib_review)) {
            StudySpeech.current?.finish()
            review = !review
        }
    }
    Action(label(R.string.lib_display)) { options = !options }
    if (options) {
        StudyVoices(strings, setOf(line.forms.getValue("text").language, meaning).filter { it.isNotBlank() }.toSet())
        line.forms.filterKeys { !it.startsWith("@") }.forEach { (key, form) ->
            Action((if (key == main) "✓ " else "") + if (key == "text") label(R.string.lib_original) else form.name) {
                primary = key
                prefs.edit().putString("main", key).apply()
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
        for (area in listOf("line", "word", "sentence")) {
            Text(label(when(area) { "word" -> R.string.lib_word; "line" -> R.string.lib_line; else -> R.string.lib_sentence }))
            if (line.forms.any { (k,v) -> k != main && !k.startsWith("@") && !v.latin }) toggle(area+"reading", label(R.string.lib_reading))
            if (line.forms.any { (k,v) -> k != main && v.latin }) toggle(area+"latin", label(R.string.lib_latin))
            if (translation in line.forms) toggle(area+"meaning", label(R.string.lib_mean) + " · " + meaning)
        }
    }
    inspect?.let { (key, at) ->
        val token = line.token(key, at)
        val area = if (token == null) "sentence" else "word"
        val tapped = line.forms.getValue(key)
        val sample = token?.get(key)?.let { tapped.copy(text = tapped.text.substring(it)) } ?: tapped
        WordSheet({ inspect = null }) {
            var reveal by remember { mutableStateOf(false) }
            forms(area, token, reveal)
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
