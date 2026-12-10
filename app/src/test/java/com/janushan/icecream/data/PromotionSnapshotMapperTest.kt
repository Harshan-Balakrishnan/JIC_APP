package com.janushan.icecream.data

import com.google.firebase.Timestamp
import java.util.Date
import org.junit.Assert.*
import org.junit.Test

class PromotionSnapshotMapperTest {
    @Test fun usesServerValueAndTimestampFields() {
        val p = promotionFromFields("p1", mapOf("active" to true, "percentage" to 30, "value" to 12,
            "startsAt" to Timestamp(Date(1000)), "endsAt" to Timestamp(Date(2000)),
            "productIds" to listOf("cone"), "categories" to listOf("Cup")))
        assertNotNull(p)
        assertEquals(12, p!!.percentage)
        assertEquals(1000L, p.startsAt)
        assertEquals(2000L, p.endsAt)
        assertEquals(listOf("cone"), p.productIds)
        assertEquals(Long.MAX_VALUE, promotionFromFields("p", mapOf("endsAt" to Long.MAX_VALUE))!!.endsAt)
    }
    @Test fun withholdsUnsupportedAndMalformedOffers() {
        assertNull(promotionFromFields("p", mapOf("type" to "FIXED", "value" to 10)))
        assertNull(promotionFromFields("p", mapOf("type" to "PERCENTAGE", "value" to "bad")))
        assertNull(promotionFromFields("p", mapOf("productIds" to "not-a-list")))
        assertNull(promotionFromFields("p", mapOf("startsAt" to "not-a-time")))
        assertEquals(0, promotionFromFields("p", mapOf("value" to null, "percentage" to 30))!!.percentage)
        assertFalse(promotionFromFields("p", emptyMap())!!.active)
    }
}
