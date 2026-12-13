package com.splitmate.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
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
val LocalPanguPersona = staticCompositionLocalOf { PanguPersona.FRIENDLY_COMPANION }
private val PanguTabularStyle = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun PanguChatScreen(
    viewModel: PanguChatViewModel,
    onUpiPayment: (ChatMessage.SettlementRequest) -> Unit,
    onReceiptScan: (String) -> Unit = {},
    onQuickSplit: (Long?, String) -> Unit = { _, _ -> },
    onRequestSettlement: () -> Unit = {},
    onExpenseDetails: (ChatMessage.ExpenseCard) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val c = MaterialTheme.colorScheme
    val context = androidx.compose.ui.platform.LocalContext.current
    val settings by PanguThemeSettingsStore.settings(context).collectAsState(initial = PanguThemeSettings())
    val tokens = remember(c) {
        PanguChatTokens(c.background, c.surface, c.primary, c.onSurface, c.onSurfaceVariant,
            c.outline, c.tertiary, c.error)
    }
    CompositionLocalProvider(LocalPanguTokens provides tokens, LocalPanguPersona provides settings.persona) {
        PanguChatBody(viewModel, onUpiPayment, onReceiptScan, onQuickSplit,
            onRequestSettlement, onExpenseDetails, modifier)
    }
}

