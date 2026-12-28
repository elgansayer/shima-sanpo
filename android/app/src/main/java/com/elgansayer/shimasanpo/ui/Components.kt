package com.elgansayer.shimasanpo.ui

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.focusable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.SideEffect
import androidx.compose.material3.SliderState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.stateDescription
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.ui.theme.Accent
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.words.tagged

/** Level colours used by the island artwork and level tiles. */
fun levelColor(level: String): String = when (level) { "N5" -> "#adc788"; "N4" -> "#7fbdb6"; "N3" -> "#a0b5df"; "N2" -> "#d9ac72"; else -> "#a5cda0" }

fun islandColor(color: String?, level: String): String = color?.takeIf { it.startsWith("#") && it.length == 7 } ?: levelColor(level)

/** The island illustration, drawn from the same shapes as the lock-screen artwork. Decorative. */
@Composable
fun IslandArtwork(color: String, level: String, modifier: Modifier = Modifier) {
    val c = IslandArt.parseColor(color)
    val variant = IslandArt.variantFor(level)
    val parsed = remember(variant) {
        IslandArt.of(variant).map { s ->
            when (s) {
                is IslandArt.Fill -> s to PathParser().parsePathString(s.d).toPath()
                is IslandArt.Stroke -> s to PathParser().parsePathString(s.d).toPath()
                is IslandArt.Ellipse -> s to Path()
            }
        }
    }
    Canvas(modifier.clearAndSetSemantics { }) {
        val k = minOf(size.width / IslandArt.W, size.height / IslandArt.H)
        val dx = (size.width - IslandArt.W * k) / 2
        val dy = (size.height - IslandArt.H * k) / 2
        translate(dx, dy) {
            scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                for ((s, path) in parsed) {
                    val colour = Color(if (s.color == 0L) c else s.color).copy(alpha = s.alpha)
                    when (s) {
                        is IslandArt.Fill -> drawPath(path, colour, style = Fill)
                        is IslandArt.Stroke -> drawPath(path, colour, style = Stroke(width = s.width, cap = if (s.round) StrokeCap.Round else StrokeCap.Butt))
                        is IslandArt.Ellipse -> drawOval(
                            colour,
                            topLeft = androidx.compose.ui.geometry.Offset(s.cx - s.rx, s.cy - s.ry),
                            size = androidx.compose.ui.geometry.Size(s.rx * 2, s.ry * 2),
                            style = if (s.stroke) Stroke(1f) else Fill,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun Kicker(text: String, modifier: Modifier = Modifier) {
    Text(tagged(text), modifier, style = MaterialTheme.typography.labelSmall, color = Ri.c.primary)
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleLarge) {
    Text(tagged(text), modifier.semantics { heading() }, style = style, color = Ri.c.textPrimary)
}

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
        Text(tagged(text.replaceFirstChar { it.uppercase() }), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = ink)
    }
}

/** A JLPT level ("N5") or "mine" in its level colour. [label] replaces the text, never the colour. */
@Composable
fun LevelTag(level: String, label: String = level) = Tag(label, colors = Ri.c.level(level))

/** An icon on a rounded tile of its colour family: the lead of a link or list row. */
@Composable
fun IconTile(icon: ImageVector, colors: Accent, modifier: Modifier = Modifier) {
    Box(modifier.size(44.dp).clip(Radius.md).background(colors.container), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(24.dp), tint = colors.fg)
    }
}

@Composable
fun RiCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, highlighted: Boolean = false, padding: Dp = Space.card, content: @Composable ColumnScope.() -> Unit) {
    val t = Ri.c
    val shape = Radius.lg
    val color = if (highlighted) t.surface2 else t.surface1
    val border = BorderStroke(1.dp, if (highlighted) t.primary else t.borderSubtle)
    // A card without an action must not be a (disabled) clickable: TalkBack would merge its
    // headings and text into one disabled node.
    if (onClick != null) Surface(onClick, modifier.fillMaxWidth(), shape = shape, color = color, border = border) {
        Column(Modifier.padding(padding), content = content)
    } else Surface(modifier.fillMaxWidth(), shape = shape, color = color, border = border) {
        Column(Modifier.padding(padding), content = content)
    }
}

@Composable
fun Meter(fraction: Float, modifier: Modifier = Modifier, color: Color = Ri.c.primary, label: String? = null) {
    val t = Ri.c
    Box(
        modifier.fillMaxWidth().height(Space.sm).clip(CircleShape).background(t.borderSubtle)
            .semantics { if (label != null) contentDescription = label },
    ) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(Space.sm).clip(CircleShape).background(color))
    }
}

