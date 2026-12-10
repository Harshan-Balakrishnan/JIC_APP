package com.janushan.icecream.domain.model

data class Product(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val price: Int = 0,
    val flavour: String = "",
    val category: String = "",
    val imageUrl: String = "",
    val available: Boolean = true,
    val featured: Boolean = false,
    val popular: Boolean = false,
    val archived: Boolean = false,
    val displayOrder: Int = 0,
    val nameTa: String = "",
    val nameSi: String = "",
    val descriptionTa: String = "",
    val descriptionSi: String = "",
    val flavourTa: String = "",
    val flavourSi: String = "",
    val categoryTa: String = "",
    val categorySi: String = "",
    val deliveryAvailable: Boolean = true,
    val flavourRequired: Boolean = false,
    val flavourOptions: List<String> = emptyList(),
    val stockManaged: Boolean = false,
    val stockQuantity: Int = 0,
    val lowStockThreshold: Int = 5,
    val previewOnly: Boolean = false
)

val Product.isPurchasable: Boolean
    get() = !previewOnly && available && !archived && (!stockManaged || stockQuantity > 0)

fun Product.localized(language: String): Product = when (language.lowercase()) {
    "ta" -> copy(name = nameTa.ifBlank { name }, description = descriptionTa.ifBlank { description }, flavour = flavourTa.ifBlank { flavour }, category = categoryTa.ifBlank { category })
    "si" -> copy(name = nameSi.ifBlank { name }, description = descriptionSi.ifBlank { description }, flavour = flavourSi.ifBlank { flavour }, category = categorySi.ifBlank { category })
    else -> this
}

/** Search the original and translated catalogue fields regardless of display language. */
fun Product.matchesCatalogueQuery(query: String): Boolean {
    val term = query.trim()
    if (term.isEmpty()) return true
    return listOf(name, nameTa, nameSi, flavour, flavourTa, flavourSi, category, categoryTa, categorySi)
        .any { it.contains(term, ignoreCase = true) }
}

data class ScheduleLimits(val leadMinutes: Int, val horizonDays: Int, val ordersPerSlot: Int)

/** Parse complete values only; incomplete edits never silently change business settings. */
fun parseScheduleLimits(lead: String, horizon: String, capacity: String): ScheduleLimits? {
    fun digits(value: String): Int? {
        if (value.isEmpty() || value.length > 6 || value.any { it !in '0'..'9' }) return null
        return value.toIntOrNull()
    }
    val leadMinutes = digits(lead) ?: return null
    val horizonDays = digits(horizon) ?: return null
    val ordersPerSlot = digits(capacity) ?: return null
    if (leadMinutes !in 30..240 || horizonDays !in 1..14 || ordersPerSlot !in 1..50) return null
    return ScheduleLimits(leadMinutes, horizonDays, ordersPerSlot)
}

