package com.elgansayer.shimasanpo.ui.words

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.ui.res.stringResource
import com.elgansayer.shimasanpo.R
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.core.interop.SpokenPosition
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.graph
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.withLink
import com.elgansayer.shimasanpo.core.interop.StudyLine
import com.elgansayer.shimasanpo.core.words.Piece
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.content.Token
import com.elgansayer.shimasanpo.core.display.DisplaySettings
import com.elgansayer.shimasanpo.core.display.KanaReading
import com.elgansayer.shimasanpo.core.display.WordGap
import com.elgansayer.shimasanpo.core.lesson.LessonRules
import com.elgansayer.shimasanpo.core.words.LineWord
import com.elgansayer.shimasanpo.core.words.LineWords
import com.elgansayer.shimasanpo.core.words.WordCut
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.screens.kanaOnly
import com.elgansayer.shimasanpo.ui.theme.JA
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri

/**
 * A line of Japanese as the screens show it: as [written], its [kana] with spaces between words, and
 * what it means. [id] finds the word list of a course line whose [tokens] are not loaded, and [cuts]
 * says where its single words are ([WordCut]).
 */
@Immutable
data class LineShown(
    val written: String, val kana: String, val english: String = "", val romaji: String = "",
    val id: String? = null, val level: String = "", val tokens: List<Token> = emptyList(), val cuts: String = "",
)

fun Sentence.asShown() = LineShown(ttsText, kana, english, romaji, id, level, tokens, cuts)

/** A tapped word: its line, the [index]th of the [lines] it was read with, and where the word starts in the line's kana. */
@Immutable
data class WordLookup(val lines: List<LineShown>, val index: Int = 0, val at: Int = 0)

/** Japanese tagged for TalkBack, which picks its voice from the text itself and not from its style. */
fun japanese(text: String): AnnotatedString = AnnotatedString(text, SpanStyle(localeList = JA))

/** `\p{sc=…}`, because Android 8 does not know `\p{Is…}`. */
private val JAPANESE_RUN = Regex("[\\p{sc=Han}\\p{sc=Hiragana}\\p{sc=Katakana}ー々。、！？「」…〜]+")

/** English text whose Japanese runs are tagged as Japanese, for labels and notes that mix the two. */
fun tagged(text: String): AnnotatedString = buildAnnotatedString {
    append(text)
    for (run in JAPANESE_RUN.findAll(text)) addStyle(SpanStyle(localeList = JA), run.range.first, run.range.last + 1)
}

/** The word gap in use: the website's "spaces between words" switch, refined on this phone. */
fun wordGap(s: UserState, d: DisplaySettings): WordGap = when {
    !LessonRules.spacing(s) -> WordGap.NONE
    d.wordGap == WordGap.NONE -> WordGap.NORMAL
    else -> d.wordGap
}

/**
 * A line with everything the learner chose to see: kanji or kana, the reading above or under it,
 * romaji, gaps and colours. Tapping a word opens it. TalkBack reads the line once, as one item, and
 * its double tap opens the first word, from which the others are one button away. A page about one
 * character passes it as [mark], which stands out wherever it is written.
 */
@Composable
internal fun LineText(
    model: AppModel, s: UserState, line: LineShown, modifier: Modifier = Modifier, style: TextStyle = Ri.jp.body, color: Color = Ri.c.textPrimary,
    center: Boolean = false, tappable: Boolean = true, romaji: Boolean = s.settingBool("romaji"), highlight: Int? = null,
    kanji: Boolean = !s.kanaOnly(), mark: String? = null, spokenPrefix: String? = null,
) {
    val d = Ri.display
    val writing = rememberWordsData(model)?.writing
    val words = remember(line, kanji, writing) { LineWords.of(line.written, line.kana, kanji, writing, WordCut.read(line.cuts)) }
    val active = highlight ?: spokenJapanese(line, words)
    val gap = wordGap(s, d)
    Column(modifier, horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start) {
        WordsText(
            words, spoken = if (kanji) line.written else LineWords.phrases(words), gap = gap, style = style, color = color, center = center,
            ruby = kanji && d.kanaReading == KanaReading.ABOVE, highlight = active, mark = mark, spokenPrefix = spokenPrefix,
            onWord = if (tappable) ({ w -> model.openWord(line, w.start) }) else null,
        )
        // The spoken line already carries the reading, so TalkBack does not hear it twice.
        if (kanji && d.kanaReading == KanaReading.UNDER) WordsText(
            remember(line, writing) { LineWords.of(line.written, line.kana, false, writing, WordCut.read(line.cuts)) }, spoken = null, gap = gap,
            style = Ri.jp.reading, color = Ri.c.reading, center = center, highlight = active,
        )
        val latin = if (line.cuts.isEmpty()) line.romaji else remember(words) { LineWords.romaji(words) }
        if (romaji && latin.isNotEmpty()) Romaji(latin, center = center, active = latinRange(words, active, latin))
    }
}

