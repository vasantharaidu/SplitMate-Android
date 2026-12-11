package com.splitmate.app

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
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
    var awaitingEmailVerification by remember { mutableStateOf(false) }
    var verificationEmail by remember { mutableStateOf("") }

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

    fun refreshEmailVerification() {
        scope.launch {
            busy = true
            error = ""
            try {
                auth.currentUser?.reload()?.await()
                val user = auth.currentUser
                if (user?.isEmailVerified == true) {
                    onAuthenticated(user.uid)
                } else {
                    info = "Email is not verified yet. Open the link in your inbox, then try again."
                }
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Could not check email verification."
            } finally {
                busy = false
            }
        }
    }

    fun resendEmailVerification() {
        scope.launch {
            busy = true
            error = ""
            try {
                val user = auth.currentUser ?: throw IllegalStateException("Your sign-in session expired.")
                user.sendEmailVerification().await()
                verificationEmail = user.email.orEmpty()
                info = "A new verification link was sent to $verificationEmail."
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Could not resend verification email."
            } finally {
                busy = false
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Surface(color = Color(0xFF087F5B), shape = RoundedCornerShape(16.dp)) {
                        Text("P", Modifier.padding(horizontal = 16.dp, vertical = 9.dp), color = Color.White, style = MaterialTheme.typography.headlineMedium)
                    }
                    Text(if (linkExisting) "Secure your Pangu account" else "Welcome to Pangu", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        if (linkExisting) "Link a permanent sign-in method to this device account. Your current group access will be preserved."
                        else "Sign in or create an account to keep your groups available when you change or reinstall your phone.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (awaitingEmailVerification) {
                        Text("Verify your email", style = MaterialTheme.typography.titleLarge)
                        Text("We sent a verification link to $verificationEmail. Open that link, return to Pangu, and confirm below.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = { refreshEmailVerification() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                            Text(if (busy) "Checking…" else "I've verified my email")
                        }
                        TextButton(onClick = { resendEmailVerification() }, enabled = !busy) { Text("Resend verification email") }
                        if (linkExisting) {
                            TextButton(onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        auth.currentUser?.unlink("password")?.await()
                                        awaitingEmailVerification = false
                                        info = "Email link removed. Your guest account and group access are unchanged."
                                        onCancelLink()
                                    } catch (e: Exception) {
                                        error = e.localizedMessage ?: "Could not return to guest access."
                                    } finally { busy = false }
                                }
                            }, enabled = !busy) { Text("Continue as guest instead") }
                        } else {
                            TextButton(onClick = {
                                auth.signOut()
                                awaitingEmailVerification = false
                                verificationEmail = ""
                                password = ""
                                info = "Signed out. You can sign in with another account."
                            }, enabled = !busy) { Text("Use another account") }
                        }
                    } else {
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
                                        busy = true; error = ""; info = ""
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
                                            val user = result.user ?: throw IllegalStateException("Authentication returned no user.")
                                            user.reload().await()
                                            if (auth.currentUser?.isEmailVerified == true) {
                                                onAuthenticated(user.uid)
                                            } else {
                                                user.sendEmailVerification().await()
                                                verificationEmail = user.email.orEmpty()
                                                awaitingEmailVerification = true
                                                info = "Verification link sent to $verificationEmail."
                                            }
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
                    }
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (info.isNotBlank()) Text(info, color = MaterialTheme.colorScheme.primary)
                    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                    if (linkExisting && !awaitingEmailVerification) TextButton(onClick = onCancelLink) { Text("Back to Pangu") }
                }
            }
        }
    }
}
