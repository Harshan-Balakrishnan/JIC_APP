package com.janushan.icecream.domain.pricing

import com.janushan.icecream.domain.model.CartItem
import com.janushan.icecream.domain.model.Promotion

/** Percentage offers follow the same product/category eligibility rule as the order service. */
object PromotionPricing {
    fun discount(items: List<CartItem>, promotion: Promotion, now: Long): Int? {
        if (!promotion.active || now < promotion.startsAt || now > promotion.endsAt) return null
        if (items.any { it.quantity <= 0 || it.product.price < 0 }) return null
        val subtotal = items.sumOf { it.product.price.toLong() * it.quantity.toLong() }
        if (subtotal < promotion.minimumSpend.toLong() || subtotal > Int.MAX_VALUE) return null
        val eligible = items.filter {
            (promotion.productIds.isEmpty() && promotion.categories.isEmpty()) ||
                it.product.id in promotion.productIds || it.product.category in promotion.categories
        }.sumOf { it.product.price.toLong() * it.quantity.toLong() }
        return (eligible * promotion.percentage.coerceIn(0, 100) / 100L).coerceAtMost(eligible).toInt()
    }
}
