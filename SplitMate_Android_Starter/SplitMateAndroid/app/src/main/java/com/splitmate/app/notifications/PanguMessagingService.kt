package com.splitmate.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.splitmate.app.MainActivity
import com.splitmate.app.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class PanguMessagingService : FirebaseMessagingService() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        getSharedPreferences("pangu_prefs", Context.MODE_PRIVATE)
            .edit().putString("fcm_token", token).apply()

        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (!uid.isNullOrBlank()) {
            FirebaseFirestore.getInstance().collection("users").document(uid)
                .set(mapOf("fcm_token" to token), SetOptions.merge())
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val groupId = data["groupId"].orEmpty()
        if (groupId.isBlank()) return

        // Topic payloads are deliberately generic: never render names, amounts, or payment details.
        val type = data["type"].orEmpty().uppercase()
        val (title, body) = when (type) {
            "NEW_MESSAGE" -> "Pangu • Group chat" to "There is a new message in your group."
            "NEW_EXPENSE" -> "Pangu • Group expense" to "A new expense was added to your group."
            "SETTLEMENT_DONE" -> "Pangu • Settlement update" to "A settlement status was updated in your group."
            else -> "Pangu • Group update" to "There is a new update in your group."
        }
        showNotification(title, body, groupId)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Group Splits & Chat",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Group chat, expense, and settlement activity"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun showNotification(title: String, body: String, groupId: String) {
        createNotificationChannel()
        val tapIntent = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("pangu://group/$groupId")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            groupId.hashCode(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.pangu_logo)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        getSystemService(NotificationManager::class.java)
            .notify((groupId + System.currentTimeMillis()).hashCode(), notification)
    }

    companion object {
        const val CHANNEL_ID = "pangu_group_alerts"
    }
}
