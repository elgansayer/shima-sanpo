package com.elgansayer.shimasanpo.ui.screens

import com.elgansayer.shimasanpo.ui.RiDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.PresetSlider
import com.elgansayer.shimasanpo.ui.SpeedSlider
import com.elgansayer.shimasanpo.ui.theme.Radius
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.elgansayer.shimasanpo.PracticeOptions
import com.elgansayer.shimasanpo.RememberedAppearanceSection
import com.elgansayer.shimasanpo.R
import com.elgansayer.shimasanpo.languageName
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.BuildConfig
import com.elgansayer.shimasanpo.data.NativeSettings
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.core.time.ReminderTime
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.Kicker
import com.elgansayer.shimasanpo.ui.LinkRow
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.Toggle
import com.elgansayer.shimasanpo.ui.WebPages
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.withCourse
import com.elgansayer.shimasanpo.ui.withSetting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonPrimitive
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.theme.ThemeMode
import kotlinx.serialization.json.booleanOrNull
import com.elgansayer.shimasanpo.ui.Page

/** Native: the optional daily practice reminder. */
@Composable
internal fun ReminderCard(model: AppModel) {
    val native by model.native.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    fun change(f: (com.elgansayer.shimasanpo.data.NativeSettings) -> com.elgansayer.shimasanpo.data.NativeSettings) {
        // The app scope, so leaving the screen cannot drop the save between it and the alarm.
        model.graph.scope.launch {
            model.graph.prefs.update(f)
            com.elgansayer.shimasanpo.notify.Reminders.scheduleDaily(context, model.graph.prefs.current())
        }
    }
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) model.toast("Notifications are off for Shima Sanpo, so the reminder cannot show. You can allow them in Android settings.")
    }
    RiCard {
        Heading(stringResource(R.string.lib_daily_reminder), style = MaterialTheme.typography.titleMedium)
        Toggle(stringResource(R.string.lib_remind), native.reminderOn) { on ->
            if (on && android.os.Build.VERSION.SDK_INT >= 33 && !com.elgansayer.shimasanpo.notify.Reminders.canNotify(context)) {
                permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
            change { it.copy(reminderOn = on) }
        }
        if (native.reminderOn) {
            PresetSlider(stringResource(R.string.lib_reminder_time), native.reminderMinute, ReminderTime.CHOICES, ReminderTime::label) { m ->
                change { it.copy(reminderMinute = m) }
            }
        }
    }
}

/** A titled group of settings or links. */
@Composable
internal fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = Space.md), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, color = Ri.c.primary)
        content()
    }
}

/** Links in one card, divided by hairlines. */
@Composable
internal fun LinkCard(content: @Composable () -> Unit) {
    RiCard(padding = 0.dp) { content() }
}

@Composable
private fun FieldLabel(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge, color = Ri.c.textPrimary, fontWeight = FontWeight.Medium)

