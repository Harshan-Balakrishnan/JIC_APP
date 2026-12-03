package com.janushan.icecream.domain.analytics

import com.janushan.icecream.domain.model.CustomerOrder
import com.janushan.icecream.domain.model.OrderStatus
import com.janushan.icecream.domain.model.Product
import java.util.Calendar

/**
 * Client-side operational snapshot used by the admin dashboard.
 * Firebase currently returns the latest 100 orders, so the UI labels these as a
 * recent-order window rather than pretending the numbers are lifetime analytics.
 */
data class BusinessSnapshot(
    val todayOrders: Int = 0,
    val todaySales: Int = 0,
    val openOrders: Int = 0,
    val pendingPayments: Int = 0,
    val rangeSales: Int = 0,
    val averageOrderValue: Int = 0,
    val lowStockProducts: Int = 0,
    val outOfStockProducts: Int = 0,
    val scheduledOrders: Int = 0,
    val topProductName: String = "No sales yet",
    val topProductUnits: Int = 0
)

fun calculateBusinessSnapshot(
    orders: List<CustomerOrder>,
    products: List<Product>,
    nowMillis: Long = System.currentTimeMillis()
): BusinessSnapshot {
    val startToday = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val startSevenDays = startToday - 6L * 24L * 60L * 60L * 1000L

    val valid = orders.filter { it.status != OrderStatus.CANCELLED }
    val today = valid.filter { it.createdAt >= startToday }
    val sevenDays = valid.filter { it.createdAt >= startSevenDays }
    val paymentPending = orders.count {
        it.paymentStatus.name == "PENDING_REVIEW" || it.paymentStatus.name == "AWAITING_RECEIPT"
    }
    val open = orders.count { it.status != OrderStatus.COMPLETED && it.status != OrderStatus.CANCELLED }

    val top = valid
        .flatMap { order -> order.items }
        .groupingBy { it.product.name.ifBlank { it.product.id } }
        .fold(0) { total, item -> total + item.quantity }
        .maxByOrNull { it.value }

    val low = products.count { it.stockManaged && it.stockQuantity in 1..it.lowStockThreshold }
    val out = products.count { it.stockManaged && it.stockQuantity <= 0 }

    return BusinessSnapshot(
        todayOrders = today.size,
        todaySales = today.sumOf { it.total },
        openOrders = open,
        pendingPayments = paymentPending,
        rangeSales = sevenDays.sumOf { it.total },
        averageOrderValue = if (valid.isEmpty()) 0 else valid.sumOf { it.total } / valid.size,
        lowStockProducts = low,
        outOfStockProducts = out,
        scheduledOrders = orders.count { it.timingType.name == "SCHEDULED" && it.status != OrderStatus.CANCELLED },
        topProductName = top?.key ?: "No sales yet",
        topProductUnits = top?.value ?: 0
    )
}
