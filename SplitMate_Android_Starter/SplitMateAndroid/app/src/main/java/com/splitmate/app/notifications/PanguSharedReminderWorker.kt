package com.splitmate.app.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.splitmate.app.Expense
import com.splitmate.app.FirestoreValueParser
import com.splitmate.app.GroupBalanceCalculator
import com.splitmate.app.Settlement
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

class PanguSharedReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        return try {
            val db = FirebaseFirestore.getInstance()
            val prefs = applicationContext.getSharedPreferences("pangu_shared_reminders", Context.MODE_PRIVATE)
            val groups = db.collection("groups").whereArrayContains("memberIds", uid).get().await()
            val now = System.currentTimeMillis()
            for (group in groups.documents) {
                val schedules = group.reference.collection("reminderSchedules")
                    .whereEqualTo("active", true).get().await()
                for (schedule in schedules.documents) {
                    val targetType = schedule.getString("targetType") ?: "group"
                    val targetUid = schedule.getString("targetUid").orEmpty()
                    if (targetType == "individual" && targetUid != uid) continue
                    val dueAt = schedule.getLong("nextDueAt") ?: continue
                    val localDueKey = "next_${group.id}_${schedule.id}"
                    val baseDueKey = "base_${group.id}_${schedule.id}"
                    if (!prefs.contains(baseDueKey) || prefs.getLong(baseDueKey, -1L) != dueAt) {
                        prefs.edit().putLong(baseDueKey, dueAt).remove(localDueKey).apply()
                    }
                    val hasLocalDue = prefs.contains(localDueKey)
                    val localDue = prefs.getLong(localDueKey, dueAt)
                    if (!hasLocalDue && now - dueAt > TimeUnit.MINUTES.toMillis(15)) {
                        val skipped = nextDue(
                            schedule.getString("recurrence") ?: "weekly",
                            dueAt,
                            (schedule.getLong("intervalDays") ?: 7L).toInt(),
                            (schedule.getLong("dayOfMonth") ?: 1L).toInt()
                        )
                        prefs.edit().putLong(localDueKey, skipped).apply()
                        continue
                    }
                    if (now < localDue) continue

                    val expenses = group.reference.collection("expenses").get().await().documents.map { doc ->
                        Expense(
                            id = doc.id,
                            title = doc.getString("title").orEmpty(),
                            amount = doc.getDouble("amount") ?: 0.0,
                            paidBy = doc.getString("paidBy").orEmpty(),
                            paidByName = doc.getString("paidByName").orEmpty(),
                            shares = FirestoreValueParser.toDoubleMap(doc.get("shares")),
                            createdAt = doc.getLong("createdAt") ?: 0L,
                            category = doc.getString("category") ?: "Other"
                        )
                    }
                    val settlements = group.reference.collection("settlements").get().await().documents.map { doc ->
                        Settlement(
                            id = doc.id,
                            fromUid = doc.getString("fromUid").orEmpty(),
                            fromName = doc.getString("fromName").orEmpty(),
                            toUid = doc.getString("toUid").orEmpty(),
                            toName = doc.getString("toName").orEmpty(),
                            amount = doc.getDouble("amount") ?: 0.0,
                            createdAt = doc.getLong("createdAt") ?: 0L,
                            status = doc.getString("status") ?: "confirmed"
                        )
                    }
                    if (GroupBalanceCalculator.balanceFor(uid, expenses, settlements) < -0.01) {
                        PanguLocalNotifications.showPaymentReminder(
                            applicationContext, group.id, "${group.id}:${schedule.id}".hashCode()
                        )
                    }
                    val next = nextDue(schedule.getString("recurrence") ?: "weekly", dueAt,
                        (schedule.getLong("intervalDays") ?: 7L).toInt(),
                        (schedule.getLong("dayOfMonth") ?: 1L).toInt())
                    prefs.edit().putLong(localDueKey, next).apply()
                }
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun nextDue(recurrence: String, dueAt: Long, intervalDays: Int, dayOfMonth: Int): Long {
        if (recurrence == "one_time") return Long.MAX_VALUE
        val zone = ZoneId.systemDefault()
        val due = Instant.ofEpochMilli(dueAt).atZone(zone)
        val next = when (recurrence) {
            "weekly" -> due.plusWeeks(1)
            "every_15_days" -> due.plusDays(15)
            "custom_interval" -> due.plusDays(intervalDays.coerceIn(1, 365).toLong())
            "specific_day" -> {
                val nextMonth = due.toLocalDate().withDayOfMonth(1).plusMonths(1)
                    .withDayOfMonth(dayOfMonth.coerceIn(1, 28))
                nextMonth.atTime(due.toLocalTime()).atZone(zone)
            }
            else -> due.plusWeeks(1)
        }
        return next.toInstant().toEpochMilli()
    }
}

object PanguSharedReminderScheduler {
    private const val UNIQUE_WORK = "pangu_shared_payment_reminder_scan"
    fun ensureScheduled(context: Context) {
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val request = PeriodicWorkRequestBuilder<PanguSharedReminderWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK, ExistingPeriodicWorkPolicy.KEEP, request
        )
    }
}