@Composable
private fun PanguChatBody(
    viewModel: PanguChatViewModel,
    onUpiPayment: (ChatMessage.SettlementRequest) -> Unit,
    onReceiptScan: (String) -> Unit,
    onQuickSplit: (Long?, String) -> Unit,
    onRequestSettlement: () -> Unit,
    onExpenseDetails: (ChatMessage.ExpenseCard) -> Unit,
    modifier: Modifier
) {
    val t = LocalPanguTokens.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val messages by viewModel.messagesFlow.collectAsState()
    val group by viewModel.groupFlow.collectAsState()
    val groupSpendPaise by viewModel.groupSpendPaise.collectAsState()
    val state by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var detectedPaise by remember { mutableStateOf<Long?>(null) }
    var scanStatus by remember { mutableStateOf<String?>(null) }
    var initialPositioned by remember { mutableStateOf(false) }

    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scanStatus = "Reading receipt…"
            runCatching { InputImage.fromFilePath(context, uri) }
                .onSuccess { image ->
                    TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(image)
                        .addOnSuccessListener { result ->
                            val extracted = result.text.trim()
                            if (extracted.isBlank()) {
                                scanStatus = "No readable text found. Try a clearer, well-lit receipt photo."
                            } else {
                                input = extracted
                                detectedPaise = Regex("(?:₹|Rs\\.?\\s*)([0-9,]+(?:\\.[0-9]{1,2})?)", RegexOption.IGNORE_CASE)
                                    .find(extracted)?.groupValues?.getOrNull(1)?.replace(",", "")?.toBigDecimalOrNull()
                                    ?.movePointRight(2)?.toLong()
                                scanStatus = "Receipt text extracted. Review it, then use Quick split or send."
                                onReceiptScan(extracted)
                            }
                        }
                        .addOnFailureListener { error ->
                            scanStatus = "Receipt scan failed: ${error.localizedMessage ?: "try another image"}"
                        }
                }
                .onFailure { error -> scanStatus = "Could not open receipt image: ${error.localizedMessage ?: "unsupported image"}" }
        }
    }

    LaunchedEffect(messages.size, state.isLoading) {
        if (!state.isLoading && messages.isNotEmpty() && !initialPositioned) {
            listState.scrollToItem(messages.lastIndex)
            initialPositioned = true
        }
    }

    LaunchedEffect(listState, messages.size, state.hasMore, state.loadingOlder, initialPositioned) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collectLatest { index ->
                if (initialPositioned && index <= 1 && messages.isNotEmpty() && state.hasMore && !state.loadingOlder) {
                    viewModel.loadOlderMessages()
                }
            }
    }

    val myBalancePaise = group?.netBalances?.get(viewModel.currentUid) ?: 0L
    Column(modifier.fillMaxSize().background(t.background)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            color = t.surface,
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(1.dp, t.outline.copy(alpha = .45f)),
            tonalElevation = 2.dp,
            shadowElevation = 2.dp
        ) {
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        Modifier.size(52.dp).background(t.primary.copy(alpha = .16f), androidx.compose.foundation.shape.CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            (group?.name ?: "G").take(1).uppercase(),
                            color = t.primary,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            group?.name ?: "Group chat",
                            color = t.onSurface,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(7.dp).background(if (state.isOnline) t.creditor else t.muted, androidx.compose.foundation.shape.CircleShape))
                            Text(
                                "${group?.members?.size ?: 0} members  ·  ${if (state.isOnline) "Connected" else "Offline · syncing later"}",
                                color = t.muted,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        color = t.background,
                        shape = RoundedCornerShape(17.dp)
                    ) {
                        Column(Modifier.padding(horizontal = 13.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("YOUR BALANCE", color = t.muted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                when { myBalancePaise > 0L -> "+₹${money(myBalancePaise)}"; myBalancePaise < 0L -> "−₹${money(-myBalancePaise)}"; else -> "Settled" },
                                color = if (myBalancePaise >= 0L) t.creditor else t.debtor,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        color = t.primary.copy(alpha = .10f),
                        shape = RoundedCornerShape(17.dp)
                    ) {
                        Column(Modifier.padding(horizontal = 13.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("GROUP SPEND", color = t.muted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "₹${money(groupSpendPaise)}",
                                color = t.onSurface,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = t.outline.copy(alpha = .65f))
        if (state.isLoading && messages.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(), state = listState,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.loadingOlder) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                if (state.error != null) item {
                    Surface(color = t.debtor.copy(alpha = .10f), shape = RoundedCornerShape(12.dp)) {
                        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(state.error ?: "", color = t.onSurface, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { viewModel.dismissError() }) { Text("Dismiss") }
                        }
                    }
                }
                items(messages, key = { it.id }) { message ->
                    PanguMessageCard(message, viewModel.currentUid, onUpiPayment, onExpenseDetails)
                }
            }
        }
        if (scanStatus != null) {
            Text(scanStatus!!, Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                color = t.muted, style = MaterialTheme.typography.bodySmall)
        }
        if (detectedPaise != null) {
            Row(Modifier.fillMaxWidth().background(t.primary.copy(alpha = .10f)).padding(horizontal = 14.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("₹${money(detectedPaise!!)} detected · split it?", Modifier.weight(1f), color = t.onSurface, style = PanguTabularStyle)
                TextButton(onClick = { onQuickSplit(detectedPaise, input); detectedPaise = null }) { Text("Quick split") }
                TextButton(onClick = { detectedPaise = null }) { Text("×") }
            }
        }
        Surface(modifier = Modifier.fillMaxWidth(), color = t.surface, tonalElevation = 3.dp, shadowElevation = 5.dp) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Box {
                IconButton(onClick = { menuExpanded = true }) { Icon(Icons.Default.Add, "More actions", tint = t.primary) }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(text = { Text("Receipt scan") }, leadingIcon = { Icon(Icons.Default.ReceiptLong, null) },
                        onClick = { menuExpanded = false; receiptPicker.launch("image/*") })
                    DropdownMenuItem(text = { Text("Quick split") }, leadingIcon = { Icon(Icons.Default.CallSplit, null) },
                        onClick = { menuExpanded = false; onQuickSplit(detectedPaise, input) })
                    DropdownMenuItem(text = { Text("Request settlement") }, leadingIcon = { Icon(Icons.Default.Payments, null) },
                        onClick = { menuExpanded = false; onRequestSettlement() })
                }
            }
            OutlinedTextField(
                value = input,
                onValueChange = { value ->
                    input = value
                    detectedPaise = Regex("(?:₹|Rs\\.?\\s*)([0-9,]+(?:\\.[0-9]{1,2})?)", RegexOption.IGNORE_CASE)
                        .find(value)?.groupValues?.getOrNull(1)?.replace(",", "")?.toBigDecimalOrNull()
                        ?.movePointRight(2)?.toLong()
                },
                modifier = Modifier.weight(1f).heightIn(min = 54.dp), placeholder = { Text("Write a message…") },
                shape = RoundedCornerShape(24.dp), minLines = 1, maxLines = 5,
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = t.background, unfocusedContainerColor = t.background,
                    focusedBorderColor = t.primary.copy(alpha = .65f), unfocusedBorderColor = t.outline.copy(alpha = .7f)),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (input.isNotBlank() && !state.isPosting) {
                        viewModel.postMessage(input)
                        input = ""
                        detectedPaise = null
                    }
                })
            )
            FilledIconButton(enabled = input.isNotBlank() && !state.isPosting, onClick = {
                viewModel.postMessage(input)
                input = ""
                detectedPaise = null
            }, modifier = Modifier.size(50.dp), shape = androidx.compose.foundation.shape.CircleShape) {
                if (state.isPosting) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Icon(Icons.AutoMirrored.Filled.Send, "Send")
            }
        }
        }
    }
}

