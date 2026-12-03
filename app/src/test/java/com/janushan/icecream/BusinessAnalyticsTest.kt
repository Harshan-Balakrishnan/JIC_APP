package com.janushan.icecream

import com.janushan.icecream.domain.analytics.calculateBusinessSnapshot
import com.janushan.icecream.domain.model.CartItem
import com.janushan.icecream.domain.model.CustomerOrder
import com.janushan.icecream.domain.model.OrderStatus
import com.janushan.icecream.domain.model.Product
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BusinessAnalyticsTest {
    @Test
    fun dashboard_counts_sales_stock_and_top_product() {
        val now = System.currentTimeMillis()
        val scoop = Product(id = "1", name = "Chocolate Cup", price = 350, stockManaged = true, stockQuantity = 2, lowStockThreshold = 5)
        val order = CustomerOrder(
            id = "o1",
            orderNumber = "JIC-123456",
            items = listOf(CartItem(scoop, 3)),
            total = 1050,
            status = OrderStatus.COMPLETED,
            createdAt = now
        )
        val snapshot = calculateBusinessSnapshot(listOf(order), listOf(scoop), now)
        assertEquals(1, snapshot.todayOrders)
        assertEquals(1050, snapshot.todaySales)
        assertEquals(1050, snapshot.averageOrderValue)
        assertEquals("Chocolate Cup", snapshot.topProductName)
        assertEquals(3, snapshot.topProductUnits)
        assertEquals(1, snapshot.lowStockProducts)
        assertEquals(0, snapshot.outOfStockProducts)
        assertTrue(snapshot.rangeSales >= 1050)
    }
}
