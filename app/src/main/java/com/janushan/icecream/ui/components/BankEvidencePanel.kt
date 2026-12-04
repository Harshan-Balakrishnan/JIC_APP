package com.janushan.icecream.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.storage.FirebaseStorage
import com.janushan.icecream.BuildConfig
import com.janushan.icecream.domain.model.CustomerOrder
import com.janushan.icecream.domain.model.PaymentStatus
import com.janushan.icecream.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.math.RoundingMode

@Composable
fun BankEvidencePanel(order: CustomerOrder, onReview: (PaymentStatus, String, Long?, String) -> Unit) {
    var reference by remember(order.id, order.paymentStatus) { mutableStateOf("") }
    var received by remember(order.id, order.paymentStatus) { mutableStateOf("") }
    var reason by remember(order.id, order.paymentStatus) { mutableStateOf("") }
    var confirmed by remember(order.id, order.paymentStatus) { mutableStateOf(false) }
    var preview by remember(order.id) { mutableStateOf(false) }
    val receivedMinor = remember(received) {
        runCatching { BigDecimal(received.trim()).setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).longValueExact() }.getOrNull()
    }
    val evidence = order.receiptPath.isNotBlank() || (!BuildConfig.USE_FIREBASE && order.receiptUrl.isNotBlank())
    val status = order.paymentStatus
    val ready = status == PaymentStatus.PENDING_REVIEW && evidence
    val expected = order.total.toLong() * 100
    Column(
        Modifier.fillMaxWidth().animateContentSize().clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF182E62), Color(0xFF101B3F)))).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text("JANU TRUST • BANK TRANSFER", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Black)
        Text(status.name.replace('_',' '), color = if(status == PaymentStatus.VERIFIED) Color(0xFF8CF0B5) else White, fontWeight = FontWeight.Black, fontSize = 17.sp)
        Text("Expected credit: Rs. ${order.total}", color = White, fontWeight = FontWeight.Bold)
        if (order.receiptPath.isNotBlank() && BuildConfig.USE_FIREBASE) {
            OutlinedButton(onClick = { preview = true }, modifier = Modifier.fillMaxWidth()) { Text("View private receipt", color = White) }
        } else if (order.receiptUrl.isNotBlank() && BuildConfig.USE_FIREBASE) {
            Text("Legacy receipt: ask the customer to submit fresh evidence or reconcile through the approved bank record process.", color = Gold, fontSize = 12.sp)
        }
        if (status == PaymentStatus.VERIFIED) {
            Text("Bank-side credit recorded. Screenshot alone was not used as proof.", color = Color(0xFFD2E5FF), fontSize = 12.sp)
        } else if (ready) {
            Text("1 • Open the bank statement.  2 • Match the credited amount.  3 • Record the actual transaction reference.", color = Color(0xFFD2E5FF), fontSize = 12.sp)
            OutlinedTextField(value = reference, onValueChange = { reference = it.take(120) }, label = { Text("Bank transaction reference") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = received, onValueChange = { received = it.take(16) }, label = { Text("Credited amount (LKR)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(checked = confirmed, onCheckedChange = { confirmed = it })
                Text("I checked the bank-side credit, not just the screenshot.", color = White, fontSize = 12.sp, modifier = Modifier.weight(1f))
            }
            Button(onClick = { onReview(PaymentStatus.VERIFIED, reference, receivedMinor, "") }, enabled = confirmed && reference.trim().length >= 6 && receivedMinor == expected && expected > 0, modifier = Modifier.fillMaxWidth()) { Text("Confirm reconciled payment") }
            HorizontalDivider(color = Color.White.copy(alpha = .18f))
            OutlinedTextField(value = reason, onValueChange = { reason = it.take(300) }, label = { Text("Brief customer-safe reason") }, modifier = Modifier.fillMaxWidth(), minLines = 1, maxLines = 3)
            OutlinedButton(onClick = { onReview(PaymentStatus.REJECTED, "", null, reason.trim()) }, enabled = reason.trim().length >= 3, modifier = Modifier.fillMaxWidth()) { Text("Reject for review", color = Gold) }
        } else {
            Text("Payment remains unconfirmed. Do not dispatch until the bank-side review is complete.", color = Color(0xFFD2E5FF), fontSize = 12.sp)
            if (order.paymentReviewReason.isNotBlank()) Text("Review: ${order.paymentReviewReason}", color = Gold, fontSize = 12.sp)
        }
        if (!BuildConfig.USE_FIREBASE) Text("DEMO • not a verified transaction", color = Gold, fontSize = 10.sp)
    }
    if(preview) PrivateReceiptPreview(order.receiptPath) { preview = false }
}

@Composable
private fun PrivateReceiptPreview(path: String, onDismiss: () -> Unit) {
    var bitmap by remember(path) { mutableStateOf<ImageBitmap?>(null) }
    var failure by remember(path) { mutableStateOf(false) }
    LaunchedEffect(path) {
        try {
            val bytes = FirebaseStorage.getInstance().reference.child(path).getBytes(10L * 1024L * 1024L).await()
            bitmap = withContext(Dispatchers.IO) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                require(bounds.outWidth in 1..20000 && bounds.outHeight in 1..20000)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)).asImageBitmap()
            }
        } catch (_: Exception) { failure = true }
    }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Private receipt") }, text = {
        Column {
            Text("Receipt is supporting evidence only; confirm the credited bank transaction.")
            val image = bitmap
            if(image != null) Image(image, contentDescription = "Submitted bank transfer receipt", modifier = Modifier.fillMaxWidth().heightIn(max = 350.dp), contentScale = ContentScale.Fit)
            else if(failure) Text("Receipt cannot be opened. Use the bank record or request resubmission.")
            else CircularProgressIndicator()
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } })
}

@Composable
fun JanuPaymentSteps(receiptSelected: Boolean, submitting: Boolean) {
    Column(Modifier.fillMaxWidth().animateContentSize().clip(RoundedCornerShape(16.dp)).background(
        Brush.linearGradient(listOf(Color(0xFF1E3678), Color(0xFF111D42)))
    ).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("JANU TRUST  •  YOUR PAYMENT JOURNEY", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Black)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text("01", color = Color(0xFF8CF0B5), fontWeight = FontWeight.Black)
                Text("Order recorded", color = White, fontSize = 11.sp)
            }
            Column(Modifier.weight(1f)) {
                Text("02", color = if(receiptSelected) Gold else Color(0xFFBFCBE3), fontWeight = FontWeight.Black)
                Text(if(receiptSelected) "Receipt selected" else "Attach receipt", color = White, fontSize = 11.sp)
            }
            Column(Modifier.weight(1f)) {
                Text("03", color = Color(0xFFBFCBE3), fontWeight = FontWeight.Black)
                Text("Bank review", color = White, fontSize = 11.sp)
            }
        }
        if(submitting) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        Text("Payment confirmation follows the actual bank credit, not an uploaded image.", color = Color(0xFFD2E5FF), fontSize = 11.sp)
    }
}
