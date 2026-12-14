package com.splitmate.app

import android.app.Activity
import android.app.DownloadManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.provider.ContactsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.view.WindowCompat
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID
import java.security.SecureRandom
import kotlin.math.abs
import com.splitmate.app.ui.components.GlassMeshBackground
import com.splitmate.app.notifications.NotificationPermissionHandler
import com.splitmate.app.notifications.PanguTopicManager
import com.splitmate.app.notifications.PanguLocalNotifications
import com.splitmate.app.notifications.PanguReminderScheduler
import com.splitmate.app.notifications.PanguSharedReminderScheduler
import com.splitmate.app.notifications.PaymentReminderSection

private fun newInviteToken(): String = ByteArray(32).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }

private val baseCategories = listOf("Food & Drinks", "Groceries", "Travel", "Transport", "Accommodation", "Shopping", "Entertainment", "Utilities", "Medical", "Rent", "Other")



private fun isVersionNewer(candidate: String, current: String): Boolean {
    val candidateParts = candidate.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
    val currentParts = current.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
    for (index in 0 until maxOf(candidateParts.size, currentParts.size)) {
        val candidatePart = candidateParts.getOrElse(index) { 0 }
        val currentPart = currentParts.getOrElse(index) { 0 }
        if (candidatePart != currentPart) return candidatePart > currentPart
    }
    return false
}

class MainActivity : ComponentActivity() {
    private val invite = MutableStateFlow<String?>(null)
    private val notificationGroup = MutableStateFlow<String?>(null)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashDiagnostics.install(this)
        // Keep system status/navigation bars in their own inset areas while Compose draws edge-to-edge.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        invite.value = intent?.data?.getQueryParameter("code")
        notificationGroup.value = intent?.data?.takeIf { it.scheme == "pangu" && it.host == "group" }?.lastPathSegment ?: intent?.getStringExtra("groupId")
        FirebaseApp.initializeApp(this)
        setContent {
            val preferences = getSharedPreferences("pangu_preferences", android.content.Context.MODE_PRIVATE)
            val themeSettings by PanguThemeSettingsStore.settings(this@MainActivity)
                .collectAsState(initial = PanguThemeSettings())
            var themeMode by remember { mutableStateOf(preferences.getString("theme_mode", "System") ?: "System") }
            val activePack = panguThemePackFor(themeSettings)
            val colors = panguMaterialColorScheme(themeSettings.skin)
            val darkTheme = colors.background.red < 0.2f
            SideEffect {
                window.statusBarColor = if (darkTheme) android.graphics.Color.rgb(16, 23, 20) else android.graphics.Color.rgb(240, 247, 243)
                window.navigationBarColor = if (darkTheme) android.graphics.Color.rgb(16, 23, 20) else android.graphics.Color.rgb(240, 247, 243)
                WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !darkTheme
                WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = !darkTheme
            }
            MaterialTheme(
                colorScheme = colors,
                typography = activePack.typography,
                shapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(30.dp))
            ) {
                androidx.compose.animation.AnimatedContent(
                    targetState = "${activePack.id}:${themeSettings.skin.name}",
                    label = "pangu-theme-pack-transition"
                ) {
                    androidx.compose.runtime.CompositionLocalProvider(LocalPanguPack provides activePack) {
                        PanguEntry(invite, notificationGroup, themeMode) { mode ->
                            themeMode = mode
                            preferences.edit().putString("theme_mode", mode).apply()
                        }
                    }
                }
            }
        }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent); setIntent(intent)
        invite.value = intent.data?.getQueryParameter("code")
        notificationGroup.value = intent.data?.takeIf { it.scheme == "pangu" && it.host == "group" }?.lastPathSegment ?: intent.getStringExtra("groupId")
    }
}