@Composable
internal fun Romaji(text: String, modifier: Modifier = Modifier, center: Boolean = false, active: IntRange? = null) {
    Text(accented(AnnotatedString(text), active), modifier, style = Ri.romaji, color = Ri.c.textSecondary, textAlign = if (center) TextAlign.Center else TextAlign.Start)
}

/**
 * When English is hidden, [key] keeps each reveal separate. In a list, [lineNumber]
 * lets a screen reader distinguish the repeated buttons without giving the answer away.
 */
@Composable
internal fun EnglishText(
    text: String, key: String, modifier: Modifier = Modifier, center: Boolean = false, lineNumber: Int? = null,
) {
    val always = Ri.display.englishShown
    var shown by rememberSaveable(key, always) { mutableStateOf(false) }
    if (always || shown) {
        val mapping = remember(text) { SpokenPosition.english(text) }
        Text(accented(tagged(text), spokenRange(key, text, Lang.EN, mapping)), modifier, style = Ri.english, color = Ri.c.textSecondary, textAlign = if (center) TextAlign.Center else TextAlign.Start)
    } else {
        val button = if (lineNumber == null) Modifier else Modifier.semantics { contentDescription = "Show English for line $lineNumber" }
        QuietButton("Show English", { shown = true }, button, icon = Icons.Filled.Visibility)
    }
}

/**
 * Draws [words] with the learner's gaps and colours. Particles sit close to their word, and a line
 * breaks between words. [spoken] is what TalkBack reads; null hides the text from it. [onWord] makes
 * the words tappable: a tap opens the nearest one, so a one-kana word is as easy to hit as a long one.
 */
@Composable
internal fun WordsText(
    words: List<LineWord>, spoken: String?, gap: WordGap, style: TextStyle, modifier: Modifier = Modifier, color: Color = Ri.c.textPrimary,
    center: Boolean = false, ruby: Boolean = false, highlight: Int? = null, mark: String? = null,
    spokenPrefix: String? = null, onWord: ((LineWord) -> Unit)? = null,
) {
    val t = Ri.c
    val d = Ri.display
    val open by rememberUpdatedState(onWord)
    fun marked(text: String) = buildAnnotatedString {
        append(text)
        if (mark != null) Regex.fromLiteral(mark).findAll(text).forEach { addStyle(SpanStyle(color = t.onPrimaryContainer, background = t.primaryContainer, fontWeight = FontWeight.Bold), it.range.first, it.range.last + 1) }
    }
    val first = words.firstOrNull()
    val tappable = onWord != null && first != null
    val places = remember(words) { arrayOfNulls<Rect>(words.size) }
    val space = with(LocalDensity.current) { (style.fontSize * gap.em).roundToPx() }
    Layout(
        content = {
            words.forEachIndexed { i, w ->
                val inkColor = if (d.colourWords && i % 2 == 1) t.info else color
                val wordStyle = if (d.underlineWords && tappable) style.copy(textDecoration = TextDecoration.Underline) else style
                val on = highlight != null && (highlight == -1 || highlight in w.start until w.end)
                val word = if (on) Modifier.clip(Radius.sm).background(t.primary) else Modifier
                if (!ruby || w.pieces.all { it.ruby == null }) Text(marked(w.written), word, style = wordStyle, color = if (on) t.onPrimary else inkColor)
                else FlowRow(word) {
                    for (p in w.pieces) Column(Modifier.align(Alignment.Bottom), horizontalAlignment = Alignment.CenterHorizontally) {
                        p.ruby?.let { Text(it, style = Ri.jp.ruby(style), color = if (on) t.onPrimary else t.reading) }
                        Text(marked(p.text), style = wordStyle, color = if (on) t.onPrimary else inkColor)
                    }
                }
            }
        },
        modifier = modifier
            .then(if (!tappable) Modifier else Modifier.wordTaps(words, { open?.invoke(first) }) { at -> nearest(places, at)?.let { open?.invoke(words[it]) } })
            .clearAndSetSemantics {
                if (spoken != null) {
                    text = if (spokenPrefix == null) japanese(spoken) else buildAnnotatedString {
                        append(spokenPrefix)
                        append(": ")
                        append(japanese(spoken))
                    }
                    if (highlight != null) testTag = "speech-offset-$highlight"
                    if (tappable) onClick("Look up its words") { open?.invoke(first); true }
                }
            },
    ) { items, constraints ->
        val max = constraints.maxWidth
        val placed = items.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        // A particle stays on the line of its word: a new line starts at a gap, unless a phrase is wider than a whole line.
        val rows = ArrayList<IntRange>()
        val lefts = IntArray(placed.size)
        var x = 0
        var i = 0
        while (i < placed.size) {
            var end = i + 1
            while (end < placed.size && words[end].attached) end++
            val width = (i until end).sumOf { placed[it].width }
            if (x > 0 && x + space + width > max) x = 0 else if (x > 0) x += space
            for (k in i until end) {
                if (x > 0 && x + placed[k].width > max) x = 0
                if (x == 0) rows += k..k else rows[rows.lastIndex] = rows.last().first..k
                lefts[k] = x
                x += placed[k].width
            }
            i = end
        }
        fun width(row: IntRange) = lefts[row.last] + placed[row.last].width
        fun height(row: IntRange) = row.maxOf { placed[it].height }
        val wide = constraints.constrainWidth(rows.maxOfOrNull(::width) ?: 0)
        val tall = rows.sumOf(::height)
        val high = constraints.constrainHeight(tall)
        layout(wide, high) {
            var y = (high - tall) / 2
            for (row in rows) {
                val left = if (center) (wide - width(row)) / 2 else 0
                val bottom = y + height(row)
                for (k in row) {
                    val p = placed[k]
                    p.place(left + lefts[k], bottom - p.height)
                    places[k] = Rect(Offset((left + lefts[k]).toFloat(), (bottom - p.height).toFloat()), Size(p.width.toFloat(), p.height.toFloat()))
                }
                y = bottom
            }
        }
    }
}

