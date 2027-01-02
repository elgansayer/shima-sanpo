package com.elgansayer.shimasanpo.ui.words

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import com.elgansayer.shimasanpo.ui.theme.LocalTextScale
import com.elgansayer.shimasanpo.ui.theme.Ri

internal fun languageText(text: String, language: String): AnnotatedString =
    AnnotatedString(text, SpanStyle(localeList = LocaleList(language)))

/**
 * Each form is its own paragraph. Its direction follows the first strong character, with the
 * form's locale for text without one. Tagging the span also provides the voice locale to TalkBack.
 */
@Composable
internal fun studyTextStyle(
    language: String,
    style: TextStyle = LocalTextStyle.current,
    size: TextUnit = TextUnit.Unspecified,
): TextStyle {
    val scaledSize = if (size.isSpecified) size * LocalTextScale.current else style.fontSize
    val japaneseScript = language.substringBefore('-').equals("ja", true) &&
        !language.substringAfter('-', "").substringBefore('-').equals("Latn", true)
    return style.copy(
        fontSize = scaledSize,
        lineHeight = if (scaledSize.isSpecified) scaledSize * Ri.display.lineGap.factor else style.lineHeight,
        fontFamily = if (japaneseScript) Ri.jp.inline.fontFamily else style.fontFamily,
        localeList = LocaleList(language),
        textDirection = TextDirection.Content,
    )
}

@Composable
internal fun StudyText(
    text: String,
    language: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    size: TextUnit = TextUnit.Unspecified,
    color: Color = Color.Unspecified,
    align: TextAlign = TextAlign.Unspecified,
) {
    val tagged = remember(text, language) { languageText(text, language) }
    Text(tagged, modifier, color = color, textAlign = align, style = studyTextStyle(language, style, size))
}
