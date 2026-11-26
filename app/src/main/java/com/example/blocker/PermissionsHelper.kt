package com.example.blocker

import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.text.TextUtils

data class SystemPermissionsStatus(
    val usageAccessGranted: Boolean = false,
    val overlayGranted: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false
) {
    val grantedCount: Int
        get() = listOf(
            usageAccessGranted,
            overlayGranted,
            accessibilityEnabled,
            batteryOptimizationIgnored
        ).count { it }

    val allGranted: Boolean
        get() = grantedCount == 4
}

object PermissionsHelper {

    fun checkStatus(context: Context): SystemPermissionsStatus {
        return SystemPermissionsStatus(
            usageAccessGranted = isUsageAccessGranted(context),
            overlayGranted = isOverlayPermissionGranted(context),
            accessibilityEnabled = isAccessibilityServiceEnabled(context),
            batteryOptimizationIgnored = isIgnoringBatteryOptimizations(context)
        )
    }

    fun isUsageAccessGranted(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Throwable) {
            false
        }
    }

    fun isOverlayPermissionGranted(context: Context): Boolean {
        return try {
            Settings.canDrawOverlays(context)
        } catch (_: Throwable) {
            false
        }
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        return try {
            val enabledValue = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false

            val expectedComponent = ComponentName(context, FocusAccessibilityService::class.java)
            val expectedFlat = expectedComponent.flattenToString()
            val expectedShort = expectedComponent.flattenToShortString()

            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledValue)
            while (splitter.hasNext()) {
                val componentName = splitter.next()
                if (componentName.equals(expectedFlat, ignoreCase = true) ||
                    componentName.equals(expectedShort, ignoreCase = true)
                ) {
                    return true
                }
            }
            false
        } catch (_: Throwable) {
            false
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        return try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                ?: return false
            pm.isIgnoringBatteryOptimizations(context.packageName)
        } catch (_: Throwable) {
            false
        }
    }

    fun openUsageAccessSettings(context: Context) {
        val primary = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallback = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchWithFallback(context, primary, fallback)
    }

    fun openOverlaySettings(context: Context) {
        val primary = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallback = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchWithFallback(context, primary, fallback)
    }

    fun openAccessibilitySettings(context: Context) {
        val primary = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchWithFallback(context, primary, appDetailsIntent(context))
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val primary = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchWithFallback(context, primary, fallback)
    }

    /**
     * Opens this app's system "App info" page. On Android 13+ sideloaded builds, the
     * overflow menu (⋮) there offers "Allow restricted settings", which unlocks
     * Accessibility / Usage Access toggles that are otherwise greyed out.
     */
    fun openAppDetailsSettings(context: Context) {
        try {
            context.startActivity(appDetailsIntent(context))
        } catch (_: Throwable) {
            // Best-effort deep link
        }
    }

    private fun appDetailsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun launchWithFallback(context: Context, primary: Intent, fallback: Intent) {
        try {
            context.startActivity(primary)
        } catch (_: Throwable) {
            try {
                context.startActivity(fallback)
            } catch (_: Throwable) {
                try {
                    context.startActivity(appDetailsIntent(context))
                } catch (_: Throwable) {
                    // Best-effort deep link
                }
            }
        }
    }
}
