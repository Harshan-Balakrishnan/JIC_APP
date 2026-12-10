package com.janushan.icecream.domain.model

/**
 * Validate a positive cart increase against the product's most recently observed stock.
 * Different flavours of the same product share one stock pool. This is advisory:
 * the order service must revalidate current stock before accepting an order.
 */
fun validateCartIncrease(product: Product, cart: List<CartItem>, increase: Int) {
    require(increase > 0) { "Choose a positive quantity." }
    require(product.isPurchasable) { "This product is currently unavailable." }
    val current = cart.filter { it.product.id == product.id }.sumOf { it.quantity.toLong() }
    val requested = current + increase.toLong()
    require(requested <= Int.MAX_VALUE.toLong()) { "This quantity is too large." }
    if (product.stockManaged) {
        require(requested <= product.stockQuantity.toLong()) {
            "Only ${product.stockQuantity.coerceAtLeast(0)} available across this product's flavours."
        }
    }
}
