package com.elgansayer.shimasanpo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.elgansayer.shimasanpo.core.display.DisplaySettings
import com.elgansayer.shimasanpo.ui.WalkNavHost
import com.elgansayer.shimasanpo.ui.libraryTurn
import com.elgansayer.shimasanpo.ui.rememberEntrance
import com.elgansayer.shimasanpo.ui.rememberTabMarker
import com.elgansayer.shimasanpo.ui.walkPage
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PageMotionTest {
    private val speed = object : MotionDurationScale { override var scaleFactor = 1f }
    @get:Rule val rule = createComposeRule(ComposeUiTestConfig(effectContext = speed))

    private fun left(tag: String) = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.left

    @Test fun anAppPreferenceSettlesAnEntranceAlreadyInMotion() {
        var reduce by mutableStateOf(false)
        var frame = 0f
        rule.mainClock.autoAdvance = false
        rule.setContent {
            ShimaSanpoTheme(display = DisplaySettings(reduceMotion = reduce)) {
                val entrance = rememberEntrance(duration = 850).value
                SideEffect { frame = entrance }
            }
        }
        rule.mainClock.advanceTimeBy(96)
        rule.runOnIdle {
            assertTrue(frame > 0f && frame < 1f)
            reduce = true
        }
        rule.mainClock.advanceTimeBy(64)
        rule.runOnIdle {
            assertEquals(1f, frame, 0.001f)
            reduce = false
        }
        rule.mainClock.advanceTimeBy(64)
        rule.runOnIdle { assertEquals(1f, frame, 0.001f) }
    }

    @Test fun settingsStepInAndBackWithoutDimmingOrPrintingTheOldPage() {
        lateinit var nav: NavHostController
        var tapped = ""
        rule.setContent {
            nav = rememberNavController()
            Box(Modifier.size(200.dp, 80.dp).background(Color.White).testTag("viewport")) {
                WalkNavHost(nav, "settings") {
                    walkPage("settings") {
                        Box(Modifier.fillMaxSize().background(Color.Red).padding(16.dp)
                            .testTag("list").clickable { tapped = "list" })
                    }
                    walkPage("routine") {
                        Box(Modifier.fillMaxSize().background(Color.Blue).padding(16.dp)
                            .testTag("detail").clickable { tapped = "detail" })
                    }
                }
            }
        }
        fun colours(edge: Color, centre: Color) {
            val pixels = rule.onNodeWithTag("viewport").captureToImage().toPixelMap()
            assertEquals(centre, pixels[pixels.width / 2, pixels.height / 2])
            assertEquals(edge, pixels[if (centre == Color.Blue) 0 else pixels.width - 1, pixels.height / 2])
        }
        val start = left("list")
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { nav.navigate("routine") }
        rule.mainClock.advanceTimeBy(64)
        assertTrue(left("detail") > start)
        colours(Color.White, Color.Blue)
        rule.onNodeWithTag("viewport").performTouchInput { click() }
        rule.runOnIdle { assertEquals("detail", tapped) }
        rule.mainClock.advanceTimeBy(280)
        assertEquals(start, left("detail"), 1f)
        rule.runOnIdle { assertTrue(nav.popBackStack()) }
        rule.mainClock.advanceTimeBy(64)
        val back = left("list")
        assertTrue("Back at $back, resting at $start", back > 0 && back < start)
        colours(Color.White, Color.Red)
        rule.onNodeWithTag("viewport").performTouchInput { click() }
        rule.runOnIdle { assertEquals("list", tapped) }
        rule.mainClock.advanceTimeBy(280)
        assertEquals(start, left("list"), 1f)
    }

    @Test fun aRightToLeftPickerEntersFromTheLeftAndReversesOnBack() {
        var depth by mutableIntStateOf(0)
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Box(Modifier.size(180.dp, 80.dp).libraryTurn(depth).padding(16.dp).testTag("picker"))
            }
        }
        val start = left("picker")
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { depth = 1 }
        rule.mainClock.advanceTimeBy(64)
        assertTrue(left("picker") < start)
        rule.runOnIdle { depth = 0 }
        rule.mainClock.advanceTimeBy(48)
        assertTrue(left("picker") > start)
        rule.mainClock.advanceTimeBy(288)
        assertEquals(start, left("picker"), 1f)
    }

    private var selected by mutableStateOf<Int?>(null)

    private fun markers(rail: Boolean = false) {
        rule.setContent {
            with(rememberTabMarker(selected)) {
                val track = Modifier.background(Color.White)
                    .tabTrack(Color.Green, Color.Blue, rail).testTag("track")
                if (rail) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Column(track) {
                            repeat(3) { Box(Modifier.size(80.dp, 64.dp).tabIcon(it)) }
                        }
                    }
                } else {
                    Row(track) {
                        repeat(3) { Box(Modifier.size(72.dp, 64.dp).tabIcon(it)) }
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
    }

    private fun pixels() = rule.onNodeWithTag("track").captureToImage().toPixelMap()

    @Test fun restoringAndThenRetargetingATabKeepsOneSelection() {
        markers()
        rule.runOnIdle { selected = 2 }
        rule.mainClock.advanceTimeBy(48)
        val first = pixels()
        val y = first.height / 2
        assertEquals(Color.Green, first[first.width * 5 / 6, y])
        rule.runOnIdle { selected = 0 }
        rule.mainClock.advanceTimeBy(144)
        val air = pixels()
        assertTrue((0 until air.width).any { air[it, y / 3] != Color.White })
        assertTrue((0 until air.width).all { air[it, y] == Color.White })
        rule.runOnIdle { selected = 1 }
        rule.mainClock.advanceTimeBy(400)
        val last = pixels()
        assertEquals(Color.White, last[first.width / 6, y])
        assertEquals(Color.Green, last[first.width / 2, y])
        assertEquals(Color.White, last[first.width * 5 / 6, y])
    }

    @Test fun theRightToLeftRailCarriesTheBeadOutsideTheLabels() {
        selected = 0
        markers(rail = true)
        rule.runOnIdle { selected = 2 }
        rule.mainClock.advanceTimeBy(144)
        val p = pixels()
        val gutter = with(rule.density) { 10.dp.roundToPx() }
        val edge = p.width - gutter / 2
        assertTrue((0 until p.height).any { p[edge, it] == Color.Blue })
        assertTrue((0 until p.height).all { p[p.width - gutter, it] == Color.White })
    }

    @Test fun zeroScaleSelectsTheNewTabWithoutTravel() {
        speed.scaleFactor = 0f
        selected = 1
        markers()
        rule.runOnIdle { selected = 0 }
        rule.mainClock.advanceTimeBy(64)
        val p = pixels()
        assertEquals(Color.Green, p[p.width / 6, p.height / 2])
        assertEquals(Color.White, p[p.width / 2, p.height / 2])
    }
}
