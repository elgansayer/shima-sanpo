package com.elgansayer.shimasanpo.ui

import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.playback.PlayerView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkPresentationTest {

    @Test
    fun progressRunsFromFirstToLastPlayableLine() {
        val base = PlayerView(lineInIsland = 1, islandLineCount = 5)
        assertEquals(0f, base.islandProgress, 0f)
        assertEquals(0.5f, base.copy(lineInIsland = 3).islandProgress, 0f)
        assertEquals(1f, base.copy(lineInIsland = 5).islandProgress, 0f)
    }

    @Test
    fun progressStaysInRangeDuringLoadingAndCompletion() {
        assertEquals(0f, PlayerView().islandProgress, 0f)
        val single = PlayerView(lineInIsland = 1, islandLineCount = 1)
        assertEquals(0f, single.islandProgress, 0f)
        assertEquals(1f, single.copy(done = true).islandProgress, 0f)
        assertEquals(1f, single.copy(lineInIsland = 3).islandProgress, 0f)
    }

    @Test
    fun aFailedPreloadDoesNotCountAsListening() {
        val fresh = UserState()
        val start = PlayerView(lineInIsland = 1, islandLineCount = 5)
        assertTrue(PlayerView().beforeFirstListen(fresh))
        assertTrue(start.copy(clipIndex = 0, error = "No voice").beforeFirstListen(fresh))
        assertFalse(start.copy(playWhenReady = true).beforeFirstListen(fresh))
        assertFalse(start.copy(done = true).beforeFirstListen(fresh))
        assertFalse(start.copy(pauseReason = "USER").beforeFirstListen(fresh))
        assertFalse(start.copy(lineInIsland = 2).beforeFirstListen(fresh))
        assertFalse(start.copy(clipIndex = 1).beforeFirstListen(fresh))
        assertFalse(start.beforeFirstListen(fresh.copy(passes = mapOf("line" to 1))))
    }
}
