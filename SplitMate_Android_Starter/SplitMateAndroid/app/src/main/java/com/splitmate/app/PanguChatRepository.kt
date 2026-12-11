package com.splitmate.app

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.tasks.await
import java.math.BigDecimal
import java.math.RoundingMode

data class ChatMessagePage(
    val messages: List<ChatMessage>,
    val lastDocument: DocumentSnapshot?,
    val hasMore: Boolean
)

/**
 * Offline-first chat persistence. Message pages are bounded; group totals are
 * denormalized on /groups/{groupId}. Firestore transactions are online-only.
 */
class PanguChatRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) {

    private fun groupRef(groupId: String) = db.collection("groups").document(groupId)
    private fun messagesRef(groupId: String) = groupRef(groupId).collection("messages")

    suspend fun getMessagesPaginated(
        groupId: String,
        limit: Long = 20L,
        lastDocument: DocumentSnapshot? = null
    ): ChatMessagePage {
        require(limit in 1L..50L) { "Page size must be between 1 and 50." }
        var query: Query = messagesRef(groupId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit)
        if (lastDocument != null) query = query.startAfter(lastDocument)
        val snapshot = query.get().await()
        val docs = snapshot.documents
        return ChatMessagePage(
            messages = docs.mapNotNull(ChatMessage::fromDocument).asReversed(),
            lastDocument = docs.lastOrNull(),
            hasMore = docs.size.toLong() == limit
        )
    }

    suspend fun sendChatMessage(groupId: String, message: ChatMessage) {
        require(groupId.isNotBlank())
        require(message !is ChatMessage.ExpenseCard) {
            "Use addExpenseToChat so the group balance is updated atomically."
        }
        messagesRef(groupId).document(message.id).set(message.toHashMap()).await()
    }

    suspend fun addExpenseToChat(groupId: String, expense: ChatMessage.ExpenseCard) {
        require(expense.totalAmount > 0.0 && expense.shares.isNotEmpty())
        require(expense.shares.values.all { it >= 0.0 })
        val shareTotal = expense.shares.values.sum()
        require(kotlin.math.abs(shareTotal - expense.totalAmount) < 0.011) {
            "Member shares must add up to the expense total."
        }
        require(expense.payerUid.isNotBlank())
        val group = groupRef(groupId)
        val message = messagesRef(groupId).document(expense.id)
        db.runTransaction { tx ->
            val groupSnapshot = tx.get(group)
            val existingMessage = tx.get(message)
            check(!existingMessage.exists()) { "This expense has already been posted." }
            check(groupSnapshot.exists()) { "Group no longer exists." }
            val balances = readBalances(groupSnapshot)
            val delta = expenseBalanceDelta(expense)
            delta.forEach { (uid, amount) ->
                balances[uid] = paiseToRupees(rupeesToPaise(balances[uid] ?: 0.0) + rupeesToPaise(amount))
            }
            val currentSpend = groupSnapshot.getDouble("totalSpend") ?: 0.0
            tx.set(message, expense.toHashMap())
            tx.update(group, mapOf(
                "netBalances" to balances,
                "totalSpend" to paiseToRupees(rupeesToPaise(currentSpend) + rupeesToPaise(expense.totalAmount))
            ))
            null
        }.await()
    }

    /**
     * settlementId is the chat message document ID. The payer is the debtor
     * and payee is the creditor. Repeated confirmation is rejected/idempotent.
     */
    suspend fun markAsSettled(groupId: String, settlementId: String, upiTxId: String) {
        require(upiTxId.isNotBlank()) { "Enter the UPI transaction reference." }
        val group = groupRef(groupId)
        val message = messagesRef(groupId).document(settlementId)
        db.runTransaction { tx ->
            val groupSnapshot = tx.get(group)
            val messageSnapshot = tx.get(message)
            check(groupSnapshot.exists() && messageSnapshot.exists()) { "Settlement not found." }
            val data = messageSnapshot.data ?: error("Settlement data is missing.")
            check(data["type"] == "settlement") { "This message is not a settlement request." }
            val status = data["status"] as? String ?: "pending"
            if (status == "settled") {
                check((data["transactionReference"] as? String) == upiTxId) {
                    "This settlement was already confirmed with another reference."
                }
                return@runTransaction null
            }
            check(status == "pending") { "This settlement is not pending." }
            val payer = data["payerUid"] as? String ?: error("Payer is missing.")
            val payee = data["payeeUid"] as? String ?: error("Payee is missing.")
            val amount = (data["amount"] as? Number)?.toDouble() ?: 0.0
            require(payer.isNotBlank() && payee.isNotBlank() && payer != payee && amount > 0.0)
            val balances = readBalances(groupSnapshot)
            val cents = rupeesToPaise(amount)
            val payerBalance = rupeesToPaise(balances[payer] ?: 0.0)
            val payeeBalance = rupeesToPaise(balances[payee] ?: 0.0)
            check(payerBalance <= -cents && payeeBalance >= cents) {
                "The current group balances no longer support this settlement amount."
            }
            balances[payer] = paiseToRupees(payerBalance + cents)
            balances[payee] = paiseToRupees(payeeBalance - cents)
            tx.update(group, "netBalances", balances)
            tx.update(message, mapOf(
                "status" to "settled",
                "transactionReference" to upiTxId.trim(),
                "settledAt" to System.currentTimeMillis()
            ))
            null
        }.await()
    }

    private fun readBalances(snapshot: DocumentSnapshot): MutableMap<String, Double> {
        val raw = snapshot.get("netBalances") as? Map<String, Number> ?: emptyMap()
        return raw.mapValuesTo(mutableMapOf()) { it.value.toDouble() }
    }

    private fun expenseBalanceDelta(expense: ChatMessage.ExpenseCard): Map<String, Double> {
        val cents = mutableMapOf<String, Long>()
        cents[expense.payerUid] = rupeesToPaise(expense.totalAmount)
        expense.shares.forEach { (uid, share) ->
            cents[uid] = (cents[uid] ?: 0L) - rupeesToPaise(share)
        }
        return cents.mapValues { paiseToRupees(it.value) }
    }

    private fun rupeesToPaise(value: Double): Long =
        BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP)
            .movePointRight(2).longValueExact()

    private fun paiseToRupees(value: Long): Double =
        BigDecimal.valueOf(value, 2).toDouble()

    companion object {
        /**
         * Call once after FirebaseApp.initializeApp and before any code obtains
         * FirebaseFirestore. Firestore's persistent cache is device-local.
         */
        fun configurePersistentCache() {
            val firestore = FirebaseFirestore.getInstance()
            firestore.firestoreSettings = com.google.firebase.firestore.FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                .build()
        }
    }
}
