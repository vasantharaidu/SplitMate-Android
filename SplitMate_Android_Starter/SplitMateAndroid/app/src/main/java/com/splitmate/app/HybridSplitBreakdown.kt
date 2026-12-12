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
import kotlin.math.roundToInt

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
    val pack = LocalPanguPack.current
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

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val customCount = allocation.members.count { it.isCustomAmount }
        val automaticCount = allocation.members.size - customCount
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Split breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Set a fixed amount or let shares divide the balance.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (customCount > 0) {
                TextButton(
                    onClick = { publish(inputs.map { it.copy(isCustomAmount = false) }) },
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) { Text("Reset all") }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("TOTAL TO SPLIT", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text("₹${SplitCalculator.formatRupees(totalPaise)}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(customCount.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Fixed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(automaticCount.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("By shares", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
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
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val initials = member.name.split(" ").filter { it.isNotBlank() }
                            .take(2).joinToString("") { it.first().uppercase() }
                            .ifBlank { "?" }
                        Box(
                            Modifier.size(40.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(initials, color = MaterialTheme.colorScheme.onSecondaryContainer,
                                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(member.name, style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Surface(
                                color = if (member.isCustomAmount) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    if (member.isCustomAmount) "FIXED AMOUNT" else "SHARE BASED",
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (member.isCustomAmount) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { value ->
                                if (moneyInputValid(value)) {
                                    amountText = value
                                    val paise = if (value.isBlank()) 0L else SplitCalculator.parsePaise(value)
                                    if (paise != null) publish(inputs.map { current ->
                                        if (current.memberId == member.memberId)
                                            current.copy(amountPaise = paise, isCustomAmount = true) else current
                                    })
                                }
                            },
                            prefix = { Text("₹") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold,
                                textAlign = androidx.compose.ui.text.style.TextAlign.End
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.width(132.dp).onFocusChanged { amountFocused = it.isFocused },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))

                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Shares", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    enabled = member.share > 0,
                                    onClick = { publish(inputs.map { current ->
                                        if (current.memberId == member.memberId)
                                            current.copy(share = (current.share - 1).coerceAtLeast(0), isCustomAmount = false)
                                        else current
                                    }) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                                ) { Text("−", style = MaterialTheme.typography.titleMedium) }
                                Text(member.share.toString(), style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold)
                                TextButton(
                                    enabled = member.share < Int.MAX_VALUE,
                                    onClick = { publish(inputs.map { current ->
                                        if (current.memberId == member.memberId)
                                            current.copy(share = current.share + 1, isCustomAmount = false)
                                        else current
                                    }) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                                ) { Text("+", style = MaterialTheme.typography.titleMedium) }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (member.isCustomAmount) {
                            TextButton(
                                onClick = { publish(inputs.map { current ->
                                    if (current.memberId == member.memberId) current.copy(isCustomAmount = false) else current
                                }) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) { Text("Use shares") }
                        } else {
                            val percent = if (unlockedShares > 0)
                                member.share.toFloat() * 100f / unlockedShares else 0f
                            Text(
                                if (unlockedShares > 0) "${String.format(Locale.getDefault(), "%.0f", percent)}% of balance" else "No shares",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!member.isCustomAmount && pack.actionStyle == PackActionStyle.SLIDERS_AND_KEYPAD) {
                        val sharePercent = if (unlockedShares > 0) member.share.toFloat() * 100f / unlockedShares else 0f
                        Slider(
                            value = sharePercent.coerceIn(0f, 100f),
                            onValueChange = { value ->
                                val nextShare = value.roundToInt().coerceAtLeast(0)
                                publish(inputs.map { current ->
                                    if (current.memberId == member.memberId) current.copy(share = nextShare, isCustomAmount = false) else current
                                })
                            },
                            valueRange = 0f..100f
                        )
                    }
                    if (!member.isCustomAmount && pack.actionStyle == PackActionStyle.SWIPE_AND_RADIAL_DIAL) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("SHARE DIAL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            listOf(1, 2, 3, 4).forEach { shareCount ->
                                Surface(
                                    modifier = Modifier.size(34.dp).then(
                                        if (member.share == shareCount) Modifier.background(MaterialTheme.colorScheme.primary, CircleShape)
                                        else Modifier.background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                                    ),
                                    shape = CircleShape,
                                    color = if (member.share == shareCount) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    onClick = {
                                        publish(inputs.map { current ->
                                            if (current.memberId == member.memberId) current.copy(share = shareCount, isCustomAmount = false) else current
                                        })
                                    }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(shareCount.toString(), color = if (member.share == shareCount) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val statusColor = when {
            allocation.remainingPaise == 0L -> MaterialTheme.colorScheme.primary
            allocation.remainingPaise < 0L -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.tertiary
        }
        Surface(
            Modifier.fillMaxWidth(),
            color = statusColor.copy(alpha = 0.09f),
            shape = RoundedCornerShape(14.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        when {
                            allocation.remainingPaise == 0L -> "All settled"
                            allocation.remainingPaise < 0L -> "Amount exceeds total"
                            else -> "Amount still to allocate"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor
                    )
                    Text(
                        when {
                            allocation.remainingPaise == 0L -> "Every member's amount adds up correctly."
                            allocation.remainingPaise < 0L -> "Reduce a fixed amount to balance this expense."
                            else -> "The remaining amount will be divided by shares."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "₹${SplitCalculator.formatRupees(kotlin.math.abs(allocation.remainingPaise))}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )
            }
        }
    }
}
