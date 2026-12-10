package com.janushan.icecream.data

import android.content.Context
import com.janushan.icecream.BuildConfig
import com.janushan.icecream.domain.repository.*

object AppContainer {
    lateinit var products: ProductRepository; private set
    lateinit var cart: CartRepository; private set
    lateinit var orders: OrderRepository; private set
    lateinit var rewards: RewardRepository; private set
    lateinit var promotions: PromotionRepository; private set
    lateinit var settings: SettingsRepository; private set
    lateinit var analytics: BusinessAnalyticsRepository; private set

    fun initialize(context: Context) {
        val appContext = context.applicationContext
        cart = DataStoreCartRepository(appContext)

        val firebaseEnabled = BuildConfig.USE_FIREBASE
        val demoPromotions = if (firebaseEnabled) null else DemoPromotionRepository(appContext)
        val baseOrders: OrderRepository =
            if (firebaseEnabled) FirebaseOrderRepository() else DemoOrderRepository(checkNotNull(demoPromotions))

        products = when {
            BuildConfig.USE_ERP_API_PREVIEW ->
                ErpApiProductRepository(DemoProductRepository(appContext))
            firebaseEnabled -> FirebaseProductRepository(appContext)
            else -> DemoProductRepository(appContext)
        }

        orders = if (BuildConfig.USE_ERP_API_PREVIEW) {
            PreviewReadOnlyOrderRepository(baseOrders)
        } else {
            baseOrders
        }

        if (firebaseEnabled) {
            // Reward, promotion and settings services remain in their existing
            // app-specific Firebase project; the ERP catalogue is fetched directly.
            rewards = FirebaseRewardRepository()
            promotions = FirebasePromotionRepository()
            settings = FirebaseSettingsRepository(appContext)
            analytics = FirebaseBusinessAnalyticsRepository()
        } else {
            rewards = DemoRewardRepository()
            promotions = checkNotNull(demoPromotions)
            settings = DemoSettingsRepository(appContext)
            analytics = DemoBusinessAnalyticsRepository()
        }
    }
}
