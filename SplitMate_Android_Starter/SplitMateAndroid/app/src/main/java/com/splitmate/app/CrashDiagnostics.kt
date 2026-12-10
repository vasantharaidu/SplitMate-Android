package com.splitmate.app

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Keeps a small, local-only crash report so users can share diagnostics without a computer.
 * Reports are never uploaded automatically and intentionally exclude account/group data.
 */
object CrashDiagnostics {
    private const val PREFS_NAME = "pangu_crash_diagnostics"
    private const val REPORT_FILE = "pangu_last_crash.txt"
    @Volatile private var installed = false

    fun install(context: Context) {
        synchronized(this) {
            if (installed) return
            installed = true
        }
        val appContext = context.applicationContext
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val version = runCatching {
                    appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName ?: "Unknown"
                }.getOrDefault("Unknown")
                val stackTrace = StringWriter().also { writer ->
                    throwable.printStackTrace(PrintWriter(writer))
                }.toString().takeLast(60000)
                val report = buildString {
                    appendLine("Pangu crash report")
                    appendLine("Captured: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.getDefault()).format(Date())}")
                    appendLine("App version: $version")
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
                    appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                    appendLine("Last screen: ${prefs.getString("last_screen", "Unknown")}")
                    appendLine("Last action: ${prefs.getString("last_action", "Unknown")}")
                    appendLine("Crash thread: ${thread.name}")
                    appendLine()
                    appendLine(stackTrace)
                    appendLine()
                    appendLine("This report is stored on this device. Pangu does not upload it automatically.")
                }
                File(appContext.filesDir, REPORT_FILE).writeText(report)
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    /** Commit synchronously so the last action survives an immediate UI crash. */
    fun recordContext(context: Context, screen: String, action: String) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("last_screen", screen)
            .putString("last_action", action)
            .putLong("last_action_at", System.currentTimeMillis())
            .commit()
    }

    fun readReport(context: Context): String? = runCatching {
        File(context.applicationContext.filesDir, REPORT_FILE)
            .takeIf { it.exists() && it.isFile }
            ?.readText()
            ?.takeIf { it.isNotBlank() }
    }.getOrNull()

    fun clearReport(context: Context) {
        runCatching { File(context.applicationContext.filesDir, REPORT_FILE).delete() }
    }
}
