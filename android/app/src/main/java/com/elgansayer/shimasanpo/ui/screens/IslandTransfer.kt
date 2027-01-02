package com.elgansayer.shimasanpo.ui.screens

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed
import com.elgansayer.shimasanpo.BuildConfig
import com.elgansayer.shimasanpo.IslandPackRequest
import com.elgansayer.shimasanpo.core.audio.Wav
import com.elgansayer.shimasanpo.core.backup.BackupException
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.str
import com.elgansayer.shimasanpo.core.interop.IslandPack
import com.elgansayer.shimasanpo.core.playback.RenderRequest
import com.elgansayer.shimasanpo.core.time.Days
import com.elgansayer.shimasanpo.core.walk.ClipPlanner
import com.elgansayer.shimasanpo.core.walk.Section
import com.elgansayer.shimasanpo.data.BackupManager
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Choices
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiDialog
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.islandOf
import com.elgansayer.shimasanpo.ui.isParked
import com.elgansayer.shimasanpo.ui.linesOf
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.words.plural
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.io.OutputStream
import java.nio.file.Files

/** File types offered when picking an island pack: phones often label one as plain text or unknown. */
private val PACK_TYPES = arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")

/** Opens the phone's file picker; the chosen pack then shows in [IslandImportHost]. */
@Composable
fun rememberPackPicker(model: AppModel): () -> Unit {
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.incomingPack.value = IslandPackRequest(uri)
    }
    return { pick.launch(PACK_TYPES) }
}

/** One island a pack adds or changes. */
internal data class PackIsland(val id: String, val name: String, val lines: Int, val isNew: Boolean)

/** The islands that differ between [before] and [merge]: what an import would add or change. */
internal fun packChanges(before: UserState, merge: IslandPack.Merge): List<PackIsland> {
    val had = before.customIslands.associateBy { it.str("id") }
    val hadLines = before.customSentences.groupBy { it.str("islandId") }
    val lines = merge.customSentences.groupBy { it.str("islandId") }
    return merge.customIslands.mapNotNull { island ->
        val id = island.str("id") ?: return@mapNotNull null
        if (had[id] == island && hadLines[id].orEmpty() == lines[id].orEmpty()) null
        else PackIsland(id, island.str("name").orEmpty(), lines[id].orEmpty().size, id !in had)
    }
}

private sealed interface ImportStep {
    data object Reading : ImportStep
    data object Saving : ImportStep
    class Failed(val why: String, val retry: Check? = null) : ImportStep
    class Check(val pack: JsonObject, val changes: List<PackIsland>, val skipped: List<String>) : ImportStep
    class Done(val changes: List<PackIsland>, val headline: String) : ImportStep
}

/**
 * Shows an island pack that was picked, or sent here by another app, and adds it only once the
 * learner agrees. The file is untrusted: it is size-limited, checked and previewed first.
 */
