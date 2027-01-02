package com.elgansayer.shimasanpo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.words.tagged

/** Narrower than Material's 24dp sides, so labels keep their room in equal-width rows and at large font sizes. */
private val buttonPadding @Composable get() = PaddingValues(horizontal = Space.gutter, vertical = Space.sm)

/** The main action in an area. Its visible label supplies the default accessible name. */
@Composable
fun PrimaryButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    icon: ImageVector? = null, enabled: Boolean = true, spoken: String = text,
) {
    Button(onClick, modifier.heightIn(min = Ri.control), enabled = enabled, shape = Radius.md, contentPadding = buttonPadding) {
        ActionLabel(text, icon, TextAlign.Center, spoken = spoken)
    }
}

/** An outlined action. Disabled, it drops its fill and strong edge so it never looks available. */
@Composable
fun SecondaryButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    icon: ImageVector? = null, enabled: Boolean = true, selected: Boolean = false,
    spoken: String? = null, expanded: Boolean? = null, state: String? = null,
) {
    val t = Ri.c
    val edge = when { selected -> t.primary; enabled -> t.borderStrong; else -> t.borderSubtle }
    OutlinedButton(
        onClick, modifier.heightIn(min = Ri.control).actionState(expanded, state), enabled = enabled, shape = Radius.md, contentPadding = buttonPadding,
        border = BorderStroke(1.dp, edge),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selected) t.primaryContainer else t.surface2,
            contentColor = if (selected) t.onPrimaryContainer else t.textPrimary,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = t.textSecondary.copy(alpha = 0.6f),
        ),
    ) {
        ActionLabel(text, icon, TextAlign.Center, spoken = spoken)
    }
}

@Composable
fun QuietButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    icon: ImageVector? = null, color: Color = Ri.c.primary, spoken: String? = null, expanded: Boolean? = null,
) {
    TextButton(onClick, modifier.heightIn(min = Ri.control).actionState(expanded), shape = Radius.md, colors = ButtonDefaults.textButtonColors(contentColor = color)) {
        ActionLabel(text, icon, spoken = spoken)
    }
}

/** A quieter filled action: the second most important action in an area. */
@Composable
fun TonalButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    icon: ImageVector? = null, enabled: Boolean = true, spoken: String = text,
) {
    val t = Ri.c
    Button(
        onClick, modifier.heightIn(min = Ri.control), enabled = enabled, shape = Radius.md, contentPadding = buttonPadding,
        colors = ButtonDefaults.buttonColors(containerColor = t.primaryContainer, contentColor = t.onPrimaryContainer),
    ) {
        ActionLabel(text, icon, TextAlign.Center, spoken = spoken)
    }
}

/** An action that deletes or resets something. Pair it with [ConfirmDialog] unless it can be undone. */
@Composable
fun DangerButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    val t = Ri.c
    OutlinedButton(
        onClick, modifier.heightIn(min = Ri.control), enabled = enabled, shape = Radius.md, contentPadding = buttonPadding,
        border = BorderStroke(1.dp, if (enabled) t.danger else t.borderSubtle),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = t.danger, disabledContentColor = t.textSecondary.copy(alpha = 0.6f)),
    ) {
        ActionLabel(text, icon, TextAlign.Center)
    }
}

@Composable
private fun ActionLabel(
    text: String, icon: ImageVector?, alignment: TextAlign = TextAlign.Unspecified, spoken: String? = null,
) {
    if (icon != null) {
        Icon(icon, contentDescription = null, Modifier.size(20.dp * Ri.iconScale))
        Spacer(Modifier.width(Space.sm))
    }
    val labelModifier = if (spoken == null || spoken == text) Modifier else Modifier.clearAndSetSemantics { this.text = tagged(spoken) }
    Text(tagged(text), labelModifier, style = MaterialTheme.typography.labelLarge, textAlign = alignment)
}

internal fun openState(open: Boolean): String = if (open) "Expanded" else "Collapsed"

private fun Modifier.actionState(expanded: Boolean?, state: String? = null): Modifier {
    val description = state ?: expanded?.let(::openState)
    return if (description == null) this else semantics { stateDescription = description }
}
