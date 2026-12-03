package com.janushan.icecream.core.notification

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import android.provider.Settings
import com.janushan.icecream.MainActivity
import com.janushan.icecream.BuildConfig
import com.janushan.icecream.R

object JanushanNotificationChannels {
    const val ORDER_UPDATES="order_updates"
    const val PROMOTIONS="promotions"
    fun create(context:Context){
        if(Build.VERSION.SDK_INT>=26){
            val nm=context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannels(listOf(
                NotificationChannel(ORDER_UPDATES,"Order Updates",NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(PROMOTIONS,"Offers & Promotions",NotificationManager.IMPORTANCE_DEFAULT)
            ))
        }
    }
}

class JanushanFirebaseMessagingService:FirebaseMessagingService(){
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (!BuildConfig.USE_FIREBASE || token.isBlank()) return
        val user = FirebaseAuth.getInstance().currentUser ?: return
        val deviceId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: user.uid
        val functions = FirebaseFunctions.getInstance()
        functions.getHttpsCallable("registerDevice")
            .call(mapOf("token" to token, "deviceId" to deviceId, "language" to "en"))
        user.getIdToken(false).addOnSuccessListener { result ->
            if (result.token != null && result.claims["admin"] == true) {
                functions.getHttpsCallable("registerAdminDevice")
                    .call(mapOf("token" to token, "deviceId" to deviceId))
            }
        }
    }

    override fun onMessageReceived(message:RemoteMessage){
        JanushanNotificationChannels.create(this)
        val title=message.notification?.title ?: message.data["title"] ?: "Janushan Ice Cream"
        val body=message.notification?.body ?: message.data["body"] ?: return
        val id=(message.data["orderId"] ?: message.data["type"] ?: body).hashCode()
        val type=message.data["type"].orEmpty()
        val channelId = if (type == "PROMOTION") JanushanNotificationChannels.PROMOTIONS else JanushanNotificationChannels.ORDER_UPDATES
        val routeTarget = when {
            message.data["orderId"].orEmpty().isNotBlank() -> "order/${message.data["orderId"]}"
            type == "PROMOTION" -> "explore"
            else -> "orders"
        }
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_NOTIFICATION_ROUTE, routeTarget)
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pending = PendingIntent.getActivity(this, id, intent, pendingFlags)
        val notification=NotificationCompat.Builder(this,channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (channelId == JanushanNotificationChannels.ORDER_UPDATES) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        getSystemService(NotificationManager::class.java).notify(id,notification)
    }
}
