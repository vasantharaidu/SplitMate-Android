package com.splitmate.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Hybrid split model. Currency is stored as integer paise to avoid
 * floating-point drift. A custom amount remains locked until unlocked
 * or its share weight is changed.
 */
data class SplitMemberInput(
    val memberId: String,
    val name: String,
    val share: Int,
    val amountPaise: Long,
    val isCustomAmount: Boolean
)

data class SplitAllocation(
    val members: List<SplitMemberInput>,
    val totalPaise: Long,
    val allocatedPaise: Long
) {
    val remainingPaise: Long get() = totalPaise - allocatedPaise
    val isBalanced: Boolean get() = remainingPaise == 0L
}

object SplitCalculator {
    fun parsePaise(value: String): Long? = runCatching {
        BigDecimal(value.trim().replace(",", ""))
            .setScale(2, RoundingMode.UNNECESSARY)
            .movePointRight(2)
            .longValueExact()
    }.getOrNull()

    fun formatRupees(paise: Long): String =
        BigDecimal.valueOf(paise).movePointLeft(2)
            .setScale(2, RoundingMode.UNNECESSARY).toPlainString()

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
    value.isEmpty() || (value.count { it == '.' } <= 1 &&
        value.all { it.isDigit() || it == '.' } &&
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
            SplitMemberInput(
                memberId = member.uid,
                name = member.name,
                share = 1,
                amountPaise = SplitCalculator.parsePaise(initialAmounts[member.uid].orEmpty()) ?: 0L,
                isCustomAmount = lockInitialAmounts
            )
        })
    }
    val totalPaise = SplitCalculator.parsePaise(totalAmountText) ?: 0L
    val allocation = remember(inputs, totalPaise) {
        SplitCalculator.recalculate(totalPaise, inputs)
    }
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

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Split Breakdown", modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (inputs.any { it.isCustomAmount }) {
                TextButton(onClick = {
                    publish(inputs.map { it.copy(isCustomAmount = false) })
                }) { Text("Reset All Locks") }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Text("MEMBER", Modifier.weight(1.3f), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
            Text("SHARES", Modifier.weight(1.1f), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold)
            Text("AMOUNT", Modifier.weight(1.2f), textAlign = TextAlign.End,
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold)
        }
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                allocation.members.forEachIndexed { index, member ->
                    val percent = if (!member.isCustomAmount && unlockedShares > 0)
                        member.share.toFloat() * 100f / unlockedShares else 0f
                    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1.3f), verticalAlignment = Alignment.CenterVertically) {
                            val initials = member.name.split(" ").filter { it.isNotBlank() }
                                .take(2).joinToString("") { it.first().uppercase() }
                            Box(Modifier.size(34.dp).background(Color(0xFFE1F2F0), CircleShape),
                                contentAlignment = Alignment.Center) {
                                Text(initials, color = Color(0xFF087F78),
                                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(7.dp))
                            Column(Modifier.weight(1f)) {
                                Text(member.name, style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(
                                    if (member.isCustomAmount) "Custom • Tap lock to reset"
                                    else if (member.share == 0) "0 shares"
                                    else "${member.share} of $unlockedShares rem. shares (${"%.1f".format(java.util.Locale.US, percent)}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                        }
                        Row(Modifier.weight(1.1f), horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically) {
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(50)) {
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 2.dp)) {
                                    TextButton(contentPadding = PaddingValues(0.dp),
                                        onClick = { publish(inputs.map { if (it.memberId == member.memberId)
                                            it.copy(share = (it.share - 1).coerceAtLeast(0), isCustomAmount = false) else it }) }) {
                                        Text("−")
                                    }
                                    Text(member.share.toString(), fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodySmall)
                                    TextButton(contentPadding = PaddingValues(0.dp),
                                        onClick = { publish(inputs.map { if (it.memberId == member.memberId)
                                            it.copy(share = it.share + 1, isCustomAmount = false) else it }) }) {
                                        Text("+")
                                    }
                                }
                            }
                        }
                        var amountFocused by remember(member.memberId) { mutableStateOf(false) }
                        var amountText by remember(member.memberId) { mutableStateOf(SplitCalculator.formatRupees(member.amountPaise)) }
                        LaunchedEffect(member.amountPaise, amountFocused) {
                            if (!amountFocused) amountText = SplitCalculator.formatRupees(member.amountPaise)
                        }
                        Row(Modifier.weight(1.2f), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End) {
                            if (member.isCustomAmount) {
                                TextButton(contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp),
                                    onClick = { publish(inputs.map { if (it.memberId == member.memberId)
                                        it.copy(isCustomAmount = false) else it }) }) { Text("🔒", color = Color(0xFF087F78)) }
                            }
                            OutlinedTextField(
                                value = amountText,
                                onValueChange = { value ->
                                    if (moneyInputValid(value)) {
                                        amountText = value
                                        val paise = SplitCalculator.parsePaise(value) ?: 0L
                                        publish(inputs.map { if (it.memberId == member.memberId)
                                            it.copy(amountPaise = paise, isCustomAmount = true) else it })
                                    }
                                },
                                prefix = { Text("₹", style = MaterialTheme.typography.labelSmall) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.width(106.dp).onFocusChanged { amountFocused = it.isFocused },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                    if (index != allocation.members.lastIndex) HorizontalDivider()
                }
            }
        }
        val statusColor = when {
            allocation.remainingPaise == 0L -> Color(0xFF18764B)
            allocation.remainingPaise < 0L -> MaterialTheme.colorScheme.error
            else -> Color(0xFF9A6500)
        }
        Text(
            when {
                allocation.remainingPaise == 0L -> "✓ Balanced: ₹${SplitCalculator.formatRupees(allocation.allocatedPaise)} of ₹${SplitCalculator.formatRupees(totalPaise)} allocated"
                allocation.remainingPaise < 0L -> "⚠ Over-allocated by ₹${SplitCalculator.formatRupees(-allocation.remainingPaise)}"
                else -> "⚠ Remaining: ₹${SplitCalculator.formatRupees(allocation.remainingPaise)}"
            },
            color = statusColor, style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}
