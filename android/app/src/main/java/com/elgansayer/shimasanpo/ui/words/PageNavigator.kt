package com.elgansayer.shimasanpo.ui.words

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.RiIconButton
import com.elgansayer.shimasanpo.ui.RiSheet
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.SliderRow
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space

/** Page indexes are zero based. Only turn the page after an explicit choice. */
@Composable
internal fun Pager(page: Int, pages: Int, onPage: (Int) -> Unit, firstItem: ((Int) -> String)? = null) {
    if (pages <= 1) return
    var open by rememberSaveable(page, pages) { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        RiIconButton("Previous page", Icons.AutoMirrored.Filled.KeyboardArrowLeft, { onPage(page - 1) }, enabled = page > 0)
        SecondaryButton("Page ${page + 1} of $pages", { open = true }, Modifier.weight(1f), icon = Icons.Filled.ArrowDropDown)
        RiIconButton("Next page", Icons.AutoMirrored.Filled.KeyboardArrowRight, { onPage(page + 1) }, enabled = page + 1 < pages)
    }
    if (!open) return

    // A long dictionary can have hundreds of pages. Preview just the first entry instead
    // of building a menu of page numbers or scrolling the list under a moving thumb.
    var selection by rememberSaveable(page, pages) { mutableIntStateOf(page + 1) }
    // A restored list may have fewer results, for example after a change to due words.
    val target = selection.coerceIn(1, pages)
    RiSheet({ open = false }, Ri.c.bg) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Space.gutter, vertical = Space.sm),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            // Keep confirmation within reach even in landscape with large text.
            Column(
                Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Heading("Jump to a page", Modifier.weight(1f))
                    RiIconButton("Close page picker", Icons.Filled.Close, { open = false })
                }
                SliderRow("Page", target, 1..pages, 1, { "$it of $pages" }) { selection = it }
                // Reserve two lines so a longer result cannot move the slider under the finger.
                if (firstItem != null) Text(
                    tagged("Starts with ${firstItem(target - 1)}"), style = MaterialTheme.typography.bodyMedium,
                    minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            PrimaryButton("Show page $target", {
                open = false
                onPage(target - 1)
            }, Modifier.fillMaxWidth())
        }
    }
}
