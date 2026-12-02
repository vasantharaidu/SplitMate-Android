package com.splitmate.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class Friend(val uid: String = "", val name: String = "")
data class Expense(
    val id: String = "", val title: String = "", val amount: Double = 0.0,
    val paidBy: String = "", val paidByName: String = "", val shares: Map<String, Double> = emptyMap(),
    val createdAt: Long = System.currentTimeMillis()
)
data class Group(val id: String = "", val name: String = "", val inviteCode: String = "", val members: List<Friend> = emptyList())
data class Settlement(
    val id: String = "", val fromUid: String = "", val fromName: String = "",
    val toUid: String = "", val toName: String = "", val amount: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis()
)
data class SettlementSuggestion(val from: Friend, val to: Friend, val amount: Double)

private fun suggestSettlements(members: List<Friend>, balances: Map<String, Double>): List<SettlementSuggestion> {
    val debtors = members.mapNotNull { m ->
        val value = -(balances[m.uid] ?: 0.0)
        if (value > 0.01) m to value else null
    }.toMutableList()
    val creditors = members.mapNotNull { m ->
        val value = balances[m.uid] ?: 0.0
        if (value > 0.01) m to value else null
    }.toMutableList()
    val result = mutableListOf<SettlementSuggestion>()
    var debtorIndex = 0
    var creditorIndex = 0
    while (debtorIndex < debtors.size && creditorIndex < creditors.size) {
        val debtor = debtors[debtorIndex]
        val creditor = creditors[creditorIndex]
        val payment = minOf(debtor.second, creditor.second)
        if (payment > 0.01) result.add(SettlementSuggestion(debtor.first, creditor.first, payment))
        debtors[debtorIndex] = debtor.first to (debtor.second - payment)
        creditors[creditorIndex] = creditor.first to (creditor.second - payment)
        if (debtors[debtorIndex].second < 0.01) debtorIndex++
        if (creditors[creditorIndex].second < 0.01) creditorIndex++
    }
    return result
}

