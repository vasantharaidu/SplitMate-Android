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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

@Composable
fun PanguEntry(inviteFlow: kotlinx.coroutines.flow.MutableStateFlow<String?>, themeMode: String, onThemeModeChange: (String) -> Unit) {
    val auth = remember { FirebaseAuth.getInstance() }
    var signedIn by remember { mutableStateOf(auth.currentUser != null) }
    if (signedIn) PanguApp(inviteFlow, themeMode, onThemeModeChange) else PanguAuthScreen(onAuthenticated = { signedIn = true })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PanguAuthScreen(onAuthenticated: () -> Unit) {
    val auth = remember { FirebaseAuth.getInstance() }
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf("Phone") }
    var registering by remember { mutableStateOf(false) }
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var info by remember { mutableStateOf("") }

    fun completePhone(credential: PhoneAuthCredential) {
        scope.launch {
            busy = true
            error = ""
            try {
                if (registering) {
                    require(displayName.isNotBlank()) { "Enter your name." }
                    require(email.contains("@")) { "Enter a valid email address." }
                    require(password.length >= 6) { "Password must be at least 6 characters." }
                    val result = auth.signInWithCredential(credential).await()
                    val user = result.user ?: throw IllegalStateException("Could not verify your mobile account.")
                    val emailCredential = com.google.firebase.auth.EmailAuthProvider.getCredential(email.trim(), password)
                    user.linkWithCredential(emailCredential).await()
                    user.updateProfile(com.google.firebase.auth.UserProfileChangeRequest.Builder().setDisplayName(displayName.trim()).build()).await()
                } else {
                    auth.signInWithCredential(credential).await()
                }
                onAuthenticated()
            } catch (e: Exception) {
                if (registering) auth.signOut()
                error = e.localizedMessage ?: "Account verification failed."
            }
            busy = false
        }
    }

    fun sendPhoneCode() {
        val normalized = phone.trim()
        if (!normalized.startsWith("+") || normalized.length !in 9..16) {
            error = "Enter your phone number with country code, e.g. +919876543210."
            return
        }
        val host = activity
        if (host == null) { error = "Phone verification needs an Android activity. Please reopen Pangu."; return }
        busy = true
        error = ""
        info = "Sending verification code…"
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) { completePhone(credential) }
            override fun onVerificationFailed(exception: FirebaseException) {
                busy = false
                error = exception.localizedMessage ?: "Could not send SMS. Check the phone number and Firebase phone sign-in settings."
                info = ""
            }
            override fun onCodeSent(id: String, token: PhoneAuthProvider.ForceResendingToken) {
                verificationId = id
                busy = false
                info = "Verification code sent. Enter the SMS code below."
            }
        }
        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(normalized).setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(host).setCallbacks(callbacks).build()
        PhoneAuthProvider.verifyPhoneNumber(options)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Spacer(Modifier.height(24.dp))
        Text("PANGU", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
        Text("Shared expenses, settled simply", style = MaterialTheme.typography.titleMedium)
        Text("Sign in or create an account to access your groups and expenses.")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf("Phone", "Email").forEachIndexed { index, value ->
                SegmentedButton(selected = mode == value, onClick = {
                    mode = value; registering = false; error = ""; info = ""; verificationId = null; otp = ""
                }, shape = SegmentedButtonDefaults.itemShape(index, 2)) { Text(value) }
            }
        }
        if (mode == "Phone") {
            Text(if (registering) "Create a phone account" else "Phone number sign-in", style = MaterialTheme.typography.titleLarge)
            if (registering) {
                OutlinedTextField(displayName, { displayName = it }, label = { Text("Username / display name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(email, { email = it }, label = { Text("Email address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(password, { password = it }, label = { Text("Password (minimum 6 characters)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
            OutlinedTextField(phone, { phone = it }, label = { Text("Phone number with country code") }, placeholder = { Text("+919876543210") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            if (verificationId == null) {
                Button(onClick = { sendPhoneCode() }, enabled = !busy && phone.isNotBlank() && (!registering || (displayName.isNotBlank() && email.contains("@") && password.length >= 6)), modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Please wait…" else if (registering) "Verify mobile number to create account" else "Send SMS verification code") }
            } else {
                OutlinedTextField(otp, { otp = it.filter(Char::isDigit).take(6) }, label = { Text("6-digit SMS code") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Button(onClick = {
                    val id = verificationId
                    if (id.isNullOrBlank() || otp.length < 6) error = "Enter the 6-digit code."
                    else completePhone(PhoneAuthProvider.getCredential(id, otp))
                }, enabled = !busy && otp.length == 6, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Verifying…" else if (registering) "Verify and create account" else "Verify and sign in") }
                TextButton(onClick = { verificationId = null; otp = ""; info = ""; sendPhoneCode() }) { Text("Resend code") }
            }
            TextButton(onClick = { registering = !registering; verificationId = null; otp = ""; error = ""; info = "" }) {
                Text(if (registering) "Already have an account? Sign in" else "New to Pangu? Create account")
            }
            Text("Use the same verified number whenever you sign in on a new device.", style = MaterialTheme.typography.bodySmall)
        } else {
            Text(if (registering) "Create an email account" else "Email sign-in", style = MaterialTheme.typography.titleLarge)
            if (registering) {
                OutlinedTextField(displayName, { displayName = it }, label = { Text("Username / display name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(phone, { phone = it }, label = { Text("Mobile number with country code") }, placeholder = { Text("+919876543210") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(email, { email = it }, label = { Text("Email address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(password, { password = it }, label = { Text("Password (minimum 6 characters)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                if (verificationId == null) {
                    Button(onClick = { sendPhoneCode() }, enabled = !busy && displayName.isNotBlank() && phone.startsWith("+") && email.contains("@") && password.length >= 6, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Please wait…" else "Verify mobile number by SMS") }
                } else {
                    OutlinedTextField(otp, { otp = it.filter(Char::isDigit).take(6) }, label = { Text("SMS verification code") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(onClick = {
                        val id = verificationId
                        if (id.isNullOrBlank() || otp.length != 6) error = "Enter the 6-digit SMS code."
                        else completePhone(PhoneAuthProvider.getCredential(id, otp))
                    }, enabled = !busy && otp.length == 6, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Creating account…" else "Verify and create account") }
                    TextButton(onClick = { verificationId = null; otp = ""; sendPhoneCode() }) { Text("Resend code") }
                }
                Text("Your mobile number is verified and linked to the same account as your email.", style = MaterialTheme.typography.bodySmall)
            } else {
                OutlinedTextField(email, { email = it }, label = { Text("Email address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(password, { password = it }, label = { Text("Password") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Button(onClick = {
                    scope.launch {
                        busy = true; error = ""
                        try { auth.signInWithEmailAndPassword(email.trim(), password).await(); onAuthenticated() }
                        catch (e: Exception) { error = e.localizedMessage ?: "Email sign-in failed." }
                        busy = false
                    }
                }, enabled = !busy && email.contains("@") && password.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Signing in…" else "Sign in with email") }
                TextButton(enabled = !busy && email.contains("@"), onClick = {
                    scope.launch {
                        busy = true
                        try { auth.sendPasswordResetEmail(email.trim()).await(); info = "Password reset email sent." }
                        catch (e: Exception) { error = e.localizedMessage ?: "Could not send reset email." }
                        busy = false
                    }
                }) { Text("Forgot password?") }
            }
            TextButton(onClick = { registering = !registering; verificationId = null; otp = ""; error = ""; info = "" }) {
                Text(if (registering) "Already have an account? Sign in" else "New to Pangu? Create account")
            }
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        if (info.isNotBlank()) Text(info, color = MaterialTheme.colorScheme.secondary)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Spacer(Modifier.height(20.dp))
    }
}
