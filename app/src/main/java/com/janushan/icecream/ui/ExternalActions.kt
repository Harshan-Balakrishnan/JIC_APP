package com.janushan.icecream.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** Small defensive wrapper around intents launched from a customer-facing screen.
 * External apps are optional on Android devices, so an ACTION_VIEW/ACTION_DIAL call
 * must never be allowed to crash JIC when no handler is installed.
 */
fun Context.safeLaunchIntent(intent: Intent, fallback: Intent? = null, message: String = "This action is not available on this phone."): Boolean {
    return try {
        val canHandle = intent.resolveActivity(packageManager) != null
        if (canHandle) {
            startActivity(intent)
            true
        } else if (fallback != null && fallback.resolveActivity(packageManager) != null) {
            startActivity(fallback)
            true
        } else {
            Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
            false
        }
    } catch (_: Exception) {
        if (fallback != null && fallback.resolveActivity(packageManager) != null) {
            return try {
                startActivity(fallback)
                true
            } catch (_: Exception) {
                Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
                false
            }
        }
        Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
        false
    }
}

fun Context.safeDial(phone: String): Boolean {
    val normalized = phone.filter { it.isDigit() || it == '+' }
    if (normalized.isBlank()) {
        Toast.makeText(applicationContext, "The shop phone number is not configured.", Toast.LENGTH_SHORT).show()
        return false
    }
    return safeLaunchIntent(
        Intent(Intent.ACTION_DIAL, Uri.parse("tel:$normalized")),
        message = "No phone dialer is available on this phone."
    )
}

fun Context.safeMaps(address: String, latitude: Double = 0.0, longitude: Double = 0.0): Boolean {
    val encodedAddress = Uri.encode(address)
    val geo = if (latitude != 0.0 || longitude != 0.0) {
        Intent(Intent.ACTION_VIEW, Uri.parse("geo:$latitude,$longitude?q=$encodedAddress"))
    } else {
        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=$encodedAddress"))
    }
    val browserFallback = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=$encodedAddress"))
    return safeLaunchIntent(geo, browserFallback, "Maps is not available on this phone.")
}

fun Context.safeWhatsApp(phone: String): Boolean {
    val digits = phone.filter { it.isDigit() }
    if (digits.isBlank()) {
        Toast.makeText(applicationContext, "The shop contact number is not configured.", Toast.LENGTH_SHORT).show()
        return false
    }
    val normalized = when {
        digits.startsWith("94") -> digits
        digits.startsWith("0") -> "94${digits.drop(1)}"
        else -> "94$digits"
    }
    val whatsAppIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$normalized"))
    return safeLaunchIntent(
        whatsAppIntent,
        message = "No browser is available to open WhatsApp."
    )
}

fun Context.safeShareText(text: String, chooserTitle: String = "Share JIC"): Boolean {
    val share = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    return try {
        if (packageManager.queryIntentActivities(share, 0).isEmpty()) {
            Toast.makeText(applicationContext, "No sharing app is available on this phone.", Toast.LENGTH_SHORT).show()
            false
        } else {
            startActivity(Intent.createChooser(share, chooserTitle))
            true
        }
    } catch (_: Exception) {
        Toast.makeText(applicationContext, "Unable to open sharing options.", Toast.LENGTH_SHORT).show()
        false
    }
}
