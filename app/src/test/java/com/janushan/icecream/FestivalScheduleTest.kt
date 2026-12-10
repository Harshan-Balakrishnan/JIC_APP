package com.janushan.icecream

import com.janushan.icecream.domain.model.AppSettings
import com.janushan.icecream.domain.model.activeDemoFestival
import com.janushan.icecream.domain.model.festivalScheduleError
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class FestivalScheduleTest {
    private fun instant(value: String) = Instant.parse(value).toEpochMilli()
    private val pongal = AppSettings(festivalEnabled = true, festivalTheme = "pongal", festivalStartDate = "2027-01-14", festivalEndDate = "2027-01-15")

    @Test fun customDatesUseSriLankanMidnight() {
        assertNull(activeDemoFestival(pongal, instant("2027-01-06T18:29:59Z")))
        assertEquals("pongal", activeDemoFestival(pongal, instant("2027-01-06T18:30:00Z")))
        assertEquals("pongal", activeDemoFestival(pongal, instant("2027-01-15T18:29:59Z")))
        assertNull(activeDemoFestival(pongal, instant("2027-01-15T18:30:00Z")))
    }

    @Test fun invalidDatesAndUnknownThemesFailClosed() {
        for (bad in listOf(
            pongal.copy(festivalStartDate = "2027-02-29"),
            pongal.copy(festivalStartDate = "2027-01-16"),
            pongal.copy(festivalEndDate = "2027-03-01"),
            pongal.copy(festivalTheme = "unknown")
        )) {
            assertNotNull(festivalScheduleError(bad))
            assertNull(activeDemoFestival(bad, instant("2027-01-14T00:00:00Z")))
        }
    }

    @Test fun fixedDatesAreOptInAndCustomScheduleWins() {
        val halloween = instant("2027-10-30T18:30:00Z")
        assertNull(activeDemoFestival(AppSettings(festivalAutoFixed = true), instant("2027-10-23T18:29:59Z")))
        assertEquals("halloween", activeDemoFestival(AppSettings(festivalAutoFixed = true), instant("2027-10-23T18:30:00Z")))
        assertEquals("christmas", activeDemoFestival(AppSettings(festivalAutoFixed = true), instant("2027-12-17T18:30:00Z")))
        assertNull(activeDemoFestival(AppSettings(), halloween))
        assertEquals("halloween", activeDemoFestival(AppSettings(festivalAutoFixed = true), halloween))
        assertEquals("christmas", activeDemoFestival(AppSettings(festivalAutoFixed = true), instant("2027-12-24T18:30:00Z")))
        val custom = AppSettings(festivalAutoFixed = true, festivalEnabled = true, festivalTheme = "deepavali", festivalStartDate = "2027-10-31", festivalEndDate = "2027-10-31")
        assertEquals("deepavali", activeDemoFestival(custom, instant("2027-10-23T18:30:00Z")))
        assertEquals("deepavali", activeDemoFestival(custom, halloween))
    }
}
