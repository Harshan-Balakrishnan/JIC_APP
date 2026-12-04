package com.janushan.icecream

import com.janushan.icecream.domain.analytics.calculateBusinessSnapshot
import com.janushan.icecream.domain.model.CartItem
import com.janushan.icecream.domain.model.CustomerOrder
import com.janushan.icecream.domain.model.OrderStatus
import com.janushan.icecream.domain.model.OrderTimingType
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

    @Test
    fun localDashboardUsesColomboWindowAndExcludesCancelledAndFutureOrders() {
        val now = java.time.Instant.parse("2026-12-04T19:00:00Z").toEpochMilli()
        val recentProduct = Product(id = "new", name = "Recent", price = 200)
        val oldProduct = Product(id = "old", name = "Old", price = 999)
        fun order(id: String, at: String, product: Product, total: Int, status: OrderStatus) =
            CustomerOrder(id = id, createdAt = java.time.Instant.parse(at).toEpochMilli(),
                items = listOf(CartItem(product, 1)), total = total, status = status)
        val orders = listOf(
            order("today", "2026-12-04T18:45:00Z", recentProduct, 200, OrderStatus.PENDING).copy(timingType = OrderTimingType.SCHEDULED),
            order("yesterday", "2026-12-04T18:00:00Z", recentProduct, 100, OrderStatus.COMPLETED),
            order("old", "2026-11-27T18:00:00Z", oldProduct, 999, OrderStatus.COMPLETED).copy(timingType = OrderTimingType.SCHEDULED),
            order("cancelled", "2026-12-04T18:50:00Z", oldProduct, 999, OrderStatus.CANCELLED),
            order("future", "2026-12-05T18:00:00Z", oldProduct, 999, OrderStatus.PENDING)
        )
        val snapshot = calculateBusinessSnapshot(orders, emptyList(), now)
        assertEquals(1, snapshot.todayOrders)
        assertEquals(200, snapshot.todaySales)
        assertEquals(300, snapshot.rangeSales)
        assertEquals(150, snapshot.averageOrderValue)
        assertEquals("Recent", snapshot.topProductName)
        assertEquals(1, snapshot.openOrders)
        assertEquals(1, snapshot.scheduledOrders)
    }
}
