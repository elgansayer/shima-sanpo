package com.elgansayer.shimasanpo.ui.theme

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

enum class ThemeAccent(val key: String, val label: Int) {
    TEAL("teal", R.string.setup_teal),
    BLUE("blue", R.string.setup_blue),
    VIOLET("violet", R.string.setup_violet),
    AMBER("amber", R.string.setup_amber),
    PINK("pink", R.string.setup_pink);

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
