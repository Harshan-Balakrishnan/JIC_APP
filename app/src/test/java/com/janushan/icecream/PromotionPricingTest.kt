package com.janushan.icecream

import com.janushan.icecream.domain.model.CartItem
import com.janushan.icecream.domain.model.Product
import com.janushan.icecream.domain.model.Promotion
import com.janushan.icecream.domain.pricing.PromotionPricing
import org.junit.Assert.*
import org.junit.Test

class PromotionPricingTest {
    private val items = listOf(CartItem(Product(id = "cone", category = "Cone", price = 200), 2),
        CartItem(Product(id = "cup", category = "Cup", price = 100), 1))
    @Test fun discountsOnlyEligibleProductsOrCategories() {
        assertEquals(40, PromotionPricing.discount(items, Promotion(percentage = 10, productIds = listOf("cone")), 10))
        assertEquals(10, PromotionPricing.discount(items, Promotion(percentage = 10, categories = listOf("Cup")), 10))
        assertEquals(50, PromotionPricing.discount(items, Promotion(percentage = 10, productIds = listOf("cone"), categories = listOf("Cup")), 10))
        assertEquals(0, PromotionPricing.discount(items, Promotion(percentage = 10, productIds = listOf("other")), 10))
        assertEquals(50, PromotionPricing.discount(items, Promotion(percentage = 10), 10))
    }
    @Test fun checksTimeMinimumAndBounds() {
        assertNull(PromotionPricing.discount(items, Promotion(percentage = 10, minimumSpend = 501), 10))
        assertNull(PromotionPricing.discount(items, Promotion(percentage = 10, active = false), 10))
        assertNull(PromotionPricing.discount(items, Promotion(percentage = 10, startsAt = 11), 10))
        assertNull(PromotionPricing.discount(items, Promotion(percentage = 10, endsAt = 9), 10))
        assertEquals(500, PromotionPricing.discount(items, Promotion(percentage = 150), 10))
    }
}