/** The Settings tab: one row for each group of settings, with what is chosen now. */
@Composable
fun SettingsScreen(model: AppModel, open: (String) -> Unit, changeLanguage: () -> Unit) {
    val s by model.learner.collectAsStateWithLifecycle()
    val native by model.native.collectAsStateWithLifecycle()
    val t = Ri.c
    val ui = LocalResources.current.configuration.locales[0]
    Page(stringResource(R.string.lib_settings)) {
        com.elgansayer.shimasanpo.ui.IslandPostcard(0f, arrive = false) {
            LinkRow(
                stringResource(R.string.lib_change_language), languageName("ja", ui),
                Icons.Filled.Translate, t.blue, onClick = changeLanguage,
            )
            HorizontalDivider(color = t.borderSubtle)
            LinkRow(stringResource(R.string.lib_ui), languageName(ui.toLanguageTag(), ui), Icons.Filled.Translate, t.green) {
                open("settings/menu-language")
            }
        }
        RememberedAppearanceSection("course-appearance", stringResource(R.string.lib_reading_appearance), initiallyOpen = true) {
            LinkCard {
                LinkRow(DisplayGroup.TEXT.title, displaySummary(DisplayGroup.TEXT, s, native), Icons.Filled.FormatSize, t.green) { open("settings/text") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow(DisplayGroup.JAPANESE.title, displaySummary(DisplayGroup.JAPANESE, s, native), Icons.Filled.Translate, t.blue) { open("settings/japanese") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow(DisplayGroup.COLOURS.title, displaySummary(DisplayGroup.COLOURS, s, native), Icons.Filled.Palette, t.violet) { open("settings/colours") }
            }
        }
        RememberedAppearanceSection("course-practice", stringResource(R.string.lib_practice), initiallyOpen = true) {
            LinkCard {
                LinkRow(
                    "Practice and reminders",
                    if (native.reminderOn) "Reminder at " + ReminderTime.label(native.reminderMinute) else "No reminder",
                    Icons.Filled.School, t.amber,
                ) { open("settings/practice") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow("Playback routine", null, Icons.Filled.Tune, t.green) { open("routine") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow("AI and translation", null, Icons.Filled.AutoAwesome, t.pink) { open("ai") }
            }
        }
        RememberedAppearanceSection("course-voices", stringResource(R.string.lib_playback_voices), initiallyOpen = true) {
            LinkCard {
                LinkRow("Speed and playback", "Japanese at ${(s.settingNumber("speed") * 100).roundToInt()}%", Icons.Filled.Speed, t.blue) { open("settings/audio") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow("Offline voices", null, Icons.Filled.RecordVoiceOver, t.violet) { open("voices") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow("Online voices (optional)", null, Icons.Filled.Cloud, t.amber) { open("providers") }
            }
        }
        RememberedAppearanceSection("course-offline", stringResource(R.string.lib_offline_downloads), initiallyOpen = true) {
            LinkCard {
                LinkRow("Offline downloads", null, Icons.Filled.DownloadForOffline, t.green) { open("offline") }
            }
        }
        RememberedAppearanceSection("course-data", stringResource(R.string.lib_your_data), initiallyOpen = true) {
            LinkCard {
                LinkRow("Backup & restore", null, Icons.Filled.Backup, t.blue) { open("backup") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow(stringResource(R.string.lib_backup), null, Icons.Filled.Backup, t.green) { open("settings/library-data") }
                HorizontalDivider(color = t.borderSubtle)
                PrivacyRow(model)
                HorizontalDivider(color = t.borderSubtle)
                LinkRow("About", "Version ${BuildConfig.VERSION_NAME}", Icons.Filled.Info, t.amber) { open("settings/about") }
            }
        }
    }
}

@Composable
private fun PrivacyRow(model: AppModel) {
    val context = LocalContext.current
    LinkRow("Privacy policy", null, Icons.Filled.PrivacyTip, Ri.c.violet) {
        if (!WebPages.open(context, WebPages.PRIVACY)) model.toast("No browser was found. The privacy policy is at ${WebPages.PRIVACY}")
    }
}

/** Settings, Practice and reminders. */
@Composable
fun PracticeSettingsScreen(model: AppModel, onBack: () -> Unit, openLessons: () -> Unit) {
    val s by model.learner.collectAsStateWithLifecycle()
    val native by model.native.collectAsStateWithLifecycle()
    Page("Practice and reminders", onBack) {
        ReminderCard(model)
        RememberedAppearanceSection("course-practice-prefs", "Practice preferences", initiallyOpen = true) {
            PracticeOptions(native.practice, japanese = true) { profile ->
                model.native { it.copy(practice = profile) }
                model.update { state ->
                    val level = profile.level.uppercase()
                    state.withSetting("minutesGoal", profile.minutes.toString())
                        .withSetting("levelFilter", level.takeIf { it in setOf("N5", "N4", "N3", "N2") } ?: "all")
                }
            }
        }
        OptionCard("Practice rounds") {
            Toggle("Play Japanese after answers", s.settingBool("autoAudio")) { on -> model.update { it.withSetting("autoAudio", on) } }
            PresetSlider(
                "Questions per round", s.settingString("practiceRound").ifEmpty { "2" },
                listOf("2", "5", "10", "continuous"), { if (it == "continuous") "Continuous" else it },
            ) { v ->
                model.update { it.withSetting("practiceRound", v) }
            }
        }
        LinkCard { LinkRow("Island lessons", "Sentence set and session size", Icons.Filled.School, Ri.c.blue, openLessons) }
    }
}

/** Settings, Speed and playback: speaking speed, the lock screen and the audio cache. */
@Composable
fun AudioSettingsScreen(model: AppModel, onBack: () -> Unit) {
    val s by model.learner.collectAsStateWithLifecycle()
    val native by model.native.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var cacheBytes by remember { mutableLongStateOf(-1L) }
    LaunchedEffect(Unit) { cacheBytes = withContext(Dispatchers.IO) { model.graph.cache.sizeBytes() } }
    Page("Speed and playback", onBack) {
        OptionCard("Speech") {
            SpeedSlider(s.settingNumber("speed")) { v -> model.update { it.withSetting("speed", v) } }
        }
        OptionCard("Playback") {
            OptionChoice("Lock screen and notification", listOf("full" to "Show sentences", "private" to "Island and line only"), native.lockScreenText) { v -> model.native { it.copy(lockScreenText = v) } }
            Toggle("TalkBack phase cues", native.announcePhases) { on -> model.native { it.copy(announcePhases = on) } }
        }
        OptionCard(
            "Storage",
            "Audio cache · " + (if (cacheBytes < 0) "…" else "%.1f MB".format(cacheBytes / 1_048_576.0)) + " used",
        ) {
            PresetSlider("Cache limit", native.cacheCapMb, listOf(100, 300, 1000), { if (it == 1000) "1 GB" else "$it MB" }) { v ->
                scope.launch { model.graph.prefs.update { it.copy(cacheCapMb = v) }; withContext(Dispatchers.IO) { model.graph.cache.trim() } }
            }
            SecondaryButton("Clear audio cache", {
                scope.launch {
                    withContext(Dispatchers.IO) { model.graph.cache.clear() }
                    cacheBytes = withContext(Dispatchers.IO) { model.graph.cache.sizeBytes() }
                    model.toast("Audio cache cleared. Clips in use and offline downloads were kept.")
                }
            }, Modifier.fillMaxWidth())
        }
    }
}

/** Font licences shipped with the app: the name shown and the file under `assets/licences`. */
private class Licence(val name: String, val terms: String, val file: String)

private val LICENCES = listOf(
    Licence("BIZ UDPGothic", "Japanese font. SIL Open Font Licence", "biz-udpgothic.txt"),
    Licence("Atkinson Hyperlegible Next", "English font. SIL Open Font Licence", "atkinson-hyperlegible-next.txt"),
    Licence("Kuromoji and IPADIC", "Japanese dictionary. Apache and NAIST licences", "kuromoji.txt"),
)

/** Settings, About: version, what the course is, and the licences of what it is built with. */
@Composable
fun AboutScreen(model: AppModel, onBack: () -> Unit) {
    val context = LocalContext.current
    var licence by rememberSaveable { mutableStateOf<String?>(null) }
    Page("About", onBack) {
        OptionCard("Shima Sanpo ${BuildConfig.VERSION_NAME}") {
            Text("Works offline. No account, no tracking, no adverts. Online voices are off unless you turn them on.", style = MaterialTheme.typography.bodyLarge, color = Ri.c.textPrimary)
        }
        OptionCard("The course") {
            Text("Course levels N5 to N2 are practice bands for this course, not official JLPT results. Not affiliated with the Japan Foundation or JEES, which run the JLPT.", style = MaterialTheme.typography.bodyLarge, color = Ri.c.textPrimary)
            Text("Course content version ${BuildConfig.REFERENCE_COMMIT.take(10)}.", style = MaterialTheme.typography.bodyMedium, color = Ri.c.textSecondary)
        }
        Section("Fonts and dictionary") {
            LinkCard {
                LICENCES.forEachIndexed { i, l ->
                    if (i > 0) HorizontalDivider(color = Ri.c.borderSubtle)
                    LinkRow(l.name, l.terms, Icons.Filled.TextFields, Ri.c.blue) { licence = l.file }
                }
            }
        }
        LinkCard { PrivacyRow(model) }
    }
    licence?.let { file ->
        val text = remember(file) { runCatching { context.assets.open("licences/$file").bufferedReader().use { it.readText() } }.getOrDefault("This licence could not be opened.") }
        RiDialog(
            onDismiss = { licence = null },
            title = LICENCES.first { it.file == file }.name,
            text = { Text(text, Modifier.verticalScroll(rememberScrollState()), style = MaterialTheme.typography.bodyMedium, color = Ri.c.textPrimary) },
            confirmButton = { PrimaryButton("Close", { licence = null }) },
        )
    }
}
