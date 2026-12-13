package com.splitmate.app

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

/**
 * Firestore read operations and document-to-domain mapping.
 *
 * Collection paths, field names, numeric types, ordering, and limits intentionally
 * match the existing Pangu data contract. Keep schema migrations separate.
 */
data class GroupData(
    val categories: List<String>,
    val formerMembers: List<Friend>,
    val memberEvents: List<MemberEvent>,
    val expenseEvents: List<ExpenseEvent>,
    val customActivityEvents: List<CustomActivityEvent>,
    val notificationReadAt: Long,
    val expenses: List<Expense>,
    val settlements: List<Settlement>
)

class FirestoreRepository(
    private val firestore: FirebaseFirestore
) {
    suspend fun getGroupsForMember(uid: String): List<Group> {
        val snapshot = firestore.collection("groups")
            .whereArrayContains("memberIds", uid)
            .get()
            .await()

        return snapshot.documents.map { document ->
            val memberIds = document.get("memberIds") as? List<String> ?: emptyList()
            val memberNames = document.get("memberNames") as? Map<String, String> ?: emptyMap()
            Group(
                id = document.id,
                name = document.getString("name") ?: "Group",
                inviteCode = document.getString("inviteCode") ?: "",
                members = memberIds.map { memberId ->
                    Friend(memberId, memberNames[memberId] ?: "Friend")
                },
                ownerUid = document.getString("ownerUid")
                    ?: memberIds.firstOrNull().orEmpty()
            )
        }
    }

    suspend fun getGroupData(
        groupId: String,
        baseCategories: List<String>
    ): GroupData {
        val groupRef = firestore.collection("groups").document(groupId)
        val groupDocument = groupRef.get().await()
        val categories = (
            baseCategories +
                (groupDocument.get("categories") as? List<String> ?: emptyList())
            ).distinct()
        val formerMemberIds =
            groupDocument.get("formerMemberIds") as? List<String> ?: emptyList()

        val memberEventSnapshot = groupRef.collection("memberEvents")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .get()
            .await()
        val memberEvents = memberEventSnapshot.documents.map { document ->
            MemberEvent(
                id = document.id,
                action = document.getString("action") ?: "",
                actorUid = document.getString("actorUid") ?: "",
                actorName = document.getString("actorName") ?: "Member",
                targetUid = document.getString("targetUid") ?: "",
                targetName = document.getString("targetName") ?: "Former member",
                createdAt = document.getLong("createdAt") ?: 0L,
                reason = document.getString("reason") ?: ""
            )
        }

        val expenseEventSnapshot = groupRef.collection("expenseEvents")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .get()
            .await()
        val expenseEvents = expenseEventSnapshot.documents.map { document ->
            ExpenseEvent(
                id = document.id,
                action = document.getString("action") ?: "",
                actorUid = document.getString("actorUid") ?: "",
                actorName = document.getString("actorName") ?: "Member",
                expenseId = document.getString("expenseId") ?: "",
                expenseTitle = document.getString("expenseTitle") ?: "Expense",
                amount = document.getDouble("amount") ?: 0.0,
                category = document.getString("category") ?: "Other",
                createdAt = document.getLong("createdAt") ?: 0L,
                reason = document.getString("reason") ?: "",
                before = document.get("before") as? Map<String, Any> ?: emptyMap(),
                after = document.get("after") as? Map<String, Any> ?: emptyMap()
            )
        }

        val customActivitySnapshot = groupRef.collection("activityEvents")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .get()
            .await()
        val notificationReadAt = groupRef.collection("notificationReads")
            .document(com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: "")
            .get()
            .await()
            .getLong("lastSeenAt") ?: 0L

        val customActivityEvents = customActivitySnapshot.documents.map { document ->
            CustomActivityEvent(
                id = document.id,
                actorName = document.getString("actorName") ?: "Member",
                note = document.getString("note") ?: "",
                createdAt = document.getLong("createdAt") ?: 0L
            )
        }

        val formerMembers = formerMemberIds.map { memberId ->
            Friend(
                memberId,
                memberEvents.firstOrNull {
                    (it.action == "removed" || it.action == "left") &&
                        it.targetUid == memberId
                }?.targetName ?: "Former member"
            )
        }

        val expenseSnapshot = groupRef.collection("expenses")
            .orderBy("createdAt")
            .get()
            .await()
        val expenses = expenseSnapshot.documents.map { document ->
            Expense(
                id = document.id,
                title = document.getString("title") ?: "",
                amount = document.getDouble("amount") ?: 0.0,
                paidBy = document.getString("paidBy") ?: "",
                paidByName = document.getString("paidByName") ?: "",
                shares = FirestoreValueParser.toDoubleMap(document.get("shares")),
                createdAt = document.getLong("createdAt") ?: 0L,
                category = document.getString("category") ?: "Other"
            )
        }

        val settlementSnapshot = groupRef.collection("settlements")
            .orderBy("createdAt")
            .get()
            .await()
        val settlements = settlementSnapshot.documents.map { document ->
            Settlement(
                id = document.id,
                fromUid = document.getString("fromUid") ?: "",
                fromName = document.getString("fromName") ?: "",
                toUid = document.getString("toUid") ?: "",
                toName = document.getString("toName") ?: "",
                amount = document.getDouble("amount") ?: 0.0,
                createdAt = document.getLong("createdAt") ?: 0L,
                status = document.getString("status") ?: "confirmed",
                requestedByUid = document.getString("requestedByUid") ?: document.getString("recordedBy") ?: "",
                confirmedAt = document.getLong("confirmedAt") ?: 0L,
                confirmedByUid = document.getString("confirmedByUid") ?: "",
                confirmationMode = document.getString("confirmationMode") ?: "",
                statusWasMissing = !document.contains("status")
            )
        }

        return GroupData(
            categories = categories,
            formerMembers = formerMembers,
            memberEvents = memberEvents,
            expenseEvents = expenseEvents,
            customActivityEvents = customActivityEvents,
            notificationReadAt = notificationReadAt,
            expenses = expenses,
            settlements = settlements
        )
    }


    suspend fun joinGroup(inviteCode: String, uid: String, displayName: String): String {
        val invite = firestore.collection("invites").document(inviteCode).get().await()
        require(invite.exists() && invite.getString("inviteCode") == inviteCode) {
            "Invite code not found"
        }
        val groupId = invite.getString("groupId") ?: error("Invalid invite")
        val groupRef = firestore.collection("groups").document(groupId)
        val currentGroup = groupRef.get().await()
        val currentMemberIds = currentGroup.get("memberIds") as? List<String> ?: emptyList()
        require(uid in currentMemberIds || currentMemberIds.size < 25) {
            "This group has reached the maximum of 25 members."
        }
        val claimRef = firestore.collection("invites").document(inviteCode)
            .collection("claims").document(uid)
        val batch = firestore.batch()
        batch.update(groupRef, mapOf(
            "memberIds" to com.google.firebase.firestore.FieldValue.arrayUnion(uid),
            "memberNames.$uid" to displayName.trim()
        ))
        batch.set(claimRef, mapOf(
            "groupId" to groupId,
            "uid" to uid,
            "createdAt" to System.currentTimeMillis()
        ))
        batch.commit().await()
        return groupId
    }

    suspend fun rotateInvite(groupId: String, oldCode: String, newCode: String, groupName: String) {
        val groupRef = firestore.collection("groups").document(groupId)
        val batch = firestore.batch()
        batch.update(groupRef, "inviteCode", newCode)
        batch.set(
            firestore.collection("invites").document(newCode),
            mapOf("groupId" to groupId, "groupName" to groupName, "inviteCode" to newCode)
        )
        batch.delete(firestore.collection("invites").document(oldCode))
        batch.commit().await()
    }

    suspend fun rejoinMember(groupId: String, actorUid: String, actorName: String, former: Friend) {
        val groupRef = firestore.collection("groups").document(groupId)
        val currentGroup = groupRef.get().await()
        val currentMemberIds = currentGroup.get("memberIds") as? List<String> ?: emptyList()
        require(former.uid in currentMemberIds || currentMemberIds.size < 25) {
            "This group has reached the maximum of 25 members."
        }
        val batch = firestore.batch()
        val eventRef = groupRef.collection("memberEvents").document()
        batch.update(groupRef, mapOf(
            "memberIds" to com.google.firebase.firestore.FieldValue.arrayUnion(former.uid),
            "memberNames.${former.uid}" to former.name,
            "formerMemberIds" to com.google.firebase.firestore.FieldValue.arrayRemove(former.uid),
            "lastMembershipEventId" to eventRef.id
        ))
        batch.set(eventRef, mapOf(
            "action" to "rejoined",
            "actorUid" to actorUid,
            "actorName" to actorName,
            "targetUid" to former.uid,
            "targetName" to former.name,
            "createdAt" to System.currentTimeMillis()
        ))
        batch.commit().await()
    }

    suspend fun markGroupNotificationsRead(groupId: String, uid: String, readAt: Long = System.currentTimeMillis()) {
        firestore.collection("groups").document(groupId)
            .collection("notificationReads").document(uid)
            .set(mapOf("uid" to uid, "lastSeenAt" to readAt)).await()
    }

    suspend fun addCustomActivity(groupId: String, actorUid: String, actorName: String, note: String) {
        firestore.collection("groups").document(groupId).collection("activityEvents")
            .add(mapOf(
                "actorUid" to actorUid,
                "actorName" to actorName,
                "note" to note.trim(),
                "createdAt" to System.currentTimeMillis()
            )).await()
    }

    suspend fun requestSettlement(groupId: String, suggestion: SettlementSuggestion, requestedByUid: String) {
        require(suggestion.amount > 0.0 && suggestion.from.uid != suggestion.to.uid) {
            "Enter a valid settlement request."
        }
        val settlementRef = firestore.collection("groups").document(groupId)
            .collection("settlements").document()
        settlementRef.set(mapOf(
            "fromUid" to suggestion.from.uid,
            "fromName" to suggestion.from.name,
            "toUid" to suggestion.to.uid,
            "toName" to suggestion.to.name,
            "amount" to suggestion.amount,
            "recordedBy" to requestedByUid,
            "requestedByUid" to requestedByUid,
            "status" to "pending",
            "createdAt" to System.currentTimeMillis()
        )).await()
    }

    /**
     * Creates an idempotent Pangu settlement receipt after the payer declares payment.
     * UPI callback data and bank transaction references are deliberately not persisted.
     * The receipt remains pending until the recipient confirms receipt.
     */
    suspend fun processSettlement(
        groupId: String,
        suggestion: SettlementSuggestion,
        requestedByUid: String,
        amountPaise: Long,
        receiptId: String
    ) {
        require(amountPaise > 0L && receiptId.isNotBlank()) { "A valid settlement receipt is required." }
        require(suggestion.from.uid == requestedByUid) { "Only the paying member can submit this settlement." }
        require(suggestion.to.uid.isNotBlank() && suggestion.from.uid != suggestion.to.uid) { "Invalid settlement recipient." }
        val settlementRef = firestore.collection("groups").document(groupId)
            .collection("settlements").document("receipt_$receiptId")
        firestore.runTransaction { transaction ->
            val existing = transaction.get(settlementRef)
            if (!existing.exists()) {
                transaction.set(settlementRef, mapOf(
                    "receiptId" to receiptId,
                    "fromUid" to suggestion.from.uid,
                    "fromName" to suggestion.from.name,
                    "toUid" to suggestion.to.uid,
                    "toName" to suggestion.to.name,
                    "amount" to amountPaise / 100.0,
                    "requestedByUid" to requestedByUid,
                    "status" to "pending",
                    "confirmationMode" to "recipient_acknowledgement",
                    "createdAt" to System.currentTimeMillis()
                ))
            }
            true
        }.await()
    }

    suspend fun confirmSettlement(groupId: String, settlement: Settlement, confirmedByUid: String) {
        require(settlement.status == "pending") { "This payment request is no longer pending." }
        require(settlement.toUid == confirmedByUid) { "Only the recipient can confirm this payment." }
        firestore.collection("groups").document(groupId)
            .collection("settlements").document(settlement.id)
            .update(mapOf(
                "status" to "confirmed",
                "confirmedByUid" to confirmedByUid,
                "confirmedAt" to System.currentTimeMillis()
            )).await()
    }

    suspend fun removeMember(groupId: String, actorUid: String, actorName: String, target: Friend, reason: String) {
        require(reason.isNotBlank() && reason.trim().length <= 240) { "Add a short reason (up to 240 characters)." }
        val groupRef = firestore.collection("groups").document(groupId)
        val batch = firestore.batch()
        val eventRef = groupRef.collection("memberEvents").document()
        batch.update(groupRef, mapOf(
            "memberIds" to com.google.firebase.firestore.FieldValue.arrayRemove(target.uid),
            "memberNames.${target.uid}" to com.google.firebase.firestore.FieldValue.delete(),
            "formerMemberIds" to com.google.firebase.firestore.FieldValue.arrayUnion(target.uid),
            "lastMembershipEventId" to eventRef.id
        ))
        batch.set(eventRef, mapOf(
            "action" to "removed",
            "actorUid" to actorUid,
            "actorName" to actorName,
            "targetUid" to target.uid,
            "targetName" to target.name,
            "reason" to reason.trim(),
            "createdAt" to System.currentTimeMillis()
        ))
        batch.commit().await()
    }

    suspend fun addExpense(
        groupId: String,
        title: String,
        amount: Double,
        paidBy: String,
        paidByName: String,
        shares: Map<String, Double>,
        category: String,
        actorUid: String,
        actorName: String,
        expenseDateMillis: Long = System.currentTimeMillis(),
        operationId: String
    ) {
        require(operationId.isNotBlank() && operationId.length <= 80) { "Expense submission reference is invalid." }
        val groupRef = firestore.collection("groups").document(groupId)
        val expenseRef = groupRef.collection("expenses").document("expense_$operationId")
        val eventRef = groupRef.collection("expenseEvents").document("add_$operationId")
        val createdAt = expenseDateMillis
        val eventCreatedAt = System.currentTimeMillis()
        val expenseData = mapOf(
            "title" to title,
            "amount" to amount,
            "paidBy" to paidBy,
            "paidByName" to paidByName,
            "shares" to shares,
            "category" to category,
            "createdAt" to createdAt
        )
        val eventData = mapOf(
            "action" to "added",
            "actorUid" to actorUid,
            "actorName" to actorName,
            "expenseId" to expenseRef.id,
            "expenseTitle" to title,
            "amount" to amount,
            "category" to category,
            "after" to expenseData,
            "createdAt" to eventCreatedAt
        )
        firestore.runTransaction { transaction ->
            val existing = transaction.get(expenseRef)
            if (existing.exists()) {
                val sameSubmission =
                    existing.getString("title") == title &&
                    (existing.getDouble("amount") ?: -1.0) == amount &&
                    existing.getString("paidBy") == paidBy &&
                    existing.getString("category") == category &&
                    (existing.getLong("createdAt") ?: Long.MIN_VALUE) == createdAt &&
                    FirestoreValueParser.toDoubleMap(existing.get("shares")) == shares
                require(sameSubmission) {
                    "A previous save with this submission reference already exists. Reopen Add expense before creating a different entry."
                }
            } else {
                transaction.set(expenseRef, expenseData)
                transaction.set(eventRef, eventData)
            }
            expenseRef.id
        }.await()
    }

    suspend fun updateExpense(
        groupId: String,
        expense: Expense,
        title: String,
        amount: Double,
        paidBy: String,
        paidByName: String,
        category: String,
        shares: Map<String, Double>,
        expenseDateMillis: Long,
        actorUid: String,
        actorName: String
    ) {
        require(expense.id.isNotBlank()) { "Expense reference is missing." }
        require(title.isNotBlank() && amount > 0.0) { "Enter a valid description and amount." }
        require(shares.values.all { it >= 0.0 } && abs(shares.values.sum() - amount) < 0.01) {
            "Member shares must equal the expense total."
        }
        val groupRef = firestore.collection("groups").document(groupId)
        val expenseRef = groupRef.collection("expenses").document(expense.id)
        val eventRef = groupRef.collection("expenseEvents").document()
        val editedAt = System.currentTimeMillis()
        val before = mapOf(
            "title" to expense.title,
            "amount" to expense.amount,
            "paidBy" to expense.paidBy,
            "paidByName" to expense.paidByName,
            "category" to expense.category,
            "shares" to expense.shares,
            "createdAt" to expense.createdAt
        )
        val after = mapOf(
            "title" to title.trim(),
            "amount" to amount,
            "paidBy" to paidBy,
            "paidByName" to paidByName,
            "category" to category.trim(),
            "shares" to shares,
            "createdAt" to expenseDateMillis
        )
        val event = mapOf(
            "action" to "edited",
            "actorUid" to actorUid,
            "actorName" to actorName,
            "expenseId" to expense.id,
            "expenseTitle" to title.trim(),
            "amount" to amount,
            "category" to category.trim(),
            "before" to before,
            "after" to after,
            "createdAt" to editedAt
        )
        firestore.batch().apply {
            update(expenseRef, after)
            set(eventRef, event)
        }.commit().await()
    }

    suspend fun deleteExpense(
        groupId: String,
        expenseId: String,
        title: String,
        amount: Double,
        category: String,
        actorUid: String,
        actorName: String,
        reason: String
    ) {
        require(reason.isNotBlank() && reason.trim().length in 10..240) {
            "Explain why this expense is being deleted (10–240 characters)."
        }
        val groupRef = firestore.collection("groups").document(groupId)
        val expenseRef = groupRef.collection("expenses").document(expenseId)
        val eventRef = groupRef.collection("expenseEvents").document()
        val deletedAt = System.currentTimeMillis()
        firestore.runTransaction { transaction ->
            val currentExpense = transaction.get(expenseRef)
            require(currentExpense.exists()) { "This expense has already been deleted." }
            val before = currentExpense.data ?: error("Expense details are unavailable.")
            val eventData = mapOf(
                "action" to "deleted",
                "actorUid" to actorUid,
                "actorName" to actorName,
                "expenseId" to expenseId,
                "expenseTitle" to (before["title"] as? String ?: title),
                "amount" to (before["amount"] as? Number)?.toDouble().let { it ?: amount },
                "category" to (before["category"] as? String ?: category),
                "before" to before,
                "reason" to reason.trim(),
                "createdAt" to deletedAt
            )
            transaction.delete(expenseRef)
            transaction.set(eventRef, eventData)
            true
        }.await()
    }

    suspend fun updateCategories(groupId: String, categories: List<String>) {
        firestore.collection("groups").document(groupId)
            .update("categories", categories).await()
    }


    suspend fun updateMemberDisplayName(uid: String, updatedName: String) {
        val memberships = firestore.collection("groups")
            .whereArrayContains("memberIds", uid)
            .get()
            .await()
        val batch = firestore.batch()
        memberships.documents.forEach { groupDocument ->
            batch.update(groupDocument.reference, "memberNames.$uid", updatedName)
        }
        if (!memberships.isEmpty) batch.commit().await()
    }

    suspend fun createGroup(
        name: String,
        inviteCode: String,
        uid: String,
        memberName: String,
        categories: List<String>
    ): Group {
        val groupRef = firestore.collection("groups").document()
        groupRef.set(
            mapOf(
                "name" to name,
                "inviteCode" to inviteCode,
                "memberIds" to listOf(uid),
                "memberNames" to mapOf(uid to memberName),
                "ownerUid" to uid,
                "createdAt" to System.currentTimeMillis(),
                "categories" to categories,
                "formerMemberIds" to emptyList<String>(),
                "lastMembershipEventId" to ""
            )
        ).await()
        // Keep the invite as a separate write to preserve the existing creation semantics.
        firestore.collection("invites").document(inviteCode).set(
            mapOf("groupId" to groupRef.id, "groupName" to name, "inviteCode" to inviteCode)
        ).await()
        return Group(groupRef.id, name, inviteCode, listOf(Friend(uid, memberName)), uid)
    }

    suspend fun leaveGroup(
        groupId: String,
        uid: String,
        fallbackMemberName: String,
        successorUid: String,
        reason: String
    ) {
        require(reason.isNotBlank() && reason.trim().length <= 240) { "Add a short reason (up to 240 characters)." }
        val groupRef = firestore.collection("groups").document(groupId)
        val freshGroup = groupRef.get().await()
        require(freshGroup.exists()) { "This group no longer exists." }
        val activeIds = freshGroup.get("memberIds") as? List<String> ?: emptyList()
        require(uid in activeIds) { "You are no longer an active member of this group." }
        val names = freshGroup.get("memberNames") as? Map<String, String> ?: emptyMap()
        val activeMembers = activeIds.map { Friend(it, names[it] ?: "Member") }
        val ownerUid = freshGroup.getString("ownerUid") ?: activeIds.firstOrNull().orEmpty()

        val freshExpenses = groupRef.collection("expenses").get().await().documents.map { document ->
            Expense(
                amount = document.getDouble("amount") ?: 0.0,
                paidBy = document.getString("paidBy") ?: "",
                shares = document.get("shares") as? Map<String, Double> ?: emptyMap()
            )
        }
        val freshSettlements = groupRef.collection("settlements").get().await().documents.map { document ->
            Settlement(
                fromUid = document.getString("fromUid") ?: "",
                toUid = document.getString("toUid") ?: "",
                amount = document.getDouble("amount") ?: 0.0
            )
        }

        val latestBalance = GroupBalanceCalculator.balanceFor(uid, freshExpenses, freshSettlements)
        require(GroupBalanceCalculator.canLeave(latestBalance)) {
            "You cannot leave yet. Your outstanding balance is ₹${"%.2f".format(abs(latestBalance))}. Settle it first."
        }

        val batch = firestore.batch()
        val eventRef = groupRef.collection("memberEvents").document()
        val updates = mutableMapOf<String, Any>(
            "memberIds" to com.google.firebase.firestore.FieldValue.arrayRemove(uid),
            "memberNames.$uid" to com.google.firebase.firestore.FieldValue.delete(),
            "formerMemberIds" to com.google.firebase.firestore.FieldValue.arrayUnion(uid),
            "lastMembershipEventId" to eventRef.id
        )
        if (ownerUid == uid) {
            require(activeMembers.size > 1) { "Add another member before the owner leaves." }
            require(successorUid in activeIds && successorUid != uid) { "Choose a valid new owner." }
            updates["ownerUid"] = successorUid
        }
        batch.update(groupRef, updates)
        val leavingMemberName = activeMembers.firstOrNull { it.uid == uid }?.name ?: fallbackMemberName
        batch.set(eventRef, mapOf(
            "action" to "left",
            "actorUid" to uid,
            "actorName" to leavingMemberName,
            "targetUid" to uid,
            "targetName" to leavingMemberName,
            "reason" to reason.trim(),
            "createdAt" to System.currentTimeMillis()
        ))
        batch.commit().await()
    }

}
