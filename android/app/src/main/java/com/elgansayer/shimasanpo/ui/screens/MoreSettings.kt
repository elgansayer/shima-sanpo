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
import com.elgansayer.shimasanpo.ui.SpeedSlider
import com.elgansayer.shimasanpo.ui.theme.Radius
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.BuildConfig
import com.elgansayer.shimasanpo.data.NativeSettings
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Choices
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
private fun ReminderCard(model: AppModel) {
    val native by model.native.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val t = Ri.c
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
        Heading("Daily reminder", style = MaterialTheme.typography.titleMedium)
        Toggle("Remind me to practise", native.reminderOn) { on ->
            if (on && android.os.Build.VERSION.SDK_INT >= 33 && !com.elgansayer.shimasanpo.notify.Reminders.canNotify(context)) {
                permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
            change { it.copy(reminderOn = on) }
        }
        if (native.reminderOn) {
            Choices(
                com.elgansayer.shimasanpo.core.time.ReminderTime.CHOICES.map { it to com.elgansayer.shimasanpo.core.time.ReminderTime.label(it) },
                native.reminderMinute, { m -> change { it.copy(reminderMinute = m) } },
            )
        }
        Text("One notification a day at the time you choose. A fixed time, such as before bed, makes the habit easier. It may arrive a few minutes late.", style = MaterialTheme.typography.bodySmall, color = t.textSecondary)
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
fun SettingsScreen(model: AppModel, open: (String) -> Unit) {
    val s by model.learner.collectAsStateWithLifecycle()
    val native by model.native.collectAsStateWithLifecycle()
    val t = Ri.c
    Page("Settings") {
        Section("Look") {
            LinkCard {
                LinkRow(DisplayGroup.TEXT.title, displaySummary(DisplayGroup.TEXT, s, native), Icons.Filled.FormatSize, t.green) { open("settings/text") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow(DisplayGroup.JAPANESE.title, displaySummary(DisplayGroup.JAPANESE, s, native), Icons.Filled.Translate, t.blue) { open("settings/japanese") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow(DisplayGroup.COLOURS.title, displaySummary(DisplayGroup.COLOURS, s, native), Icons.Filled.Palette, t.violet) { open("settings/colours") }
            }
        }
        Section("Learning") {
            LinkCard {
                LinkRow(
                    "Practice and reminders",
                    if (native.reminderOn) "Reminder at " + com.elgansayer.shimasanpo.core.time.ReminderTime.label(native.reminderMinute) else "No reminder",
                    Icons.Filled.School, t.amber,
                ) { open("settings/practice") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow("Playback routine", "Repeats, pauses, answer time and route", Icons.Filled.Tune, t.green) { open("routine") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow("AI and translation", "Translator, Coach, Lab and microphone", Icons.Filled.AutoAwesome, t.pink) { open("ai") }
            }
        }
        Section("Sound") {
            LinkCard {
                LinkRow("Speed and playback", "Japanese at ${(s.settingNumber("speed") * 100).roundToInt()}%, lock screen, storage", Icons.Filled.Speed, t.blue) { open("settings/audio") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow("Offline voices", "Japanese and English voices on this phone", Icons.Filled.RecordVoiceOver, t.violet) { open("voices") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow("Online voices (optional)", "Only with your consent and your own key", Icons.Filled.Cloud, t.amber) { open("providers") }
                HorizontalDivider(color = t.borderSubtle)
                LinkRow("Offline downloads", "Audio for whole levels, without the internet", Icons.Filled.DownloadForOffline, t.green) { open("offline") }
            }
        }
        Section("Your data") {
            LinkCard {
                LinkRow("Backup & restore", "Backups, islands in and out, reset", Icons.Filled.Backup, t.blue) { open("backup") }
                HorizontalDivider(color = t.borderSubtle)
                PrivacyRow(model)
                HorizontalDivider(color = t.borderSubtle)
                LinkRow("About", "Version ${BuildConfig.VERSION_NAME}, course and licences", Icons.Filled.Info, t.amber) { open("settings/about") }
            }
        }
    }
}

@Composable
private fun PrivacyRow(model: AppModel) {
    val context = LocalContext.current
    LinkRow("Privacy policy", "What stays on this phone and what is sent", Icons.Filled.PrivacyTip, Ri.c.violet) {
        if (!WebPages.open(context, WebPages.PRIVACY)) model.toast("No browser was found. The privacy policy is at ${WebPages.PRIVACY}")
    }
}

/** Settings, Practice and reminders. */
@Composable
fun PracticeSettingsScreen(model: AppModel, onBack: () -> Unit) {
    val s by model.learner.collectAsStateWithLifecycle()
    Page("Practice and reminders", onBack) {
        ReminderCard(model)
        OptionCard("Practice rounds") {
            Toggle("Play the Japanese after answering", s.settingBool("autoAudio")) { on -> model.update { it.withSetting("autoAudio", on) } }
            Toggle("Listen only", s.settingBool("inputOnly"), help = "Hides recording and repeating aloud.") { on -> model.update { it.withSetting("inputOnly", on) } }
            OptionChoice("Questions in a round", listOf("2" to "2", "5" to "5", "10" to "10", "continuous" to "Continuous"), s.settingString("practiceRound").ifEmpty { "2" }) { v ->
                model.update { it.withSetting("practiceRound", v) }
            }
        }
        com.elgansayer.shimasanpo.ui.lesson.LessonSettingsSection(model)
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
        OptionCard("Playback", "Playback continues with the screen off. The app never keeps the screen awake.") {
            OptionChoice("Lock screen and notification", listOf("full" to "Show sentences", "private" to "Island and line only"), native.lockScreenText) { v -> model.native { it.copy(lockScreenText = v) } }
            Toggle("Announce each phase to TalkBack", native.announcePhases, help = "Reads “Japanese”, “Your turn” and so on in the Player.") { on -> model.native { it.copy(announcePhases = on) } }
        }
        OptionCard(
            "Storage",
            "Spoken audio is kept so lines replay instantly: " + (if (cacheBytes < 0) "…" else "%.1f MB".format(cacheBytes / 1_048_576.0)) + " used. Offline downloads are separate.",
        ) {
            OptionChoice("Limit", listOf(100 to "100 MB", 300 to "300 MB", 1000 to "1 GB"), native.cacheCapMb) { v ->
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
