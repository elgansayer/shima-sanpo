package com.elgansayer.shimasanpo.core.display

import com.elgansayer.shimasanpo.core.content.bool
import com.elgansayer.shimasanpo.core.content.int
import com.elgansayer.shimasanpo.core.content.str
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Space between kana. [em] is a share of the character size. */
enum class LetterGap(val key: String, val label: String, val em: Float) {
    NONE("none", "None", 0f), NARROW("narrow", "Narrow", 0.03f), NORMAL("normal", "Normal", 0.07f),
    WIDE("wide", "Wide", 0.14f), WIDEST("widest", "Extra wide", 0.24f);

    companion object { fun of(key: String?) = entries.firstOrNull { it.key == key } }
}

/** Space between words. [NONE] runs words together, as Japanese is normally printed. */
enum class WordGap(val key: String, val label: String, val em: Float) {
    NONE("none", "None", 0f), NARROW("narrow", "Narrow", 0.25f), NORMAL("normal", "Normal", 0.5f),
    WIDE("wide", "Wide", 0.9f), WIDEST("widest", "Extra wide", 1.4f);

    companion object { fun of(key: String?) = entries.firstOrNull { it.key == key } }
}

/** Space between lines of Japanese, as a multiple of the character size. */
enum class LineGap(val key: String, val label: String, val factor: Float) {
    COMPACT("compact", "Compact", 1.3f), COMFORT("comfort", "Comfort", 1.6f), EXTRA("extra", "Extra", 2.0f);

    companion object { fun of(key: String?) = entries.firstOrNull { it.key == key } }
}

/** Where the kana reading goes when kanji is shown. */
enum class KanaReading(val key: String, val label: String) {
    UNDER("under", "Under the line"), ABOVE("above", "Above the kanji"), OFF("off", "Hidden");

    companion object { fun of(key: String?) = entries.firstOrNull { it.key == key } }
}

enum class JapaneseFont(val key: String, val label: String) {
    PHONE("phone", "Phone font"), CLEAR("clear", "BIZ UDPGothic");

    companion object { fun of(key: String?) = entries.firstOrNull { it.key == key } }
}

enum class AppFont(val key: String, val label: String) {
    PHONE("phone", "Phone font"), CLEAR("clear", "Atkinson Hyperlegible");

    companion object { fun of(key: String?) = entries.firstOrNull { it.key == key } }
}

/**
 * How text looks on this phone. Native only: it is part of the Android backup and never of the
 * website's. Three choices also live in the website's settings and stay there: whether kanji shows
 * (`course.kanji`), romaji under lines (`settings.romaji`) and spaces between words
 * (`settings.spacing`, which [wordGap] refines).
 */
data class DisplaySettings(
    /** Size of the line being studied, in sp. 0 follows the website's `fontSize` setting. */
    val japaneseSp: Int = 0,
    /** Kana readings and furigana, in percent of their usual size. */
    val readingScale: Int = 100,
    val romajiScale: Int = 100,
    val englishScale: Int = 100,
    val letterGap: LetterGap = LetterGap.NARROW,
    val wordGap: WordGap = WordGap.NORMAL,
    val lineGap: LineGap = LineGap.COMFORT,
    val kanaReading: KanaReading = KanaReading.UNDER,
    /** Romaji in the Player; null follows the setting for lines. */
    val playerRomaji: Boolean? = null,
    /** Romaji in the window of a tapped word. */
    val wordRomaji: Boolean = true,
    /** False hides a tapped word's English until it is asked for. */
    val wordEnglish: Boolean = true,
    /** False hides the English of a line until it is tapped. */
    val englishShown: Boolean = true,
    /** Gives every other word a second colour, so words stand apart without wider gaps. */
    val colourWords: Boolean = false,
    /** Underlines each word, to show it can be tapped. */
    val underlineWords: Boolean = false,
    val japaneseFont: JapaneseFont = JapaneseFont.PHONE,
    val appFont: AppFont = AppFont.PHONE,
    val bold: Boolean = false,
    /** Two fingers change the size of all app text. */
    val pinch: Boolean = true,
) {
    fun toJson(): JsonObject = buildJsonObject {
        put("japaneseSp", japaneseSp); put("readingScale", readingScale); put("romajiScale", romajiScale); put("englishScale", englishScale)
        put("letterGap", letterGap.key); put("wordGap", wordGap.key); put("lineGap", lineGap.key); put("kanaReading", kanaReading.key)
        playerRomaji?.let { put("playerRomaji", it) }
        put("wordRomaji", wordRomaji); put("wordEnglish", wordEnglish); put("englishShown", englishShown); put("colourWords", colourWords); put("underlineWords", underlineWords)
        put("japaneseFont", japaneseFont.key); put("appFont", appFont.key); put("bold", bold); put("pinch", pinch)
    }

    companion object {
        val JAPANESE_SP = 18..96
        val PART_SCALE = 70..250

        /** Reads stored or imported settings; a missing or unknown value keeps the one in [base]. */
        fun from(o: JsonObject?, base: DisplaySettings = DisplaySettings()): DisplaySettings {
            if (o == null) return base
            fun scale(key: String, old: Int) = o.int(key)?.coerceIn(PART_SCALE) ?: old
            return DisplaySettings(
                japaneseSp = o.int("japaneseSp")?.let { if (it <= 0) 0 else it.coerceIn(JAPANESE_SP) } ?: base.japaneseSp,
                readingScale = scale("readingScale", base.readingScale),
                romajiScale = scale("romajiScale", base.romajiScale),
                englishScale = scale("englishScale", base.englishScale),
                letterGap = LetterGap.of(o.str("letterGap")) ?: base.letterGap,
                wordGap = WordGap.of(o.str("wordGap")) ?: base.wordGap,
                lineGap = LineGap.of(o.str("lineGap")) ?: base.lineGap,
                kanaReading = KanaReading.of(o.str("kanaReading")) ?: base.kanaReading,
                playerRomaji = o.bool("playerRomaji") ?: base.playerRomaji,
                wordRomaji = o.bool("wordRomaji") ?: base.wordRomaji,
                wordEnglish = o.bool("wordEnglish") ?: base.wordEnglish,
                englishShown = o.bool("englishShown") ?: base.englishShown,
                colourWords = o.bool("colourWords") ?: base.colourWords,
                underlineWords = o.bool("underlineWords") ?: base.underlineWords,
                japaneseFont = JapaneseFont.of(o.str("japaneseFont")) ?: base.japaneseFont,
                appFont = AppFont.of(o.str("appFont")) ?: base.appFont,
                bold = o.bool("bold") ?: base.bold,
                pinch = o.bool("pinch") ?: base.pinch,
            )
        }

        /** "Large and clear": one tap to big, bold, widely spaced text in the high-legibility fonts. */
        fun largeAndClear(from: DisplaySettings) = from.copy(
            japaneseSp = 44, readingScale = 130, romajiScale = 130, englishScale = 130,
            letterGap = LetterGap.WIDE, wordGap = WordGap.WIDE, lineGap = LineGap.EXTRA,
            japaneseFont = JapaneseFont.CLEAR, appFont = AppFont.CLEAR, bold = true,
        )
    }
}
