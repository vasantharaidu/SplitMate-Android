package com.splitmate.app.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.splitmate.app.Expense
import com.splitmate.app.FirestoreValueParser
import com.splitmate.app.GroupBalanceCalculator
import com.splitmate.app.Settlement
import kotlinx.coroutines.tasks.await
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Free per-device reminder worker. It only reminds the signed-in user about their own
 * outstanding balance; it never exposes another member's amount on this device.
 *
 * WorkManager is not an exact-alarm API. Android may defer execution during Doze or
 * battery restrictions, so notifications are best-effort around the configured time.
 */
class PanguPaymentReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid.isNullOrBlank()) {
            PanguReminderScheduler.enqueueNext(applicationContext)
            return Result.success()
        }

        return try {
            val firestore = FirebaseFirestore.getInstance()
            val groups = firestore.collection("groups")
                .whereArrayContains("memberIds", uid)
                .get()
                .await()
            val reminderWindow = inputData.getString(KEY_WINDOW).orEmpty()
            groups.documents.forEach { group ->
                val expenses = group.reference.collection("expenses").get().await().documents.map { doc ->
                    Expense(
                        id = doc.id,
                        amount = doc.getDouble("amount") ?: 0.0,
                        paidBy = doc.getString("paidBy").orEmpty(),
                        shares = FirestoreValueParser.toDoubleMap(doc.get("shares"))
                    )
                }
                val settlements = group.reference.collection("settlements").get().await().documents.map { doc ->
                    Settlement(
                        id = doc.id,
                        fromUid = doc.getString("fromUid").orEmpty(),
                        toUid = doc.getString("toUid").orEmpty(),
                        amount = doc.getDouble("amount") ?: 0.0,
                        status = doc.getString("status") ?: "confirmed"
                    )
                }
                val balance = GroupBalanceCalculator.balanceFor(uid, expenses, settlements)
                if (balance < -0.01) {
                    val notificationId = "${group.id}:$reminderWindow".hashCode()
                    PanguLocalNotifications.showPaymentReminder(applicationContext, group.id, notificationId)
                }
            }
            PanguReminderScheduler.enqueueNext(applicationContext)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val KEY_WINDOW = "reminder_window"
    }
}

object PanguReminderScheduler {
    private const val UNIQUE_WORK = "pangu_monthly_payment_reminder"

    /** Call after sign-in and whenever the app starts for an authenticated user. */
    fun ensureScheduled(context: Context) {
        enqueue(context, replace = true)
    }

    internal fun enqueueNext(context: Context) {
        enqueue(context, replace = false)
    }

    private fun enqueue(context: Context, replace: Boolean) {
        val now = ZonedDateTime.now()
        val due = PanguReminderSchedule.nextReminderAfter(now)
        val delayMillis = (due.toInstant().toEpochMilli() - System.currentTimeMillis()).coerceAtLeast(1_000L)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<PanguPaymentReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .setInputData(Data.Builder().putString(PanguPaymentReminderWorker.KEY_WINDOW, due.toString()).build())
            .addTag(UNIQUE_WORK)
            .build()
        val policy = if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.APPEND_OR_REPLACE
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_WORK, policy, request)
    }
}
