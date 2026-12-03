package com.janushan.icecream

import com.janushan.icecream.ui.checkout.buildScheduleSlots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleSlotsTest {
    @Test
    fun slots_respect_lead_time_and_are_on_half_hour_boundaries() {
        val now = 1_792_416_000_000L // deterministic fixture
        val slots = buildScheduleSlots(now, leadMinutes = 45, horizonDays = 7, count = 8)
        assertEquals(8, slots.size)
        assertTrue(slots.first().startAt >= now + 45L * 60L * 1000L)
        slots.zipWithNext().forEach { (a, b) ->
            assertEquals(30L * 60L * 1000L, b.startAt - a.startAt)
        }
    }
}