/** Narrower than Material's 24dp sides, so labels keep their room in equal-width rows and at large font sizes. */
private val ButtonPadding = PaddingValues(horizontal = Space.lg, vertical = Space.sm)

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    Button(onClick, modifier.heightIn(min = 48.dp), enabled = enabled, shape = Radius.md, contentPadding = ButtonPadding) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp * Ri.iconScale)); Spacer(Modifier.width(Space.sm)) }
        Text(tagged(text), style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * An outlined action. Disabled, it drops its fill and strong edge so it never looks available.
 * [selected] marks the current choice and [expanded] a button that opens a part below it; both show as
 * a filled button and are spoken. [state] says anything else that is on now ("Correct answer"), and
 * [spoken] replaces a [text] that does not say enough on its own.
 */
@Composable
fun SecondaryButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, selected: Boolean = false,
    expanded: Boolean? = null, state: String? = null, spoken: String? = null,
) {
    val t = Ri.c
    val on = selected || expanded == true
    val edge = when { on -> t.primary; enabled -> t.borderStrong; else -> t.borderSubtle }
    OutlinedButton(
        onClick,
        modifier.heightIn(min = 48.dp).semantics {
            val now = state ?: expanded?.let(::openState)
            if (now != null) stateDescription = now else if (selected) this.selected = true
        },
        enabled = enabled, shape = Radius.md, contentPadding = ButtonPadding,
        border = BorderStroke(if (on) 2.dp else 1.dp, edge),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (on) t.primaryContainer else t.surface2,
            contentColor = if (on) t.onPrimaryContainer else t.textPrimary,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = t.textSecondary.copy(alpha = 0.6f),
        ),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp * Ri.iconScale)); Spacer(Modifier.width(Space.sm)) }
        ButtonText(text, spoken)
    }
}

/** What TalkBack says about a control that opens and closes a part of the screen. */
fun openState(open: Boolean): String = if (open) "Expanded" else "Collapsed"

/** A button's label. [spoken] takes its place for TalkBack, with Japanese tagged as Japanese. */
@Composable
private fun ButtonText(text: String, spoken: String?) = Text(
    tagged(text), if (spoken == null) Modifier else Modifier.clearAndSetSemantics { this.text = tagged(spoken) },
    style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
)

/** Names a control without a label. A content description cannot carry a language, so a name with Japanese in it is set as text. */
fun SemanticsPropertyReceiver.name(label: String) {
    val words = tagged(label)
    if (words.spanStyles.isEmpty()) contentDescription = label else text = words
}

/**
 * Where a new question or page starts. When [key] changes, this place comes into view and TalkBack and
 * the keyboard go on from it, instead of staying where the last button was. [now] is for a screen that
 * is built anew for each question: true when there was one before it.
 */
@Composable
fun Modifier.startsHere(key: Any?, now: Boolean = false): Modifier {
    val view = remember { BringIntoViewRequester() }
    val focus = remember { FocusRequester() }
    var seen by rememberSaveable { mutableStateOf(if (now) "" else key.toString()) }
    LaunchedEffect(key) {
        if (seen == key.toString()) return@LaunchedEffect
        seen = key.toString()
        view.bringIntoView()
        focus.requestFocus()
    }
    return bringIntoViewRequester(view).focusRequester(focus).focusable()
}
@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, color: Color = Ri.c.primary, expanded: Boolean? = null, spoken: String? = null) {
    TextButton(
        onClick, modifier.heightIn(min = 48.dp).semantics { if (expanded != null) stateDescription = openState(expanded) },
        shape = Radius.md, colors = ButtonDefaults.textButtonColors(contentColor = color),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp * Ri.iconScale)); Spacer(Modifier.width(Space.sm)) }
        ButtonText(text, spoken)
    }
}

