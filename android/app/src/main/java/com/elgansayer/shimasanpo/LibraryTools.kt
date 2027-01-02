package com.elgansayer.shimasanpo

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Translate
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.data.NativeSettings
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.IslandPostcard
import com.elgansayer.shimasanpo.ui.LinkRow
import com.elgansayer.shimasanpo.ui.Meter
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.SliderRow
import com.elgansayer.shimasanpo.ui.WebPages
import com.elgansayer.shimasanpo.ui.ai.AiHelperSetup
import com.elgansayer.shimasanpo.ui.ai.rememberAiConnection
import com.elgansayer.shimasanpo.ui.screens.ColourOptions
import com.elgansayer.shimasanpo.ui.screens.LinkCard
import com.elgansayer.shimasanpo.ui.screens.OptionCard
import com.elgansayer.shimasanpo.ui.screens.OptionChoice
import com.elgansayer.shimasanpo.ui.screens.ReminderCard
import com.elgansayer.shimasanpo.ui.screens.ReduceMotionOption
import com.elgansayer.shimasanpo.ui.Toggle
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.elgansayer.shimasanpo.core.interop.StudyPack
import com.elgansayer.shimasanpo.core.interop.StudyReviews
import com.elgansayer.shimasanpo.core.progress.ProgressRecord
import com.elgansayer.shimasanpo.core.time.Days
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.words.StudyText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

internal val LibraryTool.title: Int get() = when (this) {
    LibraryTool.Reading -> R.string.lib_reading_appearance
    LibraryTool.Playback -> R.string.lib_playback_voices
    LibraryTool.Practice -> R.string.lib_practice
    LibraryTool.Downloads -> R.string.lib_offline_downloads
    LibraryTool.Data -> R.string.lib_your_data
    LibraryTool.Ai -> R.string.lib_ai_translation
}

internal fun readerPreference(language: String, name: String) = "reader/$language/$name"

internal enum class LibraryPlayback(val key: String, val title: Int) {
    Bilingual("bilingual", R.string.lib_study_then_meaning),
    Original("original", R.string.lib_original_only),
    MeaningFirst("meaning-first", R.string.lib_meaning_then_study);

    fun forms(meaningForm: String) = when (this) {
        Bilingual -> listOf("text", meaningForm)
        Original -> listOf("text")
        MeaningFirst -> listOf(meaningForm, "text")
    }

    companion object {
        fun read(value: String?) = entries.firstOrNull { it.key == value } ?: Bilingual
    }
}

@Composable
internal fun LibrarySettings(
    learning: String, meaning: String, ui: Locale, model: AppModel?,
    change: (LanguageTarget) -> Unit, open: (LibraryTool) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = Space.xl),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        IslandPostcard(0f, arrive = false) {
            LinkRow(stringResource(R.string.lib_learn), languageName(learning, ui), Icons.AutoMirrored.Filled.MenuBook, Ri.c.blue) {
                change(LanguageTarget.Learning)
            }
            HorizontalDivider(color = Ri.c.borderSubtle)
            LinkRow(stringResource(R.string.lib_mean), languageName(meaning, ui), Icons.Filled.Translate, Ri.c.violet) {
                change(LanguageTarget.Meanings)
            }
            HorizontalDivider(color = Ri.c.borderSubtle)
            LinkRow(stringResource(R.string.lib_ui), languageName(ui.toLanguageTag(), ui), Icons.Filled.Language, Ri.c.green) {
                change(LanguageTarget.Interface)
            }
        }
        LinkCard {
            LinkRow(stringResource(LibraryTool.Reading.title), null, Icons.Filled.FormatSize, Ri.c.green) { open(LibraryTool.Reading) }
            HorizontalDivider(color = Ri.c.borderSubtle)
            LinkRow(stringResource(LibraryTool.Playback.title), null, Icons.Filled.Headphones, Ri.c.violet) { open(LibraryTool.Playback) }
            if (model != null) {
                HorizontalDivider(color = Ri.c.borderSubtle)
                LinkRow(stringResource(LibraryTool.Practice.title), null, Icons.Filled.School, Ri.c.amber) { open(LibraryTool.Practice) }
                HorizontalDivider(color = Ri.c.borderSubtle)
                LinkRow(stringResource(LibraryTool.Ai.title), null, Icons.Filled.AutoAwesome, Ri.c.pink) { open(LibraryTool.Ai) }
            }
        }
        LinkCard {
            LinkRow(stringResource(LibraryTool.Downloads.title), null, Icons.Filled.DownloadForOffline, Ri.c.blue) { open(LibraryTool.Downloads) }
            HorizontalDivider(color = Ri.c.borderSubtle)
            LinkRow(stringResource(LibraryTool.Data.title), null, Icons.Filled.Backup, Ri.c.green) { open(LibraryTool.Data) }
        }
    }
}

