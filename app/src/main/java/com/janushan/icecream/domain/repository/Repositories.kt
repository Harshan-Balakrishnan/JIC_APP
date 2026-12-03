package com.janushan.icecream.domain.repository

import com.janushan.icecream.domain.model.*
import kotlinx.coroutines.flow.Flow

interface ProductRepository {
    fun observeProducts(): Flow<List<Product>>
    fun observeProduct(id: String): Flow<Product?>
    suspend fun updateProduct(product: Product): Result<Unit> = Result.failure(UnsupportedOperationException("Product editing is unavailable."))
    suspend fun addProduct(product: Product): Result<Unit> = Result.failure(UnsupportedOperationException("Product creation is unavailable."))
}
interface CartRepository {
    fun observeCart(): Flow<List<CartItem>>
    suspend fun add(product: Product, quantity: Int = 1)
    suspend fun change(id: String, delta: Int)
    suspend fun remove(id: String)
    suspend fun clear()
}
interface OrderRepository {
    fun observeOrders(): Flow<List<CustomerOrder>>
    fun observeAllOrders(): Flow<List<CustomerOrder>> = kotlinx.coroutines.flow.emptyFlow()
    suspend fun place(items: List<CartItem>, fulfilment: FulfilmentType, deliveryFee: Int = 0, paymentMethod: PaymentMethod = if (fulfilment == FulfilmentType.DELIVERY) PaymentMethod.CASH_ON_DELIVERY else PaymentMethod.CASH_ON_PICKUP, deliveryAddress: String = "", deliveryLatitude: Double? = null, deliveryLongitude: Double? = null, timingType: OrderTimingType = OrderTimingType.ASAP, scheduledStartAt: Long? = null, promotionId: String? = null): Result<CustomerOrder>
    suspend fun updateOrderStatus(id: String, status: OrderStatus): Result<Unit> = Result.failure(UnsupportedOperationException("Order status editing is unavailable."))
    suspend fun submitBankReceipt(orderId: String, receiptUri: String, ocrText: String = ""): Result<PaymentStatus> = Result.failure(UnsupportedOperationException("Receipt verification is unavailable."))
    suspend fun reviewPayment(orderId: String, status: PaymentStatus, bankReference: String = "", receivedAmountMinor: Long? = null, reason: String = ""): Result<Unit> = Result.failure(UnsupportedOperationException("Payment review is unavailable."))
}
interface RewardRepository { fun observeSummary(): Flow<RewardSummary> }
interface PromotionRepository {
    fun observePromotions(): Flow<List<Promotion>>
    suspend fun updatePromotion(promotion: Promotion): Result<Unit> = Result.failure(UnsupportedOperationException("Promotion editing is unavailable."))
    suspend fun addPromotion(promotion: Promotion): Result<Unit> = Result.failure(UnsupportedOperationException("Promotion creation is unavailable."))
}

interface BusinessAnalyticsRepository {
    suspend fun fetch(days: Int = 30): Result<com.janushan.icecream.domain.analytics.BusinessSnapshot>
}
interface SettingsRepository {
    fun observeSettings(): Flow<AppSettings>
    suspend fun updateSettings(settings: AppSettings): Result<Unit>
}
