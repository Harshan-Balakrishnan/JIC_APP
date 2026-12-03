package com.janushan.icecream.domain.pricing

import com.janushan.icecream.domain.model.CartItem
import com.janushan.icecream.domain.model.FulfilmentType

/** Pure pricing functions: easy to test and independent of Compose/Firebase. */
object CartPricing {
    fun subtotal(items: List<CartItem>): Int =
        items.sumOf { (it.product.price * it.quantity).coerceAtLeast(0) }

    fun total(items: List<CartItem>, fulfilment: FulfilmentType, deliveryFee: Int): Int =
        subtotal(items) + if (fulfilment == FulfilmentType.DELIVERY) deliveryFee.coerceAtLeast(0) else 0
}
