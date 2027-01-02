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
import androidx.compose.ui.window.Dialog
import androidx.core.content.edit
import com.elgansayer.shimasanpo.core.interop.*
import com.elgansayer.shimasanpo.ui.*
import com.elgansayer.shimasanpo.ui.screens.DisplayButton
import com.elgansayer.shimasanpo.ui.screens.DisplaySheetHost
import com.elgansayer.shimasanpo.ui.screens.IslandExportProgress
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.theme.ThemeMode
<<<<<<< HEAD
import com.elgansayer.shimasanpo.ui.theme.UiDensity
||||||| 5d0509b
=======
import com.elgansayer.shimasanpo.ui.words.StudyText
>>>>>>> pr108
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.util.Locale

internal fun occurrenceSearchTerms(values: List<String>): Set<String> = values.asSequence()
    .filter(String::isNotBlank)
    .map { java.text.Normalizer.normalize(it, java.text.Normalizer.Form.NFKC).lowercase(Locale.ROOT).trim('〜', '～') }
    .toSet()

internal fun matchesOccurrence(spans: List<com.elgansayer.shimasanpo.core.analysis.AnalysisSpan>, terms: Set<String>): Boolean =
    spans.any { span ->
        listOf(span.base, span.text).any { value ->
            java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFKC).lowercase(Locale.ROOT).trim('〜', '～') in terms
        }
    }

private data class OccurrenceQuery(val studyLanguage: String, val terms: List<String>, val maxLines: Int = 500, val maxResults: Int = 100)
private data class OccurrenceSearchResult(val matches: List<Triple<String, String, Int>>, val truncated: Boolean)

internal enum class LibraryTool { Reading, Playback, Practice, Downloads, Data, Ai }

@Composable
internal fun StudyHome(
    incoming: IslandPackRequest?, clear: () -> Unit, japanese: () -> Unit, startCreate: Boolean = false,
    model: com.elgansayer.shimasanpo.ui.AppModel? = null,
    startLanguagePicker: Boolean = false, languagePickerOpened: () -> Unit = {},
    openTab: Pair<String, Int>? = null, learningChanged: (String, Boolean) -> Unit = { _, _ -> },
    japaneseSettings: (() -> Unit)? = null, closeLibraryData: (() -> Unit)? = null,
) {
    val native by LocalContext.current.graph.native.collectAsState()
    val colors = ThemeMode.of(native.themeMode, null).tokens(isSystemInDarkTheme(), native.accent, native.tuning.customAccent)
    SystemBarIcons(colors.dark)
    ShimaSanpoTheme(colors, display = native.display, textScale = native.textScale / 100f, density = native.uiDensity, tuning = native.tuning) {
        LibraryScreen(incoming, clear, japanese, startCreate, model, startLanguagePicker, languagePickerOpened, openTab, learningChanged, japaneseSettings, closeLibraryData)
    }
}

