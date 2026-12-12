package com.splitmate.app

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class ChatMessagePage(
    val messages: List<ChatMessage>,
    val lastDocument: DocumentSnapshot?,
    val hasMore: Boolean,
    val servedFromCache: Boolean
)

class PanguChatRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) {
    private fun groupRef(groupId: String) = db.collection("groups").document(groupId)
    private fun messagesRef(groupId: String) = groupRef(groupId).collection("messages")

    fun observeGroup(groupId: String): Flow<PanguGroupDoc> = callbackFlow {
        val registration = groupRef(groupId).addSnapshotListener { snapshot, error ->
            if (error != null) { close(error); return@addSnapshotListener }
            if (snapshot != null && snapshot.exists()) trySend(PanguGroupDoc.fromDocument(snapshot))
        }
        awaitClose { registration.remove() }
    }
    fun observeGroupSpendPaise(groupId: String): Flow<Long> = callbackFlow {
        var chatSpendPaise = 0L
        var regularExpenseSpendPaise = 0L
        fun emitTotal() {
            val total = runCatching { Math.addExact(chatSpendPaise, regularExpenseSpendPaise) }
                .getOrElse { Long.MAX_VALUE }
            trySend(total)
        }
        val groupRegistration = groupRef(groupId).addSnapshotListener { snapshot, error ->
            if (error != null) { close(error); return@addSnapshotListener }
            if (snapshot != null && snapshot.exists()) {
                chatSpendPaise = snapshot.getLong("totalSpendPaise") ?: 0L
                emitTotal()
            }
        }
        val expenseRegistration = groupRef(groupId).collection("expenses")
            .addSnapshotListener { snapshot, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                if (snapshot != null) {
                    regularExpenseSpendPaise = snapshot.documents.fold(0L) { total, document ->
                        val amountRupees = (document.get("amount") as? Number)?.toDouble() ?: 0.0
                        Math.addExact(total, (amountRupees * 100.0).toLong())
                    }
                    emitTotal()
                }
            }
        awaitClose {
            groupRegistration.remove()
            expenseRegistration.remove()
        }
    }

    suspend fun getMessagesPaginated(
        groupId: String, limit: Long = 20L, lastDocument: DocumentSnapshot? = null
    ): ChatMessagePage {
        require(limit in 1L..50L) { "Page size must be between 1 and 50." }
        var query: Query = messagesRef(groupId)
            .orderBy("createdAt", Query.Direction.DESCENDING).limit(limit)
        if (lastDocument != null) query = query.startAfter(lastDocument)
        val snapshot = try {
            query.get(Source.DEFAULT).await()
        } catch (networkFailure: Exception) {
            query.get(Source.CACHE).await()
        }
        val docs = snapshot.documents
        return ChatMessagePage(
            messages = docs.mapNotNull(ChatMessage::fromDocument).asReversed(),
            lastDocument = docs.lastOrNull(), hasMore = docs.size.toLong() == limit,
            servedFromCache = snapshot.metadata.isFromCache
        )
    }

    /** Firestore's local persistence queues this write while offline. UI optimism is owned by ViewModel. */
    fun enqueueTextMessage(
        groupId: String,
        message: ChatMessage.Text,
        onSynced: () -> Unit = {},
        onFailure: (Exception) -> Unit = {}
    ) {
        val ref = messagesRef(groupId).document(message.id)
        ref.set(message.copy(isPending = true).toHashMap())
            .addOnSuccessListener {
                ref.update("isPending", false).addOnSuccessListener { onSynced() }
                    .addOnFailureListener { onFailure(it) }
            }
            .addOnFailureListener { onFailure(it) }
    }

    fun enqueueExpenseDraft(groupId: String, expense: ChatMessage.ExpenseCard) {
        messagesRef(groupId).document(expense.id).set(expense.copy(isPending = true).toHashMap())
    }

    suspend fun commitExpense(groupId: String, expense: ChatMessage.ExpenseCard) {
        validateExpense(expense)
        val group = groupRef(groupId)
        val message = messagesRef(groupId).document(expense.id)
        db.runTransaction { tx ->
            val groupSnapshot = tx.get(group)
            val messageSnapshot = tx.get(message)
            check(groupSnapshot.exists()) { "Group no longer exists." }
            val processed = readBooleanMap(groupSnapshot, "processedTransactions")
            if (processed[expense.id] == true) return@runTransaction null
            check(!messageSnapshot.exists() || messageSnapshot.getBoolean("isPending") == true) {
                "Expense ID already exists and is not an offline draft."
            }
            val delta = expenseDeltas(expense)
            check(delta.values.fold(0L) { sum, value -> Math.addExact(sum, value) } == 0L) { "Expense deltas must sum to exactly zero paise." }
            val balances = readLongMap(groupSnapshot, "netBalances")
            delta.forEach { (uid, value) ->
                balances[uid] = Math.addExact(balances[uid] ?: 0L, value)
            }
            check(balances.values.fold(0L) { sum, value -> Math.addExact(sum, value) } == 0L) {
                "Existing group balances are inconsistent; refusing to corrupt the ledger."
            }
            val totalSpend = Math.addExact(groupSnapshot.getLong("totalSpendPaise") ?: 0L, expense.totalPaise)
            val processedNext = processed + (expense.id to true)
            tx.set(message, expense.copy(isPending = false).toHashMap())
            tx.update(group, mapOf(
                "netBalances" to balances,
                "totalSpendPaise" to totalSpend,
                "processedTransactions" to processedNext,
                "lastExpenseMessageId" to expense.id
            ))
            null
        }.await()
    }

