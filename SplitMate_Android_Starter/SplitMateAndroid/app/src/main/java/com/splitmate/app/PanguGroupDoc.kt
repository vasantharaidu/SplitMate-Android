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
    val totalSpend: Double = 0.0,
    /** Positive = net creditor; negative = net debtor. */
    val netBalances: Map<String, Double> = emptyMap()
) {
    fun toHashMap(): HashMap<String, Any> = hashMapOf(
        "name" to name, "category" to category,
        "members" to members.map(PanguGroupMember::toMap),
        "totalSpend" to totalSpend, "netBalances" to netBalances
    )

    companion object {
        fun fromDocument(doc: DocumentSnapshot): PanguGroupDoc {
            val memberMaps = doc.get("members") as? List<Map<String, Any>> ?: emptyList()
            val oldIds = doc.get("memberIds") as? List<String> ?: emptyList()
            val oldNames = doc.get("memberNames") as? Map<String, String> ?: emptyMap()
            val mappedMembers = memberMaps.mapNotNull { m ->
                val uid = m["uid"] as? String ?: return@mapNotNull null
                PanguGroupMember(uid, m["name"] as? String ?: "Member",
                    m["avatarUrl"] as? String ?: "", m["upiId"] as? String ?: "")
            }
            val members = mappedMembers.ifEmpty { oldIds.map { PanguGroupMember(it, oldNames[it] ?: "Member") } }
            val rawBalances = doc.get("netBalances") as? Map<String, Number> ?: emptyMap()
            return PanguGroupDoc(
                id = doc.id, name = doc.getString("name") ?: "Group",
                category = doc.getString("category") ?: "General",
                members = members,
                totalSpend = doc.getDouble("totalSpend") ?: 0.0,
                netBalances = rawBalances.mapValues { it.value.toDouble() }
            )
        }
    }
}
