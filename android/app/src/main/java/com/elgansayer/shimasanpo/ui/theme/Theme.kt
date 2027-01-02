package com.elgansayer.shimasanpo.ui.theme

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RippleThemeConfiguration
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.elgansayer.shimasanpo.R
import com.elgansayer.shimasanpo.data.AppearanceTuning
import com.elgansayer.shimasanpo.core.display.AppFont
import com.elgansayer.shimasanpo.core.display.DisplaySettings
import com.elgansayer.shimasanpo.core.display.JapaneseFont

/**
 * A colour family. [fg] reads as text and icons on every surface (4.5:1 or more); [container] is a
 * tinted fill for tags, icon tiles and selected cards, on which [fg] and textPrimary both read.
 */
@Immutable
data class Accent(val fg: Color, val container: Color)

/**
 * Colour tokens ("Matcha"). Text pairs are checked by ThemeContrastTest: primary and secondary text
 * reach at least 6:1 on every surface, accents 4.5:1, and [borderStrong] 3:1 for controls. There is
 * deliberately no fainter text colour.
 */
@Immutable
data class RiColors(
    /** Screen background. */
    val bg: Color,
    /** Cards. */
    val surface1: Color,
    /** Inputs, selected options and areas nested in a card. */
    val surface2: Color,
    /** Pressed states and segmented-control tracks. */
    val surface3: Color,
    /** Card edges and dividers. Decorative: never the only cue for a control. */
    val borderSubtle: Color,
    /** Edges of controls: inputs, secondary buttons, unselected options. */
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    /** One filled button per area, selection, progress. */
    val primary: Color,
    val onPrimary: Color,
    /** Tonal buttons and selected options; text on it is [onPrimaryContainer] or [primary]. */
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val info: Color,
    val warning: Color,
    val danger: Color,
    val onDanger: Color,
    /** Kana readings and romaji under Japanese, so they stand apart from the line and its meaning. */
    val reading: Color,
    val green: Accent,
    val blue: Accent,
    val violet: Accent,
    val amber: Accent,
    val pink: Accent,
    val dark: Boolean,
) {
    /** JLPT levels keep one colour everywhere: N5 green, N4 blue, N3 violet, N2 amber; personal islands pink. */
    fun level(level: String?): Accent = when (level?.trim()?.uppercase()) {
        "N5" -> green; "N4" -> blue; "N3" -> violet; "N2" -> amber; "MINE" -> pink
        else -> green
    }
}

val DarkTokens = RiColors(
    bg = Color(0xFF071B1C), surface1 = Color(0xFF112E2F), surface2 = UiTokens.Dark.surface2, surface3 = Color(0xFF254443),
    borderSubtle = UiTokens.Dark.borderSubtle, borderStrong = Color(0xFF88ABA5),
    textPrimary = UiTokens.Dark.textPrimary, textSecondary = UiTokens.Dark.textSecondary,
    primary = UiTokens.Dark.primary, onPrimary = UiTokens.Dark.onPrimary,
    primaryContainer = Color(0xFF0D4A39), onPrimaryContainer = Color(0xFFD7FFF1),
    info = Color(0xFF96C9FF), warning = Color(0xFFFFBF75), danger = Color(0xFFFF9DA0), onDanger = Color(0xFF3A0A0C),
    reading = Color(0xFFB2D8FF),
    green = Accent(UiTokens.Dark.green, UiTokens.Dark.greenContainer),
    blue = Accent(UiTokens.Dark.blue, UiTokens.Dark.blueContainer),
    violet = Accent(UiTokens.Dark.violet, UiTokens.Dark.violetContainer),
    amber = Accent(UiTokens.Dark.amber, UiTokens.Dark.amberContainer),
    pink = Accent(UiTokens.Dark.pink, UiTokens.Dark.pinkContainer),
    dark = true,
)

