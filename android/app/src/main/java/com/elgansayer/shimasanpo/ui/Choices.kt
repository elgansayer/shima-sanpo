package com.elgansayer.shimasanpo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Accent
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.words.tagged

/** Longest label an equal-width segment holds without wrapping on a phone. */
private const val SEGMENT_MAX_CHARS = 12

/** Above this font scale, equal-width segments would clip, so options show as chips. */
private const val SEGMENT_MAX_FONT_SCALE = 1.3f

/** Whether [labels] fit an equal-width segmented control: two or three short labels at a normal font scale. */
internal fun segmentedFits(labels: List<String>, fontScale: Float): Boolean =
    labels.size in 2..3 && fontScale <= SEGMENT_MAX_FONT_SCALE && labels.all { it.length <= SEGMENT_MAX_CHARS }

/** Returns whether a choice value may be selected given [disabled]. */
internal fun <T> isChoiceEnabled(value: T, disabled: Set<T>): Boolean = value !in disabled

/**
 * One choice among [options], with radio semantics (TalkBack reads "selected, 2 of 3"). Two or three
 * short options show as an equal-width segmented control. More options, longer labels or a large font
 * switch to chips that wrap onto more lines, so no option is hidden or clipped. [group] gives
 * repeated option names, such as Off, their visible setting's name for screen readers.
 * [disabled] marks unavailable options while keeping selection state with the caller.
 */
@Composable
<<<<<<< HEAD
fun <T> Choices(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    group: String? = null,
    disabled: Set<T> = emptySet(),
) {
    if (segmentedFits(options.map { it.second }, Ri.fontScale)) Segmented(options, selected, onSelect, modifier, group, disabled)
    else ChoiceChips(options, selected, onSelect, modifier, colors = null, group = group, disabled = disabled)
||||||| 5d0509b
fun <T> Choices(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, group: String? = null) {
    if (segmentedFits(options.map { it.second }, Ri.fontScale)) Segmented(options, selected, onSelect, modifier, group)
    else ChoiceChips(options, selected, onSelect, modifier, colors = null, group = group)
=======
fun <T> Choices(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, group: String? = null) {
    val labels = options.map { it.second }
    if (!segmentedFits(labels, Ri.fontScale)) {
        ChoiceChips(options, selected, onSelect, modifier, colors = null, group = group)
        return
    }
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge.copy(
        fontWeight = if (Ri.display.bold) FontWeight.ExtraBold else FontWeight.SemiBold,
    )
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val cell = (maxWidth - Space.xs * (options.size + 1)) / options.size
        val width = with(LocalDensity.current) { (cell - Space.sm * 2).roundToPx() }
        val fits = cell >= 48.dp && width > 0 && labels.all {
            !measurer.measure(tagged(it), style, constraints = Constraints(maxWidth = width), maxLines = 1).hasVisualOverflow
        }
        if (fits) Segmented(options, selected, onSelect, Modifier, group)
        else ChoiceChips(options, selected, onSelect, Modifier, colors = null, group = group)
    }
>>>>>>> pr108
}

@Composable
private fun <T> Segmented(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier,
    group: String?,
    disabled: Set<T>,
) {
    val t = Ri.c
    Row(
        modifier.fillMaxWidth().clip(Radius.md).background(t.surface3).padding(Space.xs).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        for ((value, label) in options) {
            val on = value == selected
            val enabled = isChoiceEnabled(value, disabled)
            val ink = when {
                !enabled -> t.textSecondary.copy(alpha = 0.6f)
                on -> t.onPrimaryContainer
                else -> t.textSecondary
            }
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = Ri.control)
                    .clip(Radius.sm)
                    .background(if (on && enabled) t.primaryContainer else Color.Transparent)
                    .then(if (on) Modifier.border(1.dp, if (enabled) t.primary else t.borderSubtle, Radius.sm) else Modifier)
                    .androidSelectable(on, enabled = enabled) { onSelect(value) }
                    .namedIn(group, label)
                    .padding(horizontal = Space.sm, vertical = Space.sm),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    tagged(label), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
<<<<<<< HEAD
                    color = ink, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
||||||| 5d0509b
                    color = if (on) t.onPrimaryContainer else t.textSecondary, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
=======
                    color = if (on) t.onPrimaryContainer else t.textSecondary, fontWeight = if (Ri.display.bold) {
                        if (on) FontWeight.ExtraBold else FontWeight.Bold
                    } else {
                        if (on) FontWeight.SemiBold else FontWeight.Medium
                    },
>>>>>>> pr108
                )
            }
        }
    }
}

/** Chips that wrap onto further lines, so every option stays in view. The selected chip has a tick as well as its colour. */
@Composable
fun <T> ChipRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    colors: ((T) -> Accent)? = null,
    disabled: Set<T> = emptySet(),
) = ChoiceChips(options, selected, onSelect, modifier, colors, group = null, disabled = disabled)

@Composable
private fun <T> ChoiceChips(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier,
    colors: ((T) -> Accent)?,
    group: String?,
    disabled: Set<T>,
) {
    val t = Ri.c
    FlowRow(
        modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        for ((value, label) in options) {
            val on = value == selected
            val enabled = isChoiceEnabled(value, disabled)
            val accent = if (enabled) colors?.invoke(value) else null
            val ink = when {
                !enabled -> t.textSecondary.copy(alpha = 0.6f)
                accent != null -> accent.fg
                on -> t.onPrimaryContainer
                else -> t.textPrimary
            }
            val fill = when {
                !enabled -> Color.Transparent
                accent != null -> accent.container
                on -> t.primaryContainer
                else -> t.surface2
            }
            val edge = when {
                !enabled -> t.borderSubtle
                on -> accent?.fg ?: t.primary
                else -> t.borderStrong
            }
            Row(
                Modifier
                    .defaultMinSize(48.dp, Ri.control)
                    .clip(Radius.sm)
                    .background(fill)
                    .border(if (on && accent != null) 2.dp else 1.dp, edge, Radius.sm)
                    .selectable(selected = on, enabled = enabled, role = Role.RadioButton) { onSelect(value) }
                    .namedIn(group, label)
                    .padding(horizontal = Space.md),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
            ) {
                if (on) {
                    Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = ink)
                    Spacer(Modifier.width(Space.xs))
                }
                Text(tagged(label), style = MaterialTheme.typography.labelLarge, color = ink)
            }
        }
    }
}

private fun Modifier.namedIn(group: String?, label: String): Modifier =
    if (group == null) this else semantics { contentDescription = "$group, $label" }

fun Modifier.androidSelectable(selected: Boolean, enabled: Boolean = true, onClick: () -> Unit): Modifier =
    this.selectable(selected = selected, enabled = enabled, onClick = onClick, role = Role.RadioButton)
