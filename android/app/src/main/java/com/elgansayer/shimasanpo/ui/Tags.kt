package com.elgansayer.shimasanpo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.ui.theme.Accent
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.words.tagged

/** A short label. [colors] tints it with a colour family (a JLPT level, for example). */
@Composable
fun Tag(text: String, accent: Boolean = false, colors: Accent? = null) {
    val t = Ri.c
    val fill = colors?.container ?: if (accent) t.primaryContainer else t.surface2
    val ink = colors?.fg ?: if (accent) t.onPrimaryContainer else t.textSecondary
    Box(
        Modifier
            .clip(Radius.sm)
            .background(fill)
            .then(if (accent || colors != null) Modifier else Modifier.border(1.dp, t.borderSubtle, Radius.sm))
            .padding(horizontal = Space.sm, vertical = Space.xs),
    ) {
        Text(
            tagged(text.replaceFirstChar { it.uppercase() }),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = ink,
        )
    }
}

/** A JLPT level ("N5") or "mine" in its level colour. [label] replaces the text, never the colour. */
@Composable
fun LevelTag(level: String, label: String = level) = Tag(label, colors = Ri.c.level(level))

/** Labelled level filters with radio semantics. The caller owns the selection and any persistence. */
@Composable
fun LevelChoices(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    ChipRow(options, selected, onSelect, modifier, colors = Ri.c::level)
}