val LightTokens = RiColors(
    bg = Color(0xFFF2FBF7), surface1 = Color(0xFFFFFFFF), surface2 = UiTokens.Light.surface2, surface3 = Color(0xFFDFF0EF),
    borderSubtle = UiTokens.Light.borderSubtle, borderStrong = Color(0xFF607D7C),
    textPrimary = UiTokens.Light.textPrimary, textSecondary = UiTokens.Light.textSecondary,
    primary = UiTokens.Light.primary, onPrimary = UiTokens.Light.onPrimary,
    primaryContainer = Color(0xFFB1F3D9), onPrimaryContainer = Color(0xFF06392E),
    info = Color(0xFF1854AB), warning = Color(0xFF7A4A00), danger = Color(0xFFA12A2A), onDanger = Color(0xFFFFFFFF),
    reading = Color(0xFF194E96),
    green = Accent(UiTokens.Light.green, UiTokens.Light.greenContainer),
    blue = Accent(UiTokens.Light.blue, UiTokens.Light.blueContainer),
    violet = Accent(UiTokens.Light.violet, UiTokens.Light.violetContainer),
    amber = Accent(UiTokens.Light.amber, UiTokens.Light.amberContainer),
    pink = Accent(UiTokens.Light.pink, UiTokens.Light.pinkContainer),
    dark = false,
)

/** White on pure black. Every text and accent pair in the three high-contrast themes is 7:1 or more. */
val BlackTokens = RiColors(
    bg = Color(0xFF000000), surface1 = Color(0xFF0B0B0B), surface2 = Color(0xFF161616), surface3 = Color(0xFF242424),
    borderSubtle = Color(0xFF8C8C8C), borderStrong = Color(0xFFFFFFFF),
    textPrimary = Color(0xFFFFFFFF), textSecondary = Color(0xFFE4E4E4),
    primary = Color(0xFF8DF5AB), onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF0C3A1B), onPrimaryContainer = Color(0xFFFFFFFF),
    info = Color(0xFFA9D2FF), warning = Color(0xFFFFC98A), danger = Color(0xFFFFB3B5), onDanger = Color(0xFF000000),
    reading = Color(0xFFB5DAFF),
    green = Accent(Color(0xFF8DF5AB), Color(0xFF0A2A14)),
    blue = Accent(Color(0xFFA9D2FF), Color(0xFF0A2038)),
    violet = Accent(Color(0xFFDFC5FF), Color(0xFF271A3C)),
    amber = Accent(Color(0xFFFFC98A), Color(0xFF331F08)),
    pink = Accent(Color(0xFFFFB9D1), Color(0xFF381624)),
    dark = true,
)

/** Yellow on pure black. */
val YellowTokens = RiColors(
    bg = Color(0xFF000000), surface1 = Color(0xFF0C0B00), surface2 = Color(0xFF1A1800), surface3 = Color(0xFF292600),
    borderSubtle = Color(0xFF8F8736), borderStrong = Color(0xFFFFEE33),
    textPrimary = Color(0xFFFFEE33), textSecondary = Color(0xFFFFF29A),
    primary = Color(0xFFFFEE33), onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF3D3800), onPrimaryContainer = Color(0xFFFFF7B8),
    info = Color(0xFFA9E4FF), warning = Color(0xFFFFCB8C), danger = Color(0xFFFFB8B8), onDanger = Color(0xFF000000),
    reading = Color(0xFF9FEBFF),
    green = Accent(Color(0xFF9DF7B2), Color(0xFF0A2A14)),
    blue = Accent(Color(0xFF9FEBFF), Color(0xFF062430)),
    violet = Accent(Color(0xFFE3CCFF), Color(0xFF271A3C)),
    amber = Accent(Color(0xFFFFCB8C), Color(0xFF331F08)),
    pink = Accent(Color(0xFFFFBFD5), Color(0xFF381624)),
    dark = true,
)

/** Black on pure white. */
val PaperTokens = RiColors(
    bg = Color(0xFFFFFFFF), surface1 = Color(0xFFFFFFFF), surface2 = Color(0xFFF6F6F6), surface3 = Color(0xFFEAEAEA),
    borderSubtle = Color(0xFF767676), borderStrong = Color(0xFF000000),
    textPrimary = Color(0xFF000000), textSecondary = Color(0xFF262626),
    primary = Color(0xFF0B4521), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD5F2DD), onPrimaryContainer = Color(0xFF000000),
    info = Color(0xFF0B3F7A), warning = Color(0xFF5C3300), danger = Color(0xFF7F1010), onDanger = Color(0xFFFFFFFF),
    reading = Color(0xFF0B3F7A),
    green = Accent(Color(0xFF0B4521), Color(0xFFE0F5E6)),
    blue = Accent(Color(0xFF0B3F7A), Color(0xFFE4EEFB)),
    violet = Accent(Color(0xFF4B2480), Color(0xFFF0E8FA)),
    amber = Accent(Color(0xFF5C3300), Color(0xFFFCEBD8)),
    pink = Accent(Color(0xFF7A1840), Color(0xFFFCE6EE)),
    dark = false,
)

