package com.splitmate.app

import com.google.firebase.firestore.DocumentSnapshot
import java.util.UUID

sealed class ChatMessage {
    abstract val id: String
    abstract val senderUid: String
    abstract val senderName: String
    abstract val createdAt: Long
    abstract val type: String
    abstract val isPending: Boolean

    data class Text(
        override val id: String = UUID.randomUUID().toString(),
        override val senderUid: String,
        override val senderName: String,
        val text: String,
        override val createdAt: Long = System.currentTimeMillis(),
        override val isPending: Boolean = false
    ) : ChatMessage() { override val type = "text" }

    data class ExpenseCard(
        override val id: String = UUID.randomUUID().toString(),
        override val senderUid: String,
        override val senderName: String,
        val title: String,
        val totalPaise: Long,
        val payerUid: String,
        val payerName: String,
        val category: String = "Other",
        val items: List<ExpenseLineItem> = emptyList(),
        val sharesPaise: Map<String, Long>,
        val approvalStatus: String = "approved",
        override val createdAt: Long = System.currentTimeMillis(),
        override val isPending: Boolean = false
    ) : ChatMessage() { override val type = "expense_split" }

    data class SettlementRequest(
        override val id: String = UUID.randomUUID().toString(),
        override val senderUid: String,
        override val senderName: String,
        val payerUid: String,
        val payerName: String,
        val payeeUid: String,
        val payeeName: String,
        val amountPaise: Long,
        val status: String = "pending",
        val transactionReference: String = "",
        val payeeUpiId: String = "",
        override val createdAt: Long = System.currentTimeMillis(),
        override val isPending: Boolean = false
    ) : ChatMessage() { override val type = "settlement_request" }

    data class AIDiplomatNudge(
        override val id: String = UUID.randomUUID().toString(),
        override val senderUid: String = "pangu_ai",
        override val senderName: String = "Pangu",
        val persona: String = PanguPersona.PROFESSIONAL_STANDARD.name,
        val text: String,
        val relatedAmountPaise: Long = 0L,
        override val createdAt: Long = System.currentTimeMillis(),
        override val isPending: Boolean = false
    ) : ChatMessage() { override val type = "ai_diplomat_nudge" }

    fun toHashMap( ): HashMap<String, Any> = hashMapOf<String, Any>(
        "id" to id, "type" to type, "senderUid" to senderUid,
        "senderName" to senderName, "createdAt" to createdAt,
        "isPending" to isPending
    ).apply {
        when (this@ChatMessage) {
            is Text -> put("text", text)
            is ExpenseCard -> {
                put("title", title); put("totalPaise", totalPaise)
                put("payerUid", payerUid); put("payerName", payerName)
                put("category", category); put("items", items.map { it.toMap() })
                put("sharesPaise", sharesPaise); put("approvalStatus", approvalStatus)
            }
            is SettlementRequest -> {
                put("payerUid", payerUid); put("payerName", payerName)
                put("payeeUid", payeeUid); put("payeeName", payeeName)
                put("amountPaise", amountPaise); put("status", status)
                put("transactionReference", transactionReference); put("payeeUpiId", payeeUpiId)
            }
            is AIDiplomatNudge -> {
                put("persona", persona); put("text", text); put("relatedAmountPaise", relatedAmountPaise)
            }
        }
    }

    companion object {
        fun fromDocument(document: DocumentSnapshot): ChatMessage? {
            if (!document.exists()) return null
            val d = document.data ?: return null
            val senderUid = d["senderUid"] as? String ?: return null
            val senderName = d["senderName"] as? String ?: "Member"
            val createdAt = (d["createdAt"] as? Number)?.toLong() ?: 0L
            val pending = d["isPending"] as? Boolean ?: false
            fun long(key: String) = (d[key] as? Number)?.toLong() ?: 0L
            fun shares(): Map<String, Long> =
                (d["sharesPaise"] as? Map<*, *>)?.mapNotNull { (k, v) ->
                    if (k is String && v is Number) k to v.toLong() else null
                }?.toMap() ?: emptyMap()
            val id = document.id
            return when (d["type"] as? String) {
                "text" -> Text(id, senderUid, senderName, d["text"] as? String ?: "", createdAt, pending)
                "expense_split", "expense" -> ExpenseCard(
                    id, senderUid, senderName, d["title"] as? String ?: "Expense",
                    long("totalPaise").takeIf { it != 0L } ?: ((d["totalAmount"] as? Number)?.toDouble()?.times(100)?.toLong() ?: 0L),
                    d["payerUid"] as? String ?: senderUid, d["payerName"] as? String ?: senderName,
                    d["category"] as? String ?: "Other",
                    (d["items"] as? List<Map<String, Any>>).orEmpty().mapNotNull { ExpenseLineItem.fromMap(it) },
                    shares().ifEmpty {
                        (d["shares"] as? Map<*, *>)?.mapNotNull { (k, v) ->
                            if (k is String && v is Number) k to (v.toDouble() * 100).toLong() else null
                        }?.toMap() ?: emptyMap()
                    },
                    d["approvalStatus"] as? String ?: "approved", createdAt, pending
                )
                "settlement_request", "settlement" -> SettlementRequest(
                    id, senderUid, senderName, d["payerUid"] as? String ?: "",
                    d["payerName"] as? String ?: "Member", d["payeeUid"] as? String ?: "",
                    d["payeeName"] as? String ?: "Member",
                    long("amountPaise").takeIf { it != 0L } ?: ((d["amount"] as? Number)?.toDouble()?.times(100)?.toLong() ?: 0L),
                    d["status"] as? String ?: "pending", d["transactionReference"] as? String ?: "",
                    d["payeeUpiId"] as? String ?: "", createdAt, pending
                )
                "ai_diplomat_nudge", "ai_nudge" -> AIDiplomatNudge(
                    id, senderUid, senderName,
                    d["persona"] as? String ?: PanguPersona.PROFESSIONAL_STANDARD.name,
                    d["text"] as? String ?: "", long("relatedAmountPaise"), createdAt, pending
                )
                else -> null
            }
        }
    }
}

data class ExpenseLineItem(
    val name: String, val quantity: Double = 1.0,
    val unitAmountPaise: Long, val note: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "name" to name, "quantity" to quantity, "unitAmountPaise" to unitAmountPaise, "note" to note
    )
    companion object {
        fun fromMap(value: Map<String, Any>): ExpenseLineItem? {
            val name = value["name"] as? String ?: return null
            val paise = (value["unitAmountPaise"] as? Number)?.toLong()
                ?: ((value["unitAmount"] as? Number)?.toDouble()?.times(100)?.toLong() ?: 0L)
            return ExpenseLineItem(name, (value["quantity"] as? Number)?.toDouble() ?: 1.0,
                paise, value["note"] as? String ?: "")
        }
    }
}