@Composable
internal fun LibrarySettingsDetail(
    tool: LibraryTool, learning: String, meaning: String, ui: Locale, strings: Context,
    packs: List<StudyPack>, model: AppModel?, entries: List<LibraryEntry>,
    hasCourses: Boolean, find: () -> Unit, load: () -> Unit, backup: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("study", Context.MODE_PRIVATE) }
    val languageTags = remember(learning, packs) {
        (listOf(learning) + packs.flatMap { pack ->
            pack.islands.flatMap { island -> island.items.map { it.forms.getValue("text").language } }
        }).distinct()
    }
    fun key(name: String) = readerPreference(learning, name)
    fun boolean(name: String, value: Boolean) {
        prefs.edit { languageTags.forEach { putBoolean(readerPreference(it, name), value) } }
    }
<<<<<<< HEAD
||||||| 5d0509b
    val last = remember(learning, packs) {
        packs.asSequence().flatMap { it.islands.asSequence() }.flatMap { it.items.asSequence() }
            .firstOrNull()?.forms?.get("text")?.text
    }
=======
    val sample = remember(learning, packs) {
        packs.asSequence().flatMap { it.islands.asSequence() }.flatMap { it.items.asSequence() }
            .firstOrNull { studyLanguageMatches(it.forms.getValue("text").language, learning) }
    }