@Composable
private fun LibraryScreen(
    incoming: IslandPackRequest?, clear: () -> Unit, japanese: () -> Unit, startCreate: Boolean,
    model: com.elgansayer.shimasanpo.ui.AppModel?, startLanguagePicker: Boolean, languagePickerOpened: () -> Unit,
    openTab: Pair<String, Int>?, learningChanged: (String, Boolean) -> Unit, japaneseSettings: (() -> Unit)?,
    closeLibraryData: (() -> Unit)?,
) {
    val context = LocalContext.current
    val store = remember { Library(context) }
    val graph = context.graph
    val native by graph.native.collectAsState()
    val nativeReady by graph.nativeReady.collectAsState()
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
    var learn by rememberSaveable { mutableStateOf(get("learn", "")) }
    val locale = remember(ui) { Locale.forLanguageTag(ui) }
    val strings = remember(locale, config) {
        context.createConfigurationContext(Configuration(config).apply { setLocale(locale) })
    }
    // Initialise the meaning once, independently of future menu or device language changes.
    var meaning by remember { mutableStateOf(get("meaning", "").ifBlank { deviceLanguage }) }
    LaunchedEffect(Unit) { if (get("meaning", "").isBlank()) put("meaning", meaning) }
    fun label(id: Int) = strings.getString(id)
    val scope = rememberCoroutineScope()
    val libraryMessages = remember { SnackbarHostState() }
    var failure by remember { mutableIntStateOf(0) }
    var importFailure by remember { mutableStateOf<String?>(null) }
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
    var startCreateHandled by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf<LanguageTarget?>(null) }
    var setupLanguage by rememberSaveable { mutableStateOf("") }
    var savingSetup by remember { mutableStateOf(false) }
    var setupFailed by remember { mutableStateOf(false) }
    var tool by rememberSaveable { mutableStateOf(LibraryTool.Data.takeIf { closeLibraryData != null }) }
    var tab by rememberSaveable { mutableStateOf("islands") }
    var changingFromJapanese by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(startLanguagePicker) {
        if (startLanguagePicker) {
            changingFromJapanese = true
            tab = "settings"
            choosing = LanguageTarget.Learning.takeIf { learn.isNotBlank() }
            languagePickerOpened()
        }
    }
    LaunchedEffect(openTab, learn) {
        if (learn.isNotBlank() && openTab?.first in setOf("study", "review", "progress", "settings")) {
            tab = requireNotNull(openTab).first
        }
    }
    var removal by remember { mutableStateOf<Pair<File, String>?>(null) }
    var recent by remember { mutableStateOf(get("recent", "")) }
    var hasJapanese by remember { mutableStateOf(store.japanese.exists()) }
    fun work(onFailure: Int = R.string.lib_error, refreshPacks: Boolean = true, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        failure = 0
        importFailure = null
        scope.launch {
            try {
                block()
                if (refreshPacks) {
                    packs = withContext(Dispatchers.IO) { store.packs() }
                    hasJapanese = store.japanese.exists()
                }
            } catch (e: CancellationException) {
                throw e
<<<<<<< HEAD
            } catch (_: StudyPack.V1ImportConflict) {
                failure = R.string.lib_pack_origin_conflict
||||||| 5d0509b
=======
            } catch (error: LibraryImportRejected) {
                importFailure = error.message
                failure = onFailure
>>>>>>> pr108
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
    var sharedRequest by remember(incoming) { mutableStateOf(false) }
    var sharedResult by remember(incoming) { mutableStateOf<LibraryImportResult?>(null) }
    fun importMessage(result: LibraryImportResult) = label(
        if (result.added || result.language == null) R.string.lib_imported_library else R.string.lib_import_duplicate,
    )
    fun importPack(uri: android.net.Uri?, fromShare: Boolean = false) {
        if (uri == null || busy) return
        if (fromShare) sharedRequest = true
        work {
            val result = withContext(Dispatchers.IO) {
                val input = requireNotNull(context.contentResolver.openInputStream(uri))
                store.importDocument(input.use { it.bounded(96 * 1024 * 1024) })
            }
            if (result.language != null && learn.isBlank()) {
                learn = result.language
                put("learn", learn)
            }
            if (fromShare) sharedResult = result
            else scope.launch { libraryMessages.showSnackbar(importMessage(result)) }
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
    val ankiExporter = rememberLauncherForActivityResult(CreateDocument("text/plain")) { uri ->
        val pack = selected?.first
        if (uri != null && pack != null) work(refreshPacks = false) {
            withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)!!.bufferedWriter().use { it.write(IslandPack.anki(pack)) } }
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
    var findWord by remember { mutableStateOf<OccurrenceQuery?>(null) }
    var occurrenceMatches by remember { mutableStateOf<List<Triple<String, String, Int>>>(emptyList()) }
    var occurrenceSearchBusy by remember { mutableStateOf(false) }
    var occurrenceSearchTruncated by remember { mutableStateOf(false) }
    LaunchedEffect(packs, findWord, meaning) {
        val query = findWord ?: run { occurrenceMatches = emptyList(); occurrenceSearchBusy = false; occurrenceSearchTruncated = false; return@LaunchedEffect }
        val wanted = occurrenceSearchTerms(query.terms)
        occurrenceMatches = emptyList()
        occurrenceSearchTruncated = false
        occurrenceSearchBusy = true
        try {
            val result = withContext(Dispatchers.Default) {
                val found = mutableListOf<Triple<String, String, Int>>()
                var scanned = 0
                for ((file, pack) in packs) {
                    if (!pack.language.equals(query.studyLanguage, true)) continue
                    for (island in pack.islands) for ((lineIndex, line) in island.items.withIndex()) {
                        currentCoroutineContext().ensureActive()
                        val source = line.forms["text"]?.text.orEmpty()
                        if (source.isBlank()) continue
                        if (++scanned > query.maxLines || found.size >= query.maxResults) return@withContext OccurrenceSearchResult(found, true)
                        val spans = com.elgansayer.shimasanpo.explain.JapaneseAnalysisRuntime.analyzeUncached(context, source, pack.language, meaning)
                        if (matchesOccurrence(spans, wanted)) found += Triple("${file.name}/${island.key}", island.name, lineIndex)
                        if (scanned % 20 == 0) yield()
                    }
                }
                OccurrenceSearchResult(found, false)
            }
            occurrenceMatches = result.matches
            occurrenceSearchTruncated = result.truncated
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            android.util.Log.w("StudyHome", "Occurrence search failed", failure)
        } finally {
            occurrenceSearchBusy = false
        }
    }
    var previewLine by rememberSaveable { mutableIntStateOf(0) }
    var analysisRevision by remember(learn, meaning) { mutableIntStateOf(0) }
    val previewRows = draft.text().lineSequence().filter { it.isNotBlank() }.toList()
    if (previewLine !in previewRows.indices) previewLine = 0
    val previewRaw = previewRows.getOrNull(previewLine).orEmpty()
    val previewSource = previewRaw.substringBefore('|').trim()
    val previewMeaning = previewRaw.substringAfter('|', "").trim()
    var localAnalysis by remember(creating, previewSource, learn, meaning, analysisRevision) {
        mutableStateOf(CreateLocalAnalysisState(ready = false, spans = emptyList(), failed = false))
    }
    var previewDetailsOpen by rememberSaveable { mutableStateOf(false) }
    var previewDetailSpan by remember { mutableStateOf<com.elgansayer.shimasanpo.core.analysis.AnalysisSpan?>(null) }
    LaunchedEffect(creating, previewSource, learn, meaning) {
        previewDetailsOpen = false
        previewDetailSpan = null
    }
    LaunchedEffect(creating, previewSource, learn, meaning, analysisRevision) {
        if (!creating || previewSource.isBlank()) {
            localAnalysis = CreateLocalAnalysisState(ready = true, spans = emptyList(), failed = false)
            return@LaunchedEffect
        }
        localAnalysis = CreateLocalAnalysisState(ready = false, spans = emptyList(), failed = false)
        try {
            localAnalysis = CreateLocalAnalysisState(
                ready = true,
                spans = com.elgansayer.shimasanpo.explain.JapaneseAnalysisRuntime.analyze(context, previewSource, learn, meaning),
                failed = false,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            android.util.Log.e("CreateSentencePreview", "Local sentence analysis failed", failure)
            localAnalysis = CreateLocalAnalysisState(ready = true, spans = emptyList(), failed = true)
        }
    }
    LaunchedEffect(draft) {
        if (draft.title.text.isBlank()) {
            draftPrefs.getString("snapshot", null)?.let { saved ->
                runCatching { kotlinx.serialization.json.Json.parseToJsonElement(saved).jsonObject }
                    .getOrNull()?.let(draft::restore)
            }
        }
        snapshotFlow { draft.snapshot().toString() }
            .distinctUntilChanged()
            .collect { snapshot -> draftPrefs.edit { putString("snapshot", snapshot) } }
    }
    LaunchedEffect(startCreate, startCreateHandled) {
        if (startCreate && !startCreateHandled) {
            startCreateHandled = true
            pages.removeState("reader")
            selectedKey = null
            browsed = false
            creating = true
        }
    }
    val appendCandidates = remember(packs, learn, meaning) {
        packs.filter { (file, pack) -> file.parentFile?.canonicalFile == store.personal.canonicalFile && pack.language.equals(learn, true) }
            .flatMap { (file, pack) -> pack.islands.filter { island ->
                island.items.isNotEmpty() && island.items.all { row ->
                    val translations = row.forms.keys.filter { it.startsWith('@') }
                    translations.isEmpty() || "@${meaning.lowercase(Locale.ROOT)}" in translations
                }
            }.map { island -> Triple("${file.name}/${island.key}", island.name, file) } }
    }
    LaunchedEffect(ready, appendCandidates, appendTarget) {
        if (ready && appendTarget != "new" && appendCandidates.none { it.first == appendTarget }) {
            appendTarget = "new"
            draftPrefs.edit { putString("target", "new") }
        }
    }
    fun close() {
        failure = 0
        when {
            choosing != null -> {
                val restoreJapanese = choosing == LanguageTarget.Learning && changingFromJapanese
                choosing = null
                changingFromJapanese = false
                if (restoreJapanese) japaneseSettings?.invoke()
            }
            selectedKey != null -> {
                StudySpeech.current?.finish()
                pages.removeState("reader")
                selectedKey = null
            }
            // Leaving the destination is a navigation action. Keep the durable paired-line draft;
            // only a successful save or an explicit discard should clear it.
            creating -> {
                pages.removeState("editor")
                creating = false
                if (tab == "create") tab = "islands"
            }
            browsed -> browsed = false
            tool != null -> if (closeLibraryData != null) closeLibraryData() else { tool = null }
            tab != "islands" -> tab = "islands"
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
                if (tag.isBlank()) return
                val changed = !learn.equals(tag, true)
                learn = tag
                if (!startCreate) put("learn", tag)
                if (changed) {
                    StudySpeech.current?.finish()
                    selectedKey = null
                    failure = 0
                    browsed = false
                }
                if (target == LanguageTarget.FindCourses) find()
                if (target == LanguageTarget.Create) creating = true
                if (target == LanguageTarget.First && studyLanguageMatches(learn, meaning)) choosing = LanguageTarget.Meanings
                val restoreJapanese = changingFromJapanese && !changed
                changingFromJapanese = false
                if (changed) learningChanged(learn, target == LanguageTarget.First)
                else if (restoreJapanese) japaneseSettings?.invoke()
            }
        }
    }
    fun rememberIsland(id: String) {
        recent = id
        put("recent", id)
    }
    val jp = label(R.string.lib_japan)
    val selectedPacks = remember(packs, learn) { packs.filter { studyLanguageMatches(learn, it.second.language) } }
    var catalogChecked by remember { mutableStateOf(false) }
    LaunchedEffect(ready, learn) {
        if (ready && learn.isNotBlank() && courses.isEmpty() && !catalogChecked) {
            catalogChecked = true
            courses = withContext(Dispatchers.IO) { runCatching { store.refresh() }.getOrDefault(emptyList()) }
        }
    }
    val availableCourses = remember(courses, learn) { courses.filter { studyLanguageMatches(learn, it.language) } }
    val entries = remember(packs, hasJapanese, learn, jp, recent) {
        buildList {
            if (hasJapanese && studyLanguageMatches(learn, "ja")) {
                add(LibraryEntry("ja", jp, "ja", { rememberIsland("ja"); japanese() }, { removal = store.japanese to jp }))
            }
            for ((file, pack) in selectedPacks) {
                for ((i, island) in pack.islands.withIndex()) {
                    val remove = if (i == 0 && file.parentFile == store.courses) {
                        { removal = file to pack.islands.joinToString { it.name } }
                    } else null
                    add(LibraryEntry(island.key, island.name, pack.language, {
                        rememberIsland(island.key)
                        selectedKey = "${file.name}/${island.key}"
                    }, remove, island.items.size, island.items.firstOrNull()?.forms?.get("text")?.text))
                }
            }
        }.sortedByDescending { it.key == recent }
    }

    fun go(destination: String) {
        if (selectedKey != null) {
            StudySpeech.current?.finish()
            pages.removeState("reader")
        }
        selectedKey = null
        choosing = null
        tool = null
        browsed = false
        failure = 0
        if (destination == "settings" && studyLanguageMatches(learn, "ja") && hasJapanese && japaneseSettings != null) {
            japaneseSettings()
        } else {
            tab = destination
            creating = destination == "create"
        }
    }
    val reviews by produceState(emptyMap<String, com.elgansayer.shimasanpo.core.progress.ProgressRecord>(), selectedKey, tab, packs) {
        value = withContext(Dispatchers.IO) { runCatching { store.reviews() }.getOrDefault(emptyMap()) }
    }
    val reviewCounts = remember(selectedPacks, meaning, reviews) {
        selectedPacks.flatMap { (_, pack) -> pack.islands }.associate { island ->
            val schedule = StudyReviews(island, meaning)
            val today = com.elgansayer.shimasanpo.core.time.Days.of(System.currentTimeMillis())
            island.key to island.items.indices.count { index ->
                reviews[schedule.key(index)]?.let { !it.parked && it.nextReview?.let { due -> due <= today } == true } == true
            }
        }
    }
    val setup = setupLanguage.isNotBlank() && learn.isBlank() && incoming == null
    val picker = choosing ?: LanguageTarget.First.takeIf { !setup && learn.isBlank() && selectedKey == null }
    fun finishSetup() {
        choose(LanguageTarget.First, setupLanguage)
        setupLanguage = ""
    }
    fun backFromSetup() {
        if (!savingSetup) {
            setupFailed = false
            setupLanguage = ""
        }
    }
    BackHandler(setup, ::backFromSetup)
    val open = selected
    val window = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val windowWidth = with(androidx.compose.ui.platform.LocalDensity.current) { window.width.toDp() }
    val splitReader = native.tuning.tabletSplit == true && windowWidth >= 860.dp && open != null && entries.size > 1
    val contentMax = native.tuning.contentWidth.takeIf { it > 0 }?.dp ?: if (splitReader) 1100.dp else 680.dp
    val nested = selectedKey != null || creating || browsed || tool != null
    // An installed island opens in the same postcard. Only move into and out of tools.
    val depth = (if (creating || browsed) 1 else 0) + (if (picker != null || setup) 1 else 0)
    BackHandler((picker != null && picker != LanguageTarget.First) || nested || tab != "islands", ::close)
    val direction = if (strings.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL)
        LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides direction, LocalResources provides strings.resources) {
        if (model != null) DisplaySheetHost(model, japanese = open?.first?.language?.let { studyLanguageMatches(it, "ja") } == true)
        val content: @Composable (PaddingValues) -> Unit = { insets ->
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.padding(insets).consumeWindowInsets(insets).safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = contentMax).fillMaxSize().libraryTurn(depth).padding(horizontal = Space.gutter)) {
                    if (setup) {
                        if (nativeReady) {
                            AppearanceSetup(native, studyLanguageMatches(setupLanguage, "ja"), savingSetup, setupFailed, ::backFromSetup, ::finishSetup) { draft ->
                                if (!savingSetup) {
                                    savingSetup = true
                                    setupFailed = false
                                    scope.launch {
                                        try {
                                            graph.prefs.update {
                                                it.copy(textScale = draft.textScale, themeMode = draft.themeMode, accent = draft.accent,
                                                    uiDensity = draft.uiDensity, tuning = draft.tuning, display = draft.display, practice = draft.practice)
                                            }
                                            finishSetup()
                                        } catch (_: java.io.IOException) {
                                            setupFailed = true
                                        } finally {
                                            savingSetup = false
                                        }
                                    }
                                }
                            }
                        } else LinearProgressIndicator(Modifier.fillMaxWidth())
                        return@Column
                    }
                    if (picker != null) {
                        val value = when (picker) {
                            LanguageTarget.Interface -> ui
                            LanguageTarget.Meanings -> meaning
                            else -> learn
                        }
                        LanguagePicker(
                            picker, locale, value, packs.map { it.second.language }, ::close,
                            onInterface = { choosing = LanguageTarget.Interface },
                        ) { tag ->
                            if (picker == LanguageTarget.First && incoming == null && !startCreate && closeLibraryData == null) {
                                setupLanguage = tag
                            } else choose(picker, tag)
                        }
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
                        tool != null -> label(requireNotNull(tool).title)
                        tab == "study" -> label(R.string.lib_study)
                        tab == "review" -> label(R.string.lib_review)
                        tab == "progress" -> label(R.string.lib_progress)
                        tab == "settings" -> label(R.string.lib_settings)
                        startCreate -> label(R.string.lib_create)
                        else -> label(R.string.lib_islands)
                    }
                    ScreenHeader(
                        title, onBack = if (nested) ::close else null,
                        backLabel = "${label(R.string.lib_close)} · $title",
                        context = if (browsed) label(R.string.lib_courses) else null,
                    ) {
                        if (open != null && model != null) DisplayButton(model)
                        val compact = Ri.density == UiDensity.COMPACT
                        if (open != null && !compact) InterfaceLanguage(locale, iconOnly = true) { choosing = LanguageTarget.Interface }
                        if (open == null && creating) InterfaceLanguage(locale) { choosing = LanguageTarget.Interface }
                        if (open != null) OverflowMenu(
                            listOfNotNull(
                                MenuItem(label(R.string.lib_ui)) { choosing = LanguageTarget.Interface }.takeIf { compact },
                                MenuItem(label(R.string.lib_export)) { exporter.launch("island-pack.json") },
                                MenuItem("Export Anki cards") { ankiExporter.launch("island-pack-anki.txt") },
                            ),
                            label(R.string.lib_export),
                        )
                    }
                    Box(Modifier.fillMaxWidth().height(Space.xs)) {
                        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    if (incoming == null && failure != 0 && failure != R.string.lib_catalog_error) {
                        Text(importFailure ?: label(failure), color = Ri.c.danger)
                    }
                    val language: (LanguageTarget) -> Unit = {
                        choosing = if (creating && it == LanguageTarget.Learning) LanguageTarget.Create else it
                    }
                    when {
                        open != null -> pages.SaveableStateProvider("reader") {
                            Row(horizontalArrangement = Arrangement.spacedBy(Space.cardGap)) {
                            if (splitReader && contentMax >= 720.dp) {
                                Column(Modifier.width(228.dp).verticalScroll(rememberScrollState())) {
                                    entries.forEach { entry ->
                                        SecondaryButton(entry.name, entry.open, Modifier.fillMaxWidth(), selected = entry.key == open.second.key)
                                    }
                                }
                            }
                            key(open.second.key) {
                            Column(
                                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = Space.xl),
                                verticalArrangement = Arrangement.spacedBy(Space.md),
                            ) {
                                Reader(
                                    open.second, meaning, strings, open.first.activities, practiceLanguage = learn,
                                    startListeningOffered = offerStartListening,
                                    startInReview = tab == "review",
                                    onStartListening = { offerStartListening = false },
                                    model = model,
                                    onFindWord = { studyLanguage, terms -> findWord = OccurrenceQuery(studyLanguage, terms) },
                                    onAddExample = { example, exampleMeaning ->
                                        val study = open.first.language
                                        val target = meaning
                                        work {
                                            val added = withContext(Dispatchers.IO) { store.saveExample(study, target, example, exampleMeaning) }
                                            val message = if (added) "Added the example to your Examples island." else "This example is already saved."
                                            if (startCreate || closeLibraryData != null) model?.toast(message)
                                            else scope.launch { libraryMessages.showSnackbar(message) }
                                        }
                                    },
                                )
                            }
                            }
                            }
                        }
                        creating -> pages.SaveableStateProvider("editor") {
                            if (appendCandidates.isNotEmpty()) {
                                Column(Modifier.fillMaxWidth().padding(bottom = Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                                    Text("Save as a new island or append to a matching personal island.", color = Ri.c.textSecondary)
                                    Choices(
                                        listOf("new" to "New island") + appendCandidates.map { (key, name, _) -> key to name },
                                        appendTarget,
                                        { key -> appendTarget = key; draftPrefs.edit { putString("target", key) } },
                                    )
                                }
                            }
                            IslandEditor(
                                draft, learn, meaning, busy, language, ::close,
                                discard = {
                                    draft.clear()
                                    draftPrefs.edit { remove("snapshot"); putString("target", "new") }
                                    operationId = java.util.UUID.randomUUID().toString().replace("-", "").also { draftPrefs.edit { putString("operation", it) } }
                                    appendTarget = "new"
                                    pages.removeState("editor")
                                    creating = false
                                },
                                requiresTitle = appendTarget == "new", preview = {
                                CreateSentencePreview(
                                    model = model, studyLanguage = learn, meaningLanguage = meaning,
                                    sentence = previewSource, suppliedMeaning = previewMeaning, lineCount = previewRows.size,
                                    localAnalysis = localAnalysis, refreshAnalysis = { analysisRevision++ },
                                    detailsOpen = previewDetailsOpen, selectedSpan = previewDetailSpan,
                                    onOpenDetails = { span -> previewDetailSpan = span; previewDetailsOpen = true },
                                    onCloseDetails = { previewDetailsOpen = false; previewDetailSpan = null },
                                    onMeaningEdited = { draft.setMeaningAt(previewLine, it) },
                                    lineIndex = previewLine, onSelectLine = { previewLine = it },
                                    allSentences = previewRows.map { raw -> raw.substringBefore('|').trim() to raw.substringAfter('|', "").trim().ifBlank { null } }.filter { it.first.isNotBlank() },
                                    onAddExample = { example, meaningText ->
                                        if (draft.list == null && draft.phrases.size < StudyPack.MAX_LINES) draft.phrases.add(Phrase(example, meaningText))
                                        else if (draft.list != null && draft.lineCount < StudyPack.MAX_LINES) draft.list!!.edit { append("\n$example|$meaningText") }
                                    },
                                    onFindWord = { studyLanguage, terms -> findWord = OccurrenceQuery(studyLanguage, terms) },
                                )
                            }) { name, lines ->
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
                                            store.appendCreated(selectedTarget.third, destinationKey.substringAfterLast('/'), target, pack)
                                        }
                                        store.packs().firstNotNullOfOrNull { (file, saved) ->
                                            when {
                                                destinationKey == "new" && file.name == "created-$key.json" -> saved.islands.firstOrNull()?.let { "${file.name}/${it.key}" }
                                                destinationKey != "new" && "${file.name}/${destinationKey.substringAfter('/')}" == destinationKey -> destinationKey
                                                else -> null
                                            }
                                        }
                                    }
                                    requireNotNull(destination) { "The island was not saved. Your draft is still here, so retry or choose another destination." }
                                    pages.removeState("editor")
                                    draft.clear()
                                    draftPrefs.edit { remove("snapshot"); remove("operation"); putString("target", "new") }
                                    operationId = java.util.UUID.randomUUID().toString().replace("-", "").also { next -> draftPrefs.edit { putString("operation", next) } }
                                    appendTarget = "new"
                                    selectedKey = destination
                                    offerStartListening = true
                                    creating = false
                                    if (!startCreate) tab = "islands"
                                }
                            }
                        }
                        browsed -> CourseList(
                            locale, meaning, availableCourses,
                            busy || !ready, failure == R.string.lib_catalog_error, ::find,
                            create = { close(); creating = true },
                        ) { confirm = it }
                        tool != null -> LibrarySettingsDetail(
                            requireNotNull(tool), learn, meaning, locale, strings, selectedPacks.map { it.second },
                            model, entries, find = ::find,
                            hasCourses = courses.isEmpty() || availableCourses.isNotEmpty(),
                            load = { importer.launch(arrayOf("*/*")) }, backup = { backup.launch("island-library.json") },
                        )
                        tab == "settings" -> LibrarySettings(
                            learn, meaning, locale, model, language, open = { tool = it },
                        )
                        tab == "progress" -> LibraryProgress(learn, meaning, locale, store, selectedPacks.map { it.second }, native.practice.minutes)
                        tab in setOf("study", "review") -> LibraryStudyShelf(
                            entries, tab == "review", reviewCounts,
                            hasCourses = courses.isEmpty() || availableCourses.isNotEmpty(),
                            find = ::find, create = { go("create") },
                        )
                        else -> pages.SaveableStateProvider("home") {
                            LibraryLanding(
                                locale, entries, busy, null, ::find,
                                create = { go("create") },
                                load = { importer.launch(arrayOf("*/*")) }, backup = { backup.launch("island-library.json") },
                                hasCourses = courses.isEmpty() || availableCourses.isNotEmpty(),
                                review = { go("review") }.takeIf { reviewCounts.values.any { it > 0 } },
                            )
                        }
                    }
                }
            }
        }

        }
        if (learn.isBlank() || startCreate || closeLibraryData != null) content(PaddingValues(0.dp))
        else LearningScaffold(
            tab, ::go, snack = libraryMessages,
            bottomContent = { if (model != null) IslandExportProgress(model) }, content = content,
        )

        val cancel = label(R.string.lib_cancel)
        if (incoming != null && (sharedRequest || !busy)) {
            val result = sharedResult
            val finished = sharedRequest && !busy
            val closeLabel = label(R.string.lib_close)
            val dismiss = { failure = 0; importFailure = null; clear() }
            val openKey = result?.firstIslandKey?.takeIf {
                packs.any { (file, pack) -> pack.islands.any { island -> "${file.name}/${island.key}" == it } }
            }
            RiDialog(
                onDismiss = { if (!busy) dismiss() },
                title = when {
                    finished && result != null -> importMessage(result)
                    finished -> label(R.string.lib_error)
                    else -> label(R.string.lib_load)
                },
                text = {
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else if (!finished) Text(label(R.string.import_pack))
                    else importFailure?.let { Text(it) }
                },
                confirmButton = {
                    if (!busy) when {
                        !finished -> PrimaryButton(label(R.string.lib_load), { importPack(incoming.uri, fromShare = true) })
                        openKey != null -> PrimaryButton(label(R.string.lib_open_imported_island), {
                            go("islands")
                            offerStartListening = true
                            rememberIsland(openKey)
                            selectedKey = openKey
                            clear()
                        })
                        else -> PrimaryButton(closeLabel, dismiss)
                    }
                },
                dismissButton = if (!busy && (!finished || openKey != null)) {
                    { QuietButton(if (finished) closeLabel else cancel, dismiss) }
                } else null,
                announce = finished,
            )
        }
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
        findWord?.let { query ->
            Dialog(onDismissRequest = { findWord = null }) {
                RiCard(Modifier.fillMaxWidth().padding(8.dp)) {
                    Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Heading("Occurrences")
                        StudyText(query.terms.joinToString(" / "), query.studyLanguage, color = Ri.c.textSecondary)
                        if (occurrenceSearchBusy) Text("Searching your ${query.studyLanguage} island lines…", color = Ri.c.textSecondary)
                        else if (occurrenceMatches.isEmpty()) Text("No matching lines were found in your island library.")
                        if (!occurrenceSearchBusy && occurrenceSearchTruncated) {
                            Text("Showing up to ${query.maxResults} results from the first ${query.maxLines} lines in this study language.", color = Ri.c.textSecondary)
                            SecondaryButton("Search more lines", {
                                findWord = query.copy(maxLines = query.maxLines + 500, maxResults = query.maxResults + 100)
                            }, Modifier.fillMaxWidth())
                        }
                        occurrenceMatches.forEach { (key, name, lineIndex) ->
                            SecondaryButton("$name · line ${lineIndex + 1}", {
                                val islandKey = key.substringAfter('/')
                                context.getSharedPreferences("study", Context.MODE_PRIVATE).edit { putInt(islandKey, lineIndex) }
                                selectedKey = key
                                findWord = null
                            }, Modifier.fillMaxWidth())
                        }
                        QuietButton("Close", { findWord = null }, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}