/** A quieter filled action: the second most important action in an area. */
@Composable
fun TonalButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    val t = Ri.c
    Button(
        onClick, modifier.heightIn(min = 48.dp), enabled = enabled, shape = Radius.md, contentPadding = ButtonPadding,
        colors = ButtonDefaults.buttonColors(containerColor = t.primaryContainer, contentColor = t.onPrimaryContainer),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp * Ri.iconScale)); Spacer(Modifier.width(Space.sm)) }
        Text(tagged(text), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** An action that deletes or resets something. Pair it with [ConfirmDialog] unless it can be undone. */
@Composable
fun DangerButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    val t = Ri.c
    OutlinedButton(
        onClick, modifier.heightIn(min = 48.dp), enabled = enabled, shape = Radius.md, contentPadding = ButtonPadding,
        border = BorderStroke(1.dp, if (enabled) t.danger else t.borderSubtle),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = t.danger, disabledContentColor = t.textSecondary.copy(alpha = 0.6f)),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp * Ri.iconScale)); Spacer(Modifier.width(Space.sm)) }
        Text(tagged(text), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

@Composable
fun Dot(color: Color, size: Dp = 8.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

@Composable
fun RowScope.Grow() = Spacer(Modifier.weight(1f))

@Composable
fun EmptyNote(text: String) {
    Text(text, Modifier.fillMaxWidth().padding(Space.xl), style = MaterialTheme.typography.bodyMedium, color = Ri.c.textSecondary, textAlign = TextAlign.Center)
}

@Composable
fun LinkRow(title: String, subtitle: String?, icon: ImageVector, colors: Accent? = null, onClick: () -> Unit) {
    val t = Ri.c
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = Space.gutter, vertical = Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, colors ?: t.green)
        Spacer(Modifier.width(Space.lg))
        Column(Modifier.weight(1f)) {
            Text(tagged(title), style = MaterialTheme.typography.titleSmall, color = t.textPrimary)
            if (subtitle != null) Text(tagged(subtitle), style = MaterialTheme.typography.bodySmall, color = t.textSecondary)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = t.textSecondary)
    }
}

/** Shows [label] in large text while [content] is held, pointed at or focused. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WithTooltip(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val t = Ri.c
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = {
            PlainTooltip(shape = Radius.md, containerColor = t.textPrimary, contentColor = t.bg) {
                Text(label, Modifier.padding(Space.xs), style = MaterialTheme.typography.titleLarge)
            }
        },
        state = rememberTooltipState(), modifier = modifier, content = content,
    )
}

/**
 * Every icon-only button. [label] is its name for TalkBack and the words of its tooltip: hold a finger
 * on it, point at it or reach it with a keyboard. [state] adds what is on now ("Saved").
 */
@Composable
fun RiIconButton(
    label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, tint: Color = Ri.c.textPrimary,
    size: Dp = 48.dp, iconSize: Dp = 24.dp, state: String? = null, filled: Boolean = false, outlined: Boolean = false,
) {
    val t = Ri.c
    WithTooltip(label, modifier) {
        val named = Modifier.size(size).semantics { name(label); if (state != null) stateDescription = state }
        val body = @Composable { Icon(icon, null, Modifier.size(iconSize * Ri.iconScale)) }
        when {
            filled -> FilledIconButton(onClick, named, enabled, CircleShape, IconButtonDefaults.filledIconButtonColors(containerColor = t.primary, contentColor = t.onPrimary), content = body)
            outlined -> OutlinedIconButton(
                onClick, named, enabled, Radius.md, IconButtonDefaults.outlinedIconButtonColors(containerColor = t.surface2, contentColor = tint),
                BorderStroke(1.dp, if (enabled) t.borderStrong else t.borderSubtle), content = body,
            )
            else -> IconButton(onClick, named, enabled, IconButtonDefaults.iconButtonColors(contentColor = tint), content = body)
        }
    }
}

/** A labelled switch. The whole row toggles it, and TalkBack reads the label, [help] and state together. */
@Composable
fun Toggle(label: String, checked: Boolean, help: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = checked, role = Role.Switch, onValueChange = onChange).padding(vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(tagged(label), style = MaterialTheme.typography.bodyLarge, color = Ri.c.textPrimary)
            if (help != null) Text(tagged(help), style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(Space.md))
        Switch(checked = checked, onCheckedChange = null)
    }
}