class MainActivity : ComponentActivity() {
    private val pendingInviteCode = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingInviteCode.value = intent?.data?.getQueryParameter("code")
        FirebaseApp.initializeApp(this)
        setContent { MaterialTheme { SplitMateApp(pendingInviteCode) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingInviteCode.value = intent.data?.getQueryParameter("code")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitMateApp(pendingInviteCode: MutableStateFlow<String?>) {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("pangu_preferences", android.content.Context.MODE_PRIVATE) }
    val inviteCodeFromLink by pendingInviteCode.collectAsState()
    var uid by remember { mutableStateOf(auth.currentUser?.uid.orEmpty()) }
    var displayName by remember { mutableStateOf("") }
    var groups by remember { mutableStateOf(listOf<Group>()) }
    var selected by remember { mutableStateOf<Group?>(null) }
    var expenses by remember { mutableStateOf(listOf<Expense>()) }
    var settlements by remember { mutableStateOf(listOf<Settlement>()) }
    var groupName by remember { mutableStateOf("") }
    var joinCode by remember { mutableStateOf("") }
    var expenseTitle by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var payer by remember { mutableStateOf("") }
    var splitMode by remember { mutableStateOf("Equal") }
    var customShareMode by remember { mutableStateOf("Amount") }
    var customShareInputs by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var status by remember { mutableStateOf("Connecting to cloud…") }
    var busy by remember { mutableStateOf(false) }
    var loadingGroups by remember { mutableStateOf(true) }
    var showExitDialog by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }

    suspend fun loadGroups(userId: String): List<Group> {
        val snap = db.collection("groups").whereArrayContains("memberIds", userId).get().await()
        val loadedGroups = snap.documents.map { d ->
            val memberIds = d.get("memberIds") as? List<String> ?: emptyList()
            val names = d.get("memberNames") as? Map<String, String> ?: emptyMap()
            Group(d.id, d.getString("name") ?: "Group", d.getString("inviteCode") ?: "",
                memberIds.map { Friend(it, names[it] ?: "Friend") })
        }
        groups = loadedGroups
        return loadedGroups
    }
    suspend fun loadExpenses(group: Group) {
        val snap = db.collection("groups").document(group.id).collection("expenses").orderBy("createdAt").get().await()
        expenses = snap.documents.map { d ->
            Expense(d.id, d.getString("title") ?: "", d.getDouble("amount") ?: 0.0,
                d.getString("paidBy") ?: "", d.getString("paidByName") ?: "",
                (d.get("shares") as? Map<String, Double>) ?: emptyMap(),
                d.getLong("createdAt") ?: 0L)
        }
        val settlementSnap = db.collection("groups").document(group.id)
            .collection("settlements").orderBy("createdAt").get().await()
        settlements = settlementSnap.documents.map { d ->
            Settlement(
                id = d.id,
                fromUid = d.getString("fromUid") ?: "",
                fromName = d.getString("fromName") ?: "",
                toUid = d.getString("toUid") ?: "",
                toName = d.getString("toName") ?: "",
                amount = d.getDouble("amount") ?: 0.0,
                createdAt = d.getLong("createdAt") ?: 0L
            )
        }
    }

    LaunchedEffect(inviteCodeFromLink) {
        if (!inviteCodeFromLink.isNullOrBlank()) {
            joinCode = inviteCodeFromLink!!
            status = "Invite link received. Enter your name, then tap Join group."
            pendingInviteCode.value = null
        }
    }

    LaunchedEffect(Unit) {
        loadingGroups = true
        status = "Connecting to cloud…"
        try {
            if (auth.currentUser == null) auth.signInAnonymously().await()
            uid = auth.currentUser!!.uid
            val loadedGroups = loadGroups(uid)
            val lastGroupId = preferences.getString("last_group_id", null)
            val lastGroup = loadedGroups.firstOrNull { it.id == lastGroupId }
            if (lastGroup != null) {
                selected = lastGroup
                status = "Restoring ${lastGroup.name}…"
                loadExpenses(lastGroup)
                status = "Cloud connected • ${lastGroup.name} restored"
            } else {
                if (!lastGroupId.isNullOrBlank()) preferences.edit().remove("last_group_id").apply()
                status = "Cloud connected • ${loadedGroups.size} group(s) loaded"
            }
        } catch (e: Exception) {
            status = "Couldn’t load your cloud data. Your data has not been deleted. Check your connection and retry. ${e.localizedMessage ?: ""}"
        } finally {
            loadingGroups = false
        }
    }

    LaunchedEffect(selected?.id) {
        selected?.id?.let { preferences.edit().putString("last_group_id", it).apply() }
    }

    fun shareText(text: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, "Share with friends"))
    }

    fun csvExport() {
        val g = selected ?: return
        val header = "Date,Expense,Amount,Paid by,Friend,Share\n"
        val rows = expenses.flatMap { e ->
            e.shares.map { (memberId, share) ->
                val member = g.members.firstOrNull { it.uid == memberId }?.name ?: "Friend"
                "${SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(e.createdAt))},\"${e.title.replace("\"","\"\"")}\",${e.amount},${e.paidByName},$member,$share"
            }
        }.joinToString("\n")
        shareText(header + rows)
    }

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("Pangu", style = MaterialTheme.typography.headlineLarge)
                Text("Split expenses with friends", style = MaterialTheme.typography.bodyMedium)
            }
            Box {
                Button(
                    onClick = { menuExpanded = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) { Text("☰", style = MaterialTheme.typography.titleLarge) }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("⌂  Home", color = Color(0xFF2E7D32)) },
                        onClick = {
                            menuExpanded = false
                            selected = null
                            expenses = emptyList()
                            settlements = emptyList()
                            status = "Home"
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("↪  Exit", color = Color(0xFFC62828)) },
                        onClick = {
                            menuExpanded = false
                            showExitDialog = true
                        }
                    )
                }
            }
        }
        Text(status, style = MaterialTheme.typography.labelSmall)
        if (selected == null) {
            OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Your display name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = groupName, onValueChange = { groupName = it }, label = { Text("New group name") }, modifier = Modifier.fillMaxWidth())
            Button(enabled = !loadingGroups && !busy && uid.isNotBlank() && groupName.isNotBlank() && displayName.isNotBlank(), onClick = {
                scope.launch {
                    busy = true
                    try {
                        val code = (100000..999999).random().toString()
                        val data = mapOf("name" to groupName.trim(), "inviteCode" to code,
                            "memberIds" to listOf(uid), "memberNames" to mapOf(uid to displayName.trim()),
                            "createdAt" to System.currentTimeMillis())
                        val ref = db.collection("groups").document()
                        ref.set(data).await()
                        db.collection("invites").document(code).set(
                            mapOf("groupId" to ref.id, "groupName" to groupName.trim(), "inviteCode" to code)
                        ).await()
                        val g = Group(ref.id, groupName.trim(), code, listOf(Friend(uid, displayName.trim())))
                        groups = groups + g; groupName = ""; selected = g
                        status = "Group created"
                    } catch (e: Exception) { status = e.localizedMessage ?: "Could not create group" }
                    busy = false
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Create group") }
            OutlinedTextField(value = joinCode, onValueChange = { joinCode = it }, label = { Text("Join with invite code") }, modifier = Modifier.fillMaxWidth())
            Button(enabled = !loadingGroups && !busy && joinCode.length == 6 && displayName.isNotBlank(), onClick = {
                scope.launch {
                    busy = true
                    try {
                        val code = joinCode.trim()
                        val invite = db.collection("invites").document(code).get().await()
                        if (!invite.exists() || invite.getString("inviteCode") != code) error("Invite code not found")
                        val groupId = invite.getString("groupId") ?: error("Invalid invite")
                        val groupRef = db.collection("groups").document(groupId)
                        val existing = groups.firstOrNull { it.id == groupId }
                        if (existing != null) {
                            selected = existing
                            loadExpenses(existing)
                            joinCode = ""
                            status = "You are already a member of this group"
                        } else {
                            groupRef.update(
                                mapOf(
                                    "memberIds" to com.google.firebase.firestore.FieldValue.arrayUnion(uid),
                                    "memberNames.$uid" to displayName.trim()
                                )
                            ).await()
                            val refreshedGroups = loadGroups(uid)
                            val joined = refreshedGroups.firstOrNull { it.id == groupId } ?: error("Group joined, but could not refresh its details")
                            selected = joined
                            loadExpenses(joined)
                            joinCode = ""
                            status = "Joined group"
                        }
                    } catch (e: Exception) { status = e.localizedMessage ?: "Could not join group" }
                    busy = false
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Join group") }
            Text("Your groups", style = MaterialTheme.typography.titleLarge)
            if (loadingGroups) {
                Text("Loading your saved groups…", style = MaterialTheme.typography.bodyMedium)
            } else if (groups.isEmpty() && status.startsWith("Couldn’t load")) {
                Text("Groups could not be loaded. Do not create a new group yet; retry after checking your internet connection.", color = MaterialTheme.colorScheme.error)
            } else if (groups.isEmpty()) {
                Text("No groups found for this account. Existing groups are not deleted; check that you are using the same account/device session.", style = MaterialTheme.typography.bodySmall)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                groups.forEach { g ->
                    Card(onClick = {
                        selected = g
                        expenses = emptyList()
                        settlements = emptyList()
                        status = "Loading ${g.name}…"
                        scope.launch {
                            try {
                                loadExpenses(g)
                                status = "Cloud connected • ${g.name}"
                            } catch (e: Exception) {
                                status = "Couldn’t load this group’s expenses. Cloud data was not deleted. ${e.localizedMessage ?: ""}"
                            }
                        }
                    }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(g.name, style = MaterialTheme.typography.titleMedium)
                            Text("${g.members.size} members • Invite code ${g.inviteCode}")
                        }
                    }
                }
            }
        } else {
            val g = selected!!
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(g.name, style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { selected = null }) { Text("All groups") }
            }
            Text("Invite code: ${g.inviteCode}")
            Button(onClick = {
                val joinLink = "pangu://join?code=${g.inviteCode}"
                val apkLink = "https://github.com/vasantharaidu/SplitMate-Android/releases/latest/download/Pangu.apk"
                shareText(
                    "Join my Pangu group '${g.name}'.\\n\\n" +
                    "If Pangu is installed, tap this invite link: ${joinLink}\\n\\n" +
                    "Download Pangu APK: ${apkLink}\\n" +
                    "After installing, tap the invite link again.\\n\\n" +
                    "Invite code: ${g.inviteCode}\\n" +
                    "Google Play version: Coming soon"
                )
            }, modifier = Modifier.fillMaxWidth()) { Text("Share group invite") }
            OutlinedTextField(value = expenseTitle, onValueChange = { expenseTitle = it }, label = { Text("Expense description") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = amount, onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Amount (₹)") }, modifier = Modifier.fillMaxWidth())
            var payerId by remember(g.id) { mutableStateOf(uid) }
            var payerName by remember(g.id) { mutableStateOf(g.members.firstOrNull { it.uid == uid }?.name ?: "Me") }
            var expanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                OutlinedTextField(value = payerName, onValueChange = {}, readOnly = true, label = { Text("Paid by") }, modifier = Modifier.menuAnchor().fillMaxWidth())
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    g.members.forEach { m -> DropdownMenuItem(text = { Text(m.name) }, onClick = { payerId = m.uid; payerName = m.name; expanded = false }) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = splitMode == "Equal", onClick = { splitMode = "Equal" }, label = { Text("Equal split") })
                FilterChip(selected = splitMode == "Custom", onClick = { splitMode = "Custom" }, label = { Text("Custom split") })
            }
            val totalAmount = amount.toDoubleOrNull() ?: 0.0
            val customEnteredTotal = g.members.sumOf { member -> customShareInputs[member.uid]?.toDoubleOrNull() ?: 0.0 }
            val customExpectedTotal = if (customShareMode == "Percentage") 100.0 else totalAmount
            val customSplitValid = splitMode != "Custom" || (
                g.members.isNotEmpty() &&
                g.members.all { member ->
                    val value = customShareInputs[member.uid]?.toDoubleOrNull()
                    value != null && value >= 0.0 && (customShareMode != "Percentage" || value <= 100.0)
                } && abs(customEnteredTotal - customExpectedTotal) < 0.01
            )
            if (splitMode == "Custom") {
                Text("Custom split by member", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = customShareMode == "Amount", onClick = { customShareMode = "Amount" }, label = { Text("Share amount ₹") })
                    FilterChip(selected = customShareMode == "Percentage", onClick = { customShareMode = "Percentage" }, label = { Text("Share %") })
                }
                g.members.forEach { member ->
                    val entered = customShareInputs[member.uid].orEmpty()
                    val enteredValue = entered.toDoubleOrNull() ?: 0.0
                    val shareAmount = if (customShareMode == "Percentage") totalAmount * enteredValue / 100.0 else enteredValue
                    val sharePercent = if (totalAmount > 0.0) shareAmount / totalAmount * 100.0 else 0.0
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(member.name, style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = entered,
                                onValueChange = { value ->
                                    if (value.isEmpty() || value.matches(Regex("^[0-9]*(\\.[0-9]{0,2})?$"))) {
                                        customShareInputs = customShareInputs + (member.uid to value)
                                    }
                                },
                                label = { Text(if (customShareMode == "Percentage") "Share percentage (%)" else "Share amount (₹)") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            Text("Share value: ₹${"%.2f".format(shareAmount)}  •  ${"%.2f".format(sharePercent)}%", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Text("Entered total: ${"%.2f".format(customEnteredTotal)} ${if (customShareMode == "Percentage") "%" else "₹"} / ${"%.2f".format(customExpectedTotal)} ${if (customShareMode == "Percentage") "%" else "₹"}", style = MaterialTheme.typography.labelMedium)
                Text(
                    if (customSplitValid) "Custom split total matches." else "Shares must add up to ${"%.2f".format(customExpectedTotal)} ${if (customShareMode == "Percentage") "%" else "₹"}.",
                    color = if (customSplitValid) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Button(enabled = !busy && expenseTitle.isNotBlank() && totalAmount > 0 && g.members.isNotEmpty() && customSplitValid, onClick = {
                scope.launch {
                    busy = true
                    try {
                        val total = totalAmount
                        val shares = if (splitMode == "Equal") {
                            val each = total / g.members.size
                            g.members.mapIndexed { i, m -> m.uid to if (i == g.members.lastIndex) total - each * i else each }.toMap()
                        } else {
                            val enteredValues = g.members.map { m -> customShareInputs[m.uid]?.toDoubleOrNull() ?: error("Enter a share for ${m.name}") }
                            val expected = if (customShareMode == "Percentage") 100.0 else total
                            require(abs(enteredValues.sum() - expected) < 0.01) {
                                "Custom shares must add up to ${"%.2f".format(expected)} ${if (customShareMode == "Percentage") "%" else "₹"}"
                            }
                            g.members.mapIndexed { i, m ->
                                m.uid to if (customShareMode == "Percentage") total * enteredValues[i] / 100.0 else enteredValues[i]
                            }.toMap()
                        }
                        db.collection("groups").document(g.id).collection("expenses").add(
                            mapOf("title" to expenseTitle.trim(), "amount" to total, "paidBy" to payerId,
                                "paidByName" to payerName, "shares" to shares, "createdAt" to System.currentTimeMillis())
                        ).await()
                        expenseTitle = ""; amount = ""; customShareInputs = emptyMap(); loadExpenses(g); status = "Expense saved to cloud"
                    } catch (e: Exception) { status = e.localizedMessage ?: "Could not save expense" }
                    busy = false
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Add expense") }
            Text("Balances", style = MaterialTheme.typography.titleLarge)
            val net = g.members.associate { it.uid to 0.0 }.toMutableMap()
            expenses.forEach { e ->
                net[e.paidBy] = (net[e.paidBy] ?: 0.0) + e.amount
                e.shares.forEach { (id, share) -> net[id] = (net[id] ?: 0.0) - share }
            }
            // A completed payment reduces the debtor's outstanding debt and the creditor's receivable.
            settlements.forEach { payment ->
                net[payment.fromUid] = (net[payment.fromUid] ?: 0.0) + payment.amount
                net[payment.toUid] = (net[payment.toUid] ?: 0.0) - payment.amount
            }
            val suggestions = suggestSettlements(g.members, net)
            g.members.forEach { m ->
                val v = net[m.uid] ?: 0.0
                Text("${m.name}: ${if (v >= 0) "gets back" else "owes"} ₹${"%.2f".format(abs(v))}")
            }
            Text("Settle up", style = MaterialTheme.typography.titleLarge)
            if (suggestions.isEmpty()) {
                Text("All balances are settled. No payments are due.", color = Color(0xFF2E7D32))
            } else {
                suggestions.forEach { suggestion ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${suggestion.from.name} pays ${suggestion.to.name}", style = MaterialTheme.typography.titleMedium)
                            Text("₹${"%.2f".format(suggestion.amount)}", style = MaterialTheme.typography.titleLarge)
                            Button(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        db.collection("groups").document(g.id).collection("settlements").add(
                                            mapOf(
                                                "fromUid" to suggestion.from.uid,
                                                "fromName" to suggestion.from.name,
                                                "toUid" to suggestion.to.uid,
                                                "toName" to suggestion.to.name,
                                                "amount" to suggestion.amount,
                                                "recordedBy" to uid,
                                                "createdAt" to System.currentTimeMillis()
                                            )
                                        ).await()
                                        loadExpenses(g)
                                        status = "Settlement recorded"
                                    } catch (e: Exception) {
                                        status = e.localizedMessage ?: "Could not record settlement"
                                    }
                                    busy = false
                                }
                            }) { Text("Record payment") }
                        }
                    }
                }
            }
            Text("Settlement history • ${settlements.size}", style = MaterialTheme.typography.titleLarge)
            if (settlements.isEmpty()) {
                Text("No settlements recorded yet.", style = MaterialTheme.typography.bodySmall)
            } else {
                settlements.reversed().forEach { payment ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp)) {
                            Text("${payment.fromName} paid ${payment.toName}", style = MaterialTheme.typography.titleMedium)
                            Text("₹${"%.2f".format(payment.amount)}")
                            Text(SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(payment.createdAt)),
                                style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { csvExport() }) { Text("Export / share CSV") }
                OutlinedButton(onClick = {
                    val summary = buildString {
                        append("SplitMate • ${g.name}\n")
                        net.forEach { (id, value) ->
                            val n = g.members.firstOrNull { it.uid == id }?.name ?: "Friend"
                            append("$n: ${if (value >= 0) "gets back" else "owes"} ₹${"%.2f".format(abs(value))}\n")
                        }
                    }
                    shareText(summary)
                }) { Text("WhatsApp / share") }
            }
            Text("Expenses • ${expenses.size}", style = MaterialTheme.typography.titleLarge)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                expenses.reversed().forEach { e ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(e.title, style = MaterialTheme.typography.titleMedium)
                            Text("₹${"%.2f".format(e.amount)} • paid by ${e.paidByName}")
                            Text(SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(e.createdAt)))
                        }
                    }
                }
            }
        }
        if (showExitDialog) {
            AlertDialog(
                onDismissRequest = { showExitDialog = false },
                title = { Text("Exit Pangu?") },
                text = { Text("Are you sure you want to close the application?") },
                confirmButton = {
                    TextButton(onClick = {
                        showExitDialog = false
                        (context as? Activity)?.finishAffinity()
                    }) { Text("Exit") }
                },
                dismissButton = {
                    TextButton(onClick = { showExitDialog = false }) { Text("Cancel") }
                }
            )
        }
    }
}
