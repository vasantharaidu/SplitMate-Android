package com.splitmate.app

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class PanguLearningLesson(
    val title: String,
    val what: String,
    val whenToUse: String,
    val example: String,
    val feature: String
)

@Composable
fun PanguLearningCenter(
    userId: String,
    onOpenFeature: (String) -> Unit,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("pangu_preferences", Context.MODE_PRIVATE)
    }
    val lessons = remember {
        listOf(
            PanguLearningLesson("Home", "Your shared-money overview: active groups, spending and your net position.", "Start here whenever you open Pangu to see what needs attention.", "A quick glance shows your groups and whether you owe or are owed.", "Home"),
            PanguLearningLesson("Groups", "A group is a shared space for a trip, home, event or recurring plan.", "Create a group for a new shared activity, or join one using the invite code from its organiser.", "Create “Goa trip”, then invite everyone who shares costs.", "Groups"),
            PanguLearningLesson("Expenses", "An expense records its title, amount, payer, participants and split method.", "Add an expense whenever someone pays for something shared. Choose equal or custom shares.", "If one person pays ₹1,200 for four people equally, Pangu records each share as ₹300.", "Expenses"),
            PanguLearningLesson("Settle up", "This area shows who should pay whom and records payment reports.", "Use it when someone pays back a member, including a payment made outside Pangu.", "A reported outside payment stays awaiting confirmation until its receiver confirms. Only then does it change balances.", "Settle up"),
            PanguLearningLesson("Reminders", "Schedules can remind all members with outstanding balances or one selected member.", "Use weekly, 15-day, custom-interval, calendar-day or one-time reminders when a group needs follow-up.", "Open a group, then Activity → Reminders to create or manage a schedule. Each recipient needs Pangu installed; Android may delay background reminders.", "Reminders"),
            PanguLearningLesson("Chat", "Group chat keeps messages and payment conversations alongside the group.", "Use it to coordinate plans, discuss expenses or send a payment request.", "A member can discuss a shared bill and open the related settlement flow.", "Chat"),
            PanguLearningLesson("Charts & reports", "Charts summarise spending patterns and group costs.", "Use them to review where the group spent money or prepare a report.", "Compare food, travel and accommodation totals after a trip.", "Charts"),
            PanguLearningLesson("Settings & Help", "Manage your profile, theme, app updates, diagnostics and support.", "Visit Settings when you want to personalise Pangu, check for updates or replay this training.", "Open Help → Learn Pangu again whenever you need a refresher.", "Settings")
        )
    }
    val checklistItems = remember {
        listOf(
            "Choose your display name",
            "Allow notifications when prompted",
            "Create a group or join with an invite code",
            "Add your first shared expense",
            "Review balances and learn receiver confirmation",
            "Set a reminder if your group needs follow-up"
        )
    }
    var expandedLesson by remember { mutableStateOf("Home") }
    var understood by remember(userId) {
        mutableStateOf(preferences.getStringSet("pangu_learning_lessons_$userId", emptySet())?.toSet() ?: emptySet())
    }
    var checklist by remember(userId) {
        mutableStateOf(preferences.getStringSet("pangu_learning_checklist_$userId", emptySet())?.toSet() ?: emptySet())
    }
    val understoodCount = understood.size.coerceAtMost(lessons.size)

    Dialog(
        onDismissRequest = onFinish,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.96f).padding(horizontal = 8.dp, vertical = 8.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 8.dp
        ) {
            Column(Modifier.fillMaxSize()) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("WELCOME TO PANGU", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("Know what to do, and when.", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("A quick, practical tour to help you get ready. Open any lesson, see an example and jump straight to that feature.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("$understoodCount of ${lessons.size} lessons explored", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Your getting-started checklist", style = MaterialTheme.typography.titleMedium)
                            Text("Tick these off as you set up. You can return to this checklist later.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            checklistItems.forEach { item ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = item in checklist,
                                        onCheckedChange = { checked ->
                                            checklist = if (checked) checklist + item else checklist - item
                                            preferences.edit().putStringSet("pangu_learning_checklist_$userId", checklist).apply()
                                        }
                                    )
                                    Text(item, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                    lessons.forEach { lesson ->
                        val expanded = expandedLesson == lesson.title
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(lesson.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        Text(if (lesson.title in understood) "Lesson explored" else "Tap to learn more", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick = { expandedLesson = if (expanded) "" else lesson.title }) {
                                        Text(if (expanded) "Close" else "Learn")
                                    }
                                }
                                if (expanded) {
                                    Text("WHAT IT DOES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    Text(lesson.what, style = MaterialTheme.typography.bodyMedium)
                                    Text("WHEN TO USE IT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    Text(lesson.whenToUse, style = MaterialTheme.typography.bodyMedium)
                                    Text("EXAMPLE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    Text(lesson.example, style = MaterialTheme.typography.bodyMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedButton(onClick = {
                                            understood = understood + lesson.title
                                            preferences.edit().putStringSet("pangu_learning_lessons_$userId", understood).apply()
                                            onOpenFeature(lesson.feature)
                                        }) { Text("Open ${lesson.feature}") }
                                        TextButton(onClick = {
                                            understood = understood + lesson.title
                                            preferences.edit().putStringSet("pangu_learning_lessons_$userId", understood).apply()
                                        }) { Text("Mark understood") }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Surface(shadowElevation = 4.dp, color = MaterialTheme.colorScheme.surface) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onFinish) { Text("Skip for now") }
                        Spacer(Modifier.weight(1f))
                        Button(onClick = onFinish) { Text("Finish and start using Pangu") }
                    }
                }
            }
        }
    }
}