/** What TalkBack offers on Japanese whose words open. */
internal const val LOOK_UP = "Look up its words"

/** Makes the words of a text open: by touch the tapped one, from a keyboard the [first]. [key] is what the text shows. */
@Composable
internal fun Modifier.wordTaps(key: Any?, first: () -> Unit, tap: (Offset) -> Unit): Modifier {
    val focus = remember { MutableInteractionSource() }
    val focused by focus.collectIsFocusedAsState()
    val onTap by rememberUpdatedState(tap)
    return this
        .then(if (focused) Modifier.border(2.dp, Ri.c.primary, Radius.sm) else Modifier)
        .heightIn(min = 48.dp)
        .onKeyEvent { e ->
            if (e.type == KeyEventType.KeyUp && (e.key == Key.Enter || e.key == Key.DirectionCenter || e.key == Key.NumPadEnter)) { first(); true } else false
        }
        .focusable(interactionSource = focus)
        .pointerInput(key) { detectTapGestures { onTap(it) } }
}

/** The place closest to [at], judged by row first so a tap in the space beside a word stays on its line. */
private fun nearest(places: Array<Rect?>, at: Offset): Int? {
    fun away(v: Float, from: Float, to: Float) = if (v < from) from - v else if (v > to) v - to else 0f
    return places.indices.filter { places[it] != null }.minByOrNull { i ->
        val r = checkNotNull(places[i])
        away(at.y, r.top, r.bottom) * 10 + away(at.x, r.left, r.right)
    }
}

