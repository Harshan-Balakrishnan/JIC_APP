package com.janushan.icecream

import com.janushan.icecream.domain.model.CustomerOrder
import com.janushan.icecream.domain.model.clearCartAfterOrder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderCompletionTest {
    @Test fun confirmedOrderClearsCart() = runTest {
        var called = false
        val cleared = clearCartAfterOrder(Result.success(CustomerOrder(id = "order"))) { called = true }
        assertTrue(called)
        assertTrue(cleared)
    }

    @Test fun failedOrderDoesNotClearCart() = runTest {
        var called = false
        val noWarning = clearCartAfterOrder(Result.failure(IllegalStateException("failed"))) { called = true }
        assertFalse(called)
        assertTrue(noWarning)
    }

    @Test fun cleanupFailureIsReportedWithoutChangingOrderResult() = runTest {
        val order = Result.success(CustomerOrder(id = "order"))
        val cleared = clearCartAfterOrder(order) { throw java.io.IOException("storage unavailable") }
        assertFalse(cleared)
        assertTrue(order.isSuccess)
    }

    @Test fun cancellationIsNotSwallowed() = runTest {
        var cancelled = false
        try {
            clearCartAfterOrder(Result.success(CustomerOrder(id = "order"))) { throw CancellationException("cancel") }
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertTrue(cancelled)
    }
}
