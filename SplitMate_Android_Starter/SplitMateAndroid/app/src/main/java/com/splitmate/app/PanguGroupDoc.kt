package com.splitmate.app

import com.google.firebase.firestore.DocumentSnapshot

data class PanguGroupMember(
    val uid: String = "",
    val name: String = "Member",
    val avatarUrl: String = "",
    val upiId: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf("uid" to uid, "name" to name, "avatarUrl" to avatarUrl, "upiId" to upiId)
}

data class PanguGroupDoc(
    val id: String = "",
    val name: String = "",
    val category: String = "General",
    val members: List<PanguGroupMember> = emptyList(),
    val totalSpendPaise: Long = 0L,
    /** Positive = creditor; negative = debtor. Every committed group delta sums to zero. */
    val netBalances: Map<String, Long> = emptyMap(),
    val processedTransactions: Map<String, Boolean> = emptyMap()
) {
    fun toHashMap(): HashMap<String, Any> = hashMapOf(
        "name" to name, "category" to category,
        "members" to members.map(PanguGroupMember::toMap),
        "totalSpendPaise" to totalSpendPaise,
        "netBalances" to netBalances,
        "processedTransactions" to processedTransactions
    )

    companion object {
        fun fromDocument(doc: DocumentSnapshot): PanguGroupDoc {
            val memberMaps = doc.get("members") as? List<Map<String, Any>> ?: emptyList()
            val oldIds = doc.get("memberIds") as? List<String> ?: emptyList()
            val oldNames = doc.get("memberNames") as? Map<String, String> ?: emptyMap()
            val members = memberMaps.mapNotNull { m ->
                val uid = m["uid"] as? String ?: return@mapNotNull null
                PanguGroupMember(uid, m["name"] as? String ?: "Member",
                    m["avatarUrl"] as? String ?: "", m["upiId"] as? String ?: "")
            }.ifEmpty { oldIds.map { PanguGroupMember(it, oldNames[it] ?: "Member") } }
            val balances = (doc.get("netBalances") as? Map<*, *>)?.mapNotNull { (key, value) ->
                if (key is String && value is Number) key to if (value is Double || value is Float) (value.toDouble() * 100.0).toLong() else value.toLong() else null
            }?.toMap() ?: emptyMap()
            val processed = (doc.get("processedTransactions") as? Map<*, *>)?.mapNotNull { (key, value) ->
                if (key is String && value is Boolean) key to value else null
            }?.toMap() ?: emptyMap()
            val spendPaise = doc.getLong("totalSpendPaise")
                ?: ((doc.getDouble("totalSpend") ?: 0.0) * 100.0).toLong()
            return PanguGroupDoc(
                id = doc.id, name = doc.getString("name") ?: "Group",
                category = doc.getString("category") ?: "General", members = members,
                totalSpendPaise = spendPaise, netBalances = balances,
                processedTransactions = processed
            )
        }
    }
}
