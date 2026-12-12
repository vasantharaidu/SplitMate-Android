package com.splitmate.app.notifications

import android.content.Context
import com.google.firebase.messaging.FirebaseMessaging

/**
 * Maintains this device's subscriptions for the groups visible to the signed-in member.
 * Topic messages must contain generic copy only; topic names are not authorization controls.
 */
object PanguTopicManager {
    private const val PREFS = "pangu_topic_subscriptions"
    private const val KEY_GROUPS = "active_group_ids"

    fun subscribeToGroup(groupId: String) {
        if (groupId.isNotBlank()) FirebaseMessaging.getInstance().subscribeToTopic(topic(groupId))
    }

    fun unsubscribeFromGroup(groupId: String) {
        if (groupId.isNotBlank()) FirebaseMessaging.getInstance().unsubscribeFromTopic(topic(groupId))
    }

    fun syncSubscriptions(context: Context, activeGroupIds: List<String>) {
        val desired = activeGroupIds.filter(String::isNotBlank).toSet()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previous = prefs.getStringSet(KEY_GROUPS, emptySet()).orEmpty().toSet()

        (desired - previous).forEach(::subscribeToGroup)
        (previous - desired).forEach(::unsubscribeFromGroup)
        prefs.edit().putStringSet(KEY_GROUPS, desired).apply()
    }

    private fun topic(groupId: String): String = "group_$groupId"
}
