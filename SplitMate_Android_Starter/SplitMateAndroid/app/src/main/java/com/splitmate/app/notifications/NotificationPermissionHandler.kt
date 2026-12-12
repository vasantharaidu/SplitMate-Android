package com.splitmate.app.notifications

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Requests Android 13+ notification permission once on first entry and returns a
 * callback that Settings can invoke again. On Android 12 and below it is a no-op.
 */
@Composable
fun NotificationPermissionHandler(
    onPermissionResult: (Boolean) -> Unit = {}
): () -> Unit {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("pangu_notification_permission", Context.MODE_PRIVATE)
    }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = onPermissionResult
    )
    val request: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onPermissionResult(true)
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            onPermissionResult(true)
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                onPermissionResult(true)
            } else if (!prefs.getBoolean("requested_once", false)) {
                prefs.edit().putBoolean("requested_once", true).apply()
                request()
            }
        }
    }
    return request
}
