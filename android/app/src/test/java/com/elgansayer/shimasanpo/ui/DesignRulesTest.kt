package com.elgansayer.shimasanpo.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Rules of docs/DESIGN-SYSTEM.md that the source itself can break: every icon button comes from
 * [RiIconButton], so it has a name and a tooltip, every slider from [SliderRow], so it has buttons
 * and says its value, and sizes and colours come from the theme, so the learner's choices reach them.
 */
class DesignRulesTest {
    private val sources = File("src/main/java/com/elgansayer/shimasanpo/ui").walk().filter { it.extension == "kt" }.toList()

    private fun breaches(rule: Regex, vararg allowed: String) = sources
        .filterNot { f -> allowed.any { f.path.endsWith(it) } }
        .flatMap { f -> f.readLines().mapIndexedNotNull { i, l -> if (rule.containsMatchIn(l) && !l.trimStart().startsWith("import ")) "${f.name}:${i + 1} ${l.trim()}" else null } }

    @Test
    fun `the screens are found`() = assertTrue(sources.size > 30)

    @Test
    fun `icon buttons have a name and a tooltip`() =
        assertEquals(emptyList<String>(), breaches(Regex("""(?<!Ri)\b(Filled|Outlined|FilledTonal)?IconButton\("""), "ui/Components.kt"))

    @Test
    fun `sliders have buttons and say their value`() =
        assertEquals(emptyList<String>(), breaches(Regex("""(?<![A-Za-z])(Range)?Slider\("""), "ui/Components.kt"))

    @Test
    fun `menus, dialogs and sheets have an edge`() =
        assertEquals(emptyList<String>(), breaches(Regex("""(?<![A-Za-z])((Basic)?AlertDialog|DropdownMenu|ModalBottomSheet)\("""), "ui/Components.kt"))

    @Test
    fun `text sizes come from the theme`() =
        assertEquals(emptyList<String>(), breaches(Regex("""fontSize = [\d.]+\.?(sp|em)|TextUnit\("""), "theme/Theme.kt"))

    @Test
    fun `colours come from the theme`() =
        assertEquals(
            emptyList<String>(),
            breaches(Regex("""Color\(0x|Color\.(Black|White|Red|Green|Blue|Gray|Yellow)\b"""), "theme/Theme.kt", "theme/UiTokens.kt"),
        )

    /** Unit tests run on the JVM's regex engine, which accepts them, so only the source can tell. */
    @Test
    fun `no script class that crashes Android 8`() {
        val all = listOf("src/main/java", "../core/src/main/kotlin").flatMap { File(it).walk().filter { f -> f.extension == "kt" }.toList() }
        assertTrue(all.size > 100)
        val unknown = Regex("""\\p\{Is[A-Z]""")
        assertEquals(emptyList<String>(), all.flatMap { f -> f.readLines().filter { unknown.containsMatchIn(it) }.map { "${f.name} ${it.trim()}" } })
    }
}
