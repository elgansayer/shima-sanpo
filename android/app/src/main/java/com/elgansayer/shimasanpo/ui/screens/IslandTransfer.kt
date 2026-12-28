package com.elgansayer.shimasanpo.ui.screens

import com.elgansayer.shimasanpo.ui.RiDialog
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.BuildConfig
import com.elgansayer.shimasanpo.core.backup.BackupException
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.str
import com.elgansayer.shimasanpo.core.interop.IslandPack
import com.elgansayer.shimasanpo.core.time.Days
import com.elgansayer.shimasanpo.data.BackupManager
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Choices
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.islandOf
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.words.plural
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import java.io.File

/** File types offered when picking an island pack: phones often label one as plain text or unknown. */
private val PACK_TYPES = arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")

/** Opens the phone's file picker; the chosen pack then shows in [IslandImportHost]. */
@Composable
fun rememberPackPicker(model: AppModel): () -> Unit {
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) model.incomingPack.value = uri }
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
    class Failed(val why: String) : ImportStep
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
    val uri = incoming ?: return
    val ready by model.ready.collectAsStateWithLifecycle()
    val r = ready ?: return
    val context = LocalContext.current.applicationContext
    var step by remember(uri) { mutableStateOf<ImportStep>(ImportStep.Reading) }
    val close = { model.incomingPack.value = null }
    val ids = r.content.contentIds
    fun merge(st: UserState, pack: JsonObject) = IslandPack.merge(pack, st.customIslands, st.customSentences, ids)
    LaunchedEffect(uri) {
        step = try {
            val pack = BackupManager(context, r, model.graph.prefs, model.graph.clock).readPack(uri)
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
        val headline = try { IslandPack.headline(merge(model.learner.value, at.pack)) } catch (e: BackupException) { step = ImportStep.Failed(e.message ?: UNREADABLE); return }
        // Applied to the latest state, so nothing saved meanwhile is lost.
        model.update { st -> runCatching { merge(st, at.pack) }.getOrNull()?.let { m -> st.copy(customIslands = m.customIslands, customSentences = m.customSentences) } ?: st }
        step = ImportStep.Done(at.changes, headline)
    }
    val t = Ri.c
    RiDialog(
        onDismiss = close,
        title = when (val at = step) {
            is ImportStep.Reading -> "Reading the island pack"
            is ImportStep.Failed -> "Not imported"
            is ImportStep.Check -> if (at.changes.isEmpty()) "Nothing new" else "Import ${at.changes.size} ${plural(at.changes.size, "island", "islands")}?"
            is ImportStep.Done -> "Imported"
        },
        announce = true,
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                when (val at = step) {
                    is ImportStep.Reading -> Text("One moment…", style = MaterialTheme.typography.bodyLarge)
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
                else -> PrimaryButton("Close", close)
            }
        },
        dismissButton = {
            when (val at = step) {
                is ImportStep.Check -> if (at.changes.isNotEmpty()) QuietButton("Cancel", close)
                is ImportStep.Done -> if (at.changes.size == 1) QuietButton("Done", close)
                else -> {}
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
private suspend fun packOf(model: AppModel, islandIds: List<String>): JsonObject = withContext(Dispatchers.IO) {
    val content = checkNotNull(model.ready.value).content
    val s = model.learner.value
    IslandPack.fromIslands(
        islandIds.mapNotNull { id ->
            val course = runCatching { content.fullLines(id) }.getOrDefault(emptyList()).ifEmpty { content.builtinLines(id) }
            content.islandOf(s, id)?.let { it to course + s.sentences.filter { l -> l.islandId == id } }
        },
        Days.isoNow(model.graph.clock.nowMs()),
    )
}

/**
 * Exports one island, or a choice of the learner's own when [islandId] is null, as an island pack or
 * an Anki file: saved to a file or shared with another app.
 */
@Composable
fun IslandExportDialog(model: AppModel, islandId: String?, close: () -> Unit) {
    val s by model.learner.collectAsStateWithLifecycle()
    val t = Ri.c
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val counts = remember(s.customSentences) { s.sentences.groupingBy { it.islandId }.eachCount() }
    val mine = s.islands.filter { (counts[it.id] ?: 0) > 0 }
    var chosen by rememberSaveable { mutableStateOf(if (islandId != null) listOf(islandId) else mine.map { it.id }) }
    var anki by rememberSaveable { mutableStateOf(false) }
    val name = "Shima-Sanpo-" + (chosen.singleOrNull() ?: "my-islands") + if (anki) ".anki.txt" else ".island-pack.json"

    suspend fun text() = packOf(model, chosen).let { if (anki) IslandPack.anki(it) else IslandPack.encode(it) }
    fun work(done: String?, block: suspend () -> Unit) {
        scope.launch {
            try { block(); done?.let(model::toast); close() } catch (e: CancellationException) { throw e } catch (_: Exception) { model.toast("That did not work. Nothing was exported."); close() }
        }
    }
    val save: (Uri?) -> Unit = { uri -> if (uri != null) work("Saved ${if (chosen.size == 1) "1 island" else "${chosen.size} islands"}.") { writeText(context, uri, text()) } }
    val savePack = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json"), save)
    val saveAnki = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain"), save)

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
                Choices(listOf(false to "Island pack", true to "Anki cards"), anki, { anki = it })
                Text(
                    if (anki) "Flashcards for Anki. They cannot be imported back here."
                    else "Opens in Shima Sanpo on another phone, on the website and in KanaPanel.",
                    style = MaterialTheme.typography.bodyLarge, color = t.textSecondary,
                )
            }
        },
        confirmButton = {
            PrimaryButton("Save to a file", { if (anki) saveAnki.launch(name) else savePack.launch(name) }, icon = Icons.Filled.Download, enabled = chosen.isNotEmpty())
        },
        dismissButton = {
            SecondaryButton("Share", { work(null) { share(context, name, text(), anki) } }, icon = Icons.Filled.Share, enabled = chosen.isNotEmpty())
            QuietButton("Cancel", close)
        },
    )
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

/** Offers [text] to other apps as a file. Only the newest shared file is kept, in the app's cache. */
private suspend fun share(context: Context, name: String, text: String, anki: Boolean) {
    val uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "shared").apply { deleteRecursively(); mkdirs() }
        val file = File(dir, name).apply { writeText(text) }
        FileProvider.getUriForFile(context, BuildConfig.APPLICATION_ID + ".files", file)
    }
    val send = Intent(Intent.ACTION_SEND).setType(if (anki) "text/plain" else "application/json").putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uri)
    context.startActivity(Intent.createChooser(send, null))
}
