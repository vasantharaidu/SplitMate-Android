package com.splitmate.app.notifications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestore
import com.splitmate.app.Friend
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentReminderSection(
    groupId: String,
    currentUid: String,
    members: List<Friend>,
    onMessage: (String) -> Unit
) {
    val repository = remember { PaymentReminderRepository(FirebaseFirestore.getInstance()) }
    val scope = rememberCoroutineScope()
    var schedules by remember(groupId) { mutableStateOf(emptyList<PaymentReminderSchedule>()) }
    var showEditor by remember { mutableStateOf(false) }
    var targetType by remember { mutableStateOf("group") }
    var targetUid by remember { mutableStateOf(members.firstOrNull()?.uid.orEmpty()) }
    var recurrence by remember { mutableStateOf("weekly") }
    var intervalText by remember { mutableStateOf("7") }
    var dayText by remember { mutableStateOf("1") }
    var hourText by remember { mutableStateOf("9") }
    var minuteText by remember { mutableStateOf("0") }
    var targetExpanded by remember { mutableStateOf(false) }
    var recurrenceExpanded by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }

    suspend fun reload() { schedules = repository.list(groupId) }
    LaunchedEffect(groupId) { runCatching { reload() }.onFailure { onMessage("Could not load reminders: ${it.localizedMessage}") } }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Payment reminders", style = MaterialTheme.typography.titleLarge)
        Text("Schedules sync with this group. Each member receives only their own balance reminder, on their own device.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = { showEditor = true }, modifier = Modifier.fillMaxWidth()) { Text("Schedule a reminder") }
        if (schedules.isEmpty()) {
            Text("No schedules yet. Create a weekly, 15-day, custom or calendar-day reminder.", style = MaterialTheme.typography.bodyMedium)
        } else {
            schedules.forEach { item ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "${if (item.targetType == "group") "All members with balances" else members.firstOrNull { it.uid == item.targetUid }?.name ?: "Selected member"} · ${item.recurrence.replace('_', ' ')}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text("Next: ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(item.nextDueAt))}", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (item.createdBy == currentUid) {
                                OutlinedButton(onClick = {
                                    editingId = item.id
                                    targetType = item.targetType
                                    targetUid = item.targetUid.ifBlank { members.firstOrNull()?.uid.orEmpty() }
                                    recurrence = item.recurrence
                                    intervalText = item.intervalDays.toString()
                                    dayText = item.dayOfMonth.toString()
                                    hourText = item.hour.toString()
                                    minuteText = item.minute.toString()
                                    showEditor = true
                                }) { Text("Edit") }
                                OutlinedButton(onClick = {
                                    scope.launch { runCatching { repository.setActive(groupId, item.id, !item.active); reload() }.onFailure { onMessage("Update failed: ${it.localizedMessage}") } }
                                }) { Text(if (item.active) "Pause" else "Resume") }
                                OutlinedButton(onClick = {
                                    scope.launch { runCatching { repository.delete(groupId, item.id); reload() }.onFailure { onMessage("Cancel failed: ${it.localizedMessage}") } }
                                }) { Text("Cancel") }
                            }
                            Text(if (item.active) "Active" else "Paused", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        AlertDialog(
            onDismissRequest = { if (!saving) { showEditor = false; editingId = null } },
            title = { Text("Schedule payment reminder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExposedDropdownMenuBox(expanded = targetExpanded, onExpandedChange = { targetExpanded = it }) {
                        OutlinedTextField(
                            value = if (targetType == "group") "All members with outstanding balances" else members.firstOrNull { it.uid == targetUid }?.name ?: "Choose member",
                            onValueChange = {}, readOnly = true, label = { Text("Reminder target") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(targetExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = targetExpanded, onDismissRequest = { targetExpanded = false }) {
                            DropdownMenuItem(text = { Text("All members with outstanding balances") }, onClick = { targetType = "group"; targetUid = ""; targetExpanded = false })
                            members.forEach { member -> DropdownMenuItem(text = { Text(member.name) }, onClick = { targetType = "individual"; targetUid = member.uid; targetExpanded = false }) }
                        }
                    }
                    ExposedDropdownMenuBox(expanded = recurrenceExpanded, onExpandedChange = { recurrenceExpanded = it }) {
                        OutlinedTextField(
                            value = recurrence.replace('_', ' ').replaceFirstChar { it.uppercase() },
                            onValueChange = {}, readOnly = true, label = { Text("Repeat") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(recurrenceExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = recurrenceExpanded, onDismissRequest = { recurrenceExpanded = false }) {
                            listOf("weekly", "every_15_days", "custom_interval", "specific_day", "one_time").forEach { option ->
                                DropdownMenuItem(text = { Text(option.replace('_', ' ').replaceFirstChar { it.uppercase() }) }, onClick = { recurrence = option; recurrenceExpanded = false })
                            }
                        }
                    }
                    if (recurrence == "custom_interval" || recurrence == "one_time") {
                        OutlinedTextField(value = intervalText, onValueChange = { intervalText = it.filter(Char::isDigit).take(3) }, label = { Text(if (recurrence == "one_time") "Days from today" else "Repeat every (days)") }, modifier = Modifier.fillMaxWidth())
                    }
                    if (recurrence == "specific_day") {
                        OutlinedTextField(value = dayText, onValueChange = { dayText = it.filter(Char::isDigit).take(2) }, label = { Text("Day of each month (1–28)") }, modifier = Modifier.fillMaxWidth())
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = hourText, onValueChange = { hourText = it.filter(Char::isDigit).take(2) }, label = { Text("Hour (0–23)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = minuteText, onValueChange = { minuteText = it.filter(Char::isDigit).take(2) }, label = { Text("Minute (0–59)") }, modifier = Modifier.weight(1f))
                    }
                    Text("Uses each member's local device time. Android may delay notifications due to battery restrictions.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(enabled = !saving, onClick = {
                    val interval = intervalText.toIntOrNull() ?: 0
                    val day = dayText.toIntOrNull() ?: 0
                    val hour = hourText.toIntOrNull() ?: -1
                    val minute = minuteText.toIntOrNull() ?: -1
                    if ((recurrence == "custom_interval" || recurrence == "one_time") && interval !in 1..365) { onMessage("Enter an interval from 1 to 365 days."); return@Button }
                    if (recurrence == "specific_day" && day !in 1..28) { onMessage("Choose a calendar day from 1 to 28."); return@Button }
                    if (hour !in 0..23 || minute !in 0..59) { onMessage("Enter a valid 24-hour time."); return@Button }
                    saving = true
                    scope.launch {
                        try {
                            val zone = ZoneId.systemDefault()
                            val now = LocalDateTime.now(zone)
                            val next = when (recurrence) {
                                "weekly" -> now.plusDays(7)
                                "every_15_days" -> now.plusDays(15)
                                "custom_interval", "one_time" -> now.plusDays(interval.toLong())
                                "specific_day" -> {
                                    var candidate = now.withDayOfMonth(day).withHour(hour).withMinute(minute).withSecond(0).withNano(0)
                                    if (!candidate.isAfter(now)) candidate = candidate.plusMonths(1).withDayOfMonth(day)
                                    candidate
                                }
                                else -> now.plusDays(7)
                            }.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
                            val schedule = PaymentReminderSchedule(
                                createdBy = currentUid, targetType = targetType, targetUid = targetUid,
                                recurrence = recurrence, intervalDays = if (recurrence == "weekly") 7 else if (recurrence == "every_15_days") 15 else interval.coerceAtLeast(1),
                                dayOfMonth = day.coerceIn(1, 28), hour = hour, minute = minute,
                                nextDueAt = next.atZone(zone).toInstant().toEpochMilli()
                            )
                            val existingId = editingId
                            if (existingId == null) repository.create(groupId, schedule)
                            else repository.update(groupId, existingId, schedule)
                            reload()
                            editingId = null
                            showEditor = false
                            onMessage("Reminder schedule saved.")
                        } catch (e: Exception) { onMessage("Could not save schedule: ${e.localizedMessage}") }
                        finally { saving = false }
                    }
                }) { Text(if (saving) "Saving…" else "Save schedule") }
            },
            dismissButton = { OutlinedButton(onClick = { showEditor = false; editingId = null }, enabled = !saving) { Text("Cancel") } }
        )
    }
}
