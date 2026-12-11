package com.splitmate.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

data class SplitMemberInput(
    val memberId: String, val name: String, val share: Int,
    val amountPaise: Long, val isCustomAmount: Boolean
)

data class SplitAllocation(
    val members: List<SplitMemberInput>, val totalPaise: Long, val allocatedPaise: Long
) {
    val remainingPaise: Long get() = totalPaise - allocatedPaise
    val isBalanced: Boolean get() = remainingPaise == 0L
}

object SplitCalculator {
    fun parsePaise(value: String): Long? = runCatching {
        BigDecimal(value.trim().replace(",", "")).setScale(2, RoundingMode.UNNECESSARY)
            .movePointRight(2).longValueExact()
    }.getOrNull()

    fun formatRupees(paise: Long): String =
        BigDecimal.valueOf(paise).movePointLeft(2).setScale(2, RoundingMode.UNNECESSARY).toPlainString()

    fun recalculate(totalPaise: Long, members: List<SplitMemberInput>): SplitAllocation {
        val total = totalPaise.coerceAtLeast(0L)
        val locked = members.filter { it.isCustomAmount }
        val unlocked = members.filterNot { it.isCustomAmount }
        val lockedTotal = locked.sumOf { it.amountPaise.coerceAtLeast(0L) }
        val remaining = total - lockedTotal
        val totalShares = unlocked.sumOf { it.share.coerceAtLeast(0) }
        val amounts = mutableMapOf<String, Long>()
        locked.forEach { amounts[it.memberId] = it.amountPaise.coerceAtLeast(0L) }

        if (remaining > 0L && totalShares > 0) {
            data class Fraction(val id: String, val remainder: Long, val order: Int)
            val fractions = mutableListOf<Fraction>()
            var assigned = 0L
            unlocked.forEachIndexed { index, member ->
                val numerator = remaining * member.share.coerceAtLeast(0).toLong()
                val base = numerator / totalShares
                amounts[member.memberId] = base
                assigned += base
                fractions += Fraction(member.memberId, numerator % totalShares, index)
            }
            var leftover = remaining - assigned
            fractions.sortedWith(compareByDescending<Fraction> { it.remainder }.thenBy { it.order })
                .forEach { fraction ->
                    if (leftover > 0L) {
                        amounts[fraction.id] = (amounts[fraction.id] ?: 0L) + 1L
                        leftover--
                    }
                }
        } else {
            unlocked.forEach { amounts[it.memberId] = 0L }
        }
        val updated = members.map { it.copy(amountPaise = amounts[it.memberId] ?: 0L) }
        return SplitAllocation(updated, total, updated.sumOf { it.amountPaise })
    }
}

private fun moneyInputValid(value: String): Boolean =
    value.isEmpty() || (value.count { it == '.' } <= 1 && value.all { it.isDigit() || it == '.' } &&
        (!value.contains('.') || value.substringAfter('.').length <= 2))

