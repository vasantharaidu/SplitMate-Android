package com.splitmate.app.notifications

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

data class PaymentReminderSchedule(
    val id: String = "",
    val createdBy: String = "",
    val targetType: String = "group",
    val targetUid: String = "",
    val recurrence: String = "weekly",
    val intervalDays: Int = 7,
    val dayOfMonth: Int = 1,
    val hour: Int = 9,
    val minute: Int = 0,
    val nextDueAt: Long = 0L,
    val active: Boolean = true,
    val createdAt: Long = 0L
)

class PaymentReminderRepository(private val db: FirebaseFirestore) {
    private fun schedules(groupId: String) = db.collection("groups").document(groupId)
        .collection("reminderSchedules")

    suspend fun list(groupId: String): List<PaymentReminderSchedule> =
        schedules(groupId).get().await().documents.mapNotNull { d ->
            runCatching {
                PaymentReminderSchedule(
                    id = d.id,
                    createdBy = d.getString("createdBy").orEmpty(),
                    targetType = d.getString("targetType") ?: "group",
                    targetUid = d.getString("targetUid").orEmpty(),
                    recurrence = d.getString("recurrence") ?: "weekly",
                    intervalDays = (d.getLong("intervalDays") ?: 7L).toInt(),
                    dayOfMonth = (d.getLong("dayOfMonth") ?: 1L).toInt(),
                    hour = (d.getLong("hour") ?: 9L).toInt(),
                    minute = (d.getLong("minute") ?: 0L).toInt(),
                    nextDueAt = d.getLong("nextDueAt") ?: 0L,
                    active = d.getBoolean("active") ?: true,
                    createdAt = d.getLong("createdAt") ?: 0L
                )
            }.getOrNull()
        }.sortedBy { it.nextDueAt }

    suspend fun create(groupId: String, schedule: PaymentReminderSchedule): String {
        require(schedule.createdBy.isNotBlank())
        require(schedule.intervalDays in 1..365)
        require(schedule.hour in 0..23 && schedule.minute in 0..59)
        require(schedule.targetType == "group" || schedule.targetUid.isNotBlank())
        val ref = schedules(groupId).document()
        val now = System.currentTimeMillis()
        ref.set(mapOf(
            "createdBy" to schedule.createdBy,
            "targetType" to schedule.targetType,
            "targetUid" to schedule.targetUid,
            "recurrence" to schedule.recurrence,
            "intervalDays" to schedule.intervalDays,
            "dayOfMonth" to schedule.dayOfMonth.coerceIn(1, 28),
            "hour" to schedule.hour,
            "minute" to schedule.minute,
            "nextDueAt" to schedule.nextDueAt,
            "active" to true,
            "createdAt" to now
        )).await()
        return ref.id
    }

    suspend fun update(groupId: String, scheduleId: String, schedule: PaymentReminderSchedule) {
        require(schedule.intervalDays in 1..365)
        require(schedule.hour in 0..23 && schedule.minute in 0..59)
        schedules(groupId).document(scheduleId).update(mapOf(
            "targetType" to schedule.targetType,
            "targetUid" to schedule.targetUid,
            "recurrence" to schedule.recurrence,
            "intervalDays" to schedule.intervalDays,
            "dayOfMonth" to schedule.dayOfMonth.coerceIn(1, 28),
            "hour" to schedule.hour,
            "minute" to schedule.minute,
            "nextDueAt" to schedule.nextDueAt
        )).await()
    }

    suspend fun setActive(groupId: String, scheduleId: String, active: Boolean) {
        schedules(groupId).document(scheduleId).update("active", active).await()
    }

    suspend fun delete(groupId: String, scheduleId: String) {
        schedules(groupId).document(scheduleId).delete().await()
    }
}
