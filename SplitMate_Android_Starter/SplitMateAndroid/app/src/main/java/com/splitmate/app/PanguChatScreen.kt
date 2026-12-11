package com.splitmate.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

data class PanguChatTokens(
    val background: Color, val surface: Color, val primary: Color,
    val onSurface: Color, val muted: Color, val outline: Color,
    val creditor: Color, val debtor: Color, val radius: androidx.compose.ui.unit.Dp = 20.dp
)
val LocalPanguTokens = staticCompositionLocalOf {
    PanguChatTokens(Color.Black, Color.DarkGray, Color.Cyan, Color.White, Color.LightGray,
        Color.Gray, Color(0xFF43B581), Color(0xFFE57373))
}
val LocalPanguPersona = staticCompositionLocalOf { PanguPersona.PROFESSIONAL_STANDARD }

@Composable
fun PanguChatScreen(
    group: PanguGroupDoc,
    currentUid: String,
    currentName: String,
    repository: PanguChatRepository,
    onUpiPayment: (ChatMessage.SettlementRequest) -> Unit,
    onReceiptScan: () -> Unit = {},
    onQuickSplit: () -> Unit = {},
    onRequestSettlement: () -> Unit = {},
    onExpenseDetails: (ChatMessage.ExpenseCard) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val c = MaterialTheme.colorScheme
    val settings by PanguThemeSettingsStore.settings(androidx.compose.ui.platform.LocalContext.current)
        .collectAsState(initial = PanguThemeSettings())
    val tokens = remember(c) {
        PanguChatTokens(c.background, c.surface, c.primary, c.onSurface, c.onSurfaceVariant,
            c.outlineVariant, c.tertiary, c.error)
    }
    CompositionLocalProvider(LocalPanguTokens provides tokens, LocalPanguPersona provides settings.persona) {
        PanguChatBody(group, currentUid, currentName, repository, onUpiPayment,
            onReceiptScan, onQuickSplit, onRequestSettlement, onExpenseDetails, modifier)
    }
}

