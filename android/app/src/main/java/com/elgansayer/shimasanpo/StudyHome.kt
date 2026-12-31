package com.elgansayer.shimasanpo

import android.content.Context
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.elgansayer.shimasanpo.core.interop.*
import com.elgansayer.shimasanpo.ui.*
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.theme.ThemeMode
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.distinctUntilChanged
import java.io.File
import java.util.Locale

@Composable
fun StudyHome(incoming: android.net.Uri?, clear: () -> Unit, japanese: () -> Unit, startCreate: Boolean = false) {
    val native by LocalContext.current.graph.native.collectAsState()
    val colors = ThemeMode.of(native.themeMode, null).tokens(isSystemInDarkTheme())
    SystemBarIcons(colors.dark)
    ShimaSanpoTheme(colors, display = native.display, textScale = native.textScale / 100f) {
        LibraryScreen(incoming, clear, japanese, startCreate)
    }
}

@Composable
private fun LibraryScreen(incoming: android.net.Uri?, clear: () -> Unit, japanese: () -> Unit, startCreate: Boolean) {
    val context = LocalContext.current
    val store = remember { Library(context) }
    val prefs = remember { context.getSharedPreferences("library", Context.MODE_PRIVATE) }
    fun get(key: String, fallback: String) = prefs.getString(key, fallback)!!
    fun put(key: String, value: String) = prefs.edit { putString(key, value) }
    val config = LocalConfiguration.current
    val deviceLanguage = config.locales[0].toLanguageTag().substringBefore('-').takeUnless { it == "und" } ?: "en"
    val resources = LocalResources.current
    var ui by remember {
        val menus = resources.getStringArray(R.array.library_languages)
        mutableStateOf(get("ui", deviceLanguage).takeIf { it in menus } ?: "en")
    }
    var learn by remember { mutableStateOf(get("learn", "")) }
    val locale = remember(ui) { Locale.forLanguageTag(ui) }
    val strings = remember(locale, config) {
        context.createConfigurationContext(Configuration(config).apply { setLocale(locale) })
    }
    // Initialise the meaning once, independently of future menu or device language changes.
    var meaning by remember { mutableStateOf(get("meaning", "").ifBlank { deviceLanguage }) }
    LaunchedEffect(Unit) { if (get("meaning", "").isBlank()) put("meaning", meaning) }
    fun label(id: Int) = strings.getString(id)
    val scope = rememberCoroutineScope()
    var failure by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var packs by remember { mutableStateOf(emptyList<Pair<File, StudyPack>>()) }
    var courses by remember { mutableStateOf(emptyList<Course>()) }
    var browsed by rememberSaveable { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Course?>(null) }
    // Save an identifier, never an entire pack (which can include audio) in the activity Bundle.
    var selectedKey by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = remember(packs, selectedKey) {
        selectedKey?.let { key ->
            packs.firstNotNullOfOrNull { (file, pack) ->
                pack.islands.firstOrNull { "${file.name}/${it.key}" == key }?.let { pack to it }
            }
        }
    }
    LaunchedEffect(ready, selected) {
        if (ready && selected == null) selectedKey = null
    }
    var creating by rememberSaveable { mutableStateOf(startCreate) }
    var choosing by rememberSaveable { mutableStateOf<LanguageTarget?>(null) }
    var removal by remember { mutableStateOf<Pair<File, String>?>(null) }
    var recent by remember { mutableStateOf(get("recent", "")) }
    var hasJapanese by remember { mutableStateOf(store.japanese.exists()) }
    fun work(onFailure: Int = R.string.lib_error, refreshPacks: Boolean = true, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        failure = 0
        scope.launch {
            try {
                block()
                if (refreshPacks) {
                    packs = withContext(Dispatchers.IO) { store.packs() }
                    hasJapanese = store.japanese.exists()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (onFailure != R.string.lib_catalog_error || browsed) failure = onFailure
            } finally {
                ready = true
                busy = false
            }
        }
    }
    LaunchedEffect(Unit) {
        work {
            // Local lessons remain usable even when a cached catalogue is unreadable.
            courses = withContext(Dispatchers.IO) { runCatching { store.cached() }.getOrDefault(emptyList()) }
        }
    }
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
    val backup = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) work(refreshPacks = false) {
            withContext(Dispatchers.IO) {
                val bytes = store.archive().json().toString().toByteArray()
                require(bytes.size <= 96 * 1024 * 1024)
                context.contentResolver.openOutputStream(uri)!!.use { it.write(bytes) }
            }
        }
    }
    val exporter = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        val pack = selected?.first
        if (uri != null && pack != null) work(refreshPacks = false) {
            withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)!!.bufferedWriter().use { it.write(pack.source.toString()) } }
        }
    }
    val pages = rememberSaveableStateHolder()
    val draft: IslandDraft = androidx.lifecycle.viewmodel.compose.viewModel()
    val draftPrefs = remember { context.getSharedPreferences("create-draft", Context.MODE_PRIVATE) }
    var operationId by remember {
        mutableStateOf(draftPrefs.getString("operation", null) ?: java.util.UUID.randomUUID().toString().replace("-", "").also {
            draftPrefs.edit { putString("operation", it) }
        })
    }
    var appendTarget by rememberSaveable { mutableStateOf(draftPrefs.getString("target", "new").orEmpty()) }
    var offerStartListening by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(draft) {
        if (draft.title.text.isBlank()) {
            val savedTitle = draftPrefs.getString("title", "").orEmpty()
            val savedText = draftPrefs.getString("text", "").orEmpty()
            if (savedTitle.isNotBlank() || savedText.isNotBlank()) draft.restore(savedTitle, savedText)
        }
        snapshotFlow { draft.title.text.toString() to draft.text() }
            .distinctUntilChanged()
            .collect { (title, text) -> draftPrefs.edit { putString("title", title); putString("text", text) } }
    }
    val appendCandidates = remember(packs, learn, meaning) {
        packs.filter { (file, pack) -> file.parentFile?.canonicalFile == store.personal.canonicalFile && pack.language.equals(learn, true) }
            .flatMap { (file, pack) -> pack.islands.filter { island ->
                island.items.isNotEmpty() && island.items.all { "@${meaning.lowercase(Locale.ROOT)}" in it.forms }
            }.map { island -> Triple("${file.name}/${island.key}", island.name, file) } }
    }
    fun close() {
        failure = 0
        when {
            choosing != null -> choosing = null
            selectedKey != null -> {
                StudySpeech.current?.finish()
                pages.removeState("reader")
                selectedKey = null
            }
            creating -> { pages.removeState("editor"); draft.clear(); creating = false }
            else -> browsed = false
        }
    }
    fun find() {
        if (learn.isBlank()) choosing = LanguageTarget.FindCourses
        else {
            browsed = true
            work(onFailure = R.string.lib_catalog_error, refreshPacks = false) {
                courses = withContext(Dispatchers.IO) { store.refresh() }
            }
        }
    }
    fun choose(target: LanguageTarget, tag: String) {
        choosing = null
        when (target) {
            LanguageTarget.Interface -> { ui = tag; put("ui", tag) }
            LanguageTarget.Meanings -> { meaning = tag; put("meaning", tag) }
            else -> {
                learn = tag
                put("learn", tag)
                if (target == LanguageTarget.FindCourses) find()
                if (target == LanguageTarget.Create) creating = true
            }
        }
    }
    fun rememberIsland(id: String) {
        recent = id
        put("recent", id)
    }
    val jp = label(R.string.lib_japan)
    val entries = remember(packs, hasJapanese, learn, jp, recent) {
        buildList {
            if (hasJapanese && (learn.isEmpty() || learn.equals("ja", true))) {
                add(LibraryEntry("ja", jp, "ja", { rememberIsland("ja"); japanese() }, { removal = store.japanese to jp }))
            }
            for ((file, pack) in packs) {
                if (learn.isNotEmpty() && !pack.language.equals(learn, true)) continue
                for ((i, island) in pack.islands.withIndex()) {
                    val remove = if (i == 0 && file.parentFile == store.courses) {
                        { removal = file to pack.islands.joinToString { it.name } }
                    } else null
                    add(LibraryEntry(island.key, island.name, pack.language, {
                        rememberIsland(island.key)
                        selectedKey = "${file.name}/${island.key}"
                    }, remove, island.items.size))
                }
            }
        }.sortedByDescending { it.key == recent }
    }

    val picker = choosing
    val open = selected
    val nested = selectedKey != null || creating || browsed
    // An installed island opens in the same postcard. Only move into and out of tools.
    val depth = (if (creating || browsed) 1 else 0) + (if (picker != null) 1 else 0)
    BackHandler(picker != null || nested, ::close)
    val direction = if (strings.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL)
        LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides direction, LocalResources provides strings.resources) {
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 680.dp).fillMaxSize().libraryTurn(depth).padding(horizontal = Space.gutter)) {
                    if (picker != null) {
                        val value = when (picker) {
                            LanguageTarget.Interface -> ui
                            LanguageTarget.Meanings -> meaning
                            else -> learn
                        }
                        LanguagePicker(picker, locale, value, packs.map { it.second.language }, ::close) { choose(picker, it) }
                        return@Column
                    }
                    if (selectedKey != null && !ready) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        return@Column
                    }
                    val title = when {
                        open != null -> open.second.name
                        creating -> label(R.string.lib_create)
                        browsed -> languageName(learn, locale)
                        else -> label(R.string.app_name)
                    }
                    ScreenHeader(
                        title, onBack = if (nested) ::close else null, backLabel = label(R.string.lib_close),
                        context = if (browsed) label(R.string.lib_courses) else null,
                    ) {
                        InterfaceLanguage(locale) { choosing = LanguageTarget.Interface }
                        if (open != null) OverflowMenu(
                            listOf(MenuItem(label(R.string.lib_export)) { exporter.launch("island-pack.json") }),
                            label(R.string.lib_export),
                        )
                    }
                    Box(Modifier.fillMaxWidth().height(Space.xs)) {
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    if (failure != 0 && failure != R.string.lib_catalog_error) {
                        Text(label(failure), color = Ri.c.danger)
                    }
                    val language: (LanguageTarget) -> Unit = {
                        choosing = if (creating && it == LanguageTarget.Learning) LanguageTarget.Create else it
                    }
                    when {
                        open != null -> pages.SaveableStateProvider("reader") {
                            Column(
                                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = Space.xl),
                                verticalArrangement = Arrangement.spacedBy(Space.md),
                            ) {
                                Reader(open.second, meaning, strings, open.first.activities, offerStartListening) { offerStartListening = false }
                            }
                        }
                        creating -> pages.SaveableStateProvider("editor") {
                            Column(Modifier.fillMaxWidth().padding(bottom = Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                                Text("Save as a new island or append to a matching personal island.", color = Ri.c.textSecondary)
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                                    SecondaryButton("New island", { appendTarget = "new"; draftPrefs.edit { putString("target", "new") } }, selected = appendTarget == "new")
                                    appendCandidates.forEach { (key, name, _) ->
                                        SecondaryButton(name, { appendTarget = key; draftPrefs.edit { putString("target", key) } }, selected = appendTarget == key)
                                    }
                                }
                            }
                            IslandEditor(draft, learn, meaning, busy, language, ::close, requiresTitle = appendTarget == "new") { name, lines ->
                                val source = learn
                                val target = meaning
                                val destinationKey = appendTarget
                                work {
                                    val key = java.security.MessageDigest.getInstance("SHA-256")
                                        .digest("$operationId\u0000$source\u0000$target\u0000$name\u0000$lines\u0000$destinationKey".toByteArray())
                                        .joinToString("") { "%02x".format(it) }
                                    val title = name.ifBlank { appendCandidates.first { it.first == destinationKey }.second }
                                    val pack = StudyPack.create(source, target, title, lines, operationId = key)
                                    val destination = withContext(Dispatchers.IO) {
                                        if (destinationKey == "new") store.saveCreated(pack, key) else {
                                            val selectedTarget = appendCandidates.firstOrNull { it.first == destinationKey }
                                                ?: error("That personal island is no longer available. Choose another destination.")
                                            store.appendCreated(selectedTarget.third, destinationKey.substringAfter('/'), target, pack)
                                        }
                                        store.packs().firstNotNullOfOrNull { (file, saved) ->
                                            when {
                                                destinationKey == "new" && file.name == "created-$key.json" -> saved.islands.firstOrNull()?.let { "${file.name}/${it.key}" }
                                                destinationKey != "new" && "${file.name}/${destinationKey.substringAfter('/')}" == destinationKey -> destinationKey
                                                else -> null
                                            }
                                        }
                                    }
                                    pages.removeState("editor")
                                    draft.clear()
                                    draftPrefs.edit { remove("title"); remove("text"); remove("operation"); putString("target", "new") }
                                    operationId = java.util.UUID.randomUUID().toString().replace("-", "").also { next -> draftPrefs.edit { putString("operation", next) } }
                                    appendTarget = "new"
                                    selectedKey = destination
                                    offerStartListening = true
                                    creating = false
                                }
                            }
                        }
                        browsed -> CourseList(
                            locale, meaning, courses.filter { it.language.equals(learn, true) },
                            busy || !ready, failure == R.string.lib_catalog_error, ::find,
                            create = { close(); creating = true },
                        ) { confirm = it }
                        else -> pages.SaveableStateProvider("home") {
                            LibraryLanding(
                                locale, entries, busy, { LanguagePair(learn, meaning, locale, language) }, ::find,
                                create = { if (learn.isBlank()) choosing = LanguageTarget.Create else creating = true },
                                load = { importer.launch(arrayOf("*/*")) }, backup = { backup.launch("island-library.json") },
                            )
                        }
                    }
                }
            }
        }

        val cancel = label(R.string.lib_cancel)
        if (incoming != null && !busy) RiDialog(clear, label(R.string.lib_load),
            text = { Text(label(R.string.import_pack)) },
            confirmButton = { PrimaryButton(label(R.string.lib_load), { clear(); importPack(incoming) }) },
            dismissButton = { QuietButton(cancel, clear) })
        confirm?.let { course ->
            DownloadDialog(course, locale, meaning, dismiss = { confirm = null }) {
                confirm = null
                work {
                    withContext(Dispatchers.IO) { store.install(course) }
                    browsed = false
                }
            }
        }
        removal?.let { (file, name) ->
            val title = label(R.string.lib_delete)
            RiDialog({ removal = null }, title, text = { Text(name) }, confirmButton = {
                DangerButton(title, {
                    removal = null
                    work { withContext(Dispatchers.IO) { check(file.delete()) } }
                })
            }, dismissButton = { QuietButton(cancel, { removal = null }) })
        }
    }
}
