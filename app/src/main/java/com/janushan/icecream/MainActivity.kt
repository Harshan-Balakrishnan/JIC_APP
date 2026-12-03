package com.janushan.icecream

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.janushan.icecream.ui.JanushanApp
import com.janushan.icecream.ui.theme.JanushanTheme

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_NOTIFICATION_ROUTE = "notification_route"
    }

    private val notificationRoute = mutableStateOf<String?>(null)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        notificationRoute.value = intent?.getStringExtra(EXTRA_NOTIFICATION_ROUTE)
        setContent {
            JanushanTheme {
                JanushanApp(startRoute = notificationRoute.value)
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        notificationRoute.value = intent.getStringExtra(EXTRA_NOTIFICATION_ROUTE)
    }
}
