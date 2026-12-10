package com.janushan.icecream

import com.janushan.icecream.domain.model.parseFestivalPublication
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class FestivalPublicationTest {
    private val now = Instant.parse("2027-01-07T00:00:00Z").toEpochMilli()
    private val good = mapOf<String, Any?>("schemaVersion" to 1, "theme" to "pongal",
        "generatedAt" to "2027-01-07T00:00:00Z", "expiresAt" to "2027-01-07T00:05:00Z")

    @Test fun acceptsFreshKnownThemeAndDisabledSnapshot() {
        assertEquals("pongal", parseFestivalPublication(good, now)?.theme)
        assertNotNull(parseFestivalPublication(good + ("theme" to null), now))
        assertNull(parseFestivalPublication(good + ("theme" to null), now)?.theme)
    }

    @Test fun rejectsInvalidUnknownExpiredAndOverlongSnapshots() {
        val bad = listOf(
            good + ("theme" to "unknown"), good + ("schemaVersion" to 2), good + ("extra" to true),
            good + ("generatedAt" to "2027-02-30T00:00:00Z"), good + ("generatedAt" to "2027-01-07T00:01:00Z"),
            good + ("expiresAt" to "2027-01-07T00:05:01Z"), good + ("expiresAt" to "2027-01-06T23:59:59Z")
        )
        bad.forEach { assertNull(parseFestivalPublication(it, now)) }
        assertNull(parseFestivalPublication(good, now + 300_000))
    }
}
