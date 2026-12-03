package com.janushan.icecream

import android.app.Application
import com.google.firebase.FirebaseApp
import com.janushan.icecream.core.notification.JanushanNotificationChannels
import com.janushan.icecream.data.AppContainer

class JanushanApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        JanushanNotificationChannels.create(this)
        if (BuildConfig.USE_FIREBASE) {
            FirebaseApp.initializeApp(this)
            AppCheckInstaller.install()
        }
        AppContainer.initialize(this)
    }
}
