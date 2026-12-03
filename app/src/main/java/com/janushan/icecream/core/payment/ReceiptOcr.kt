package com.janushan.icecream.core.payment

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object ReceiptOcr {
    suspend fun read(context: Context, uri: Uri): String = suspendCancellableCoroutine { cont ->
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        runCatching {
            val image = InputImage.fromFilePath(context, uri)
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result.text)
                    recognizer.close()
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume("")
                    recognizer.close()
                }
        }.onFailure {
            if (cont.isActive) cont.resume("")
            recognizer.close()
        }
        cont.invokeOnCancellation { recognizer.close() }
    }
}
