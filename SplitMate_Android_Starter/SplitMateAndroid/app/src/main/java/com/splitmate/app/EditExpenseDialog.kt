package com.splitmate.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Surface
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.splitmate.app.ui.components.GlassCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditExpenseDialog(
    expense: Expense,
    members: List<Friend>,
    categories: List<String>,
    title: String,
    amount: String,
    category: String,
    shares: Map<String, String>,
    paidByUid: String,
    expenseDateMillis: Long,
    busy: Boolean,
    canSave: Boolean,
    memberDisplayName: (String) -> String,
    onTitleChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onShareChange: (String, String) -> Unit,
    onPayerChange: (String) -> Unit,
    onDateChange: (Long) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    var payerMenu by remember { mutableStateOf(false) }
    var categoryMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showSaveConfirmation by remember { mutableStateOf(false) }
    val localTime = remember(expenseDateMillis) { ExpenseTimestamp.localTime(expenseDateMillis) }
    val dateState = key(expenseDateMillis) {
        rememberDatePickerState(initialSelectedDateMillis = ExpenseTimestamp.pickerDateMillis(expenseDateMillis))
    }
    val timeState = key(expenseDateMillis) { rememberTimePickerState(
        initialHour = localTime.hour,
        initialMinute = localTime.minute,
        is24Hour = android.text.format.DateFormat.is24HourFormat(androidx.compose.ui.platform.LocalContext.current)
    ) }
    val totalShares = shares.values.sumOf { it.toDoubleOrNull() ?: 0.0 }
    val total = amount.toDoubleOrNull() ?: 0.0
    val difference = total - totalShares
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val memberIds = (members.map { it.uid } + expense.shares.keys).distinct()

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.96f),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Edit expense", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Update details and member shares", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(enabled = !busy, onClick = onDismiss) { Text("Close") }
                }
                HorizontalDivider()
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(18.dp),
                    tintColor = MaterialTheme.colorScheme.primary
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("EDITING RECORDED EXPENSE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(expense.title.ifBlank { "Untitled expense" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "₹${String.format(Locale.getDefault(), "%.2f", expense.amount)}  ·  ${dateFormat.format(Date(expense.createdAt))}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text("Update the details below. Everyone in the group will see the revised expense and activity history.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = MaterialTheme.shapes.large) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("EXPENSE DETAILS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)

                        OutlinedTextField(
                            value = title,
                            onValueChange = onTitleChange,
                            label = { Text("Expense description") },
                            placeholder = { Text("What was this expense for?") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { showDatePicker = true }, enabled = !busy, modifier = Modifier.weight(1.1f), contentPadding = PaddingValues(8.dp)) {
                                Text("Date\n    ${dateFormat.format(Date(expenseDateMillis))}", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(onClick = { showTimePicker = true }, enabled = !busy, modifier = Modifier.weight(0.9f), contentPadding = PaddingValues(8.dp)) {
                                Text("Time\n    ${timeFormat.format(Date(expenseDateMillis))}", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        ExposedDropdownMenuBox(expanded = categoryMenu, onExpandedChange = { categoryMenu = it }) {
                            OutlinedTextField(value = category, onValueChange = {}, readOnly = true, label = { Text("Category") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(categoryMenu) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                                categories.distinct().forEach { item -> DropdownMenuItem(text = { Text(item) }, onClick = { onCategoryChange(item); categoryMenu = false }) }
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                    shape = MaterialTheme.shapes.extraLarge
                ) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("AMOUNT", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        OutlinedTextField(
                            value = amount,
                            onValueChange = { value -> if (value.isEmpty() || (value.count { it == '.' } <= 1 && value.all { it.isDigit() || it == '.' } && (!value.contains('.') || value.substringAfter('.').length <= 2))) onAmountChange(value) },
                            label = { Text("Amount") },
                            prefix = { Text("₹", style = MaterialTheme.typography.headlineMedium) },
                            textStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Enter the full amount paid", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = MaterialTheme.shapes.large) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("PAYMENT", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text("Who paid?", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        ExposedDropdownMenuBox(expanded = payerMenu, onExpandedChange = { payerMenu = it }) {
                            OutlinedTextField(value = memberDisplayName(paidByUid), onValueChange = {}, readOnly = true, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(payerMenu) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded = payerMenu, onDismissRequest = { payerMenu = false }) {
                                members.forEach { member -> DropdownMenuItem(text = { Text(member.name) }, onClick = { onPayerChange(member.uid); payerMenu = false }) }
                            }
                        }
                    }
                }
                HybridSplitBreakdown(
                    members = memberIds.map { memberUid ->
                        members.firstOrNull { it.uid == memberUid }
                            ?: Friend(memberUid, memberDisplayName(memberUid))
                    },
                    totalAmountText = amount,
                    initialAmounts = shares,
                    lockInitialAmounts = true,
                    onAllocationsChanged = { allocations, _ ->
                        allocations.forEach { (memberUid, value) ->
                            if (shares[memberUid] != value) onShareChange(memberUid, value)
                        }
                    }
                )
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !busy,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Cancel") }
                    Button(
                        enabled = !busy && canSave,
                        onClick = { showSaveConfirmation = true },
                        modifier = Modifier.weight(1.35f).heightIn(min = 48.dp)
                    ) { Text("Save changes") }
                }
            }
        }
    }
    if (showSaveConfirmation) {
        AlertDialog(
            onDismissRequest = { if (!busy) showSaveConfirmation = false },
            title = { Text("Confirm expense changes") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title.trim(), style = MaterialTheme.typography.titleMedium)
                    Text("₹" + "%.2f".format(amount.toDoubleOrNull() ?: 0.0))
                    Text("Paid by " + memberDisplayName(paidByUid) + " · " + category)
                    Text("The updated split and expense history will be visible to all group members.")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && canSave,
                    onClick = { showSaveConfirmation = false; onSave() }
                ) { Text("Confirm changes") }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { showSaveConfirmation = false }) { Text("Review") }
            }
        )
    }
    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = { dateState.selectedDateMillis?.let { selected ->
                        onDateChange(ExpenseTimestamp.withPickerDate(expenseDateMillis, selected))
                    }; showDatePicker = false }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = dateState) }
    }
    if (showTimePicker) {
        AlertDialog(
            onDismissRequest = { if (!busy) showTimePicker = false },
            title = { Text("Expense time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    onDateChange(ExpenseTimestamp.withTime(expenseDateMillis, timeState.hour, timeState.minute))
                    showTimePicker = false
                }) { Text("Confirm time") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { showTimePicker = false }) { Text("Cancel") } }
        )
    }
}
