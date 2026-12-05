package com.janushan.icecream

import com.janushan.icecream.domain.model.AppSettings
import com.janushan.icecream.domain.model.FulfilmentType
import com.janushan.icecream.domain.model.PaymentMethod
import com.janushan.icecream.domain.model.availablePaymentMethods
import org.junit.Assert.assertEquals
import org.junit.Test

class CheckoutOptionsTest {
    @Test fun cashMethodsMatchFulfilment() {
        val settings = AppSettings(pickupEnabled = true, deliveryEnabled = true, cashOnPickup = true, cashOnDelivery = true, bankTransfer = true)
        assertEquals(listOf(PaymentMethod.CASH_ON_PICKUP, PaymentMethod.BANK_TRANSFER), availablePaymentMethods(settings, FulfilmentType.PICKUP))
        assertEquals(listOf(PaymentMethod.CASH_ON_DELIVERY, PaymentMethod.BANK_TRANSFER), availablePaymentMethods(settings, FulfilmentType.DELIVERY))
    }

    @Test fun disabledMethodsAreNotOffered() {
        val settings = AppSettings(pickupEnabled = true, deliveryEnabled = true, cashOnPickup = false, cashOnDelivery = false, bankTransfer = false, cardPayment = true, onlinePayment = true)
        assertEquals(emptyList<PaymentMethod>(), availablePaymentMethods(settings, FulfilmentType.PICKUP))
        assertEquals(emptyList<PaymentMethod>(), availablePaymentMethods(settings, FulfilmentType.DELIVERY))
    }

    @Test fun disabledFulfilmentDoesNotOfferItsCashMethod() {
        val settings = AppSettings(pickupEnabled = false, deliveryEnabled = false, cashOnPickup = true, cashOnDelivery = true, bankTransfer = false)
        assertEquals(emptyList<PaymentMethod>(), availablePaymentMethods(settings, FulfilmentType.PICKUP))
        assertEquals(emptyList<PaymentMethod>(), availablePaymentMethods(settings, FulfilmentType.DELIVERY))
    }
}
