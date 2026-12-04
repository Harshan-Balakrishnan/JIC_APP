package com.janushan.icecream.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import android.content.Context
import android.net.Uri
import com.google.firebase.firestore.MetadataChanges
import com.janushan.icecream.BuildConfig
import kotlinx.coroutines.delay
import com.janushan.icecream.domain.model.*
import com.janushan.icecream.domain.repository.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await

class FirebaseProductRepository(
    private val context: Context,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) : ProductRepository {
    private fun observeEditorialProducts(): Flow<List<Product>> = callbackFlow {
        val registration = db.collection("products").whereEqualTo("archived", false)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if(err!=null){ close(err); return@addSnapshotListener }
                if(BuildConfig.USE_ERP_PREVIEW && (snap == null || snap.metadata.isFromCache || snap.metadata.hasPendingWrites())) { trySend(emptyList()); return@addSnapshotListener }
                val list=snap?.documents?.map { d ->
                    Product(
                        id=d.id,
                        name=d.getString("name") ?: "",
                        description=d.getString("description") ?: "",
                        price=(d.getLong("price") ?: 0L).toInt(),
                        flavour=d.getString("flavour") ?: "",
                        category=d.getString("category") ?: "",
                        imageUrl=d.getString("imageUrl") ?: "",
                        available=d.getBoolean("available") ?: true,
                        featured=d.getBoolean("featured") ?: false,
                        popular=d.getBoolean("popular") ?: false,
                        archived=d.getBoolean("archived") ?: false,
                        displayOrder=(d.getLong("displayOrder") ?: 0L).toInt(),
                        nameTa=d.getString("nameTa") ?: "",
                        nameSi=d.getString("nameSi") ?: "",
                        descriptionTa=d.getString("descriptionTa") ?: "",
                        descriptionSi=d.getString("descriptionSi") ?: "",
                        flavourTa=d.getString("flavourTa") ?: "",
                        flavourSi=d.getString("flavourSi") ?: "",
                        categoryTa=d.getString("categoryTa") ?: "",
                        categorySi=d.getString("categorySi") ?: "",
                        deliveryAvailable=d.getBoolean("deliveryAvailable") ?: true,
                        flavourRequired=d.getBoolean("flavourRequired") ?: false,
                        flavourOptions=(d.get("flavourOptions") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                        stockManaged=d.getBoolean("stockManaged") ?: false,
                        stockQuantity=(d.getLong("stockQuantity") ?: 0L).toInt(),
                        lowStockThreshold=(d.getLong("lowStockThreshold") ?: 5L).toInt()
                    )
                }?.sortedWith(compareBy<Product>{it.displayOrder}.thenBy{it.name}) ?: emptyList()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }
    private fun observePublication(): Flow<Map<String,Any>?> = callbackFlow {
        val registration=db.collection("catalogue_publication").document("current")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if(err!=null || snap==null || !snap.exists() || snap.metadata.isFromCache || snap.metadata.hasPendingWrites()) trySend(null)
                else trySend(snap.data)
            }
        awaitClose { registration.remove() }
    }
    private fun previewClock(): Flow<Long> = flow { while(true) { emit(System.currentTimeMillis()); delay(15_000L) } }
    override fun observeProducts(): Flow<List<Product>> =
        if(!BuildConfig.USE_ERP_PREVIEW) observeEditorialProducts()
        else combine(observeEditorialProducts(),observePublication(),previewClock()) { editorial,publication,now ->
            ErpCataloguePreview.merge(editorial,publication,now)
        }
    override fun observeProduct(id: String): Flow<Product?> = observeProducts().map { it.firstOrNull { p -> p.id==id } }

    override suspend fun updateProduct(product: Product): Result<Unit> = runCatching {
        require(!BuildConfig.USE_ERP_PREVIEW) { "ERP catalogue preview is read-only." }
        val ready = uploadLocalImageIfNeeded(product)
        db.collection("products").document(ready.id).set(ready.toMap()).await()
    }

    override suspend fun addProduct(product: Product): Result<Unit> = runCatching {
        require(!BuildConfig.USE_ERP_PREVIEW) { "ERP catalogue preview is read-only." }
        val id = product.id.ifBlank { java.util.UUID.randomUUID().toString() }
        val ready = uploadLocalImageIfNeeded(product.copy(id = id))
        db.collection("products").document(id).set(ready.toMap()).await()
    }

    private suspend fun uploadLocalImageIfNeeded(product: Product): Product {
        val url = product.imageUrl
        if (!url.startsWith("content://")) return product
        val uri = Uri.parse(url)
        val input = context.contentResolver.openInputStream(uri)
            ?: return product.copy(imageUrl = "")
        input.use { stream ->
            val ref = storage.reference.child("products/${product.id}/image_${System.currentTimeMillis()}.jpg")
            ref.putStream(stream).await()
            return product.copy(imageUrl = ref.downloadUrl.await().toString())
        }
    }

    private fun Product.toMap(): Map<String, Any> = mapOf(
        "name" to name,
        "description" to description,
        "price" to price,
        "flavour" to flavour,
        "category" to category,
        "imageUrl" to imageUrl,
        "available" to available,
        "featured" to featured,
        "popular" to popular,
        "archived" to archived,
        "displayOrder" to displayOrder,
        "nameTa" to nameTa,
        "nameSi" to nameSi,
        "descriptionTa" to descriptionTa,
        "descriptionSi" to descriptionSi,
        "flavourTa" to flavourTa,
        "flavourSi" to flavourSi,
        "categoryTa" to categoryTa,
        "categorySi" to categorySi,
        "deliveryAvailable" to deliveryAvailable,
        "flavourRequired" to flavourRequired,
        "flavourOptions" to flavourOptions,
        "stockManaged" to stockManaged,
        "stockQuantity" to stockQuantity,
        "lowStockThreshold" to lowStockThreshold
    )
}

