package com.elgansayer.shimasanpo.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.elgansayer.shimasanpo.playback.PlayerView
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiIconButton
import com.elgansayer.shimasanpo.ui.RiSheet
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.SliderRow
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import java.util.Date
import kotlin.math.roundToInt

@Composable
internal fun timerSummary(v: PlayerView): String? = when {
    v.sleepEndOfIsland -> "Pauses at the end of this island"
    v.sleepDeadlineMs > 0 -> {
        val time = DateFormat.getTimeFormat(LocalContext.current).format(Date(v.sleepDeadlineMs))
        "Pauses after the line playing at $time"
    }
    else -> null
}

/** From Islands, the positive action also starts the walk. Opening or dismissing never starts a timer. */
@Composable
internal fun WalkTimerSheet(
    model: AppModel,
    view: PlayerView,
    onDismiss: () -> Unit,
    onStartWalk: (() -> Unit)? = null,
) {
    val summary = timerSummary(view)
    var minutes by rememberSaveable {
        val left = view.sleepDeadlineMs - System.currentTimeMillis()
        mutableIntStateOf(if (left > 0) (left / 300_000.0).roundToInt().coerceIn(1, 12) * 5 else 5)
    }
    val start = onStartWalk != null && !view.playWhenReady
    fun set(duration: Int, endOfIsland: Boolean = false) {
        model.player.sleep(duration, endOfIsland)
        onDismiss()
        if (start) onStartWalk()
    }
    RiSheet(onDismiss, Ri.c.bg) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Space.gutter),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Heading(if (start) "Take a short walk" else "Sleep timer", Modifier.weight(1f))
                RiIconButton("Close", Icons.Filled.Close, onDismiss)
            }
            if (summary != null) Text(summary, style = MaterialTheme.typography.titleMedium, color = Ri.c.primary)
            Text("When time’s up, the line finishes and your place is saved.", style = MaterialTheme.typography.bodyMedium, color = Ri.c.textSecondary)
            SliderRow("Duration", minutes, 5..60, 5, { "$it min" }, live = false) { minutes = it }
            PrimaryButton(
                if (start) "Listen for $minutes min" else "Set for $minutes min",
                { set(minutes) }, Modifier.fillMaxWidth(),
            )
            SecondaryButton(
                if (start) "Listen to end of island" else "End of island",
                { set(0, endOfIsland = true) }, Modifier.fillMaxWidth(),
            )
            if (summary != null) {
                QuietButton("Turn off timer", {
                    model.player.sleep(0, false)
                    onDismiss()
                }, Modifier.fillMaxWidth())
            }
        }
    }
}
