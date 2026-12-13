package com.splitmate.app

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ChevronRight

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splitmate.app.ui.components.GlassCard

@Composable
fun SettingsSection(
    crashReport: String?,
    onShareCrashReport: () -> Unit,
    onShareApp: () -> Unit,
    onClearCrashReport: () -> Unit,
    displayName: String,
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    busy: Boolean,
    isAnonymous: Boolean,
    accountLabel: String,
    profilePhotoUri: String?,
    mobileNumber: String,
    dateOfBirth: String,
    upiId: String,
    onUpiIdChange: (String) -> Unit,
    onMobileNumberChange: (String) -> Unit,
    onDateOfBirthChange: (String) -> Unit,
    onChoosePhoto: () -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onSaveSettings: () -> Unit,
    onSecureAccount: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onContactSupport: () -> Unit,
    onOpenLearning: () -> Unit,
    installedVersion: String,
    updateChecking: Boolean,
    updateDownloading: Boolean,
    updateStatus: String,
    latestVersion: String,
    updateAvailable: Boolean,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    initialSection: String = "Profile"
) {
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf(false) }
    var selectedSettingsSection by remember(initialSection) { mutableStateOf(initialSection) }
    val darkTheme = MaterialTheme.colorScheme.background.red < 0.2f
    val sectionDescription = when (selectedSettingsSection) {
        "Profile" -> "Your identity, contact details and account security."
        "Themes" -> "Choose a look and interaction style for Pangu."
        "App update" -> "Keep Pangu current with the latest improvements."
        "Crash diagnosis" -> "Review and share a report only when you choose."
        "FAQ" -> "Find clear answers about groups, expenses and settlements."
        "Help" -> "Learn the app or contact the Pangu support team."
        "Share app" -> "Invite friends to make group expenses easier."
        else -> "Your account, app experience and support."
    }
    val name = displayName.trim().ifBlank { "Pangu Member" }
    val initials = name.split(" ").filter { it.isNotBlank() }.take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("").ifBlank { "P" }
    val context = LocalContext.current
    val profileBitmap by produceState<android.graphics.Bitmap?>(initialValue = null, key1 = profilePhotoUri) {
        value = if (profilePhotoUri.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(profilePhotoUri))?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply { inSampleSize = 4 })
                }
            }.getOrNull()
        }
    }

    CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
                darkTheme = darkTheme,
                tintColor = MaterialTheme.colorScheme.primary
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("PANGU  /  SETTINGS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text(selectedSettingsSection, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(sectionDescription, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsDestinationButton("Profile", "Account details", Icons.Outlined.Person, selectedSettingsSection == "Profile", { selectedSettingsSection = "Profile" }, Modifier.weight(1f))
                    SettingsDestinationButton("App update", "Version & updates", Icons.Outlined.SystemUpdateAlt, selectedSettingsSection == "App update", { selectedSettingsSection = "App update" }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsDestinationButton("Crash diagnosis", "Local error report", Icons.Outlined.HelpOutline, selectedSettingsSection == "Crash diagnosis", { selectedSettingsSection = "Crash diagnosis" }, Modifier.weight(1f))
                    SettingsDestinationButton("Help", "Contact & support", Icons.Outlined.HelpOutline, selectedSettingsSection == "Help", { selectedSettingsSection = "Help" }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsDestinationButton("Themes", "Appearance & layouts", Icons.Outlined.Palette, selectedSettingsSection == "Themes", { selectedSettingsSection = "Themes" }, Modifier.weight(1f))
                    SettingsDestinationButton("FAQ", "Search answers", Icons.Outlined.HelpOutline, selectedSettingsSection == "FAQ", { selectedSettingsSection = "FAQ" }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsDestinationButton("Share app", "Invite friends to Pangu", Icons.Outlined.Share, selectedSettingsSection == "Share app", { selectedSettingsSection = "Share app" }, Modifier.weight(1f))
                    Spacer(Modifier.weight(1f))
                }
            }
            if (selectedSettingsSection == "Profile") {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Your profile", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Manage your Pangu account and preferences", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
                darkTheme = darkTheme,
                tintColor = Color(0xFF6588E8)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(15.dp)) {
                        Box(
                            modifier = Modifier.size(68.dp).clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Color(0xFF668BEE), Color(0xFF8C62D8))))
                                .border(2.dp, Color.White.copy(alpha = .75f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (profileBitmap != null) {
                                Image(
                                    bitmap = profileBitmap!!.asImageBitmap(),
                                    contentDescription = "Profile photo",
                                    modifier = Modifier.size(68.dp),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(initials, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2)
                            Text(accountLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                            Text(if (isAnonymous) "Guest account" else "Pangu account", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    TextButton(onClick = onChoosePhoto, enabled = !busy) {
                        Text(if (profilePhotoUri.isNullOrBlank()) "Add profile photo" else "Change profile photo")
                    }
                    Text("Profile photo is saved on this device. Cloud photo sync can be enabled later if you choose Firebase Storage billing.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (editingProfile) {
                        OutlinedTextField(
                            value = mobileNumber,
                            onValueChange = onMobileNumberChange,
                            label = { Text("Mobile number") },
                            supportingText = { Text("This number is not SMS-verified yet.") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = dateOfBirth,
                            onValueChange = onDateOfBirthChange,
                            label = { Text("Date of birth (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = upiId,
                            onValueChange = onUpiIdChange,
                            label = { Text("Personal UPI ID") },
                            supportingText = { Text(if (upiId.isBlank() || Regex("^[A-Za-z0-9._-]{2,256}@[A-Za-z0-9.-]{2,64}$").matches(upiId.trim())) "Example: name@bank. Pangu does not verify bank transfers." else "Enter a valid UPI ID such as name@bank.") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = onDisplayNameChange,
                            label = { Text("Display name") },
                            supportingText = { Text("This name is shown to other members in your groups.") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                onClick = { onSaveSettings(); editingProfile = false },
                                enabled = displayName.isNotBlank() && !busy &&
                                    (upiId.isBlank() || Regex("^[A-Za-z0-9._-]{2,256}@[A-Za-z0-9.-]{2,64}$").matches(upiId.trim())),
                                modifier = Modifier.weight(1f)
                            ) { Text(if (busy) "Saving…" else "Save changes") }
                            TextButton(onClick = { editingProfile = false }, enabled = !busy) { Text("Cancel") }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { editingProfile = true },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !busy
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Edit profile")
                        }
                    }
                }
            }

            ProfileSectionHeading("Account")
            GlassCard(modifier = Modifier.fillMaxWidth(), darkTheme = darkTheme) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ProfileInfoRow(Icons.Outlined.Person, "Display name", name)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .65f))
                    ProfileInfoRow(Icons.Outlined.Phone, "Mobile number", if (mobileNumber.isBlank()) "Not added" else "$mobileNumber · Not SMS-verified")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .65f))
                    ProfileInfoRow(Icons.Outlined.CalendarToday, "Date of birth", dateOfBirth.ifBlank { "Not added" })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .65f))
                    ProfileInfoRow(Icons.Outlined.Payments, "Personal UPI ID", upiId.ifBlank { "Not added" })
                    if (upiId.trim().matches(Regex("^[A-Za-z0-9._-]{2,256}@[A-Za-z0-9.-]{2,64}$"))) {
                        PersonalUpiQr(upiId = upiId.trim(), payeeName = name)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .65f))
                    ProfileInfoRow(Icons.Outlined.Security, "Sign-in method", if (isAnonymous) "Guest account — not yet secured" else accountLabel)
                    if (isAnonymous) {
                        OutlinedButton(onClick = onSecureAccount, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
                            Text("Secure account with email or mobile")
                        }
                        Text("Linking an email or mobile keeps your existing account and group access.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            }
            if (selectedSettingsSection == "Themes") {
            ProfileSectionHeading("Pangu experience")
            Text(
                "Personalise appearance, screen layouts, interactions, writing style and smart suggestions. Preview first and apply your choices when ready.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ThemeStudioScreen(modifier = Modifier.fillMaxWidth())
            GlassCard(modifier = Modifier.fillMaxWidth(), darkTheme = darkTheme) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ProfileInfoRow(Icons.Outlined.CloudSync, "Cloud data", "Your group data is stored securely in Firebase")
                    Text("Currency: Indian Rupee (₹)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Font size and display scaling follow your phone's accessibility settings.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            }
            if (selectedSettingsSection == "App update") {
            ProfileSectionHeading("App updates")
            GlassCard(modifier = Modifier.fillMaxWidth(), darkTheme = darkTheme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProfileInfoRow(Icons.Outlined.SystemUpdateAlt, "Pangu", "Installed version $installedVersion")
                    Text(updateStatus, style = MaterialTheme.typography.bodySmall, color = if (updateAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = onCheckUpdates, enabled = !updateChecking, modifier = Modifier.fillMaxWidth()) {
                        if (updateChecking) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (updateChecking) "Checking…" else "Check for updates")
                    }
                    if (updateAvailable) {
                        Button(onClick = onDownloadUpdate, enabled = !updateDownloading, modifier = Modifier.fillMaxWidth()) {
                            if (updateDownloading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(if (updateDownloading) "Downloading update…" else "Download update · $latestVersion")
                        }
                    }
                }
            }

            }
            if (selectedSettingsSection == "Crash diagnosis") {
            ProfileSectionHeading("Crash diagnostics")
            GlassCard(modifier = Modifier.fillMaxWidth(), darkTheme = darkTheme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProfileInfoRow(
                        Icons.Outlined.HelpOutline,
                        "On-device crash report",
                        if (crashReport.isNullOrBlank()) "No crash report saved" else "A recent crash report is ready to share"
                    )
                    Text(
                        "Pangu records fatal app errors locally, including the last screen and action. Reports are not uploaded automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!crashReport.isNullOrBlank()) {
                        Text(
                            crashReport.take(1400),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 9,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        val clipboard = LocalClipboardManager.current
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(crashReport)) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Copy report") }
                            Button(
                                onClick = onShareCrashReport,
                                modifier = Modifier.weight(1f)
                            ) { Text("Share report") }
                        }
                        TextButton(onClick = onClearCrashReport) { Text("Clear report") }
                    }
                }
            }

            }
            if (selectedSettingsSection == "FAQ") {
                ProfileSectionHeading("Frequently asked questions")
                PanguFaqSection(onOpenLearning = onOpenLearning, onContactSupport = onContactSupport)
            }

            if (selectedSettingsSection == "Share app") {
                ProfileSectionHeading("Share Pangu")
                GlassCard(modifier = Modifier.fillMaxWidth(), darkTheme = darkTheme) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ProfileInfoRow(Icons.Outlined.Share, "Bring your group together", "Invite friends to split shared expenses and keep balances clear.")
                        Text(
                            "Share Pangu using your phone's apps. Your friends can choose how to open the invitation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onShareApp, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Share Pangu")
                        }
                    }
                }
            }

            if (selectedSettingsSection == "Help") {
            ProfileSectionHeading("Help")
            GlassCard(modifier = Modifier.fillMaxWidth(), darkTheme = darkTheme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ProfileInfoRow(Icons.Outlined.HelpOutline, "Help & support", "Learn how each part of Pangu works and when to use it.")
                    Button(onClick = onOpenLearning, modifier = Modifier.fillMaxWidth()) { Text("Learn Pangu again") }
                    Text("Need more help? Contact the Pangu team.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("vasantharaidu@gmail.com", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    OutlinedButton(onClick = onContactSupport, modifier = Modifier.fillMaxWidth()) { Text("Contact support") }
                }
            }

            }
            if (selectedSettingsSection == "Profile") {
            ProfileSectionHeading("Account actions")
            GlassCard(modifier = Modifier.fillMaxWidth(), darkTheme = darkTheme) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
                        Icon(Icons.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign out")
                    }
                    OutlinedButton(
                        onClick = { showDeleteConfirmation = true },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Delete account permanently", color = MaterialTheme.colorScheme.error)
                    }
                    Text(
                        "Account deletion is permanent. You must leave all groups and settle outstanding balances first. Shared expense and settlement history remains available to other members.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text("Signing out does not delete your groups, expenses or settlements.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            }
        }
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { if (!busy) showDeleteConfirmation = false },
            title = { Text("Permanently delete account?") },
            text = { Text("This deletes your Pangu sign-in account and local profile settings. You must first leave every group and settle outstanding balances. Shared expenses, settlements and historical group activity remain available to other members. This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = { showDeleteConfirmation = false; onDeleteAccount() }
                ) { Text("Delete permanently", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }, enabled = !busy) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsDestinationButton(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
    if (selected) {
        Button(onClick = onClick, modifier = modifier.heightIn(min = 64.dp)) { content() }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = 64.dp)) { content() }
    }
}

@Composable
private fun ProfileSectionHeading(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun ProfileInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = .12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
