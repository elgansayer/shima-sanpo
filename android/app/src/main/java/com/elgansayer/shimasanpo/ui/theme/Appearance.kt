package com.elgansayer.shimasanpo.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.R

/** Sizes of shared controls and their padding. Every choice keeps at least a 48dp touch target. */
enum class UiDensity(
    val key: String, val label: Int, control: Int, row: Int, padding: Int, rowPadding: Int, tile: Int,
) {
    COMPACT("compact", R.string.setup_compact, 48, 48, 12, 6, 36),
    STANDARD("standard", R.string.setup_standard, 48, 64, 16, 12, 44),
    LARGE("large", R.string.setup_large, 60, 76, 20, 16, 48);

    val control = control.dp
    val row = row.dp
    val padding = padding.dp
    val rowPadding = rowPadding.dp
    val tile = tile.dp

    companion object {
        val DEFAULT = STANDARD

        fun fromKey(key: String?): UiDensity? = entries.firstOrNull { it.key == key }
    }
}

enum class ThemeAccent(val key: String, val label: Int, val portableHex: String) {
    TEAL("teal", R.string.setup_teal, "default"),
    BLUE("blue", R.string.setup_blue, "#1854AB"),
    VIOLET("violet", R.string.setup_violet, "#6840AE"),
    AMBER("amber", R.string.setup_amber, "#8A4200"),
    PINK("pink", R.string.setup_pink, "#A7255B");

    fun swatch(colors: RiColors): Accent = when (this) {
        TEAL -> colors.green
        BLUE -> colors.blue
        VIOLET -> colors.violet
        AMBER -> colors.amber
        PINK -> colors.pink
    }

    fun apply(colors: RiColors): RiColors {
        if (this == TEAL) return colors
        val accent = swatch(colors)
        return colors.copy(
            primary = if (this == PINK && !colors.dark) PaperTokens.pink.fg else accent.fg,
            primaryContainer = accent.container,
            onPrimaryContainer = colors.textPrimary,
        )
    }

    companion object {
        fun fromKey(key: String?): ThemeAccent? = entries.firstOrNull { it.key == key }
    }
}

/** Adjust a custom accent toward the theme's tested primary if its contrast falls short. */
internal fun customPrimary(colors: RiColors, hex: String): RiColors {
    val rgb = hex.removePrefix("#").toLongOrNull(16)?.takeIf { hex.length == 7 } ?: return colors
    fun channel(shift: Int) = ((rgb shr shift) and 255).toInt()
    val input = Color(red = channel(16), green = channel(8), blue = channel(0))
    fun ratio(a: Color, b: Color): Float {
        val x = a.luminance() + .05f
        val y = b.luminance() + .05f
        return maxOf(x, y) / minOf(x, y)
    }
    val surfaces = listOf(colors.bg, colors.surface1, colors.surface2, colors.surface3, colors.primaryContainer)
    for (step in 0..20) {
        val tint = lerp(input, colors.primary, step / 20f)
        if (ratio(colors.onPrimary, tint) >= 7f && surfaces.all { ratio(tint, it) >= 4.5f }) {
            return colors.copy(primary = tint)
        }
    }
    return colors
}
