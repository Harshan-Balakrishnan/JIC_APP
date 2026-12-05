package com.janushan.icecream.domain.model

import kotlinx.coroutines.CancellationException

/**
 * Clear the local cart only after an order has been confirmed.
 * A failed cart cleanup must not turn a confirmed order into an apparent failure.
 */
suspend fun clearCartAfterOrder(
    orderResult: Result<CustomerOrder>,
    clearCart: suspend () -> Unit
): Boolean {
    if (orderResult.isFailure) return true
    return try {
        clearCart()
        true
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }
}