@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterialApi::class)
@Composable
fun PanguApp(inviteFlow: MutableStateFlow<String?>, notificationGroupFlow: MutableStateFlow<String?>, themeMode: String, onThemeModeChange: (String) -> Unit, isSystemAdmin: Boolean = false, initialAdminView: Boolean = false) {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    val repository = remember { FirestoreRepository(db) }
    val context = LocalContext.current
    var crashReport by remember { mutableStateOf(CrashDiagnostics.readReport(context)) }
    var showCrashNotice by remember { mutableStateOf(!crashReport.isNullOrBlank()) }
    val prefs = remember { context.getSharedPreferences("pangu_preferences", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val inviteCode by inviteFlow.collectAsState()
    val notificationGroupId by notificationGroupFlow.collectAsState()
    val requestNotificationPermission = NotificationPermissionHandler()
    var uid by remember { mutableStateOf(auth.currentUser?.uid.orEmpty()) }
    var signedIn by remember { mutableStateOf(auth.currentUser != null) }
    var showAccountAuth by remember { mutableStateOf(false) }
    var myName by remember { mutableStateOf(auth.currentUser?.displayName.orEmpty()) }
    var setupName by remember { mutableStateOf(auth.currentUser?.displayName.orEmpty()) }
    var profileMobile by remember { mutableStateOf(auth.currentUser?.phoneNumber.orEmpty()) }
    var profileDob by remember { mutableStateOf("") }
    var profileUpiId by remember { mutableStateOf("") }
    var profilePhotoUri by remember { mutableStateOf(prefs.getString("profile_photo_uri_${auth.currentUser?.uid.orEmpty()}", "").orEmpty()) }
    var showNameSetup by remember { mutableStateOf(auth.currentUser != null && auth.currentUser?.displayName.isNullOrBlank() && prefs.getString("display_name_${auth.currentUser?.uid.orEmpty()}", "").isNullOrBlank()) }
    var showLearningCenter by remember { mutableStateOf(false) }
    var groups by remember { mutableStateOf(listOf<Group>()) }
    var selected by remember { mutableStateOf<Group?>(null) }
    var expenses by remember { mutableStateOf(listOf<Expense>()) }
    var settlements by remember { mutableStateOf(listOf<Settlement>()) }
    var formerMembers by remember { mutableStateOf(listOf<Friend>()) }
    var memberEvents by remember { mutableStateOf(listOf<MemberEvent>()) }
    var expenseEvents by remember { mutableStateOf(listOf<ExpenseEvent>()) }
    var customActivityEvents by remember { mutableStateOf(listOf<CustomActivityEvent>()) }
    var notificationReadAt by remember { mutableStateOf(0L) }
    var showAddActivityDialog by remember { mutableStateOf(false) }
    var showAddActions by remember { mutableStateOf(false) }
    var customActivityNote by remember { mutableStateOf("") }
    var activeDialog by remember { mutableStateOf<PanguDialogState>(PanguDialogState.None) }
    var isSubmitting by remember { mutableStateOf(false) }
    var editExpenseTitle by remember { mutableStateOf("") }
    var editExpenseAmount by remember { mutableStateOf("") }
    var editExpenseCategory by remember { mutableStateOf("Other") }
    var editExpenseShares by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var editExpensePayer by remember { mutableStateOf("") }
    var editExpenseDate by remember { mutableStateOf(System.currentTimeMillis()) }
    var leaveSuccessorUid by remember { mutableStateOf("") }
    var categories by remember { mutableStateOf(baseCategories) }
    var adminSession by remember { mutableStateOf(initialAdminView && isSystemAdmin) }
    var page by remember { mutableStateOf(if (initialAdminView && isSystemAdmin) Page.ADMIN else Page.HOME) }
    var settingsSection by remember { mutableStateOf("Profile") }
    var groupSection by remember { mutableStateOf("Activity") }
    var activitySection by remember { mutableStateOf("Expenses") }
    var showAddExpenseForm by remember { mutableStateOf(false) }
    var addExpenseOperationId by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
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
    var selectedMemberIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var expenseDateMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var categoryToAdd by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    var categoryMenu by remember { mutableStateOf(false) }
    var payerMenu by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var syncing by remember { mutableStateOf(false) }
    var lastSyncedAt by remember { mutableStateOf(0L) }
    var message by remember { mutableStateOf("Connecting to cloud…") }
    var updateChecking by remember { mutableStateOf(false) }
    var updateDownloading by remember { mutableStateOf(false) }
    var updateStatus by remember { mutableStateOf("You are using the installed version.") }
    var latestVersion by remember { mutableStateOf("") }
    var updateDownloadUrl by remember { mutableStateOf("") }
    var pendingUpiSuggestion by remember { mutableStateOf<SettlementSuggestion?>(null) }
    var pendingUpiAmountPaise by remember { mutableStateOf(0L) }
    var pendingUpiReceiptId by remember { mutableStateOf("") }
    var upiEntrySuggestion by remember { mutableStateOf<SettlementSuggestion?>(null) }
    var upiIdEntry by remember { mutableStateOf("") }
    var upiEntryChatRequest by remember { mutableStateOf<ChatMessage.SettlementRequest?>(null) }
    var pendingChatUpiRequest by remember { mutableStateOf<ChatMessage.SettlementRequest?>(null) }
    var pendingChatUpiViewModel by remember { mutableStateOf<PanguChatViewModel?>(null) }
    val panguSettings by PanguThemeSettingsStore.settings(context).collectAsState(initial = PanguThemeSettings())
    val panguExperience = remember(panguSettings) { panguExperienceFor(panguSettings) }
    val upiPaymentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val response = result.data?.getStringExtra("response") ?: result.data?.data?.encodedQuery
        when (val parsed = PanguIntentHelper.parseUpiResponse(response)) {
            is UpiResult.Success -> {
                val chatRequest = pendingChatUpiRequest
                val chatViewModel = pendingChatUpiViewModel
                if (chatRequest != null && chatViewModel != null) {
                    chatViewModel.settleUp(chatRequest.payeeUid, chatRequest.amountPaise, parsed.upiTxnId)
                    pendingChatUpiRequest = null
                    pendingChatUpiViewModel = null
                    message = "UPI payment response received. Pangu is recording the settlement in group chat."
                } else {
                    val suggestion = pendingUpiSuggestion
                    if (suggestion != null) scope.launch {
                    busy = true
                    try {
                        val groupId = selected?.id ?: error("Open the group again before completing settlement.")
                        repository.processSettlement(groupId, suggestion, uid, pendingUpiAmountPaise, pendingUpiReceiptId)
                        val refreshedData = repository.getGroupData(groupId, baseCategories)
                        categories = refreshedData.categories
                        formerMembers = refreshedData.formerMembers
                        memberEvents = refreshedData.memberEvents
                        expenseEvents = refreshedData.expenseEvents
                        customActivityEvents = refreshedData.customActivityEvents
                        notificationReadAt = refreshedData.notificationReadAt
                        expenses = refreshedData.expenses
                        settlements = refreshedData.settlements
                        message = "Payment declaration recorded. Receipt created; ${suggestion.to.name} must confirm receipt before balances are cleared."
                    } catch (e: Exception) {
                        message = "Could not record the UPI settlement request: ${e.localizedMessage}"
                    } finally { busy = false; pendingUpiSuggestion = null }
                    }
                }
            }
            is UpiResult.Pending -> {
                pendingChatUpiRequest = null
                pendingChatUpiViewModel = null
                pendingUpiSuggestion = null
                message = "UPI payment is pending. Pangu has not changed your balance."
            }
            is UpiResult.Failed -> {
                pendingChatUpiRequest = null
                pendingChatUpiViewModel = null
                pendingUpiSuggestion = null
                message = "UPI payment was not confirmed (${parsed.errorCode}). No balance was changed."
            }
            UpiResult.Cancelled -> {
                pendingChatUpiRequest = null
                pendingChatUpiViewModel = null
                pendingUpiSuggestion = null
                message = "UPI payment cancelled. No balance was changed."
            }
        }
    }

    suspend fun refreshGroups(): List<Group> {
        val list = repository.getGroupsForMember(uid)
        groups = list
        PanguTopicManager.syncSubscriptions(context, list.map { it.id })
        return list
    }

    suspend fun refreshGroupData(g: Group) {
        val data = repository.getGroupData(g.id, baseCategories)
        categories = data.categories
        formerMembers = data.formerMembers
        memberEvents = data.memberEvents
        expenseEvents = data.expenseEvents
        customActivityEvents = data.customActivityEvents
        notificationReadAt = data.notificationReadAt
        expenses = data.expenses
        settlements = data.settlements
    }

    suspend fun syncNow() {
        if (syncing || loading || busy) return
        syncing = true
        try {
            val previousGroup = selected
            val refreshedGroups = refreshGroups()
            val refreshedGroup = previousGroup?.let { old ->
                refreshedGroups.firstOrNull { it.id == old.id } ?: old
            }
            if (refreshedGroup != null) {
                selected = refreshedGroup
                refreshGroupData(refreshedGroup)
            }
            lastSyncedAt = System.currentTimeMillis()
            message = if (refreshedGroup != null) {
                "Sync complete • ${refreshedGroup.name}"
            } else {
                "Sync complete • Groups updated"
            }
        } catch (e: Exception) {
            message = "Sync failed. Check your connection and try again. ${e.localizedMessage.orEmpty()}"
        } finally {
            syncing = false
        }
    }

    fun openGroup(g: Group) {
        selected = g; page = Page.DETAILS; groupSection = "Activity"; activitySection = "Expenses"; showAddExpenseForm = false; expenses = emptyList(); settlements = emptyList()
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

    val contactPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val contactUri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && contactUri != null) {
            val projection = arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER)
            val contact = context.contentResolver.query(contactUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0).orEmpty() to cursor.getString(1).orEmpty() else null
            }
            val group = selected
            if (contact == null || contact.second.isBlank()) message = "Choose a contact with a phone number."
            else if (group == null) message = "Open a group before inviting a contact."
            else {
                val inviteText = "Join my Pangu group '${group.name}'.\\nTap this link to open Pangu: https://splitmate-expenses.web.app/join?code=${group.inviteCode}\\nIf the link does not open the app, use this invite token: ${group.inviteCode}"
                val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(contact.second)}")).apply { putExtra("sms_body", inviteText) }
                try { context.startActivity(smsIntent); message = "Invitation prepared for ${contact.first.ifBlank { contact.second }}." }
                catch (_: Exception) { share(inviteText) }
            }
        }
    }

    val xlsxLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { uri ->
        if (uri != null) scope.launch { try {
            val g = selected ?: return@launch
            context.contentResolver.openOutputStream(uri)?.use { it.write(buildPanguXlsx(g.name, expenses, g.members, settlements, memberEvents, expenseEvents, customActivityEvents)) }
            message = "Excel report exported"
        } catch (e: Exception) { message = "Excel export failed: ${e.localizedMessage}" } }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch { try {
            val g = selected ?: return@launch
            context.contentResolver.openOutputStream(uri)?.use { it.write(buildPanguPdf(g.name, expenses, g.members, settlements)) }
            message = "PDF report exported"
        } catch (e: Exception) { message = "PDF export failed: ${e.localizedMessage}" } }
    }

    val profilePhotoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            profilePhotoUri = uri.toString()
            prefs.edit().putString("profile_photo_uri_$uid", uri.toString()).apply()
        }
    }

    LaunchedEffect(signedIn) {
        if (signedIn) {
            try {
                uid = auth.currentUser?.uid ?: error("No signed-in account")
                val signedInUser = auth.currentUser
                val userProfilePrefs = prefs.getString("display_name_$uid", "").orEmpty()
                val profileRef = db.collection("users").document(uid)
                val existingProfile = profileRef.get().await()
                if (!existingProfile.exists()) {
                    val now = System.currentTimeMillis()
                    val baselineName = signedInUser?.displayName?.takeIf { it.isNotBlank() }
                        ?: userProfilePrefs.takeIf { it.isNotBlank() }
                        ?: ""
                    profileRef.set(
                        mapOf(
                            "uid" to uid,
                            "displayName" to baselineName,
                            "email" to signedInUser?.email.orEmpty(),
                            "mobileNumber" to signedInUser?.phoneNumber.orEmpty(),
                            "mobileVerified" to false,
                            "dateOfBirth" to "",
                            "emailVerified" to (signedInUser?.isEmailVerified == true),
                            "createdAt" to now,
                            "updatedAt" to now
                        )
                    ).await()
                }
                val latestFcmToken = context.getSharedPreferences("pangu_prefs", android.content.Context.MODE_PRIVATE).getString("fcm_token", null)
                if (!latestFcmToken.isNullOrBlank()) {
                    // Token registration is optional and must never prevent the signed-in user reaching Home.
                    runCatching {
                        profileRef.set(mapOf("fcm_token" to latestFcmToken, "updatedAt" to System.currentTimeMillis()), SetOptions.merge()).await()
                    }
                }
                myName = signedInUser?.displayName?.takeIf { it.isNotBlank() }
                    ?: userProfilePrefs.takeIf { it.isNotBlank() }
                    ?: ""
                setupName = myName
                showNameSetup = myName.isBlank()
                profileMobile = signedInUser?.phoneNumber.orEmpty()
                profileDob = ""
                profileUpiId = ""
                profilePhotoUri = prefs.getString("profile_photo_uri_$uid", "").orEmpty()
                try {
                    val profile = db.collection("users").document(uid).get().await()
                    if (profile.exists()) {
                        profileMobile = profile.getString("mobileNumber") ?: profileMobile
                        profileDob = profile.getString("dateOfBirth").orEmpty()
                        profileUpiId = profile.getString("upiId").orEmpty()
                    }
                } catch (_: Exception) {
                    // Profile metadata is optional for legacy accounts and must not block group loading.
                }
                val list = refreshGroups()
                showLearningCenter = !showNameSetup && !prefs.getBoolean("pangu_learning_completed_$uid", false)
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
                if (initialAdminView && isSystemAdmin) page = Page.ADMIN
            } catch (e: Exception) { message = "Cloud load failed; existing data is safe. ${e.localizedMessage}" }
        }
        loading = false
    }
    // Free foreground notifications: observe expense events for groups the signed-in member can access.
    // The first snapshot is a baseline, so joining/reopening the app never re-notifies old expenses.
    DisposableEffect(groups, uid, signedIn) {
        val registrations = mutableListOf<com.google.firebase.firestore.ListenerRegistration>()
        if (signedIn && uid.isNotBlank()) {
            groups.forEach { group ->
                var receivedInitialSnapshot = false
                val registration = db.collection("groups").document(group.id)
                    .collection("expenseEvents")
                    .addSnapshotListener { snapshot, error ->
                        if (error != null || snapshot == null) return@addSnapshotListener
                        if (!receivedInitialSnapshot) {
                            receivedInitialSnapshot = true
                            return@addSnapshotListener
                        }
                        snapshot.documentChanges
                            .filter { it.type == com.google.firebase.firestore.DocumentChange.Type.ADDED }
                            .forEach { change ->
                                val event = change.document
                                val actorUid = event.getString("actorUid").orEmpty()
                                val action = event.getString("action").orEmpty()
                                if (action == "added" && actorUid.isNotBlank() && actorUid != uid) {
                                    PanguLocalNotifications.showNewExpense(
                                        context = context,
                                        groupId = group.id,
                                        eventId = event.id
                                    )
                                }
                            }
                    }
                registrations += registration
            }
        }
        onDispose { registrations.forEach { it.remove() } }
    }

    LaunchedEffect(signedIn, uid) { if (signedIn && uid.isNotBlank()) { PanguReminderScheduler.ensureScheduled(context); PanguSharedReminderScheduler.ensureScheduled(context) } }
    LaunchedEffect(selected?.id) { selected?.id?.let { prefs.edit().putString("last_group_id", it).apply() } }
    LaunchedEffect(inviteCode) {
        if (!inviteCode.isNullOrBlank()) { joinCode = inviteCode!!; pendingInvite = true; selected = null; page = Page.HOME; inviteFlow.value = null; message = "Invite link received. Confirm your name and join." }
    }
    LaunchedEffect(notificationGroupId, groups) {
        val targetId = notificationGroupId
        if (!targetId.isNullOrBlank() && groups.isNotEmpty()) {
            val target = groups.firstOrNull { it.id == targetId }
            if (target != null) { openGroup(target); groupSection = "Chat" } else message = "This group is unavailable for the signed-in account."
            notificationGroupFlow.value = null
        }
    }

    if (!signedIn || showAccountAuth) {
        AuthScreen(
            auth = auth,
            linkExisting = showAccountAuth,
            onAuthenticated = { newUid, requestedAdminView ->
                uid = newUid
                if (!showAccountAuth) {
                    adminSession = requestedAdminView
                    page = if (requestedAdminView) Page.ADMIN else Page.HOME
                }
                signedIn = true
                showAccountAuth = false
                loading = true
            },
            onCancelLink = { showAccountAuth = false }
        )
        return
    }

    val g = selected
    // Settlement suggestions must include removed/left members with retained historical balances.
    val settlementMembers = remember(g, formerMembers) {
        (g?.members.orEmpty() + formerMembers).distinctBy { it.uid }
    }
    fun currentMemberName(memberUid: String, snapshotName: String): String =
        g?.members?.firstOrNull { it.uid == memberUid }?.name?.takeIf { it.isNotBlank() } ?: snapshotName
    val balances = remember(settlementMembers, expenses, settlements) {
        GroupBalanceCalculator.balancesFor(settlementMembers, expenses, settlements)
    }

    fun launchChatUpiPayment(
        request: ChatMessage.SettlementRequest,
        viewModel: PanguChatViewModel,
        payeeUpiId: String
    ) {
        val intent = PanguIntentHelper.buildUpiPayIntent(
            payeeUpiId = payeeUpiId,
            payeeName = request.payeeName,
            amountPaise = request.amountPaise,
            note = "Pangu group settlement",
            transactionRefId = "PANGU-${UUID.randomUUID()}"
        )
        if (intent == null) {
            message = "Enter a valid UPI ID and settlement amount before continuing."
        } else {
            pendingChatUpiRequest = request
            pendingChatUpiViewModel = viewModel
            runCatching { upiPaymentLauncher.launch(intent) }
                .onFailure {
                    pendingChatUpiRequest = null
                    pendingChatUpiViewModel = null
                    message = "No compatible UPI app is available on this device."
                }
        }
    }

    fun launchUpiPayment(suggestion: SettlementSuggestion, payeeUpiId: String) {
        val amountPaise = kotlin.math.round(suggestion.amount * 100.0).toLong()
        val intent = PanguIntentHelper.buildUpiPayIntent(
            payeeUpiId = payeeUpiId,
            payeeName = suggestion.to.name,
            amountPaise = amountPaise,
            note = "Pangu group settlement",
            transactionRefId = "PANGU-${UUID.randomUUID()}"
        )
        if (intent == null) {
            message = "Enter a valid UPI ID and settlement amount before continuing."
        } else {
            pendingUpiSuggestion = suggestion
            pendingUpiAmountPaise = amountPaise
            pendingUpiReceiptId = UUID.randomUUID().toString()
            runCatching { upiPaymentLauncher.launch(intent) }
                .onFailure {
                    pendingUpiSuggestion = null
                    message = "No compatible UPI app is available on this device."
                }
        }
    }

    fun scanReceiverUpiQr() {
        GmsBarcodeScanning.getClient(context).startScan()
            .addOnSuccessListener { barcode ->
                val vpa = PanguIntentHelper.extractVpaFromQr(barcode.rawValue)
                val suggestion = upiEntrySuggestion
                if (vpa == null) {
                    message = "That QR code is not a valid UPI payment QR. Please scan the receiver's UPI QR."
                } else if (suggestion != null) {
                    upiIdEntry = vpa
                    launchUpiPayment(suggestion, vpa)
                    upiEntrySuggestion = null
                }
            }
            .addOnFailureListener { error ->
                message = "Could not scan the UPI QR: ${error.localizedMessage.orEmpty()}"
            }
    }

    CompositionLocalProvider(
        LocalPanguExperience provides panguExperience,
        LocalPanguPersona provides panguSettings.persona
    ) {
    GlassMeshBackground(
        modifier = Modifier.fillMaxSize(),
        darkTheme = MaterialTheme.colorScheme.background.red < 0.2f
    ) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        val pullRefreshState = rememberPullRefreshState(
            refreshing = syncing,
            onRefresh = { scope.launch { syncNow() } }
        )
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().pullRefresh(pullRefreshState)
        ) {
        Column(
            Modifier.fillMaxHeight().widthIn(max = 1120.dp).fillMaxWidth()
                .align(Alignment.TopCenter)
                .then(if (page == Page.DETAILS && groupSection == "Chat") Modifier else Modifier.verticalScroll(rememberScrollState()))
                .padding(if (page == Page.DETAILS && groupSection == "Chat") PaddingValues(horizontal = 4.dp, vertical = 4.dp) else PaddingValues(horizontal = 18.dp, vertical = 16.dp)),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        val isMessengerScreen = page == Page.DETAILS && groupSection == "Chat"
        if (!isMessengerScreen) {
        PanguAppHeader(
            isLoading = loading,
            notificationCount = (memberEvents.map { it.createdAt } + expenseEvents.map { it.createdAt } + customActivityEvents.map { it.createdAt } + settlements.map { it.createdAt }).count { it > notificationReadAt },
            onNotificationsClick = {
                val activeGroup = selected
                if (activeGroup != null) {
                    page = Page.DETAILS
                    groupSection = "Activity"
                    activitySection = "All activity"
                    scope.launch {
                        try {
                            val readAt = System.currentTimeMillis()
                            repository.markGroupNotificationsRead(activeGroup.id, uid, readAt)
                            notificationReadAt = readAt
                        } catch (e: Exception) {
                            message = "Could not clear notifications. ${e.localizedMessage.orEmpty()}"
                        }
                    }
                } else {
                    page = Page.GROUPS
                }
            }
        )
        OutlinedButton(
            onClick = { scope.launch { syncNow() } },
            enabled = !syncing && !loading && !busy,
            modifier = Modifier.align(Alignment.End).widthIn(min = 112.dp, max = 128.dp).height(40.dp),
            shape = RoundedCornerShape(50),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (syncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(if (syncing) "Syncing…" else "Sync", style = MaterialTheme.typography.labelLarge)
            }
        }
        if (lastSyncedAt > 0L) {
            Text(
                "Last synced: ${SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(lastSyncedAt))}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (message.isNotBlank() && !message.startsWith("Cloud synced")) {
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
        }
        PanguLayoutPageFrame(
            layoutStyle = panguExperience.layoutStyle,
            modifier = Modifier.fillMaxWidth().then(if (isMessengerScreen) Modifier.fillMaxHeight() else Modifier)
        ) {
        when (page) {
            Page.HOME -> {
                HomeDashboardSection(
                    displayName = myName,
                    groups = groups,
                    selectedGroup = g,
                    currentUid = uid,
                    expenses = expenses,
                    balances = balances,
                    currentMemberName = { memberUid, snapshotName -> currentMemberName(memberUid, snapshotName) },
                    onViewGroups = { page = Page.GROUPS },
                    onCreateGroup = { groupName = ""; activeDialog = PanguDialogState.CreateGroup },
                    onOpenSelectedGroup = { groupSection = "Activity"; activitySection = "Expenses"; showAddExpenseForm = false; page = Page.DETAILS },
                    onOpenReports = { page = Page.CHARTS },
                    onOpenFaq = { settingsSection = "FAQ"; page = Page.SETTINGS },
                    onOpenGroup = { openGroup(it) }
                )
            }
            Page.GROUPS -> {
                GroupsSection(
                    groups = groups,
                    loading = loading,
                    isSubmitting = isSubmitting,
                    busy = busy,
                    joinCode = joinCode,
                    canJoin = joinCode.length == 64 && myName.isNotBlank(),
                    onCreateGroup = { groupName = ""; activeDialog = PanguDialogState.CreateGroup },
                    onOpenGroup = { openGroup(it) },
                    onJoinCodeChange = { value ->
                        joinCode = value.filter { ch -> ch.isDigit() || ch.lowercaseChar() in 'a'..'f' }.take(64).lowercase()
                    },
                    onJoinGroup = {
                        scope.launch {
                            busy = true
                            try {
                                val code = joinCode.trim()
                                val groupId = repository.joinGroup(code, uid, myName.trim())
                                val joined = refreshGroups().firstOrNull { it.id == groupId } ?: error("Group refresh failed")
                                prefs.edit().putString("display_name_$uid", myName.trim()).apply()
                                joinCode = ""; pendingInvite = false; openGroup(joined); message = "Joined ${joined.name}"
                            } catch (e: Exception) { message = "Join failed: ${e.localizedMessage}" }
                            busy = false
                        }
                    }
                )
            }

            Page.DETAILS -> {
                if (g == null) { Text("Select a group."); Button(onClick = { page = Page.GROUPS }) { Text("Groups") } }
                else {
                    if (groupSection != "Chat") {
                    GroupDetailHeader(
                        group = g,
                        onShareSummary = {
                            val debts = DebtSimplifier.suggestions(settlementMembers, balances)
                            val spendPaise = expenses.sumOf { kotlin.math.round(it.amount * 100.0).toLong() }
                            val summary = buildString {
                                append("Pangu group: ${g.name}\n")
                                append("Total spend: ₹${String.format(Locale.US, "%.2f", spendPaise / 100.0)}\n")
                                append("Simplified balances:\n")
                                if (debts.isEmpty()) append("All balances are settled.")
                                else debts.forEach { debt ->
                                    append("• ${debt.from.name} pays ${debt.to.name}: ₹${String.format(Locale.US, "%.2f", debt.amount)}\n")
                                }
                            }
                            PanguIntentHelper.shareToWhatsApp(context, summary)
                        },
                        onLeaveGroup = { leaveSuccessorUid = ""; activeDialog = PanguDialogState.LeaveGroup },
                        leaveEnabled = !busy
                    )
                    if (groupSection == "Overview") GroupOverviewCard(
                        group = g,
                        expenses = expenses,
                        settlements = settlements,
                        balances = balances,
                        members = settlementMembers,
                        currentUid = uid,
                        onOpenSettleUp = {
                            groupSection = "Activity"
                            activitySection = "Settle up"
                        }
                    )
                    }
                    ScrollableTabRow(
                        selectedTabIndex = listOf("Overview", "Activity", "Member", "Chat", "Chart").indexOf(groupSection).coerceAtLeast(0),
                        edgePadding = 0.dp,
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        listOf("Overview", "Activity", "Member", "Chat", "Chart").forEach { section ->
                            Tab(
                                selected = groupSection == section,
                                onClick = {
                                    groupSection = section
                                    if (section != "Activity") showAddExpenseForm = false
                                },
                                text = { Text(section, color = if (groupSection == section) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant) }
                            )
                        }
                    }
                    if (groupSection == "Activity") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = { activitySection = "Expenses"; showAddExpenseForm = false }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) { Text("Expenses") }
                            OutlinedButton(onClick = { activitySection = "All activity"; showAddExpenseForm = false }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) { Text("All activity") }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = { activitySection = "Settle up"; showAddExpenseForm = false }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                                Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Settle up")
                            }
                            OutlinedButton(onClick = { activitySection = "Reminders"; showAddExpenseForm = false }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                                Text("Reminders")
                            }
                            Box(Modifier.weight(1f)) {
                                FilledTonalButton(onClick = { showAddActions = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                                    Icon(Icons.Default.Add, contentDescription = "Add activity", modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Add activity")
                                }
                                DropdownMenu(expanded = showAddActions, onDismissRequest = { showAddActions = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Add expense") },
                                        leadingIcon = { Icon(Icons.Default.Payments, null) },
                                        onClick = {
                                            CrashDiagnostics.recordContext(context, "Group activity", "Add Expense selected; opening expense form")
                                            showAddActions = false
                                            activitySection = "Expenses"
                                            showAddExpenseForm = true
                                        }
                                    )
                                    DropdownMenuItem(text = { Text("Add custom activity") }, leadingIcon = { Icon(Icons.Default.Edit, null) }, onClick = { showAddActions = false; customActivityNote = ""; showAddActivityDialog = true })
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    if (groupSection == "Chart") {
                        ChartsReportsSection(
                            group = g,
                            expenses = expenses,
                            onExportReports = { page = Page.EXPORT }
                        )
                    }
                    if (groupSection == "Chat") {
                        val chatViewModel = remember(g.id, uid) {
                            PanguChatViewModel(
                                context = context,
                                groupId = g.id,
                                currentUid = uid,
                                currentName = g.members.firstOrNull { it.uid == uid }?.name
                                    ?: myName.trim().ifBlank { "Member" }
                            )
                        }
                        PanguChatScreen(
                            viewModel = chatViewModel,
                            onUpiPayment = { request ->
                                scope.launch {
                                    try {
                                        val profile = db.collection("users").document(request.payeeUid).get().await()
                                        val payeeUpiId = request.payeeUpiId.ifBlank {
                                            profile.getString("upiId").orEmpty()
                                        }.trim()
                                        if (payeeUpiId.isBlank()) {
                                            upiEntryChatRequest = request
                                            pendingChatUpiViewModel = chatViewModel
                                            upiEntrySuggestion = null
                                            upiIdEntry = ""
                                        } else launchChatUpiPayment(request, chatViewModel, payeeUpiId)
                                    } catch (e: Exception) {
                                        message = "Could not load the recipient's UPI details: ${e.localizedMessage}"
                                    }
                                }
                            },
                            onQuickSplit = { amountPaise, receiptText ->
                                activitySection = "Expenses"
                                groupSection = "Activity"
                                selectedMemberIds = g.members.map { it.uid }.toSet()
                                customShares = emptyMap()
                                splitMode = "Equal"
                                payerId = uid
                                payerName = g.members.firstOrNull { it.uid == uid }?.name ?: myName
                                amountText = amountPaise?.let { (it / 100.0).toString() }.orEmpty()
                                title = receiptText.lineSequence().firstOrNull()?.trim()?.take(60)
                                    .orEmpty().ifBlank { "Receipt expense" }
                                showAddExpenseForm = true
                            },
                            onReceiptScan = { extracted ->
                                message = "Receipt scanned. Review the extracted text in the chat composer and use Quick split to create the expense."
                            },
                            onRequestSettlement = {
                                val request = DebtSimplifier.suggestions(settlementMembers, balances)
                                    .firstOrNull { it.from.uid == uid }
                                if (request == null) {
                                    message = "There is no outstanding amount owed by you to request right now."
                                } else {
                                    scope.launch {
                                        busy = true
                                        try {
                                            repository.requestSettlement(g.id, request, uid)
                                            refreshGroupData(g)
                                            activitySection = "Settle up"
                                            groupSection = "Activity"
                                            message = "Payment request sent to ${request.to.name}. They can confirm after receiving it."
                                        } catch (e: Exception) {
                                            message = "Settlement request failed: ${e.localizedMessage ?: "please try again"}"
                                        } finally {
                                            busy = false
                                        }
                                    }
                                }
                            }
                        )
                    }
                    if (groupSection == "Member") {
                        GroupMembersSection(
                            group = g,
                            currentUid = uid,
                            expenseCount = expenses.size,
                            balances = balances,
                            formerMembers = formerMembers,
                            busy = busy,
                            onUpgradeInvite = {
                                scope.launch {
                                    busy = true
                                    try {
                                        val token = newInviteToken()
                                        repository.rotateInvite(g.id, g.inviteCode, token, g.name)
                                        val updated = g.copy(inviteCode = token)
                                        selected = updated
                                        groups = groups.map { if (it.id == updated.id) updated else it }
                                        message = "Invite security upgraded. Share the new link with members."
                                    } catch (e: Exception) { message = "Invite upgrade failed: ${e.localizedMessage}" }
                                    busy = false
                                }
                            },
                            onShareInvite = {
                                share("Join my Pangu group '${g.name}'.\nTap this link to open Pangu: https://splitmate-expenses.web.app/join?code=${g.inviteCode}\nIf the link does not open the app, use this invite token: ${g.inviteCode}")
                            },
                            onCopyInvite = {
                                val inviteText = "Join my Pangu group '${g.name}'.\nhttps://splitmate-expenses.web.app/join?code=${g.inviteCode}\nInvite code: ${g.inviteCode}"
                                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Pangu group invitation", inviteText))
                                message = "Group invitation copied."
                            },
                            onAddFromContacts = {
                                contactPickerLauncher.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
                            },
                            onRemoveMember = { member -> activeDialog = PanguDialogState.RemoveMember(member) },
                            onRejoinMember = { former ->
                                scope.launch {
                                    busy = true
                                    try {
                                        repository.rejoinMember(
                                            g.id, uid,
                                            g.members.firstOrNull { it.uid == uid }?.name ?: myName,
                                            former
                                        )
                                        val updated = refreshGroups().firstOrNull { it.id == g.id } ?: error("Group refresh failed")
                                        selected = updated
                                        refreshGroupData(updated)
                                        message = "${former.name} re-added. Previous transactions remain linked."                                    } catch (e: Exception) { message = "Re-add failed: ${e.localizedMessage}" }
                                    busy = false                                }
                            },
                            onPayViaUpi = { suggestion ->
                                if (suggestion.from.uid == uid) scope.launch {
                                    try {
                                        val profile = db.collection("users").document(suggestion.to.uid).get().await()
                                        val savedUpiId = profile.getString("upiId").orEmpty().trim()
                                        upiEntrySuggestion = suggestion
                                        upiIdEntry = savedUpiId
                                    } catch (e: Exception) {
                                        message = "Could not load the recipient's UPI details: ${e.localizedMessage}"
                                    }
                                }
                            },
                            onWhatsAppNudge = { suggestion, persona ->
                                // Give immediate feedback; profile lookup can take a moment on mobile data.
                                android.widget.Toast.makeText(context, "Preparing WhatsApp reminder…", android.widget.Toast.LENGTH_SHORT).show()
                                scope.launch {
                                    try {
                                        // Profile reads are optional: a privacy rule or legacy profile must not block a reminder.
                                        val debtorProfile = runCatching {
                                            db.collection("users").document(suggestion.from.uid).get().await()
                                        }.getOrNull()
                                        val payeeProfile = runCatching {
                                            db.collection("users").document(suggestion.to.uid).get().await()
                                        }.getOrNull()
                                        val phone = debtorProfile?.getString("mobileNumber").orEmpty()
                                            .ifBlank { debtorProfile?.getString("phoneNumber").orEmpty() }
                                        val nudge = PanguThemePacks.byId(panguSettings.packId).formatNudge(
                                            suggestion.from.name,
                                            kotlin.math.round(suggestion.amount * 100.0).toLong() / 100.0,
                                            payeeProfile?.getString("upiId").orEmpty(),
                                            suggestion.to.name
                                        )
                                        if (phone.isBlank()) {
                                            android.widget.Toast.makeText(context, "Choose WhatsApp in the share sheet to send this reminder.", android.widget.Toast.LENGTH_LONG).show()
                                            PanguIntentHelper.shareToWhatsApp(context, nudge)
                                        } else {
                                            PanguIntentHelper.nudgeMemberOnWhatsApp(context, phone, nudge)
                                            android.widget.Toast.makeText(context, "Reminder prepared. Tap Send in WhatsApp.", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    } catch (e: Exception) {
                                        message = "Could not prepare WhatsApp reminder: ${e.localizedMessage ?: "check your connection and try again"}"
                                        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        )
                    }
                    if (groupSection == "Activity" && activitySection == "All activity") {
                        GroupActivitySection(
                            memberEvents = memberEvents,
                            expenseEvents = expenseEvents,
                            customActivityEvents = customActivityEvents,
                            settlements = settlements,
                            members = g.members
                        )
                    }
                    if (groupSection == "Activity" && activitySection == "Reminders") {
                        PaymentReminderSection(
                            groupId = g.id,
                            currentUid = uid,
                            members = g.members,
                            onMessage = { message = it }
                        )
                    }
                    if (groupSection == "Activity" && activitySection == "Settle up") {
                        SettleUpSection(
                            group = g,
                            members = settlementMembers,
                            balances = balances,
                            settlements = settlements,
                            busy = busy,
                            currentMemberName = ::currentMemberName,
                            currentUid = uid,
                            onRecordSettlement = { suggestion ->
                                scope.launch {
                                    busy = true
                                    try {
                                        repository.requestSettlement(g.id, suggestion, uid)
                                        refreshGroupData(g)
                                        message = "Payment request sent. The recipient must confirm receipt."
                                    } catch (e: Exception) {
                                        message = "Payment failed: ${e.localizedMessage}"
                                    }
                                    busy = false
                                }
                            },
                            onConfirmSettlement = { settlement ->
                                scope.launch {
                                    busy = true
                                    try {
                                        repository.confirmSettlement(g.id, settlement, uid)
                                        refreshGroupData(g)
                                        message = "Payment confirmed. Group balances updated."
                                    } catch (e: Exception) {
                                        message = "Confirmation failed: ${e.localizedMessage}"
                                    }
                                    busy = false
                                }
                            },
                            onPayViaUpi = { suggestion ->
                                if (suggestion.from.uid != uid) {
                                    message = "Only the member who owes this amount can initiate its UPI payment."
                                } else scope.launch {
                                    try {
                                        val profile = db.collection("users").document(suggestion.to.uid).get().await()
                                        val savedUpiId = profile.getString("upiId").orEmpty().trim()
                                        if (savedUpiId.isBlank()) {
                                            upiEntrySuggestion = suggestion
                                            upiIdEntry = ""
                                        } else launchUpiPayment(suggestion, savedUpiId)
                                    } catch (e: Exception) {
                                        message = "Could not load the recipient's UPI details: ${e.localizedMessage}"
                                    }
                                }
                            },
                            onWhatsAppNudge = { suggestion, persona ->
                                android.widget.Toast.makeText(context, "Preparing WhatsApp reminder…", android.widget.Toast.LENGTH_SHORT).show()
                                scope.launch {
                                    try {
                                        val debtor = suggestion.from
                                        val payee = suggestion.to
                                        // Profile reads are optional: a privacy rule or legacy profile must not block a reminder.
                                        val debtorProfile = runCatching {
                                            db.collection("users").document(debtor.uid).get().await()
                                        }.getOrNull()
                                        val payeeProfile = runCatching {
                                            db.collection("users").document(payee.uid).get().await()
                                        }.getOrNull()
                                        val phone = debtorProfile?.getString("mobileNumber").orEmpty()
                                            .ifBlank { debtorProfile?.getString("phoneNumber").orEmpty() }
                                        val upiId = payeeProfile?.getString("upiId").orEmpty()
                                        val amountPaise = kotlin.math.round(suggestion.amount * 100.0).toLong()
                                        val nudge = PanguThemePacks.byId(panguSettings.packId).formatNudge(
                                            debtor.name,
                                            amountPaise / 100.0,
                                            upiId,
                                            payee.name
                                        )
                                        if (phone.isBlank()) {
                                            android.widget.Toast.makeText(context, "Choose WhatsApp in the share sheet to send this reminder.", android.widget.Toast.LENGTH_LONG).show()
                                            PanguIntentHelper.shareToWhatsApp(context, nudge)
                                        } else {
                                            PanguIntentHelper.nudgeMemberOnWhatsApp(context, phone, nudge)
                                            android.widget.Toast.makeText(context, "Reminder prepared. Tap Send in WhatsApp.", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    } catch (e: Exception) {
                                        message = "Could not prepare WhatsApp reminder: ${e.localizedMessage ?: "check your connection and try again"}"
                                        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        )
                    }
                    if (groupSection == "Activity" && activitySection == "Expenses") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    showAddExpenseForm = true
                                    addExpenseOperationId = UUID.randomUUID().toString()
                                    if (showAddExpenseForm) {
                                        selectedMemberIds = g.members.map { it.uid }.toSet()
                                        expenseDateMillis = System.currentTimeMillis()
                                        if (payerId !in selectedMemberIds) {
                                            g.members.firstOrNull { it.uid == uid }?.let { payerId = it.uid; payerName = it.name }
                                        }
                                    }
                                },
                                enabled = !busy,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(vertical = 14.dp)
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Add expense", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                        if (showAddExpenseForm) {
                            androidx.compose.runtime.key(g.id) {
                            Dialog(
                                onDismissRequest = { if (!busy) showAddExpenseForm = false },
                                properties = DialogProperties(
                                    usePlatformDefaultWidth = false,
                                )
                            ) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth().fillMaxHeight(0.94f).padding(horizontal = 10.dp, vertical = 8.dp),
                                    shape = RoundedCornerShape(28.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 8.dp
                                ) {
                                    Column(Modifier.fillMaxSize()) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text("Add expense", style = MaterialTheme.typography.titleLarge)
                                                Text(g.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            TextButton(enabled = !busy, onClick = { showAddExpenseForm = false }) { Text("Close") }
                                        }
                                        HorizontalDivider()
                                        Column(
                                            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp)
                                        ) {
                            val total = amountText.toDoubleOrNull() ?: 0.0
                            val selectedMembers = g.members.filter { it.uid in selectedMemberIds }
                            val entered = selectedMembers.sumOf { customShares[it.uid]?.toDoubleOrNull() ?: 0.0 }
                            val expected = if (customMode == "Percentage") 100.0 else total
                            val valid = selectedMembers.isNotEmpty() && payerId in selectedMemberIds && (splitMode != "Custom" || (
                                selectedMembers.all { m -> customShares[m.uid]?.toDoubleOrNull()?.let { it >= 0 && (customMode != "Percentage" || it <= 100) } == true } &&
                                    when (customMode) {
                                        "Percentage" -> abs(entered - 100.0) < .01
                                        "Shares" -> entered > 0.0
                                        else -> abs(entered - total) < .01
                                    }
                            ))
                            AddExpenseSection(
                                group = g,
                                currentUid = uid,
                                categories = categories,
                                title = title,
                                amountText = amountText,
                                category = category,
                                payerId = payerId,
                                payerName = payerName,
                                splitMode = splitMode,
                                customMode = customMode,
                                customShares = customShares,
                                selectedMemberIds = selectedMemberIds,
                                expenseDateMillis = expenseDateMillis,
                                entered = entered,
                                expected = expected,
                                busy = busy,
                                canSubmit = title.isNotBlank() && total > 0 && valid && payerId.isNotBlank(),
                                onTitleChange = { title = it },
                                onAmountChange = { amountText = it },
                                onCategoryChange = { category = it },
                                onPayerSelected = { member -> payerId = member.uid; payerName = member.name },
                                onPayerInitialized = { member -> payerId = member.uid; payerName = member.name },
                                onSplitModeChange = { splitMode = it },
                                onCustomModeChange = { customMode = it },
                                onCustomShareChange = { memberId, value -> customShares = customShares + (memberId to value) },
                                onMemberToggle = { memberId, checked ->
                                    selectedMemberIds = if (checked) selectedMemberIds + memberId else selectedMemberIds - memberId
                                    if (payerId !in selectedMemberIds) {
                                        val nextPayer = g.members.firstOrNull { it.uid in selectedMemberIds }
                                        payerId = nextPayer?.uid.orEmpty(); payerName = nextPayer?.name.orEmpty()
                                    }
                                },
                                onExpenseDateChange = { expenseDateMillis = it },
                                onSubmit = {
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
                                            require(selectedMembers.isNotEmpty()) { "Select at least one member to split this expense." }
                                            require(selectedMemberIds.contains(payerId)) { "The payer must be included in the selected participants." }
                                            val shares = if (splitMode == "Equal") {
                                                val each = total / selectedMembers.size
                                                selectedMembers.mapIndexed { i, m -> m.uid to if (i == selectedMembers.lastIndex) total - each * i else each }.toMap()
                                            } else selectedMembers.map { m ->
                                                val v = customShares[m.uid]?.toDoubleOrNull() ?: error("Enter ${m.name}'s share")
                                                m.uid to when (customMode) {
                                                    "Percentage" -> total * v / 100
                                                    "Shares" -> if (entered > 0) total * v / entered else 0.0
                                                    else -> v
                                                }
                                            }.toMap()
                                            debugShareKeys = shares.keys
                                            require(abs(shares.values.sum() - total) < .02) { "Shares must equal the expense total." }
                                            val actorName = g.members.firstOrNull { it.uid == uid }?.name ?: myName.trim().ifBlank { "Member" }
                                            repository.addExpense(
                                                groupId = g.id,
                                                title = title.trim(),
                                                amount = total,
                                                paidBy = payerId,
                                                paidByName = payerName,
                                                shares = shares,
                                                category = category,
                                                actorUid = uid,
                                                actorName = actorName,
                                                expenseDateMillis = expenseDateMillis,
                                                operationId = addExpenseOperationId
                                            )
                                            title = ""; amountText = ""; customShares = emptyMap(); selectedMemberIds = g.members.map { it.uid }.toSet(); expenseDateMillis = System.currentTimeMillis(); addExpenseOperationId = UUID.randomUUID().toString(); showAddExpenseForm = false; refreshGroupData(g); message = "Expense saved and group activity recorded"
                                        } catch (e: Exception) {
                                            val code = (e as? com.google.firebase.firestore.FirebaseFirestoreException)?.code?.name ?: e.javaClass.simpleName
                                            message = "Save failed [$code]. Group=${g.id}; signed-in UID=${debugAuthUid}; app UID=${uid}; payer=${debugPayerId}; members=${debugMemberIds}; split keys=${debugShareKeys}. ${e.localizedMessage}"
                                        }
                                        busy = false
                                    }
                                }
                            )
                                        }
                                    }
                                }
                            }
                            }
                        }
                    ExpenseHistorySection(
                        group = g,
                        expenses = expenses,
                        busy = busy,
                        currentMemberName = ::currentMemberName,
                        onEditExpense = { expense ->
                            activeDialog = PanguDialogState.EditExpense(expense)
                            editExpenseTitle = expense.title
                            editExpenseAmount = expense.amount.toString()
                            editExpenseCategory = expense.category
                            editExpenseShares = (g?.members.orEmpty().map { it.uid } + expense.shares.keys).distinct().associateWith { expense.shares[it]?.toString() ?: "0.00" }
                            editExpensePayer = expense.paidBy
                            editExpenseDate = expense.createdAt
                        },
                        onDeleteExpense = { expense ->
                            activeDialog = PanguDialogState.DeleteExpense(expense)
                        }
                    )
                    }

                }
            }

            Page.CATEGORIES -> {
                if (g == null) Text("Select a group first.")
                else {
                    SpendingCategoriesSection(
                        expenses = expenses,
                        categories = categories,
                        categoryToAdd = categoryToAdd,
                        busy = busy,
                        onCategoryToAddChange = { categoryToAdd = it },
                        onAddCategory = {
                            scope.launch {
                                busy = true
                                try {
                                    val updated = (categories + categoryToAdd.trim()).distinct()
                                    repository.updateCategories(g.id, updated)
                                    categories = updated
                                    categoryToAdd = ""
                                    message = "Category added"
                                } catch (e: Exception) {
                                    message = "Category save failed: ${e.localizedMessage}"
                                }
                                busy = false
                            }
                        }
                    )
                }
            }

            Page.CHARTS -> {
                if (g == null) Text("Select a group first.")
                else ChartsReportsSection(
                    group = g,
                    expenses = expenses,
                    onExportReports = { page = Page.EXPORT }
                )
            }

            Page.EXPORT -> {
                if (g == null) Text("Select a group first.")
                else ExportReportsSection(
                    group = g,
                    expenseCount = expenses.size,
                    onExportExcel = {
                        xlsxLauncher.launch("Pangu-${g.name.replace(Regex("[^A-Za-z0-9_-]"), "_")}.xlsx")
                    },
                    onExportPdf = {
                        pdfLauncher.launch("Pangu-${g.name.replace(Regex("[^A-Za-z0-9_-]"), "_")}.pdf")
                    },
                    onShareCsv = {
                        share(buildPanguCsv(g.name, expenses, g.members, settlements))
                    },
                    onShareBalanceSummary = {
                        val report = buildString {
                            append("Pangu • ${g.name}\n")
                            val suggestions = DebtSimplifier.suggestions(settlementMembers, balances)
                            if (suggestions.isEmpty()) {
                                append("All balances are settled.\n")
                            } else {
                                suggestions.forEach { suggestion ->
                                    val amount = "₹${"%.2f".format(suggestion.amount)}"
                                    append("${suggestion.to.name}: Get from ${suggestion.from.name} $amount\n")
                                    append("${suggestion.from.name}: owes to ${suggestion.to.name} $amount\n")
                                }
                            }
                        }
                        share(report)
                    }
                )
            }

            Page.ADMIN -> {
                if (adminSession) {
                    AdminCenterSection(
                        adminEmail = auth.currentUser?.email.orEmpty(),
                        onOpenUserView = { adminSession = false; page = Page.HOME }
                    )
                } else {
                    page = Page.HOME
                }
            }

            Page.SETTINGS -> {
                SettingsSection(
                    crashReport = crashReport,
                    onShareCrashReport = { crashReport?.let { share(it) } },
                    onShareApp = {
                        share("Try Pangu — a simple way to split group expenses, track who owes whom, and settle up together.\n\nGet Pangu: https://play.google.com/store/apps/details?id=${context.packageName}")
                    },
                    onClearCrashReport = {
                        CrashDiagnostics.clearReport(context)
                        crashReport = null
                        message = "Crash report cleared from this device."
                    },
                    displayName = myName,
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    busy = busy,
                    isAnonymous = auth.currentUser?.isAnonymous == true,
                    accountLabel = auth.currentUser?.email ?: auth.currentUser?.phoneNumber ?: "Signed in",
                    profilePhotoUri = profilePhotoUri,
                    mobileNumber = profileMobile,
                    dateOfBirth = profileDob,
                    upiId = profileUpiId,
                    onUpiIdChange = { profileUpiId = it.trim() },
                    onMobileNumberChange = { profileMobile = it },
                    onDateOfBirthChange = { profileDob = it },
                    onChoosePhoto = { profilePhotoLauncher.launch(arrayOf("image/*")) },
                    onDisplayNameChange = { myName = it },
                    onSaveSettings = {
                        val updatedName = myName.trim()
                        scope.launch {
                            busy = true
                            try {
                                repository.updateMemberDisplayName(uid, updatedName)
                                val profileRef = db.collection("users").document(uid)
                                val existingProfile = profileRef.get().await()
                                val profileNow = System.currentTimeMillis()
                                profileRef.set(
                                    mapOf(
                                        "uid" to uid,
                                        "displayName" to updatedName,
                                        "email" to auth.currentUser?.email.orEmpty(),
                                        "mobileNumber" to profileMobile.trim(),
                                        "mobileVerified" to (profileMobile.isNotBlank() && auth.currentUser?.phoneNumber == profileMobile.trim()),
                                        "dateOfBirth" to profileDob.trim(),
                                        "upiId" to profileUpiId.trim(),
                                        "emailVerified" to (auth.currentUser?.isEmailVerified == true),
                                        "createdAt" to (existingProfile.getLong("createdAt") ?: profileNow),
                                        "updatedAt" to profileNow
                                    ),
                                    SetOptions.merge()
                                ).await()
                                prefs.edit()
                                    .putString("profile_mobile_$uid", profileMobile.trim())
                                    .putString("profile_dob_$uid", profileDob.trim())
                                    .apply()
                                auth.currentUser?.updateProfile(
                                    UserProfileChangeRequest.Builder().setDisplayName(updatedName).build()
                                )?.await()
                                prefs.edit().putString("display_name_$uid", updatedName).apply()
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
                    onOpenLearning = { showLearningCenter = true },
                    onSecureAccount = { showAccountAuth = true },
                    initialSection = settingsSection,
                    onSignOut = {
                        auth.signOut()
                        adminSession = false
                        profileMobile = ""
                        profileDob = ""
                        profileUpiId = ""
                        profilePhotoUri = ""
                        myName = ""
                        setupName = ""
                        showNameSetup = false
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
                    onDeleteAccount = {
                        scope.launch {
                            busy = true
                            try {
                                val activeGroups = repository.getGroupsForMember(uid)
                                require(activeGroups.isEmpty()) {
                                    "Leave all groups first. Settle every balance and transfer group ownership before deleting your account."
                                }
                                val user = auth.currentUser ?: error("You are already signed out.")
                                db.collection("users").document(uid).delete().await()
                                prefs.edit().remove("profile_photo_uri_$uid").remove("profile_mobile_$uid").remove("profile_dob_$uid").apply()
                                user.delete().await()
                                adminSession = false
                                prefs.edit().remove("display_name_$uid").remove("profile_photo_uri_$uid").remove("profile_mobile_$uid").remove("profile_dob_$uid").apply()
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
                                message = "Your Pangu sign-in account was permanently deleted. Shared group history remains for other members."
                            } catch (e: Exception) {
                                message = e.localizedMessage ?: "Account deletion failed. Sign in again if Firebase requests recent authentication, then retry."
                            } finally {
                                busy = false
                            }
                        }
                    },
                    onContactSupport = {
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
                    installedVersion = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "Unknown" }.getOrDefault("Unknown"),
                    updateChecking = updateChecking,
                    updateDownloading = updateDownloading,
                    updateStatus = updateStatus,
                    latestVersion = latestVersion,
                    updateAvailable = updateDownloadUrl.isNotBlank(),
                    onCheckUpdates = {
                        if (!updateChecking) scope.launch {
                            updateChecking = true
                            updateStatus = "Checking for updates…"
                            try {
                                val release = withContext(Dispatchers.IO) {
                                    val connection = (URL("https://api.github.com/repos/vasantharaidu/SplitMate-Android/releases/latest").openConnection() as HttpURLConnection).apply {
                                        connectTimeout = 15000
                                        readTimeout = 15000
                                        setRequestProperty("Accept", "application/vnd.github+json")
                                        setRequestProperty("User-Agent", "Pangu-Android")
                                    }
                                    try {
                                        if (connection.responseCode != 200) error("Update check unavailable (HTTP ${connection.responseCode}).")
                                        JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                                    } finally { connection.disconnect() }
                                }
                                val tag = release.optString("tag_name")
                                val assets = release.optJSONArray("assets")
                                var apkUrl = ""
                                if (assets != null) for (i in 0 until assets.length()) {
                                    val item = assets.getJSONObject(i)
                                    if (item.optString("name") == "Pangu.apk") { apkUrl = item.optString("browser_download_url"); break }
                                }
                                require(tag.isNotBlank() && apkUrl.startsWith("https://")) { "No published Pangu APK was found. Please try again later." }
                                val installed = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
                                latestVersion = tag.removePrefix("v")
                                updateDownloadUrl = if (isVersionNewer(latestVersion, installed)) apkUrl else ""
                                updateStatus = if (updateDownloadUrl.isNotBlank()) "Update available: $latestVersion" else "You already have the latest version ($installed)."
                            } catch (e: Exception) {
                                updateStatus = e.localizedMessage ?: "Could not check for updates. Please try again."
                                updateDownloadUrl = ""
                            } finally { updateChecking = false }
                        }
                    },
                    onDownloadUpdate = {
                        if (!updateDownloading && updateDownloadUrl.isNotBlank()) scope.launch {
                            try {
                                if (!context.packageManager.canRequestPackageInstalls()) {
                                    updateStatus = "Allow Pangu to install updates, then tap Download and install again."
                                    context.startActivity(
                                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                                    )
                                } else {
                                    updateDownloading = true
                                    updateStatus = "Downloading update $latestVersion…"
                                    val downloadManager = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as DownloadManager
                                    val request = DownloadManager.Request(Uri.parse(updateDownloadUrl))
                                        .setTitle("Pangu update $latestVersion")
                                        .setDescription("Downloading Pangu update")
                                        .setMimeType("application/vnd.android.package-archive")
                                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                        .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "Pangu-update.apk")
                                    val downloadId = downloadManager.enqueue(request)
                                    val apkUri = withContext(Dispatchers.IO) {
                                        while (true) {
                                            val cursor = downloadManager.query(DownloadManager.Query().setFilterById(downloadId))
                                            val result = cursor.use {
                                                if (!it.moveToFirst()) error("Update download could not be found.")
                                                when (it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                                                    DownloadManager.STATUS_SUCCESSFUL -> downloadManager.getUriForDownloadedFile(downloadId)
                                                        ?: error("Downloaded update could not be opened.")
                                                    DownloadManager.STATUS_FAILED -> error("Update download failed. Please try again.")
                                                    else -> null
                                                }
                                            }
                                            if (result != null) return@withContext result
                                            delay(500)
                                        }
                                        @Suppress("UNREACHABLE_CODE")
                                        error("Update download stopped.")
                                    }
                                    updateStatus = "Download complete. Opening Android installer…"
                                    val installIntent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(apkUri, "application/vnd.android.package-archive")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(installIntent)
                                }
                            } catch (e: Exception) {
                                updateStatus = e.localizedMessage ?: "Could not download or open the update."
                            } finally {
                                updateDownloading = false
                            }
                        }
                    }
                )
            }
        }
        }
        }
            PullRefreshIndicator(
                refreshing = syncing,
                state = pullRefreshState,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }

        if (page != Page.ADMIN) PanguBottomNavigation(
            currentPage = page,
            hasSelectedGroup = g != null,
            onNavigate = { page = it },
            onActivityWithoutGroup = {
                page = Page.GROUPS
                message = "Open a group to view its activity."
            },
            darkTheme = MaterialTheme.colorScheme.background.red < 0.2f
        )
    }
    }
    }

    if (showCrashNotice && !crashReport.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = { showCrashNotice = false },
            title = { Text("Pangu recovered from a crash") },
            text = {
                Text("Pangu saved a crash report on this device. Open Profile → Crash diagnostics to copy or share it so we can investigate the problem.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showCrashNotice = false
                    page = Page.SETTINGS
                }) { Text("View diagnostics") }
            },
            dismissButton = {
                TextButton(onClick = { showCrashNotice = false }) { Text("Later") }
            }
        )
    }

    if (upiEntrySuggestion != null) {
        AlertDialog(
            onDismissRequest = { upiEntrySuggestion = null; upiEntryChatRequest = null },
            title = { Text("Enter recipient UPI ID") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (upiIdEntry.isBlank()) "No UPI ID is saved for this receiver. Scan their UPI QR or enter their VPA." else "Receiver UPI ID loaded. Verify it, or scan their QR to use the VPA printed on it.")
                    OutlinedButton(onClick = { scanReceiverUpiQr() }, modifier = Modifier.fillMaxWidth()) { Text("Scan receiver UPI QR") }
                    OutlinedTextField(
                        value = upiIdEntry,
                        onValueChange = { upiIdEntry = it.trim() },
                        label = { Text("UPI ID (example@bank)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = PanguIntentHelper.isValidUpiId(upiIdEntry), onClick = {
                    val chatRequest = upiEntryChatRequest
                    if (chatRequest != null) {
                        val chatViewModel = pendingChatUpiViewModel
                        if (chatViewModel != null) launchChatUpiPayment(chatRequest, chatViewModel, upiIdEntry)
                        else {
                            message = "Reopen the group chat and try the UPI payment again."
                        }
                    } else {
                        val suggestion = upiEntrySuggestion
                        if (suggestion != null) launchUpiPayment(suggestion, upiIdEntry)
                    }
                    upiEntrySuggestion = null
                    upiEntryChatRequest = null
                }) { Text("Continue to UPI") }
            },
            dismissButton = { TextButton(onClick = { upiEntrySuggestion = null; upiEntryChatRequest = null }) { Text("Cancel") } }
        )
    }

    if (showLearningCenter && signedIn && uid.isNotBlank() && !showNameSetup) {
        PanguLearningCenter(
            userId = uid,
            onOpenFeature = { feature ->
                showLearningCenter = false
                when (feature) {
                    "Home" -> page = Page.HOME
                    "Groups" -> page = Page.GROUPS
                    "Charts" -> {
                        val group = selected
                        if (group != null) { openGroup(group); groupSection = "Chart" } else page = Page.GROUPS
                    }
                    "Settings" -> page = Page.SETTINGS
                    else -> {
                        val group = selected
                        if (group == null) page = Page.GROUPS
                        else {
                            openGroup(group)
                            groupSection = if (feature == "Chat") "Chat" else "Activity"
                            activitySection = if (feature == "Settle up") "Settle up" else if (feature == "Reminders") "Reminders" else "Expenses"
                        }
                    }
                }
            },
            onFinish = {
                prefs.edit().putBoolean("pangu_learning_completed_$uid", true).apply()
                showLearningCenter = false
            }
        )
    }

    if (showNameSetup) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Set up your Pangu name") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Choose the name people will see in groups, expenses and reports. You can change it later in Settings.")
                    OutlinedTextField(
                        value = setupName,
                        onValueChange = { setupName = it },
                        label = { Text("Username / display name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = setupName.isNotBlank() && !busy,
                    onClick = {
                        val name = setupName.trim()
                        scope.launch {
                            busy = true
                            try {
                                repository.updateMemberDisplayName(uid, name)
                                auth.currentUser?.updateProfile(
                                    UserProfileChangeRequest.Builder().setDisplayName(name).build()
                                )?.await()
                                prefs.edit().putString("display_name_$uid", name).apply()
                                myName = name
                                showNameSetup = false
                                if (!prefs.getBoolean("pangu_learning_completed_$uid", false)) showLearningCenter = true
                                message = "Pangu profile set up."
                            } catch (e: Exception) {
                                message = "Could not save your name: ${e.localizedMessage}"
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text(if (busy) "Saving…" else "Continue") }
            }
        )
    }

    if (activeDialog == PanguDialogState.CreateGroup) {
        CreateGroupDialog(
            groupName = groupName,
            isSubmitting = isSubmitting,
            loading = loading,
            onGroupNameChange = { groupName = it },
            onCreate = {
                if (!isSubmitting) {
                    isSubmitting = true
                    scope.launch {
                        try {
                            val name = groupName.trim()
                            val memberName = creatorDisplayName
                            val code = newInviteToken()
                            val created = repository.createGroup(name, code, uid, memberName, baseCategories)
                            groups = groups + created
                            groupName = ""
                            activeDialog = PanguDialogState.None
                            openGroup(created)
                            message = "Group created"
                        } catch (e: Exception) {
                            message = "Create failed: ${e.localizedMessage}"
                        } finally {
                            isSubmitting = false
                        }
                    }
                }
            },
            onDismiss = { activeDialog = PanguDialogState.None }
        )
    }

    if (showAddActivityDialog && g != null) {
        AlertDialog(
            onDismissRequest = { if (!busy) showAddActivityDialog = false },
            title = { Text("Add group activity") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Share an update with everyone in this group.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(value = customActivityNote, onValueChange = { customActivityNote = it.take(240) }, label = { Text("Activity note") }, placeholder = { Text("e.g. Hotel booked for Friday") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                }
            },
            confirmButton = {
                Button(enabled = !busy && customActivityNote.isNotBlank(), onClick = {
                    scope.launch {
                        busy = true
                        try {
                            repository.addCustomActivity(g.id, uid, g.members.firstOrNull { it.uid == uid }?.name ?: myName.ifBlank { "Member" }, customActivityNote)
                            refreshGroupData(g)
                            activitySection = "All activity"
                            showAddActivityDialog = false
                            customActivityNote = ""
                            message = "Activity added to the group"
                        } catch (e: Exception) { message = "Could not add activity: ${e.localizedMessage}" }
                        busy = false
                    }
                }) { Text("Post activity") }
            },
            dismissButton = { TextButton(onClick = { showAddActivityDialog = false }) { Text("Cancel") } }
        )
    }

    (activeDialog as? PanguDialogState.DeleteExpense)?.let { dialog ->
        val expense = dialog.expense
        DeleteExpenseDialog(
            expense = expense,
            busy = busy,
            onDelete = { deletionReason ->
                scope.launch {
                    busy = true
                    try {
                        val group = g ?: error("Select a group first.")
                        val actorName = group.members.firstOrNull { it.uid == uid }?.name ?: myName.trim().ifBlank { "Member" }
                        repository.deleteExpense(
                            groupId = group.id,
                            expenseId = expense.id,
                            title = expense.title,
                            amount = expense.amount,
                            category = expense.category,
                            actorUid = uid,
                            actorName = actorName,
                            reason = deletionReason
                        )
                        activeDialog = PanguDialogState.None
                        refreshGroupData(group)
                        message = "Expense deleted and activity logged for all group members"
                    } catch (e: Exception) {
                        message = "Delete failed: ${e.localizedMessage}"
                    } finally {
                        busy = false
                    }
                }
            },
            onDismiss = { activeDialog = PanguDialogState.None }
        )
    }
    if (activeDialog == PanguDialogState.Exit) ExitPanguDialog(
        onExit = { activeDialog = PanguDialogState.None; (context as? Activity)?.finishAffinity() },
        onDismiss = { activeDialog = PanguDialogState.None }
    )
    if (activeDialog == PanguDialogState.LeaveGroup) {
        LeaveGroupDialog(
            group = g,
            currentUid = uid,
            successorUid = leaveSuccessorUid,
            busy = busy,
            onSuccessorChange = { leaveSuccessorUid = it },
            onConfirm = { reason ->
                scope.launch {
                    busy = true
                    try {
                        val group = g ?: error("No group selected")
                        repository.leaveGroup(
                            groupId = group.id,
                            uid = uid,
                            fallbackMemberName = myName,
                            successorUid = leaveSuccessorUid,
                            reason = reason
                        )
                        activeDialog = PanguDialogState.None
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
            },
            onDismiss = { activeDialog = PanguDialogState.None }
        )
    }

    (activeDialog as? PanguDialogState.RemoveMember)?.let { dialog ->
        val target = dialog.member
        RemoveMemberDialog(
            member = target,
            busy = busy,
            onConfirm = { reason ->
                activeDialog = PanguDialogState.None
                scope.launch {
                    busy = true
                    try {
                        val group = g ?: error("Select a group before removing a member")
                        repository.removeMember(
                            group.id, uid,
                            group.members.firstOrNull { it.uid == uid }?.name ?: myName,
                            target,
                            reason
                        )
                        val updated = refreshGroups().firstOrNull { it.id == group.id } ?: error("Group refresh failed")
                        selected = updated
                        refreshGroupData(updated)
                        message = "${target.name} removed. Historical expenses and balances are retained."
                    } catch (e: Exception) { message = "Remove failed: ${e.localizedMessage}" }
                    busy = false
                }
            },
            onDismiss = { activeDialog = PanguDialogState.None }
        )
    }

    (activeDialog as? PanguDialogState.EditExpense)?.let { dialog ->
        val expense = dialog.expense
        EditExpenseDialog(
            expense = expense,
            categories = categories.ifEmpty { baseCategories },
            members = (g?.members.orEmpty() + listOfNotNull(
                if (g?.members?.none { it.uid == expense.paidBy } == true) Friend(expense.paidBy, expense.paidByName.ifBlank { "Former member" }) else null
            )).distinctBy { it.uid },
            title = editExpenseTitle,
            amount = editExpenseAmount,
            category = editExpenseCategory,
            shares = editExpenseShares,
            paidByUid = editExpensePayer,
            expenseDateMillis = editExpenseDate,
            busy = busy,
            canSave = editExpenseTitle.isNotBlank() &&
                (editExpenseAmount.toDoubleOrNull() ?: 0.0) > 0.0 &&
                editExpenseCategory.isNotBlank() &&
                editExpensePayer.isNotBlank() &&
                editExpenseShares.values.all { it.toDoubleOrNull()?.let { value -> value >= 0.0 } == true } &&
                abs(editExpenseShares.values.sumOf { it.toDoubleOrNull() ?: 0.0 } - (editExpenseAmount.toDoubleOrNull() ?: 0.0)) < 0.01,
            memberDisplayName = { memberUid ->
                g?.members?.firstOrNull { it.uid == memberUid }?.name ?: if (memberUid == expense.paidBy) expense.paidByName.ifBlank { "Former member" } else "Former member"
            },
            onTitleChange = { editExpenseTitle = it },
            onAmountChange = { editExpenseAmount = it.filter { ch -> ch.isDigit() || ch == '.' } },
            onCategoryChange = { editExpenseCategory = it },
            onShareChange = { memberUid, value ->
                editExpenseShares = editExpenseShares + (memberUid to value.filter { ch -> ch.isDigit() || ch == '.' })
            },
            onPayerChange = { editExpensePayer = it },
            onDateChange = { editExpenseDate = it },
            onSave = {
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
                        require(editExpensePayer.isNotBlank()) { "Choose who paid this expense." }
                        val payerName = group.members.firstOrNull { it.uid == editExpensePayer }?.name
                            ?: if (editExpensePayer == expense.paidBy) expense.paidByName else error("Choose an active group member as payer.")
                        repository.updateExpense(
                            groupId = group.id,
                            expense = expense,
                            title = editExpenseTitle.trim(),
                            amount = newAmount,
                            paidBy = editExpensePayer,
                            paidByName = payerName,
                            category = editExpenseCategory.trim(),
                            shares = newShares,
                            expenseDateMillis = editExpenseDate,
                            actorUid = uid,
                            actorName = group.members.firstOrNull { it.uid == uid }?.name ?: myName
                        )
                        activeDialog = PanguDialogState.None
                        refreshGroupData(group)
                        message = "Expense updated"
                    } catch (e: Exception) {
                        message = "Expense update failed: ${e.localizedMessage}"
                    }
                    busy = false
                }
            },
            onDismiss = { activeDialog = PanguDialogState.None }
        )
    }
}
