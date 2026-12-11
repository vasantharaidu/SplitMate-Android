package com.splitmate.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.Icon
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs

data class Friend(val uid: String = "", val name: String = "")
data class Expense(val id: String = "", val title: String = "", val amount: Double = 0.0, val paidBy: String = "", val paidByName: String = "", val shares: Map<String, Double> = emptyMap(), val createdAt: Long = System.currentTimeMillis(), val category: String = "Other")
data class Group(val id: String = "", val name: String = "", val inviteCode: String = "", val members: List<Friend> = emptyList(), val ownerUid: String = "")
data class Settlement(val id: String = "", val fromUid: String = "", val fromName: String = "", val toUid: String = "", val toName: String = "", val amount: Double = 0.0, val createdAt: Long = System.currentTimeMillis())
data class SettlementSuggestion(val from: Friend, val to: Friend, val amount: Double)

private val baseCategories = listOf("Food & Drinks", "Groceries", "Travel", "Transport", "Accommodation", "Shopping", "Entertainment", "Utilities", "Medical", "Rent", "Other")

private fun categorySymbol(name: String): String = when {
    name.contains("food", true) || name.contains("drink", true) -> "🍽️"
    name.contains("grocer", true) -> "🛒"
    name.contains("travel", true) || name.contains("transport", true) -> "🚆"
    name.contains("accommodation", true) || name.contains("hotel", true) -> "🏨"
    name.contains("shop", true) -> "🛍️"
    name.contains("entertainment", true) -> "🎬"
    name.contains("utilit", true) -> "💡"
    name.contains("medical", true) -> "🩺"
    name.contains("rent", true) -> "🏠"
    else -> "📦"
}

private fun settleSuggestions(members: List<Friend>, balances: Map<String, Double>): List<SettlementSuggestion> {
    val debtors = members.mapNotNull { m -> (-(balances[m.uid] ?: 0.0)).takeIf { it > .01 }?.let { m to it } }.toMutableList()
    val creditors = members.mapNotNull { m -> (balances[m.uid] ?: 0.0).takeIf { it > .01 }?.let { m to it } }.toMutableList()
    val out = mutableListOf<SettlementSuggestion>()
    var d = 0; var c = 0
    while (d < debtors.size && c < creditors.size) {
        val amount = minOf(debtors[d].second, creditors[c].second)
        out += SettlementSuggestion(debtors[d].first, creditors[c].first, amount)
        debtors[d] = debtors[d].first to (debtors[d].second - amount)
        creditors[c] = creditors[c].first to (creditors[c].second - amount)
        if (debtors[d].second < .01) d++
        if (creditors[c].second < .01) c++
    }
    return out
}

class MainActivity : ComponentActivity() {
    private val invite = MutableStateFlow<String?>(null)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        invite.value = intent?.data?.getQueryParameter("code")
        FirebaseApp.initializeApp(this)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF087F5B),
                    onPrimary = Color.White,
                    secondary = Color(0xFF247BA0),
                    background = Color(0xFFF5F8F7),
                    surface = Color.White
                )
            ) { PanguApp(invite) }
        }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent); setIntent(intent); invite.value = intent.data?.getQueryParameter("code")
    }
}

