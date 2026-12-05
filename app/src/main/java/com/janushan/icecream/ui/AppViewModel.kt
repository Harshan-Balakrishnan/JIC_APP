package com.janushan.icecream.ui

import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import androidx.lifecycle.AndroidViewModel
import com.janushan.icecream.BuildConfig
import com.janushan.icecream.core.location.LocationHelper
import com.janushan.icecream.core.network.NetworkMonitor
import android.app.Application
import android.content.Context
import android.provider.Settings
import androidx.lifecycle.viewModelScope
import com.janushan.icecream.data.AppContainer
import com.janushan.icecream.data.ErpFestivalApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import com.janushan.icecream.domain.model.*
import com.janushan.icecream.domain.pricing.CartPricing
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

 data class AppUiState(
    val products:List<Product> = emptyList(),
    val cart:List<CartItem> = emptyList(),
    val orders:List<CustomerOrder> = emptyList(),
    val rewards:RewardSummary = RewardSummary(),
    val promotions:List<Promotion> = emptyList(),
    val businessSnapshot: com.janushan.icecream.domain.analytics.BusinessSnapshot? = null,
    val businessAnalyticsLoading: Boolean = false,
    val favouriteIds:Set<String> = emptySet(),
    val query:String = "",
    val isAdmin:Boolean = false,
    val customerUid: String? = null,
    val customerEmail: String = "",
    val customerDisplayName: String = "Guest",
    val customerIsAnonymous: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val festivalPublication: FestivalPublication? = null,
    val language: String = "en",
    val deliveryQuote: DeliveryQuote = DeliveryQuote(),
    val isOnline: Boolean = true
)

class AppViewModel(application: Application): AndroidViewModel(application){
    private val appContext = application.applicationContext
    private val prefs = appContext.getSharedPreferences("jic_user_preferences", Context.MODE_PRIVATE)
    private val networkMonitor = NetworkMonitor(appContext)
    private var adminOrdersJob: Job? = null
    private var customerOrdersJob: Job? = null
    private var languageManuallySelected = prefs.contains("language")
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()
    private val _state = MutableStateFlow(
        AppUiState(
            favouriteIds = prefs.getStringSet("favourite_ids", emptySet())?.toSet() ?: emptySet(),
            language = prefs.getString("language", "en") ?: "en"
        )
    )
    val state = _state.asStateFlow()
    private val authStateListener: FirebaseAuth.AuthStateListener? = if (BuildConfig.USE_FIREBASE) {
        FirebaseAuth.AuthStateListener {
            syncCustomerAccountState()
            if (!_state.value.isAdmin) startCustomerOrders()
        }
    } else null

