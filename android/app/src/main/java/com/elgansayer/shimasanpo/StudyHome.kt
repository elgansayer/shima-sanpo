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
import com.elgansayer.shimasanpo.core.interop.*
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import kotlinx.coroutines.*
import java.io.File
import java.util.Locale

@Composable
internal fun Action(label: String, run: () -> Unit) {
    OutlinedButton(onClick = run) { Text(label) }
}

@Composable
fun StudyHome(incoming: android.net.Uri?, clear: () -> Unit, japanese: () -> Unit) {
    val native by LocalContext.current.graph.native.collectAsState()
    ShimaSanpoTheme(display = native.display, textScale = native.textScale / 100f) {
        LibraryScreen(incoming, clear, japanese)
    }
}

@Composable
private fun LibraryScreen(incoming: android.net.Uri?, clear: () -> Unit, japanese: () -> Unit) {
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
            val language = withContext(Dispatchers.IO) {
                store.importDocument(context.contentResolver.openInputStream(uri)!!.use { it.bounded(96 * 1024 * 1024) })
            }
            if (language != null) {
                learn = language
                put("learn", learn)
            }
        }
    }
    val importer = rememberLauncherForActivityResult(OpenDocument()) { importPack(it) }
    if (incoming != null && !busy) com.elgansayer.shimasanpo.ui.RiDialog(clear, label(R.string.lib_load),
        text = { Text(label(R.string.import_pack)) },
        confirmButton = { Action(label(R.string.lib_load)) { clear(); importPack(incoming) } },
        dismissButton = { Action(label(R.string.lib_cancel), clear) })
    val backup = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) work {
            withContext(Dispatchers.IO) {
                val bytes = store.archive().json().toString().toByteArray()
                require(bytes.size <= 96 * 1024 * 1024)
                context.contentResolver.openOutputStream(uri)!!.use { it.write(bytes) }
            }
        }
    }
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
                    Action(label(R.string.lib_backup)) { backup.launch("island-library.json") }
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