>>>>>>> pr108
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = Space.xl),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        when (tool) {
            LibraryTool.Reading -> {
                val choices = remember(learning) { mutableStateMapOf<String, Boolean>() }
                val meaningShown = choices["meaning"] ?: prefs.getBoolean(
                    key("linemeaning"), !studyLanguageMatches(learning, "ja") || Ri.display.englishShown,
                )
                if (model != null) {
                    val native by model.native.collectAsStateWithLifecycle()
                    val learner by model.learner.collectAsStateWithLifecycle()
                    OptionCard(stringResource(R.string.lib_text_size)) {
                        val original = sample?.forms?.get("text")
                        StudyText(
                            original?.text ?: languageName(learning, Locale.forLanguageTag(learning)),
                            original?.language ?: learning,
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        if (meaningShown) sample?.forms?.get("@" + meaning.lowercase())?.let { form ->
                            StudyText(form.text, form.language, style = Ri.english, color = Ri.c.textSecondary)
                        }
                        SliderRow(stringResource(R.string.lib_text_size), native.textScale, NativeSettings.TEXT_SCALE, 5, { "$it%" }, live = false) { value ->
                            model.native { it.copy(textScale = value) }
                        }
                        DisplaySizeOptions(native.uiDensity) { value -> model.native { it.copy(uiDensity = value) } }
                        Toggle(stringResource(R.string.lib_bold), native.display.bold) { value ->
                            model.display { it.copy(bold = value) }
                        }
                        ReduceMotionOption(model)
                    }
<<<<<<< HEAD
                    var revealSizes by remember { mutableStateOf(false) }
                    PresetChoices(native, model::native) { revealSizes = true }
                    RememberedAppearanceSection("library-sizes", "Fine-tune sizes and spacing", reveal = revealSizes, onRevealed = { revealSizes = false }) {
                        SizeControls(native, model::native, includeFurigana = studyLanguageMatches(learning, "ja"))
                    }
                    RememberedAppearanceSection("library-theme", "Theme and colour", initiallyOpen = true) { ColourOptions(model, learner) }
                    RememberedAppearanceSection("library-layout", "Layout and navigation") { LayoutOptions(native, model::native) }
                    RememberedAppearanceSection("library-transfer", "Import or export appearance") { AppearanceTransfer(native) }
||||||| 5d0509b
                    ColourOptions(model, learner, sample = last?.take(4) ?: languageName(learning, ui).take(4), localize = true)
=======
                    ColourOptions(model, learner, sample = "Aa", localize = true)
>>>>>>> pr108
                }
                val aids = remember(packs) {
                    packs.asSequence().flatMap { it.islands.asSequence() }.flatMap { it.items.asSequence() }
                        .flatMap { it.forms.entries.asSequence() }
                        .filter { it.key != "text" && !it.key.startsWith('@') }
                        .distinctBy { it.key }.map { it.key to it.value.name }.toList()
                }
                OptionCard(stringResource(R.string.lib_reading)) {
                    Toggle(languageName(meaning, ui), meaningShown) {
                        choices["meaning"] = it
                        listOf("line", "word", "sentence").forEach { area -> boolean(area + "meaning", it) }
                    }
                    val highlight = choices["highlight"] ?: prefs.getBoolean(key("highlight"), true)
                    Toggle(stringResource(R.string.lib_highlight), highlight) {
                        choices["highlight"] = it
                        boolean("highlight", it)
                    }
                    aids.forEach { (form, name) ->
                        val shown = choices[form] ?: prefs.getBoolean(key("line/form/$form"), true)
                        Toggle(name, shown) {
                            choices[form] = it
                            listOf("line", "word", "sentence").forEach { area -> boolean("$area/form/$form", it) }
                        }
                    }
                }
            }
            LibraryTool.Playback -> {
                val tracks = remember(packs) {
                    packs.asSequence().flatMap { it.islands.asSequence() }.flatMap { it.items.asSequence() }
                        .flatMap { it.forms.values.asSequence() }.filter { it.audio != null }.map { it.language }.toSet()
                }
                var speed by remember(learning) { mutableFloatStateOf(prefs.getFloat(key("speed"), 1f)) }
                var order by remember(learning) { mutableStateOf(LibraryPlayback.read(prefs.getString(key("playback-order"), null))) }
                OptionCard(stringResource(R.string.lib_playback_voices)) {
                    StudySpeed(speed, ui) { value ->
                        speed = value
                        prefs.edit { languageTags.forEach { putFloat(readerPreference(it, "speed"), value) } }
                    }
                    OptionChoice(
                        stringResource(R.string.lib_routine),
                        LibraryPlayback.entries.map { it to stringResource(it.title) }, order,
                    ) { value ->
                        order = value
                        prefs.edit { languageTags.forEach { putString(readerPreference(it, "playback-order"), value.key) } }
                    }
                }
                OptionCard(stringResource(R.string.lib_offline_voices)) {
                    StudyVoices(strings, (languageTags + meaning).filter(String::isNotBlank).toSet(), tracks)
                }
            }
            LibraryTool.Practice -> {
                if (model != null) {
                    ReminderCard(model)
                    val native by model.native.collectAsStateWithLifecycle()
                    RememberedAppearanceSection("library-practice", "Practice preferences", initiallyOpen = true) {
                        PracticeOptions(native.practice, studyLanguageMatches(learning, "ja")) { profile ->
                            model.native { it.copy(practice = profile) }
                        }
                    }
                }
                var autoAudio by remember(learning) { mutableStateOf(prefs.getBoolean(key("review-audio"), false)) }
                OptionCard(stringResource(R.string.lib_review)) {
                    Toggle(stringResource(R.string.lib_review_audio), autoAudio) {
                        autoAudio = it
                        boolean("review-audio", it)
                    }
                }
            }
            LibraryTool.Downloads -> {
                val removable = entries.filter { it.remove != null }
                if (removable.isEmpty()) Text(stringResource(R.string.lib_no_islands), color = Ri.c.textSecondary)
                removable.forEach { item ->
                    LinkCard {
                        LinkRow(item.name, languageName(item.language, ui), Icons.AutoMirrored.Filled.MenuBook, Ri.c.green, item.open)
                        SecondaryButton(stringResource(R.string.lib_delete), requireNotNull(item.remove))
                    }
                }
                if (hasCourses) PrimaryButton(stringResource(R.string.lib_courses), find, Modifier.fillMaxWidth())
            }
            LibraryTool.Data -> {
                LinkCard {
                    LinkRow(stringResource(R.string.lib_backup), null, Icons.Filled.Backup, Ri.c.blue, backup)
                    HorizontalDivider(color = Ri.c.borderSubtle)
                    LinkRow(stringResource(R.string.lib_load), null, Icons.Filled.DownloadForOffline, Ri.c.green, load)
                }
                SecondaryButton(stringResource(R.string.lib_privacy), { WebPages.open(context, WebPages.PRIVACY) }, Modifier.fillMaxWidth())
                Text(stringResource(R.string.app_name) + " " + BuildConfig.VERSION_NAME, color = Ri.c.textSecondary)
            }
            LibraryTool.Ai -> if (model != null) AiHelperSetup(model, rememberAiConnection(model))
        }
    }
}