private enum class Page { HOME, GROUPS, DETAILS, CATEGORIES, CHARTS, EXPORT, SETTINGS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanguApp(inviteFlow: MutableStateFlow<String?>) {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("pangu_preferences", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val inviteCode by inviteFlow.collectAsState()
    var uid by remember { mutableStateOf(auth.currentUser?.uid.orEmpty()) }
    var myName by remember { mutableStateOf(prefs.getString("display_name", "") ?: "") }
    var accountEmail by remember { mutableStateOf("") }
    var accountPassword by remember { mutableStateOf("") }
    var groups by remember { mutableStateOf(listOf<Group>()) }
    var selected by remember { mutableStateOf<Group?>(null) }
    var expenses by remember { mutableStateOf(listOf<Expense>()) }
    var settlements by remember { mutableStateOf(listOf<Settlement>()) }
    var categories by remember { mutableStateOf(baseCategories) }
    var page by remember { mutableStateOf(Page.HOME) }
    var groupName by remember { mutableStateOf("") }
    var joinCode by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Food & Drinks") }
    var payerId by remember { mutableStateOf("") }
    var payerName by remember { mutableStateOf("") }
    var splitMode by remember { mutableStateOf("Equal") }
    var customMode by remember { mutableStateOf("Amount") }
    var customShares by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var categoryToAdd by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    var categoryMenu by remember { mutableStateOf(false) }
    var payerMenu by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var exitDialog by remember { mutableStateOf(false) }
    var confirmAddExpense by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var editTitle by remember { mutableStateOf("") }
    var editAmount by remember { mutableStateOf("") }
    var editCategory by remember { mutableStateOf("Other") }
    var editCategoryMenu by remember { mutableStateOf(false) }
    var confirmEditExpense by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Connecting to cloud…") }

    suspend fun refreshGroups(): List<Group> {
        val snap = db.collection("groups").whereArrayContains("memberIds", uid).get().await()
        val list = snap.documents.map { d ->
            val ids = d.get("memberIds") as? List<String> ?: emptyList()
            val names = d.get("memberNames") as? Map<String, String> ?: emptyMap()
            Group(d.id, d.getString("name") ?: "Group", d.getString("inviteCode") ?: "", ids.map { Friend(it, names[it] ?: "Friend") }, d.getString("ownerUid") ?: ids.firstOrNull().orEmpty())
        }
        groups = list
        return list
    }

    suspend fun refreshGroupData(g: Group) {
        val ref = db.collection("groups").document(g.id)
        val doc = ref.get().await()
        categories = (baseCategories + (doc.get("categories") as? List<String> ?: emptyList())).distinct()
        val es = ref.collection("expenses").orderBy("createdAt").get().await()
        val newExpenses = es.documents.map { d ->
            Expense(d.id, d.getString("title") ?: "", d.getDouble("amount") ?: 0.0, d.getString("paidBy") ?: "", d.getString("paidByName") ?: "", d.get("shares") as? Map<String, Double> ?: emptyMap(), d.getLong("createdAt") ?: 0L, d.getString("category") ?: "Other")
        }
        val ss = ref.collection("settlements").orderBy("createdAt").get().await()
        val newSettlements = ss.documents.map { d ->
            Settlement(d.id, d.getString("fromUid") ?: "", d.getString("fromName") ?: "", d.getString("toUid") ?: "", d.getString("toName") ?: "", d.getDouble("amount") ?: 0.0, d.getLong("createdAt") ?: 0L)
        }
        expenses = newExpenses
        settlements = newSettlements
    }

    fun openGroup(g: Group) {
        selected = g; page = Page.HOME; expenses = emptyList(); settlements = emptyList()
        message = "Loading ${g.name}…"
        scope.launch {
            try { refreshGroupData(g); message = "Cloud synced • ${g.name}" }
            catch (e: Exception) { message = "Could not load group. Your data was not deleted. ${e.localizedMessage}" }
        }
    }

    fun share(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
        context.startActivity(Intent.createChooser(intent, "Share with friends"))
    }

    val xlsxLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { uri ->
        if (uri != null) scope.launch { try {
            val g = selected ?: return@launch
            context.contentResolver.openOutputStream(uri)?.use { it.write(buildPanguXlsx(g.name, expenses, g.members)) }
            message = "Excel report exported"
        } catch (e: Exception) { message = "Excel export failed: ${e.localizedMessage}" } }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch { try {
            val g = selected ?: return@launch
            context.contentResolver.openOutputStream(uri)?.use { it.write(buildPanguPdf(g.name, expenses, g.members)) }
            message = "PDF report exported"
        } catch (e: Exception) { message = "PDF export failed: ${e.localizedMessage}" } }
    }

    LaunchedEffect(Unit) {
        try {
            if (auth.currentUser == null) auth.signInAnonymously().await()
            uid = auth.currentUser!!.uid
            val list = refreshGroups()
            val last = list.firstOrNull { it.id == prefs.getString("last_group_id", null) } ?: list.firstOrNull()
            if (last != null) { selected = last; page = Page.HOME; refreshGroupData(last); message = "Restored ${last.name}" }
            else message = "Cloud connected • ${list.size} group(s)"
        } catch (e: Exception) { message = "Cloud load failed; existing data is safe. ${e.localizedMessage}" }
        loading = false
    }
    LaunchedEffect(selected?.id) { selected?.id?.let { prefs.edit().putString("last_group_id", it).apply() } }
    LaunchedEffect(inviteCode) {
        if (!inviteCode.isNullOrBlank()) { joinCode = inviteCode!!; page = Page.HOME; inviteFlow.value = null; message = "Invite link received. Enter your name and join." }
    }

    val g = selected
    val balances = remember(g, expenses, settlements) {
        val net = (g?.members ?: emptyList()).associate { it.uid to 0.0 }.toMutableMap()
        expenses.forEach { e ->
            net[e.paidBy] = (net[e.paidBy] ?: 0.0) + e.amount
            e.shares.forEach { (id, share) -> net[id] = (net[id] ?: 0.0) - share }
        }
        settlements.forEach { s ->
            net[s.fromUid] = (net[s.fromUid] ?: 0.0) + s.amount
            net[s.toUid] = (net[s.toUid] ?: 0.0) - s.amount
        }
        net
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF075B46)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.pangu_logo),
                        contentDescription = "Pangu logo",
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Column {
                        Text("PANGU", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text("Shared expenses, simply settled", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD5EEE5))
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }) { Text("⋮", style = MaterialTheme.typography.headlineMedium, color = Color.White) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        @Composable
                        fun menuItem(label: String, destination: Page) {
                            DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; page = destination })
                        }
                        menuItem("Home", Page.HOME)
                        menuItem("Groups", Page.GROUPS)
                        if (g != null) {
                            menuItem("Group details / members", Page.DETAILS)
                            menuItem("Categories", Page.CATEGORIES)
                            menuItem("Charts & reports", Page.CHARTS)
                            menuItem("Export Excel / PDF", Page.EXPORT)
                        }
                        menuItem("Settings", Page.SETTINGS)
                        DropdownMenuItem(text = { Text("Exit") }, onClick = { menu = false; exitDialog = true })
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            FilterChip(selected = page == Page.HOME, onClick = { page = Page.HOME }, label = { Text("Home") })
            FilterChip(selected = page == Page.GROUPS, onClick = { page = Page.GROUPS }, label = { Text("Groups") })
            if (g != null) {
                FilterChip(selected = page == Page.DETAILS, onClick = { page = Page.DETAILS }, label = { Text("Expenses") })
                FilterChip(selected = page == Page.CHARTS, onClick = { page = Page.CHARTS }, label = { Text("Reports") })
            }
        }
        if (message.isNotBlank()) {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF4F0))) {
                Text(message, Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = MaterialTheme.typography.bodySmall, color = Color(0xFF075B46))
            }
        }

        when (page) {
            Page.HOME -> {
                if (g != null) {
                    Card(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(26.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF075B46)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("GROUP OVERVIEW", style = MaterialTheme.typography.labelMedium, color = Color(0xFFBDE5D7))
                            Text(g.name, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                            Text("${g.members.size} members  •  Invite code ${g.inviteCode}", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Text("Your shared spending, all in one place", style = MaterialTheme.typography.bodySmall, color = Color(0xFFD5EEE5))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Card(Modifier.weight(1f), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(2.dp)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("TOTAL SPENDING", style = MaterialTheme.typography.labelSmall, color = Color(0xFF64748B))
                                Text("₹${"%.2f".format(expenses.sumOf { it.amount })}", style = MaterialTheme.typography.titleLarge, color = Color(0xFF075B46))
                            }
                        }
                        Card(Modifier.weight(1f), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(2.dp)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("TRANSACTIONS", style = MaterialTheme.typography.labelSmall, color = Color(0xFF64748B))
                                Text("${expenses.size}", style = MaterialTheme.typography.titleLarge, color = Color(0xFF075B46))
                            }
                        }
                    }
                    Text("Quick actions", style = MaterialTheme.typography.titleLarge, color = Color(0xFF16352C))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { page = Page.DETAILS }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) { Text("＋ Add expense") }
                        OutlinedButton(onClick = { page = Page.DETAILS }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) { Text("Group details") }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { page = Page.CHARTS }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) { Text("Reports") }
                        OutlinedButton(onClick = { share("Join my Pangu group '${g.name}'.\nInvite code: ${g.inviteCode}") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) { Text("Share group") }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("Recent expenses", style = MaterialTheme.typography.titleLarge, color = Color(0xFF16352C))
                        TextButton(onClick = { page = Page.DETAILS }) { Text("View all") }
                    }
                    if (expenses.isEmpty()) {
                        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Text("No expenses yet. Add the first shared expense to get started.", Modifier.padding(18.dp), color = Color(0xFF64748B))
                        }
                    } else expenses.sortedByDescending { it.createdAt }.take(3).forEach { e ->
                        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(1.dp)) {
                            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                        Text(categorySymbol(e.category), style = MaterialTheme.typography.titleLarge)
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(e.title, style = MaterialTheme.typography.titleMedium, color = Color(0xFF16352C))
                                        Text("${e.category} • ${e.paidByName}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF64748B))
                                    }
                                }
                                Text("₹${"%.2f".format(e.amount)}", style = MaterialTheme.typography.titleMedium, color = Color(0xFF075B46))
                            }
                        }
                    }
                    TextButton(onClick = { page = Page.GROUPS }) { Text("View all groups (${groups.size}) →") }
                    Divider()
                } else {
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5EF))) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Icon(Icons.Outlined.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                            Column {
                                Text("Welcome to Pangu", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                                Text("Split together. Settle with clarity.", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                Text(if (g == null) "Set up your first group" else "Create or join another group", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(myName, { myName = it }, label = { Text("Your display name") }, modifier = Modifier.fillMaxWidth())
                Button(onClick = { prefs.edit().putString("display_name", myName.trim()).apply(); message = "Name saved" }, enabled = myName.isNotBlank()) { Text("Save name") }
                Divider()
                Text("Create a group", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(groupName, { groupName = it }, label = { Text("Group name") }, modifier = Modifier.fillMaxWidth())
                Button(enabled = !busy && !loading && groupName.isNotBlank() && myName.isNotBlank(), onClick = {
                    scope.launch {
                        busy = true
                        try {
                            val code = (100000..999999).random().toString()
                            val ref = db.collection("groups").document()
                            ref.set(mapOf("name" to groupName.trim(), "inviteCode" to code, "memberIds" to listOf(uid), "memberNames" to mapOf(uid to myName.trim()), "ownerUid" to uid, "createdAt" to System.currentTimeMillis(), "categories" to baseCategories)).await()
                            db.collection("invites").document(code).set(mapOf("groupId" to ref.id, "groupName" to groupName.trim(), "inviteCode" to code)).await()
                            val created = Group(ref.id, groupName.trim(), code, listOf(Friend(uid, myName.trim())), uid)
                            groups = groups + created; groupName = ""; selected = created; page = Page.HOME; refreshGroupData(created); message = "Group created"
                        } catch (e: Exception) { message = "Create failed: ${e.localizedMessage}" }
                        busy = false
                    }
                }, modifier = Modifier.fillMaxWidth()) { Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Icon(Icons.Outlined.GroupAdd, contentDescription = null); Text("Create group") } }
                Divider()
                Text("Join a group", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(joinCode, { joinCode = it.filter(Char::isDigit).take(6) }, label = { Text("6-digit invite code") }, modifier = Modifier.fillMaxWidth())
                Button(enabled = !busy && !loading && joinCode.length == 6 && myName.isNotBlank(), onClick = {
                    scope.launch {
                        busy = true
                        try {
                            val code = joinCode.trim()
                            val inv = db.collection("invites").document(code).get().await()
                            require(inv.exists() && inv.getString("inviteCode") == code) { "Invite code not found" }
                            val groupId = inv.getString("groupId") ?: error("Invalid invite")
                            db.collection("groups").document(groupId).update(mapOf("memberIds" to FieldValue.arrayUnion(uid), "memberNames.$uid" to myName.trim())).await()
                            val joined = refreshGroups().firstOrNull { it.id == groupId } ?: error("Group refresh failed")
                            prefs.edit().putString("display_name", myName.trim()).apply()
                            joinCode = ""; selected = joined; page = Page.HOME; refreshGroupData(joined); message = "Joined ${joined.name}"
                        } catch (e: Exception) { message = "Join failed: ${e.localizedMessage}" }
                        busy = false
                    }
                }, modifier = Modifier.fillMaxWidth()) { Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Icon(Icons.Outlined.Groups, contentDescription = null); Text("Join group") } }
                TextButton(onClick = { page = Page.GROUPS }) { Text("My groups (${groups.size}) →") }
            }

            Page.GROUPS -> {
                Text("Your groups", style = MaterialTheme.typography.headlineSmall)
                if (loading) CircularProgressIndicator()
                else if (groups.isEmpty()) Text("No groups linked to this account.")
                groups.forEach { item ->
                    Card(onClick = { openGroup(item) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium)
                            Text("${item.members.size} members • Invite ${item.inviteCode}")
                        }
                    }
                }
                Button(onClick = { page = Page.HOME }) { Text("Create / join group") }
            }

            Page.DETAILS -> {
                if (g == null) { Text("Select a group."); Button(onClick = { page = Page.GROUPS }) { Text("Groups") } }
                else {
                    Text(g.name, style = MaterialTheme.typography.headlineSmall)
                    Text("${g.members.size} members • ${expenses.size} expenses")
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text("Invite code", style = MaterialTheme.typography.labelMedium)
                            Text(g.inviteCode, style = MaterialTheme.typography.headlineMedium)
                            Button(onClick = { share("Join my Pangu group '${g.name}'.\nInvite link: pangu://join?code=${g.inviteCode}\nInvite code: ${g.inviteCode}\nDownload: https://github.com/vasantharaidu/SplitMate-Android/releases/latest/download/Pangu.apk") }, modifier = Modifier.fillMaxWidth()) { Text("Share invite") }
                        }
                    }
                    Text("Members", style = MaterialTheme.typography.titleLarge)
                    g.members.forEach { m ->
                        Card(Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(m.name, style = MaterialTheme.typography.titleMedium)
                                    Text(if (m.uid == g.ownerUid) "Group admin" else "Member")
                                    val b = balances[m.uid] ?: 0.0
                                    Text(if (b > .01) "Gets back ₹${"%.2f".format(b)}" else if (b < -.01) "Owes ₹${"%.2f".format(abs(b))}" else "Settled")
                                }
                                if (uid == g.ownerUid && m.uid != g.ownerUid) {
                                    TextButton(enabled = !busy, onClick = {
                                        val b = balances[m.uid] ?: 0.0
                                        if (abs(b) > .01) message = "Settle ${m.name}'s balance before removing."
                                        else scope.launch {
                                            busy = true
                                            try {
                                                db.collection("groups").document(g.id).update(mapOf("memberIds" to FieldValue.arrayRemove(m.uid), "memberNames.${m.uid}" to FieldValue.delete())).await()
                                                val updated = refreshGroups().firstOrNull { it.id == g.id } ?: error("Group missing after update")
                                                selected = updated; message = "${m.name} removed. Historical expenses are retained."
                                            } catch (e: Exception) { message = "Remove failed: ${e.localizedMessage}" }
                                            busy = false
                                        }
                                    }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                    if (uid == g.ownerUid) Text("Only the group admin can remove members. Members must have zero outstanding balance; historical expenses remain.", style = MaterialTheme.typography.bodySmall)
                    Text("Balances", style = MaterialTheme.typography.titleLarge)
                    g.members.forEach { m ->
                        val b = balances[m.uid] ?: 0.0
                        Text("${m.name}: ${if (b >= 0) "gets back" else "owes"} ₹${"%.2f".format(abs(b))}")
                    }
                    Divider()
                    Text("Add expense", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(title, { title = it }, label = { Text("Expense description") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(amountText, { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("Amount (₹)") }, modifier = Modifier.fillMaxWidth())
                    ExposedDropdownMenuBox(expanded = categoryMenu, onExpandedChange = { categoryMenu = it }) {
                        OutlinedTextField(category, {}, readOnly = true, label = { Text("Category") }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                            categories.forEach { c -> DropdownMenuItem(text = { Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text(categorySymbol(c)); Text(c) } }, onClick = { category = c; categoryMenu = false }) }
                        }
                    }
                    LaunchedEffect(g.id, uid) {
                        if (g.members.none { it.uid == payerId }) {
                            val me = g.members.firstOrNull { it.uid == uid } ?: g.members.firstOrNull()
                            payerId = me?.uid.orEmpty(); payerName = me?.name.orEmpty()
                        }
                    }
                    ExposedDropdownMenuBox(expanded = payerMenu, onExpandedChange = { payerMenu = it }) {
                        OutlinedTextField(payerName, {}, readOnly = true, label = { Text("Paid by") }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = payerMenu, onDismissRequest = { payerMenu = false }) {
                            g.members.forEach { m -> DropdownMenuItem(text = { Text(m.name) }, onClick = { payerId = m.uid; payerName = m.name; payerMenu = false }) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(splitMode == "Equal", { splitMode = "Equal" }, label = { Text("Equal") })
                        FilterChip(splitMode == "Custom", { splitMode = "Custom" }, label = { Text("Custom") })
                    }
                    val total = amountText.toDoubleOrNull() ?: 0.0
                    val entered = g.members.sumOf { customShares[it.uid]?.toDoubleOrNull() ?: 0.0 }
                    val expected = if (customMode == "Percentage") 100.0 else total
                    val valid = splitMode != "Custom" || (g.members.all { m -> customShares[m.uid]?.toDoubleOrNull()?.let { it >= 0 && (customMode != "Percentage" || it <= 100) } == true } && abs(entered - expected) < .01)
                    if (splitMode == "Custom") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(customMode == "Amount", { customMode = "Amount" }, label = { Text("Amounts ₹") })
                            FilterChip(customMode == "Percentage", { customMode = "Percentage" }, label = { Text("Percent %") })
                        }
                        g.members.forEach { m ->
                            OutlinedTextField(customShares[m.uid].orEmpty(), { v -> if (v.isEmpty() || v.matches(Regex("^[0-9]*(\\.[0-9]{0,2})?$"))) customShares = customShares + (m.uid to v) }, label = { Text("${m.name} • ${if (customMode == "Percentage") "%" else "₹"}") }, modifier = Modifier.fillMaxWidth())
                        }
                        Text("Total entered: ${"%.2f".format(entered)} / ${"%.2f".format(expected)}")
                    }
                    Button(enabled = !busy && title.isNotBlank() && total > 0 && valid && payerId.isNotBlank(), onClick = { confirmAddExpense = true }, modifier = Modifier.fillMaxWidth()) { Text("＋ Add expense") }
                    if (confirmAddExpense) AlertDialog(
                        onDismissRequest = { confirmAddExpense = false },
                        title = { Text("Confirm expense") },
                        text = { Text("Add ${title.trim()} for ₹${"%.2f".format(total)} paid by $payerName?") },
                        confirmButton = { TextButton(onClick = {
                            confirmAddExpense = false
                            scope.launch {
                                busy = true
                                try {
                                    val shares = if (splitMode == "Equal") {
                                        val each = total / g.members.size
                                        g.members.mapIndexed { i, m -> m.uid to if (i == g.members.lastIndex) total - each * i else each }.toMap()
                                    } else g.members.map { m ->
                                        val v = customShares[m.uid]?.toDoubleOrNull() ?: error("Enter ${m.name}'s share")
                                        m.uid to if (customMode == "Percentage") total * v / 100 else v
                                    }.toMap()
                                    require(abs(shares.values.sum() - total) < .02) { "Shares must equal the expense total." }
                                    db.collection("groups").document(g.id).collection("expenses").add(mapOf("title" to title.trim(), "amount" to total, "paidBy" to payerId, "paidByName" to payerName, "shares" to shares, "category" to category, "createdAt" to System.currentTimeMillis())).await()
                                    title = ""; amountText = ""; customShares = emptyMap(); refreshGroupData(g); message = "Expense saved"
                                } catch (e: Exception) { message = "Save failed: ${e.localizedMessage}" }
                                busy = false
                            }
                        }) { Text("Confirm add") } },
                        dismissButton = { TextButton(onClick = { confirmAddExpense = false }) { Text("Cancel") } }
                    )
                    Text("Settle up", style = MaterialTheme.typography.titleLarge)
                    val suggestions = settleSuggestions(g.members, balances)
                    if (suggestions.isEmpty()) Text("All balances are settled.")
                    suggestions.forEach { s ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Text("${s.from.name} pays ${s.to.name} • ₹${"%.2f".format(s.amount)}")
                                Button(enabled = !busy, onClick = {
                                    scope.launch {
                                        busy = true
                                        try {
                                            db.collection("groups").document(g.id).collection("settlements").add(mapOf("fromUid" to s.from.uid, "fromName" to s.from.name, "toUid" to s.to.uid, "toName" to s.to.name, "amount" to s.amount, "recordedBy" to uid, "createdAt" to System.currentTimeMillis())).await()
                                            refreshGroupData(g); message = "Payment recorded"
                                        } catch (e: Exception) { message = "Payment failed: ${e.localizedMessage}" }
                                        busy = false
                                    }
                                }) { Text("Record payment") }
                            }
                        }
                    }
                    Text("Expense history (${expenses.size})", style = MaterialTheme.typography.titleLarge)
                    expenses.sortedByDescending { it.createdAt }.forEach { e ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Text(e.title, style = MaterialTheme.typography.titleMedium)
                                Text("₹${"%.2f".format(e.amount)} • ${categorySymbol(e.category)} ${e.category} • paid by ${e.paidByName}")
                                Text(SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(e.createdAt)))
                                e.shares.forEach { (id, value) -> Text("${g.members.firstOrNull { it.uid == id }?.name ?: "Former member"}: ₹${"%.2f".format(value)}", style = MaterialTheme.typography.bodySmall) }
                                TextButton(enabled = !busy, onClick = {
                                    editingExpense = e
                                    editTitle = e.title
                                    editAmount = e.amount.toString()
                                    editCategory = e.category
                                }) { Text("Edit expense") }
                            }
                        }
                    }
                    if (editingExpense != null && !confirmEditExpense) AlertDialog(
                        onDismissRequest = { if (!busy) { editingExpense = null; editCategoryMenu = false } },
                        title = { Text("Edit expense") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(editTitle, { editTitle = it }, label = { Text("Expense description") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(editAmount, { v -> editAmount = v.filter { it.isDigit() || it == '.' } }, label = { Text("Amount (₹)") }, modifier = Modifier.fillMaxWidth())
                                ExposedDropdownMenuBox(expanded = editCategoryMenu, onExpandedChange = { editCategoryMenu = it }) {
                                    OutlinedTextField(editCategory, {}, readOnly = true, label = { Text("Category") }, modifier = Modifier.menuAnchor().fillMaxWidth())
                                    ExposedDropdownMenu(expanded = editCategoryMenu, onDismissRequest = { editCategoryMenu = false }) {
                                        categories.forEach { c -> DropdownMenuItem(text = { Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text(categorySymbol(c)); Text(c) } }, onClick = { editCategory = c; editCategoryMenu = false }) }
                                    }
                                }
                                Text("Payer and member shares are preserved when editing.", style = MaterialTheme.typography.bodySmall)
                            }
                        },
                        confirmButton = { TextButton(enabled = !busy && editTitle.isNotBlank() && (editAmount.toDoubleOrNull() ?: 0.0) > 0, onClick = { confirmEditExpense = true }) { Text("Save changes") } },
                        dismissButton = { TextButton(enabled = !busy, onClick = { editingExpense = null; editCategoryMenu = false }) { Text("Cancel") } }
                    )
                    if (confirmEditExpense) AlertDialog(
                        onDismissRequest = { confirmEditExpense = false },
                        title = { Text("Confirm changes") },
                        text = { Text("Update '${editTitle.trim()}' to ₹${"%.2f".format(editAmount.toDoubleOrNull() ?: 0.0)} in $editCategory?") },
                        confirmButton = { TextButton(onClick = {
                            confirmEditExpense = false
                            val original = editingExpense
                            val newAmount = editAmount.toDoubleOrNull() ?: 0.0
                            if (original != null) scope.launch {
                                busy = true
                                try {
                                    val group = selected ?: error("No group selected")
                                    require(newAmount.isFinite() && newAmount > 0.0) { "Enter a valid amount greater than zero." }
                                    require(editTitle.isNotBlank()) { "Enter an expense description." }
                                    require(editCategory in categories) { "Choose a valid category." }
                                    require(original.amount > 0.0 && original.shares.isNotEmpty()) { "This expense has no valid member split to update." }
                                    val entries = original.shares.entries.toList()
                                    val updatedShares = entries.mapIndexed { index, entry ->
                                        entry.key to if (index == entries.lastIndex) {
                                            newAmount - entries.dropLast(1).sumOf { it.value * newAmount / original.amount }
                                        } else entry.value * newAmount / original.amount
                                    }.toMap()
                                    require(updatedShares.values.all { it.isFinite() && it >= 0.0 }) { "The updated member shares are invalid." }
                                    require(abs(updatedShares.values.sum() - newAmount) < 0.000001) { "The updated member shares do not equal the expense amount." }
                                    db.collection("groups").document(group.id).collection("expenses").document(original.id).update(mapOf("title" to editTitle.trim(), "amount" to newAmount, "category" to editCategory, "shares" to updatedShares)).await()
                                    refreshGroupData(group)
                                    editingExpense = null
                                    editCategoryMenu = false
                                    message = "Expense updated"
                                } catch (e: Exception) { message = "Update failed: ${e.localizedMessage}" }
                                busy = false
                            }
                        }) { Text("Confirm update") } },
                        dismissButton = { TextButton(onClick = { confirmEditExpense = false }) { Text("Cancel") } }
                    )
                    Text("Settlement history (${settlements.size})", style = MaterialTheme.typography.titleLarge)
                    settlements.sortedByDescending { it.createdAt }.forEach { s -> Text("${s.fromName} paid ${s.toName} ₹${"%.2f".format(s.amount)}") }
                }
            }

            Page.CATEGORIES -> {
                if (g == null) Text("Select a group first.")
                else {
                    Text("Spending categories", style = MaterialTheme.typography.headlineSmall)
                    val totals = expenses.groupBy { it.category }.mapValues { it.value.sumOf { e -> e.amount } }.toList().sortedByDescending { it.second }
                    val max = (totals.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)
                    totals.forEach { (name, value) ->
                        Text("${categorySymbol(name)} $name • ₹${"%.2f".format(value)}")
                        LinearProgressIndicator(progress = { (value / max).toFloat() }, modifier = Modifier.fillMaxWidth())
                    }
                    OutlinedTextField(categoryToAdd, { categoryToAdd = it }, label = { Text("New category") }, modifier = Modifier.fillMaxWidth())
                    Button(enabled = categoryToAdd.isNotBlank() && categoryToAdd.trim() !in categories && !busy, onClick = {
                        scope.launch {
                            busy = true
                            try {
                                val updated = (categories + categoryToAdd.trim()).distinct()
                                db.collection("groups").document(g.id).update("categories", updated).await()
                                categories = updated; categoryToAdd = ""; message = "Category added"
                            } catch (e: Exception) { message = "Category save failed: ${e.localizedMessage}" }
                            busy = false
                        }
                    }) { Text("Add category") }
                    categories.forEach { Text("• $it") }
                }
            }

            Page.CHARTS -> {
                if (g == null) Text("Select a group first.")
                else {
                    Text("Charts & reports", style = MaterialTheme.typography.headlineSmall)
                    Text("Total spending • ₹${"%.2f".format(expenses.sumOf { it.amount })}", style = MaterialTheme.typography.titleLarge)
                    Text("Category breakdown", style = MaterialTheme.typography.titleMedium)
                    val totals = expenses.groupBy { it.category }.mapValues { it.value.sumOf { e -> e.amount } }.toList().sortedByDescending { it.second }
                    val max = (totals.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)
                    totals.forEach { (name, value) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("${categorySymbol(name)} $name"); Text("₹${"%.2f".format(value)}") }
                        LinearProgressIndicator(progress = { (value / max).toFloat() }, modifier = Modifier.fillMaxWidth())
                    }
                    Divider()
                    Text("Member spending", style = MaterialTheme.typography.titleMedium)
                    g.members.forEach { m ->
                        val value = expenses.sumOf { it.shares[m.uid] ?: 0.0 }
                        Text("${m.name} • ₹${"%.2f".format(value)}")
                        LinearProgressIndicator(progress = { (value / (expenses.maxOfOrNull { it.amount } ?: 1.0).coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    }
                    Text("Monthly totals", style = MaterialTheme.typography.titleMedium)
                    expenses.groupBy { SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(Date(it.createdAt)) }.forEach { (month, items) -> Text("$month • ₹${"%.2f".format(items.sumOf { it.amount })}") }
                }
            }

            Page.EXPORT -> {
                if (g == null) Text("Select a group first.")
                else {
                    Text("Export reports", style = MaterialTheme.typography.headlineSmall)
                    Text("${g.name} • ${expenses.size} expenses")
                    Button(onClick = { xlsxLauncher.launch("Pangu-${g.name.replace(Regex("[^A-Za-z0-9_-]"), "_")}.xlsx") }, modifier = Modifier.fillMaxWidth()) { Text("Export Excel (.xlsx)") }
                    Button(onClick = { pdfLauncher.launch("Pangu-${g.name.replace(Regex("[^A-Za-z0-9_-]"), "_")}.pdf") }, modifier = Modifier.fillMaxWidth()) { Text("Export PDF") }
                    OutlinedButton(onClick = {
                        val csv = buildString {
                            append("Date,Expense,Category,Amount,Paid by,Member,Share\n")
                            expenses.forEach { e -> e.shares.forEach { (id, share) ->
                                val member = g.members.firstOrNull { it.uid == id }?.name ?: "Former member"
                                val cols = listOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(e.createdAt)), e.title, e.category, e.amount.toString(), e.paidByName, member, share.toString())
                                append(cols.joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" }).append("\n")
                            } }
                        }
                        share(csv)
                    }, modifier = Modifier.fillMaxWidth()) { Text("Share CSV") }
                    OutlinedButton(onClick = {
                        val report = buildString {
                            append("Pangu • ${g.name}\n")
                            g.members.forEach { m ->
                                val b = balances[m.uid] ?: 0.0
                                append("${m.name}: ${if (b >= 0) "gets back" else "owes"} ₹${"%.2f".format(abs(b))}\n")
                            }
                        }
                        share(report)
                    }, modifier = Modifier.fillMaxWidth()) { Text("Share balance summary") }
                    Text("Choose a destination such as Downloads or Drive in the Android file picker.", style = MaterialTheme.typography.bodySmall)
                }
            }

            Page.SETTINGS -> {
                Text("Settings", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(myName, { myName = it }, label = { Text("Display name") }, modifier = Modifier.fillMaxWidth())
                Button(onClick = { prefs.edit().putString("display_name", myName.trim()).apply(); message = "Settings saved" }, enabled = myName.isNotBlank()) { Text("Save settings") }
                Divider()
                Text("Account recovery", style = MaterialTheme.typography.titleLarge)
                Text(if (auth.currentUser?.isAnonymous == false) "Email account linked: ${auth.currentUser?.email ?: "signed-in account"}" else "Link an email and password to this device to recover the same Pangu groups on another phone.")
                OutlinedTextField(accountEmail, { accountEmail = it.trim() }, label = { Text("Email address") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(accountPassword, { accountPassword = it }, label = { Text("Password (at least 6 characters)") }, modifier = Modifier.fillMaxWidth())
                Button(enabled = !busy && accountEmail.contains("@") && accountPassword.length >= 6, onClick = {
                    scope.launch {
                        busy = true
                        try {
                            val credential = EmailAuthProvider.getCredential(accountEmail, accountPassword)
                            val current = auth.currentUser
                            if (current?.isAnonymous == true) current.linkWithCredential(credential).await()
                            else auth.signInWithEmailAndPassword(accountEmail, accountPassword).await()
                            uid = auth.currentUser?.uid.orEmpty()
                            val restoredGroups = refreshGroups()
                            val last = restoredGroups.firstOrNull { it.id == prefs.getString("last_group_id", null) } ?: restoredGroups.firstOrNull()
                            if (last != null) { selected = last; refreshGroupData(last); page = Page.HOME }
                            accountPassword = ""
                            message = "Email account connected. Your group data remains linked."
                        } catch (e: Exception) {
                            message = "Account setup failed: ${e.localizedMessage}. Check that Email/Password sign-in is enabled in Firebase Authentication."
                        }
                        busy = false
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text(if (auth.currentUser?.isAnonymous == true) "Link email to this account" else "Sign in with email") }
                OutlinedButton(
                    enabled = !busy && accountEmail.contains("@") && accountPassword.length >= 6,
                    onClick = {
                        scope.launch {
                            busy = true
                            try {
                                auth.signInWithEmailAndPassword(accountEmail, accountPassword).await()
                                uid = auth.currentUser?.uid.orEmpty()
                                val restoredGroups = refreshGroups()
                                val last = restoredGroups.firstOrNull { it.id == prefs.getString("last_group_id", null) } ?: restoredGroups.firstOrNull()
                                if (last != null) { selected = last; refreshGroupData(last); page = Page.HOME }
                                accountPassword = ""
                                message = "Signed in. Your cloud groups have been loaded."
                            } catch (e: Exception) {
                                message = "Email sign-in failed: ${e.localizedMessage}"
                            }
                            busy = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Sign in to an existing email account") }
                Text("Enable Email/Password under Firebase Console → Authentication → Sign-in method before using this feature.", style = MaterialTheme.typography.bodySmall)
                Divider()
                Text("Currency: Indian Rupee (₹)")
                Text("Exit only closes the app. Group and expense records are stored in Firebase.")
                Text("Link your email before changing or reinstalling your phone to enable account recovery.")
            }
        }
    }

    if (exitDialog) AlertDialog(
        onDismissRequest = { exitDialog = false },
        title = { Text("Exit Pangu?") },
        text = { Text("Your cloud data remains saved. This only closes the app.") },
        confirmButton = { TextButton(onClick = { exitDialog = false; (context as? Activity)?.finishAffinity() }) { Text("Exit") } },
        dismissButton = { TextButton(onClick = { exitDialog = false }) { Text("Cancel") } }
    )
}
