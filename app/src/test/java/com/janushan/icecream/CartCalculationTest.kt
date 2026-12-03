package com.janushan.icecream

import com.janushan.icecream.domain.model.CartItem
import com.janushan.icecream.domain.model.FulfilmentType
import com.janushan.icecream.domain.model.Product
import com.janushan.icecream.domain.pricing.CartPricing
import org.junit.Assert.assertEquals
import org.junit.Test

class CartCalculationTest {
    @Test
    fun subtotal_is_correct() {
        val boat = Product("boat", "Waffle Boat", "", 250)
        val cone = Product("cone", "Waffle Cone", "", 200)
        val items = listOf(CartItem(boat, 2), CartItem(cone, 1))

        assertEquals(700, CartPricing.subtotal(items))
    }

    @Test
    fun delivery_total_includes_fee() {
        val product = Product("p", "Scoop", "", 250)
        assertEquals(
            400,
            CartPricing.total(listOf(CartItem(product, 1)), FulfilmentType.DELIVERY, 150)
        )
    }

    @Test
    fun pickup_total_ignores_delivery_fee() {
        val product = Product("p", "Scoop", "", 250)
        assertEquals(
            250,
            CartPricing.total(listOf(CartItem(product, 1)), FulfilmentType.PICKUP, 150)
        )
    }
}
