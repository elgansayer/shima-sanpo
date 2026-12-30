package com.elgansayer.shimasanpo

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.elgansayer.shimasanpo.ui.IslandScene
import com.elgansayer.shimasanpo.ui.PlayPauseMark
import com.elgansayer.shimasanpo.ui.RiIconButton
import com.elgansayer.shimasanpo.ui.WalkDestination
import com.elgansayer.shimasanpo.ui.WalkStart
import com.elgansayer.shimasanpo.ui.rememberEntrance
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import com.elgansayer.shimasanpo.ui.walkEnter
import com.elgansayer.shimasanpo.ui.walkExit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    private var player by mutableStateOf(false)

    private fun openPlayer(island: String = "one", clipped: Boolean = false, fromWelcome: Boolean = false) {
        var welcome by mutableStateOf(fromWelcome)
        rule.setContent {
            ShimaSanpoTheme {
                WalkStart(welcome) { first ->
                    transition = this
                    if (first) {
                        IslandScene(0f, Modifier.size(216.dp, 72.dp), null, arrive = true)
                    } else AnimatedContent(
                        player, transitionSpec = { walkEnter togetherWith walkExit },
                    ) { listening ->
                        WalkDestination(this, islands = !listening) {
                            if (listening) {
                                IslandScene(.5f, Modifier.size(96.dp, 60.dp), island)
                            } else {
                                Box(Modifier.size(216.dp, if (clipped) 36.dp else 72.dp).clipToBounds().testTag("viewport")) {
                                    IslandScene(.5f, Modifier.requiredSize(216.dp, 72.dp), "one")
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
            rule.mainClock.advanceTimeBy(192)
            rule.runOnIdle { assertTrue(transition.isTransitionActive) }
        }
        rule.runOnIdle { player = true }
        rule.mainClock.advanceTimeBy(160)
    }

    @Test fun theSameIslandTravelsAndCanReverseBeforeLanding() {
        openPlayer()
        rule.runOnIdle {
            assertTrue(transition.isTransitionActive)
            player = false
        }
        rule.mainClock.advanceTimeBy(800)
        rule.runOnIdle { assertFalse(transition.isTransitionActive) }
    }

    @Test fun aFastSecondTapReleasesTheWelcomePicture() {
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
