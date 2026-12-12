package com.splitmate.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale

sealed interface UpiResult {
    data class Success(val upiTxnId: String) : UpiResult
    data class Pending(val upiTxnId: String) : UpiResult
    data class Failed(val errorCode: String) : UpiResult
    data object Cancelled : UpiResult
}

object PanguIntentHelper {
    /** Accept only a standard UPI pay QR and extract its receiver VPA. */
    fun extractVpaFromQr(rawValue: String?): String? {
        if (rawValue.isNullOrBlank()) return null
        return runCatching {
            val uri = Uri.parse(rawValue.trim())
            if (!uri.scheme.equals("upi", ignoreCase = true) ||
                !uri.host.equals("pay", ignoreCase = true)
            ) return null
            uri.getQueryParameter("pa")?.trim()?.takeIf { isValidUpiId(it) }
        }.getOrNull()
    }

    fun isValidUpiId(value: String): Boolean =
        value.length in 3..100 && Regex("^[A-Za-z0-9.\\-_]{2,}@[A-Za-z0-9]{2,}$").matches(value.trim())

    fun buildUpiPayIntent(
        payeeUpiId: String,
        payeeName: String,
        amountPaise: Long,
        note: String,
        transactionRefId: String
    ): Intent? {
        if (payeeUpiId.isBlank() || amountPaise <= 0L) return null
        return runCatching {
            val amount = String.format(Locale.US, "%.2f", amountPaise / 100.0)
            val uri = Uri.Builder()
                .scheme("upi")
                .authority("pay")
                .appendQueryParameter("pa", payeeUpiId.trim())
                .appendQueryParameter("pn", payeeName.trim().ifBlank { "Pangu member" })
                .appendQueryParameter("tr", transactionRefId.take(64))
                .appendQueryParameter("tn", note.take(50))
                .appendQueryParameter("am", amount)
                .appendQueryParameter("cu", "INR")
                .build()
            Intent.createChooser(Intent(Intent.ACTION_VIEW, uri), "Pay with UPI")
        }.getOrNull()
    }

    fun parseUpiResponse(responseData: String?): UpiResult {
        if (responseData.isNullOrBlank()) return UpiResult.Cancelled
        val values = responseData.substringAfter('?', responseData)
            .split('&')
            .mapNotNull { part ->
                val index = part.indexOf('=')
                if (index <= 0) null else {
                    val key = URLDecoder.decode(part.substring(0, index), StandardCharsets.UTF_8.name())
                    val value = URLDecoder.decode(part.substring(index + 1), StandardCharsets.UTF_8.name())
                    key.lowercase(Locale.ROOT) to value
                }
            }.toMap()
        val status = values["status"].orEmpty().trim().uppercase(Locale.ROOT)
        val txnId = values["txnid"]?.takeIf { it.isNotBlank() }
            ?: values["approvalrefno"]?.takeIf { it.isNotBlank() }
            ?: values["txnref"]?.takeIf { it.isNotBlank() }.orEmpty()
        return when (status) {
            "SUCCESS" -> if (txnId.isNotBlank()) UpiResult.Success(txnId) else UpiResult.Failed("MISSING_TXN_ID")
            "SUBMITTED", "PENDING" -> UpiResult.Pending(txnId)
            "FAILURE", "FAILED" -> UpiResult.Failed(values["responsecode"] ?: values["code"] ?: "PAYMENT_FAILED")
            "CANCELLED", "CANCELED" -> UpiResult.Cancelled
            else -> UpiResult.Failed(values["responsecode"] ?: "UNKNOWN_UPI_RESPONSE")
        }
    }

    fun shareToWhatsApp(context: Context, message: String) {
        val appIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(appIntent)
            return
        } catch (_: ActivityNotFoundException) {
            // Try WhatsApp Business, then the Android share sheet.
        } catch (_: SecurityException) {
            // Continue to the next supported share target.
        }
        val businessIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            setPackage("com.whatsapp.w4b")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(businessIntent)
        } catch (_: ActivityNotFoundException) {
            val chooser = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                },
                "Share with"
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(chooser) }
                .onFailure { Toast.makeText(context, "No app is available to share this message.", Toast.LENGTH_LONG).show() }
        } catch (_: SecurityException) {
            Toast.makeText(context, "WhatsApp could not be opened.", Toast.LENGTH_LONG).show()
        }
    }

    fun nudgeMemberOnWhatsApp(context: Context, phoneWithCountryCode: String, message: String) {
        val raw = phoneWithCountryCode.trim()
        val digits = raw.filter(Char::isDigit)
        // Pangu is INR/UPI-first: accept common Indian local numbers as well as E.164 numbers.
        val whatsappNumber = when {
            digits.length == 10 -> "91$digits"
            digits.length == 11 && digits.startsWith("0") -> "91${digits.drop(1)}"
            digits.length in 11..15 -> digits
            else -> null
        }
        if (whatsappNumber == null) {
            // A profile may contain a local/unverified number. Let the member choose the
            // correct WhatsApp recipient instead of opening a broken wa.me URL.
            shareToWhatsApp(context, message)
            return
        }

        val uri = Uri.parse("https://wa.me/$whatsappNumber").buildUpon()
            .appendQueryParameter("text", message)
            .build()
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure {
                // Keep the reminder usable even when the device cannot resolve the deep link.
                shareToWhatsApp(context, message)
            }
    }
}

fun PanguPersona.formatNudgeText(
    recipientName: String,
    senderName: String,
    amountPaise: Long,
    payeeUpiId: String
): String {
    val amount = String.format(Locale.US, "%.2f", amountPaise / 100.0)
    val upiLine = payeeUpiId.takeIf { it.isNotBlank() }?.let { "\nUPI ID: $it" }.orEmpty()
    val greeting = recipientName.ifBlank { "there" }
    val sender = senderName.ifBlank { "your group member" }
    return when (this) {
        PanguPersona.FRIENDLY_COMPANION ->
            "Hey $greeting, just a friendly reminder: ₹$amount is pending to $sender. No rush—settle when convenient.$upiLine"
        PanguPersona.PROFESSIONAL_ADVISOR ->
            "Hello $greeting, your outstanding balance of ₹$amount is payable to $sender. Please review and settle when convenient.$upiLine"
        PanguPersona.PLAYFUL_FRIEND ->
            "Hey $greeting! One little ₹$amount settlement to wrap things up with $sender. Friendship first 😊$upiLine"
        PanguPersona.SMART_ANALYST ->
            "Balance update for $greeting: ₹$amount remains outstanding to $sender. Review the group details before settling.$upiLine"
        PanguPersona.CALM_MINIMALIST ->
            "Hi $greeting. ₹$amount is pending to $sender. Settle when ready.$upiLine"
        PanguPersona.PREMIUM_CONCIERGE ->
            "A courteous reminder, $greeting: ₹$amount is awaiting settlement to $sender. Please review at your convenience.$upiLine"
    }
}
