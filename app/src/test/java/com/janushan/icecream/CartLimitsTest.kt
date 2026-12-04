package com.janushan.icecream

import com.janushan.icecream.domain.model.CartItem
import com.janushan.icecream.domain.model.Product
import com.janushan.icecream.domain.model.validateCartIncrease
import org.junit.Assert.assertThrows
import org.junit.Test

class CartLimitsTest {
    private val cup = Product(id = "cup", name = "Cup", stockManaged = true, stockQuantity = 3)

    @Test fun sharedStockCountsAllFlavours() {
        val cart = listOf(CartItem(cup.copy(flavour = "Vanilla"), 2))
        validateCartIncrease(cup.copy(flavour = "Chocolate"), cart, 1)
        assertThrows(IllegalArgumentException::class.java) {
            validateCartIncrease(cup.copy(flavour = "Chocolate"), cart, 2)
        }
    }

    @Test fun otherProductsDoNotConsumeStock() {
        val cart = listOf(CartItem(cup.copy(id = "other"), 100))
        validateCartIncrease(cup, cart, 3)
    }

    @Test fun rejectsUnavailableInvalidAndOverflowingQuantities() {
        assertThrows(IllegalArgumentException::class.java) { validateCartIncrease(cup, emptyList(), 0) }
        assertThrows(IllegalArgumentException::class.java) { validateCartIncrease(cup.copy(available = false), emptyList(), 1) }
        val unlimited = cup.copy(stockManaged = false)
        assertThrows(IllegalArgumentException::class.java) {
            validateCartIncrease(unlimited, listOf(CartItem(unlimited, Int.MAX_VALUE)), 1)
        }
    }
}