/** Offsets always refer to the unmodified source. Presentation gaps never enter the speech text. */
@Composable
internal fun LineText(
    line: StudyLine, key: String, active: IntRange?, size: androidx.compose.ui.unit.TextUnit,
    spaced: Boolean, markers: Boolean, ruby: Boolean, inspect: (Int) -> Unit,
) {
    val form = line.forms.getValue(key)
    val text = form.text
    val ranges = remember(line, key) { line.spans.mapNotNull { it[key] }.sortedBy { it.first } }
    val style = androidx.compose.material3.LocalTextStyle.current.copy(
        color = Ri.c.textPrimary, fontSize = size, lineHeight = size * Ri.display.lineGap.factor,
        localeList = androidx.compose.ui.text.intl.LocaleList(form.language),
    )
    val ink = Ri.c
    if (ruby) {
        val words = remember(line, markers) {
            ranges.mapIndexed { i, range ->
                val start = if (i == 0) 0 else range.first
                val end = ranges.getOrNull(i+1)?.first ?: text.length
                val kana = line.forms.getValue("kana").text.substring(line.token(key, range.first)!!.getValue("kana"))
                val base = text.substring(range)
                val pieces = buildList {
                    if (start < range.first) add(Piece(text.substring(start, range.first)))
                    add(Piece(base, kana.takeUnless { it == base }))
                    if (range.last+1 < end) add(Piece(text.substring(range.last+1, end)))
                    if (markers && i < ranges.lastIndex) add(Piece("·"))
                }
                LineWord(range.first, end, kana, pieces)
            }
        }
        val whole = active == text.indices
        WordsText(words, text, if (spaced) Ri.display.wordGap else WordGap.NONE, style,
            modifier = if (whole) Modifier.background(ink.primaryContainer) else Modifier,
            ruby = true, highlight = active?.first, onWord = { inspect(it.start) })
        return
    }
    val current by rememberUpdatedState(inspect)
    val annotated = remember(text, ranges, active, markers, spaced, ink) {
        buildAnnotatedString {
            fun part(from: Int, until: Int, word: Boolean = false) {
                if (from >= until) return
                val start = length
                if (word) {
                    withLink(LinkAnnotation.Clickable("study-$from") { current(from) }) {
                        append(text.substring(from, until))
                    }
                } else {
                    append(text.substring(from, until))
                    if (ranges.isEmpty()) addStyle(
                        SpanStyle(color = ink.primary, textDecoration = TextDecoration.Underline), start, length,
                    )
                }
                if (active != null && active.first < until && active.last >= from) addStyle(
                    SpanStyle(color = ink.onPrimary, background = ink.primary),
                    start + maxOf(0, active.first - from), start + minOf(until, active.last + 1) - from)
            }
            var pos = 0
            for ((i, range) in ranges.withIndex()) {
                part(pos, range.first)
                if (i > 0) {
                    if (markers) append("·")
                    if (spaced) append("\u2002")
                }
                part(range.first, range.last + 1, word = true)
                pos = range.last+1
            }
            part(pos, text.length)
        }
    }
    // Inline links keep direct touch and keyboard lookup. Announce one intact sentence, with
    // a full-size action to open it and step through every aligned word in the sheet.
    val spoken = remember(text, form.language) { AnnotatedString(text, SpanStyle(localeList = style.localeList)) }
    Box(
        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(onClickLabel = stringResource(R.string.lib_sentence)) { current(-1) }
            .clearAndSetSemantics { this.text = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Text(annotated, style = style)
    }
}

@Composable
private fun spokenRange(id: String?, text: String, lang: Lang, mapping: SpokenPosition): IntRange? {
    val context = LocalContext.current
    val flow = remember(context, id, text, lang, mapping) {
        val prefs = context.getSharedPreferences("study", android.content.Context.MODE_PRIVATE)
        context.graph.spoken.map { frame ->
            if (frame == null || frame.lang != lang || frame.text != text ||
                (frame.id != null && id != frame.id) || !prefs.getBoolean("highlight", true)) null
            else mapping.at(frame.position, frame.duration, frame.offset)
        }.distinctUntilChanged()
    }
    return flow.collectAsStateWithLifecycle(initialValue = null).value
}

@Composable
internal fun spokenJapanese(line: LineShown, words: List<LineWord>): Int? {
    val mapping = remember(line, words) { SpokenPosition.japanese(line.written, words, WordCut.read(line.cuts)) }
    val range = spokenRange(line.id, line.written, Lang.JA, mapping) ?: return null
    return if (words.size > 1 && range.last >= words.last().end - 1 && range.first == words.first().start) -1 else range.first
}

internal fun latinRange(words: List<LineWord>, active: Int?, text: String): IntRange? {
    if (active == null) return null
    val parts = Regex("""\S+""").findAll(text).toList()
    if (parts.size != words.size || active == -1) return text.indices
    return parts.getOrNull(words.indexOfFirst { active in it.start until it.end })?.range
}

@Composable
internal fun accented(text: AnnotatedString, range: IntRange?): AnnotatedString {
    if (range == null) return text
    val ink = Ri.c
    return buildAnnotatedString {
        append(text)
        addStyle(SpanStyle(color = ink.onPrimary, background = ink.primary), range.first, range.last + 1)
    }
}