/** Brown on warm cream: strong contrast without white glare. */
val CreamTokens = RiColors(
    bg = Color(0xFFF5EAD3), surface1 = Color(0xFFFFF8E8), surface2 = Color(0xFFFAF0DA), surface3 = Color(0xFFEBDDC0),
    borderSubtle = Color(0xFFCBB98F), borderStrong = Color(0xFF7D6A48),
    textPrimary = Color(0xFF2A1D0C), textSecondary = Color(0xFF4C3B22),
    primary = Color(0xFF1D5230), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9E8C6), onPrimaryContainer = Color(0xFF12301C),
    info = Color(0xFF1C4F88), warning = Color(0xFF6E3F00), danger = Color(0xFF8F2222), onDanger = Color(0xFFFFFFFF),
    reading = Color(0xFF174A80),
    green = Accent(Color(0xFF1D5230), Color(0xFFDDEBCB)),
    blue = Accent(Color(0xFF1C4F88), Color(0xFFDDE6EC)),
    violet = Accent(Color(0xFF5B3590), Color(0xFFEBE0EE)),
    amber = Accent(Color(0xFF7A3D00), Color(0xFFF9E0BE)),
    pink = Accent(Color(0xFF8F2A50), Color(0xFFF6DDDD)),
    dark = false,
)

/** Spacing scale (4dp steps). Screens use [gutter] at their edges. */
object Space {
    val xs = 4.dp
    val sm = UiTokens.spaceSmall.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp
    /** Screen edge padding on phones. */
    val gutter @Composable get() = Ri.density.padding * Ri.unitScale
    /** Inside a card. */
    val card @Composable get() = (Ri.density.padding + Ri.tuning.spacing.offset.dp) * Ri.unitScale
    val cardGap @Composable get() = (md + Ri.tuning.spacing.offset.dp) * Ri.unitScale
}

/** Corner radii. A shape nested inside another uses the outer radius minus the inset. */
object Radius {
    /** Tags, chips, segmented-control items. */
    val sm = RoundedCornerShape(8.dp)
    /** Buttons, inputs, option tiles, segmented-control tracks. */
    val md = RoundedCornerShape(UiTokens.radiusMedium.dp)
    /** Cards, sheets, dialogs. */
    val lg = RoundedCornerShape(16.dp)
}

private val ShapeScale = Shapes(extraSmall = Radius.sm, small = Radius.sm, medium = Radius.md, large = Radius.lg, extraLarge = Radius.lg)

/**
 * UI text never goes below 13sp; reading text is 14sp or more. [scale] is the learner's app text
 * size; Android's own font size applies on top of it.
 */
internal fun typography(t: RiColors, scale: Float = 1f, font: FontFamily? = null, bold: Boolean = false) = Typography(
    displaySmall = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.5).sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, lineHeight = 32.sp),
    headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    titleSmall = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = t.textSecondary),
    labelLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp, lineHeight = 18.sp),
).let { if (scale == 1f && font == null && !bold) it else it.mapped { s -> s.scaled(scale).copy(fontFamily = font, fontWeight = if (bold) s.fontWeight.bolder() else s.fontWeight) } }

internal fun TextStyle.scaled(f: Float) = if (f == 1f) this else copy(fontSize = fontSize * f, lineHeight = lineHeight * f)

/** One clear step heavier: normal text becomes bold, and headings extra bold. */
internal fun FontWeight?.bolder(): FontWeight = if ((this ?: FontWeight.Normal).weight < FontWeight.SemiBold.weight) FontWeight.Bold else FontWeight.ExtraBold

