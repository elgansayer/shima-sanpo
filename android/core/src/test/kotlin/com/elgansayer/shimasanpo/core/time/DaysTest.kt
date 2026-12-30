package com.elgansayer.shimasanpo.core.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DaysTest {

    @Test
    fun `February ends on the 29th in 2000 but on the 28th in 1900`() {
        assertTrue(Days.isDate("2000-02-29"))
        assertFalse(Days.isDate("1900-02-29"))
        assertFalse(Days.isDate("2024-02-30"))
    }

    @Test
    fun `February 28 to March 1 takes an extra day in a leap year`() {
        assertEquals("2024-03-01", Days.add("2024-02-28", 2))
        assertEquals("2023-03-01", Days.add("2023-02-28", 1))
        assertEquals("2024-02-29", Days.add("2024-03-01", -1))
    }

    @Test
    fun `positive and negative offsets cross the year boundary while zero keeps the date`() {
        assertEquals("2024-12-31", Days.add("2025-01-01", -1))
        assertEquals("2025-01-01", Days.add("2025-01-01", 0))
        assertEquals("2025-01-01", Days.add("2024-12-31", 1))
    }
}
