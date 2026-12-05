package com.janushan.icecream.domain.model

/** Payment methods presented for the selected fulfilment, based on configured options. */
fun availablePaymentMethods(settings: AppSettings, fulfilment: FulfilmentType): List<PaymentMethod> = buildList {
    if (fulfilment == FulfilmentType.PICKUP && settings.pickupEnabled && settings.cashOnPickup) add(PaymentMethod.CASH_ON_PICKUP)
    if (fulfilment == FulfilmentType.DELIVERY && settings.deliveryEnabled && settings.cashOnDelivery) add(PaymentMethod.CASH_ON_DELIVERY)
    if (settings.bankTransfer) add(PaymentMethod.BANK_TRANSFER)
}