private fun Typography.mapped(f: (TextStyle) -> TextStyle) = copy(
    displayLarge = f(displayLarge), displayMedium = f(displayMedium), displaySmall = f(displaySmall),
    headlineLarge = f(headlineLarge), headlineMedium = f(headlineMedium), headlineSmall = f(headlineSmall),
    titleLarge = f(titleLarge), titleMedium = f(titleMedium), titleSmall = f(titleSmall),
    bodyLarge = f(bodyLarge), bodyMedium = f(bodyMedium), bodySmall = f(bodySmall),
    labelLarge = f(labelLarge), labelMedium = f(labelMedium), labelSmall = f(labelSmall),
)

private val ClearJapanese = FontFamily(Font(R.font.biz_udpgothic_regular, FontWeight.Normal), Font(R.font.biz_udpgothic_bold, FontWeight.Bold))

@OptIn(ExperimentalTextApi::class)
private val ClearLatin = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold).map { w ->
        Font(R.font.atkinson_hyperlegible_next, w, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))
    },
)

val JA = LocaleList("ja-JP")

/** The Player's line size in sp for the web `fontSize` setting (30 to 68 px). */
fun jaSize(webPx: Double): Float = (webPx.toFloat() * 0.62f).coerceIn(20f, 44f)

/**
 * Japanese text styles. They carry the ja-JP locale, so kanji use Japanese glyph forms on phones set
 * to another language, and they follow the learner's size, spacing, font and weight. [scale] is the
 * size of all text: Japanese grows with the rest, and its own size is what it has next to it.
 */
@Immutable
<<<<<<< HEAD
class JpType(webPx: Double, val display: DisplaySettings = DisplaySettings(), private val studyScale: Float = 1f) {
    val heroSp = if (display.japaneseSp > 0) display.japaneseSp.toFloat() else jaSize(webPx)
||||||| 5d0509b
class JpType(webPx: Double, val display: DisplaySettings = DisplaySettings()) {
    val heroSp = if (display.japaneseSp > 0) display.japaneseSp.toFloat() else jaSize(webPx)
=======
class JpType(webPx: Double, val display: DisplaySettings = DisplaySettings(), scale: Float = 1f) {
    /** The size the learner chose for Japanese, before the size of all text. */
    val chosenSp = if (display.japaneseSp > 0) display.japaneseSp.toFloat() else jaSize(webPx)
    val heroSp = (chosenSp * scale).coerceAtMost(MAX_SP)
>>>>>>> pr108
    private val font = if (display.japaneseFont == JapaneseFont.CLEAR) ClearJapanese else null
    private fun style(size: Float, line: Float = display.lineGap.factor) = TextStyle(
        fontSize = size.sp, lineHeight = (size * line).sp, localeList = JA, letterSpacing = display.letterGap.em.em,
        fontFamily = font, fontWeight = if (display.bold) FontWeight.Bold else FontWeight.Normal,
    )

    /** The line being studied or played. */
    val hero = style(heroSp * studyScale).let { if (display.bold) it else it.copy(fontWeight = FontWeight.Medium) }
    /** Lines in lists and practice prompts. */
    val body = style(maxOf(18f, heroSp * 0.75f) * studyScale)
    /** Japanese inside running text. */
    val inline = style(maxOf(16f, heroSp * 0.6f) * studyScale)
    /** The kana reading under a line. */
    val reading = style(maxOf(12f, inline.fontSize.value * display.readingScale / 100f))

    /** Furigana for [base]: 60% of its size at the usual reading size, never below 12sp. */
    fun ruby(base: TextStyle): TextStyle {
        val size: TextUnit = base.fontSize
        val baseSp = if (size.isSpecified) size.value else 16f
        return style(maxOf(12f, baseSp * 0.6f * display.readingScale / 100f), 1.2f)
    }

