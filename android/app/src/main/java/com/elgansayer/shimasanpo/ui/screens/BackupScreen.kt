package com.elgansayer.shimasanpo.ui.screens

import com.elgansayer.shimasanpo.ui.RiDialog
import com.elgansayer.shimasanpo.ui.lesson.EqualButtons
import androidx.compose.runtime.saveable.rememberSaveable
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.core.backup.BackupException
import com.elgansayer.shimasanpo.core.backup.BackupFile
import com.elgansayer.shimasanpo.core.interop.IslandPack
import com.elgansayer.shimasanpo.core.time.Days
import com.elgansayer.shimasanpo.data.BackupManager
import com.elgansayer.shimasanpo.playback.Cmd
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.ConfirmDialog
import com.elgansayer.shimasanpo.ui.DangerButton
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Radius
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.Page
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun BackupScreen(model: AppModel, onBack: () -> Unit) {
    val ready by model.ready.collectAsStateWithLifecycle()
    val r = ready ?: return
    val learner by model.learner.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val manager = remember(r) { BackupManager(context.applicationContext, r, model.graph.prefs, model.graph.clock) }
    val scope = rememberCoroutineScope()
    val t = Ri.c
    var staged by remember { mutableStateOf<BackupManager.Staged?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmDeleteLocals by remember { mutableStateOf(false) }
    var locals by remember { mutableStateOf(manager.localBackups()) }

    fun run(block: suspend () -> Unit) {
        busy = true; error = null
        scope.launch {
            try { block() } catch (e: BackupException) { error = e.message } catch (e: Exception) { error = BackupFile.UNREADABLE }
            busy = false
            locals = manager.localBackups()
        }
    }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) run { staged = manager.stage(uri, displayName(context, uri)) }
    }
    val saveWeb = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) run { manager.exportWeb(uri); model.toast("Website backup saved.") }
    }
    val saveNative = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) run { manager.exportNative(uri); model.toast("Android backup saved.") }
    }
    val pickPack = rememberPackPicker(model)
    var exporting by rememberSaveable { mutableStateOf(false) }
    val saveRecovery = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) run { manager.exportRecovery(uri); model.toast("Saved data exported.") }
    }

    Page("Backup & restore", onBack) {

        if (r.repo.recoveryRaw != null) {
            BackupCard(
                "Your saved data needs attention",
                "Stored progress did not pass validation, so the app opened safely without changing it. Export it to keep a copy, then import a backup or reset.",
                highlighted = true, alert = true,
            ) {
                SecondaryButton("Export the saved data", { saveRecovery.launch("Shima-Sanpo-recovery.json") })
            }
        }

        error?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = t.danger, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }

        val st = staged
        if (st != null) {
            BackupCard("Check before importing", st.label + if (st.isNative) " · Android backup" else " · website backup", highlighted = true) {
                val p = st.preview
                Column {
                    listOf(
                        "Personal islands" to p.customIslands, "Personal sentences" to p.customSentences, "Progress records" to p.records,
                        "Known lines" to p.knownLines, "Favourites" to p.favorites, "Days of activity" to p.activityDays,
                        "Finished mock exams" to p.examsFinished, "Kanji records" to p.kanjiRecords, "Vocabulary entries" to p.dictionaryWords,
                    ).forEach { (k, v) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = Space.xs)) {
                            Text(k, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = t.textSecondary)
                            Text("$v", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                        }
                    }
                }
                Text(
                    "Bookmark: " + (p.bookmarkLineId?.let { id -> r.content.builtinSentence(id)?.english ?: id } ?: "none") + if (p.bookmarkDone) " (end of playlist)" else "",
                    style = MaterialTheme.typography.bodyLarge, color = t.textSecondary,
                )
                p.savedAt?.let { Text("Saved ${savedOn(it)}", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary) }
                (p.warnings + p.unsupported).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = t.warning) }
                p.webVoiceToMap?.let { Text("• The website used the voice \"$it\". Choose offline voices on this phone in Voices.", style = MaterialTheme.typography.bodyMedium, color = t.warning) }
                Text("This replaces your progress, personal islands, favourites and settings with those in the file. Personal islands that are not in the file are removed. A safety backup is saved first.", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    PrimaryButton("Import", {
                        run {
                            val safety = manager.commit(st)
                            staged = null
                            model.player.send(Cmd.RELOAD)
                            model.toast("Imported. Safety backup: ${safety.name}")
                        }
                    }, enabled = !busy)
                    SecondaryButton("Cancel", { staged = null })
                }
            }
        }

        BackupCard("Import a backup", "Choose Renshuu-Islands-backup.json from the website, or an Android backup. The file is only read.") {
            PrimaryButton("Choose a file", { pick.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) }, icon = Icons.Filled.Upload, enabled = !busy)
        }
        BackupCard("Export", "The website backup opens in the Shima Sanpo website. The Android backup also keeps this app's preferences. API keys are never included.") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                SecondaryButton("Website backup", { saveWeb.launch(BackupFile.WEB_FILE_NAME) }, icon = Icons.Filled.Download)
                SecondaryButton("Android backup", { saveNative.launch("Shima-Sanpo-backup.json") }, icon = Icons.Filled.Download)
            }
        }
        BackupCard("Safety backups on this phone", if (locals.isEmpty()) "None yet. One is made before every import or reset." else null) {
            if (locals.isNotEmpty()) Column {
                locals.forEachIndexed { i, f ->
                    if (i > 0) HorizontalDivider(color = t.borderSubtle)
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(f.name.removeSuffix(".json"), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                        QuietButton("Restore", { run { staged = manager.stageFile(f) } }, spoken = "Restore ${f.name.removeSuffix(".json")}")
                    }
                }
            }
            if (locals.isNotEmpty()) DangerButton("Delete safety backups", { confirmDeleteLocals = true })
        }
        BackupCard(
            "Islands",
            "Move your islands to another phone, the website, KanaPanel or Anki. Importing adds or updates islands and never removes any.",
        ) {
            EqualButtons {
                SecondaryButton("Import islands", pickPack, icon = Icons.Filled.Upload)
                SecondaryButton("Export islands", { exporting = true }, icon = Icons.Filled.Download, enabled = learner.customSentences.isNotEmpty())
            }
        }
        BackupCard("Start again", RESETS) {
            DangerButton("Reset this app…", { confirmReset = true })
        }
    }

    if (exporting) IslandExportDialog(model, null) { exporting = false }

    if (confirmDeleteLocals) {
        ConfirmDialog(
            title = "Delete safety backups?",
            body = "This deletes ${locals.size} safety backup${if (locals.size == 1) "" else "s"} from this phone. They cannot be restored afterwards. Your current progress stays.",
            confirm = "Delete",
            onConfirm = {
                manager.deleteLocalBackups()
                locals = manager.localBackups()
                model.toast("Safety backups deleted.")
            },
            onDismiss = { confirmDeleteLocals = false },
        )
    }

    if (confirmReset) {
        // ConfirmDialog has no room for the typed check, so this keeps its own dialog in the same style.
        var typed by remember { mutableStateOf("") }
        RiDialog(
            onDismiss = { confirmReset = false },
            title = "Reset all progress?",
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    Text(
                        "$RESETS Type RESET to confirm.",
                        style = MaterialTheme.typography.bodyLarge, color = t.textSecondary,
                    )
                    OutlinedTextField(typed, { typed = it }, Modifier.fillMaxWidth(), label = { Text("Type RESET") }, singleLine = true)
                }
            },
            confirmButton = {
                DangerButton("Reset", {
                    confirmReset = false
                    run { val f = manager.reset(); model.player.send(Cmd.RELOAD); model.toast("Reset. Safety backup: ${f.name}") }
                }, enabled = typed.trim() == "RESET")
            },
            dismissButton = { QuietButton("Cancel", { confirmReset = false }) },
        )
    }
}

/** A card with a title, an optional line about it and its actions, evenly spaced. [alert] marks a problem. */
@Composable
private fun BackupCard(title: String, body: String?, highlighted: Boolean = false, alert: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val t = Ri.c
    RiCard(highlighted = highlighted) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (alert) {
                        Icon(Icons.Filled.ErrorOutline, null, Modifier.size(24.dp), tint = t.danger)
                        Spacer(Modifier.width(Space.sm))
                    }
                    Heading(title, style = MaterialTheme.typography.titleMedium)
                }
                if (body != null) Text(body, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
            }
            content()
        }
    }
}

/** What a reset does, said the same way on the card and in the question. */
private const val RESETS = "Deletes your progress, personal islands, favourites, lesson settings and voice recordings from this phone, and any online voice or AI keys and consent. " +
    "Colours, text display, voices and the reminder stay as they are. A safety backup of your progress is saved first."

/** The time stored in a backup, as this phone writes dates; the text itself when it is not a time. */
private fun savedOn(iso: String): String = runCatching {
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withZone(ZoneId.systemDefault()).format(Instant.parse(iso))
}.getOrDefault(iso)

private fun displayName(context: android.content.Context, uri: Uri): String =
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull() ?: uri.lastPathSegment ?: "backup"