class FirebaseOrderRepository(
    private val contextForReceipt: Context? = null,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
 ) : OrderRepository {
    private fun DocumentSnapshot.toCustomerOrder(): CustomerOrder {
        val itemMaps = (get("items") as? List<*>) ?: emptyList<Any>()
        val items = itemMaps.mapNotNull { raw ->
            val m = raw as? Map<*, *> ?: return@mapNotNull null
            val productId = m["productId"]?.toString().orEmpty()
            if (productId.isBlank()) return@mapNotNull null
            val name = m["productName"]?.toString().orEmpty()
            val price = (m["unitPrice"] as? Number)?.toInt() ?: 0
            val quantity = (m["quantity"] as? Number)?.toInt() ?: 0
            val imageUrl = m["imageUrl"]?.toString().orEmpty()
            val flavour = m["flavour"]?.toString().orEmpty()
            if (quantity <= 0) return@mapNotNull null
            CartItem(Product(productId, name, "", price, flavour, m["category"]?.toString().orEmpty(), imageUrl), quantity)
        }
        return CustomerOrder(
            id=id,
            orderNumber=getString("orderNumber") ?: id.take(8),
            items=items,
            fulfilmentType=runCatching{FulfilmentType.valueOf(getString("fulfilmentType")?:"PICKUP")}.getOrDefault(FulfilmentType.PICKUP),
            subtotal=(getLong("subtotal")?:0L).toInt(),
            discount=(getLong("discount")?:0L).toInt(),
            promotionTitle=getString("promotionTitle") ?: "",
            total=(getLong("total")?:0).toInt(),
            paymentMethod=runCatching { PaymentMethod.valueOf(getString("paymentMethod") ?: "CASH_ON_PICKUP") }.getOrDefault(PaymentMethod.CASH_ON_PICKUP),
            paymentStatus=runCatching { PaymentStatus.valueOf(getString("paymentStatus") ?: "NOT_REQUIRED") }.getOrDefault(PaymentStatus.NOT_REQUIRED),
            deliveryFee=(getLong("deliveryFee") ?: 0L).toInt(),
            deliveryDistanceKm=getDouble("deliveryDistanceKm") ?: 0.0,
            deliveryAddress=getString("deliveryAddress") ?: "",
            deliveryLatitude=getDouble("deliveryLatitude"),
            deliveryLongitude=getDouble("deliveryLongitude"),
            receiptUrl=getString("receiptUrl") ?: "",
            receiptPath=getString("receiptPath") ?: "",
            paymentReviewReason=getString("paymentReviewReason") ?: "",
            status=runCatching{OrderStatus.valueOf(getString("status")?:"PENDING")}.getOrDefault(OrderStatus.PENDING),
            createdAt=getTimestamp("createdAt")?.toDate()?.time ?: 0L,
            timingType=runCatching{OrderTimingType.valueOf(getString("timingType")?:"ASAP")}.getOrDefault(OrderTimingType.ASAP),
            scheduledStartAt=getTimestamp("scheduledStartAt")?.toDate()?.time
        )
    }

    override fun observeOrders(): Flow<List<CustomerOrder>> = callbackFlow {
        val uid=auth.currentUser?.uid
        if(uid==null){ trySend(emptyList()); close(); return@callbackFlow }
        val reg=db.collection("orders").whereEqualTo("userId",uid).addSnapshotListener { snap, err ->
            if(err!=null){close(err);return@addSnapshotListener}
            val orders=snap?.documents?.map { it.toCustomerOrder() }?.sortedByDescending { it.createdAt } ?: emptyList()
            trySend(orders)
        }
        awaitClose { reg.remove() }
    }

    override fun observeAllOrders(): Flow<List<CustomerOrder>> = callbackFlow {
        val registration = db.collection("orders")
            .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(100)
            .addSnapshotListener { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            val orders = snap?.documents?.map { it.toCustomerOrder() }?.sortedByDescending { it.createdAt } ?: emptyList()
            trySend(orders)
        }
        awaitClose { registration.remove() }
    }

    override suspend fun updateOrderStatus(id: String, status: OrderStatus): Result<Unit> = runCatching {
        functions.getHttpsCallable("adminUpdateOrderStatus")
            .call(mapOf("orderId" to id, "newStatus" to status.name))
            .await()
    }

    override suspend fun place(items: List<CartItem>, fulfilment: FulfilmentType, deliveryFee: Int, paymentMethod: PaymentMethod, deliveryAddress: String, deliveryLatitude: Double?, deliveryLongitude: Double?, timingType: OrderTimingType, scheduledStartAt: Long?, promotionId: String?): Result<CustomerOrder> = runCatching {
        if (auth.currentUser == null) auth.signInAnonymously().await()
        // Reuse the same idempotency key when the same checkout is retried after a
        // timeout or process interruption. A fresh UUID on every tap can create a
        // second order when the first server response was lost.
        val requestItems = items.map { mapOf("productId" to it.product.id, "quantity" to it.quantity, "flavour" to it.product.flavour) }
        val fingerprintSource = listOf(
            requestItems.sortedBy { "${it["productId"]}|${it["flavour"]}" }.joinToString(";") { "${it["productId"]}:${it["quantity"]}:${it["flavour"]}" },
            fulfilment.name, paymentMethod.name, deliveryAddress,
            deliveryLatitude?.toString().orEmpty(), deliveryLongitude?.toString().orEmpty(),
            timingType.name, scheduledStartAt?.toString().orEmpty(), promotionId.orEmpty()
        ).joinToString("\u001f")
        val fingerprint = java.security.MessageDigest.getInstance("SHA-256")
            .digest(fingerprintSource.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val prefs = contextForReceipt?.getSharedPreferences("jic_order_submission", Context.MODE_PRIVATE)
        val previousFingerprint = prefs?.getString("fingerprint", null)
        val requestId = if (previousFingerprint == fingerprint) {
            prefs?.getString("request_id", null) ?: java.util.UUID.randomUUID().toString().also {
                prefs?.edit()?.putString("fingerprint", fingerprint)?.putString("request_id", it)?.apply()
            }
        } else {
            java.util.UUID.randomUUID().toString().also {
                prefs?.edit()?.putString("fingerprint", fingerprint)?.putString("request_id", it)?.apply()
            }
        }
        val data=mapOf(
            "items" to requestItems,
            "fulfilmentType" to fulfilment.name,
            "paymentMethod" to paymentMethod.name,
            "timingType" to timingType.name,
            "scheduledStartAt" to scheduledStartAt,
            "customerNote" to "",
            "requestId" to requestId,
            "deliveryFee" to deliveryFee,
            "deliveryAddress" to deliveryAddress,
            "deliveryLatitude" to deliveryLatitude,
            "deliveryLongitude" to deliveryLongitude,
            "promotionId" to promotionId
        )
        val response=functions.getHttpsCallable("placeOrder").call(data).await().data as Map<*,*>
        prefs?.edit()?.remove("fingerprint")?.remove("request_id")?.apply()
        CustomerOrder(id=response["orderId"] as String, orderNumber=response["orderNumber"] as String, items=items, fulfilmentType=fulfilment, subtotal=(response["subtotal"] as? Number)?.toInt() ?: items.sumOf{it.product.price*it.quantity}, discount=(response["discount"] as? Number)?.toInt() ?: 0, promotionTitle=response["promotionTitle"] as? String ?: "", paymentMethod=paymentMethod, paymentStatus=if(paymentMethod==PaymentMethod.BANK_TRANSFER) PaymentStatus.AWAITING_RECEIPT else PaymentStatus.NOT_REQUIRED, deliveryFee=(response["deliveryFee"] as? Number)?.toInt() ?: deliveryFee, deliveryAddress=deliveryAddress, deliveryLatitude=deliveryLatitude, deliveryLongitude=deliveryLongitude, timingType=timingType, scheduledStartAt=scheduledStartAt, total=(response["total"] as? Number)?.toInt() ?: (items.sumOf{it.product.price*it.quantity} + if (fulfilment == FulfilmentType.DELIVERY) deliveryFee else 0))
    }

    override suspend fun submitBankReceipt(orderId: String, receiptUri: String, ocrText: String): Result<PaymentStatus> = runCatching {
        val uid = auth.currentUser?.uid ?: error("Please sign in first.")
        require(receiptUri.startsWith("content://")) { "Select a receipt image." }
        val resolver = contextForReceipt?.contentResolver ?: error("Receipt access unavailable.")
        val uri = Uri.parse(receiptUri)
        val mime = resolver.getType(uri) ?: error("Select a JPEG, PNG or WebP image.")
        val ext = when (mime) { "image/jpeg" -> "jpg"; "image/png" -> "png"; "image/webp" -> "webp"; else -> error("Select a JPEG, PNG or WebP image.") }
        val path = "payment_receipts/$uid/$orderId/${java.util.UUID.randomUUID()}.$ext"
        val ref = FirebaseStorage.getInstance().reference.child(path)
        val input = resolver.openInputStream(uri) ?: error("Unable to read receipt image.")
        val metadata = com.google.firebase.storage.StorageMetadata.Builder().setContentType(mime).build()
        input.use { ref.putStream(it, metadata).await() }
        val response = functions.getHttpsCallable("verifyBankReceipt").call(mapOf("orderId" to orderId, "receiptPath" to path)).await().data as Map<*, *>
        runCatching { PaymentStatus.valueOf(response["status"] as? String ?: PaymentStatus.PENDING_REVIEW.name) }.getOrDefault(PaymentStatus.PENDING_REVIEW)
    }

    override suspend fun reviewPayment(orderId: String, status: PaymentStatus, bankReference: String, receivedAmountMinor: Long?, reason: String): Result<Unit> = runCatching {
        functions.getHttpsCallable("adminReviewPayment").call(mapOf("orderId" to orderId, "status" to status.name, "bankReference" to bankReference, "receivedAmountMinor" to receivedAmountMinor, "reason" to reason)).await()
        Unit
    }
}

class FirebaseSettingsRepository(
    private val context: Context,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) : SettingsRepository {
    override fun observeSettings(): Flow<AppSettings> = callbackFlow {
        val registration = db.collection("settings").document("brand")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(err)
                    return@addSnapshotListener
                }
                trySend(snap?.toAppSettings() ?: AppSettings())
            }
        awaitClose { registration.remove() }
    }

    override suspend fun updateSettings(settings: AppSettings): Result<Unit> = runCatching {
        val ready = uploadBrandImages(settings)
        FirebaseFunctions.getInstance().getHttpsCallable("adminUpdateBusinessSettings")
            .call(ready.toMap()).await()
        Unit
    }

    private suspend fun uploadBrandImages(settings: AppSettings): AppSettings {
        suspend fun uploadIfLocal(value: String, path: String): String {
            if (value.isBlank()) return value
            val uri = Uri.parse(value)
            if (uri.scheme != "content" && uri.scheme != "file") return value
            val mime = when (uri.scheme) {
                "content" -> context.contentResolver.getType(uri)
                else -> when (uri.path?.substringAfterLast('.', "")?.lowercase()) {
                    "jpg", "jpeg" -> "image/jpeg"
                    "png" -> "image/png"
                    "webp" -> "image/webp"
                    else -> null
                }
            }?.lowercase()
            require(mime in setOf("image/jpeg", "image/png", "image/webp")) {
                "Select a JPEG, PNG or WebP image."
            }
            val extension = when (mime) {
                "image/jpeg" -> "jpg"
                "image/png" -> "png"
                else -> "webp"
            }
            val input = if (uri.scheme == "content") {
                context.contentResolver.openInputStream(uri)
            } else {
                java.io.File(uri.path.orEmpty()).inputStream().takeIf { uri.path.orEmpty().isNotBlank() }
            } ?: return value
            input.use { stream ->
                val ref = storage.reference.child("$path/${System.currentTimeMillis()}.$extension")
                val metadata = StorageMetadata.Builder().setContentType(mime).build()
                ref.putStream(stream, metadata).await()
                return ref.downloadUrl.await().toString()
            }
        }
        val banner = uploadIfLocal(settings.bannerImageUrl, "branding/banners")
        val banners = settings.bannerImageUrls.map { uploadIfLocal(it, "branding/banners") }.filter { it.isNotBlank() }.distinct().take(8)
        suspend fun mascot(value: String, slot: String): String = uploadIfLocal(value, "branding/mascots/$slot")
        return settings.copy(
            bannerImageUrl = banner,
            bannerImageUrls = (banners + banner).filter { it.isNotBlank() }.distinct().take(8),
            logoImageUrl = uploadIfLocal(settings.logoImageUrl, "branding/logos"),
            mascotHomeImageUrl = mascot(settings.mascotHomeImageUrl, "home"),
            mascotOffersImageUrl = mascot(settings.mascotOffersImageUrl, "offers"),
            mascotMenuImageUrl = mascot(settings.mascotMenuImageUrl, "menu"),
            mascotCheckoutImageUrl = mascot(settings.mascotCheckoutImageUrl, "checkout"),
            mascotSuccessImageUrl = mascot(settings.mascotSuccessImageUrl, "success"),
            mascotProfileImageUrl = mascot(settings.mascotProfileImageUrl, "profile"),
            mascotAdminImageUrl = mascot(settings.mascotAdminImageUrl, "admin")
        )
    }

    private fun DocumentSnapshot.toAppSettings() = AppSettings(
        brandName = getString("brandName") ?: "JANUSHAN ICE CREAM",
        tagline = getString("tagline") ?: "A Scoop of Happiness",
        heroTitle = getString("heroTitle") ?: "A Scoop of Happiness.",
        heroSubtitle = getString("heroSubtitle") ?: "Premium ice cream • Since 2004 • Made in Sri Lanka",
        heroTitleTa = getString("heroTitleTa") ?: "",
        heroTitleSi = getString("heroTitleSi") ?: "",
        heroSubtitleTa = getString("heroSubtitleTa") ?: "",
        heroSubtitleSi = getString("heroSubtitleSi") ?: "",
        bannerImageUrl = getString("bannerImageUrl") ?: "",
        bannerImageUrls = (get("bannerImageUrls") as? List<*>)?.mapNotNull { it as? String }?.filter { it.isNotBlank() }?.distinct()?.take(8) ?: emptyList(),
        logoImageUrl = getString("logoImageUrl") ?: "",
        mascotHomeImageUrl = getString("mascotHomeImageUrl") ?: "",
        mascotOffersImageUrl = getString("mascotOffersImageUrl") ?: "",
        mascotMenuImageUrl = getString("mascotMenuImageUrl") ?: "",
        mascotCheckoutImageUrl = getString("mascotCheckoutImageUrl") ?: "",
        mascotSuccessImageUrl = getString("mascotSuccessImageUrl") ?: "",
        mascotProfileImageUrl = getString("mascotProfileImageUrl") ?: "",
        mascotAdminImageUrl = getString("mascotAdminImageUrl") ?: "",
        deliveryEnabled = getBoolean("deliveryEnabled") ?: true,
        pickupEnabled = getBoolean("pickupEnabled") ?: true,
        deliveryFee = (getLong("deliveryFee") ?: 0L).toInt(),
        deliveryBaseFee = (getLong("deliveryBaseFee") ?: 0L).toInt(),
        deliveryPerKm = (getLong("deliveryPerKm") ?: 0L).toInt(),
        deliveryFreeAbove = (getLong("deliveryFreeAbove") ?: 0L).toInt(),
        deliveryMaxKm = getDouble("deliveryMaxKm") ?: 0.0,
        storeLatitude = getDouble("storeLatitude") ?: 0.0,
        storeLongitude = getDouble("storeLongitude") ?: 0.0,
        minimumOrder = (getLong("minimumOrder") ?: 0L).toInt(),
        storePhone = getString("storePhone") ?: "024 222 6041",
        storeAddress = getString("storeAddress") ?: "No: 256/4, Kali Kovil Road, Nelukkulam, Vavuniya, Sri Lanka",
        defaultLanguage = getString("defaultLanguage") ?: "en",
        cashOnDelivery = getBoolean("cashOnDelivery") ?: true,
        cashOnPickup = getBoolean("cashOnPickup") ?: true,
        bankTransfer = getBoolean("bankTransfer") ?: false,
        cardPayment = getBoolean("cardPayment") ?: false,
        onlinePayment = getBoolean("onlinePayment") ?: false,
        bankName = getString("bankName") ?: "",
        bankAccountName = getString("bankAccountName") ?: "",
        bankAccountNumber = getString("bankAccountNumber") ?: "",
        bankBranch = getString("bankBranch") ?: "",
        bankInstructions = getString("bankInstructions") ?: "",
        announcementEnabled = getBoolean("announcementEnabled") ?: true,
        announcementTitle = getString("announcementTitle") ?: "Sweet news from Janushan",
        announcement = getString("announcement") ?: "",
        announcementTa = getString("announcementTa") ?: "",
        announcementSi = getString("announcementSi") ?: "",
        acceptingOrders = getBoolean("acceptingOrders") ?: true,
        temporaryClosureMessage = getString("temporaryClosureMessage") ?: "Orders are temporarily paused. Please try again soon.",
        scheduledOrdersEnabled = getBoolean("scheduledOrdersEnabled") ?: true,
        scheduleLeadMinutes = (getLong("scheduleLeadMinutes") ?: 45L).toInt(),
        scheduleHorizonDays = (getLong("scheduleHorizonDays") ?: 7L).toInt(),
        maxScheduledOrdersPerSlot = (getLong("maxScheduledOrdersPerSlot") ?: 8L).toInt()
    )

    private fun AppSettings.toMap(): Map<String, Any> = mapOf(
        "brandName" to brandName,
        "tagline" to tagline,
        "heroTitle" to heroTitle,
        "heroSubtitle" to heroSubtitle,
        "heroTitleTa" to heroTitleTa,
        "heroTitleSi" to heroTitleSi,
        "heroSubtitleTa" to heroSubtitleTa,
        "heroSubtitleSi" to heroSubtitleSi,
        "bannerImageUrl" to bannerImageUrl,
        "bannerImageUrls" to bannerImageUrls.filter { it.isNotBlank() }.distinct().take(8),
        "logoImageUrl" to logoImageUrl,
        "mascotHomeImageUrl" to mascotHomeImageUrl,
        "mascotOffersImageUrl" to mascotOffersImageUrl,
        "mascotMenuImageUrl" to mascotMenuImageUrl,
        "mascotCheckoutImageUrl" to mascotCheckoutImageUrl,
        "mascotSuccessImageUrl" to mascotSuccessImageUrl,
        "mascotProfileImageUrl" to mascotProfileImageUrl,
        "mascotAdminImageUrl" to mascotAdminImageUrl,
        "deliveryEnabled" to deliveryEnabled,
        "pickupEnabled" to pickupEnabled,
        "deliveryFee" to deliveryFee,
        "deliveryBaseFee" to deliveryBaseFee,
        "deliveryPerKm" to deliveryPerKm,
        "deliveryFreeAbove" to deliveryFreeAbove,
        "deliveryMaxKm" to deliveryMaxKm,
        "storeLatitude" to storeLatitude,
        "storeLongitude" to storeLongitude,
        "minimumOrder" to minimumOrder,
        "storePhone" to storePhone,
        "storeAddress" to storeAddress,
        "defaultLanguage" to defaultLanguage,
        "cashOnDelivery" to cashOnDelivery,
        "cashOnPickup" to cashOnPickup,
        "bankTransfer" to bankTransfer,
        "cardPayment" to cardPayment,
        "onlinePayment" to onlinePayment,
        "bankName" to bankName,
        "bankAccountName" to bankAccountName,
        "bankAccountNumber" to bankAccountNumber,
        "bankBranch" to bankBranch,
        "bankInstructions" to bankInstructions,
        "announcementEnabled" to announcementEnabled,
        "announcementTitle" to announcementTitle,
        "announcement" to announcement,
        "announcementTa" to announcementTa,
        "announcementSi" to announcementSi,
        "acceptingOrders" to acceptingOrders,
        "temporaryClosureMessage" to temporaryClosureMessage,
        "scheduledOrdersEnabled" to scheduledOrdersEnabled,
        "scheduleLeadMinutes" to scheduleLeadMinutes,
        "scheduleHorizonDays" to scheduleHorizonDays,
        "maxScheduledOrdersPerSlot" to maxScheduledOrdersPerSlot
    )
}



class FirebaseRewardRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : RewardRepository {
    override fun observeSummary(): Flow<RewardSummary> = callbackFlow {
        var registration: com.google.firebase.firestore.ListenerRegistration? = null
        fun attach(uid: String?) {
            registration?.remove()
            registration = null
            if (uid.isNullOrBlank()) {
                trySend(RewardSummary())
                return
            }
            val ref = db.collection("users").document(uid).collection("reward_summary").document("summary")
            registration = ref.addSnapshotListener { snap, error ->
                if (error != null) {
                    trySend(RewardSummary())
                    return@addSnapshotListener
                }
                val data = snap?.data.orEmpty()
                trySend(
                    RewardSummary(
                        balance = (data["balance"] as? Number)?.toInt() ?: 0,
                        lifetimeEarned = (data["lifetimeEarned"] as? Number)?.toInt() ?: 0,
                        lifetimeRedeemed = (data["lifetimeRedeemed"] as? Number)?.toInt() ?: 0
                    )
                )
            }
        }
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth -> attach(firebaseAuth.currentUser?.uid) }
        auth.addAuthStateListener(listener)
        attach(auth.currentUser?.uid)
        awaitClose {
            registration?.remove()
            auth.removeAuthStateListener(listener)
        }
    }
}

class FirebasePromotionRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : PromotionRepository {
    override fun observePromotions(): Flow<List<Promotion>> = callbackFlow {
        val registration = db.collection("promotions").addSnapshotListener { snap, err ->
            if (err != null) {
                close(err)
                return@addSnapshotListener
            }
            val list = snap?.documents?.map { d ->
                Promotion(
                    id = d.id,
                    title = d.getString("title") ?: "",
                    description = d.getString("description") ?: "",
                    percentage = (d.getLong("percentage") ?: 0L).toInt(),
                    active = d.getBoolean("active") ?: true,
                    minimumSpend = (d.getLong("minimumSpend") ?: 0L).toInt(),
                    startsAt = (d.getLong("startsAt") ?: 0L),
                    endsAt = (d.getLong("endsAt") ?: Long.MAX_VALUE),
                    productIds = (d.get("productIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                    categories = (d.get("categories") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                )
            }?.sortedBy { it.title } ?: emptyList()
            trySend(list)
        }
        awaitClose { registration.remove() }
    }

    override suspend fun updatePromotion(promotion: Promotion): Result<Unit> = runCatching {
        db.collection("promotions").document(promotion.id).set(promotion.toMap()).await()
    }

    override suspend fun addPromotion(promotion: Promotion): Result<Unit> = runCatching {
        val id = promotion.id.ifBlank { java.util.UUID.randomUUID().toString() }
        db.collection("promotions").document(id).set(promotion.copy(id = id).toMap()).await()
    }

    private fun Promotion.toMap() = mapOf(
        "title" to title,
        "description" to description,
        "percentage" to percentage,
        "active" to active,
        "minimumSpend" to minimumSpend,
        "startsAt" to startsAt,
        "endsAt" to endsAt,
        "productIds" to productIds,
        "categories" to categories
    )
}

class FirebaseBusinessAnalyticsRepository(
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance()
) : BusinessAnalyticsRepository {
    override suspend fun fetch(days: Int): Result<com.janushan.icecream.domain.analytics.BusinessSnapshot> = runCatching {
        val response = functions.getHttpsCallable("adminGetBusinessAnalytics")
            .call(mapOf("days" to days.coerceIn(1, 90)))
            .await().data as Map<*, *>
        com.janushan.icecream.domain.analytics.BusinessSnapshot(
            todayOrders = (response["todayOrders"] as? Number)?.toInt() ?: 0,
            todaySales = (response["todaySales"] as? Number)?.toInt() ?: 0,
            openOrders = (response["openOrders"] as? Number)?.toInt() ?: 0,
            pendingPayments = (response["pendingPayments"] as? Number)?.toInt() ?: 0,
            rangeSales = (response["rangeSales"] as? Number)?.toInt() ?: 0,
            averageOrderValue = (response["averageOrderValue"] as? Number)?.toInt() ?: 0,
            lowStockProducts = 0,
            outOfStockProducts = 0,
            scheduledOrders = (response["scheduledOrders"] as? Number)?.toInt() ?: 0,
            topProductName = response["topProductName"] as? String ?: "No sales yet",
            topProductUnits = (response["topProductUnits"] as? Number)?.toInt() ?: 0
        )
    }
}
