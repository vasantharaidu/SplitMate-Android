package com.splitmate.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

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
    onSubmit: () -> Unit
) {
    var categoryMenu by remember { mutableStateOf(false) }
    var payerMenu by remember { mutableStateOf(false) }

    LaunchedEffect(group.id, currentUid) {
        if (group.members.none { it.uid == payerId }) {
            val me = group.members.firstOrNull { it.uid == currentUid }
                ?: group.members.firstOrNull()
            me?.let(onPayerInitialized)
        }
    }

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
    Divider(color = MaterialTheme.colorScheme.outlineVariant)
    Text("Add expense", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
    OutlinedTextField(
        value = amountText,
        onValueChange = onAmountChange,
        label = { Text("Amount (₹)") },
        textStyle = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = title,
        onValueChange = onTitleChange,
        label = { Text("What was this for?") },
        placeholder = { Text("e.g. Dinner, taxi, hotel") },
        modifier = Modifier.fillMaxWidth()
    )
    ExposedDropdownMenuBox(expanded = categoryMenu, onExpandedChange = { categoryMenu = it }) {
        OutlinedTextField(
            value = category,
            onValueChange = {},
            readOnly = true,
            label = { Text("Category") },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
            categories.forEach { item ->
                DropdownMenuItem(text = { Text(item) }, onClick = {
                    onCategoryChange(item)
                    categoryMenu = false
                })
            }
        }
    }
    ExposedDropdownMenuBox(expanded = payerMenu, onExpandedChange = { payerMenu = it }) {
        OutlinedTextField(
            value = payerName,
            onValueChange = {},
            readOnly = true,
            label = { Text("Paid by") },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = payerMenu, onDismissRequest = { payerMenu = false }) {
            group.members.forEach { member ->
                DropdownMenuItem(text = { Text(member.name) }, onClick = {
                    onPayerSelected(member)
                    payerMenu = false
                })
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = splitMode == "Equal", onClick = { onSplitModeChange("Equal") }, label = { Text("Equal") })
        FilterChip(selected = splitMode == "Custom", onClick = { onSplitModeChange("Custom") }, label = { Text("Custom") })
    }
    if (splitMode == "Custom") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = customMode == "Amount", onClick = { onCustomModeChange("Amount") }, label = { Text("Amounts ₹") })
            FilterChip(selected = customMode == "Percentage", onClick = { onCustomModeChange("Percentage") }, label = { Text("Percent %") })
            FilterChip(selected = customMode == "Shares", onClick = { onCustomModeChange("Shares") }, label = { Text("Shares") })
        }
        group.members.forEach { member ->
            OutlinedTextField(
                value = customShares[member.uid].orEmpty(),
                onValueChange = { value ->
                    if (value.isEmpty() || value.matches(Regex("^[0-9]*(\\.[0-9]{0,2})?$"))) {
                        onCustomShareChange(member.uid, value)
                    }
                },
                label = {
                    Text("${member.name} • ${when (customMode) {
                        "Percentage" -> "%"
                        "Shares" -> "shares"
                        else -> "₹"
                    }}")
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
        Text(if (customMode == "Shares") "Total weight: ${"%.2f".format(entered)}" else "Total entered: ${"%.2f".format(entered)} / ${"%.2f".format(expected)}")
    }
    Button(
        enabled = !busy && canSubmit,
        onClick = onSubmit,
        modifier = Modifier.fillMaxWidth()
    ) { Text("＋ Add expense") }
    }
}
