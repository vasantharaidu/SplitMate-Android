package com.splitmate.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.LocalActivity
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.text.SimpleDateFormat
import java.util.Locale
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class Friend(val uid: String = "", val name: String = "")
data class Expense(val id: String = "", val title: String = "", val amount: Double = 0.0, val paidBy: String = "", val paidByName: String = "", val shares: Map<String, Double> = emptyMap(), val createdAt: Long = System.currentTimeMillis(), val category: String = "Other")
data class Group(val id: String = "", val name: String = "", val inviteCode: String = "", val members: List<Friend> = emptyList(), val ownerUid: String = "")
data class Settlement(val id: String = "", val fromUid: String = "", val fromName: String = "", val toUid: String = "", val toName: String = "", val amount: Double = 0.0, val createdAt: Long = System.currentTimeMillis())
data class SettlementSuggestion(val from: Friend, val to: Friend, val amount: Double)
data class MemberEvent(val id: String = "", val action: String = "", val actorUid: String = "", val actorName: String = "", val targetUid: String = "", val targetName: String = "", val createdAt: Long = 0L)
data class ExpenseEvent(val id: String = "", val action: String = "", val actorName: String = "", val expenseTitle: String = "", val amount: Double = 0.0, val category: String = "Other", val createdAt: Long = 0L)

private fun newInviteToken(): String = ByteArray(32).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }

private val baseCategories = listOf("Food & Drinks", "Groceries", "Travel", "Transport", "Accommodation", "Shopping", "Entertainment", "Utilities", "Medical", "Rent", "Other")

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
                    primary = Color(0xFF0B6E4F),
                    onPrimary = Color.White,
                    secondary = Color(0xFF2563EB),
                    tertiary = Color(0xFFF79009),
                    background = Color(0xFFF8FAFC),
                    surface = Color.White,
                    error = Color(0xFFDC2626)
                ),
                shapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(30.dp))
            ) { PanguEntry(invite) }
        }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent); setIntent(intent); invite.value = intent.data?.getQueryParameter("code")
    }
}

private enum class Page { HOME, GROUPS, DETAILS, CATEGORIES, CHARTS, EXPORT, SETTINGS }

private fun pageAccent(page: Page): Color = when (page) {
    Page.HOME -> Color(0xFF0B8F70)
    Page.GROUPS -> Color(0xFF159A80)
    Page.DETAILS -> Color(0xFF0EAA91)
    Page.CATEGORIES -> Color(0xFFF29A35)
    Page.CHARTS -> Color(0xFF159A80)
    Page.EXPORT -> Color(0xFFE45F78)
    Page.SETTINGS -> Color(0xFF287A78)
}