@Composable
fun IslandImportHost(model: AppModel, openIsland: (String) -> Unit) {
    val incoming by model.incomingPack.collectAsStateWithLifecycle()
    val request = incoming ?: return
    val ready by model.ready.collectAsStateWithLifecycle()
    val r = ready ?: return
    val context = LocalContext.current.applicationContext
    var step by remember(request) { mutableStateOf<ImportStep>(ImportStep.Reading) }
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { if (step != ImportStep.Saving) model.incomingPack.compareAndSet(request, null) }
    val ids = r.content.contentIds
    fun merge(st: UserState, pack: JsonObject) = IslandPack.merge(pack, st.customIslands, st.customSentences, ids)
    LaunchedEffect(request) {
        step = try {
            val pack = BackupManager(context, r, model.graph.prefs, model.graph.clock).readPack(request.uri)
            withContext(Dispatchers.Default) {
                val now = model.learner.value
                val m = merge(now, pack)
                ImportStep.Check(pack, packChanges(now, m), m.skipped)
            }
        } catch (e: CancellationException) { throw e
        } catch (e: BackupException) { ImportStep.Failed(e.message ?: UNREADABLE)
        } catch (_: Exception) { ImportStep.Failed(UNREADABLE) }
    }
    fun import(at: ImportStep.Check) {
        step = ImportStep.Saving
        scope.launch {
            step = try {
                withContext(Dispatchers.Default) {
                    lateinit var outcome: ImportStep
                    // Preview and commit can see different state. Describe the merge actually saved.
                    r.repo.updateStored { current ->
                        val result = merge(current, at.pack)
                        val changes = packChanges(current, result)
                        if (changes.isEmpty()) {
                            outcome = ImportStep.Check(at.pack, changes, result.skipped)
                            current
                        } else {
                            outcome = ImportStep.Done(changes, IslandPack.headline(result))
                            current.copy(customIslands = result.customIslands, customSentences = result.customSentences)
                        }
                    }
                    outcome
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupException) {
                ImportStep.Failed(e.message ?: UNREADABLE)
            } catch (_: Exception) {
                val help = if (r.repo.recoveryRaw != null) "Saved data needs attention in Backup before changes can be saved."
                    else "Could not save the island pack. Try again."
                ImportStep.Failed(help, retry = at)
            }
        }
    }
    val t = Ri.c
    RiDialog(
        onDismiss = close,
        title = when (val at = step) {
            ImportStep.Reading -> "Reading the island pack"
            ImportStep.Saving -> "Saving the island pack"
            is ImportStep.Failed -> "Not imported"
            is ImportStep.Check -> if (at.changes.isEmpty()) "Nothing new" else "Import ${at.changes.size} ${plural(at.changes.size, "island", "islands")}?"
            is ImportStep.Done -> "Imported"
        },
        announce = true,
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                when (val at = step) {
                    ImportStep.Reading, ImportStep.Saving -> Text("One moment…", style = MaterialTheme.typography.bodyLarge)
                    is ImportStep.Failed -> Text(at.why, style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                    is ImportStep.Check -> {
                        if (at.changes.isEmpty()) Text("You already have everything in this pack.", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                        for (i in at.changes) Column(Modifier.semantics(mergeDescendants = true) {}) {
                            Text(i.name, style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                            Text("${if (i.isNew) "New" else "Updates your island"} · ${i.lines} ${plural(i.lines, "line", "lines")}", style = MaterialTheme.typography.bodyLarge, color = t.textSecondary)
                        }
                        Skipped(at.skipped)
                        if (at.changes.isNotEmpty()) Text("Your other islands stay as they are.", style = MaterialTheme.typography.bodyLarge, color = t.textSecondary)
                    }
                    is ImportStep.Done -> Text(at.headline + " Find them under My islands.", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                }
            }
        },
        confirmButton = {
            when (val at = step) {
                is ImportStep.Check -> if (at.changes.isEmpty()) PrimaryButton("Close", close) else PrimaryButton("Import", { import(at) })
                is ImportStep.Done -> at.changes.singleOrNull()?.let { one -> PrimaryButton("Open island", { close(); openIsland(one.id) }) } ?: PrimaryButton("Done", close)
                is ImportStep.Failed -> at.retry?.let { retry -> PrimaryButton("Try again", { import(retry) }) } ?: PrimaryButton("Close", close)
                ImportStep.Reading -> PrimaryButton("Close", close)
                ImportStep.Saving -> Unit
            }
        },
        dismissButton = {
            when (val at = step) {
                is ImportStep.Check -> if (at.changes.isNotEmpty()) QuietButton("Cancel", close)
                is ImportStep.Done -> if (at.changes.size == 1) QuietButton("Done", close)
                is ImportStep.Failed -> if (at.retry != null) QuietButton("Close", close)
                else -> Unit
            }
        },
    )
}

private const val UNREADABLE = "This file could not be read as an island pack. Nothing was changed."

@Composable
private fun Skipped(reasons: List<String>) {
    if (reasons.isEmpty()) return
    val t = Ri.c
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Heading("${reasons.size} ${plural(reasons.size, "line", "lines")} left out", style = MaterialTheme.typography.titleSmall)
        for (why in reasons.take(10)) Text("• $why", style = MaterialTheme.typography.bodyMedium, color = t.warning)
        if (reasons.size > 10) Text("And ${reasons.size - 10} more.", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
    }
}

/** The pack of [islandIds], with each course line's word breakdown, which the light catalogue leaves out. */
private suspend fun packOf(model: AppModel, s: UserState, islandIds: List<String>): JsonObject = withContext(Dispatchers.IO) {
    val content = checkNotNull(model.ready.value).content
    IslandPack.fromIslands(
        islandIds.mapNotNull { id ->
            val course = runCatching { content.fullLines(id) }.getOrDefault(emptyList()).ifEmpty { content.builtinLines(id) }
            content.islandOf(s, id)?.let { it to course + s.sentences.filter { l -> l.islandId == id } }
        },
        Days.isoNow(model.graph.clock.nowMs()),
    )
}

private enum class ExportFormat(val label: String, val help: String, val mime: String, val suffix: String) {
    PACK("Island pack", "Opens in Shima Sanpo on another phone, on the website and in KanaPanel.", "application/json", ".island-pack.json"),
    ANKI("Anki cards", "Flashcards for Anki. They cannot be imported back here.", "text/plain", ".anki.txt"),
    CSV("Spreadsheet", "Open the lines as a table in a spreadsheet app.", "text/csv", ".csv"),
    AUDIO("Audio", "Save the lines you haven't set aside, with time to repeat them. This can take a few minutes.", "audio/wav", ".wav"),
}

private val UNSAFE_FILENAME = Regex("[^a-zA-Z0-9._-]")

/** Exports one island or a selection of personal islands. */
@Composable
fun IslandExportDialog(model: AppModel, islandId: String?, close: () -> Unit) {
    val s by model.learner.collectAsStateWithLifecycle()
    val ready by model.ready.collectAsStateWithLifecycle()
    val t = Ri.c
    val context = LocalContext.current.applicationContext
    val progress by model.islandExports.progress.collectAsStateWithLifecycle()
    val pendingShare by model.islandExports.share.collectAsStateWithLifecycle()
    val counts = remember(s.customSentences) { s.sentences.groupingBy { it.islandId }.eachCount() }
    val mine = s.islands.filter { (counts[it.id] ?: 0) > 0 }
    var chosen by rememberSaveable { mutableStateOf(if (islandId != null) listOf(islandId) else mine.map { it.id }) }
    var format by rememberSaveable { mutableStateOf(ExportFormat.PACK) }
    val name = "Shima-Sanpo-" + (chosen.singleOrNull()?.replace(UNSAFE_FILENAME, "_") ?: "my-islands") + format.suffix
    val noAudioLines = format == ExportFormat.AUDIO && (
        islandId == null || ready?.content?.linesOf(s, islandId)?.any { !s.isParked(it.id) } != true
    )
    val enabled = chosen.isNotEmpty() && !noAudioLines && progress == null && pendingShare == null

    val pickers = ExportFormat.entries.associateWith { kind ->
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(kind.mime)) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            val ids = chosen
            val snapshot = model.learner.value
            val cleanup = { DocumentsContract.deleteDocument(context.contentResolver, uri) }
            val started = model.islandExports.start(cleanup) { report ->
                withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { out ->
                        writeExport(model, snapshot, ids, kind, out, context.cacheDir, report)
                    }
                }
                model.toast(if (kind == ExportFormat.AUDIO) "Island audio saved." else "Saved ${ids.size} ${plural(ids.size, "island", "islands")}.")
                null
            }
            if (started) close() else {
                // Only this newly created document belongs to this export.
                model.islandExports.discardUnstarted(cleanup)
            }
        }
    }

    if (islandId == null && mine.isEmpty()) {
        RiDialog(
            onDismiss = close,
            title = "Nothing to export yet",
            text = { Text("Make an island, or save a word or a line to one, and it can be exported here.", style = MaterialTheme.typography.bodyLarge, color = t.textPrimary) },
            confirmButton = { PrimaryButton("Close", close) },
        )
        return
    }
    RiDialog(
        onDismiss = close,
        title = if (islandId != null) "Export this island" else "Export islands",
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                if (islandId == null) {
                    Column {
                        for (i in mine) CheckRow(i.name, "${counts[i.id]} ${plural(counts[i.id] ?: 0, "line", "lines")}", i.id in chosen) { on -> chosen = if (on) chosen + i.id else chosen - i.id }
                    }
                    if (mine.size > 1) QuietButton(if (chosen.size == mine.size) "Choose none" else "Choose all", { chosen = if (chosen.size == mine.size) emptyList() else mine.map { it.id } })
                }
                val formats = ExportFormat.entries.filter { it != ExportFormat.AUDIO || islandId != null }
                Choices(formats.map { it to it.label }, format, { format = it })
                Text(
                    if (noAudioLines) "Bring back a line to export audio." else format.help,
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyLarge, color = t.textSecondary,
                )
            }
        },
        confirmButton = {
            PrimaryButton("Save to a file", { pickers.getValue(format).launch(name) }, icon = Icons.Filled.Download, enabled = enabled)
        },
        dismissButton = {
            SecondaryButton("Share", {
                val ids = chosen
                val kind = format
                val snapshot = model.learner.value
                var shareDir: File? = null
                if (model.islandExports.start(cleanup = { shareDir?.deleteRecursively() != false }) { report ->
                    withContext(Dispatchers.IO) {
                        val root = File(context.cacheDir, "shared").apply { mkdirs() }
                        val dir = Files.createTempDirectory(root.toPath(), "island-").toFile().also { shareDir = it }
                        val file = File(dir, name)
                        file.outputStream().use { out ->
                            writeExport(model, snapshot, ids, kind, out, context.cacheDir, report)
                        }
                        currentCoroutineContext().ensureActive()
                        val intent = share(context, file, kind.mime)
                        // Keep the previous shared file until a new one is ready.
                        root.listFiles()?.filter { it != dir }?.forEach { it.deleteRecursively() }
                        intent
                    }
                }) close()
            }, icon = Icons.Filled.Share, enabled = enabled)
            QuietButton("Cancel", close)
        },
    )
}

