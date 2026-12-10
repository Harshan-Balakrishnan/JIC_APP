package com.janushan.icecream.data

import android.content.Context
import com.janushan.icecream.domain.model.*
import com.janushan.icecream.domain.pricing.CartPricing
import com.janushan.icecream.domain.pricing.PromotionPricing
import com.janushan.icecream.domain.repository.*
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.*
import org.json.JSONArray
import org.json.JSONObject

class DemoProductRepository(context: Context) : ProductRepository {
    private val prefs = context.getSharedPreferences("jic_demo_products", Context.MODE_PRIVATE)
    private val products = MutableStateFlow(loadProducts())

    override fun observeProducts(): Flow<List<Product>> = products
    override fun observeProduct(id: String): Flow<Product?> = products.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun updateProduct(product: Product): Result<Unit> = runCatching {
        products.update { list -> list.map { if (it.id == product.id) product else it } }
        persist()
    }

    override suspend fun addProduct(product: Product): Result<Unit> = runCatching {
        products.update { list -> list + product.copy(displayOrder = list.size) }
        persist()
    }

    private fun loadProducts(): List<Product> {
        val raw = prefs.getString(KEY, null) ?: return sampleProducts()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    add(
                        Product(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            description = o.optString("description"),
                            price = o.optInt("price"),
                            flavour = o.optString("flavour"),
                            category = o.optString("category"),
                            imageUrl = o.optString("imageUrl"),
                            available = o.optBoolean("available", true),
                            featured = o.optBoolean("featured", false),
                            popular = o.optBoolean("popular", false),
                            archived = o.optBoolean("archived", false),
                            displayOrder = o.optInt("displayOrder", i),
                            nameTa = o.optString("nameTa"),
                            nameSi = o.optString("nameSi"),
                            descriptionTa = o.optString("descriptionTa"),
                            descriptionSi = o.optString("descriptionSi"),
                            flavourTa = o.optString("flavourTa"),
                            flavourSi = o.optString("flavourSi"),
                            categoryTa = o.optString("categoryTa"),
                            categorySi = o.optString("categorySi"),
                            deliveryAvailable = o.optBoolean("deliveryAvailable", true),
                            flavourRequired = o.optBoolean("flavourRequired", false),
                            flavourOptions = o.optString("flavourOptions").split("|").map { it.trim() }.filter { it.isNotBlank() },
                            stockManaged = o.optBoolean("stockManaged", false),
                            stockQuantity = o.optInt("stockQuantity", 0),
                            lowStockThreshold = o.optInt("lowStockThreshold", 5)
                        )
                    )
                }
            }
        }.getOrElse { sampleProducts() }
    }

    private fun persist() {
        val array = JSONArray()
        products.value.forEach { p ->
            array.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("description", p.description)
                    put("price", p.price)
                    put("flavour", p.flavour)
                    put("category", p.category)
                    put("imageUrl", p.imageUrl)
                    put("available", p.available)
                    put("featured", p.featured)
                    put("popular", p.popular)
                    put("archived", p.archived)
                    put("displayOrder", p.displayOrder)
                    put("nameTa", p.nameTa)
                    put("nameSi", p.nameSi)
                    put("descriptionTa", p.descriptionTa)
                    put("descriptionSi", p.descriptionSi)
                    put("flavourTa", p.flavourTa)
                    put("flavourSi", p.flavourSi)
                    put("categoryTa", p.categoryTa)
                    put("categorySi", p.categorySi)
                    put("deliveryAvailable", p.deliveryAvailable)
                    put("flavourRequired", p.flavourRequired)
                    put("flavourOptions", p.flavourOptions.joinToString("|"))
                    put("stockManaged", p.stockManaged)
                    put("stockQuantity", p.stockQuantity)
                    put("lowStockThreshold", p.lowStockThreshold)
                }
            )
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    companion object {
        private const val KEY = "products_json"

        fun sampleProducts() = listOf(
            Product("waffle_boat", "Waffle Boat", "Two generous scoops in a crisp waffle boat with premium toppings.", 250, "Mixed", "Waffle", imageUrl = "https://www.janushanicecream.lk/products/waffle-boat.webp", featured = true, popular = true),
            Product("waffle_cone", "Waffle Cone", "A classic crunchy waffle cone with a smooth Janushan scoop.", 200, "Vanilla", "Cone", imageUrl = "https://www.janushanicecream.lk/products/waffle-cone.webp", popular = true),
            Product("ice_chock", "Ice Chock", "A refreshing Janushan frozen favourite.", 120, "Chocolate", "Frozen Bar", imageUrl = "https://www.janushanicecream.lk/products/ice-chock.webp", popular = true),
            Product("ice_cup_cone", "Cup Cone", "A classic Janushan scoop served in a crunchy cone.", 150, "Vanilla", "Cone", imageUrl = "https://www.janushanicecream.lk/products/cup-cone.webp"),
            Product("ice_cream_cup", "Ice Cream Cup", "Creamy Janushan ice cream served in an easy-to-enjoy cup.", 150, "Vanilla", "Cup", imageUrl = "https://www.janushanicecream.lk/products/ice-cream-cup.webp"),
            Product("mini_special", "Mini Special", "A playful layered Janushan special made for a full little craving.", 500, "Mixed", "Special", imageUrl = "https://www.janushanicecream.lk/products/mini-special.webp", popular = true),
            Product("special", "Special", "A generous special with two scoops and a finishing mini scoop.", 500, "Mixed", "Special", imageUrl = "https://www.janushanicecream.lk/products/special.webp")
        )
    }
}