internal data class LibraryProgressTotals(val reviewed: Int, val due: Int)

internal fun libraryProgressTotals(
    packs: List<StudyPack>, learning: String, meaning: String,
    records: Map<String, ProgressRecord>, today: String,
): LibraryProgressTotals {
    val reviews = packs.asSequence().filter { studyLanguageMatches(learning, it.language) }
        .flatMap { it.islands.asSequence() }
        .flatMap { island ->
            val schedule = StudyReviews(island, meaning)
            island.items.indices.asSequence().map(schedule::key)
        }.distinct().mapNotNull(records::get)
    var reviewed = 0
    var due = 0
    for (record in reviews) {
        if (record.attempts > 0) reviewed++
        if (!record.parked && record.nextReview?.let { it <= today } == true) due++
    }
    return LibraryProgressTotals(reviewed, due)
}

@Composable
internal fun LibraryProgress(learning: String, meaning: String, ui: Locale, store: Library, packs: List<StudyPack>, minuteGoal: Int) {
    val totals by produceState<Result<LibraryProgressTotals>?>(null, packs, learning, meaning) {
        value = try {
            Result.success(withContext(Dispatchers.IO) {
                libraryProgressTotals(packs, learning, meaning, store.reviews(), Days.of(System.currentTimeMillis()))
            })
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = Space.xl),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        RiCard {
            Heading(languageName(learning, ui))
            Text(stringResource(R.string.lib_mean) + " · " + languageName(meaning, ui), color = Ri.c.textSecondary)
            val minutes = store.practiceSeconds(learning, Days.of(System.currentTimeMillis())) / 60
            if (minuteGoal > 0) {
                Text("$minutes of $minuteGoal minutes today")
                Meter((minutes.toFloat() / minuteGoal).coerceAtMost(1f))
            } else if (minutes > 0) Text("$minutes minutes today")
            val summary = totals
            when {
                summary == null -> Text(stringResource(R.string.lib_progress_loading))
                summary.isFailure -> Text(stringResource(R.string.lib_error), color = Ri.c.danger)
                else -> {
                    val counts = summary.getOrThrow()
                    Text(stringResource(R.string.lib_progress_reviewed, counts.reviewed))
                    Text(stringResource(R.string.lib_progress_due, counts.due))
                }
            }
        }
    }
}
