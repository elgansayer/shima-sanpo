package com.elgansayer.shimasanpo

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.ui.*
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Space
import java.text.NumberFormat
import java.util.Locale

@Composable
private fun LineButtons(
    multiple: Boolean, audio: String?, playing: Boolean, move: (Int) -> Unit,
    reveal: (() -> Unit)?, review: Boolean, toggle: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (multiple) RiIconButton(
            stringResource(R.string.lib_previous), Icons.AutoMirrored.Filled.ArrowBack, { move(-1) }, outlined = true,
        )
        if (reveal != null) {
            PrimaryButton(stringResource(R.string.lib_show), reveal, Modifier.weight(1f))
        } else if (audio != null) {
            Button(
                toggle, Modifier.weight(1f).heightIn(min = 52.dp), shape = Radius.md,
                contentPadding = PaddingValues(Space.sm),
                colors = if (review) ButtonDefaults.filledTonalButtonColors() else ButtonDefaults.buttonColors(),
            ) {
                PlayPauseMark(playing, 28.dp)
                Spacer(Modifier.width(Space.xs))
                Text(audio, style = MaterialTheme.typography.labelLarge)
            }
        } else Spacer(Modifier.weight(1f))
        if (multiple) RiIconButton(
            stringResource(R.string.lib_next), Icons.AutoMirrored.Filled.ArrowForward, { move(1) }, outlined = true,
        )
    }
}

/** Use one-based positions for the learner. Moving the slider never starts paused audio. */
@Composable
internal fun StudyTransport(
    index: Int, total: Int, audio: String?, playing: Boolean, move: (Int) -> Unit,
    reveal: (() -> Unit)?, review: Boolean, toggle: () -> Unit,
) {
    if (total > 1) {
        SliderRow(
            stringResource(R.string.lib_line), index + 1, 1..total, 1, { "$it / $total" },
            live = false, compactValue = { "$it / $total" },
            stepControls = { LineButtons(true, audio, playing, move, reveal, review, toggle) },
        ) { target -> move(target - index - 1) }
    } else if (audio != null) {
        LineButtons(false, audio, playing, move, reveal, review, toggle)
    }
}

@Composable
internal fun StudySpeed(speed: Float, locale: Locale, change: (Float) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val number = remember(locale) { NumberFormat.getNumberInstance(locale) }
    val title = stringResource(R.string.lib_speed)
    if (!expanded) {
        QuietButton("$title · ${number.format(speed)}×", { expanded = true }, icon = Icons.Filled.Speed)
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                PresetSlider(title, speed, listOf(.75f, 1f, 1.25f), { "${number.format(it)}×" }, change)
            }
            RiIconButton(stringResource(R.string.lib_close) + " · " + title, Icons.Filled.KeyboardArrowUp, { expanded = false })
        }
    }
}
