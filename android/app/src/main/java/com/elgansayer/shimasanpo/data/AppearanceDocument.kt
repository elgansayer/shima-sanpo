package com.elgansayer.shimasanpo.data

import com.elgansayer.shimasanpo.core.display.LineGap
import com.elgansayer.shimasanpo.ui.theme.ThemeAccent
import com.elgansayer.shimasanpo.ui.theme.UiDensity
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

internal enum class CardSpacing(val key: String, val offset: Int) {
    TIGHT("tight", -4), NORMAL("normal", 0), RELAXED("relaxed", 4)
}

internal enum class IconSize(val key: String, val factor: Float) {
    SMALL("small", .85f), MEDIUM("medium", 1f), LARGE("large", 1.2f)
}

enum class SidebarPlacement { AUTO, LEADING, TRAILING, BOTTOM }

data class AppearanceTuning(
    val uiScale: Int = 100,
    val studyScale: Int = 100,
    val cardSpacing: String = "normal",
    val icons: String = "medium",
    val customAccent: String? = null,
    val grid: Boolean = false,
    val contentWidth: Int = 0,
    val sidebar: SidebarPlacement = SidebarPlacement.AUTO,
    val tabletSplit: Boolean? = null,
) {
    internal val spacing get() = CardSpacing.entries.first { it.key == cardSpacing }
    internal val iconSize get() = IconSize.entries.first { it.key == icons }

    internal fun toJson(): JsonObject = buildJsonObject {
        put("uiScale", uiScale)
        put("studyScale", studyScale)
        put("cardSpacing", cardSpacing)
        put("icons", icons)
        put("customAccent", customAccent?.let(::JsonPrimitive) ?: JsonNull)
        put("grid", grid)
        put("contentWidth", contentWidth)
        put("sidebar", sidebar.name)
        tabletSplit?.let { put("tabletSplit", it) }
    }

    companion object {
        internal val UI_SCALE = 80..140
        internal val STUDY_SCALE = 80..250
        internal val TRANSLATION_SCALE = 80..200
        internal val FURIGANA_SCALE = 75..200
        internal val ACCENT_HEX = Regex("#[0-9a-fA-F]{6}")

        internal fun fromJson(value: JsonObject?, base: AppearanceTuning): AppearanceTuning {
            if (value == null) return base
            fun number(key: String) = (value[key] as? JsonPrimitive)?.intOrNull
            fun text(key: String) = (value[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
            fun boolean(key: String) = (value[key] as? JsonPrimitive)?.takeUnless { it.isString }?.content?.toBooleanStrictOrNull()
            return base.copy(
                uiScale = number("uiScale")?.takeIf { it in UI_SCALE } ?: base.uiScale,
                studyScale = number("studyScale")?.takeIf { it in STUDY_SCALE } ?: base.studyScale,
                cardSpacing = text("cardSpacing")?.takeIf { s -> CardSpacing.entries.any { it.key == s } } ?: base.cardSpacing,
                icons = text("icons")?.takeIf { s -> IconSize.entries.any { it.key == s } } ?: base.icons,
                customAccent = if (value.containsKey("customAccent")) {
                    text("customAccent")?.takeIf(ACCENT_HEX::matches)
                } else base.customAccent,
                grid = boolean("grid") ?: base.grid,
                contentWidth = number("contentWidth")?.takeIf { it == 0 || it in 480..1200 } ?: base.contentWidth,
                sidebar = SidebarPlacement.entries.firstOrNull { it.name == text("sidebar") } ?: base.sidebar,
                tabletSplit = boolean("tabletSplit") ?: base.tabletSplit,
            )
        }
    }
}

internal object AppearanceDocument {
    const val FORMAT = "language-apps-appearance"
    const val VERSION = 1
    const val MAX_BYTES = 16_384
    private val lineSpacing = mapOf("tight" to LineGap.COMPACT, "normal" to LineGap.COMFORT, "relaxed" to LineGap.EXTRA)
    private val portableFields = setOf("theme", "accent", "density", "uiScale", "menuScale", "studyScale",
        "translationScale", "furiganaScale", "lineSpacing", "cardSpacing", "icons")
    private val portableThemes = setOf("system", "light", "dark", "paper", "midnight", "oled", "matcha", "sakura", "ocean", "contrast")

    fun encode(s: NativeSettings): JsonObject = buildJsonObject {
        put("format", FORMAT)
        put("version", VERSION)
        put("theme", when (s.themeMode) {
            "black" -> "oled"
            "yellow" -> "contrast"
            "cream" -> "paper"
            in portableThemes -> s.themeMode
            else -> "system"
        })
        put("accent", s.tuning.customAccent ?: s.accent.portableHex)
        put("density", s.uiDensity.key)
        put("uiScale", s.tuning.uiScale)
        put("menuScale", s.textScale)
        put("studyScale", s.tuning.studyScale)
        put("translationScale", s.display.englishScale.coerceIn(AppearanceTuning.TRANSLATION_SCALE))
        put("furiganaScale", s.display.readingScale.coerceIn(AppearanceTuning.FURIGANA_SCALE))
        put("lineSpacing", lineSpacing.entries.first { it.value == s.display.lineGap }.key)
        put("cardSpacing", s.tuning.cardSpacing)
        put("icons", s.tuning.icons)
    }

    fun decode(o: JsonObject, base: NativeSettings): NativeSettings {
        fun string(key: String): String? {
            if (key !in o) return null
            return requireNotNull((o[key] as? JsonPrimitive)?.takeIf { it.isString }?.content) { key }
        }
        fun number(key: String, range: IntRange): Int? {
            if (key !in o) return null
            return requireNotNull((o[key] as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull?.takeIf { it in range }) { key }
        }
        require(string("format") == FORMAT && number("version", VERSION..VERSION) == VERSION)
        require(o.keys.any { it in portableFields })
        val theme = string("theme")?.also { require(it in portableThemes) }
        val accent = string("accent")?.also { require(it == "default" || AppearanceTuning.ACCENT_HEX.matches(it)) }
        val density = string("density")?.let { requireNotNull(UiDensity.fromKey(it)) }
        val line = string("lineSpacing")?.let { requireNotNull(lineSpacing[it]) }
        val card = string("cardSpacing")?.also { key -> require(CardSpacing.entries.any { it.key == key }) }
        val icons = string("icons")?.also { key -> require(IconSize.entries.any { it.key == key }) }
        return base.copy(
            themeMode = theme ?: base.themeMode,
            accent = if (accent == null) base.accent else ThemeAccent.TEAL,
            uiDensity = density ?: base.uiDensity,
            textScale = number("menuScale", NativeSettings.TEXT_SCALE) ?: base.textScale,
            display = base.display.copy(
                englishScale = number("translationScale", AppearanceTuning.TRANSLATION_SCALE) ?: base.display.englishScale,
                readingScale = number("furiganaScale", AppearanceTuning.FURIGANA_SCALE) ?: base.display.readingScale,
                lineGap = line ?: base.display.lineGap,
            ),
            tuning = base.tuning.copy(
                customAccent = if (accent == null) base.tuning.customAccent else accent.takeUnless { it == "default" },
                uiScale = number("uiScale", AppearanceTuning.UI_SCALE) ?: base.tuning.uiScale,
                studyScale = number("studyScale", AppearanceTuning.STUDY_SCALE) ?: base.tuning.studyScale,
                cardSpacing = card ?: base.tuning.cardSpacing,
                icons = icons ?: base.tuning.icons,
            ),
        )
    }
}