    companion object {
        /** Above this a phone shows three or four kana in a row, and more size only hides the line. */
        const val MAX_SP = 120f
    }
}

val LocalRi = staticCompositionLocalOf { DarkTokens }
val LocalJp = staticCompositionLocalOf { JpType(44.0) }
private val LocalUiDensity = staticCompositionLocalOf { UiDensity.DEFAULT }
private val LocalStudyTypography = staticCompositionLocalOf { typography(DarkTokens) }
private val LocalAppearanceTuning = staticCompositionLocalOf { AppearanceTuning() }
val LocalTextScale = staticCompositionLocalOf { 1f }

object Ri {
    val density: UiDensity @Composable get() = LocalUiDensity.current
    val tuning: AppearanceTuning @Composable get() = LocalAppearanceTuning.current
    val unitScale: Float @Composable get() = tuning.uiScale / 100f
    val control @Composable get() = (density.control * unitScale).coerceAtLeast(48.dp)
    val row @Composable get() = (density.row * unitScale).coerceAtLeast(48.dp)
    val rowPadding @Composable get() = density.rowPadding * unitScale
    val tile @Composable get() = density.tile * unitScale
    val studyScale: Float @Composable get() = tuning.studyScale / 100f
    val c: RiColors @Composable get() = LocalRi.current
    val jp: JpType @Composable get() = LocalJp.current
    /** How the learner wants lines shown. */
    val display: DisplaySettings @Composable get() = LocalJp.current.display
    /** The English of a line, and romaji, at the sizes chosen for them. */
<<<<<<< HEAD
    val english: TextStyle @Composable get() = LocalStudyTypography.current.bodyLarge.scaled(display.englishScale / 100f)
    val romaji: TextStyle @Composable get() = LocalStudyTypography.current.bodyMedium.scaled(display.romajiScale / 100f)
    /** Android's font size times the app text size: what layouts compare against to stack or wrap. */
||||||| 5d0509b
    val english: TextStyle @Composable get() = MaterialTheme.typography.bodyLarge.scaled(display.englishScale / 100f)
    val romaji: TextStyle @Composable get() = MaterialTheme.typography.bodyMedium.scaled(display.romajiScale / 100f)
    /** Android's font size times the app text size: what layouts compare against to stack or wrap. */
=======
    val english: TextStyle @Composable get() = MaterialTheme.typography.bodyLarge.scaled(display.englishScale / 100f)
    val romaji: TextStyle @Composable get() = MaterialTheme.typography.bodyMedium.scaled(display.romajiScale / 100f)
    /** Android's font size times the size of all text: what layouts compare against to stack or wrap. */
>>>>>>> pr108
    val fontScale: Float @Composable get() = LocalDensity.current.fontScale * LocalTextScale.current
    /** How much icons grow with the text: enough to stay in proportion, and still inside a 48dp button. */
    val iconScale: Float @Composable get() = fontScale.coerceIn(1f, 1.4f) * tuning.iconSize.factor
}

/** The learner's appearance choice. [help] says what it looks like, for anyone who cannot see the sample. */
enum class ThemeMode(val key: String, val label: String, val help: String) {
    SYSTEM("system", "System", "Follows the phone"),
    LIGHT("light", "Light", "Deep teal on white"),
    DARK("dark", "Dark", "Mint on deep teal"),
    PAPER("paper", "Black on white", "Highest contrast, light"),
    BLACK("black", "White on black", "Highest contrast, dark"),
    YELLOW("yellow", "Yellow on black", "High contrast, low glare"),
    CREAM("cream", "Cream", "Brown on warm paper"),
    MIDNIGHT("midnight", "Midnight", "Blue on deep teal"),
    OLED("oled", "OLED", "White on pure black"),
    MATCHA("matcha", "Matcha", "Green on a pale mint surface"),
    SAKURA("sakura", "Sakura", "Rose accents on a light surface"),
    OCEAN("ocean", "Ocean", "Blue accents on a light surface"),
    CONTRAST("contrast", "High contrast", "Yellow on pure black");

    val supportsAccent: Boolean get() = this in setOf(SYSTEM, LIGHT, DARK, MIDNIGHT, OLED, MATCHA, SAKURA, OCEAN)

    fun tokens(systemDark: Boolean, accent: ThemeAccent, customAccent: String? = null): RiColors {
        val base = tokens(systemDark)
        return if (!supportsAccent) base else if (customAccent != null) customPrimary(base, customAccent) else accent.apply(base)
    }

