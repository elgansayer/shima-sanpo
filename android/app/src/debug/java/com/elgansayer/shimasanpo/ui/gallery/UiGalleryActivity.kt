package com.elgansayer.shimasanpo.ui.gallery

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.elgansayer.shimasanpo.ui.Choices
import com.elgansayer.shimasanpo.ui.EmptyState
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.LevelChoices
import com.elgansayer.shimasanpo.ui.LevelTag
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiDialog
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.SystemBarIcons
import com.elgansayer.shimasanpo.ui.Tag
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.theme.ThemeMode

class UiGalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { UiGallery() }
    }
}

private val GalleryLevels = listOf("N5" to "N5", "N4" to "N4", "N3" to "N3", "N2" to "N2", "mine" to "My islands")
private val GalleryVoices = listOf("device" to "Device voice", "downloaded" to "Downloaded", "unavailable" to "Unavailable")

@Composable
private fun UiGallery(initialMode: ThemeMode = ThemeMode.LIGHT, initialTextScale: Int = 100) {
    var mode by rememberSaveable { mutableStateOf(initialMode) }
    var textScale by rememberSaveable { mutableIntStateOf(initialTextScale) }
    var level by rememberSaveable { mutableStateOf("N5") }
    var voice by rememberSaveable { mutableStateOf("device") }
    var actionCount by rememberSaveable { mutableIntStateOf(0) }
    var dialogOpen by rememberSaveable { mutableStateOf(false) }
    val colors = mode.tokens(systemDark = false)
    SystemBarIcons(colors.dark)

    ShimaSanpoTheme(colors, textScale = textScale / 100f) {
        Surface(Modifier.fillMaxSize(), color = Ri.c.bg) {
            Column(
                Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(Space.gutter),
                verticalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                Heading("Renshuu UI gallery", style = MaterialTheme.typography.headlineMedium)
                Text("Use Tab or a D-pad to see focus. The visible label is the name announced for each control.")
                Heading("Colours")
                Choices(listOf(ThemeMode.LIGHT to "Light", ThemeMode.BLACK to "White on black"), mode, { mode = it })
                Heading("App text size")
                Choices(listOf(100 to "100%", 150 to "150%"), textScale, { textScale = it })

                Heading("Actions")
                PrimaryButton(
                    "Open the Japanese conversation · 朝の会話を開く",
                    { actionCount++ },
                    Modifier.fillMaxWidth(),
                )
                SecondaryButton(
                    "New island",
                    { actionCount++ },
                    Modifier.fillMaxWidth(),
                    icon = Icons.Filled.Add,
                )
                SecondaryButton(
                    "New island unavailable",
                    { actionCount++ },
                    Modifier.fillMaxWidth(),
                    icon = Icons.Filled.Add,
                    enabled = false,
                )
                Text(
                    if (actionCount == 0) "No action yet" else "Actions used: $actionCount",
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                Heading("Tags and level filters")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                    verticalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    Tag("Reading")
                    Tag("In progress", accent = true)
                    GalleryLevels.forEach { (value, label) -> LevelTag(value, label) }
                    LevelTag("mine", "Personal island · 朝の会話")
                }
                LevelChoices(GalleryLevels, level, { level = it })

                Heading("Choices with disabled option")
                Choices(
                    GalleryVoices,
                    voice,
                    { voice = it },
                    group = "Voice source",
                    disabled = setOf("unavailable"),
                )

                Heading("Empty state")
                EmptyState(
                    title = "No matching islands",
                    message = "Try another word or clear the current filter to see every island again.",
                    actionLabel = "Reset filter",
                    onAction = { actionCount++ },
                )

                Heading("Scrollable dialog")
                SecondaryButton("Open reading notes dialog", { dialogOpen = true }, Modifier.fillMaxWidth())
            }
        }
        if (dialogOpen) {
            RiDialog(
                onDismiss = { dialogOpen = false },
                title = "Reading notes",
                scrollable = true,
                text = {
                    repeat(10) { idx ->
                        Text(
                            "Section ${idx + 1}: Keep sentences readable with clear contrast, wrapping labels and caller-owned dismissal.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                },
                confirmButton = { PrimaryButton("Close", { dialogOpen = false }) },
                dismissButton = { QuietButton("Cancel", { dialogOpen = false }) },
            )
        }
    }
}

@Preview(name = "Light", widthDp = 393, heightDp = 830)
@Composable
private fun LightGalleryPreview() = UiGallery()

@Preview(name = "White on black, small phone", widthDp = 320, heightDp = 680, fontScale = 2f)
@Composable
private fun BlackGalleryPreview() = UiGallery(ThemeMode.BLACK, initialTextScale = 150)
