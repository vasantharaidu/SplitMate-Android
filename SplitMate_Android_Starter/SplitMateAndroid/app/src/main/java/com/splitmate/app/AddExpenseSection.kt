package com.splitmate.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.splitmate.app.ui.components.GlassCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun isValidDecimalInput(value: String): Boolean {
    if (value.isEmpty()) return true
    if (value.count { it == '.' } > 1) return false
    if (!value.all { it.isDigit() || it == '.' }) return false
    return !value.contains('.') || value.substringAfter('.').length <= 2
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExpenseSection(
    group: Group,
    currentUid: String,
    categories: List<String>,
    title: String,
    amountText: String,
    category: String,
    payerId: String,
    payerName: String,
    splitMode: String,
    customMode: String,
    customShares: Map<String, String>,
    selectedMemberIds: Set<String>,
    expenseDateMillis: Long,
    entered: Double,
    expected: Double,
    busy: Boolean,
    canSubmit: Boolean,
    onTitleChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onPayerSelected: (Friend) -> Unit,
    onPayerInitialized: (Friend) -> Unit,
    onSplitModeChange: (String) -> Unit,
    onCustomModeChange: (String) -> Unit,
    onCustomShareChange: (String, String) -> Unit,
    onMemberToggle: (String, Boolean) -> Unit,
    onExpenseDateChange: (Long) -> Unit,
    onSubmit: () -> Unit
) {
    var categoryMenu by remember { mutableStateOf(false) }
    var payerMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showSubmitConfirmation by remember { mutableStateOf(false) }
    val dateFormatter = remember { SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault()) }
    val timeFormatter = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val experience = LocalPanguExperience.current
    val pack = LocalPanguPack.current
    val compactLayout = experience.layoutStyle == PanguLayoutStyle.COMPACT_LEDGER
    val sectionGap = if (compactLayout) 9.dp else 14.dp
    val cardPadding = if (compactLayout) 14.dp else 18.dp
    val darkTheme = MaterialTheme.colorScheme.background.red < 0.2f
    val expenseLocalTime = remember(expenseDateMillis) {
        ExpenseTimestamp.localTime(expenseDateMillis)
    }
    val timePickerState = key(expenseDateMillis) { rememberTimePickerState(
        initialHour = expenseLocalTime.hour,
        initialMinute = expenseLocalTime.minute,
        is24Hour = android.text.format.DateFormat.is24HourFormat(androidx.compose.ui.platform.LocalContext.current)
    ) }
    LaunchedEffect(group.id, currentUid) {
        if (group.members.none { it.uid == payerId }) {
            val me = group.members.firstOrNull { it.uid == currentUid }
                ?: group.members.firstOrNull()
            me?.let(onPayerInitialized)
        }
    }

    // Parent activity screen owns vertical scrolling; a second verticalScroll causes infinite-height measurement crashes.
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(sectionGap)
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(cardPadding),
            darkTheme = darkTheme,
            tintColor = MaterialTheme.colorScheme.primary
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("NEW EXPENSE  /  ${group.name.uppercase()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Text("Capture it once. Split it clearly.", style = if (compactLayout) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "${group.members.size} group members · Choose who paid and who shares the cost.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(cardPadding), tintColor = Color(0xFF477BE8), darkTheme = darkTheme) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("TOTAL AMOUNT", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { value ->
                        if (isValidDecimalInput(value)) onAmountChange(value)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    prefix = { Text("₹", style = MaterialTheme.typography.headlineMedium) },
                    placeholder = { Text("0.00") },
                    textStyle = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal)
                )
                Text("Enter the full amount paid", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (pack.actionStyle == PackActionStyle.ONE_TAP_CHAT_NUDGE) {
                    Text("Quick amounts", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("100", "250", "500").forEach { quick ->
                            FilterChip(
                                selected = amountText == quick,
                                onClick = { onAmountChange(quick) },
                                label = { Text("₹$quick") }
                            )
                        }
                        FilterChip(
                            selected = splitMode == "Equal",
                            onClick = { onSplitModeChange("Equal") },
                            label = { Text("Equal") }
                        )
                    }
                }
                if (pack.actionStyle == PackActionStyle.SLIDERS_AND_KEYPAD) {
                    Text("Amount keypad", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(".", "0", "⌫")).forEach { keyRow ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                keyRow.forEach { key ->
                                    OutlinedButton(
                                        onClick = {
                                            val next = if (key == "⌫") amountText.dropLast(1) else amountText + key
                                            if (isValidDecimalInput(next)) onAmountChange(next)
                                        },
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(vertical = 8.dp)
                                    ) { Text(key, style = MaterialTheme.typography.titleMedium) }
                                }
                            }
                        }
                    }
                }
                if (pack.actionStyle == PackActionStyle.SWIPE_AND_RADIAL_DIAL) {
                    Text("Split dial", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Equal", "Custom", "Percentage").forEach { mode ->
                            FilterChip(
                                selected = splitMode == mode,
                                onClick = { onSplitModeChange(if (mode == "Percentage") "Custom" else mode); if (mode == "Percentage") onCustomModeChange("Percentage") },
                                label = { Text(mode) }
                            )
                        }
                    }
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(cardPadding), darkTheme = darkTheme) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Expense details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = title, onValueChange = onTitleChange,
                    label = { Text("Description") }, placeholder = { Text("e.g. Dinner, taxi, hotel") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                ExposedDropdownMenuBox(expanded = categoryMenu, onExpandedChange = { categoryMenu = it }) {
                    OutlinedTextField(
                        value = category, onValueChange = {}, readOnly = true,
                        label = { Text("Category") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(categoryMenu) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                        categories.forEach { item ->
                            DropdownMenuItem(text = { Text(item) }, onClick = { onCategoryChange(item); categoryMenu = false })
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1.15f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
                    ) {
                        Text("Date\n${dateFormatter.format(Date(expenseDateMillis))}", style = MaterialTheme.typography.labelMedium, maxLines = 2)
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier.weight(0.85f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
                    ) {
                        Text("Time\n${timeFormatter.format(Date(expenseDateMillis))}", style = MaterialTheme.typography.labelMedium, maxLines = 2)
                    }
                }
                Text(
                    "The selected date and time will appear in your group history and reports.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth(), darkTheme = darkTheme) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Paid by", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                ExposedDropdownMenuBox(expanded = payerMenu, onExpandedChange = { payerMenu = it }) {
                    OutlinedTextField(
                        value = payerName, onValueChange = {}, readOnly = true,
                        label = { Text("Who paid?") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(payerMenu) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = payerMenu, onDismissRequest = { payerMenu = false }) {
                        group.members.filter { it.uid in selectedMemberIds }.forEach { member ->
                            DropdownMenuItem(text = { Text(member.name) }, onClick = { onPayerSelected(member); payerMenu = false })
                        }
                    }
                }
                Text("Split with", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Choose the members sharing this expense.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                group.members.forEach { member ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = member.uid in selectedMemberIds,
                            onCheckedChange = { onMemberToggle(member.uid, it) }
                        )
                        Text(member.name, modifier = Modifier.weight(1f))
                        if (member.uid == currentUid) Text("You", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        HybridSplitBreakdown(
            members = group.members.filter { it.uid in selectedMemberIds },
            totalAmountText = amountText,
            initialAmounts = customShares,
            onAllocationsChanged = { allocations, balanced ->
                allocations.forEach { (memberId, value) ->
                    if (customShares[memberId] != value) onCustomShareChange(memberId, value)
                }
                if (splitMode != "Custom") onSplitModeChange("Custom")
                if (customMode != "Amount") onCustomModeChange("Amount")
            }
        )

        if (pack.actionStyle == PackActionStyle.INLINE_TEXT_LINKS) {
            TextButton(
                enabled = !busy && canSubmit,
                onClick = { showSubmitConfirmation = true },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text("[ SAVE EXPENSE ]", style = MaterialTheme.typography.titleMedium)
            }
        } else {
            Button(
                enabled = !busy && canSubmit,
                onClick = { showSubmitConfirmation = true },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = MaterialTheme.shapes.large
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text("＋  Save expense", style = MaterialTheme.typography.titleMedium)
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showSubmitConfirmation) {
        AlertDialog(
            onDismissRequest = { if (!busy) showSubmitConfirmation = false },
            title = { Text("Confirm expense") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title.trim(), style = MaterialTheme.typography.titleMedium)
                    Text("₹" + "%.2f".format(amountText.toDoubleOrNull() ?: 0.0))
                    Text("Paid by " + payerName + " · " + category)
                    Text(selectedMemberIds.size.toString() + " member(s) included")
                    Text("This expense and its activity record will be visible to all group members.")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = { showSubmitConfirmation = false; onSubmit() }
                ) { Text("Confirm and save") }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { showSubmitConfirmation = false }) { Text("Review") }
            }
        )
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = ExpenseTimestamp.pickerDateMillis(expenseDateMillis))
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { selected ->
                        onExpenseDateChange(ExpenseTimestamp.withPickerDate(expenseDateMillis, selected))
                    }
                    showDatePicker = false
                }) { Text("Confirm date") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = pickerState)
        }
    }
    if (showTimePicker) {
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Expense time") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(onClick = {
                    onExpenseDateChange(
                        ExpenseTimestamp.withTime(expenseDateMillis, timePickerState.hour, timePickerState.minute)
                    )
                    showTimePicker = false
                }) { Text("Confirm time") }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Cancel") } }
        )
    }
}
