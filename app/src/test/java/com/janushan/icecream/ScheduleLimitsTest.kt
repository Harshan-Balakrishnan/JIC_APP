package com.janushan.icecream

import com.janushan.icecream.domain.model.ScheduleLimits
import com.janushan.icecream.domain.model.parseScheduleLimits
import org.junit.Assert.*
import org.junit.Test

class ScheduleLimitsTest {
    @Test fun acceptsCompleteValuesAndBounds() {
        assertEquals(ScheduleLimits(60, 10, 12), parseScheduleLimits("60", "10", "12"))
        assertEquals(ScheduleLimits(30, 1, 1), parseScheduleLimits("30", "1", "1"))
        assertEquals(ScheduleLimits(240, 14, 50), parseScheduleLimits("240", "14", "50"))
    }

    @Test fun rejectsIncompleteInvalidAndOutOfRangeValues() {
        for (bad in listOf("", "6", "29", "241", "-60", "60x", "9999999")) {
            assertNull(bad, parseScheduleLimits(bad, "7", "8"))
        }
        for (bad in listOf("", "0", "15", "1.5")) assertNull(bad, parseScheduleLimits("60", bad, "8"))
        for (bad in listOf("", "0", "51", "abc")) assertNull(bad, parseScheduleLimits("60", "7", bad))
    }
}