class DemoSettingsRepository(context: Context) : SettingsRepository {
    private val prefs = context.getSharedPreferences("jic_demo_settings", Context.MODE_PRIVATE)
    private val settings = MutableStateFlow(load())

    override fun observeSettings(): Flow<AppSettings> = settings

    override suspend fun updateSettings(value: AppSettings): Result<Unit> = runCatching {
        settings.value = value
        persist(value)
    }

    private fun load(): AppSettings {
        return AppSettings(
            brandName = prefs.getString("brandName", null) ?: "JANUSHAN ICE CREAM",
            tagline = prefs.getString("tagline", null) ?: "A Scoop of Happiness",
            heroTitle = prefs.getString("heroTitle", null) ?: "A Scoop of Happiness.",
            heroSubtitle = prefs.getString("heroSubtitle", null) ?: "Premium ice cream • Since 2004 • Made in Sri Lanka",
            heroTitleTa = prefs.getString("heroTitleTa", null) ?: "",
            heroTitleSi = prefs.getString("heroTitleSi", null) ?: "",
            heroSubtitleTa = prefs.getString("heroSubtitleTa", null) ?: "",
            heroSubtitleSi = prefs.getString("heroSubtitleSi", null) ?: "",
            bannerImageUrl = prefs.getString("bannerImageUrl", null) ?: "",
            bannerImageUrls = decodeStringList(prefs.getString("bannerImageUrls", null)),
            logoImageUrl = prefs.getString("logoImageUrl", null) ?: "",
            mascotHomeImageUrl = prefs.getString("mascotHomeImageUrl", null) ?: "",
            mascotOffersImageUrl = prefs.getString("mascotOffersImageUrl", null) ?: "",
            mascotMenuImageUrl = prefs.getString("mascotMenuImageUrl", null) ?: "",
            mascotCheckoutImageUrl = prefs.getString("mascotCheckoutImageUrl", null) ?: "",
            mascotSuccessImageUrl = prefs.getString("mascotSuccessImageUrl", null) ?: "",
            mascotProfileImageUrl = prefs.getString("mascotProfileImageUrl", null) ?: "",
            mascotAdminImageUrl = prefs.getString("mascotAdminImageUrl", null) ?: "",
            deliveryEnabled = prefs.getBoolean("deliveryEnabled", true),
            pickupEnabled = prefs.getBoolean("pickupEnabled", true),
            deliveryFee = prefs.getInt("deliveryFee", 0),
            deliveryBaseFee = prefs.getInt("deliveryBaseFee", 0),
            deliveryPerKm = prefs.getInt("deliveryPerKm", 0),
            deliveryFreeAbove = prefs.getInt("deliveryFreeAbove", 0),
            deliveryMaxKm = prefs.getString("deliveryMaxKm", null)?.toDoubleOrNull() ?: 0.0,
            storeLatitude = prefs.getString("storeLatitude", null)?.toDoubleOrNull() ?: 0.0,
            storeLongitude = prefs.getString("storeLongitude", null)?.toDoubleOrNull() ?: 0.0,
            minimumOrder = prefs.getInt("minimumOrder", 0),
            storePhone = prefs.getString("storePhone", null) ?: "024 222 6041",
            storeAddress = prefs.getString("storeAddress", null) ?: "No: 256/4, Kali Kovil Road, Nelukkulam, Vavuniya, Sri Lanka",
            defaultLanguage = prefs.getString("defaultLanguage", null) ?: "en",
            cashOnDelivery = prefs.getBoolean("cashOnDelivery", true),
            cashOnPickup = prefs.getBoolean("cashOnPickup", true),
            bankTransfer = prefs.getBoolean("bankTransfer", false),
            cardPayment = prefs.getBoolean("cardPayment", false),
            onlinePayment = prefs.getBoolean("onlinePayment", false),
            bankName = prefs.getString("bankName", null) ?: "",
            bankAccountName = prefs.getString("bankAccountName", null) ?: "",
            bankAccountNumber = prefs.getString("bankAccountNumber", null) ?: "",
            bankBranch = prefs.getString("bankBranch", null) ?: "",
            bankInstructions = prefs.getString("bankInstructions", null) ?: "",
            announcementEnabled = prefs.getBoolean("announcementEnabled", true),
            announcementTitle = prefs.getString("announcementTitle", null) ?: "Sweet news from Janushan",
            announcement = prefs.getString("announcement", null) ?: "",
            announcementTa = prefs.getString("announcementTa", null) ?: "",
            announcementSi = prefs.getString("announcementSi", null) ?: "",
            acceptingOrders = prefs.getBoolean("acceptingOrders", true),
            temporaryClosureMessage = prefs.getString("temporaryClosureMessage", null) ?: "Orders are temporarily paused. Please try again soon.",
            scheduledOrdersEnabled = prefs.getBoolean("scheduledOrdersEnabled", true),
            scheduleLeadMinutes = prefs.getInt("scheduleLeadMinutes", 45),
            scheduleHorizonDays = prefs.getInt("scheduleHorizonDays", 7),
            maxScheduledOrdersPerSlot = prefs.getInt("maxScheduledOrdersPerSlot", 8),
            festivalEnabled = prefs.getBoolean("festivalEnabled", false),
            festivalAutoFixed = prefs.getBoolean("festivalAutoFixed", false),
            festivalTheme = prefs.getString("festivalTheme", null) ?: "",
            festivalStartDate = prefs.getString("festivalStartDate", null) ?: "",
            festivalEndDate = prefs.getString("festivalEndDate", null) ?: ""
        )
    }

