package com.splitmate.app

/**
 * Domain models retained with their existing Firestore-compatible fields.
 * Keep schema changes separate from this structural extraction.
 */
data class Friend(val uid: String = "", val name: String = "")

data class Expense(
    val id: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val paidBy: String = "",
    val paidByName: String = "",
    val shares: Map<String, Double> = emptyMap(),
    val createdAt: Long = System.currentTimeMillis(),
    val category: String = "Other"
)

data class Group(
    val id: String = "",
    val name: String = "",
    val inviteCode: String = "",
    val members: List<Friend> = emptyList(),
    val ownerUid: String = ""
)

data class Settlement(
    val id: String = "",
    val fromUid: String = "",
    val fromName: String = "",
    val toUid: String = "",
    val toName: String = "",
    val amount: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis(),
    val status: String = "confirmed",
    val requestedByUid: String = "",
    val confirmedAt: Long = 0L,
    val confirmedByUid: String = "",
    val confirmationMode: String = "",
    val statusWasMissing: Boolean = false
)

data class SettlementSuggestion(
    val from: Friend,
    val to: Friend,
    val amount: Double
)

data class MemberEvent(
    val id: String = "",
    val action: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val targetUid: String = "",
    val targetName: String = "",
    val createdAt: Long = 0L,
    val reason: String = ""
)

data class ExpenseEvent(
    val id: String = "",
    val action: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val expenseId: String = "",
    val expenseTitle: String = "",
    val amount: Double = 0.0,
    val category: String = "Other",
    val createdAt: Long = 0L,
    val reason: String = "",
    val before: Map<String, Any> = emptyMap(),
    val after: Map<String, Any> = emptyMap()
)


data class CustomActivityEvent(
    val id: String = "",
    val actorName: String = "Member",
    val note: String = "",
    val createdAt: Long = 0L
)
