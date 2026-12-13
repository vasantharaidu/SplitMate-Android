package com.splitmate.app

import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

private fun canOpenPangu(user: com.google.firebase.auth.FirebaseUser?): Boolean {
    if (user == null) return false
    if (user.isAnonymous) return true
    val hasEmailPassword = user.providerData.any { it.providerId == "password" }
    return !hasEmailPassword || user.isEmailVerified
}

@Composable
fun PanguEntry(inviteFlow: kotlinx.coroutines.flow.MutableStateFlow<String?>, notificationGroupFlow: kotlinx.coroutines.flow.MutableStateFlow<String?>, themeMode: String, onThemeModeChange: (String) -> Unit) {
    val auth = remember { FirebaseAuth.getInstance() }
    var signedIn by remember { mutableStateOf(canOpenPangu(auth.currentUser)) }
    if (signedIn) {
        PanguApp(inviteFlow, notificationGroupFlow, themeMode, onThemeModeChange)
    } else {
        PanguAuthScreen(onAuthenticated = { signedIn = true })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PanguAuthScreen(onAuthenticated: () -> Unit) {
    val auth = remember { FirebaseAuth.getInstance() }
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf("Email") }
    var registering by remember { mutableStateOf(false) }
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(auth.currentUser?.email.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var dateOfBirth by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("000000") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var awaitingEmailVerification by remember {
        mutableStateOf(auth.currentUser?.let { !it.isAnonymous && it.providerData.any { p -> p.providerId == "password" } && !it.isEmailVerified } == true)
    }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var info by remember { mutableStateOf(if (awaitingEmailVerification) "Verify your email to continue. Open the link sent to your inbox, then return here." else "") }

    fun refreshEmailVerification() {
        scope.launch {
            busy = true
            error = ""
            try {
                auth.currentUser?.reload()?.await()
                val refreshed = auth.currentUser
                if (refreshed?.isEmailVerified == true) {
                    awaitingEmailVerification = false
                    onAuthenticated()
                } else {
                    info = "Email is not verified yet. Open the verification link in your inbox, then try again."
                }
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Could not check email verification."
            } finally {
                busy = false
            }
        }
    }

    fun sendVerificationEmail() {
        scope.launch {
            busy = true
            error = ""
            try {
                val user = auth.currentUser ?: throw IllegalStateException("Your signup session expired. Please sign up again.")
                user.sendEmailVerification().await()
                awaitingEmailVerification = true
                info = "Verification email sent to ${user.email}. Open the link, return to Pangu, and tap I've verified."
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Could not send verification email. Check your connection and try again."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        val user = auth.currentUser
        if (user != null && !user.isAnonymous && user.providerData.any { it.providerId == "password" } && !user.isEmailVerified) {
            awaitingEmailVerification = true
            info = "Your email is not verified yet. Open the verification link sent to ${user.email}."
        }
    }

    fun createTemporaryAccount() {
        val normalizedEmail = email.trim()
        if (displayName.isBlank()) { error = "Enter your name."; return }
        if (!phone.trim().startsWith("+") || phone.trim().length !in 9..16) {
            error = "Enter your mobile number with country code, e.g. +919876543210."
            return
        }
        if (!normalizedEmail.contains("@")) { error = "Enter a valid email address."; return }
        if (!dateOfBirth.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { error = "Enter your date of birth in YYYY-MM-DD format."; return }
        if (password.length < 6) { error = "Password must contain at least 6 characters."; return }

        scope.launch {
            busy = true
            error = ""
            info = ""
            try {
                val current = auth.currentUser
                val guest = when {
                    current == null -> auth.signInAnonymously().await().user
                    current.isAnonymous -> current
                    else -> throw IllegalStateException("An account is already signed in. Sign out before creating another account.")
                } ?: throw IllegalStateException("Could not start a temporary signup session.")
                val credential = EmailAuthProvider.getCredential(normalizedEmail, password)
                val linked = guest.linkWithCredential(credential).await().user
                    ?: throw IllegalStateException("Could not create your Pangu account.")
                linked.updateProfile(
                    UserProfileChangeRequest.Builder().setDisplayName(displayName.trim()).build()
                ).await()
                FirebaseFirestore.getInstance().collection("users").document(linked.uid).set(
                    mapOf(
                        "uid" to linked.uid,
                        "displayName" to displayName.trim(),
                        "email" to normalizedEmail,
                        "mobileNumber" to phone.trim(),
                        "mobileVerified" to false,
                        "dateOfBirth" to dateOfBirth.trim(),
                        "emailVerified" to false,
                        "createdAt" to System.currentTimeMillis(),
                        "updatedAt" to System.currentTimeMillis()
                    )
                ).await()
                linked.sendEmailVerification().await()
                email = normalizedEmail
                awaitingEmailVerification = true
                info = "Verification email sent to $normalizedEmail. Your mobile number is saved as unverified. Open the email link, return here, and tap I've verified."
            } catch (e: Exception) {
                error = when {
                    e.message?.contains("already in use", ignoreCase = true) == true ->
                        "This email already has a Pangu account. Sign in with that email and password instead."
                    else -> e.localizedMessage ?: "Could not create your account. Please try again."
                }
            } finally {
                busy = false
            }
        }
    }

    fun signInWithEmail() {
        scope.launch {
            busy = true
            error = ""
            info = ""
            try {
                val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
                val user = result.user ?: throw IllegalStateException("Email sign-in did not return an account.")
                user.reload().await()
                if (auth.currentUser?.isEmailVerified == true) {
                    onAuthenticated()
                } else {
                    auth.currentUser?.sendEmailVerification()?.await()
                    awaitingEmailVerification = true
                    info = "Your email is not verified. We've sent another verification link to ${user.email}."
                }
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Email sign-in failed."
            } finally {
                busy = false
            }
        }
    }

    fun sendPhoneCode() {
        val normalized = phone.trim()
        if (!normalized.startsWith("+") || normalized.length !in 9..16) {
            error = "Enter your phone number with country code, e.g. +919876543210."
            return
        }
        val host = activity
        if (host == null) { error = "Phone sign-in needs an Android activity. Please reopen Pangu."; return }
        otp = ""
        busy = true
        error = ""
        info = "Sending SMS verification code…"
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                scope.launch {
                    try {
                        auth.signInWithCredential(credential).await()
                        onAuthenticated()
                    } catch (e: Exception) {
                        error = e.localizedMessage ?: "Phone sign-in failed."
                    } finally { busy = false }
                }
            }
            override fun onVerificationFailed(exception: FirebaseException) {
                busy = false
                error = exception.localizedMessage ?: "Could not send SMS. Check Firebase phone sign-in settings."
                info = ""
            }
            override fun onCodeSent(id: String, token: PhoneAuthProvider.ForceResendingToken) {
                verificationId = id
                busy = false
                info = "SMS code sent. Enter the code to sign in to an existing phone account."
            }
        }
        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(normalized).setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(host).setCallbacks(callbacks).build()
        PhoneAuthProvider.verifyPhoneNumber(options)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(24.dp))
        Text("PANGU", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
        Text("Shared expenses, settled simply", style = MaterialTheme.typography.titleMedium)
        Text("One shared place for group costs, clear balances and confident settlements.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Get to know Pangu", style = MaterialTheme.typography.titleMedium)
                Text("See how the app works before you create an account.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf(
                    "Groups" to "Create a shared space or join with an invite code.",
                    "Expenses" to "Record who paid, who took part and how to split the cost.",
                    "Settle up" to "Track who owes whom. The receiver confirms a reported payment before balances change.",
                    "Reminders & reports" to "Nudge members, review activity and understand spending."
                ).forEach { (heading, detail) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(heading, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Text("Sign in or create an account to keep your groups safely available across devices.")

        if (awaitingEmailVerification) {
            Text("Verify your email", style = MaterialTheme.typography.headlineSmall)
            Text("Verify that you own your email address using the link we sent. Your mobile number is saved without OTP verification.")
            OutlinedTextField(email, { email = it }, label = { Text("Email address") }, modifier = Modifier.fillMaxWidth(), singleLine = true, readOnly = true)
            Button(onClick = { refreshEmailVerification() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(if (busy) "Checking…" else "I've verified my email")
            }
            TextButton(onClick = { sendVerificationEmail() }, enabled = !busy) { Text("Resend verification email") }
            TextButton(onClick = {
                auth.signOut()
                awaitingEmailVerification = false
                registering = false
                password = ""
                error = ""
                info = "Signed out. Sign in again after verifying your email."
            }, enabled = !busy) { Text("Use another account") }
        } else {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("Email", "Phone").forEachIndexed { index, value ->
                    SegmentedButton(
                        selected = mode == value,
                        onClick = { mode = value; registering = false; error = ""; info = ""; verificationId = null },
                        shape = SegmentedButtonDefaults.itemShape(index, 2)
                    ) { Text(value) }
                }
            }

            if (registering) {
                Text("Create your Pangu account", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(displayName, { displayName = it }, label = { Text("Full name / display name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(phone, { phone = it }, label = { Text("Mobile number (with country code)") }, placeholder = { Text("+919876543210") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(dateOfBirth, { dateOfBirth = it }, label = { Text("Date of birth (YYYY-MM-DD)") }, placeholder = { Text("1995-08-21") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(email, { email = it }, label = { Text("Email address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(password, { password = it }, label = { Text("Password (minimum 6 characters)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Text("Your mobile number is saved without SMS verification. Email verification is required before accessing groups and expenses.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(
                    onClick = { createTemporaryAccount() },
                    enabled = !busy && displayName.isNotBlank() && phone.startsWith("+") && dateOfBirth.length == 10 && email.contains("@") && password.length >= 6,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (busy) "Creating account…" else "Create account and verify email") }
            } else if (mode == "Email") {
                Text("Welcome back", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(email, { email = it }, label = { Text("Email address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(password, { password = it }, label = { Text("Password") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Button(onClick = { signInWithEmail() }, enabled = !busy && email.contains("@") && password.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                    Text(if (busy) "Signing in…" else "Sign in")
                }
                TextButton(enabled = !busy && email.contains("@"), onClick = {
                    scope.launch {
                        busy = true
                        try { auth.sendPasswordResetEmail(email.trim()).await(); info = "Password reset email sent." }
                        catch (e: Exception) { error = e.localizedMessage ?: "Could not send reset email." }
                        finally { busy = false }
                    }
                }) { Text("Forgot password?") }
            } else {
                Text("Existing phone account", style = MaterialTheme.typography.headlineSmall)
                Text("SMS sign-in remains available for existing phone-only accounts. New accounts use the free email-verification flow.")
                OutlinedTextField(phone, { phone = it }, label = { Text("Phone number with country code") }, placeholder = { Text("+919876543210") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                if (verificationId == null) {
                    Button(onClick = { sendPhoneCode() }, enabled = !busy && phone.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                        Text(if (busy) "Please wait…" else "Send SMS sign-in code")
                    }
                } else {
                    OutlinedTextField(otp, { otp = it.filter(Char::isDigit).take(6) }, label = { Text("6-digit SMS code") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(onClick = {
                        val id = verificationId
                        if (id.isNullOrBlank() || otp.length != 6) error = "Enter the 6-digit SMS code."
                        else {
                            val credential = PhoneAuthProvider.getCredential(id, otp)
                            scope.launch {
                                busy = true
                                try { auth.signInWithCredential(credential).await(); onAuthenticated() }
                                catch (e: Exception) { error = e.localizedMessage ?: "Phone sign-in failed." }
                                finally { busy = false }
                            }
                        }
                    }, enabled = !busy && otp.length == 6, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Verifying…" else "Verify and sign in") }
                    TextButton(onClick = { verificationId = null; otp = ""; info = ""; sendPhoneCode() }) { Text("Resend SMS code") }
                }
            }

            TextButton(onClick = {
                registering = !registering
                verificationId = null
                otp = ""
                error = ""
                info = ""
            }) { Text(if (registering) "Already have an account? Sign in" else "New to Pangu? Create account") }
        }

        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        if (info.isNotBlank()) Text(info, color = MaterialTheme.colorScheme.secondary)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Spacer(Modifier.height(20.dp))
    }
}
