package com.elgansayer.shimasanpo.ui.words

import android.content.res.AssetManager
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.core.words.PitchAccent
import com.elgansayer.shimasanpo.core.words.PitchPattern
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.theme.JA
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val EXAMPLE_PARTICLE = "が"

private object BundledPitchAccents {
    @Volatile var cached: PitchAccent? = null
        private set

    @Synchronized
    fun load(assets: AssetManager): PitchAccent {
        cached?.let { return it }
        val accents = try {
            assets.open("pitch.tsv").bufferedReader().use { PitchAccent.parse(it.readText()) }
        } catch (_: IOException) {
            PitchAccent.parse("")
        }
        return accents.also { cached = it }
    }
}

@Composable
internal fun PitchAccentDetails(spelling: String, reading: String) {
    val assets = LocalContext.current.assets
    val index by produceState(BundledPitchAccents.cached, assets) {
        if (value == null) value = withContext(Dispatchers.IO) { BundledPitchAccents.load(assets) }
    }
    val patterns = remember(index, spelling, reading) { index?.lookup(spelling, reading).orEmpty() }
    if (patterns.isEmpty()) return

    RiCard {
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Heading("Tokyo pitch accent", style = MaterialTheme.typography.titleSmall)
            patterns.forEach { pattern ->
                Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) { PitchContour(pattern) }
            }
            PitchPracticeSection(patterns.first())
            val linkStyle = TextLinkStyles(style = SpanStyle(color = Ri.c.primary, textDecoration = TextDecoration.Underline))
            Text(
                buildAnnotatedString {
                    append("Adapted from ")
                    withLink(LinkAnnotation.Url("https://ja.wiktionary.org/wiki/${Uri.encode(spelling)}#日本語", linkStyle)) {
                        append("Japanese Wiktionary contributors")
                    }
                    append(" · ")
                    withLink(LinkAnnotation.Url("https://creativecommons.org/licenses/by-sa/4.0/", linkStyle)) {
                        append("CC BY-SA 4.0")
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Ri.c.textSecondary,
            )
        }
    }
}

@Composable
private fun PitchContour(pattern: PitchPattern) {
    val showParticle = pattern.drop == 0 || pattern.drop == pattern.moras.size
    val moras = if (showParticle) pattern.moras + EXAMPLE_PARTICLE else pattern.moras
    val pitches = if (showParticle) pattern.high + pattern.particleHigh else pattern.high
    val style = Ri.jp.reading
    val cell = (with(LocalDensity.current) { style.fontSize.toDp() } * moras.maxOf { it.length } + Space.sm)
        .coerceAtLeast(28.dp)
    val ink = Ri.c.primary

    // Keep Japanese horizontal order even when the surrounding interface is right to left.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(Modifier.fillMaxWidth().clearAndSetSemantics {}.horizontalScroll(rememberScrollState())) {
            Canvas(Modifier.width(cell * moras.size).height(28.dp)) {
                val points = pitches.mapIndexed { i, high ->
                    Offset(cell.toPx() * (i + 0.5f), if (high) 5.dp.toPx() else size.height - 5.dp.toPx())
                }
                points.zipWithNext().forEach { (start, end) -> drawLine(ink, start, end, strokeWidth = 2.dp.toPx()) }
                points.forEachIndexed { i, point ->
                    val mark = if (showParticle && i == points.lastIndex) Stroke(width = 1.5.dp.toPx()) else Fill
                    drawCircle(ink, radius = 3.dp.toPx(), center = point, style = mark)
                }
            }
            Row {
                moras.forEachIndexed { i, mora ->
                    Box(Modifier.width(cell), contentAlignment = Alignment.Center) {
                        val color = if (showParticle && i == moras.lastIndex) Ri.c.textSecondary else Ri.c.textPrimary
                        Jp(mora, style = style, color = color)
                    }
                }
            }
        }
    }

    Text(
        buildAnnotatedString {
            for (i in moras.indices) {
                if (i > 0) append(", ")
                withStyle(SpanStyle(localeList = JA, fontFamily = style.fontFamily)) { append(moras[i]) }
                if (showParticle && i == moras.lastIndex) append(" (example particle)")
                append(if (pitches[i]) " high" else " low")
            }
        },
        style = MaterialTheme.typography.bodyMedium,
        color = Ri.c.textSecondary,
    )
}
