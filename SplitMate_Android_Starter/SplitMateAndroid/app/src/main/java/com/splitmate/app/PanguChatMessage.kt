package com.splitmate.app

import com.google.firebase.firestore.DocumentSnapshot
import java.util.UUID

sealed class ChatMessage {
    abstract val id: String
    abstract val senderUid: String
    abstract val senderName: String
    abstract val createdAt: Long
    abstract val type: String

    data class Text(
        override val id: String = UUID.randomUUID().toString(),
        override val senderUid: String,
        override val senderName: String,
        val text: String,
        override val createdAt: Long = System.currentTimeMillis()
    ) : ChatMessage() { override val type = "text" }

    data class ExpenseCard(
        override val id: String = UUID.randomUUID().toString(),
        override val senderUid: String,
        override val senderName: String,
        val title: String,
        val totalAmount: Double,
        val payerUid: String,
        val payerName: String,
        val category: String,
        val items: List<ExpenseLineItem> = emptyList(),
        val shares: Map<String, Double>,
        val approvalStatus: String = "approved",
        override val createdAt: Long = System.currentTimeMillis()
    ) : ChatMessage() { override val type = "expense" }

    data class SettlementRequest(
        override val id: String = UUID.randomUUID().toString(),
        override val senderUid: String,
        override val senderName: String,
        val payerUid: String,
        val payerName: String,
        val payeeUid: String,
        val payeeName: String,
        val amount: Double,
        val status: String = "pending",
        val transactionReference: String = "",
        val payeeUpiId: String = "",
        override val createdAt: Long = System.currentTimeMillis()
    ) : ChatMessage() { override val type = "settlement" }

    data class AIDiplomatNudge(
        override val id: String = UUID.randomUUID().toString(),
        override val senderUid: String = "pangu_ai",
        override val senderName: String = "Pangu",
        val persona: String = PanguPersona.PROFESSIONAL_STANDARD.name,
        val text: String,
        val relatedAmount: Double = 0.0,
        override val createdAt: Long = System.currentTimeMillis()
    ) : ChatMessage() { override val type = "ai_nudge" }

    fun toHashMap(): HashMap<String, Any> = hashMapOf(
        "id" to id, "type" to type, "senderUid" to senderUid,
        "senderName" to senderName, "createdAt" to createdAt
    ).apply {
        when (this@ChatMessage) {
            is Text -> put("text", text)
            is ExpenseCard -> {
                put("title", title); put("totalAmount", totalAmount)
                put("payerUid", payerUid); put("payerName", payerName)
                put("category", category); put("items", items.map { it.toMap() })
                put("shares", shares); put("approvalStatus", approvalStatus)
            }
            is SettlementRequest -> {
                put("payerUid", payerUid); put("payerName", payerName)
                put("payeeUid", payeeUid); put("payeeName", payeeName)
                put("amount", amount); put("status", status)
                put("transactionReference", transactionReference); put("payeeUpiId", payeeUpiId)
            }
            is AIDiplomatNudge -> {
                put("persona", persona); put("text", text); put("relatedAmount", relatedAmount)
            }
        }
    }

    companion object {
        fun fromDocument(document: DocumentSnapshot): ChatMessage? {
            if (!document.exists()) return null
            val d = document.data ?: return null
            val id = document.id
            val senderUid = d["senderUid"] as? String ?: return null
            val senderName = d["senderName"] as? String ?: "Member"
            val createdAt = (d["createdAt"] as? Number)?.toLong() ?: 0L
            fun number(key: String) = (d[key] as? Number)?.toDouble() ?: 0.0
            @Suppress("UNCHECKED_CAST")
            fun shares() = (d["shares"] as? Map<String, Number>)?.mapValues { it.value.toDouble() } ?: emptyMap()
            return when (d["type"] as? String) {
                "text" -> Text(id, senderUid, senderName, d["text"] as? String ?: "", createdAt)
                "expense" -> ExpenseCard(
                    id, senderUid, senderName, d["title"] as? String ?: "Expense",
                    number("totalAmount"), d["payerUid"] as? String ?: senderUid,
                    d["payerName"] as? String ?: senderName, d["category"] as? String ?: "Other",
                    (d["items"] as? List<Map<String, Any>>).orEmpty().mapNotNull { ExpenseLineItem.fromMap(it) },
                    shares(), d["approvalStatus"] as? String ?: "approved", createdAt
                )
                "settlement" -> SettlementRequest(
                    id, senderUid, senderName, d["payerUid"] as? String ?: "",
                    d["payerName"] as? String ?: "Member", d["payeeUid"] as? String ?: "",
                    d["payeeName"] as? String ?: "Member", number("amount"),
                    d["status"] as? String ?: "pending", d["transactionReference"] as? String ?: "",
                    d["payeeUpiId"] as? String ?: "", createdAt
                )
                "ai_nudge" -> AIDiplomatNudge(
                    id, senderUid, senderName, d["persona"] as? String ?: PanguPersona.PROFESSIONAL_STANDARD.name,
                    d["text"] as? String ?: "", number("relatedAmount"), createdAt
                )
                else -> null
            }
        }
    }
}

data class ExpenseLineItem(
    val name: String,
    val quantity: Double = 1.0,
    val unitAmount: Double,
    val note: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf("name" to name, "quantity" to quantity, "unitAmount" to unitAmount, "note" to note)
    companion object {
        fun fromMap(value: Map<String, Any>): ExpenseLineItem? {
            val name = value["name"] as? String ?: return null
            return ExpenseLineItem(name, (value["quantity"] as? Number)?.toDouble() ?: 1.0,
                (value["unitAmount"] as? Number)?.toDouble() ?: 0.0, value["note"] as? String ?: "")
        }
    }
}