data class AppSettings(
    val brandName: String = "JANUSHAN ICE CREAM",
    val tagline: String = "A Scoop of Happiness",
    val heroTitle: String = "A Scoop of Happiness.",
    val heroSubtitle: String = "Premium ice cream • Since 2004 • Made in Sri Lanka",
    val heroTitleTa: String = "சுவையின் மகிழ்ச்சியை ரசியுங்கள்.",
    val heroTitleSi: String = "සතුටේ රසය විඳින්න.",
    val heroSubtitleTa: String = "",
    val heroSubtitleSi: String = "",
    val bannerImageUrl: String = "",
    val bannerImageUrls: List<String> = emptyList(),
    val logoImageUrl: String = "",
    val mascotHomeImageUrl: String = "",
    val mascotOffersImageUrl: String = "",
    val mascotMenuImageUrl: String = "",
    val mascotCheckoutImageUrl: String = "",
    val mascotSuccessImageUrl: String = "",
    val mascotProfileImageUrl: String = "",
    val mascotAdminImageUrl: String = "",
    val deliveryEnabled: Boolean = true,
    val pickupEnabled: Boolean = true,
    val deliveryFee: Int = 0,
    val deliveryBaseFee: Int = 0,
    val deliveryPerKm: Int = 0,
    val deliveryFreeAbove: Int = 0,
    val deliveryMaxKm: Double = 0.0,
    val storeLatitude: Double = 0.0,
    val storeLongitude: Double = 0.0,
    val minimumOrder: Int = 0,
    val storePhone: String = "024 222 6041",
    val storeAddress: String = "No: 256/4, Kali Kovil Road, Nelukkulam, Vavuniya, Sri Lanka",
    val defaultLanguage: String = "en",
    val cashOnDelivery: Boolean = true,
    val cashOnPickup: Boolean = true,
    val bankTransfer: Boolean = false,
    val cardPayment: Boolean = false,
    val onlinePayment: Boolean = false,
    val bankName: String = "",
    val bankAccountName: String = "",
    val bankAccountNumber: String = "",
    val bankBranch: String = "",
    val bankInstructions: String = "",
    val announcementEnabled: Boolean = true,
    val announcementTitle: String = "Sweet news from Janushan",
    val announcement: String = "",
    val announcementTa: String = "",
    val announcementSi: String = "",
    val acceptingOrders: Boolean = true,
    val temporaryClosureMessage: String = "Orders are temporarily paused. Please try again soon.",
    val scheduledOrdersEnabled: Boolean = true,
    val scheduleLeadMinutes: Int = 45,
    val scheduleHorizonDays: Int = 7,
    val maxScheduledOrdersPerSlot: Int = 8,
    // Demo-only until a single shared staging configuration is available.
    val festivalEnabled: Boolean = false,
    val festivalAutoFixed: Boolean = false,
    val festivalTheme: String = "",
    val festivalStartDate: String = "",
    val festivalEndDate: String = ""
)

data class CartItem(
    val product: Product,
    val quantity: Int = 1,
    val cartKey: String = "${product.id}::${product.flavour.trim().lowercase()}"
)
enum class FulfilmentType { PICKUP, DELIVERY }
enum class OrderStatus { PENDING, CONFIRMED, PREPARING, READY, OUT_FOR_DELIVERY, COMPLETED, CANCELLED }
enum class OrderTimingType { ASAP, SCHEDULED }
enum class PaymentMethod { CASH_ON_DELIVERY, CASH_ON_PICKUP, BANK_TRANSFER, CARD, ONLINE }
enum class PaymentStatus { NOT_REQUIRED, AWAITING_RECEIPT, PENDING_REVIEW, VERIFIED, REJECTED }

data class CustomerOrder(
    val id: String = "",
    val orderNumber: String = "",
    val items: List<CartItem> = emptyList(),
    val fulfilmentType: FulfilmentType = FulfilmentType.PICKUP,
    val subtotal: Int = 0,
    val discount: Int = 0,
    val promotionTitle: String = "",
    val total: Int = 0,
    val status: OrderStatus = OrderStatus.PENDING,
    val createdAt: Long = System.currentTimeMillis(),
    val timingType: OrderTimingType = OrderTimingType.ASAP,
    val scheduledStartAt: Long? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH_ON_PICKUP,
    val paymentStatus: PaymentStatus = PaymentStatus.NOT_REQUIRED,
    val deliveryFee: Int = 0,
    val deliveryDistanceKm: Double = 0.0,
    val deliveryAddress: String = "",
    val deliveryLatitude: Double? = null,
    val deliveryLongitude: Double? = null,
    val receiptUrl: String = "", // legacy only; new receipts use authenticated storage paths
    val receiptPath: String = "",
    val paymentReviewReason: String = ""
)

data class DeliveryQuote(val available: Boolean = false, val fee: Int = 0, val distanceKm: Double = 0.0, val message: String = "")

data class RewardSummary(val balance: Int = 0, val lifetimeEarned: Int = 0, val lifetimeRedeemed: Int = 0)

data class Promotion(val id: String = "", val title: String = "", val description: String = "", val percentage: Int = 0, val active: Boolean = true, val minimumSpend: Int = 0, val startsAt: Long = 0L, val endsAt: Long = Long.MAX_VALUE, val productIds: List<String> = emptyList(), val categories: List<String> = emptyList())
data class CustomerProfile(val uid: String = "demo-user", val displayName: String = "Janushan Customer", val email: String = "customer@example.com", val phone: String = "")