    init {
        authStateListener?.let { FirebaseAuth.getInstance().addAuthStateListener(it) }
        if (BuildConfig.USE_ERP_API_PREVIEW && !BuildConfig.USE_FIREBASE) {
            viewModelScope.launch {
                val client = ErpFestivalApiClient()
                while (isActive) {
                    val now = System.currentTimeMillis()
                    if ((_state.value.festivalPublication?.expiresAtMillis ?: 0L) <= now) {
                        _state.update { it.copy(festivalPublication = null) }
                    }
                    val publication = try { client.fetch() }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { null }
                    _state.update { it.copy(festivalPublication = publication) }
                    val remaining = (publication?.expiresAtMillis ?: 0L) - System.currentTimeMillis()
                    delay(if (remaining > 0L) minOf(60_000L, remaining) else 60_000L)
                }
            }
        }
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online -> _state.update { it.copy(isOnline = online) } }
        }
        viewModelScope.launch {
            AppContainer.products.observeProducts()
                .catch {
                    if (BuildConfig.USE_ERP_PREVIEW || BuildConfig.USE_ERP_API_PREVIEW) _state.update { it.copy(products = emptyList()) }
                    _events.tryEmit("Unable to refresh products right now.")
                }
                .collect { p -> _state.update { it.copy(products = p.filterNot(Product::archived)) } }
        }
        viewModelScope.launch {
            AppContainer.cart.observeCart()
                .catch { _events.tryEmit("Your saved cart could not be refreshed.") }
                .collect { c -> _state.update { it.copy(cart = c) } }
        }
        viewModelScope.launch {
            if (BuildConfig.USE_FIREBASE) ensureCustomerSession() else syncCustomerAccountState()
            startCustomerOrders()
        }
        viewModelScope.launch {
            AppContainer.rewards.observeSummary()
                .catch { _events.tryEmit("Rewards are temporarily unavailable.") }
                .collect { r -> _state.update { it.copy(rewards = r) } }
        }
        viewModelScope.launch {
            AppContainer.promotions.observePromotions()
                .catch { _events.tryEmit("Offers are temporarily unavailable.") }
                .collect { p -> _state.update { it.copy(promotions = p) } }
        }
        viewModelScope.launch {
            AppContainer.settings.observeSettings()
                .catch { _events.tryEmit("Business settings could not be refreshed.") }
                .collect { settings ->
                    _state.update { old -> old.copy(settings = settings, language = if (languageManuallySelected) old.language else settings.defaultLanguage) }
                }
        }
    }

    private suspend fun ensureCustomerSession() {
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser == null) {
            runCatching { auth.signInAnonymously().await() }
                .onFailure { _events.tryEmit("Guest mode is active. You can still browse and order.") }
        }
        syncCustomerAccountState()
        registerDeviceForCurrentUser(adminDevice = false)
    }

    private fun syncCustomerAccountState() {
        if (!BuildConfig.USE_FIREBASE) {
            _state.update { it.copy(customerUid = "demo-user", customerEmail = prefs.getString("customer_email", "") ?: "", customerDisplayName = prefs.getString("customer_name", "Guest") ?: "Guest", customerIsAnonymous = true) }
            return
        }
        val user = FirebaseAuth.getInstance().currentUser
        val displayName = user?.displayName?.takeIf { it.isNotBlank() } ?: prefs.getString("customer_name", "Guest").orEmpty().ifBlank { "Guest" }
        _state.update { it.copy(
            customerUid = user?.uid,
            customerEmail = user?.email.orEmpty(),
            customerDisplayName = displayName,
            customerIsAnonymous = user?.isAnonymous != false
        ) }
    }

    private suspend fun registerDeviceForCurrentUser(adminDevice: Boolean) {
        if (!BuildConfig.USE_FIREBASE) return
        val user = FirebaseAuth.getInstance().currentUser ?: return
        runCatching {
            val token = FirebaseMessaging.getInstance().token.await()
            val deviceId = Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
                ?: user.uid
            val callable = FirebaseFunctions.getInstance().getHttpsCallable(
                if (adminDevice) "registerAdminDevice" else "registerDevice"
            )
            callable.call(mapOf("token" to token, "deviceId" to deviceId, "language" to _state.value.language)).await()
        }
    }

    private fun syncCustomerProfileToFirestore(name: String, email: String) {
        if (!BuildConfig.USE_FIREBASE) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        viewModelScope.launch {
            runCatching {
                FirebaseFirestore.getInstance().collection("users").document(uid).set(
                    mapOf("displayName" to name.trim(), "email" to email.trim(), "updatedAt" to FieldValue.serverTimestamp()),
                    SetOptions.merge()
                ).await()
            }
        }
    }

    fun signInCustomer(email: String, password: String, onResult: (Result<Unit>) -> Unit = {}) = viewModelScope.launch {
        if (!BuildConfig.USE_FIREBASE) {
            _events.tryEmit("Demo mode is active. Firebase is required for customer accounts.")
            onResult(Result.failure(IllegalStateException("Customer accounts are unavailable in demo mode.")))
            return@launch
        }
        runCatching {
            val cleanEmail = email.trim()
            require(cleanEmail.isNotBlank()) { "Enter your email address." }
            require(password.isNotBlank()) { "Enter your password." }
            FirebaseAuth.getInstance().signInWithEmailAndPassword(cleanEmail, password).await()
            syncCustomerAccountState()
            registerDeviceForCurrentUser(false)
            startCustomerOrders()
        }.fold(
            onSuccess = { onResult(Result.success(Unit)) },
            onFailure = { onResult(Result.failure(authMessage(it))) }
        )
    }

    fun createCustomerAccount(name: String, email: String, password: String, onResult: (Result<Unit>) -> Unit = {}) = viewModelScope.launch {
        if (!BuildConfig.USE_FIREBASE) {
            onResult(Result.failure(IllegalStateException("Customer accounts are unavailable in demo mode.")))
            return@launch
        }
        runCatching {
            val cleanName = name.trim()
            val cleanEmail = email.trim()
            require(cleanName.length in 2..60) { "Enter your name (2–60 characters)." }
            require(cleanEmail.contains("@")) { "Enter a valid email address." }
            require(password.length >= 8) { "Use a password with at least 8 characters." }
            val auth = FirebaseAuth.getInstance()
            val current = auth.currentUser
            val user = if (current?.isAnonymous == true) {
                val credential = EmailAuthProvider.getCredential(cleanEmail, password)
                current.linkWithCredential(credential).await().user
                    ?: error("Account creation could not be completed.")
            } else {
                auth.createUserWithEmailAndPassword(cleanEmail, password).await().user
                    ?: error("Account creation could not be completed.")
            }
            user.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(cleanName).build()).await()
            prefs.edit().putString("customer_name", cleanName).putString("customer_email", cleanEmail).apply()
            syncCustomerAccountState()
            syncCustomerProfileToFirestore(cleanName, cleanEmail)
            registerDeviceForCurrentUser(false)
            startCustomerOrders()
        }.fold(
            onSuccess = { onResult(Result.success(Unit)) },
            onFailure = { onResult(Result.failure(authMessage(it))) }
        )
    }

    fun sendCustomerPasswordReset(email: String, onResult: (Result<Unit>) -> Unit = {}) = viewModelScope.launch {
        if (!BuildConfig.USE_FIREBASE) {
            onResult(Result.failure(IllegalStateException("Customer accounts are unavailable in demo mode.")))
            return@launch
        }
        runCatching {
            val cleanEmail = email.trim()
            require(cleanEmail.isNotBlank()) { "Enter your email address first." }
            require(cleanEmail.contains("@")) { "Please enter a valid email address." }
            FirebaseAuth.getInstance().sendPasswordResetEmail(cleanEmail).await()
        }.fold({ onResult(Result.success(Unit)) }, { onResult(Result.failure(authMessage(it))) })
    }

    fun updateCustomerName(name: String, onResult: (Result<Unit>) -> Unit = {}) = viewModelScope.launch {
        runCatching {
            val cleanName = name.trim()
            require(cleanName.length in 2..60) { "Enter your name (2–60 characters)." }
            prefs.edit().putString("customer_name", cleanName).apply()
            if (BuildConfig.USE_FIREBASE) {
                val user = FirebaseAuth.getInstance().currentUser ?: error("Please sign in first.")
                user.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(cleanName).build()).await()
                syncCustomerProfileToFirestore(cleanName, user.email.orEmpty())
            }
            syncCustomerAccountState()
        }.fold({ onResult(Result.success(Unit)) }, { onResult(Result.failure(authMessage(it))) })
    }

    fun signOutCustomer(onResult: (Result<Unit>) -> Unit = {}) = viewModelScope.launch {
        if (!BuildConfig.USE_FIREBASE) {
            _state.update { it.copy(customerEmail = "", customerDisplayName = "Guest", customerIsAnonymous = true) }
            onResult(Result.success(Unit))
            return@launch
        }
        runCatching {
            val user = FirebaseAuth.getInstance().currentUser
            if (user?.isAnonymous == false) {
                unregisterCustomerDevice(user.uid)
                FirebaseAuth.getInstance().signOut()
                ensureCustomerSession()
                startCustomerOrders()
            }
        }.fold({ onResult(Result.success(Unit)) }, { onResult(Result.failure(authMessage(it))) })
    }

    private suspend fun unregisterCustomerDevice(uid: String) {
        val deviceId = Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID) ?: uid
        runCatching {
            FirebaseFunctions.getInstance().getHttpsCallable("unregisterDevice")
                .call(mapOf("deviceId" to deviceId)).await()
        }
    }

    private fun authMessage(error: Throwable): Throwable {
        val raw = error.message.orEmpty()
        val message = when {
            "email address is already in use" in raw.lowercase() ||
                "email-already-in-use" in raw.lowercase() ||
                "credential-already-in-use" in raw.lowercase() ||
                "already exists" in raw.lowercase() -> "An account already exists for this email. Sign in instead."
            "password is invalid" in raw.lowercase() || "wrong password" in raw.lowercase() -> "The email or password is incorrect."
            "no user record" in raw.lowercase() -> "No account was found for that email."
            "badly formatted" in raw.lowercase() -> "Please enter a valid email address."
            else -> raw.ifBlank { "Authentication failed. Please try again." }
        }
        return IllegalStateException(message, error)
    }

    fun search(q:String){_state.update{it.copy(query=q)}}
    fun toggleFavourite(id:String){
        _state.update { s ->
            val set=s.favouriteIds.toMutableSet()
            if(!set.add(id)) set.remove(id)
            prefs.edit().putStringSet("favourite_ids", set).apply()
            s.copy(favouriteIds=set)
        }
    }
    fun add(product:Product,qty:Int=1)=viewModelScope.launch {
        if (!product.isPurchasable || qty <= 0) {
            _events.tryEmit(if (!product.isPurchasable && product.stockManaged && product.stockQuantity <= 0) "${product.name} is sold out" else "${product.name} is currently unavailable")
            return@launch
        }
        if (product.stockManaged && qty > product.stockQuantity) {
            _events.tryEmit("Only ${product.stockQuantity} left for ${product.name}")
            return@launch
        }
        val settings = _state.value.settings
        if (!settings.acceptingOrders) {
            _events.tryEmit(settings.temporaryClosureMessage)
            return@launch
        }
        try {
            AppContainer.cart.add(product,qty)
            _events.tryEmit("${product.name} added to your cart")
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (invalid: IllegalArgumentException) {
            _events.tryEmit(invalid.message ?: "Unable to add this item.")
        } catch (_: Exception) {
            _events.tryEmit("Unable to save your cart. Please try again.")
        }
    }
    fun change(id:String,delta:Int)=viewModelScope.launch{
        try {
            AppContainer.cart.change(id,delta)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (invalid: IllegalArgumentException) {
            _events.tryEmit(invalid.message ?: "Unable to update your cart.")
        } catch (_: Exception) {
            _events.tryEmit("Unable to update your cart.")
        }
    }
    fun remove(id:String)=viewModelScope.launch{
        runCatching { AppContainer.cart.remove(id) }.onFailure { _events.tryEmit("Unable to remove that item.") }
    }
    fun place(fulfilment: FulfilmentType, paymentMethod: PaymentMethod, deliveryAddress: String = "", deliveryLatitude: Double? = null, deliveryLongitude: Double? = null, timingType: OrderTimingType = OrderTimingType.ASAP, scheduledStartAt: Long? = null, promotionId: String? = null, onResult: (Result<CustomerOrder>) -> Unit) = viewModelScope.launch {
        val s = _state.value
        if (!s.isOnline) {
            onResult(Result.failure(IllegalStateException("Reconnect to place your order. Your cart is still saved.")))
            return@launch
        }
        if (paymentMethod !in availablePaymentMethods(s.settings, fulfilment)) {
            onResult(Result.failure(IllegalStateException("Choose an available payment method for your fulfilment option.")))
            return@launch
        }
        if (!s.settings.acceptingOrders) {
            onResult(Result.failure(IllegalStateException(s.settings.temporaryClosureMessage)))
            return@launch
        }
        if (timingType == OrderTimingType.SCHEDULED && scheduledStartAt == null) {
            onResult(Result.failure(IllegalStateException("Choose a scheduled time.")))
            return@launch
        }
        if (timingType == OrderTimingType.SCHEDULED && scheduledStartAt != null && scheduledStartAt <= System.currentTimeMillis()) {
            onResult(Result.failure(IllegalStateException("That time has passed. Go back and reopen checkout to choose a new time.")))
            return@launch
        }
        if (timingType == OrderTimingType.SCHEDULED && !s.settings.scheduledOrdersEnabled) {
            onResult(Result.failure(IllegalStateException("Scheduled ordering is currently unavailable.")))
            return@launch
        }
        if (s.cart.any { it.product.stockManaged && it.quantity > it.product.stockQuantity }) {
            onResult(Result.failure(IllegalStateException("One or more items are no longer available in the requested quantity.")))
            return@launch
        }
        if (fulfilment == FulfilmentType.DELIVERY && s.cart.any { !it.product.deliveryAvailable }) {
            onResult(Result.failure(IllegalStateException("One or more products are pickup-only."))); return@launch
        }
        val fee = if (fulfilment == FulfilmentType.DELIVERY) s.deliveryQuote.fee else 0
        val r = try {
            AppContainer.orders.place(s.cart, fulfilment, fee, paymentMethod, deliveryAddress, deliveryLatitude, deliveryLongitude, timingType, scheduledStartAt, promotionId)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Result.failure(IllegalStateException("Order status could not be confirmed. Check Orders before trying again."))
        }
        val cartCleared = clearCartAfterOrder(r) { AppContainer.cart.clear() }
        if (!cartCleared) {
            _events.tryEmit("Order placed, but your cart could not be cleared. Check Orders before ordering again.")
        }
        onResult(r)
    }

    fun calculateDeliveryQuote(latitude: Double, longitude: Double) {
        val s = _state.value
        val cfg = s.settings
        if (!cfg.deliveryEnabled) { _state.update { it.copy(deliveryQuote = DeliveryQuote(false, 0, 0.0, "Delivery is currently unavailable.")) }; return }
        if (s.cart.any { !it.product.deliveryAvailable }) { _state.update { it.copy(deliveryQuote = DeliveryQuote(false, 0, 0.0, "One or more products in your cart are pickup-only.")) }; return }
        if (cfg.storeLatitude == 0.0 && cfg.storeLongitude == 0.0) { _state.update { it.copy(deliveryQuote = DeliveryQuote(false, 0, 0.0, "Store delivery location has not been configured by admin.")) }; return }
        val distance = LocationHelper.distanceKm(cfg.storeLatitude, cfg.storeLongitude, latitude, longitude)
        if (cfg.deliveryMaxKm > 0.0 && distance > cfg.deliveryMaxKm) { _state.update { it.copy(deliveryQuote = DeliveryQuote(false, 0, distance, "Your location is outside our delivery radius.")) }; return }
        val fee = if (cfg.deliveryFreeAbove > 0 && CartPricing.subtotal(s.cart) >= cfg.deliveryFreeAbove) 0 else maxOf(cfg.deliveryFee, cfg.deliveryBaseFee + kotlin.math.ceil(distance * cfg.deliveryPerKm).toInt())
        _state.update { it.copy(deliveryQuote = DeliveryQuote(true, fee, distance, if (fee == 0) "Free delivery" else "Delivery ${String.format("%.1f", distance)} km away")) }
    }

    fun clearDeliveryQuote() { _state.update { it.copy(deliveryQuote = DeliveryQuote()) } }
    fun signInAdmin(email: String, password: String, onResult: (Result<Unit>) -> Unit = {}) = viewModelScope.launch {
        if (!BuildConfig.USE_FIREBASE) {
            _state.update { it.copy(isAdmin = true) }
            startAdminOrders()
            onResult(Result.success(Unit))
            return@launch
        }
        runCatching {
            require(email.isNotBlank()) { "Enter the administrator email." }
            require(password.isNotBlank()) { "Enter the administrator password." }
            FirebaseAuth.getInstance().signInWithEmailAndPassword(email.trim(), password).await()
            val user = FirebaseAuth.getInstance().currentUser ?: error("Administrator sign-in failed.")
            val admin = user.getIdToken(false).await()?.claims?.get("admin") == true
            if (!admin) {
                FirebaseAuth.getInstance().signOut()
                error("This account is not configured as an administrator.")
            }
            customerOrdersJob?.cancel()
            _state.update { it.copy(isAdmin = true) }
            registerDeviceForCurrentUser(adminDevice = true)
            startAdminOrders()
        }.fold(
            onSuccess = { onResult(Result.success(Unit)) },
            onFailure = { onResult(Result.failure(it)) }
        )
    }

    fun signOutAdmin() {
        adminOrdersJob?.cancel()
        adminOrdersJob = null
        _state.update { it.copy(isAdmin = false, businessSnapshot = null) }
        if (BuildConfig.USE_FIREBASE) {
            viewModelScope.launch {
                val auth = FirebaseAuth.getInstance()
                val user = auth.currentUser
                if (user != null) {
                    val deviceId = Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID) ?: user.uid
                    runCatching {
                        FirebaseFunctions.getInstance().getHttpsCallable("unregisterAdminDevice")
                            .call(mapOf("deviceId" to deviceId)).await()
                    }
                }
                auth.signOut()
                ensureCustomerSession()
                startCustomerOrders()
            }
        }
    }

    fun requestAdminAccess(onAllowed: () -> Unit, onDenied: (String) -> Unit = {}) = viewModelScope.launch {
        if (!BuildConfig.USE_FIREBASE) { _state.update { it.copy(isAdmin = true) }; startAdminOrders(); onAllowed(); return@launch }
        val user = FirebaseAuth.getInstance().currentUser ?: run { onDenied("Please sign in as an administrator."); return@launch }
        val admin = runCatching { user.getIdToken(false).await()?.claims?.get("admin") == true }.getOrDefault(false)
        if (admin) { _state.update { it.copy(isAdmin = true) }; startAdminOrders(); onAllowed() } else onDenied("Administrator access is not enabled for this account.")
    }

    fun toggleAdmin() { if (!BuildConfig.USE_FIREBASE) { _state.update { it.copy(isAdmin = !it.isAdmin) }; if (_state.value.isAdmin) startAdminOrders() } }

    private fun startCustomerOrders() {
        customerOrdersJob?.cancel()
        if (_state.value.isAdmin) return
        customerOrdersJob = viewModelScope.launch {
            AppContainer.orders.observeOrders()
                .catch { _events.tryEmit("Order history is temporarily unavailable."); emit(emptyList()) }
                .collect { orders ->
                    if (!_state.value.isAdmin) _state.update { it.copy(orders = orders) }
                }
        }
    }

    private fun startAdminOrders() {
        customerOrdersJob?.cancel()
        adminOrdersJob?.cancel()
        adminOrdersJob = viewModelScope.launch {
            AppContainer.orders.observeAllOrders()
                .catch { _events.tryEmit("Admin order feed is temporarily unavailable."); emit(emptyList()) }
                .collect { orders -> _state.update { it.copy(orders = orders) } }
        }
    }
    fun setLanguage(language: String){
        val normalized = language.lowercase().takeIf { it in setOf("en", "ta", "si") } ?: "en"
        languageManuallySelected = true
        prefs.edit().putString("language", normalized).apply()
        _state.update { it.copy(language = normalized) }
    }

    private suspend fun <T> safeRepositoryResult(block: suspend () -> Result<T>): Result<T> =
        runCatching { block() }.getOrElse { Result.failure(it) }

    fun refreshBusinessAnalytics() = viewModelScope.launch {
        _state.update { it.copy(businessAnalyticsLoading = true) }
        val result = runCatching {
            if (BuildConfig.USE_FIREBASE) {
                AppContainer.analytics.fetch(30)
            } else {
                Result.success(com.janushan.icecream.domain.analytics.calculateBusinessSnapshot(_state.value.orders, _state.value.products))
            }
        }.getOrElse { Result.failure(it) }
        _state.update { it.copy(businessSnapshot = result.getOrNull(), businessAnalyticsLoading = false) }
        result.exceptionOrNull()?.let { _events.tryEmit("Business analytics could not be refreshed right now.") }
    }

    fun updateSettings(settings: AppSettings, onResult: (Result<Unit>) -> Unit = {}) = viewModelScope.launch {
        onResult(safeRepositoryResult { AppContainer.settings.updateSettings(settings) })
    }

    fun updateOrderStatus(id: String, status: OrderStatus, onResult: (Result<Unit>) -> Unit = {}) = viewModelScope.launch {
        onResult(safeRepositoryResult { AppContainer.orders.updateOrderStatus(id, status) })
    }

    fun updatePromotion(promotion: Promotion, onResult: (Result<Unit>) -> Unit = {}) = viewModelScope.launch {
        onResult(safeRepositoryResult { AppContainer.promotions.updatePromotion(promotion) })
    }

    fun addPromotion(promotion: Promotion, onResult: (Result<Unit>) -> Unit = {}) = viewModelScope.launch {
        onResult(safeRepositoryResult { AppContainer.promotions.addPromotion(promotion) })
    }

    fun updateProduct(product: Product, onResult: (Result<Unit>) -> Unit = {}) = viewModelScope.launch {
        onResult(safeRepositoryResult { AppContainer.products.updateProduct(product) })
    }

    fun addProduct(product: Product, onResult: (Result<Unit>) -> Unit = {}) = viewModelScope.launch {
        onResult(safeRepositoryResult { AppContainer.products.addProduct(product) })
    }

    fun submitBankReceipt(orderId: String, receiptUri: String, ocrText: String, onResult: (Result<PaymentStatus>) -> Unit = {}) = viewModelScope.launch {
        onResult(safeRepositoryResult { AppContainer.orders.submitBankReceipt(orderId, receiptUri, ocrText) })
    }

    fun reviewPayment(orderId: String, status: PaymentStatus, bankReference: String, receivedAmountMinor: Long?, reason: String, onResult: (Result<Unit>) -> Unit = {}) = viewModelScope.launch {
        onResult(safeRepositoryResult { AppContainer.orders.reviewPayment(orderId, status, bankReference, receivedAmountMinor, reason) })
    }

    override fun onCleared() {
        authStateListener?.let { FirebaseAuth.getInstance().removeAuthStateListener(it) }
        customerOrdersJob?.cancel()
        adminOrdersJob?.cancel()
        super.onCleared()
    }
}