    suspend fun commitSettlement(
        groupId: String, payerUid: String, payerName: String,
        recipientId: String, recipientName: String, amountPaise: Long,
        upiTxId: String, senderUid: String
    ): ChatMessage.SettlementRequest {
        require(amountPaise > 0L)
        require(upiTxId.isNotBlank())
        require(payerUid.isNotBlank() && recipientId.isNotBlank() && payerUid != recipientId)
        val group = groupRef(groupId)
        val messageId = "settlement_" + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(upiTxId.trim().toByteArray(Charsets.UTF_8))
        val messageRef = messagesRef(groupId).document(messageId)
        val settlement = ChatMessage.SettlementRequest(
            id = messageId, senderUid = senderUid, senderName = payerName,
            payerUid = payerUid, payerName = payerName,
            payeeUid = recipientId, payeeName = recipientName,
            amountPaise = amountPaise, status = "settled",
            transactionReference = upiTxId.trim()
        )
        val newlyCommitted = db.runTransaction { tx ->
            val groupSnapshot = tx.get(group)
            val existingMessage = tx.get(messageRef)
            check(groupSnapshot.exists()) { "Group no longer exists." }
            val processed = readBooleanMap(groupSnapshot, "processedTransactions")
            val transactionKey = "upi:" + upiTxId.trim()
            if (processed[transactionKey] == true) {
                check(existingMessage.exists()) { "UPI transaction was already processed, but its chat record is missing." }
                check(existingMessage.getString("payerUid") == payerUid &&
                    existingMessage.getString("payeeUid") == recipientId &&
                    existingMessage.getLong("amountPaise") == amountPaise) {
                    "This UPI reference was already used for a different settlement."
                }
                return@runTransaction false
            }
            val balances = readLongMap(groupSnapshot, "netBalances")
            val payerBalance = balances[payerUid] ?: 0L
            val recipientBalance = balances[recipientId] ?: 0L
            check(payerBalance <= -amountPaise && recipientBalance >= amountPaise) {
                "Settlement exceeds the current debtor or creditor balance."
            }
            balances[payerUid] = Math.addExact(payerBalance, amountPaise)
            balances[recipientId] = Math.subtractExact(recipientBalance, amountPaise)
            check(balances.values.sum() == 0L) { "Settlement must preserve zero-sum group balances." }
            tx.set(messageRef, settlement.toHashMap())
            tx.update(group, mapOf(
                "netBalances" to balances,
                "processedTransactions" to (processed + (transactionKey to true)),
                "lastSettlementMessageId" to messageId
            ))
            true
        }.await()
        if (!newlyCommitted) {
            val existing = messageRef.get(Source.SERVER).await()
            return ChatMessage.fromDocument(existing) as? ChatMessage.SettlementRequest
                ?: error("Processed settlement record could not be decoded.")
        }
        return settlement
    }

    private fun validateExpense(expense: ChatMessage.ExpenseCard) {
        require(expense.totalPaise > 0L) { "Expense amount must be positive." }
        require(expense.payerUid.isNotBlank())
        require(expense.sharesPaise.isNotEmpty())
        require(expense.sharesPaise.keys.all { it.isNotBlank() })
        require(expense.sharesPaise.values.all { it >= 0L })
        require(expense.sharesPaise.values.fold(0L) { sum, value -> Math.addExact(sum, value) } == expense.totalPaise) {
            "Member shares must add up to the total exactly in paise."
        }
        require(expenseDeltas(expense).values.fold(0L) { sum, value -> Math.addExact(sum, value) } == 0L) {
            "Double-entry expense deltas do not balance to zero."
        }
    }

    private fun expenseDeltas(expense: ChatMessage.ExpenseCard): Map<String, Long> {
        val result = mutableMapOf<String, Long>()
        result[expense.payerUid] = expense.totalPaise
        expense.sharesPaise.forEach { (uid, share) ->
            result[uid] = Math.subtractExact(result[uid] ?: 0L, share)
        }
        return result
    }

    private fun readLongMap(snapshot: DocumentSnapshot, key: String): MutableMap<String, Long> =
        (snapshot.get(key) as? Map<*, *>)?.mapNotNull { (k, v) ->
            if (k is String && v is Number) k to if (v is Double || v is Float) (v.toDouble() * 100.0).toLong() else v.toLong() else null
        }?.toMap()?.toMutableMap() ?: mutableMapOf()

    private fun readBooleanMap(snapshot: DocumentSnapshot, key: String): Map<String, Boolean> =
        (snapshot.get(key) as? Map<*, *>)?.mapNotNull { (k, v) ->
            if (k is String && v is Boolean) k to v else null
        }?.toMap() ?: emptyMap()

    companion object {
        /** Invoke once after FirebaseApp.initializeApp and before any Firestore instance is used. */
        fun configurePersistentCache() {
            val firestore = FirebaseFirestore.getInstance()
            firestore.firestoreSettings = com.google.firebase.firestore.FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                .build()
        }
    }
}