@Composable
fun HybridSplitBreakdown(
    members: List<Friend>,
    totalAmountText: String,
    initialAmounts: Map<String, String> = emptyMap(),
    onAllocationsChanged: (Map<String, String>, Boolean) -> Unit,
    lockInitialAmounts: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ids = members.map { it.uid }
    var inputs by remember(ids) {
        mutableStateOf(members.map { member ->
            SplitMemberInput(member.uid, member.name, 1,
                SplitCalculator.parsePaise(initialAmounts[member.uid].orEmpty()) ?: 0L,
                lockInitialAmounts)
        })
    }
    val totalPaise = SplitCalculator.parsePaise(totalAmountText) ?: 0L
    val allocation = remember(inputs, totalPaise) { SplitCalculator.recalculate(totalPaise, inputs) }
    val unlockedShares = allocation.members.filterNot { it.isCustomAmount }.sumOf { it.share }

    fun publish(next: List<SplitMemberInput>) {
        inputs = next
        val result = SplitCalculator.recalculate(totalPaise, next)
        onAllocationsChanged(
            result.members.associate { it.memberId to SplitCalculator.formatRupees(it.amountPaise) },
            result.isBalanced
        )
    }

    LaunchedEffect(allocation.members, allocation.isBalanced) {
        onAllocationsChanged(
            allocation.members.associate { it.memberId to SplitCalculator.formatRupees(it.amountPaise) },
            allocation.isBalanced
        )
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Split breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Edit an amount for a custom split, or adjust shares for an automatic split.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (inputs.any { it.isCustomAmount }) {
                TextButton(onClick = { publish(inputs.map { it.copy(isCustomAmount = false) }) },
                    contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Reset") }
            }
        }

        allocation.members.forEach { member ->
            var amountFocused by remember(member.memberId) { mutableStateOf(false) }
            var amountText by remember(member.memberId) {
                mutableStateOf(SplitCalculator.formatRupees(member.amountPaise))
            }
            LaunchedEffect(member.amountPaise, amountFocused) {
                if (!amountFocused) amountText = SplitCalculator.formatRupees(member.amountPaise)
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        val initials = member.name.split(" ").filter { it.isNotBlank() }
                            .take(2).joinToString("") { it.first().uppercase() }
                        Box(Modifier.size(38.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                            contentAlignment = Alignment.Center) {
                            Text(initials, color = MaterialTheme.colorScheme.onSecondaryContainer,
                                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(member.name, style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (member.isCustomAmount) "Custom amount" else "Share-based amount",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Amount", modifier = Modifier.width(56.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(8.dp))
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { value ->
                                if (moneyInputValid(value)) {
                                    amountText = value
                                    val paise = if (value.isBlank()) 0L else SplitCalculator.parsePaise(value)
                                    if (paise != null) publish(inputs.map {
                                        if (it.memberId == member.memberId)
                                            it.copy(amountPaise = paise, isCustomAmount = true) else it
                                    })
                                }
                            },
                            prefix = { Text("₹") }, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).onFocusChanged { amountFocused = it.isFocused },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Shares", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(8.dp))
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(enabled = member.share > 0, onClick = {
                                    publish(inputs.map { if (it.memberId == member.memberId)
                                        it.copy(share = (it.share - 1).coerceAtLeast(0), isCustomAmount = false)
                                    else it })
                                }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)) {
                                    Text("−", style = MaterialTheme.typography.titleMedium)
                                }
                                Text(member.share.toString(), style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold)
                                TextButton(onClick = {
                                    publish(inputs.map { if (it.memberId == member.memberId)
                                        it.copy(share = it.share + 1, isCustomAmount = false) else it })
                                }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)) {
                                    Text("+", style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (member.isCustomAmount) {
                            TextButton(onClick = {
                                publish(inputs.map { if (it.memberId == member.memberId)
                                    it.copy(isCustomAmount = false) else it })
                            }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) {
                                Text("Use shares")
                            }
                        } else {
                            val percent = if (unlockedShares > 0)
                                member.share.toFloat() * 100f / unlockedShares else 0f
                            Text(if (unlockedShares > 0)
                                "${String.format(Locale.getDefault(), "%.0f", percent)}% of auto split"
                            else "No shares", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        val statusColor = when {
            allocation.remainingPaise == 0L -> Color(0xFF18764B)
            allocation.remainingPaise < 0L -> MaterialTheme.colorScheme.error
            else -> Color(0xFF9A6500)
        }
        Surface(Modifier.fillMaxWidth(), color = statusColor.copy(alpha = 0.08f),
            shape = RoundedCornerShape(12.dp)) {
            Text(text = when {
                allocation.remainingPaise == 0L ->
                    "Balanced · ₹${SplitCalculator.formatRupees(allocation.allocatedPaise)} allocated"
                allocation.remainingPaise < 0L ->
                    "Over by ₹${SplitCalculator.formatRupees(-allocation.remainingPaise)}"
                else -> "₹${SplitCalculator.formatRupees(allocation.remainingPaise)} remaining"
            }, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                color = statusColor, style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold)
        }
    }
}