    private fun decodeStringList(raw: String?): List<String> = runCatching {
        if (raw.isNullOrBlank()) emptyList() else {
            val array = org.json.JSONArray(raw)
            buildList(array.length()) { for (i in 0 until array.length()) array.optString(i).takeIf { it.isNotBlank() }?.let(::add) }
        }
    }.getOrDefault(emptyList())

    private fun persist(v: AppSettings) {
        prefs.edit()
            .putString("brandName", v.brandName)
            .putString("tagline", v.tagline)
            .putString("heroTitle", v.heroTitle)
            .putString("heroSubtitle", v.heroSubtitle)
            .putString("heroTitleTa", v.heroTitleTa)
            .putString("heroTitleSi", v.heroTitleSi)
            .putString("heroSubtitleTa", v.heroSubtitleTa)
            .putString("heroSubtitleSi", v.heroSubtitleSi)
            .putString("bannerImageUrl", v.bannerImageUrl)
            .putString("bannerImageUrls", org.json.JSONArray(v.bannerImageUrls.filter { it.isNotBlank() }.distinct().take(8)).toString())
            .putString("logoImageUrl", v.logoImageUrl)
            .putString("mascotHomeImageUrl", v.mascotHomeImageUrl)
            .putString("mascotOffersImageUrl", v.mascotOffersImageUrl)
            .putString("mascotMenuImageUrl", v.mascotMenuImageUrl)
            .putString("mascotCheckoutImageUrl", v.mascotCheckoutImageUrl)
            .putString("mascotSuccessImageUrl", v.mascotSuccessImageUrl)
            .putString("mascotProfileImageUrl", v.mascotProfileImageUrl)
            .putString("mascotAdminImageUrl", v.mascotAdminImageUrl)
            .putBoolean("festivalEnabled", v.festivalEnabled)
            .putBoolean("festivalAutoFixed", v.festivalAutoFixed)
            .putString("festivalTheme", v.festivalTheme)
            .putString("festivalStartDate", v.festivalStartDate)
            .putString("festivalEndDate", v.festivalEndDate)
            .putBoolean("deliveryEnabled", v.deliveryEnabled)
            .putBoolean("pickupEnabled", v.pickupEnabled)
            .putInt("deliveryFee", v.deliveryFee)
            .putInt("deliveryBaseFee", v.deliveryBaseFee)
            .putInt("deliveryPerKm", v.deliveryPerKm)
            .putInt("deliveryFreeAbove", v.deliveryFreeAbove)
            .putString("deliveryMaxKm", v.deliveryMaxKm.toString())
            .putString("storeLatitude", v.storeLatitude.toString())
            .putString("storeLongitude", v.storeLongitude.toString())
            .putInt("minimumOrder", v.minimumOrder)
            .putString("storePhone", v.storePhone)
            .putString("storeAddress", v.storeAddress)
            .putString("defaultLanguage", v.defaultLanguage)
            .putBoolean("cashOnDelivery", v.cashOnDelivery)
            .putBoolean("cashOnPickup", v.cashOnPickup)
            .putBoolean("bankTransfer", v.bankTransfer)
            .putBoolean("cardPayment", v.cardPayment)
            .putBoolean("onlinePayment", v.onlinePayment)
            .putString("bankName", v.bankName)
            .putString("bankAccountName", v.bankAccountName)
            .putString("bankAccountNumber", v.bankAccountNumber)
            .putString("bankBranch", v.bankBranch)
            .putString("bankInstructions", v.bankInstructions)
            .putBoolean("announcementEnabled", v.announcementEnabled)
            .putString("announcementTitle", v.announcementTitle)
            .putString("announcement", v.announcement)
            .putString("announcementTa", v.announcementTa)
            .putString("announcementSi", v.announcementSi)
            .putBoolean("acceptingOrders", v.acceptingOrders)
            .putString("temporaryClosureMessage", v.temporaryClosureMessage)
            .putBoolean("scheduledOrdersEnabled", v.scheduledOrdersEnabled)
            .putInt("scheduleLeadMinutes", v.scheduleLeadMinutes)
            .putInt("scheduleHorizonDays", v.scheduleHorizonDays)
            .putInt("maxScheduledOrdersPerSlot", v.maxScheduledOrdersPerSlot)
            .apply()
    }
}

