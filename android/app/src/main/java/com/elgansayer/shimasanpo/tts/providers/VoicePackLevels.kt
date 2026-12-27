package com.elgansayer.shimasanpo.tts.providers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.core.packs.VoicePack
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.offline.DownloadState
import com.elgansayer.shimasanpo.offline.OfflineDownloads
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.screens.DownloadCard
import com.elgansayer.shimasanpo.ui.screens.size
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What the learner reads about a recorded voice in the list of voices. */
internal fun packNote(levels: List<VoicePack>, installed: Set<String>): String {
    val here = levels.filter { it.id in installed }.joinToString(", ") { it.level }
    return if (here.isEmpty()) "Recorded. Free, no key. Download it once, then it works offline." else "Recorded. $here on this phone. Free and offline."
}

/** The levels of one recorded voice, shown under it in the list: download, remove and try it. */
@Composable
internal fun VoicePackLevels(model: AppModel, levels: List<VoicePack>, installed: Set<String>, playing: String?, scope: CoroutineScope) {
    val t = Ri.c
    val context = LocalContext.current
    val offline = model.graph.offline
    val download by offline.state.collectAsStateWithLifecycle()
    val running = download is DownloadState.Running
    val current = when (val d = download) {
        is DownloadState.Running -> d.title
        is DownloadState.Finished -> d.title
        is DownloadState.Stopped -> d.title
        DownloadState.Idle -> null
    }
    val progress = @Composable { DownloadCard(download, onCancel = { offline.cancel(context) }, onDismiss = offline::dismiss) }
    Column(verticalArrangement = Arrangement.spacedBy(Space.md), modifier = Modifier.padding(bottom = Space.md)) {
        Text(
            "It reads the Japanese of the levels you download here. English, your own lines and AI answers use the device voice.",
            style = MaterialTheme.typography.bodyLarge, color = t.textPrimary,
        )
        levels.forEach { pack ->
            val title = "${pack.name} ${pack.level}"
            val here = pack.id in installed
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text(
                    "${pack.level}: ${"%,d".format(pack.clips)} clips, ${size(pack.bytes)}" + if (here) ". On this phone." else "",
                    style = MaterialTheme.typography.titleMedium, color = t.textPrimary,
                )
                when {
                    current == title && !here -> progress()
                    here -> SecondaryButton("Remove ${pack.level}", {
                        scope.launch { model.graph.packs.remove(pack); model.toast("$title removed.") }
                    }, icon = Icons.Filled.DeleteOutline)
                    else -> SecondaryButton("Download ${pack.level}", {
                        offline.start(context, listOf(OfflineDownloads.VOICE + pack.id), title)
                    }, icon = Icons.Filled.DownloadForOffline, enabled = !running)
                }
            }
        }
        // Another download, such as a level with the device voice, has to finish first.
        if (running && levels.none { "${it.name} ${it.level}" == current }) progress()
        levels.firstOrNull { it.id in installed }?.let { TestButton(model, "packs/${it.id}", "Test this voice", it.sample, Lang.JA, true, playing) }
        Text(
            "Downloads come from GitHub, which sees your internet address as with any download. No account, and nothing about your study is sent.",
            style = MaterialTheme.typography.bodyMedium, color = t.textSecondary,
        )
        Text("Voice: ${levels.first().credit}", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
    }
}
