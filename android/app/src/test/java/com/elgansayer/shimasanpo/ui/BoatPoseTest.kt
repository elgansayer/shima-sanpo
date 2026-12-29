package com.elgansayer.shimasanpo.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BoatPoseTest {
    @Test
    fun restingViewsKeepTheOriginalBookmarkAndDrawingProportions() {
        val home = boatPose(360f, 120f, 0f, 1f, 0f)
        val player = boatPose(96f, 60f, 1f, 1f, 0f)
        assertEquals(90f, home.width, .01f)
        assertEquals(41.4f, home.x, .01f)
        assertEquals(44.16f, player.width, .01f)
        assertEquals(31.87f, player.x, .01f)
        for (pose in listOf(home, player)) {
            assertEquals(420f / 384, pose.width / pose.height, .001f)
            assertEquals(0f, pose.wake, 0f)
            assertEquals(0f, pose.tilt, 0f)
        }
    }

    @Test
    fun theBoatStaysInTheWaterAtEverySizeAndNeverRunsBackwardsAsTheLineIncreases() {
        // Sweep from a panorama through the player thumbnail, including the narrow large-type crop.
        for (width in 64..360) {
            val w = width.toFloat()
            val h = maxOf(60f, w / 3)
            var last = -1f
            for (step in 0..20) {
                val pose = boatPose(w, h, step / 20f, 1f, 0f)
                assertTrue(pose.x > last)
                assertTrue(pose.x >= 0 && pose.x + pose.width <= w)
                assertTrue(pose.y > 0 && pose.y + pose.height < h)
                last = pose.x
            }
        }
    }

    @Test
    fun evenTheLongestJumpHasASmallTiltAndTheWakeReversesWithTravel() {
        for (direction in listOf(-1f, 1f)) {
            val pose = boatPose(96f, 60f, .5f, 1f, 5f * direction)
            assertEquals(direction, pose.wake, 0f)
            assertTrue(abs(pose.tilt) <= 3f)
        }
    }
}
