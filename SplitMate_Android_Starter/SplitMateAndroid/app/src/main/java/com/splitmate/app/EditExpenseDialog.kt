package com.splitmate.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    val dateState = rememberDatePickerState(initialSelectedDateMillis = ExpenseTimestamp.pickerDateMillis(expenseDateMillis))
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

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Edit expense") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("EXPENSE DETAILS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(value = title, onValueChange = onTitleChange, label = { Text("Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = amount, onValueChange = onAmountChange, label = { Text("Total amount (₹)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded = categoryMenu, onExpandedChange = { categoryMenu = it }) {
                    OutlinedTextField(
                        value = category, onValueChange = {}, readOnly = true,
                        label = { Text("Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(categoryMenu) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                        categories.distinct().forEach { item ->
                            DropdownMenuItem(text = { Text(item) }, onClick = { onCategoryChange(item); categoryMenu = false })
                        }
                    }
                }
                Text("Expense date", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { showDatePicker = true }, enabled = !busy, modifier = Modifier.weight(1.1f)) {
                        Text("Date\n${dateFormat.format(Date(expenseDateMillis))}", style = MaterialTheme.typography.labelMedium)
                    }
                    Button(onClick = { showTimePicker = true }, enabled = !busy, modifier = Modifier.weight(0.9f)) {
                        Text("Time\n${timeFormat.format(Date(expenseDateMillis))}", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Text("Paid by", style = MaterialTheme.typography.labelMedium)
                Column {
                    Button(onClick = { payerMenu = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text(memberDisplayName(paidByUid))
                    }
                    DropdownMenu(expanded = payerMenu, onDismissRequest = { payerMenu = false }) {
                        members.forEach { member ->
                            DropdownMenuItem(text = { Text(member.name) }, onClick = { onPayerChange(member.uid); payerMenu = false })
                        }
                    }
                }
                Text("MEMBER SHARES", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                memberIds.forEach { memberUid ->
                    OutlinedTextField(
                        value = shares[memberUid] ?: "",
                        onValueChange = { onShareChange(memberUid, it) },
                        label = { Text(memberDisplayName(memberUid)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Allocated", style = MaterialTheme.typography.bodyMedium)
                    Text("₹${"%.2f".format(totalShares)} / ₹${"%.2f".format(total)}", style = MaterialTheme.typography.titleSmall)
                }
                Text(
                    if (kotlin.math.abs(difference) < 0.01) "Split total matches the expense."
                    else if (difference > 0) "₹${"%.2f".format(difference)} remaining to allocate."
                    else "₹${"%.2f".format(-difference)} over the expense total.",
                    color = if (kotlin.math.abs(difference) < 0.01) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = { TextButton(enabled = !busy && canSave, onClick = { showSaveConfirmation = true }) { Text("Save changes") } },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
    )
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
