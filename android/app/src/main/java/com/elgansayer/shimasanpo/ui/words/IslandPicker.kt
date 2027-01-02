package com.elgansayer.shimasanpo.ui.words

import com.elgansayer.shimasanpo.ui.ConfirmDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.words.WordIslands
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiDialog
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.Toggle
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The choice of islands for a whole line, over whichever screen it was asked for on. */
@Composable
fun LineSaveHost(model: AppModel) {
    val shown by model.savingLine.collectAsStateWithLifecycle()
    val line = shown ?: return
    val ready by model.ready.collectAsStateWithLifecycle()
    val s by model.learner.collectAsStateWithLifecycle()
    val content = ready?.content ?: return
    val close = { model.savingLine.value = null }
    // The screens hold course lines without their word lists, which the copy needs.
    val sentence by produceState<Sentence?>(null, line) {
        value = line.id?.let { id -> model.learner.value.sentences.firstOrNull { it.id == id } ?: withContext(Dispatchers.IO) { content.fullSentence(id) } }
            ?: Sentence(line.id.orEmpty(), "", line.level, line.written, line.english, line.tokens, null, emptyList(), null, null, kanaText = line.kana)
    }
    val whole = sentence ?: return
    IslandPicker(
        // Its own island is where the line lives, not a copy that can be taken off here.
        s, "Islands for this line", whole.islandId.takeIf { whole.custom }, line.english, isIn = { WordIslands.findLine(s, whole, it) != null }, isOwn = { s.isOwn(WordIslands.findLine(s, whole, it)) },
        toggle = { model.toggleLine(whole, it) }, toNew = { model.saveLineToNew(whole, it) }, close = close,
    )
}

/** Every personal island but [without], with a switch for a word or a line, and a way to start another. */
@Composable
internal fun IslandPicker(
    s: UserState, title: String, without: String?, about: String? = null, isIn: (String) -> Boolean, isOwn: (String) -> Boolean, toggle: (String) -> String?, toNew: (String) -> String?, close: () -> Unit,
) {
    var problem by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var removing by remember { mutableStateOf<Pair<String, String>?>(null) }
    val add = { problem = toNew(name); if (problem == null) { adding = false; name = "" } }
    val islands = (listOf(WordIslands.ID to WordIslands.homeName(s)) + s.islands.filter { it.id != WordIslands.ID }.map { it.id to it.name }).filter { it.first != without }
    RiDialog(
        onDismiss = close,
        title = title,
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (about != null) Text(tagged(about), Modifier.padding(bottom = Space.sm), style = Ri.english, color = Ri.c.textSecondary)
                for ((id, label) in islands) Toggle(label, isIn(id)) { if (isIn(id) && isOwn(id)) removing = id to label else problem = toggle(id) }
                if (adding) {
                    OutlinedTextField(
                        name, { name = it.take(120); problem = null }, Modifier.fillMaxWidth().padding(vertical = Space.sm), label = { Text("Island name") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { add() }),
                    )
                    SecondaryButton("Make and save", add, Modifier.fillMaxWidth(), enabled = name.isNotBlank())
                } else QuietButton("New island", { adding = true }, icon = Icons.Filled.Add)
                problem?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, style = MaterialTheme.typography.bodyLarge, color = Ri.c.danger) }
            }
        },
        confirmButton = { PrimaryButton("Done", close) },
    )
    removing?.let { (id, label) ->
        ConfirmDialog(
            "Remove it from $label?", "It has progress, or you wrote it there yourself. It is removed with its English, its note and its progress.", "Remove",
            onConfirm = { problem = toggle(id) }, onDismiss = { removing = null },
        )
    }
}

/** True for a line that is more than a copy made with one tap: written or imported by the learner, or practised. */
internal fun UserState.isOwn(lineId: String?): Boolean =
    lineId != null && ((!lineId.startsWith("line-") && !lineId.startsWith("word-")) || lineId in progress.records)