@Composable
private fun PanguMessageCard(
    message: ChatMessage,
    currentUid: String,
    onPay: (ChatMessage.SettlementRequest) -> Unit,
    onDetails: (ChatMessage.ExpenseCard) -> Unit
) {
    val t = LocalPanguTokens.current
    when (message) {
        is ChatMessage.Text -> {
            val mine = message.senderUid == currentUid
            Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!mine) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.size(25.dp).background(t.primary.copy(alpha = .16f), androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                        Text(message.senderName.take(1).uppercase(), color = t.primary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(message.senderName, color = t.muted, style = MaterialTheme.typography.labelSmall)
                }
                Surface(color = if (mine) t.primary.copy(alpha = .20f) else t.surface,
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = if (mine) 5.dp else 18.dp, bottomStart = if (mine) 18.dp else 5.dp),
                    border = BorderStroke(1.dp, t.outline.copy(alpha = .55f))) {
                    Column(Modifier.widthIn(max = 320.dp).padding(horizontal = 15.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(message.text, color = t.onSurface, style = MaterialTheme.typography.bodyLarge)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Text(SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(message.createdAt)) + if (message.isPending) " · Sending…" else "",
                                color = t.muted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        is ChatMessage.ExpenseCard -> Surface(
            Modifier.fillMaxWidth().border(1.dp, t.primary.copy(alpha = .5f), RoundedCornerShape(t.radius)),
            color = t.surface, shape = RoundedCornerShape(t.radius)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryIcon(message.category, 38.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(message.title, color = t.onSurface, fontWeight = FontWeight.Bold)
                        Text("${message.payerName} paid · ${message.category}", color = t.muted, style = MaterialTheme.typography.labelSmall)
                    }
                    Text("₹${money(message.totalPaise)}", color = t.onSurface, fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace, style = PanguTabularStyle)
                }
                message.items.take(5).forEach { item ->
                    Row {
                        Text("${item.name} × ${item.quantity}", Modifier.weight(1f), color = t.muted)
                        Text("₹${money((item.unitAmountPaise * item.quantity).toLong())}", color = t.onSurface,
                            fontFamily = FontFamily.Monospace, style = PanguTabularStyle)
                    }
                }
                HorizontalDivider(color = t.outline)
                Text("Member shares", color = t.muted, style = MaterialTheme.typography.labelSmall)
                message.sharesPaise.forEach { (uid, amount) ->
                    Row {
                        Text(if (uid == message.payerUid) "${message.payerName} (payer)" else "Member ${uid.take(7)}",
                            Modifier.weight(1f), color = t.muted)
                        Text("₹${money(amount)}", color = t.onSurface, fontFamily = FontFamily.Monospace,
                            style = PanguTabularStyle)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (message.isPending) "Waiting to sync" else message.approvalStatus,
                        Modifier.weight(1f), color = if (message.isPending) t.debtor else t.creditor,
                        style = MaterialTheme.typography.labelSmall)
                    TextButton(onClick = { onDetails(message) }) { Text("Details") }
                }
            }
        }
        is ChatMessage.SettlementRequest -> Surface(
            Modifier.fillMaxWidth().border(1.dp, t.debtor.copy(alpha = .5f), RoundedCornerShape(t.radius)),
            color = t.surface, shape = RoundedCornerShape(t.radius)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("UPI SETTLEMENT", color = t.primary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text("${message.payerName} → ${message.payeeName}", color = t.onSurface)
                Text("₹${money(message.amountPaise)}", color = t.onSurface,
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace)
                Text(if (message.isPending) "Confirming transaction…" else if (message.status == "settled")
                    "Paid · ${message.transactionReference}" else "Awaiting payment", color = t.muted)
                if (message.status == "pending") Button(onClick = { onPay(message) },
                    enabled = message.payeeUpiId.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Pay via UPI") }
            }
        }
        is ChatMessage.AIDiplomatNudge -> {
            val persona = LocalPanguPersona.current
            val heading = when (persona) {
                PanguPersona.FRIENDLY_COMPANION -> "A friendly note from Pangu"
                PanguPersona.PROFESSIONAL_ADVISOR -> "Pangu assistant"
                PanguPersona.PLAYFUL_FRIEND -> "A little Pangu nudge"
                PanguPersona.SMART_ANALYST -> "Pangu balance insight"
                PanguPersona.CALM_MINIMALIST -> "Pangu reminder"
                PanguPersona.PREMIUM_CONCIERGE -> "Your Pangu concierge"
            }
            Surface(color = t.primary.copy(alpha = .09f), shape = RoundedCornerShape(t.radius),
                border = BorderStroke(1.dp, t.primary.copy(alpha = .35f))) {
                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(heading, color = t.primary, fontWeight = FontWeight.Bold)
                    Text(message.text, color = t.onSurface)
                    if (message.relatedAmountPaise > 0L) Text("₹${money(message.relatedAmountPaise)}",
                        color = t.primary, fontFamily = FontFamily.Monospace, style = PanguTabularStyle)
                }
            }
        }
    }
}

private fun money(paise: Long): String = NumberFormat.getNumberInstance(Locale("en", "IN"))
    .apply { minimumFractionDigits = 2; maximumFractionDigits = 2 }
    .format(java.math.BigDecimal.valueOf(paise, 2))