    /** The colours of this theme; the system theme is Light or Dark. */
    fun tokens(systemDark: Boolean): RiColors = when (this) {
        SYSTEM -> if (systemDark) DarkTokens else LightTokens
        LIGHT -> LightTokens
        DARK -> DarkTokens
        PAPER -> PaperTokens
        BLACK -> BlackTokens
        YELLOW -> YellowTokens
        CREAM -> CreamTokens
        MIDNIGHT -> ThemeAccent.BLUE.apply(DarkTokens)
        OLED -> BlackTokens
        MATCHA -> LightTokens.copy(surface1 = LightTokens.surface2)
        SAKURA -> ThemeAccent.PINK.apply(LightTokens)
        OCEAN -> ThemeAccent.BLUE.apply(LightTokens)
        CONTRAST -> YellowTokens
    }

    companion object {
        /**
         * The stored choice, or for learners who never chose here: light if they turned dark mode off
         * in the web app (its default was dark), otherwise the system setting.
         */
        fun of(key: String, webDark: Boolean?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: if (webDark == false) LIGHT else SYSTEM
    }
}

@Composable
fun ShimaSanpoTheme(
    t: RiColors = if (isSystemInDarkTheme()) DarkTokens else LightTokens, jpWebPx: Double = 44.0, textScale: Float = 1f,
    display: DisplaySettings = DisplaySettings(), density: UiDensity = UiDensity.DEFAULT, tuning: AppearanceTuning = AppearanceTuning(), content: @Composable () -> Unit,
) {
    val base = if (t.dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = t.primary, onPrimary = t.onPrimary, primaryContainer = t.primaryContainer, onPrimaryContainer = t.onPrimaryContainer,
        inversePrimary = if (t.dark) LightTokens.primary else DarkTokens.primary,
        secondary = t.info, onSecondary = t.onPrimary,
        secondaryContainer = t.primaryContainer, onSecondaryContainer = t.onPrimaryContainer,
        tertiary = t.warning,
        background = t.bg, onBackground = t.textPrimary, surface = t.bg, onSurface = t.textPrimary,
        surfaceVariant = t.surface2, onSurfaceVariant = t.textSecondary, surfaceTint = Color.Transparent,
        surfaceContainerLowest = t.bg, surfaceContainerLow = t.surface1, surfaceContainer = t.surface1,
        surfaceContainerHigh = t.surface2, surfaceContainerHighest = t.surface3,
        inverseSurface = t.textPrimary, inverseOnSurface = t.bg,
        outline = t.borderStrong, outlineVariant = t.borderSubtle,
        error = t.danger, onError = t.onDanger,
    )
<<<<<<< HEAD
    val jp = remember(jpWebPx, display, tuning.studyScale) { JpType(jpWebPx, display, tuning.studyScale / 100f) }
||||||| 5d0509b
    val jp = remember(jpWebPx, display) { JpType(jpWebPx, display) }
=======
    val jp = remember(jpWebPx, display, textScale) { JpType(jpWebPx, display, textScale) }
>>>>>>> pr108
    val type = remember(t, textScale, display.appFont, display.bold) {
        typography(t, textScale, if (display.appFont == AppFont.CLEAR) ClearLatin else null, display.bold)
    }
    val studyType = remember(t, display.appFont, display.bold) {
        typography(t, 1f, if (display.appFont == AppFont.CLEAR) ClearLatin else null, display.bold)
    }
    val focusColours = remember(t) { RippleConfiguration(focus = RippleConfiguration.Focus.InsetRing(outerStrokeColor = t.textPrimary, innerStrokeColor = t.bg)) }
    CompositionLocalProvider(LocalRi provides t, LocalJp provides jp, LocalTextScale provides textScale, LocalUiDensity provides density, LocalAppearanceTuning provides tuning, LocalStudyTypography provides studyType) {
        MaterialTheme(colorScheme = scheme, typography = type, shapes = ShapeScale) {
            CompositionLocalProvider(LocalRippleThemeConfiguration provides FOCUS_RING, LocalRippleConfiguration provides focusColours, content = content)
        }
    }
}

/**
 * A ring of two colours around whatever the keyboard, a switch or a remote has reached. Material's
 * usual sign of focus is a faint tint, too weak to find with low vision.
 */
@OptIn(ExperimentalMaterial3Api::class)
private val FOCUS_RING = RippleThemeConfiguration(RippleThemeConfiguration.Focus.InsetRing(outerStrokeInset = 0.dp, outerStrokeWidth = 3.dp, innerStrokeInset = 3.dp, innerStrokeWidth = 2.dp))
