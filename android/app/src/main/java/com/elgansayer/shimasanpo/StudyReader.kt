package com.elgansayer.shimasanpo

import android.content.Context
import com.elgansayer.shimasanpo.core.progress.ProgressState
import com.elgansayer.shimasanpo.core.time.Days
import android.content.Intent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.core.content.edit
import com.elgansayer.shimasanpo.ui.*
import com.elgansayer.shimasanpo.ui.theme.Space
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import com.elgansayer.shimasanpo.core.interop.*
import com.elgansayer.shimasanpo.core.analysis.AnalysisSpan
import com.elgansayer.shimasanpo.core.words.WordToSave
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.explain.JapaneseAnalysisRuntime
import com.elgansayer.shimasanpo.explain.SentenceExplanationCache
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.core.display.DisplaySettings
import com.elgansayer.shimasanpo.core.display.KanaReading
import com.elgansayer.shimasanpo.ui.words.LineText
import com.elgansayer.shimasanpo.ui.words.StudyText
import com.elgansayer.shimasanpo.ui.words.WordSheet
import kotlinx.coroutines.*

@Composable
internal fun Reader(
    island: StudyIsland, meaning: String, strings: Context, activities: Set<String>,
    practiceLanguage: String = island.items.first().forms.getValue("text").language,
    startListeningOffered: Boolean = false, onStartListening: () -> Unit = {}, startInReview: Boolean = false,
    model: AppModel? = null, onFindWord: (String, List<String>) -> Unit = { _, _ -> }, onAddExample: (String, String) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    fun label(id: Int) = strings.getString(id)
    val prefs = remember { context.getSharedPreferences("study", Context.MODE_PRIVATE) }
    val translation = "@" + meaning.lowercase()
    val locale = strings.resources.configuration.locales[0]
    val meaningName = remember(locale, meaning) { languageName(meaning, locale) }
    val speaking by StudySpeech.state.collectAsState()
    var index by remember { mutableIntStateOf(prefs.getInt(island.key, 0).coerceIn(island.items.indices)) }
    val library = remember { Library(context) }
    val schedule = remember(island, meaning) { StudyReviews(island, meaning) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lastInput = remember(island.key) { longArrayOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(lifecycle, library, practiceLanguage, island.key) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            lastInput[0] = android.os.SystemClock.elapsedRealtime()
            var day = Days.of(System.currentTimeMillis())
            var pending = 0
            try {
                while (true) {
                    delay(5_000)
                    val nowDay = Days.of(System.currentTimeMillis())
                    if (nowDay != day) {
                        library.recordPractice(practiceLanguage, day, pending)
                        day = nowDay
                        pending = 0
                    }
                    if (android.os.SystemClock.elapsedRealtime() - lastInput[0] < 120_000L) pending += 5
                    if (pending >= 30) {
                        library.recordPractice(practiceLanguage, day, pending)
                        pending = 0
                    }
                }
            } finally {
                library.recordPractice(practiceLanguage, day, pending)
            }
        }
    }

    var progress by remember(schedule) { mutableStateOf<ProgressState?>(null) }
    fun today() = Days.of(System.currentTimeMillis())
    var review by rememberSaveable { mutableStateOf(startInReview && "review" in activities) }
    LaunchedEffect(schedule) {
        val loaded = withContext(Dispatchers.IO) { schedule.load(library.reviews()) }
        progress = loaded
        if (startInReview && review) index = schedule.next(loaded, today(), -1)
    }
    var answer by rememberSaveable(index, review) { mutableStateOf(false) }
    val display = Ri.display
    val studySizeScale = Ri.studyScale
    val language = island.items.first().forms.getValue("text").language
    val japanese = studyLanguageMatches(language, "ja")
    val primaryKey = "main/$language"
    fun settingKey(key: String) = readerPreference(language, key)
    fun storedSize(key: String, fallback: Int) =
        prefs.getInt(settingKey(key), if (japanese) prefs.getInt(key, fallback) else fallback)
    val originalSizes = 16..(if (japanese) DisplaySettings.JAPANESE_SP.last else 48)
    var chosenMainSize by remember(language) {
        mutableStateOf(storedSize("mainSize", 0).takeIf { it in originalSizes })
    }
    val mainSize = chosenMainSize ?: display.japaneseSp.takeIf { japanese && it > 0 } ?: 30
    val relatedSizes = 14..40
    var aidSize by remember(language) { mutableIntStateOf(storedSize("aidSize", 21)) }
    var chosenMeaningSize by remember(language) {
        mutableStateOf(prefs.getInt(settingKey("meaningSize"), 0).takeIf { it in relatedSizes })
    }
    // Old non-Japanese readers used their reading size for meanings. Keep following it until
    // the learner sets a separate size.
    val meaningSize = if (japanese) aidSize * display.englishScale / 100f else (chosenMeaningSize ?: aidSize).toFloat()
    val hasMeanings = remember(island, translation) { island.items.any { translation in it.forms } }
    var options by rememberSaveable { mutableStateOf(false) }
    var inspect by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var detailsOpen by remember { mutableStateOf(false) }
    var resumeCue by remember { mutableStateOf<String?>(null) }
    val explanationCache = remember(context) { SentenceExplanationCache(java.io.File(context.noBackupFilesDir, "analysis/explanations.json")) }
    var primary by remember(language) {
        mutableStateOf(prefs.getString(primaryKey, if (japanese) prefs.getString("main", "text") else "text") ?: "text")
    }
    var speed by remember(language) { mutableFloatStateOf(prefs.getFloat(settingKey("speed"), 1f)) }
    val flags = remember(language) { mutableStateMapOf<String, Boolean>() }
    fun enabled(key: String, default: Boolean? = null): Boolean {
        val fallback = default ?: when (key) {
            "ruby" -> japanese && display.kanaReading == KanaReading.ABOVE
            "spacing", "markers" -> false
            "linereading" -> !japanese || display.kanaReading != KanaReading.OFF
            "wordlatin" -> !japanese || display.wordRomaji
            "linemeaning" -> !japanese || display.englishShown
            else -> true
        }
        return flags[key] ?: prefs.getBoolean(settingKey(key), if (japanese) prefs.getBoolean(key, fallback) else fallback)
    }
    fun formKey(area: String, form: String) = "$area/form/$form"
    fun legacyAid(area: String, form: StudyForm) = enabled(area + if (form.latin) "latin" else "reading")
    fun formEnabled(area: String, key: String, form: StudyForm) = enabled(formKey(area, key), legacyAid(area, form))
    val line = island.items[index]
    val main = primary.takeIf { it in line.forms } ?: "text"
    LaunchedEffect(speaking.cue) { speaking.cue?.let { if (it.line in island.items.indices) index = it.line } }
    LaunchedEffect(index, review) { if (!review) prefs.edit { putInt(island.key, index) } }
    fun walk(start: Int) {
        PlaybackHandoff.toStudySpeech(
            pauseLesson = {
                val connection = model?.player
                if (connection?.view?.value?.playWhenReady == true) connection.pause()
            },
            stopLessonSpeech = { StudySpeech.current?.finish() },
            start = {
                StudySpeech.speed = speed
                val order = LibraryPlayback.read(prefs.getString(settingKey("playback-order"), null))
                StudySpeech.pending = (start..island.items.lastIndex).flatMap { i ->
                    order.forms(translation).mapNotNull { key -> island.items[i].forms[key]?.let { Cue(i, key, it) } }
                }
                context.startForegroundService(Intent(context, StudySpeech::class.java))
            },
        )
    }
    fun move(delta: Int) {
        val playing = speaking.cue != null && !speaking.paused
        StudySpeech.current?.finish()
        index = (index + delta + island.items.size) % island.items.size
        answer = false
        if (playing) walk(index)
    }
    fun revealAnswer() {
        answer = true
        if (prefs.getBoolean(settingKey("review-audio"), false)) {
            StudySpeech.speed = speed
            StudySpeech.pending = listOf(Cue(index, "text", line.forms.getValue("text")))
            context.startForegroundService(Intent(context, StudySpeech::class.java))
        }
    }
    fun grade(correct: Boolean) {
        val next = schedule.grade(progress ?: return, index, correct, today())
        library.grade(schedule.key(index), next.record(schedule.ids[index]))
        progress = next
        move(schedule.next(next, today(), index) - index)
    }
    @Composable fun toggle(key: String, title: String, default: Boolean? = null, spoken: String = title) {
        Toggle(title, enabled(key, default), spoken = spoken) {
            flags[key] = it
            prefs.edit { putBoolean(settingKey(key), it) }
        }
    }
    @Composable fun forms(area: String, token: Map<String, IntRange>? = null, reveal: Boolean = false) {
        val first = if (token == null || main in token) main else token.keys.firstOrNull { !it.startsWith("@") } ?: "text"
        val ruby = japanese && area == "line" && first == "text" && enabled("ruby") && line.canShowRuby() &&
            line.forms["kana"]?.let { formEnabled(area, "kana", it) } == true
        for (key in (listOf(first) + line.forms.keys).distinct()) {
            if (ruby && key == "kana") continue
            val form = line.forms.getValue(key)
            if (key.startsWith("@") && key != translation || token != null && key !in token) continue
            val visible = if (key == translation) enabled(area + "meaning") || reveal else formEnabled(area, key, form)
            if (key != first && !visible) continue
            val text = token?.get(key)?.let { form.text.substring(it) } ?: form.text
            val size = when {
                key == first -> mainSize.sp
                key == translation -> meaningSize.sp
                !japanese -> aidSize.sp
                form.latin -> (aidSize * display.romajiScale / 100f).sp
                else -> (aidSize * display.readingScale / 100f).sp
            }
            if (area == "line") {
                val cue = speaking.cue
                val active = if (enabled("highlight") && cue?.line == index && cue.speech == line.forms[cue.form])
                    line.highlight(cue.form, speaking.offset, key) else null
<<<<<<< HEAD
                val size = when {
                    key == first -> (mainSize * studySizeScale).sp
                    key == translation -> (aidSize * display.englishScale / 100f).sp
                    !japanese -> (aidSize * studySizeScale).sp
                    form.latin -> (aidSize * display.romajiScale / 100f).sp
                    else -> (aidSize * display.readingScale / 100f).sp
                }
||||||| 5d0509b
                val size = when {
                    key == first -> mainSize.sp
                    !japanese -> aidSize.sp
                    key == translation -> (aidSize * display.englishScale / 100f).sp
                    form.latin -> (aidSize * display.romajiScale / 100f).sp
                    else -> (aidSize * display.readingScale / 100f).sp
                }
=======
>>>>>>> pr108
                LineText(line, key, active, size, enabled("spacing"), enabled("markers"), ruby && key == first) {
                    StudySpeech.current?.pause()
                    inspect = key to it
                }
            } else {
<<<<<<< HEAD
                val size = when (key) {
                    first -> (mainSize * studySizeScale).sp
                    translation -> (aidSize * display.englishScale / 100f).sp
                    else -> aidSize.sp
                }
                Text(
                    text, Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
||||||| 5d0509b
                val size = if (key == first) mainSize.sp else aidSize.sp
                Text(
                    text, Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
=======
                StudyText(
                    text, form.language, Modifier.fillMaxWidth(), size = size, align = TextAlign.Center,
>>>>>>> pr108
                    color = if (key == first) Ri.c.textPrimary else Ri.c.textSecondary,
                )
            }
        }
        if (translation !in (token?.keys ?: line.forms.keys)) {
            val gloss = line.gloss(token, translation)
            if (gloss == null) Text(label(R.string.lib_missing) + " · " + meaningName)
            else if (enabled(area + "meaning") || reveal) StudyText(gloss, meaning, size = (if (japanese) aidSize.toFloat() else meaningSize).sp, color = Ri.c.textSecondary)
        }
    }
    val total = island.items.size
    val window = LocalWindowInfo.current.containerSize
    val showBay = !review && with(LocalDensity.current) { window.height.toDp() >= 680.dp } &&
        window.height > window.width && Ri.fontScale <= 1.3f
    val progressInIsland = if (showBay) index.toFloat() / (total - 1).coerceAtLeast(1) else null
    val hidden = review && !answer
    val startLabel = if (locale.language == "en") "Start listening" else label(R.string.lib_listen)
    if (startListeningOffered && "walk" in activities) PrimaryButton(startLabel, {
        walk(index)
        onStartListening()
    }, Modifier.fillMaxWidth())
    IslandPostcard(progressInIsland, arrive = false) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 136.dp).pointerInput(island.key) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        lastInput[0] = android.os.SystemClock.elapsedRealtime()
                    }
                }
            }.padding(Space.card),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.md, Alignment.CenterVertically),
        ) {
            if (hidden) {
                ReadingOtter(Modifier.size(72.dp))
<<<<<<< HEAD
                Text(line.forms[translation]?.text ?: line.forms.getValue("text").text, fontSize = (26 * display.englishScale / 100f).sp)
||||||| 5d0509b
                Text(line.forms[translation]?.text ?: line.forms.getValue("text").text, fontSize = 26.sp)
=======
                val meaningForm = line.forms[translation]
                val question = meaningForm ?: line.forms.getValue("text")
                val questionSize = if (!japanese && meaningForm != null) chosenMeaningSize ?: 26 else 26
                StudyText(question.text, question.language, size = questionSize.sp, align = TextAlign.Center)
>>>>>>> pr108
                if (total == 1) PrimaryButton(label(R.string.lib_show), ::revealAnswer, Modifier.fillMaxWidth())
            } else {
                forms("line")
                if (review) FlowRow(
                    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm),
                    verticalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    SecondaryButton(label(R.string.lib_again), { grade(false) }, Modifier.weight(1f), enabled = progress != null)
                    PrimaryButton(label(R.string.lib_known), { grade(true) }, Modifier.weight(1f), enabled = progress != null)
                }
            }
        }
    }
    val playing = speaking.cue != null && !speaking.paused
    val audio = if (hidden || "walk" !in activities) null else label(when {
        speaking.cue == null -> R.string.lib_listen
        speaking.paused -> R.string.lib_resume
        else -> R.string.lib_pause
    })
    if (total > 1 || audio != null) RiCard {
        StudyTransport(index, total, audio, playing, ::move, reveal = if (hidden) ::revealAnswer else null, review = review) {
            when {
                speaking.cue == null -> walk(index)
                speaking.paused -> StudySpeech.current?.play()
                else -> StudySpeech.current?.pause()
            }
        }
        if (speaking.duration > 0) SliderRow(
            label(R.string.lib_listen), speaking.position / 100, 0..(speaking.duration / 100).coerceAtLeast(1), 1,
            { "${it / 10.0} s" }, live = false, buttonStep = 10,
        ) { StudySpeech.current?.seek(it * 100) }
        if (audio != null) StudySpeed(speed, locale) {
            speed = it
            prefs.edit { putFloat(settingKey("speed"), it) }
            StudySpeech.speed = it
            StudySpeech.current?.rate(it)
        }
    }
    speaking.missing?.let { Text(label(R.string.lib_voice) + " · " + languageName(it, locale)) }
    FlowRow(
        Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        if ("review" in activities && progress != null) {
            val reviewLabel = label(R.string.lib_review)
            val action = if (review) label(R.string.lib_close) else reviewLabel
            val spoken = if (review) "$action · $reviewLabel" else "$action · ${island.name}"
            TonalButton(action, {
                StudySpeech.current?.finish()
                if (!review) index = schedule.next(requireNotNull(progress), today(), -1)
                review = !review
            }, Modifier.weight(1f), spoken = spoken)
        }
        SecondaryButton("Explore sentence", {
            val activeCue = StudySpeech.state.value.cue
            resumeCue = activeCue?.takeIf { it.line == index && !StudySpeech.state.value.paused }?.let { "${it.line}|${it.form}|${it.speech.text}" }
            if (resumeCue != null) StudySpeech.current?.pause()
            detailsOpen = true
        }, Modifier.weight(1f))
        SecondaryButton(label(R.string.lib_display), { options = !options }, Modifier.weight(1f), selected = options)
    }
    if (detailsOpen) ReaderSentenceDetails(
        model, line, language, meaning, explanationCache, translationVisible = (!japanese || Ri.display.englishShown) && !hidden && enabled("linemeaning"),
        onAddExample = onAddExample, onFindWord = onFindWord,
    ) {
        detailsOpen = false
        val saved = resumeCue
        val current = StudySpeech.state.value
        val cue = current.cue?.let { "${it.line}|${it.form}|${it.speech.text}" }
        if (saved != null && current.paused && cue == saved) StudySpeech.current?.play()
        resumeCue = null
    }
    if (options) {
        val tracks = listOfNotNull(line.forms["text"], line.forms[translation]).filter { it.audio != null }.map { it.language }.toSet()
        StudyVoices(strings, setOf(line.forms.getValue("text").language, meaning).filter { it.isNotBlank() }.toSet(), tracks)
        val availableForms = line.forms.filterKeys { !it.startsWith("@") }
        if (availableForms.size > 1) Choices(
            availableForms.map { (key, form) -> key to if (key == "text") label(R.string.lib_original) else form.name },
            main,
            { key ->
                primary = key
                prefs.edit { putString(primaryKey, key) }
            },
        )
        SliderRow(label(R.string.lib_original), mainSize, originalSizes, 1, { "$it sp" }) {
            chosenMainSize = it
            prefs.edit { putInt(settingKey("mainSize"), it) }
        }
        if (availableForms.size > 1 || japanese && line.forms.size > 1) {
            SliderRow(label(R.string.lib_reading), aidSize, relatedSizes, 1, { "$it sp" }) {
                aidSize = it
                prefs.edit { putInt(settingKey("aidSize"), it) }
            }
        }
        if (!japanese && hasMeanings) {
            SliderRow("${label(R.string.lib_mean)} · $meaningName", chosenMeaningSize ?: aidSize, relatedSizes, 1, { "$it sp" }) {
                chosenMeaningSize = it
                prefs.edit { putInt(settingKey("meaningSize"), it) }
            }
        }
        toggle("highlight", label(R.string.lib_highlight))
        if (line.spans.size > 1) {
            toggle("spacing", label(R.string.lib_spacing))
            toggle("markers", label(R.string.lib_markers))
        }
        if (japanese && main == "text" && line.canShowRuby()) toggle("ruby", label(R.string.lib_ruby))
        val aids = line.forms.filterKeys { it != main && !it.startsWith('@') }
        for (area in listOf("line", "word", "sentence")) {
            val heading = label(when (area) {
                "word" -> R.string.lib_word
                "line" -> R.string.lib_line
                else -> R.string.lib_sentence
            })
            Heading(heading, style = MaterialTheme.typography.titleMedium)
            aids.forEach { (key, form) ->
                toggle(formKey(area, key), form.name, legacyAid(area, form), spoken = "$heading · ${form.name}")
            }
            if (translation in line.forms) {
                val title = "${label(R.string.lib_mean)} · $meaningName"
                toggle(area + "meaning", title, spoken = "$heading · $title")
            }
        }
    }
    inspect?.let { (key, at) ->
        val words = remember(line, key, translation) {
            line.spans.filter { span ->
                key in span && "text" in span &&
                    (translation in span || line.gloss(span, translation) != null || translation !in line.forms)
            }.sortedBy { it.getValue(key).first }
        }
        val selected = words.indexOfFirst { at in it.getValue(key) }
        val token = words.getOrNull(selected)
        val area = if (token == null) "sentence" else "word"
        val tapped = line.forms.getValue(key)
        val sample = token?.get(key)?.let { tapped.word(it) } ?: tapped
        WordSheet({ inspect = null }) {
            var reveal by remember(key, at) { mutableStateOf(false) }
            forms(area, token, reveal)
            if (token == null && words.isEmpty() && at >= 0) Text(label(R.string.lib_sentence))
            if (!enabled(area + "meaning") && !reveal && translation in line.forms) {
                SecondaryButton(label(R.string.lib_show), { reveal = true }, Modifier.fillMaxWidth())
            }
            if (words.isNotEmpty()) {
                // Keep the selector above the fixed actions, so a long translation grows upwards.
                SliderRow(
                    label(R.string.lib_word), selected + 1, 0..words.size, 1,
                    { if (it == 0) label(R.string.lib_sentence) else "$it / ${words.size}" },
                ) { position ->
                    inspect = key to (words.getOrNull(position - 1)?.getValue(key)?.first ?: -1)
                }
            }
            fun playSample() {
                val service = StudySpeech.current
                if (service == null) {
                    StudySpeech.pending = listOf(Cue(index, key, sample))
                    context.startForegroundService(Intent(context, StudySpeech::class.java))
                } else service.play(sample)
            }
            FlowRow(
                Modifier.fillMaxWidth().padding(top = Space.sm),
                maxItemsInEachRow = if (Ri.fontScale > 1.3f) 1 else 2,
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                QuietButton(label(R.string.lib_close), { inspect = null }, Modifier.weight(1f))
                PrimaryButton(
                    label(R.string.lib_listen) + " · " + languageName(sample.language, locale), ::playSample,
                    Modifier.weight(2f), Icons.AutoMirrored.Filled.VolumeUp,
                )
            }
        }
    }
}