@Composable
private fun CategoryIcon(category: String, size: androidx.compose.ui.unit.Dp = 42.dp) {
    val key = category.lowercase()
    val (glyph, tint, background) = when {
        "food" in key || "drink" in key -> Triple(Icons.Default.Restaurant, Color(0xFFE45F78), Color(0xFFFFE8EE))
        "grocer" in key || "shop" in key -> Triple(Icons.Default.ShoppingCart, Color(0xFF2563EB), Color(0xFFE8F0FF))
        "travel" in key || "transport" in key -> Triple(Icons.Default.DirectionsCar, Color(0xFF0B8F70), Color(0xFFE1F7ED))
        "accommodation" in key || "rent" in key -> Triple(Icons.Default.HomeWork, Color(0xFF7C3AED), Color(0xFFF1EAFE))
        "medical" in key -> Triple(Icons.Default.MedicalServices, Color(0xFFDC2626), Color(0xFFFFE8E8))
        "entertainment" in key -> Triple(Icons.Default.LocalActivity, Color(0xFFD97706), Color(0xFFFFF2D8))
        "utilities" in key -> Triple(Icons.Default.AccountBalanceWallet, Color(0xFF0891B2), Color(0xFFE0F7FA))
        else -> Triple(Icons.Default.MoreHoriz, Color(0xFF64748B), Color(0xFFF1F5F9))
    }
    Surface(modifier = Modifier.size(size), color = background, shape = RoundedCornerShape(14.dp)) {
        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
            Icon(glyph, contentDescription = category, tint = tint, modifier = Modifier.size(size * 0.48f))
        }
    }
}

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
    var signedIn by remember { mutableStateOf(auth.currentUser != null) }
    var showAccountAuth by remember { mutableStateOf(false) }
    var myName by remember { mutableStateOf(prefs.getString("display_name", "") ?: "") }
    var groups by remember { mutableStateOf(listOf<Group>()) }
    var selected by remember { mutableStateOf<Group?>(null) }
    var expenses by remember { mutableStateOf(listOf<Expense>()) }
    var settlements by remember { mutableStateOf(listOf<Settlement>()) }
    var formerMembers by remember { mutableStateOf(listOf<Friend>()) }
    var memberEvents by remember { mutableStateOf(listOf<MemberEvent>()) }
    var expenseEvents by remember { mutableStateOf(listOf<ExpenseEvent>()) }
    var memberToRemove by remember { mutableStateOf<Friend?>(null) }
    var expenseToEdit by remember { mutableStateOf<Expense?>(null) }
    var expenseToDelete by remember { mutableStateOf<Expense?>(null) }
    var showCreateGroup by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var editExpenseTitle by remember { mutableStateOf("") }
    var editExpenseAmount by remember { mutableStateOf("") }
    var editExpenseCategory by remember { mutableStateOf("Other") }
    var editExpenseShares by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var showLeaveDialog by remember { mutableStateOf(false) }
    var leaveSuccessorUid by remember { mutableStateOf("") }
    var categories by remember { mutableStateOf(baseCategories) }
    var page by remember { mutableStateOf(Page.HOME) }
    var groupSection by remember { mutableStateOf("Overview") }
    var showAddExpenseForm by remember { mutableStateOf(false) }
    var groupName by remember { mutableStateOf("") }
    val creatorDisplayName = auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: myName.trim().ifBlank { "Member" }
    var joinCode by remember { mutableStateOf("") }
    var pendingInvite by remember { mutableStateOf(false) }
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
        val formerIds = doc.get("formerMemberIds") as? List<String> ?: emptyList()
        val eventSnap = ref.collection("memberEvents").orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING).limit(100).get().await()
        val events = eventSnap.documents.map { d ->
            MemberEvent(d.id, d.getString("action") ?: "", d.getString("actorUid") ?: "", d.getString("actorName") ?: "Member", d.getString("targetUid") ?: "", d.getString("targetName") ?: "Former member", d.getLong("createdAt") ?: 0L)
        }
        memberEvents = events
        val expenseEventSnap = ref.collection("expenseEvents").orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING).limit(100).get().await()
        expenseEvents = expenseEventSnap.documents.map { d ->
            ExpenseEvent(d.id, d.getString("action") ?: "", d.getString("actorName") ?: "Member", d.getString("expenseTitle") ?: "Expense", d.getDouble("amount") ?: 0.0, d.getString("category") ?: "Other", d.getLong("createdAt") ?: 0L)
        }
        formerMembers = formerIds.map { id ->
            Friend(id, events.firstOrNull { (it.action == "removed" || it.action == "left") && it.targetUid == id }?.targetName ?: "Former member")
        }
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
        selected = g; page = Page.DETAILS; groupSection = "Overview"; showAddExpenseForm = false; expenses = emptyList(); settlements = emptyList()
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

    LaunchedEffect(signedIn) {
        if (signedIn) {
            try {
                uid = auth.currentUser?.uid ?: error("No signed-in account")
                val list = refreshGroups()
                if (pendingInvite) {
                    selected = null
                    page = Page.HOME
                    message = "Invitation ready • Confirm your name and join the group."
                } else {
                    val last = list.firstOrNull { it.id == prefs.getString("last_group_id", null) }
                        ?: list.firstOrNull()
                    if (last != null) { selected = last; page = Page.DETAILS; refreshGroupData(last); message = "Restored ${last.name}" }
                    else { selected = null; page = Page.HOME; message = "Signed in • No groups yet. Join or create a group." }
                }
            } catch (e: Exception) { message = "Cloud load failed; existing data is safe. ${e.localizedMessage}" }
        }
        loading = false
    }
    LaunchedEffect(selected?.id) { selected?.id?.let { prefs.edit().putString("last_group_id", it).apply() } }
    LaunchedEffect(inviteCode) {
        if (!inviteCode.isNullOrBlank()) { joinCode = inviteCode!!; pendingInvite = true; selected = null; page = Page.HOME; inviteFlow.value = null; message = "Invite link received. Confirm your name and join." }
    }

    if (!signedIn || showAccountAuth) {
        AuthScreen(
            auth = auth,
            linkExisting = showAccountAuth,
            onAuthenticated = { newUid -> uid = newUid; signedIn = true; showAccountAuth = false; loading = true },
            onCancelLink = { showAccountAuth = false }
        )
        return
    }

    val g = selected
    fun currentMemberName(memberUid: String, snapshotName: String): String =
        g?.members?.firstOrNull { it.uid == memberUid }?.name?.takeIf { it.isNotBlank() } ?: snapshotName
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

    Column(Modifier.fillMaxSize().background(Color(0xFFF8FAFC))) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.size(42.dp).background(
                        brush = Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF0B8F70), Color(0xFF7C3AED))),
                        shape = RoundedCornerShape(14.dp)
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Text("P", style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold)
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("Pangu", style = MaterialTheme.typography.titleLarge, color = Color(0xFF101828), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Text("Shared spending, sorted.", style = MaterialTheme.typography.labelSmall, color = Color(0xFF667085))
                }
            }
            Surface(color = Color(0xFFE8F7EF), shape = RoundedCornerShape(50)) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(Icons.Default.CloudDone, contentDescription = "Cloud sync", tint = Color(0xFF0B8F70), modifier = Modifier.size(17.dp))
                    Text(if (loading) "Syncing…" else "Cloud synced", color = Color(0xFF087F5B), style = MaterialTheme.typography.labelLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                }
            }
        }
        if (message.isNotBlank() && !message.startsWith("Cloud synced")) {
            Text(message, style = MaterialTheme.typography.bodySmall, color = Color(0xFF667085), maxLines = 2)
        }
        when (page) {
            Page.HOME -> {
                Text("Good ${if (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) < 12) "morning" else if (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) < 17) "afternoon" else "evening"}, ${myName.trim().ifBlank { "there" }}",
                    style = MaterialTheme.typography.titleMedium, color = Color(0xFF667085))
                Text("Your money, in sync.", style = MaterialTheme.typography.headlineMedium, color = Color(0xFF101828), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = Color.Transparent)) {
                    Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF1D4ED8), Color(0xFF087F5B))), RoundedCornerShape(26.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("YOUR GROUPS", style = MaterialTheme.typography.labelMedium, color = Color(0xFFDCEBFF))
                        Text("${groups.size} active ${if (groups.size == 1) "group" else "groups"}", style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        Text("Keep shared expenses clear, fair and up to date.", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Button(onClick = { page = Page.GROUPS }, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF174A83))) { Text("View groups") }
                            OutlinedButton(onClick = { groupName = ""; showCreateGroup = true }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) { Text("＋ New group") }
                        }
                    }
                }
                if (g != null) {
                    Text("At a glance", style = MaterialTheme.typography.titleLarge, color = Color(0xFF101828), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(g.name, style = MaterialTheme.typography.titleMedium, color = Color(0xFF475467))
                            Text("₹${"%.2f".format(expenses.sumOf { it.amount })}", style = MaterialTheme.typography.headlineLarge, color = Color(0xFF101828), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                            Text("Total group spending", style = MaterialTheme.typography.bodySmall, color = Color(0xFF667085))
                            HorizontalDivider(color = Color(0xFFEAECF0))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("You owe", style = MaterialTheme.typography.labelMedium, color = Color(0xFF667085))
                                    Text("₹${"%.2f".format(abs((balances[uid] ?: 0.0).coerceAtMost(0.0)))}", style = MaterialTheme.typography.titleLarge, color = Color(0xFFDC5656), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("You are owed", style = MaterialTheme.typography.labelMedium, color = Color(0xFF667085))
                                    Text("₹${"%.2f".format((balances[uid] ?: 0.0).coerceAtLeast(0.0))}", style = MaterialTheme.typography.titleLarge, color = Color(0xFF087F5B), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { page = Page.DETAILS }, modifier = Modifier.weight(1f)) { Text("Open group") }
                                OutlinedButton(onClick = { page = Page.CHARTS }, modifier = Modifier.weight(1f)) { Text("Reports") }
                            }
                        }
                    }
                } else {
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Groups, contentDescription = null, tint = Color(0xFF2563EB), modifier = Modifier.size(32.dp))
                            Text("Start with a group", style = MaterialTheme.typography.titleLarge, color = Color(0xFF101828))
                            Text("Create a group for a trip, home, event or shared plan—or join one with an invite.", color = Color(0xFF667085))
                            Button(onClick = { page = Page.GROUPS }, modifier = Modifier.fillMaxWidth()) { Text("Create or join a group") }
                        }
                    }
                }
                if (groups.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Recent groups", style = MaterialTheme.typography.titleLarge, color = Color(0xFF101828), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        TextButton(onClick = { page = Page.GROUPS }) { Text("See all") }
                    }
                    groups.take(3).forEach { item ->
                        Card(onClick = { openGroup(item) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.size(46.dp).background(Color(0xFFEAF1FF), RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Groups, contentDescription = null, tint = Color(0xFF2563EB))
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.titleMedium, color = Color(0xFF101828))
                                    Text("${item.members.size} members", style = MaterialTheme.typography.bodySmall, color = Color(0xFF667085))
                                }
                                Icon(Icons.Default.ArrowForward, contentDescription = "Open group", tint = Color(0xFF98A2B3))
                            }
                        }
                    }
                }
                if (expenses.isNotEmpty()) {
                    Text("Latest activity", style = MaterialTheme.typography.titleLarge, color = Color(0xFF101828), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    expenses.sortedByDescending { it.createdAt }.take(3).forEach { e ->
                        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                                CategoryIcon(e.category, 42.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(e.title, style = MaterialTheme.typography.titleSmall, color = Color(0xFF101828))
                                    Text("${e.category} • Paid by ${currentMemberName(e.paidBy, e.paidByName)}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF667085))
                                }
                                Text("₹${"%.2f".format(e.amount)}", style = MaterialTheme.typography.titleSmall, color = Color(0xFF101828), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Page.GROUPS -> {
                Text("Your groups", style = MaterialTheme.typography.headlineMedium, color = Color(0xFF101828), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                Text("All your shared spaces in one place.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF667085))
                Button(onClick = { groupName = ""; showCreateGroup = true }, enabled = !loading && !isSubmitting, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Create new group")
                }
                if (loading) CircularProgressIndicator()
                else if (groups.isEmpty()) {
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Groups, contentDescription = null, tint = Color(0xFF2563EB), modifier = Modifier.size(32.dp))
                            Text("No groups yet", style = MaterialTheme.typography.titleLarge, color = Color(0xFF101828))
                            Text("Create a group or join one using a secure invitation token.", color = Color(0xFF667085))
                        }
                    }
                }
                groups.forEach { item ->
                    Card(onClick = { openGroup(item) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(50.dp).background(Color(0xFFEAF7F2), RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Groups, contentDescription = null, tint = Color(0xFF087F5B), modifier = Modifier.size(25.dp))
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium, color = Color(0xFF101828), fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                                Text("${item.members.size} active members • Secure invite ready", style = MaterialTheme.typography.bodySmall, color = Color(0xFF667085))
                            }
                            Icon(Icons.Default.ArrowForward, contentDescription = "Open", tint = Color(0xFF98A2B3))
                        }
                    }
                }
                Text("Join a group", style = MaterialTheme.typography.titleLarge, color = Color(0xFF101828), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                Text("Paste the 64-character token from your Pangu invitation.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF667085))
                OutlinedTextField(joinCode, { joinCode = it.filter { ch -> ch.isDigit() || ch.lowercaseChar() in 'a'..'f' }.take(64).lowercase() }, label = { Text("Secure invite token") }, supportingText = { Text("${joinCode.length}/64 characters") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), singleLine = true)
                Button(enabled = !busy && !loading && joinCode.length == 64 && myName.isNotBlank(), onClick = {
                    scope.launch {
                        busy = true
                        try {
                            val code = joinCode.trim()
                            val inv = db.collection("invites").document(code).get().await()
                            require(inv.exists() && inv.getString("inviteCode") == code) { "Invite code not found" }
                            val groupId = inv.getString("groupId") ?: error("Invalid invite")
                            db.collection("groups").document(groupId).update(mapOf("memberIds" to FieldValue.arrayUnion(uid), "memberNames.${uid}" to myName.trim())).await()
                            val joined = refreshGroups().firstOrNull { it.id == groupId } ?: error("Group refresh failed")
                            prefs.edit().putString("display_name", myName.trim()).apply()
                            joinCode = ""; pendingInvite = false; openGroup(joined); message = "Joined ${joined.name}"
                        } catch (e: Exception) { message = "Join failed: ${e.localizedMessage}" }
                        busy = false
                    }
                }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("Join group") }
            }

            Page.DETAILS -> {
                if (g == null) { Text("Select a group."); Button(onClick = { page = Page.GROUPS }) { Text("Groups") } }
                else {
                    Text(g.name, style = MaterialTheme.typography.headlineSmall)
                    OutlinedButton(
                        onClick = { leaveSuccessorUid = ""; showLeaveDialog = true },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Leave this group", color = MaterialTheme.colorScheme.error) }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF1FF)),
                        shape = MaterialTheme.shapes.extraLarge
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = Color(0xFF2563EB), modifier = Modifier.size(17.dp))
                                Text("GROUP OVERVIEW", style = MaterialTheme.typography.labelMedium, color = Color(0xFF087F5B))
                            }
                            Text("₹${"%.2f".format(expenses.sumOf { it.amount })}", style = MaterialTheme.typography.headlineLarge, color = Color(0xFF101828))
                            Text("Total recorded expenses", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF475467))
                            Surface(Modifier.fillMaxWidth(), color = Color(0xFFDDF7E8), shape = RoundedCornerShape(14.dp)) {
                                Column(Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = Color(0xFF087F5B), modifier = Modifier.size(17.dp))
                                        Text("To be settled by group", style = MaterialTheme.typography.labelMedium, color = Color(0xFF087F5B))
                                    }
                                    Text("₹${"%.2f".format(balances.values.filter { it < -0.01 }.sumOf { abs(it) })}", style = MaterialTheme.typography.titleLarge, color = Color(0xFF075E43), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text("${g.members.size}", style = MaterialTheme.typography.titleLarge, color = Color(0xFF087F5B))
                                    Text("Members", style = MaterialTheme.typography.bodySmall)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text("${expenses.size}", style = MaterialTheme.typography.titleLarge, color = Color(0xFF087F5B))
                                    Text("Expenses", style = MaterialTheme.typography.bodySmall)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text("${settlements.size}", style = MaterialTheme.typography.titleLarge, color = Color(0xFF087F5B))
                                    Text("Payments", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    ScrollableTabRow(
                        selectedTabIndex = listOf("Overview", "Activity", "Expenses", "Settle up", "Members").indexOf(groupSection).coerceAtLeast(0),
                        edgePadding = 0.dp,
                        containerColor = Color.Transparent,
                        contentColor = Color(0xFF087F5B)
                    ) {
                        listOf("Overview", "Activity", "Expenses", "Settle up", "Members").forEach { section ->
                            Tab(
                                selected = groupSection == section,
                                onClick = { groupSection = section; if (section != "Expenses") showAddExpenseForm = false },
                                text = { Text(section) }
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    if (groupSection == "Members") {
                    Text("${g.members.size} members • ${expenses.size} expenses")
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text("Invite code", style = MaterialTheme.typography.labelMedium)
                            Text(g.inviteCode, style = MaterialTheme.typography.bodySmall)
                            if (g.inviteCode.length != 64) {
                                Button(enabled = !busy, onClick = {
                                    scope.launch {
                                        busy = true
                                        try {
                                            val token = newInviteToken()
                                            val groupRef = db.collection("groups").document(g.id)
                                            val batch = db.batch()
                                            batch.update(groupRef, "inviteCode", token)
                                            batch.set(db.collection("invites").document(token), mapOf("groupId" to g.id, "groupName" to g.name, "inviteCode" to token))
                                            batch.delete(db.collection("invites").document(g.inviteCode))
                                            batch.commit().await()
                                            val updated = g.copy(inviteCode = token)
                                            selected = updated
                                            groups = groups.map { if (it.id == updated.id) updated else it }
                                            message = "Invite security upgraded. Share the new link with members."
                                        } catch (e: Exception) { message = "Invite upgrade failed: ${e.localizedMessage}" }
                                        busy = false
                                    }
                                }, modifier = Modifier.fillMaxWidth()) { Text("Upgrade invite security") }
                            }
                            Text("Invite someone to join this group. They can use the secure token below from Home → Join a group.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            Button(enabled = g.inviteCode.length == 64 && !busy, onClick = { share("Join my Pangu group '${g.name}'.\nTap this link to open Pangu: https://splitmate-expenses.web.app/join?code=${g.inviteCode}\nIf the link does not open the app, use this invite token: ${g.inviteCode}") }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Share, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Add member • Share invite")
                            }
                            Text("The invited person must sign in to Pangu, enter their display name, paste the 64-character token, and tap Join group.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                    Text("Members", style = MaterialTheme.typography.titleLarge)
                    Text("Every active member can manage membership in this group.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    g.members.forEach { m ->
                        Card(Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(m.name, style = MaterialTheme.typography.titleMedium)
                                    Text(if (m.uid == g.ownerUid) "Original creator" else "Active member")
                                    val b = balances[m.uid] ?: 0.0
                                    Text(if (b > .01) "Gets back ₹${"%.2f".format(b)}" else if (b < -.01) "Owes ₹${"%.2f".format(abs(b))}" else "Settled")
                                }
                                if (m.uid != uid) {
                                    TextButton(enabled = !busy, onClick = { memberToRemove = m }) {
                                        Text("Remove", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }

                    if (formerMembers.isNotEmpty()) {
                        Text("Removed members", style = MaterialTheme.typography.titleLarge)
                        formerMembers.forEach { former ->
                            Card(Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text(former.name, style = MaterialTheme.typography.titleMedium)
                                        Text("Removed • historical transactions retained", style = MaterialTheme.typography.bodySmall)
                                        val formerBalance = balances[former.uid] ?: 0.0
                                        Text(if (formerBalance > .01) "Historical balance: gets back ₹${"%.2f".format(formerBalance)}" else if (formerBalance < -.01) "Historical balance: owes ₹${"%.2f".format(abs(formerBalance))}" else "Historical balance: settled", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Button(enabled = !busy, onClick = {
                                        scope.launch {
                                            busy = true
                                            try {
                                                val groupRef = db.collection("groups").document(g.id)
                                                val batch = db.batch()
                                                val eventRef = groupRef.collection("memberEvents").document()
                                                batch.update(groupRef, mapOf(
                                                    "memberIds" to FieldValue.arrayUnion(former.uid),
                                                    "memberNames.${former.uid}" to former.name,
                                                    "formerMemberIds" to FieldValue.arrayRemove(former.uid),
                                                    "lastMembershipEventId" to eventRef.id
                                                ))
                                                batch.set(eventRef, mapOf(
                                                    "action" to "rejoined", "actorUid" to uid,
                                                    "actorName" to (g.members.firstOrNull { it.uid == uid }?.name ?: myName),
                                                    "targetUid" to former.uid, "targetName" to former.name,
                                                    "createdAt" to System.currentTimeMillis()
                                                ))
                                                batch.commit().await()
                                                val updated = refreshGroups().firstOrNull { it.id == g.id } ?: error("Group refresh failed")
                                                selected = updated
                                                refreshGroupData(updated)
                                                message = "${former.name} re-added. Previous transactions remain linked."
                                            } catch (e: Exception) { message = "Re-add failed: ${e.localizedMessage}" }
                                            busy = false
                                        }
                                    }) { Text("Re-add") }
                                }
                            }
                        }
                    }

                    if (groupSection == "Activity") {
                    }
                    Text("Membership activity", style = MaterialTheme.typography.titleLarge)
                    if (memberEvents.isEmpty()) Text("No membership changes yet.", style = MaterialTheme.typography.bodySmall)
                    memberEvents.forEach { event ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    if (event.action == "removed") "${event.targetName} was removed" else "${event.targetName} rejoined",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text("By ${event.actorName}", style = MaterialTheme.typography.bodySmall)
                                Text(SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(event.createdAt)), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Text("Expense activity", style = MaterialTheme.typography.titleLarge)
                    if (expenseEvents.isEmpty()) Text("No expense activity yet.", style = MaterialTheme.typography.bodySmall)
                    expenseEvents.forEach { event ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(if (event.action == "added") "${event.actorName} added an expense" else "${event.actorName} deleted an expense", style = MaterialTheme.typography.titleSmall)
                                Text("${event.expenseTitle} • ₹${"%.2f".format(event.amount)} • ${event.category}", style = MaterialTheme.typography.bodySmall)
                                Text(SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(event.createdAt)), style = MaterialTheme.typography.labelSmall, color = Color(0xFF667085))
                            }
                        }
                    }
                    if (groupSection == "Settle up") {
                    }
                    Text("Balances", style = MaterialTheme.typography.titleLarge)
                    g.members.forEach { m ->
                        val b = balances[m.uid] ?: 0.0
                        Text("${m.name}: ${if (b >= 0) "gets back" else "owes"} ₹${"%.2f".format(abs(b))}")
                    }
                    if (groupSection == "Expenses") {
                    }
                    ExtendedFloatingActionButton(
                        onClick = { showAddExpenseForm = !showAddExpenseForm },
                        icon = { Icon(Icons.Default.Add, contentDescription = null) },
                        text = { Text(if (showAddExpenseForm) "Close expense form" else "Add expense") },
                        containerColor = Color(0xFF087F5B),
                        contentColor = Color.White
                    )
                    if (showAddExpenseForm) {
                    Divider()
                    Text("Add expense", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(title, { title = it }, label = { Text("Expense description") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(amountText, { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("Amount (₹)") }, modifier = Modifier.fillMaxWidth())
                    ExposedDropdownMenuBox(expanded = categoryMenu, onExpandedChange = { categoryMenu = it }) {
                        OutlinedTextField(category, {}, readOnly = true, label = { Text("Category") }, modifier = Modifier.menuAnchor().fillMaxWidth())
                        ExposedDropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                            categories.forEach { c -> DropdownMenuItem(text = { Text(c) }, onClick = { category = c; categoryMenu = false }) }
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
                    val valid = splitMode != "Custom" || (
                        g.members.all { m -> customShares[m.uid]?.toDoubleOrNull()?.let { it >= 0 && (customMode != "Percentage" || it <= 100) } == true } &&
                            when (customMode) {
                                "Percentage" -> abs(entered - 100.0) < .01
                                "Shares" -> entered > 0.0
                                else -> abs(entered - total) < .01
                            }
                    )
                    if (splitMode == "Custom") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(customMode == "Amount", { customMode = "Amount" }, label = { Text("Amounts ₹") })
                            FilterChip(customMode == "Percentage", { customMode = "Percentage" }, label = { Text("Percent %") })
                            FilterChip(customMode == "Shares", { customMode = "Shares" }, label = { Text("Shares") })
                        }
                        g.members.forEach { m ->
                            OutlinedTextField(customShares[m.uid].orEmpty(), { v -> if (v.isEmpty() || v.matches(Regex("^[0-9]*(\\.[0-9]{0,2})?$"))) customShares = customShares + (m.uid to v) }, label = { Text("${m.name} • ${when (customMode) { "Percentage" -> "%"; "Shares" -> "shares"; else -> "₹" }}") }, modifier = Modifier.fillMaxWidth())
                        }
                        Text(if (customMode == "Shares") "Total weight: ${"%.2f".format(entered)}" else "Total entered: ${"%.2f".format(entered)} / ${"%.2f".format(expected)}")
                    }
                    Button(enabled = !busy && title.isNotBlank() && total > 0 && valid && payerId.isNotBlank(), onClick = {
                        scope.launch {
                            busy = true
                            var debugAuthUid = auth.currentUser?.uid.orEmpty()
                            var debugPayerId = payerId
                            var debugMemberIds = g.members.map { it.uid }
                            var debugShareKeys = emptySet<String>()
                            try {
                                require(debugAuthUid.isNotBlank()) { "No Firebase user is signed in." }
                                require(debugAuthUid == uid) { "Account mismatch: app UID and Firebase UID differ. Sign out and sign in again." }
                                require(g.members.any { it.uid == debugAuthUid }) { "Signed-in UID is not a member of this group." }
                                require(g.members.any { it.uid == payerId }) { "Selected payer is not a member of this group." }
                                val shares = if (splitMode == "Equal") {
                                    val each = total / g.members.size
                                    g.members.mapIndexed { i, m -> m.uid to if (i == g.members.lastIndex) total - each * i else each }.toMap()
                                } else g.members.map { m ->
                                    val v = customShares[m.uid]?.toDoubleOrNull() ?: error("Enter ${m.name}'s share")
                                    m.uid to when (customMode) {
                                        "Percentage" -> total * v / 100
                                        "Shares" -> if (entered > 0) total * v / entered else 0.0
                                        else -> v
                                    }
                                }.toMap()
                                debugShareKeys = shares.keys
                                require(shares.keys == g.members.map { it.uid }.toSet()) { "Split members do not match group members." }
                                require(abs(shares.values.sum() - total) < .02) { "Shares must equal the expense total." }
                                val groupRef = db.collection("groups").document(g.id)
                                val expenseRef = groupRef.collection("expenses").document()
                                val eventRef = groupRef.collection("expenseEvents").document()
                                val createdAt = System.currentTimeMillis()
                                val actorName = g.members.firstOrNull { it.uid == uid }?.name ?: myName.trim().ifBlank { "Member" }
                                val expenseData = mapOf("title" to title.trim(), "amount" to total, "paidBy" to payerId, "paidByName" to payerName, "shares" to shares, "category" to category, "createdAt" to createdAt)
                                val eventData = mapOf("action" to "added", "actorUid" to uid, "actorName" to actorName, "expenseId" to expenseRef.id, "expenseTitle" to title.trim(), "amount" to total, "category" to category, "createdAt" to createdAt)
                                db.batch().apply { set(expenseRef, expenseData); set(eventRef, eventData) }.commit().await()
                                title = ""; amountText = ""; customShares = emptyMap(); refreshGroupData(g); message = "Expense saved and group activity recorded"
                            } catch (e: Exception) {
                                val code = (e as? com.google.firebase.firestore.FirebaseFirestoreException)?.code?.name ?: e.javaClass.simpleName
                                message = "Save failed [$code]. Group=${g.id}; signed-in UID=${debugAuthUid}; app UID=${uid}; payer=${debugPayerId}; members=${debugMemberIds}; split keys=${debugShareKeys}. ${e.localizedMessage}"
                            }
                            busy = false
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text("＋ Add expense") }
                    if (groupSection == "Settle up") {
                    }
                    }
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
                    if (groupSection == "Expenses") {
                    }
                    Text("Expense history (${expenses.size})", style = MaterialTheme.typography.titleLarge)
                    expenses.sortedByDescending { it.createdAt }.forEach { e ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CategoryIcon(e.category, 44.dp)
                                    Column(Modifier.weight(1f)) {
                                        Text(e.title, style = MaterialTheme.typography.titleMedium, color = Color(0xFF101828))
                                        Text("₹${"%.2f".format(e.amount)} • ${e.category}", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF475467))
                                        Text("Paid by ${currentMemberName(e.paidBy, e.paidByName)}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF667085))
                                    }
                                }
                                Text(SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(e.createdAt)))
                                e.shares.forEach { (id, value) -> Text("${g.members.firstOrNull { it.uid == id }?.name ?: "Former member"}: ₹${"%.2f".format(value)}", style = MaterialTheme.typography.bodySmall) }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(enabled = !busy, onClick = {
                                        expenseToEdit = e
                                        editExpenseTitle = e.title
                                        editExpenseAmount = e.amount.toString()
                                        editExpenseCategory = e.category
                                        editExpenseShares = e.shares.mapValues { it.value.toString() }
                                    }) { Icon(Icons.Default.Edit, contentDescription = "Edit expense", tint = Color(0xFF2563EB), modifier = Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text("Edit", color = Color(0xFF2563EB), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) }
                                    TextButton(enabled = !busy, onClick = { expenseToDelete = e }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete expense", tint = Color(0xFFDC2626), modifier = Modifier.size(17.dp)); Spacer(Modifier.width(5.dp))
                                        Text("Delete", color = Color(0xFFDC2626), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    if (groupSection == "Settle up") {
                    }
                    Text("Settlement history (${settlements.size})", style = MaterialTheme.typography.titleLarge)
                    settlements.sortedByDescending { it.createdAt }.forEach { s -> Text("${currentMemberName(s.fromUid, s.fromName)} paid ${currentMemberName(s.toUid, s.toName)} ₹${"%.2f".format(s.amount)}") }                    }

                }
            }

            Page.CATEGORIES -> {
                if (g == null) Text("Select a group first.")
                else {
                    Text("Spending categories", style = MaterialTheme.typography.headlineSmall)
                    val totals = expenses.groupBy { it.category }.mapValues { it.value.sumOf { e -> e.amount } }.toList().sortedByDescending { it.second }
                    val max = (totals.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)
                    totals.forEach { (name, value) ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CategoryIcon(name, 38.dp)
                            Column(Modifier.weight(1f)) {
                                Text(name, style = MaterialTheme.typography.titleSmall)
                                Text("₹${"%.2f".format(value)}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF667085))
                            }
                        }
                        LinearProgressIndicator(progress = { (value / max).toFloat() }, modifier = Modifier.fillMaxWidth(), color = when (name.lowercase()) {
                            "food & drinks" -> Color(0xFFE45F78)
                            "groceries" -> Color(0xFF2563EB)
                            "travel", "transport" -> Color(0xFF0B8F70)
                            "shopping" -> Color(0xFF7C3AED)
                            else -> Color(0xFFD97706)
                        })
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
                    val categoryTotals = expenses.groupBy { it.category }
                        .mapValues { entry -> entry.value.sumOf { it.amount } }
                        .toList().sortedByDescending { it.second }
                    val grandTotal = expenses.sumOf { it.amount }
                    val chartColors = listOf(
                        Color(0xFFF97316), Color(0xFF2563EB), Color(0xFF7C3AED),
                        Color(0xFF0B8F70), Color(0xFFD97706), Color(0xFFDB2777)
                    )
                    Text("Charts & reports", style = MaterialTheme.typography.headlineSmall, color = Color(0xFF101828))
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF1D4ED8)), shape = RoundedCornerShape(26.dp)) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("TOTAL GROUP SPENDING", style = MaterialTheme.typography.labelMedium, color = Color(0xFFDBEAFE))
                            Text("₹${"%.2f".format(grandTotal)}", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                            Text("${expenses.size} expenses • ${g.members.size} active members", color = Color(0xFFE0F2FE), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Category breakdown", style = MaterialTheme.typography.titleLarge, color = Color(0xFF101828))
                            if (categoryTotals.isEmpty()) Text("Add an expense to see category insights.", color = Color(0xFF667085))
                            categoryTotals.forEachIndexed { index, (name, value) ->
                                val color = chartColors[index % chartColors.size]
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Surface(Modifier.size(10.dp), color = color, shape = RoundedCornerShape(50)) {}
                                            Text(name, style = MaterialTheme.typography.bodyMedium)
                                        }
                                        Text("₹${"%.2f".format(value)}", style = MaterialTheme.typography.labelLarge)
                                    }
                                    LinearProgressIndicator(
                                        progress = { if (grandTotal > 0) (value / grandTotal).toFloat() else 0f },
                                        modifier = Modifier.fillMaxWidth().height(8.dp),
                                        color = color,
                                        trackColor = Color(0xFFF1F5F9)
                                    )
                                    Text("${if (grandTotal > 0) "%.1f".format(value * 100 / grandTotal) else "0.0"}% of spending", style = MaterialTheme.typography.labelSmall, color = Color(0xFF667085))
                                }
                            }
                        }
                    }
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Member spending", style = MaterialTheme.typography.titleLarge, color = Color(0xFF101828))
                            val memberValues = g.members.map { m -> m to expenses.sumOf { it.shares[m.uid] ?: 0.0 } }
                            val memberMax = (memberValues.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1.0)
                            memberValues.forEachIndexed { index, (member, value) ->
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(member.name, style = MaterialTheme.typography.bodyMedium)
                                        Text("₹${"%.2f".format(value)}", style = MaterialTheme.typography.labelLarge)
                                    }
                                    LinearProgressIndicator(
                                        progress = { (value / memberMax).toFloat().coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(7.dp),
                                        color = chartColors[(index + 1) % chartColors.size],
                                        trackColor = Color(0xFFF1F5F9)
                                    )
                                }
                            }
                        }
                    }
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Monthly totals", style = MaterialTheme.typography.titleLarge, color = Color(0xFF101828))
                            val monthly: List<Pair<String, List<Expense>>> = expenses.groupBy {
                                SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(Date(it.createdAt))
                            }.toList().sortedBy { pair: Pair<String, List<Expense>> ->
                                pair.second.firstOrNull()?.createdAt ?: 0L
                            }
                            if (monthly.isEmpty()) Text("No monthly spending recorded yet.", color = Color(0xFF667085))
                            monthly.forEachIndexed { index, (month, items) ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(month)
                                    Text("₹${"%.2f".format(items.sumOf { it.amount })}", style = MaterialTheme.typography.labelLarge)
                                }
                                if (index != monthly.lastIndex) HorizontalDivider(color = Color(0xFFF1F5F9))
                            }
                        }
                    }
                    OutlinedButton(onClick = { page = Page.EXPORT }, modifier = Modifier.fillMaxWidth()) {
                        Text("Export Excel / PDF reports")
                    }
                }
            }

            Page.EXPORT -> {
                if (g == null) Text("Select a group first.")
                else {
                    Text("Export reports", style = MaterialTheme.typography.headlineSmall, color = Color(0xFF101828))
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
                Text("Settings", style = MaterialTheme.typography.headlineSmall, color = Color(0xFF101828))
                OutlinedTextField(myName, { myName = it }, label = { Text("Display name") }, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = {
                        val updatedName = myName.trim()
                        scope.launch {
                            busy = true
                            try {
                                val memberships = db.collection("groups").whereArrayContains("memberIds", uid).get().await()
                                val batch = db.batch()
                                memberships.documents.forEach { groupDoc ->
                                    batch.update(groupDoc.reference, "memberNames.$uid", updatedName)
                                }
                                if (!memberships.isEmpty) batch.commit().await()
                                auth.currentUser?.updateProfile(
                                    UserProfileChangeRequest.Builder().setDisplayName(updatedName).build()
                                )?.await()
                                prefs.edit().putString("display_name", updatedName).apply()
                                myName = updatedName
                                val refreshed = refreshGroups()
                                val refreshedSelected = refreshed.firstOrNull { it.id == selected?.id }
                                selected = refreshedSelected
                                if (refreshedSelected != null) refreshGroupData(refreshedSelected)
                                message = "Display name updated across your groups and transactions."
                            } catch (e: Exception) {
                                message = "Name update failed: ${e.localizedMessage}"
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = myName.isNotBlank() && !busy
                ) { Text(if (busy) "Updating…" else "Save settings") }
                Text("Currency: Indian Rupee (₹)")
                Text("Data is stored in Firebase Cloud Firestore. Exit only closes the app.")
                if (auth.currentUser?.isAnonymous == true) {
                    OutlinedButton(onClick = { showAccountAuth = true }, modifier = Modifier.fillMaxWidth()) { Text("Secure this account with email or mobile") }
                    Text("Linking keeps this account's UID and existing group access.", style = MaterialTheme.typography.bodySmall)
                } else {
                    Text("Account: ${auth.currentUser?.email ?: auth.currentUser?.phoneNumber ?: "Signed in"}")
                }
                OutlinedButton(
                    onClick = {
                        auth.signOut()
                        uid = ""
                        signedIn = false
                        showAccountAuth = false
                        selected = null
                        groups = emptyList()
                        expenses = emptyList()
                        settlements = emptyList()
                        formerMembers = emptyList()
                        memberEvents = emptyList()
                        expenseEvents = emptyList()
                        page = Page.HOME
                        message = "Signed out. Sign in with another account to join a group."
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Sign out") }
                Text(
                    "Signing out does not delete your groups, expenses, or settlements.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF667085)
                )

                HorizontalDivider(color = Color(0xFFE4E7EC))
                Text("Help & Support", style = MaterialTheme.typography.titleMedium)
                Text("Need help with Pangu? Contact our support team.")
                Text("vasantharaidu@gmail.com", style = MaterialTheme.typography.bodyMedium)

                OutlinedButton(
                    onClick = {
                        val supportIntent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:vasantharaidu@gmail.com")
                            putExtra(Intent.EXTRA_SUBJECT, "Pangu App Support")
                        }
                        if (supportIntent.resolveActivity(context.packageManager) != null) {
                            context.startActivity(supportIntent)
                        } else {
                            message = "No email app is available on this device."
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Contact Support")
                }
            }
        }
        }

        NavigationBar(
            containerColor = Color.White,
            tonalElevation = 8.dp
        ) {
            NavigationBarItem(
                selected = page == Page.HOME,
                onClick = { page = Page.HOME },
                icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                label = { Text("Home", fontWeight = if (page == Page.HOME) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal) },
                colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.White, selectedTextColor = Color.White, indicatorColor = Color(0xFF2563EB))
            )
            NavigationBarItem(
                selected = page == Page.GROUPS,
                onClick = { page = Page.GROUPS },
                icon = { Icon(Icons.Default.Groups, contentDescription = "Groups") },
                label = { Text("Groups", fontWeight = if (page == Page.GROUPS) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal) },
                colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.White, selectedTextColor = Color.White, indicatorColor = Color(0xFF2563EB))
            )
            NavigationBarItem(
                selected = page == Page.DETAILS,
                onClick = {
                    if (g != null) {
                        page = Page.DETAILS
                    } else {
                        page = Page.GROUPS
                        message = "Open a group to view its activity."
                    }
                },
                icon = { Icon(Icons.Default.ReceiptLong, contentDescription = "Activity") },
                label = { Text("Activity", fontWeight = if (page == Page.DETAILS) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal) },
                colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.White, selectedTextColor = Color.White, indicatorColor = Color(0xFF2563EB))
            )
            NavigationBarItem(
                selected = page == Page.SETTINGS,
                onClick = { page = Page.SETTINGS },
                icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
                label = { Text("Profile", fontWeight = if (page == Page.SETTINGS) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal) },
                colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.White, selectedTextColor = Color.White, indicatorColor = Color(0xFF2563EB))
            )
        }
    }

    if (showCreateGroup) {
        AlertDialog(
            onDismissRequest = { if (!isSubmitting) showCreateGroup = false },
            title = { Text("Create new group") },
            text = {
                OutlinedTextField(value = groupName, onValueChange = { groupName = it }, label = { Text("Group name") }, singleLine = true, enabled = !isSubmitting)
            },
            confirmButton = {
                Button(
                    enabled = !isSubmitting && !loading && groupName.isNotBlank(),
                    onClick = {
                        if (isSubmitting) return@Button
                        isSubmitting = true
                        scope.launch {
                            try {
                                val name = groupName.trim()
                                val memberName = creatorDisplayName
                                val code = newInviteToken()
                                val ref = db.collection("groups").document()
                                ref.set(mapOf("name" to name, "inviteCode" to code, "memberIds" to listOf(uid), "memberNames" to mapOf(uid to memberName), "ownerUid" to uid, "createdAt" to System.currentTimeMillis(), "categories" to baseCategories, "formerMemberIds" to emptyList<String>(), "lastMembershipEventId" to "")).await()
                                db.collection("invites").document(code).set(mapOf("groupId" to ref.id, "groupName" to name, "inviteCode" to code)).await()
                                val created = Group(ref.id, name, code, listOf(Friend(uid, memberName)), uid)
                                groups = groups + created
                                groupName = ""
                                showCreateGroup = false
                                openGroup(created)
                                message = "Group created"
                            } catch (e: Exception) {
                                message = "Create failed: ${e.localizedMessage}"
                            } finally {
                                isSubmitting = false
                            }
                        }
                    }
                ) {
                    if (isSubmitting) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    else Text("Create")
                }
            },
            dismissButton = { TextButton(enabled = !isSubmitting, onClick = { showCreateGroup = false }) { Text("Cancel") } }
        )
    }
    expenseToDelete?.let { expense ->
        AlertDialog(
            onDismissRequest = { if (!busy) expenseToDelete = null },
            title = { Text("Delete expense?") },
            text = { Text("Delete '${expense.title}' from this group's expense history? This cannot be undone.") },
            confirmButton = {
                Button(
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                    onClick = {
                        scope.launch {
                            busy = true
                            try {
                                val group = g ?: error("Select a group first.")
                                val groupRef = db.collection("groups").document(group.id)
                                val expenseRef = groupRef.collection("expenses").document(expense.id)
                                val eventRef = groupRef.collection("expenseEvents").document()
                                val actorName = group.members.firstOrNull { it.uid == uid }?.name ?: myName.trim().ifBlank { "Member" }
                                val deletedAt = System.currentTimeMillis()
                                val eventData = mapOf("action" to "deleted", "actorUid" to uid, "actorName" to actorName, "expenseId" to expense.id, "expenseTitle" to expense.title, "amount" to expense.amount, "category" to expense.category, "createdAt" to deletedAt)
                                db.batch().apply { delete(expenseRef); set(eventRef, eventData) }.commit().await()
                                expenseToDelete = null
                                refreshGroupData(group)
                                message = "Expense deleted and activity logged for all group members"
                            } catch (e: Exception) {
                                message = "Delete failed: ${e.localizedMessage}"
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text("Delete expense") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { expenseToDelete = null }) { Text("Cancel") } }
        )
    }
    if (exitDialog) AlertDialog(
        onDismissRequest = { exitDialog = false },
        title = { Text("Exit Pangu?") },
        text = { Text("Your cloud data remains saved. This only closes the app.") },
        confirmButton = { TextButton(onClick = { exitDialog = false; (context as? Activity)?.finishAffinity() }) { Text("Exit") } },
        dismissButton = { TextButton(onClick = { exitDialog = false }) { Text("Cancel") } }
    )
    if (showLeaveDialog) {
        val currentGroup = g
        val isOwner = currentGroup?.ownerUid == uid
        val successor = currentGroup?.members?.firstOrNull { it.uid == leaveSuccessorUid }
        AlertDialog(
            onDismissRequest = { if (!busy) showLeaveDialog = false },
            title = { Text("Leave group?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Pangu will check your latest expenses and settlements before allowing you to leave. Your historical records will remain in the group.")
                    if (isOwner && currentGroup != null) {
                        Text("As the group creator, choose an active member to become the new owner.")
                        currentGroup.members.filter { it.uid != uid }.forEach { member ->
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                RadioButton(
                                    selected = leaveSuccessorUid == member.uid,
                                    onClick = { leaveSuccessorUid = member.uid }
                                )
                                Text(member.name)
                            }
                        }
                        if (currentGroup.members.size <= 1) {
                            Text("Add another member before leaving this group.", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && currentGroup != null && (!isOwner || successor != null),
                    onClick = {
                        scope.launch {
                            busy = true
                            try {
                                val group = currentGroup ?: error("No group selected")
                                val groupRef = db.collection("groups").document(group.id)
                                val freshGroup = groupRef.get().await()
                                require(freshGroup.exists()) { "This group no longer exists." }
                                val activeIds = freshGroup.get("memberIds") as? List<String> ?: emptyList()
                                require(uid in activeIds) { "You are no longer an active member of this group." }
                                val names = freshGroup.get("memberNames") as? Map<String, String> ?: emptyMap()
                                val activeMembers = activeIds.map { Friend(it, names[it] ?: "Member") }
                                val ownerUid = freshGroup.getString("ownerUid") ?: activeIds.firstOrNull().orEmpty()
                                val freshExpenses = groupRef.collection("expenses").get().await().documents.map { d ->
                                    val shares = d.get("shares") as? Map<String, Double> ?: emptyMap()
                                    Triple(d.getString("paidBy") ?: "", d.getDouble("amount") ?: 0.0, shares)
                                }
                                val freshSettlements = groupRef.collection("settlements").get().await().documents.map { d ->
                                    Triple(d.getString("fromUid") ?: "", d.getString("toUid") ?: "", d.getDouble("amount") ?: 0.0)
                                }
                                var latestBalance = 0.0
                                freshExpenses.forEach { (payer, amount, shares) ->
                                    if (payer == uid) latestBalance += amount
                                    latestBalance -= shares[uid] ?: 0.0
                                }
                                freshSettlements.forEach { (from, to, amount) ->
                                    if (from == uid) latestBalance += amount
                                    if (to == uid) latestBalance -= amount
                                }
                                require(abs(latestBalance) < 0.01) {
                                    "You cannot leave yet. Your outstanding balance is ₹${"%.2f".format(abs(latestBalance))}. Settle it first."
                                }
                                val batch = db.batch()
                                val eventRef = groupRef.collection("memberEvents").document()
                                val updates = mutableMapOf<String, Any>(
                                    "memberIds" to FieldValue.arrayRemove(uid),
                                    "memberNames.$uid" to FieldValue.delete(),
                                    "formerMemberIds" to FieldValue.arrayUnion(uid),
                                    "lastMembershipEventId" to eventRef.id
                                )
                                if (ownerUid == uid) {
                                    require(activeMembers.size > 1) { "Add another member before the owner leaves." }
                                    require(leaveSuccessorUid in activeIds && leaveSuccessorUid != uid) { "Choose a valid new owner." }
                                    updates["ownerUid"] = leaveSuccessorUid
                                }
                                batch.update(groupRef, updates)
                                batch.set(eventRef, mapOf(
                                    "action" to "left",
                                    "actorUid" to uid,
                                    "actorName" to (activeMembers.firstOrNull { it.uid == uid }?.name ?: myName),
                                    "targetUid" to uid,
                                    "targetName" to (activeMembers.firstOrNull { it.uid == uid }?.name ?: myName),
                                    "createdAt" to System.currentTimeMillis()
                                ))
                                batch.commit().await()
                                showLeaveDialog = false
                                val remaining = refreshGroups()
                                selected = remaining.firstOrNull { it.id == group.id }
                                if (selected == null) {
                                    expenses = emptyList()
                                    settlements = emptyList()
                                    formerMembers = emptyList()
                                    memberEvents = emptyList()
                                    page = Page.GROUPS
                                } else {
                                    refreshGroupData(selected!!)
                                    page = Page.GROUPS
                                }
                                message = "You left ${group.name}. Your historical transactions were retained."
                            } catch (e: Exception) {
                                message = e.localizedMessage ?: "Could not leave this group."
                            }
                            busy = false
                        }
                    }
                ) { Text("Confirm leave", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { showLeaveDialog = false }) { Text("Cancel") }
            }
        )
    }

    memberToRemove?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!busy) memberToRemove = null },
            title = { Text("Remove ${target.name}?") },
            text = { Text("Any active group member can re-add them later. Their expenses, settlements and membership history will be retained.") },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    memberToRemove = null
                    scope.launch {
                        busy = true
                        try {
                            val group = g ?: error("Select a group before removing a member")
                            val groupRef = db.collection("groups").document(group.id)
                            val batch = db.batch()
                            val eventRef = groupRef.collection("memberEvents").document()
                            batch.update(groupRef, mapOf(
                                "memberIds" to FieldValue.arrayRemove(target.uid),
                                "memberNames.${target.uid}" to FieldValue.delete(),
                                "formerMemberIds" to FieldValue.arrayUnion(target.uid),
                                "lastMembershipEventId" to eventRef.id
                            ))
                            batch.set(eventRef, mapOf(
                                "action" to "removed", "actorUid" to uid,
                                "actorName" to (group.members.firstOrNull { it.uid == uid }?.name ?: myName),
                                "targetUid" to target.uid, "targetName" to target.name,
                                "createdAt" to System.currentTimeMillis()
                            ))
                            batch.commit().await()
                            val updated = refreshGroups().firstOrNull { it.id == group.id } ?: error("Group refresh failed")
                            selected = updated
                            refreshGroupData(updated)
                            message = "${target.name} removed. Historical expenses and balances are retained."
                        } catch (e: Exception) { message = "Remove failed: ${e.localizedMessage}" }
                        busy = false
                    }
                }) { Text("Remove member", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { memberToRemove = null }) { Text("Cancel") }
            }
        )
    }

    expenseToEdit?.let { expense ->
        AlertDialog(
            onDismissRequest = { if (!busy) expenseToEdit = null },
            title = { Text("Edit expense") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editExpenseTitle,
                        onValueChange = { editExpenseTitle = it },
                        label = { Text("Description") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editExpenseAmount,
                        onValueChange = { editExpenseAmount = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Amount (₹)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editExpenseCategory,
                        onValueChange = { editExpenseCategory = it },
                        label = { Text("Category") },
                        singleLine = true
                    )
                    Text("Payer: ${currentMemberName(expense.paidBy, expense.paidByName)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    Text("Split details (₹)", style = MaterialTheme.typography.labelLarge)
                    expense.shares.forEach { (memberUid, _) ->
                        OutlinedTextField(
                            value = editExpenseShares[memberUid] ?: "",
                            onValueChange = { value -> editExpenseShares = editExpenseShares + (memberUid to value.filter { ch -> ch.isDigit() || ch == '.' }) },
                            label = { Text(g?.members?.firstOrNull { it.uid == memberUid }?.name ?: "Former member") },
                            singleLine = true
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && editExpenseTitle.isNotBlank() && (editExpenseAmount.toDoubleOrNull() ?: 0.0) > 0.0 && editExpenseCategory.isNotBlank(), onClick = {
                    scope.launch {
                        busy = true
                        try {
                            val group = g ?: error("Select a group first.")
                            val newAmount = editExpenseAmount.toDoubleOrNull() ?: error("Enter a valid amount.")
                            require(newAmount > 0.0) { "Amount must be greater than zero." }
                            val newShares = editExpenseShares.mapValues { (memberUid, value) ->
                                value.toDoubleOrNull() ?: error("Enter a valid split for ${g?.members?.firstOrNull { it.uid == memberUid }?.name ?: "member"}.")
                            }
                            require(abs(newShares.values.sum() - newAmount) < 0.02) { "Split amounts must add up to the expense total." }
                            db.collection("groups").document(group.id).collection("expenses").document(expense.id).update(
                                mapOf(
                                    "title" to editExpenseTitle.trim(),
                                    "amount" to newAmount,
                                    "category" to editExpenseCategory.trim(),
                                    "shares" to newShares
                                )
                            ).await()
                            expenseToEdit = null
                            refreshGroupData(group)
                            message = "Expense updated"
                        } catch (e: Exception) {
                            message = "Expense update failed: ${e.localizedMessage}"
                        }
                        busy = false
                    }
                }) { Text("Save changes") }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { expenseToEdit = null }) { Text("Cancel") }
            }
        )
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthScreen(
    auth: FirebaseAuth,
    linkExisting: Boolean,
    onAuthenticated: (String) -> Unit,
    onCancelLink: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    var createAccount by remember { mutableStateOf(false) }
    var method by remember { mutableStateOf("Email") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var info by remember { mutableStateOf("") }

    fun finish(credential: com.google.firebase.auth.AuthCredential) {
        scope.launch {
            busy = true
            error = ""
            try {
                val current = auth.currentUser
                val result = if (linkExisting && current?.isAnonymous == true) {
                    current.linkWithCredential(credential).await()
                } else {
                    auth.signInWithCredential(credential).await()
                }
                onAuthenticated(result.user?.uid ?: auth.currentUser?.uid ?: throw IllegalStateException("Authentication returned no user"))
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Could not authenticate. Please try again."
            } finally {
                busy = false
            }
        }
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFFF2F7F5)).verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Surface(color = Color(0xFF087F5B), shape = RoundedCornerShape(16.dp)) {
                    Text("P", Modifier.padding(horizontal = 16.dp, vertical = 9.dp), color = Color.White, style = MaterialTheme.typography.headlineMedium)
                }
                Text(if (linkExisting) "Secure your Pangu account" else "Welcome to Pangu", style = MaterialTheme.typography.headlineSmall, color = Color(0xFF101828))
                Text(
                    if (linkExisting) "Link a permanent sign-in method to this device account. Your current group access will be preserved."
                    else "Sign in or create an account to keep your groups available when you change or reinstall your phone.",
                    color = Color(0xFF667085)
                )
                if (!linkExisting) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !createAccount, onClick = { createAccount = false }, label = { Text("Sign in") })
                        FilterChip(selected = createAccount, onClick = { createAccount = true }, label = { Text("Create account") })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = method == "Email", onClick = { method = "Email"; error = "" }, label = { Text("Email") })
                    FilterChip(selected = method == "Mobile", onClick = { method = "Mobile"; error = "" }, label = { Text("Mobile OTP") })
                }
                if (method == "Email") {
                    OutlinedTextField(email, { email = it }, label = { Text("Email address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(password, { password = it }, label = { Text("Password (6+ characters)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    if (!createAccount && !linkExisting) {
                        TextButton(
                            enabled = !busy && email.contains("@"),
                            onClick = {
                                scope.launch {
                                    busy = true; error = ""; info = ""
                                    try {
                                        auth.sendPasswordResetEmail(email.trim()).await()
                                        info = "Password reset email sent. Check your inbox."
                                    } catch (e: Exception) {
                                        error = e.localizedMessage ?: "Could not send password reset email."
                                    } finally { busy = false }
                                }
                            }
                        ) { Text("Forgot password?") }
                    }
                    Button(
                        enabled = !busy && email.contains("@") && password.length >= 6,
                        onClick = {
                            scope.launch {
                                busy = true; error = ""
                                try {
                                    val credential = EmailAuthProvider.getCredential(email.trim(), password)
                                    val current = auth.currentUser
                                    val result = if (linkExisting && current?.isAnonymous == true) {
                                        current.linkWithCredential(credential).await()
                                    } else if (createAccount) {
                                        auth.createUserWithEmailAndPassword(email.trim(), password).await()
                                    } else {
                                        auth.signInWithEmailAndPassword(email.trim(), password).await()
                                    }
                                    onAuthenticated(result.user?.uid ?: auth.currentUser?.uid ?: error("Authentication returned no user"))
                                } catch (e: Exception) {
                                    error = e.localizedMessage ?: "Email authentication failed."
                                } finally { busy = false }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (linkExisting) "Link email account" else if (createAccount) "Create account" else "Sign in") }
                } else {
                    OutlinedTextField(phone, { phone = it }, label = { Text("Mobile number with country code") }, placeholder = { Text("+919876543210") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    if (verificationId == null) {
                        Button(
                            enabled = !busy && phone.matches(Regex("^\\+[1-9][0-9]{7,14}$")) && activity != null,
                            onClick = {
                                val host = activity ?: return@Button
                                busy = true; error = ""; info = ""
                                val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                                    override fun onVerificationCompleted(credential: com.google.firebase.auth.PhoneAuthCredential) {
                                        finish(credential)
                                    }
                                    override fun onVerificationFailed(e: com.google.firebase.FirebaseException) {
                                        busy = false
                                        error = e.localizedMessage ?: "Phone verification failed."
                                    }
                                    override fun onCodeSent(id: String, token: PhoneAuthProvider.ForceResendingToken) {
                                        verificationId = id
                                        busy = false
                                        info = "Verification code sent."
                                    }
                                }
                                val options = PhoneAuthOptions.newBuilder(auth)
                                    .setPhoneNumber(phone.trim())
                                    .setTimeout(60L, TimeUnit.SECONDS)
                                    .setActivity(host)
                                    .setCallbacks(callbacks)
                                    .build()
                                PhoneAuthProvider.verifyPhoneNumber(options)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Send OTP") }
                    } else {
                        OutlinedTextField(otp, { otp = it.filter(Char::isDigit).take(6) }, label = { Text("6-digit verification code") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Button(
                            enabled = !busy && otp.length == 6,
                            onClick = {
                                val id = verificationId ?: return@Button
                                finish(PhoneAuthProvider.getCredential(id, otp))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (linkExisting) "Verify and link mobile" else "Verify and sign in") }
                        TextButton(onClick = { verificationId = null; otp = ""; info = "" }) { Text("Change number") }
                    }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (info.isNotBlank()) Text(info, color = Color(0xFF067647))
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                if (linkExisting) TextButton(onClick = onCancelLink) { Text("Back to Pangu") }
            }
        }
    }
}
