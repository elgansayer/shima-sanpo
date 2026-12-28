package com.elgansayer.shimasanpo.ui

import com.elgansayer.shimasanpo.data.NativeSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class PinchTest {
    @Test fun `two fingers move the text size by the slider's steps and stay in its range`() {
        assertEquals(100, pinched(100, 1f))
        assertEquals(125, pinched(100, 1.26f))
        assertEquals(NativeSettings.TEXT_SCALE.last, pinched(180, 3f))
        assertEquals(NativeSettings.TEXT_SCALE.first, pinched(100, 0.2f))
    }
}
