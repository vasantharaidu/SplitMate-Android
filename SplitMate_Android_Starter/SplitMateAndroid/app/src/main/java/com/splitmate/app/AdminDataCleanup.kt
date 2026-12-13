package com.splitmate.app

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

data class AdminCleanupGroup(val id: String, val name: String)
data class AdminCleanupPreview(val total: Int, val lines: List<String>)
data class AdminCleanupResult(val deleted: Int)
data class AdminCleanupAudit(val id: String, val scope: String, val reason: String, val actorEmail: String, val deleted: Int, val createdAt: String)

class AdminDataCleanup(private val db: FirebaseFirestore) {
    private val pageSize = 400L
    private val groupCollections = listOf("messages", "memberEvents", "expenses", "expenseEvents", "activityEvents", "notificationReads", "reminderSchedules", "settlements")

    // Refresh the Firebase ID token before privileged Firestore work. FirebaseUser.reload()
    // refreshes profile state, but Firestore authorizes requests using the ID-token claims.
    private suspend fun requireAdminSession() {
        val user = FirebaseAuth.getInstance().currentUser
            ?: throw IllegalStateException("Administrator session expired. Sign in again.")
        val token = user.getIdToken(true).await()
        val tokenEmail = token.claims["email"] as? String
        val emailVerified = token.claims["email_verified"] as? Boolean ?: false
        if (!emailVerified || !tokenEmail.equals("vasantharaidu@gmail.com", ignoreCase = true)) {
            throw SecurityException("Admin permission is not present in the refreshed Firebase token. Sign out, verify the admin email, then sign in again.")
        }
    }

    suspend fun loadGroups(): List<AdminCleanupGroup> {
        requireAdminSession()
        return readAll(db.collection("groups")).map { AdminCleanupGroup(it.id, it.getString("name") ?: "Unnamed group") }
    }

    suspend fun loadRecentAudits(): List<AdminCleanupAudit> {
        requireAdminSession()
        return db.collection("adminAuditLogs").orderBy("createdAt", Query.Direction.DESCENDING).limit(10).get().await().documents.map {
            AdminCleanupAudit(
                id = it.id,
                scope = it.getString("scope") ?: "unknown",
                reason = it.getString("reason") ?: "",
                actorEmail = it.getString("actorEmail") ?: "",
                deleted = (it.getLong("deletedCount") ?: 0L).toInt(),
                createdAt = it.getTimestamp("createdAt")?.toDate()?.toString() ?: "Just now"
            )
        }
    }

    suspend fun preview(groupId: String?): AdminCleanupPreview {
        requireAdminSession()
        val counts = linkedMapOf<String, Int>()
        if (groupId == null) {
            val allGroups = readAll(db.collection("groups"))
            counts["Groups"] = allGroups.size
            for (name in groupCollections) {
                var total = 0
                for (group in allGroups) total += count(group.reference.collection(name))
                counts[name] = total
            }
            val invites = db.collection("invites")
            counts["Invites"] = count(invites)
            counts["Invite claims"] = countInviteClaims(invites)
            counts["User profile documents"] = count(db.collection("users"))
        } else {
            val group = db.collection("groups").document(groupId).get().await()
            require(group.exists()) { "The selected group no longer exists." }
            counts["Group document"] = 1
            for (name in groupCollections) counts[name] = count(group.reference.collection(name))
            val invites = db.collection("invites").whereEqualTo("groupId", groupId)
            counts["Invites"] = count(invites)
            counts["Invite claims"] = countInviteClaims(invites)
        }
        val lines = counts.filterValues { it > 0 }.map { "${it.key}: ${it.value}" }
        return AdminCleanupPreview(counts.values.sum(), lines.ifEmpty { listOf("No matching documents found.") })
    }

    suspend fun execute(groupId: String?, reason: String, onProgress: (String) -> Unit): AdminCleanupResult {
        requireAdminSession()
        require(reason.trim().length >= 5) { "A cleanup reason of at least five characters is required." }
        var deleted = 0
        if (groupId == null) {
            val allGroups = readAll(db.collection("groups"))
            for ((index, group) in allGroups.withIndex()) {
                onProgress("Deleting group ${index + 1} of ${allGroups.size}: ${group.getString("name") ?: group.id}")
                deleted += deleteGroup(group)
            }
            onProgress("Deleting all invitations and join claims…")
            deleted += deleteInvites(db.collection("invites"))
            onProgress("Deleting Firestore user profile documents…")
            deleted += deleteQuery(db.collection("users"))
        } else {
            val group = db.collection("groups").document(groupId).get().await()
            require(group.exists()) { "The selected group no longer exists." }
            onProgress("Deleting records for ${group.getString("name") ?: group.id}…")
            deleted += deleteGroup(group)
            onProgress("Deleting invitations for this group…")
            deleted += deleteInvites(db.collection("invites").whereEqualTo("groupId", groupId))
        }
        val user = FirebaseAuth.getInstance().currentUser
            ?: throw IllegalStateException("Administrator session expired. Sign in again.")
        db.collection("adminAuditLogs").document().set(
            mapOf(
                "scope" to if (groupId == null) "system" else "group",
                "groupId" to (groupId ?: ""),
                "reason" to reason.trim(),
                "actorUid" to user.uid,
                "actorEmail" to (user.email ?: ""),
                "deletedCount" to deleted,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        return AdminCleanupResult(deleted)
    }

    private suspend fun deleteGroup(group: DocumentSnapshot): Int {
        var total = 0
        for (name in groupCollections) total += deleteQuery(group.reference.collection(name))
        group.reference.delete().await()
        return total + 1
    }

    private suspend fun deleteInvites(query: Query): Int {
        var total = 0
        for (invite in readAll(query)) {
            total += deleteQuery(invite.reference.collection("claims"))
            invite.reference.delete().await()
            total++
        }
        return total
    }

    private suspend fun countInviteClaims(query: Query): Int {
        var total = 0
        for (invite in readAll(query)) total += count(invite.reference.collection("claims"))
        return total
    }

    private suspend fun count(query: Query): Int = readAll(query).size

    private suspend fun readAll(query: Query): List<DocumentSnapshot> {
        val result = mutableListOf<DocumentSnapshot>()
        var cursor: DocumentSnapshot? = null
        while (true) {
            var page = query.orderBy(FieldPath.documentId()).limit(pageSize)
            if (cursor != null) page = page.startAfter(cursor)
            val snapshot = page.get().await()
            if (snapshot.isEmpty) break
            result.addAll(snapshot.documents)
            cursor = snapshot.documents.last()
            if (snapshot.documents.size.toLong() < pageSize) break
        }
        return result
    }

    private suspend fun deleteQuery(query: Query): Int {
        var total = 0
        while (true) {
            val snapshot = query.orderBy(FieldPath.documentId()).limit(pageSize).get().await()
            if (snapshot.isEmpty) break
            val batch = db.batch()
            snapshot.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            total += snapshot.documents.size
        }
        return total
    }
}
