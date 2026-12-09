package com.splitmate.app

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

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
                createdAt = document.getLong("createdAt") ?: 0L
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
                actorName = document.getString("actorName") ?: "Member",
                expenseTitle = document.getString("expenseTitle") ?: "Expense",
                amount = document.getDouble("amount") ?: 0.0,
                category = document.getString("category") ?: "Other",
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
                shares = document.get("shares") as? Map<String, Double> ?: emptyMap(),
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
                createdAt = document.getLong("createdAt") ?: 0L
            )
        }

        return GroupData(
            categories = categories,
            formerMembers = formerMembers,
            memberEvents = memberEvents,
            expenseEvents = expenseEvents,
            expenses = expenses,
            settlements = settlements
        )
    }
}