@Composable
private fun PanguChatBody(
    group: PanguGroupDoc, currentUid: String, currentName: String,
    repository: PanguChatRepository, onUpiPayment: (ChatMessage.SettlementRequest) -> Unit,
    onReceiptScan: () -> Unit, onQuickSplit: () -> Unit, onRequestSettlement: () -> Unit,
    onExpenseDetails: (ChatMessage.ExpenseCard) -> Unit, modifier: Modifier
) {
    val t = LocalPanguTokens.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var messages by remember(group.id) { mutableStateOf(emptyList<ChatMessage>()) }
    var cursor by remember(group.id) { mutableStateOf<com.google.firebase.firestore.DocumentSnapshot?>(null) }
    var more by remember(group.id) { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var detected by remember { mutableStateOf<Double?>(null) }
    var menu by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load(older: Boolean) {
        if (loading || !more) return
        loading = true
        scope.launch {
            runCatching { repository.getMessagesPaginated(group.id, 20, if (older) cursor else null) }
                .onSuccess { page ->
                    messages = if (older) (page.messages + messages).distinctBy { it.id } else page.messages
                    cursor = page.lastDocument
                    more = page.hasMore
                    error = null
                }.onFailure { error = it.localizedMessage ?: "Unable to load messages." }
            loading = false
        }
    }
    LaunchedEffect(group.id) { load(false) }
    LaunchedEffect(listState, cursor, more, loading) {
        snapshotFlow { listState.firstVisibleItemIndex }.collect { if (it <= 1 && messages.isNotEmpty()) load(true) }
    }

    val balance = group.netBalances[currentUid] ?: 0.0
    val balanceText = when {
        balance > .005 -> "Net: You are owed ₹${money(balance)}"
        balance < -.005 -> "Net: You owe ₹${money(-balance)}"
        else -> "Net: All settled"
    }
    Column(modifier.fillMaxSize().background(t.background)) {
        Row(Modifier.fillMaxWidth().background(t.surface).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(group.name, color = t.onSurface, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${group.members.size} members · $balanceText", color = if (balance >= 0) t.creditor else t.debtor,
                    style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace)
            }
            Text("₹${money(group.totalSpend)}", color = t.onSurface, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
        HorizontalDivider(color = t.outline)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState,
            contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (loading && messages.isNotEmpty()) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (error != null) item { TextButton(onClick = { load(messages.isNotEmpty()) }) { Text("Retry loading messages") } }
            items(messages, key = { it.id }) { message ->
                ChatMessageBubble(message, currentUid, onUpiPayment, onExpenseDetails)
            }
        }
        if (detected != null) {
            Row(Modifier.fillMaxWidth().background(t.primary.copy(alpha = .10f)).padding(horizontal = 14.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("₹${money(detected!!)} detected · split it?", Modifier.weight(1f), color = t.onSurface)
                TextButton(onClick = { onQuickSplit(); detected = null }) { Text("Quick split") }
                TextButton(onClick = { detected = null }) { Text("×") }
            }
        }
        Row(Modifier.fillMaxWidth().background(t.surface).padding(8.dp), verticalAlignment = Alignment.Bottom) {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.Add, "More actions", tint = t.primary) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Receipt scan") }, leadingIcon = { Icon(Icons.Default.ReceiptLong, null) }, onClick = { menu = false; onReceiptScan() })
                    DropdownMenuItem(text = { Text("Quick split") }, leadingIcon = { Icon(Icons.Default.CallSplit, null) }, onClick = { menu = false; onQuickSplit() })
                    DropdownMenuItem(text = { Text("Request settlement") }, leadingIcon = { Icon(Icons.Default.Payments, null) }, onClick = { menu = false; onRequestSettlement() })
                }
            }
            OutlinedTextField(
                value = text, onValueChange = { value ->
                    text = value
                    detected = Regex("(?:₹|Rs\\.?\\s*)([0-9,]+(?:\\.[0-9]{1,2})?)", RegexOption.IGNORE_CASE)
                        .find(value)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
                },
                modifier = Modifier.weight(1f), placeholder = { Text("Message your group…") },
                shape = RoundedCornerShape(t.radius), maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send)
            )
            IconButton(enabled = text.isNotBlank() && !sending, onClick = {
                val body = text.trim()
                scope.launch {
                    sending = true
                    runCatching { repository.sendChatMessage(group.id, ChatMessage.Text(senderUid = currentUid, senderName = currentName, text = body)) }
                        .onSuccess { text = ""; detected = null }
                        .onFailure { error = it.localizedMessage ?: "Message not sent." }
                    sending = false
                }
            }) { Icon(Icons.AutoMirrored.Filled.Send, "Send", tint = t.primary) }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessage, currentUid: String,
    onPay: (ChatMessage.SettlementRequest) -> Unit,
    onDetails: (ChatMessage.ExpenseCard) -> Unit
) {
    val t = LocalPanguTokens.current
    when (message) {
        is ChatMessage.Text -> {
            val mine = message.senderUid == currentUid
            Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                if (!mine) Text(message.senderName, color = t.muted, style = MaterialTheme.typography.labelSmall)
                Surface(color = if (mine) t.primary.copy(alpha = .16f) else t.surface,
                    shape = RoundedCornerShape(t.radius), border = BorderStroke(1.dp, t.outline)) {
                    Text(message.text, Modifier.widthIn(max = 310.dp).padding(13.dp), color = t.onSurface)
                }
            }
        }
        is ChatMessage.ExpenseCard -> Surface(
            Modifier.fillMaxWidth().border(1.dp, t.primary.copy(alpha = .5f), RoundedCornerShape(t.radius)),
            color = t.surface, shape = RoundedCornerShape(t.radius)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryIcon(message.category, 38.dp); Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(message.title, color = t.onSurface, fontWeight = FontWeight.Bold)
                        Text("${message.payerName} paid · ${message.category}", color = t.muted, style = MaterialTheme.typography.labelSmall)
                    }
                    Text("₹${money(message.totalAmount)}", color = t.onSurface, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
                message.items.take(5).forEach { item ->
                    Row { Text("${item.name} × ${item.quantity}", Modifier.weight(1f), color = t.muted); Text("₹${money(item.unitAmount * item.quantity)}", color = t.onSurface) }
                }
                HorizontalDivider(color = t.outline)
                Text("Split across ${message.shares.size} members · ${message.approvalStatus}", color = t.muted, style = MaterialTheme.typography.labelSmall)
                message.shares.entries.take(4).forEach { (uid, amount) ->
                    Row { Text(if (uid == message.payerUid) "${message.payerName} (payer)" else "Member ${uid.take(6)}", Modifier.weight(1f), color = t.muted); Text("₹${money(amount)}", color = t.onSurface, fontFamily = FontFamily.Monospace) }
                }
                TextButton(onClick = { onDetails(message) }, modifier = Modifier.align(Alignment.End)) { Text("View details") }
            }
        }
        is ChatMessage.SettlementRequest -> Surface(
            Modifier.fillMaxWidth().border(1.dp, t.debtor.copy(alpha = .5f), RoundedCornerShape(t.radius)),
            color = t.surface, shape = RoundedCornerShape(t.radius)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("UPI SETTLEMENT", color = t.primary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text("${message.payerName} → ${message.payeeName}", color = t.onSurface)
                Text("₹${money(message.amount)}", color = t.onSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                Text(if (message.status == "settled") "Paid · ${message.transactionReference}" else "Awaiting payment", color = t.muted)
                if (message.status == "pending") Button(onClick = { onPay(message) }, enabled = message.payeeUpiId.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Pay via UPI") }
            }
        }
        is ChatMessage.AIDiplomatNudge -> {
            val activePersona = runCatching { PanguPersona.valueOf(message.persona) }.getOrDefault(LocalPanguPersona.current)
            val label = when (activePersona) {
                PanguPersona.AI_DIPLOMAT -> "🤝 Friendly diplomatic note"
                PanguPersona.SPACE_BOUNTY -> "🚀 Galactic balance alert"
                PanguPersona.ZERO_CLICK_AUTOPILOT -> "⚡ Auto-Pilot update"
                PanguPersona.FRIENDSHIP_SHIELD -> "🛡 Friendship Shield"
                PanguPersona.PROFESSIONAL_STANDARD -> "Pangu assistant"
            }
            Surface(color = t.primary.copy(alpha = .09f), shape = RoundedCornerShape(t.radius),
                border = BorderStroke(1.dp, t.primary.copy(alpha = .35f))) {
                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(label, color = t.primary, fontWeight = FontWeight.Bold)
                    Text(message.text, color = t.onSurface)
                    if (message.relatedAmount > 0) Text("₹${money(message.relatedAmount)}", color = t.primary, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

private fun money(value: Double): String = NumberFormat.getNumberInstance(Locale("en", "IN"))
    .apply { minimumFractionDigits = 2; maximumFractionDigits = 2 }.format(value)
