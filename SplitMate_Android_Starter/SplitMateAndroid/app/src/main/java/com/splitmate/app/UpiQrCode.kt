package com.splitmate.app

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

internal object UpiQrCode {
    fun paymentUri(
        upiId: String,
        payeeName: String,
        amountPaise: Long? = null,
        note: String = "Pangu group settlement"
    ): String {
        require(upiId.matches(Regex("^[A-Za-z0-9._-]{2,256}@[A-Za-z0-9.-]{2,64}$"))) {
            "A valid UPI ID is required to create a payment QR."
        }
        require(amountPaise == null || amountPaise > 0L) {
            "A positive payment amount is required."
        }
        fun encode(value: String) = URLEncoder.encode(value, StandardCharsets.UTF_8.toString())
        val parameters = mutableListOf(
            "pa=${encode(upiId)}",
            "pn=${encode(payeeName.trim().take(80))}"
        )
        if (amountPaise != null) {
            val amount = String.format(Locale.US, "%.2f", amountPaise / 100.0)
            parameters += "am=${encode(amount)}"
            parameters += "tn=${encode(note.trim().take(50))}"
        }
        parameters += "cu=INR"
        return "upi://pay?${parameters.joinToString("&")}"
    }

    fun bitmap(payload: String, size: Int = 720): Bitmap {
        val matrix = MultiFormatWriter().encode(
            payload,
            BarcodeFormat.QR_CODE,
            size,
            size,
            mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
            )
        )
        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { bitmap ->
            for (x in 0 until size) for (y in 0 until size) {
                bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
    }
}

@Composable
internal fun PersonalUpiQr(upiId: String, payeeName: String) {
    val payload = remember(upiId, payeeName) { UpiQrCode.paymentUri(upiId, payeeName) }
    val qrBitmap = remember(payload) { UpiQrCode.bitmap(payload).asImageBitmap() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Personal UPI QR", style = MaterialTheme.typography.titleMedium)
        Image(
            bitmap = qrBitmap,
            contentDescription = "UPI payment QR for $upiId",
            modifier = Modifier.size(196.dp)
        )
        Text("Scan to pay using a UPI app. Verify the recipient before paying. Pangu does not verify bank transfers.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
