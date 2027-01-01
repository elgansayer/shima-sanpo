package com.elgansayer.shimasanpo

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.elgansayer.shimasanpo.ui.IslandScene
import com.elgansayer.shimasanpo.ui.PlayPauseMark
import com.elgansayer.shimasanpo.ui.RiIconButton
import com.elgansayer.shimasanpo.ui.WalkDestination
import com.elgansayer.shimasanpo.ui.WalkNavHost
import com.elgansayer.shimasanpo.ui.WalkStart
import com.elgansayer.shimasanpo.ui.rememberEntrance
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import com.elgansayer.shimasanpo.ui.walkPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WalkMotionTest {
    private val speed = object : MotionDurationScale { override var scaleFactor = 1f }
    @get:Rule val rule = createComposeRule(ComposeUiTestConfig(effectContext = speed))

    private lateinit var transition: SharedTransitionScope
    private lateinit var nav: NavHostController

    private fun openPlayer(
        island: String = "one", clipped: Boolean = false, fromWelcome: Boolean = false,
        fixedFrame: Boolean = false,
    ) {
        var welcome by mutableStateOf(fromWelcome)
        rule.setContent {
            ShimaSanpoTheme {
                WalkStart(welcome) { first ->
                    transition = this
                    if (first) {
                        IslandScene(0f, Modifier.size(216.dp, 72.dp), null, arrive = true)
                    } else {
                        nav = rememberNavController()
                        Box(Modifier.fillMaxSize().background(Color.Blue).testTag("pages")) {
                            WalkNavHost(nav, "islands") {
                                walkPage("islands") {
                                    this@WalkStart.WalkDestination(this) {
                                        Box(Modifier.fillMaxSize().background(Color.Red)) {
                                            // The home art sits lower than the Player thumbnail on a phone.
                                            val viewport = Modifier.offset(y = 40.dp).size(216.dp, if (clipped) 36.dp else 72.dp)
                                            Box(viewport.clipToBounds().testTag("viewport")) {
                                                IslandScene(.5f, Modifier.requiredSize(216.dp, 72.dp), "one")
                                            }
                                        }
                                    }
                                }
                                walkPage("player") {
                                    this@WalkStart.WalkDestination(this) {
                                        Column(Modifier.fillMaxSize()) {
                                            val slot = if (fixedFrame) Modifier.size(96.dp, 60.dp) else Modifier.width(96.dp)
                                            IslandScene(.5f, slot, island, frameHeight = 60.dp)
                                            Box(Modifier.size(216.dp, 32.dp).background(Color.Yellow).testTag("reading"))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        if (!fromWelcome) rule.onNodeWithTag("viewport").assertHeightIsEqualTo(if (clipped) 36.dp else 72.dp)
        rule.mainClock.autoAdvance = false
        if (fromWelcome) {
            rule.runOnIdle { welcome = false }
            rule.mainClock.advanceTimeBy(48)
            rule.runOnIdle { assertFalse(transition.isTransitionActive) }
            rule.onNodeWithTag("viewport").assertExists()
        }
        rule.runOnIdle { nav.navigate("player") }
        rule.mainClock.advanceTimeBy(80)
    }

    @Test fun theNewPageIsOpaqueImmediatelyAfterWelcome() {
        var welcome by mutableStateOf(true)
        rule.setContent {
            ShimaSanpoTheme {
                Box(Modifier.testTag("page")) {
                    WalkStart(welcome) { first ->
                        Box(Modifier.size(180.dp, 44.dp).background(if (first) Color.Red else Color.Blue))
                    }
                }
            }
        }
        fun panelColour(): Color {
            val pixels = rule.onNodeWithTag("page").captureToImage().toPixelMap()
            return pixels[pixels.width / 2, pixels.height / 2]
        }

        rule.waitForIdle()
        assertEquals(Color.Red, panelColour())
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { welcome = false }
        rule.mainClock.advanceTimeBy(48)
        assertEquals(Color.Blue, panelColour())
    }

    @Test fun theOldPageCannotShowThroughTheIncomingPlayer() {
        openPlayer()
        // The new page is transparent below the picture. The blue host must be visible
        // immediately, even while the red page is still in the navigation back stack.
        val pixels = rule.onNodeWithTag("pages").captureToImage().toPixelMap()
        assertEquals(Color.Blue, pixels[pixels.width / 2, pixels.height * 3 / 4])
    }

    @Test fun thePictureReservesRoomAboveTheSentenceWhileItShrinks() {
        openPlayer()
        fun checkBoundary(): Int {
            val top = rule.onNodeWithTag("reading").fetchSemanticsNode().boundsInRoot.top.toInt()
            val pixels = rule.onNodeWithTag("pages").captureToImage().toPixelMap()
            val x = with(rule.density) { 48.dp.roundToPx() }
            assertNotEquals(Color.Blue, pixels[x, top / 2])
            assertEquals(Color.Yellow, pixels[x, top + 1])
            return top
        }
        val first = checkBoundary()
        rule.mainClock.advanceTimeBy(112)
        val middle = checkBoundary()
        rule.mainClock.advanceTimeBy(480)
        val last = checkBoundary()
        assertEquals(with(rule.density) { 60.dp.roundToPx() }, last)
        assertTrue("Image heights $first, $middle, $last", first > middle && middle > last)
    }

    @Test fun aFixedHeightAlsoKeepsTheSentenceClear() {
        openPlayer(fixedFrame = true)
        val pixels = rule.onNodeWithTag("pages").captureToImage().toPixelMap()
        with(rule.density) {
            val x = 48.dp.roundToPx()
            assertNotEquals(Color.Blue, pixels[x, 30.dp.roundToPx()])
            assertEquals(Color.Yellow, pixels[x, 64.dp.roundToPx()])
        }
    }

    @Test fun theSameIslandTravelsAndCanReverseBeforeLanding() {
        openPlayer()
        rule.runOnIdle {
            assertTrue(transition.isTransitionActive)
            assertTrue(nav.popBackStack())
        }
        rule.mainClock.advanceTimeBy(800)
        rule.runOnIdle { assertFalse(transition.isTransitionActive) }
        rule.onNodeWithTag("reading").assertDoesNotExist()
        val home = rule.onNodeWithTag("viewport").captureToImage().toPixelMap()
        assertNotEquals(Color.Red, home[home.width / 2, home.height / 2])
        rule.runOnIdle { nav.navigate("player") }
        rule.mainClock.advanceTimeBy(512)
        rule.onNodeWithTag("reading").assertExists()
        rule.runOnIdle { assertFalse(transition.isTransitionActive) }
    }

    @Test fun aFastSecondTapCanOpenPlayerImmediatelyAfterWelcome() {
        openPlayer(fromWelcome = true)
        rule.mainClock.advanceTimeBy(800)
        rule.runOnIdle { assertFalse(transition.isTransitionActive) }
    }

    @Test fun disabledMotionAlsoSettlesTheSharedPicture() {
        speed.scaleFactor = 0f
        openPlayer()
        rule.runOnIdle { assertFalse(transition.isTransitionActive) }
    }

    @Test fun aDifferentIslandDoesNotFlyIn() {
        openPlayer(island = "two")
        rule.runOnIdle { assertFalse(transition.isTransitionActive) }
    }

    @Test fun aPartlyScrolledPictureDoesNotJumpOverTheText() {
        openPlayer(clipped = true)
        rule.runOnIdle { assertFalse(transition.isTransitionActive) }
    }

    @Test fun restoringAPartlyPlayedEntranceShowsTheFinalState() {
        var visible by mutableStateOf(true)
        lateinit var progress: State<Float>
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val saved = rememberSaveableStateHolder()
            if (visible) saved.SaveableStateProvider("postcard") { progress = rememberEntrance(850) }
        }
        rule.mainClock.advanceTimeBy(180)
        val original = rule.runOnIdle {
            assertTrue(progress.value > 0f && progress.value < 1f)
            visible = false
            progress
        }
        // Commit a frame without the card before restoring it, even with the clock paused.
        rule.mainClock.advanceTimeBy(48)
        rule.runOnIdle { visible = true }
        rule.mainClock.advanceTimeBy(48)
        rule.runOnIdle {
            assertNotSame(original, progress)
            assertEquals(1f, progress.value, 0f)
        }
    }

    @Test fun removingMotionShowsTheRestingFrameAtOnce() {
        speed.scaleFactor = 0f
        lateinit var progress: State<Float>
        rule.mainClock.autoAdvance = false
        rule.setContent { progress = rememberEntrance(850) }
        rule.mainClock.advanceTimeBy(64)
        rule.runOnIdle { assertEquals(1f, progress.value, 0f) }
    }

    @Test fun theButtonAcceptsTheOppositeActionDuringTheMorph() {
        var playing by mutableStateOf(false)
        rule.setContent {
            ShimaSanpoTheme {
                RiIconButton(if (playing) "Pause" else "Play", { playing = !playing }) {
                    PlayPauseMark(playing, 40.dp)
                }
            }
        }
        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription("Play").performClick()
        rule.mainClock.advanceTimeBy(80)
        rule.onNodeWithContentDescription("Pause").performClick()
        rule.mainClock.advanceTimeBy(80)
        rule.onNodeWithContentDescription("Play").assertExists()
        rule.runOnIdle { assertFalse(playing) }
    }
}
