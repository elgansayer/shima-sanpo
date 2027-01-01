package com.elgansayer.shimasanpo

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.platform.app.InstrumentationRegistry
import com.elgansayer.shimasanpo.core.display.AppFont
import com.elgansayer.shimasanpo.core.display.DisplaySettings
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import com.elgansayer.shimasanpo.ui.theme.ThemeMode
import com.elgansayer.shimasanpo.ui.words.StudyText
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class StudyTypographyTest {
    @get:Rule val rule = createComposeRule()

    @Test fun multilingualTextKeepsDirectionAndLanguageAtLargeTypeInRtlMenus() {
        val fixture = InstrumentationRegistry.getInstrumentation().context.assets
            .open("display/display-samples.v1.json").bufferedReader().use { JSONObject(it.readText()) }
        assertEquals(1, fixture.getInt("version"))
        val samples = fixture.getJSONArray("samples")
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density, fontScale = 2f),
            ) {
                ShimaSanpoTheme(
                    ThemeMode.BLACK.tokens(false),
                    textScale = 1.25f,
                    display = DisplaySettings(bold = true, appFont = AppFont.CLEAR),
                ) {
                    Column(Modifier.width(320.dp).verticalScroll(rememberScrollState())) {
                        for (i in 0 until samples.length()) {
                            val sample = samples.getJSONObject(i)
                            StudyText(sample.getString("text"), sample.getString("lang"), Modifier.testTag("short-$i"), size = 24.sp)
                            StudyText(sample.getString("longText"), sample.getString("lang"), Modifier.testTag("long-$i"), size = 24.sp)
                        }
                        StudyText("صَبَاحٌ · KP-42", "ar", Modifier.testTag("mixed"))
                        StudyText("١٢ / ٤٢", "ar", Modifier.testTag("neutral"))
                    }
                }
            }
        }

        fun layout(tag: String): TextLayoutResult {
            val measured = mutableListOf<TextLayoutResult>()
            rule.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(measured) }
            return measured.single()
        }

        for (i in 0 until samples.length()) {
            val sample = samples.getJSONObject(i)
            for ((key, tag) in listOf("text" to "short-$i", "longText" to "long-$i")) {
                val result = layout(tag)
                assertEquals(sample.getString(key), result.layoutInput.text.text)
                val locale = result.layoutInput.text.spanStyles.single().item.localeList?.get(0)
                assertEquals(sample.getString("lang"), locale?.toLanguageTag())
                assertEquals(30.sp, result.layoutInput.style.fontSize)
                assertEquals(FontWeight.Bold, result.layoutInput.style.fontWeight)
                val expected = when (sample.getString("dir")) {
                    "rtl" -> ResolvedTextDirection.Rtl
                    "ltr" -> ResolvedTextDirection.Ltr
                    else -> null
                }
                if (expected != null) assertEquals(expected, result.getParagraphDirection(0))
                assertTrue("Clipped text for $tag", !result.hasVisualOverflow)
            }
        }
        assertTrue(layout("long-3").lineCount > 1)
        assertEquals(ResolvedTextDirection.Rtl, layout("mixed").getParagraphDirection(0))
        assertEquals(ResolvedTextDirection.Rtl, layout("neutral").getParagraphDirection(0))
    }
}
