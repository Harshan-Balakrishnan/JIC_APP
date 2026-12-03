package com.janushan.icecream

import com.janushan.icecream.domain.model.CartItem
import com.janushan.icecream.domain.model.Product
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CartVariantIdentityTest {
    @Test
    fun differentFlavours_doNotShareCartKey() {
        val chocolate = CartItem(Product(id = "cup", name = "Ice Cream Cup", flavour = "Chocolate"))
        val vanilla = CartItem(Product(id = "cup", name = "Ice Cream Cup", flavour = "Vanilla"))
        assertNotEquals(chocolate.cartKey, vanilla.cartKey)
    }

    @Test
    fun sameProductAndFlavour_useSameCartKey() {
        val first = CartItem(Product(id = "cup", name = "Ice Cream Cup", flavour = "Vanilla"))
        val second = CartItem(Product(id = "cup", name = "Ice Cream Cup", flavour = "vanilla"))
        assertEquals(first.cartKey, second.cartKey)
    }
}
