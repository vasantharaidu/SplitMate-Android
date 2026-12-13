package com.splitmate.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale

private data class PanguFaqItem(val id: String, val topic: String, val question: String, val answer: String)

private val PANGU_FAQS = listOf(
    PanguFaqItem("create_join", "Groups", "How do I create or join a group?", "Open Groups and choose Create group to start a trip, home or event group. To join, use the invite link or enter the group's invite code. Your group members and shared activity are shown together."),
    PanguFaqItem("add_expense", "Expenses", "How do I add a shared expense?", "Open a group, choose Expenses and tap Add expense. Enter the title and amount, choose who paid, select the members sharing it, and save. The expense is recorded in that group's activity."),
    PanguFaqItem("split_modes", "Expenses", "Can I split an expense unequally?", "Yes. Choose the custom split option in the expense form and enter each member's share. Check that the shares add up to the full expense amount before saving."),
    PanguFaqItem("balances", "Settlements", "How are balances calculated?", "Pangu calculates each member's net position from the group's recorded expenses and confirmed settlements. The group balance and suggested payments help show who owes whom."),
    PanguFaqItem("settle", "Settlements", "How do I settle up?", "Open the group and go to Settle up. Review the suggested payer and receiver, then record the settlement in Pangu. A UPI payment intent by itself is not proof that money was received."),
    PanguFaqItem("reminders", "Reminders", "Can I schedule payment reminders for one person or the whole group?", "Open a group's Activity and choose Reminders. You can create a reminder for one member or all members with outstanding balances, choose a recurring interval or a specific calendar day, and edit, pause or cancel schedules you created."),
    PanguFaqItem("reminder_delivery", "Reminders", "Are scheduled reminders guaranteed to arrive at an exact time?", "No. Pangu uses on-device background scheduling for shared reminders. Each recipient needs Pangu installed and signed in; Android battery controls, Doze mode and network availability can delay delivery. Treat reminders as helpful prompts, not guaranteed alarms."),
    PanguFaqItem("reports", "Reports", "Where can I see spending reports?", "Open Charts from the app navigation to review group spending and available category or member summaries. Reports are based on expenses recorded in Pangu."),
    PanguFaqItem("themes", "Themes", "How do I change the look and layout of Pangu?", "Open Settings and choose Themes. Select a theme to preview its colours, typography and layout, then use Apply this theme on that selected theme. You can also customise motion, reminder wording and other experience settings."),
    PanguFaqItem("sync", "Account & data", "Will my groups and expenses sync?", "When you sign in, Pangu stores group data in Firebase so your group activity can be shared with its members. Keep your account secured and use the same sign-in method when returning to your groups.")
)

@Composable
fun PanguFaqSection(onOpenLearning: () -> Unit, onContactSupport: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("All") }
    var expandedId by remember { mutableStateOf<String?>(PANGU_FAQS.first().id) }
    val topics = listOf("All", "Groups", "Expenses", "Settlements", "Reminders", "Reports", "Themes", "Account & data")
    val filtered = remember(query, topic) {
        PANGU_FAQS.filter { faq ->
            val q = query.trim().lowercase(Locale.ROOT)
            (topic == "All" || faq.topic == topic) &&
                (q.isBlank() || faq.question.lowercase(Locale.ROOT).contains(q) ||
                    faq.answer.lowercase(Locale.ROOT).contains(q) || faq.topic.lowercase(Locale.ROOT).contains(q))
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
            singleLine = true, label = { Text("Search questions") },
            placeholder = { Text("Try “split”, “reminder” or “balance”") }
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            topics.forEach { item ->
                FilterChip(selected = topic == item, onClick = { topic = item }, label = { Text(item) })
            }
        }
        if (filtered.isEmpty()) {
            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Text("No matching questions. Try another keyword or contact support.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            filtered.forEach { faq ->
                val expanded = expandedId == faq.id
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable { expandedId = if (expanded) null else faq.id },
                    shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(faq.topic.uppercase(Locale.ROOT), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(faq.question, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        AnimatedVisibility(visible = expanded) {
                            Text(faq.answer, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(if (expanded) "Show less" else "Read answer", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        androidx.compose.material3.Button(onClick = onOpenLearning, modifier = Modifier.fillMaxWidth()) { Text("Open interactive Pangu training") }
        androidx.compose.material3.OutlinedButton(onClick = onContactSupport, modifier = Modifier.fillMaxWidth()) { Text("Contact Pangu support") }
    }
}