@Composable
internal fun IslandExportProgress(model: AppModel) {
    val message by model.islandExports.progress.collectAsStateWithLifecycle()
    message?.let {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Space.gutter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(it, Modifier.weight(1f), color = Ri.c.textSecondary)
            QuietButton("Cancel export", model.islandExports::cancel)
        }
    }
}

@Composable
internal fun IslandExportShareHost(model: AppModel) {
    val share by model.islandExports.share.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(share) {
        val intent = share ?: return@LaunchedEffect
        lifecycle.withResumed {
            try { context.startActivity(intent) }
            catch (_: ActivityNotFoundException) { model.toast("No app can open this file.") }
            finally { model.islandExports.shareOpened() }
        }
    }
}

private suspend fun writeExport(
    model: AppModel, state: UserState, ids: List<String>, format: ExportFormat, out: OutputStream, cacheDir: File, report: (String) -> Unit,
) {
    if (format == ExportFormat.AUDIO) {
        val content = checkNotNull(model.ready.value).content
        val id = ids.single()
        val island = checkNotNull(content.islandOf(state, id))
        val lines = content.linesOf(state, id).filterNot { state.isParked(it.id) }
        check(lines.isNotEmpty())
        val section = Section(island, lines.first())
        val rate = 24_000
        val scratch = File.createTempFile("island-export-", ".pcm", cacheDir)
        try {
            scratch.outputStream().buffered().use { pcmOut ->
                val writer = Wav.MonoPcmWriter(pcmOut, rate)
                lines.forEachIndexed { i, line ->
                    report("Speaking line ${i + 1} of ${lines.size}…")
                    for (clip in ClipPlanner.clips(state.walk, state.practice, line, section, i == 0)) {
                        val rendered = withContext(Dispatchers.Main) {
                            model.graph.renderer.render(RenderRequest(clip.text, clip.lang, state.speed))
                        }
                        val file = File(java.net.URI(rendered.uri))
                        writer.write(Wav.readMono(file, Wav.inspect(file), rate), clip.gapMs.toLong())
                    }
                }
            }
            report("Saving island audio…")
            out.write(Wav.header(rate, 1, scratch.length()))
            scratch.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    out.write(buffer, 0, count)
                }
            }
        } finally {
            scratch.delete()
        }
        return
    }
    val pack = packOf(model, state, ids)
    val text = when (format) {
        ExportFormat.ANKI -> IslandPack.anki(pack)
        ExportFormat.CSV -> IslandPack.csv(pack)
        ExportFormat.PACK -> IslandPack.encode(pack)
        ExportFormat.AUDIO -> error("Audio is written as WAV")
    }
    out.write(text.toByteArray(Charsets.UTF_8))
}

/** A labelled checkbox; the whole row ticks it. */
@Composable
internal fun CheckRow(label: String, note: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked, null)
        Spacer(Modifier.width(Space.md))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = Ri.c.textPrimary)
            if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = Ri.c.textSecondary)
        }
    }
}

/** Offers a completed file to another app with a temporary read grant. */
private fun share(context: Context, file: File, mime: String): Intent {
    val uri = FileProvider.getUriForFile(context, BuildConfig.APPLICATION_ID + ".files", file)
    val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uri)
    return Intent.createChooser(send, null)
}
