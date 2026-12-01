package com.splitmate.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseApp.initializeApp(this)
        setContent { MaterialTheme { SplitMateApp() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitMateApp() {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var uid by remember { mutableStateOf(auth.currentUser?.uid.orEmpty()) }
    var displayName by remember { mutableStateOf("") }
    var groups by remember { mutableStateOf(listOf<Group>()) }
    var selected by remember { mutableStateOf<Group?>(null) }
    var expenses by remember { mutableStateOf(listOf<Expense>()) }
    var groupName by remember { mutableStateOf("") }
    var joinCode by remember { mutableStateOf("") }
    var expenseTitle by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var payer by remember { mutableStateOf("") }
    var splitMode by remember { mutableStateOf("Equal") }
    var customShares by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Connecting to cloud…") }
    var busy by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }

    suspend fun loadGroups(userId: String) {
        val snap = db.collection("groups").whereArrayContains("memberIds", userId).get().await()
        groups = snap.documents.map { d ->
            val memberIds = d.get("memberIds") as? List<String> ?: emptyList()
            val names = d.get("memberNames") as? Map<String, String> ?: emptyMap()
            Group(d.id, d.getString("name") ?: "Group", d.getString("inviteCode") ?: "",
                memberIds.map { Friend(it, names[it] ?: "Friend") })
        }
        // Create private lookup records for older groups that predate invite records.
        groups.filter { it.inviteCode.isNotBlank() }.forEach { group ->
            val inviteRef = db.collection("invites").document(group.inviteCode)
            if (!inviteRef.get().await().exists()) {
                inviteRef.set(mapOf("groupId" to group.id, "groupName" to group.name, "inviteCode" to group.inviteCode)).await()
            }
        }
    }
    suspend fun loadExpenses(group: Group) {
        val snap = db.collection("groups").document(group.id).collection("expenses").orderBy("createdAt").get().await()
        expenses = snap.documents.map { d ->
            Expense(d.id, d.getString("title") ?: "", d.getDouble("amount") ?: 0.0,
                d.getString("paidBy") ?: "", d.getString("paidByName") ?: "",
                (d.get("shares") as? Map<String, Double>) ?: emptyMap(),
                d.getLong("createdAt") ?: 0L)
        }
    }

    LaunchedEffect(Unit) {
        try {
            if (auth.currentUser == null) auth.signInAnonymously().await()
            uid = auth.currentUser!!.uid
            status = "Cloud connected"
            loadGroups(uid)
        } catch (e: Exception) { status = "Firebase setup needed: ${e.localizedMessage}" }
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

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("Pangu", style = MaterialTheme.typography.headlineLarge)
                Text("Split expenses with friends", style = MaterialTheme.typography.bodyMedium)
            }
            Button(
                onClick = {
                    selected = null
                    expenses = emptyList()
                    status = "Home"
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32), contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) { Text("⌂ Home") }
            Button(
                onClick = { showExitDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828), contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) { Text("↪ Exit") }
        }
        Text(status, style = MaterialTheme.typography.labelSmall)
        if (selected == null) {
            OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Your display name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = groupName, onValueChange = { groupName = it }, label = { Text("New group name") }, modifier = Modifier.fillMaxWidth())
            Button(enabled = !busy && uid.isNotBlank() && groupName.isNotBlank() && displayName.isNotBlank(), onClick = {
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
            Button(enabled = !busy && joinCode.length == 6 && displayName.isNotBlank(), onClick = {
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
                            loadGroups(uid)
                            val joined = groups.firstOrNull { it.id == groupId } ?: error("Group joined, but could not refresh its details")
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
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(groups) { g ->
                    Card(onClick = { selected = g; scope.launch { try { loadExpenses(g) } catch (e: Exception) { status = e.localizedMessage ?: "Load failed" } } }, modifier = Modifier.fillMaxWidth()) {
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
            Button(onClick = { shareText("Join my SplitMate group '${g.name}' with invite code ${g.inviteCode}.") }, modifier = Modifier.fillMaxWidth()) { Text("Share group invite") }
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
            if (splitMode == "Custom") {
                OutlinedTextField(value = customShares, onValueChange = { customShares = it }, label = { Text("Custom shares: amount per member, comma-separated in member order") }, modifier = Modifier.fillMaxWidth())
                Text("Example for 3 members: 100,150,50", style = MaterialTheme.typography.labelSmall)
            }
            Button(enabled = !busy && expenseTitle.isNotBlank() && (amount.toDoubleOrNull() ?: 0.0) > 0 && g.members.isNotEmpty(), onClick = {
                scope.launch {
                    busy = true
                    try {
                        val total = amount.toDouble()
                        val shares = if (splitMode == "Equal") {
                            val each = total / g.members.size
                            g.members.mapIndexed { i, m -> m.uid to if (i == g.members.lastIndex) total - each * i else each }.toMap()
                        } else {
                            val values = customShares.split(",").map { it.trim().toDouble() }
                            require(values.size == g.members.size) { "Enter one share for each member in displayed order" }
                            require(abs(values.sum() - total) < 0.01) { "Custom shares must add up to the total" }
                            g.members.mapIndexed { i, m -> m.uid to values[i] }.toMap()
                        }
                        db.collection("groups").document(g.id).collection("expenses").add(
                            mapOf("title" to expenseTitle.trim(), "amount" to total, "paidBy" to payerId,
                                "paidByName" to payerName, "shares" to shares, "createdAt" to System.currentTimeMillis())
                        ).await()
                        expenseTitle = ""; amount = ""; customShares = ""; loadExpenses(g); status = "Expense saved to cloud"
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
            g.members.forEach { m ->
                val v = net[m.uid] ?: 0.0
                Text("${m.name}: ${if (v >= 0) "gets back" else "owes"} ₹${"%.2f".format(abs(v))}")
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
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(expenses.reversed()) { e ->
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
