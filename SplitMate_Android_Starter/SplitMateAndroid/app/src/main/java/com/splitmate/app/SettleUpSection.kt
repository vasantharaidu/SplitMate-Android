package com.splitmate.app

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SettleUpSection(
    group: Group,
    members: List<Friend> = group.members,
    balances: Map<String, Double>,
    settlements: List<Settlement>,
    busy: Boolean,
    currentMemberName: (String, String) -> String,
    currentUid: String,
    onRecordSettlement: (SettlementSuggestion) -> Unit,
    onConfirmSettlement: (Settlement) -> Unit,
    onPayViaUpi: (SettlementSuggestion) -> Unit = {},
    onWhatsAppNudge: (SettlementSuggestion, PanguPersona) -> Unit = { _, _ -> }
) {
    val colors = MaterialTheme.colorScheme
    val pack = LocalPanguPack.current
    val themeSettings by PanguThemeSettingsStore.settings(androidx.compose.ui.platform.LocalContext.current).collectAsState(initial = PanguThemeSettings())
    val activePersona = themeSettings.persona
    val knownMemberIds = remember(members) { members.mapTo(hashSetOf()) { it.uid } }
    val balanceReconciles = balances.values.sum().let {
        it.isFinite() && kotlin.math.abs(it) < 0.01 &&
            balances.keys.all { memberId -> memberId in knownMemberIds }
    }
    val suggestions = if (balanceReconciles) DebtSimplifier.suggestions(members, balances) else emptyList()
    val pending = settlements.filter { it.status == "pending" }.sortedByDescending { it.createdAt }
    val confirmedCount = settlements.count { it.status == "confirmed" }
    val layout = LocalPanguExperience.current.layoutStyle
    val cardShape = RoundedCornerShape(when (layout) {
        PanguLayoutStyle.BENTO_GRID -> 22.dp
        PanguLayoutStyle.CHART_DASHBOARD -> 14.dp
        PanguLayoutStyle.COLLAPSING_HERO_SHEET -> 26.dp
        PanguLayoutStyle.COMPACT_LEDGER -> 5.dp
        PanguLayoutStyle.SWIPE_DECK_RADIAL -> 28.dp
        PanguLayoutStyle.CHAT_FIRST_STREAM -> 24.dp
    })
    CompositionLocalProvider(LocalPanguPersona provides themeSettings.persona, LocalContentColor provides colors.onSurface) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Settlement overview", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = cardShape,
                colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.52f))
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("TO SETTLE", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        Text(suggestions.size.toString(), style = MaterialTheme.typography.titleLarge, color = colors.primary, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("AWAITING", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        Text(pending.size.toString(), style = MaterialTheme.typography.titleLarge, color = colors.secondary, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("CONFIRMED", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        Text(confirmedCount.toString(), style = MaterialTheme.typography.titleLarge, color = colors.tertiary, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    }
                }
            }
            Text("Balance summary", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            if (!balanceReconciles) {
                Card(
                    Modifier.fillMaxWidth().border(1.dp, colors.error.copy(alpha = 0.35f), cardShape),
                    shape = cardShape,
                    colors = CardDefaults.cardColors(containerColor = colors.errorContainer.copy(alpha = 0.45f))
                ) {
                    Text(
                        "Settlement amount could not be verified because one or more expense splits do not reconcile. Review the expense splits before sending a payment reminder.",
                        Modifier.padding(16.dp),
                        color = colors.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else if (suggestions.isEmpty()) {
                Card(Modifier.fillMaxWidth().border(1.dp, colors.primary.copy(alpha = 0.24f), cardShape), shape = cardShape, colors = CardDefaults.cardColors(containerColor = colors.primaryContainer.copy(alpha = 0.42f))) {
                    Text("All balances are settled.", Modifier.padding(16.dp), color = colors.onSurface)
                }
            } else suggestions.forEach { suggestion ->
                Card(Modifier.fillMaxWidth().border(1.dp, colors.primary.copy(alpha = 0.18f), cardShape), shape = cardShape, colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.58f))) {
                    Column(Modifier.padding(if (layout == PanguLayoutStyle.COMPACT_LEDGER) 10.dp else 14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("${suggestion.to.name} gets back ₹${"%.2f".format(suggestion.amount)}", style = MaterialTheme.typography.titleSmall, color = colors.primary)
                        Text("${suggestion.from.name} owes ${suggestion.to.name}", style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                    }
                }
            }
            Text("Settle up", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            if (!balanceReconciles) {
                Text("Nudges and UPI requests are paused until the balances match the recorded expense splits.", color = colors.error)
            } else if (suggestions.isEmpty()) Text("There are no pending payments.", color = colors.onSurfaceVariant)
            suggestions.forEach { suggestion ->
                val requestPending = pending.any {
                    it.fromUid == suggestion.from.uid && it.toUid == suggestion.to.uid &&
                        kotlin.math.abs(it.amount - suggestion.amount) < 0.01
                }
                Card(Modifier.fillMaxWidth().border(1.dp, colors.primary.copy(alpha = 0.20f), cardShape), shape = cardShape, colors = CardDefaults.cardColors(containerColor = colors.surface.copy(alpha = 0.94f))) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("${suggestion.from.name} pays ${suggestion.to.name}", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                        Text("₹${"%.2f".format(suggestion.amount)}", style = MaterialTheme.typography.headlineSmall, color = colors.primary)
                        if (requestPending) {
                            Text("A request for this amount is awaiting recipient confirmation.", style = MaterialTheme.typography.bodySmall, color = colors.tertiary)
                        }
                        if (suggestion.from.uid == currentUid) {
                            when (pack.actionStyle) {
                                PackActionStyle.INLINE_TEXT_LINKS -> TextButton(
                                    enabled = !busy && !requestPending,
                                    onClick = { onPayViaUpi(suggestion) },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("[ PAY UPI · ₹${"%.2f".format(suggestion.amount)} ]") }
                                PackActionStyle.SWIPE_AND_RADIAL_DIAL -> {
                                    var swipeProgress by remember(suggestion.from.uid, suggestion.to.uid) { mutableFloatStateOf(0f) }
                                    Text("Swipe right to open UPI settlement", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                                    Slider(
                                        value = swipeProgress,
                                        onValueChange = { swipeProgress = it },
                                        onValueChangeFinished = {
                                            if (swipeProgress >= 0.96f && !busy && !requestPending) onPayViaUpi(suggestion)
                                            swipeProgress = 0f
                                        },
                                        enabled = !busy && !requestPending
                                    )
                                }
                                else -> Button(enabled = !busy && !requestPending, onClick = { onPayViaUpi(suggestion) }, modifier = Modifier.fillMaxWidth(), shape = cardShape) {
                                    Text(if (pack.actionStyle == PackActionStyle.ONE_TAP_CHAT_NUDGE) "Open secure UPI payment" else "Pay ₹${"%.2f".format(suggestion.amount)} via UPI")
                                }
                            }
                        }
                        when (pack.actionStyle) {
                            PackActionStyle.INLINE_TEXT_LINKS -> TextButton(
                                enabled = !busy && !requestPending,
                                onClick = { onWhatsAppNudge(suggestion, activePersona) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("[ NUDGE ]") }
                            PackActionStyle.ONE_TAP_CHAT_NUDGE -> Button(
                                enabled = !busy && !requestPending,
                                onClick = { onWhatsAppNudge(suggestion, activePersona) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = cardShape
                            ) { Text("Send a considerate WhatsApp nudge") }
                            else -> OutlinedButton(enabled = !busy && !requestPending, onClick = { onWhatsAppNudge(suggestion, activePersona) }, modifier = Modifier.fillMaxWidth(), shape = cardShape) {
                                Text("WhatsApp Nudge")
                            }
                        }
                        Button(enabled = !busy && !requestPending, onClick = { onRecordSettlement(suggestion) }, modifier = Modifier.fillMaxWidth(), shape = cardShape) {
                            Text(if (requestPending) "Request pending" else "Request settlement")
                        }
                    }
                }
            }
            if (pending.isNotEmpty()) {
                Text("Payment confirmations", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                pending.forEach { settlement ->
                    Card(Modifier.fillMaxWidth(), shape = cardShape, colors = CardDefaults.cardColors(containerColor = colors.tertiaryContainer.copy(alpha = 0.45f))) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${settlement.fromName} requested ₹${"%.2f".format(settlement.amount)} from ${settlement.toName}", color = colors.onSurface)
                            Text(if (settlement.toUid == currentUid) "Confirm only after the money has reached your account." else "Waiting for recipient confirmation.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            if (settlement.toUid == currentUid) {
                                Button(enabled = !busy, onClick = { onConfirmSettlement(settlement) }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Confirm received")
                                }
                            }
                        }
                    }
                }
            }
            Text("Settlement history (${settlements.size})", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            if (settlements.isEmpty()) Text("No payments recorded yet.", color = colors.onSurfaceVariant)
            settlements.filter { it.status == "confirmed" }.sortedByDescending { it.createdAt }.forEach { settlement ->
                Card(Modifier.fillMaxWidth(), shape = cardShape, colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.42f))) {
                    Row(Modifier.fillMaxWidth().padding(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("${currentMemberName(settlement.fromUid, settlement.fromName)} paid ${currentMemberName(settlement.toUid, settlement.toName)}", style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                            Text("✓ PANGU RECEIPT • ${settlement.id.removePrefix("receipt_").take(10).uppercase()}", style = MaterialTheme.typography.labelSmall, color = colors.secondary)
                            Text("Confirmed by recipient", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        }
                        Text("₹${"%.2f".format(settlement.amount)}", style = MaterialTheme.typography.titleSmall, color = colors.primary)
                    }
                }
            }
        }
    }
}