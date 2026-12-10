package com.janushan.icecream.data

import com.janushan.icecream.domain.model.*
import com.janushan.icecream.domain.repository.PromotionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class DemoPromotionOrderTest {
    @Test fun usesCurrentEditedPromotionAndRejectsDisabledOffer() = runBlocking {
        val updates = MutableStateFlow(listOf(Promotion(id = "p", title = "Offer", percentage = 10, productIds = listOf("a"))))
        val repo = object : PromotionRepository {
            override fun observePromotions() = updates.asStateFlow()
        }
        val orders = DemoOrderRepository(repo)
        val items = listOf(CartItem(Product(id = "a", price = 200), 1), CartItem(Product(id = "b", price = 100), 1))
        suspend fun place() = orders.place(items, FulfilmentType.PICKUP, 0, PaymentMethod.CASH_ON_PICKUP, "", null, null, OrderTimingType.ASAP, null, "p")
        assertEquals(20, place().getOrThrow().discount)
        updates.value = listOf(Promotion(id = "p", title = "Edited", percentage = 25, productIds = listOf("b")))
        assertEquals(25, place().getOrThrow().discount)
        updates.value = listOf(Promotion(id = "p", active = false))
        assertTrue(place().isFailure)
    }
}