@Composable
private fun ReaderSentenceDetails(
    model: AppModel?, line: StudyLine, studyLanguage: String, meaningLanguage: String,
    cache: SentenceExplanationCache, translationVisible: Boolean,
    onAddExample: (String, String) -> Unit, onFindWord: (String, List<String>) -> Unit, onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val source = line.forms["text"]?.text.orEmpty()
    val spans by produceState(emptyList<AnalysisSpan>(), source, studyLanguage, meaningLanguage) {
        value = emptyList()
        if (source.isNotBlank()) try {
            value = JapaneseAnalysisRuntime.analyze(context, source, studyLanguage, meaningLanguage)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            android.util.Log.e("ReaderSentenceDetails", "Local sentence analysis failed", failure)
        }
    }
    val notes by produceState(emptyList<com.elgansayer.shimasanpo.explain.JapaneseTeachingNote>(), studyLanguage) {
        value = if (studyLanguage.equals("ja", true)) runCatching { JapaneseAnalysisRuntime.teachingNotes(context) }.getOrDefault(emptyList()) else emptyList()
    }
    SentenceDetailsDialog(
        model = model, sentence = source, studyLanguage = studyLanguage, meaningLanguage = meaningLanguage,
        suppliedMeaning = line.forms["@${meaningLanguage.lowercase()}"]?.text,
        spans = spans, notes = notes, cache = cache, translationVisible = translationVisible,
        onMeaningEdited = {}, onAddExample = onAddExample,
        onFindOccurrences = { span -> onFindWord(studyLanguage, listOf(span.base, span.text).distinct()) }, onDismiss = onDismiss,
        editableMeaning = false,
        onAddWordExample = { _, example, exampleMeaning ->
            onAddExample(example, exampleMeaning.takeIf { meaningLanguage.equals("en", true) }.orEmpty())
        },
    )
}
