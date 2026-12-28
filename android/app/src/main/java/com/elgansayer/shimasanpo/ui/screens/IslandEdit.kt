package com.elgansayer.shimasanpo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.elgansayer.shimasanpo.core.backup.BackupException
import com.elgansayer.shimasanpo.core.content.Island
import com.elgansayer.shimasanpo.core.interop.IslandPack
import com.elgansayer.shimasanpo.core.words.WordIslands
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.ChipRow
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiDialog
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space

/** Renames a personal island, picks its colour and sorts it into a category. */
@Composable
internal fun IslandEditDialog(model: AppModel, island: Island, close: () -> Unit) {
    val t = Ri.c
    var name by rememberSaveable { mutableStateOf(island.name) }
    var colour by rememberSaveable { mutableStateOf(island.color) }
    var category by rememberSaveable { mutableStateOf(island.category.orEmpty()) }
    var problem by remember { mutableStateOf<String?>(null) }
    val categories = remember { (WordIslands.CATEGORIES + WordIslands.categories(model.learner.value.islands)).distinct() }
    RiDialog(
        onDismiss = close,
        title = "Name, colour and category",
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                problem?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, style = MaterialTheme.typography.bodyLarge, color = t.danger) }
                OutlinedTextField(name, { name = it.take(120); problem = null }, Modifier.fillMaxWidth(), label = { Text("Island name") }, singleLine = true)
                Heading("Colour", style = MaterialTheme.typography.titleMedium)
                FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    for ((hex, label) in WordIslands.COLOURS) {
                        val on = hex == colour
                        Row(
                            Modifier.heightIn(min = 48.dp).clip(Radius.sm).background(if (on) t.primaryContainer else t.surface2)
                                .border(if (on) 2.dp else 1.dp, if (on) t.primary else t.borderStrong, Radius.sm)
                                .selectable(on, role = Role.RadioButton) { colour = hex }.padding(horizontal = Space.md),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm),
                        ) {
                            Box(Modifier.size(24.dp).clip(CircleShape).background(Color(hex.toColorInt())).border(1.dp, t.borderStrong, CircleShape))
                            Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) t.onPrimaryContainer else t.textPrimary)
                            if (on) Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = t.onPrimaryContainer)
                        }
                    }
                }
                Heading("Category", style = MaterialTheme.typography.titleMedium)
                ChipRow(listOf("" to "None") + categories.map { it to it }, category.trim(), { category = it; problem = null })
                OutlinedTextField(
                    category, { category = it.take(IslandPack.MAX_CATEGORY); problem = null }, Modifier.fillMaxWidth(), label = { Text("Or type your own") }, singleLine = true,
                )
            }
        },
        confirmButton = {
            PrimaryButton("Save", {
                try {
                    WordIslands.edit(model.learner.value, island.id, name, colour, category)
                    model.update { st -> runCatching { WordIslands.edit(st, island.id, name, colour, category) }.getOrDefault(st) }
                    close()
                } catch (e: BackupException) { problem = e.message }
            })
        },
        dismissButton = { QuietButton("Cancel", close) },
    )
}