/**
 * A slider with its value in words and large minus and plus buttons, so it never needs a drag.
 * [onChange] runs at every step when [live]; otherwise once the finger lifts, for a change that would
 * move the slider itself. TalkBack changes it one step at a time and reads [show].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SliderRow(
    label: String, value: Int, range: IntRange, step: Int, show: (Int) -> String, modifier: Modifier = Modifier,
    help: String? = null, live: Boolean = true, buttonStep: Int = step, onDraft: (Int) -> Unit = {}, onChange: (Int) -> Unit,
) {
    val t = Ri.c
    var draft by remember { mutableIntStateOf(value.coerceIn(range)) }
    var held by remember { mutableStateOf(false) }
    // The saved value follows a moment after each step. Take it over only once the finger is up and it has settled.
    LaunchedEffect(value, held) { if (!held && value != draft) { delay(300); draft = value.coerceIn(range) } }
    // The buttons announce the new value; the slider already reads its own.
    var spoken by remember { mutableStateOf(false) }
    fun set(v: Int, commit: Boolean) {
        val next = v.coerceIn(range)
        val moved = next != draft
        draft = next
        if (moved) onDraft(next)
        if (commit || (live && moved)) onChange(next)
    }
    val bar = remember(range, step) {
        SliderState(draft.toFloat(), ((range.last - range.first) / step - 1).coerceAtLeast(0), range.first.toFloat()..range.last.toFloat())
    }
    SideEffect { bar.value = draft.toFloat() }
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            Text(label, Modifier.weight(1f).clearAndSetSemantics {}, style = MaterialTheme.typography.bodyLarge, color = t.textPrimary, fontWeight = FontWeight.Medium)
            Text(
                show(draft), Modifier.semantics { if (spoken) { contentDescription = "$label, ${show(draft)}"; liveRegion = LiveRegionMode.Polite } },
                style = MaterialTheme.typography.titleMedium, color = t.primary,
            )
        }
        if (help != null) Text(help, style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            val name = label.replaceFirstChar { it.lowercase() }
            RiIconButton("Decrease $name", Icons.Filled.Remove, { spoken = true; set(draft - buttonStep, true) }, enabled = draft > range.first, outlined = true)
            Slider(
                state = bar,
                modifier = Modifier.weight(1f).semantics { contentDescription = label; stateDescription = show(draft) },
                onValueChange = { v: Float -> spoken = false; held = true; set(range.first + ((v - range.first) / step).roundToInt() * step, false) },
                onValueChangeFinished = { held = false; onChange(draft) },
                colors = SliderDefaults.colors(thumbColor = t.primary),
                track = { SliderTrack(it.coercedValueAsFraction) },
            )
            RiIconButton("Increase $name", Icons.Filled.Add, { spoken = true; set(draft + buttonStep, true) }, enabled = draft < range.last, outlined = true)
        }
    }
}

/** Speaking speed, the same control wherever it is offered. */
@Composable
fun SpeedSlider(speed: Double, onChange: (Double) -> Unit) =
    SliderRow("Speaking speed", (speed * 100).roundToInt(), 70..110, 5, { "$it%" }, live = false) { onChange(it / 100.0) }

/** An outlined bar filled up to [part], so how far along it is shows by shape as well as by colour. */
@Composable
private fun SliderTrack(part: Float) {
    val t = Ri.c
    Box(Modifier.fillMaxWidth().height(16.dp).clip(Radius.sm).background(t.surface3).border(1.dp, t.borderStrong, Radius.sm)) {
        Box(Modifier.fillMaxWidth(part).fillMaxHeight().background(t.primary))
    }
}

/** A dialog with an edge that shows in every theme. [announce] reads the title again when it changes. */
@Composable
fun RiDialog(
    onDismiss: () -> Unit, title: String, text: @Composable () -> Unit, confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null, announce: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, Ri.c.borderStrong, Radius.lg),
        title = {
            Text(
                tagged(title), Modifier.semantics { heading(); if (announce) liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleLarge, color = Ri.c.textPrimary,
            )
        },
        text = text, confirmButton = confirmButton, dismissButton = dismissButton, shape = Radius.lg,
    )
}

/** A menu with an edge that shows in every theme. */
@Composable
fun RiMenu(open: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    DropdownMenu(open, onDismiss, shape = Radius.md, border = BorderStroke(1.dp, Ri.c.borderStrong), content = content)
}

private val SHEET_CORNER = 28.dp

/** The sheet's handle under a line along its top edge, so where it starts shows in every theme. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetEdge() {
    val line = Ri.c.borderStrong
    Box(
        Modifier.fillMaxWidth().drawBehind {
            val r = SHEET_CORNER.toPx()
            val half = 1.dp.toPx()
            drawPath(
                Path().apply {
                    moveTo(half, r)
                    arcTo(Rect(half, half, 2 * r - half, 2 * r - half), 180f, 90f, false)
                    lineTo(size.width - r, half)
                    arcTo(Rect(size.width - 2 * r + half, half, size.width - half, 2 * r - half), 270f, 90f, false)
                },
                line, style = Stroke(2 * half),
            )
        },
        contentAlignment = Alignment.TopCenter,
    ) { BottomSheetDefaults.DragHandle() }
}

/** A window that rises from the bottom, opened to its full height at once. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiSheet(onDismiss: () -> Unit, colour: Color, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), shape = RoundedCornerShape(topStart = SHEET_CORNER, topEnd = SHEET_CORNER),
        dragHandle = { SheetEdge() },
        containerColor = colour, contentColor = Ri.c.textPrimary, content = content,
    )
}
