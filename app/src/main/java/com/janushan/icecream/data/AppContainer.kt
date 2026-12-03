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
        cart=DataStoreCartRepository(context.applicationContext)
        if(BuildConfig.USE_FIREBASE) {
            products=FirebaseProductRepository(context)
            orders=FirebaseOrderRepository(context)
            // Reward/promotion cloud readers can replace these after Firebase setup.
            rewards=FirebaseRewardRepository()
            promotions=FirebasePromotionRepository()
            settings=FirebaseSettingsRepository(context)
            analytics=FirebaseBusinessAnalyticsRepository()
        } else {
            products=DemoProductRepository(context)
            orders=DemoOrderRepository()
            rewards=DemoRewardRepository()
            promotions=DemoPromotionRepository(context)
            settings=DemoSettingsRepository(context)
            analytics=DemoBusinessAnalyticsRepository()
        }
    }
}
