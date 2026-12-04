package com.janushan.icecream.data

import com.janushan.icecream.domain.model.Product
import com.janushan.icecream.domain.repository.OrderRepository
import com.janushan.icecream.domain.repository.ProductRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Dispatchers

/** Staging-only repository: the ERP API is authoritative for price and availability. */
internal class ErpApiProductRepository(
    private val editorial: ProductRepository,
    private val api: ErpCatalogueApiClient = ErpCatalogueApiClient()
) : ProductRepository {
    private fun observePublication(): Flow<Map<String, Any?>?> = flow {
        while (currentCoroutineContext().isActive) {
            val publication = try {
                api.fetchPublication()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            emit(publication)
            delay(60_000L)
        }
    }.flowOn(Dispatchers.IO)

    private fun previewClock(): Flow<Long> = flow {
        while (currentCoroutineContext().isActive) {
            emit(System.currentTimeMillis())
            delay(15_000L)
        }
    }

    override fun observeProducts(): Flow<List<Product>> =
        combine(editorial.observeProducts(), observePublication(), previewClock()) { products, publication, now ->
            ErpCataloguePreview.merge(products, publication, now)
        }

    override fun observeProduct(id: String): Flow<Product?> =
        observeProducts().map { products -> products.firstOrNull { it.id == id } }

    override suspend fun updateProduct(product: Product): Result<Unit> =
        Result.failure(UnsupportedOperationException("ERP catalogue preview is read-only."))

    override suspend fun addProduct(product: Product): Result<Unit> =
        Result.failure(UnsupportedOperationException("ERP catalogue preview is read-only."))
}

/** Prevents cached carts or legacy Firebase functions from placing orders in catalogue-preview mode. */
internal class PreviewReadOnlyOrderRepository(
    private val delegate: OrderRepository
) : OrderRepository {
    override fun observeOrders() = delegate.observeOrders()
    override fun observeAllOrders() = delegate.observeAllOrders()

    override suspend fun place(
        items: List<com.janushan.icecream.domain.model.CartItem>,
        fulfilment: com.janushan.icecream.domain.model.FulfilmentType,
        deliveryFee: Int,
        paymentMethod: com.janushan.icecream.domain.model.PaymentMethod,
        deliveryAddress: String,
        deliveryLatitude: Double?,
        deliveryLongitude: Double?,
        timingType: com.janushan.icecream.domain.model.OrderTimingType,
        scheduledStartAt: Long?,
        promotionId: String?
    ): Result<com.janushan.icecream.domain.model.CustomerOrder> =
        Result.failure(IllegalStateException("Checkout is disabled while the ERP catalogue is in read-only preview."))

    override suspend fun updateOrderStatus(
        id: String,
        status: com.janushan.icecream.domain.model.OrderStatus
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Order updates are disabled in ERP catalogue preview."))

    override suspend fun submitBankReceipt(
        orderId: String,
        receiptUri: String,
        ocrText: String
    ): Result<com.janushan.icecream.domain.model.PaymentStatus> =
        Result.failure(UnsupportedOperationException("Payment submission is disabled in ERP catalogue preview."))

    override suspend fun reviewPayment(
        orderId: String,
        status: com.janushan.icecream.domain.model.PaymentStatus,
        bankReference: String,
        receivedAmountMinor: Long?,
        reason: String
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Payment review is disabled in ERP catalogue preview."))
}