class DataStoreCartRepository(context: Context) : CartRepository {
    private val store = context.jicCartDataStore

    override fun observeCart(): Flow<List<CartItem>> =
        store.data
            .catch { error ->
                if (error is java.io.IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
                else throw error
            }
            .map { preferences ->
                decode(preferences[CART_JSON_KEY].orEmpty())
            }

    override suspend fun add(product: Product, quantity: Int) {
        store.edit { preferences ->
            val current = decode(preferences[CART_JSON_KEY].orEmpty()).toMutableList()
            validateCartIncrease(product, current, quantity)
            val key = cartKey(product)
            val index = current.indexOfFirst { it.cartKey == key }
            if (index >= 0) {
                val old = current[index]
                current[index] = old.copy(product = product, quantity = old.quantity + quantity)
            } else {
                current += CartItem(product = product, quantity = quantity, cartKey = key)
            }
            preferences[CART_JSON_KEY] = encode(current)
        }
    }

    override suspend fun change(id: String, delta: Int) {
        if (delta == 0) return
        store.edit { preferences ->
            val current = decode(preferences[CART_JSON_KEY].orEmpty()).toMutableList()
            val index = current.indexOfFirst { it.cartKey == id }
            if (index < 0) return@edit
            val item = current[index]
            if (delta > 0) validateCartIncrease(item.product, current, delta)
            val updated = item.quantity.toLong() + delta.toLong()
            if (updated <= 0) current.removeAt(index)
            else current[index] = item.copy(quantity = updated.toInt())
            preferences[CART_JSON_KEY] = encode(current)
        }
    }

    override suspend fun remove(id: String) {
        store.edit { preferences ->
            val current = decode(preferences[CART_JSON_KEY].orEmpty())
            preferences[CART_JSON_KEY] = encode(current.filterNot { it.cartKey == id })
        }
    }

    override suspend fun clear() {
        store.edit { it.remove(CART_JSON_KEY) }
    }

    private fun cartKey(product: Product): String =
        "${product.id}::${product.flavour.trim().lowercase()}"

    private fun encode(items: List<CartItem>): String {
        val array = org.json.JSONArray()
        items.forEach { item ->
            val o = org.json.JSONObject()
                .put("cartKey", item.cartKey)
                .put("productId", item.product.id)
                .put("productName", item.product.name)
                .put("price", item.product.price)
                .put("imageUrl", item.product.imageUrl)
                .put("flavour", item.product.flavour)
                .put("category", item.product.category)
                .put("deliveryAvailable", item.product.deliveryAvailable)
                .put("stockManaged", item.product.stockManaged)
                .put("stockQuantity", item.product.stockQuantity)
                .put("lowStockThreshold", item.product.lowStockThreshold)
                .put("quantity", item.quantity)
            array.put(o)
        }
        return array.toString()
    }

    private fun decode(raw: String): List<CartItem> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = org.json.JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val o = array.optJSONObject(i) ?: continue
                    val productId = o.optString("productId")
                    val name = o.optString("productName")
                    val cartKey = o.optString("cartKey")
                    val quantity = o.optInt("quantity", 0)
                    if (productId.isBlank() || cartKey.isBlank() || quantity <= 0) continue
                    add(
                        CartItem(
                            product = Product(
                                id = productId,
                                name = name,
                                price = o.optInt("price", 0),
                                imageUrl = o.optString("imageUrl"),
                                flavour = o.optString("flavour"),
                                category = o.optString("category"),
                                deliveryAvailable = o.optBoolean("deliveryAvailable", false),
                                stockManaged = o.optBoolean("stockManaged", false),
                                stockQuantity = o.optInt("stockQuantity", 0),
                                lowStockThreshold = o.optInt("lowStockThreshold", 5)
                            ),
                            quantity = quantity,
                            cartKey = cartKey
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private val CART_JSON_KEY = androidx.datastore.preferences.core.stringPreferencesKey("cart_json")
    }
}

class DemoOrderRepository(private val promotions: PromotionRepository) : OrderRepository {
    private val orders = MutableStateFlow<List<CustomerOrder>>(emptyList())
    override fun observeOrders(): Flow<List<CustomerOrder>> = orders
    override fun observeAllOrders(): Flow<List<CustomerOrder>> = orders
    override suspend fun place(items: List<CartItem>, fulfilment: FulfilmentType, deliveryFee: Int, paymentMethod: PaymentMethod, deliveryAddress: String, deliveryLatitude: Double?, deliveryLongitude: Double?, timingType: OrderTimingType, scheduledStartAt: Long?, promotionId: String?): Result<CustomerOrder> {
        if(items.isEmpty()) return Result.failure(IllegalStateException("Cart is empty"))
        if(fulfilment == FulfilmentType.DELIVERY && items.any { !it.product.deliveryAvailable }) return Result.failure(IllegalStateException("One or more products are pickup-only."))
        val subtotal = CartPricing.subtotal(items)
        val promotion = promotionId?.let { id -> promotions.observePromotions().first().firstOrNull { it.id == id } }
        val calculated = promotion?.let { PromotionPricing.discount(items, it, System.currentTimeMillis()) }
        if (promotionId != null && calculated == null) return Result.failure(IllegalStateException("Offer is unavailable or its minimum spend has not been reached."))
        val discount = calculated ?: 0
        val total=CartPricing.total(items, fulfilment, deliveryFee) - discount
        val order=CustomerOrder(id="demo-${System.currentTimeMillis()}", orderNumber="JIC-${System.currentTimeMillis().toString().takeLast(6)}", items=items, fulfilmentType=fulfilment, subtotal=subtotal, discount=discount, promotionTitle=promotion?.title.orEmpty(), total=total, paymentMethod=paymentMethod, paymentStatus=if(paymentMethod==PaymentMethod.BANK_TRANSFER) PaymentStatus.AWAITING_RECEIPT else PaymentStatus.NOT_REQUIRED, deliveryFee=if(fulfilment==FulfilmentType.DELIVERY) deliveryFee else 0, deliveryAddress=deliveryAddress, deliveryLatitude=deliveryLatitude, deliveryLongitude=deliveryLongitude, timingType=timingType, scheduledStartAt=scheduledStartAt)
        orders.value=listOf(order)+orders.value
        return Result.success(order)
    }

    override suspend fun updateOrderStatus(id: String, status: OrderStatus): Result<Unit> = runCatching {
        orders.update { list -> list.map { if (it.id == id) it.copy(status = status) else it } }
    }

    override suspend fun submitBankReceipt(orderId: String, receiptUri: String, ocrText: String): Result<PaymentStatus> = runCatching {
        orders.update { list -> list.map { if (it.id == orderId) it.copy(receiptUrl = receiptUri, paymentStatus = PaymentStatus.PENDING_REVIEW) else it } }
        PaymentStatus.PENDING_REVIEW
    }
    override suspend fun reviewPayment(orderId: String, status: PaymentStatus, bankReference: String, receivedAmountMinor: Long?, reason: String): Result<Unit> = runCatching {
        orders.update { list -> list.map { if (it.id == orderId) it.copy(paymentStatus = status) else it } }
    }
}

class DemoRewardRepository : RewardRepository {
    override fun observeSummary(): Flow<RewardSummary> = flowOf(RewardSummary(balance=127,lifetimeEarned=167,lifetimeRedeemed=40))
}

class DemoPromotionRepository(context: Context) : PromotionRepository {
    private val prefs = context.getSharedPreferences("jic_demo_promotions", Context.MODE_PRIVATE)
    private val promotions = MutableStateFlow(load())

    override fun observePromotions(): Flow<List<Promotion>> = promotions

    override suspend fun updatePromotion(promotion: Promotion): Result<Unit> = runCatching {
        promotions.update { list -> list.map { if (it.id == promotion.id) promotion else it } }
        persist()
    }

    override suspend fun addPromotion(promotion: Promotion): Result<Unit> = runCatching {
        promotions.update { it + promotion.copy(id = promotion.id.ifBlank { "promo-${System.currentTimeMillis()}" }) }
        persist()
    }

    private fun load(): List<Promotion> {
        val raw = prefs.getString("json", null)
        if (raw.isNullOrBlank()) return defaultPromotions()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    add(Promotion(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        description = o.optString("description"),
                        percentage = o.optInt("percentage"),
                        active = o.optBoolean("active", true),
                        minimumSpend = o.optInt("minimumSpend", 0),
                        startsAt = o.optLong("startsAt", 0L),
                        endsAt = o.optLong("endsAt", Long.MAX_VALUE),
                        productIds = o.optJSONArray("productIds")?.let { ids -> (0 until ids.length()).mapNotNull { i -> ids.optString(i).takeIf(String::isNotBlank) } } ?: emptyList(),
                        categories = o.optJSONArray("categories")?.let { ids -> (0 until ids.length()).mapNotNull { i -> ids.optString(i).takeIf(String::isNotBlank) } } ?: emptyList()
                    ))
                }
            }
        }.getOrElse { defaultPromotions() }
    }

    private fun persist() {
        val array = JSONArray()
        promotions.value.forEach {
            array.put(JSONObject().apply {
                put("id", it.id)
                put("title", it.title)
                put("description", it.description)
                put("percentage", it.percentage)
                put("active", it.active)
                put("minimumSpend", it.minimumSpend)
                put("startsAt", it.startsAt)
                put("endsAt", it.endsAt)
                put("productIds", JSONArray(it.productIds))
                put("categories", JSONArray(it.categories))
            })
        }
        prefs.edit().putString("json", array.toString()).apply()
    }

    private fun defaultPromotions() = listOf(
        Promotion("weekend", "Weekend Scoop Deal", "Enjoy 10% off your order.", 10, true),
        Promotion("happy-hour", "Happy Scoop Hour", "Enjoy 15% off your order.", 15, true)
    )

}

class DemoBusinessAnalyticsRepository : BusinessAnalyticsRepository {
    override suspend fun fetch(days: Int): Result<com.janushan.icecream.domain.analytics.BusinessSnapshot> =
        Result.success(com.janushan.icecream.domain.analytics.BusinessSnapshot())
}
