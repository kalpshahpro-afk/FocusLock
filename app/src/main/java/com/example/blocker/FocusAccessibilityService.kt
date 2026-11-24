package com.example.blocker

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import com.example.FocusLockApplication
import com.example.data.local.AppBlockRuleEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

enum class BlockReason(val key: String) {
    FOCUS_SESSION("FOCUS_SESSION"),
    STRICT_MODE("STRICT_MODE"),
    DAILY_LIMIT("DAILY_LIMIT");

    companion object {
        fun fromKey(key: String?): BlockReason =
            entries.firstOrNull { it.key == key } ?: FOCUS_SESSION
    }
}

class FocusAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val rulesCache = ConcurrentHashMap<String, AppBlockRuleEntity>()
    private var homePackages: Set<String> = emptySet()

    @Volatile
    private var lastBlockedPackage: String? = null

    @Volatile
    private var lastBlockedTimestampMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        homePackages = UsageStatsHelper.getHomeLauncherPackages(this)
        val app = applicationContext as? FocusLockApplication ?: return

        serviceScope.launch {
            app.repository.appBlockRules.collect { rules ->
                rulesCache.clear()
                rules.forEach { rule ->
                    rulesCache[rule.packageName] = rule
                }
            }
        }
        serviceScope.launch {
            app.repository.userSettings.collect { settings ->
                ActiveFocusSessionStore.updateStrictModeFlag(settings.strictModeEnabled)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return
        }
        val packageName = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return

        // Never block FocusLock itself, SystemUI, or home launchers
        if (packageName == this.packageName ||
            packageName == "com.android.systemui" ||
            packageName == "android" ||
            packageName in homePackages
        ) {
            return
        }

        val runtime = ActiveFocusSessionStore.current

        // 1. Strict Mode: block Settings and Package Installer while a focus session is active
        if (runtime.isFocusSessionRunning &&
            runtime.strictModeEnabled &&
            packageName in STRICT_MODE_PROTECTED_PACKAGES
        ) {
            val label = when (packageName) {
                "com.android.settings" -> "Settings"
                else -> "Package Installer"
            }
            enforceBlock(
                packageName = packageName,
                appName = label,
                reason = BlockReason.STRICT_MODE,
                dailyLimitMinutes = 0
            )
            return
        }

        val rule = rulesCache[packageName] ?: return

        // 2. Active Focus Session blocklist
        if (runtime.isFocusSessionRunning && rule.blockDuringFocus) {
            enforceBlock(
                packageName = packageName,
                appName = rule.appName.ifBlank { UsageStatsHelper.loadAppLabel(this, packageName) },
                reason = BlockReason.FOCUS_SESSION,
                dailyLimitMinutes = rule.dailyLimitMinutes
            )
            return
        }

        // 3. Daily Usage Limit check
        if (rule.dailyLimitMinutes > 0) {
            val usedTodayMinutes = UsageStatsHelper.getTodayUsageMinutesForPackage(this, packageName)
            if (usedTodayMinutes >= rule.dailyLimitMinutes) {
                enforceBlock(
                    packageName = packageName,
                    appName = rule.appName.ifBlank { UsageStatsHelper.loadAppLabel(this, packageName) },
                    reason = BlockReason.DAILY_LIMIT,
                    dailyLimitMinutes = rule.dailyLimitMinutes
                )
            }
        }
    }

    private fun enforceBlock(
        packageName: String,
        appName: String,
        reason: BlockReason,
        dailyLimitMinutes: Int
    ) {
        val now = SystemClock.elapsedRealtime()
        if (packageName == lastBlockedPackage && (now - lastBlockedTimestampMs) < DEBOUNCE_WINDOW_MS) {
            return
        }
        lastBlockedPackage = packageName
        lastBlockedTimestampMs = now

        // Immediately send user back to Home so the blocked app cannot stay in foreground
        performGlobalAction(GLOBAL_ACTION_HOME)

        val overlayIntent = Intent(this, BlockingOverlayActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            putExtra(BlockingOverlayActivity.EXTRA_BLOCKED_PACKAGE, packageName)
            putExtra(BlockingOverlayActivity.EXTRA_BLOCKED_APP_NAME, appName)
            putExtra(BlockingOverlayActivity.EXTRA_BLOCK_REASON, reason.key)
            putExtra(BlockingOverlayActivity.EXTRA_DAILY_LIMIT_MINUTES, dailyLimitMinutes)
        }
        try {
            startActivity(overlayIntent)
        } catch (_: Throwable) {
            // Best-effort overlay launch
        }
    }

    override fun onInterrupt() {
        // No ongoing speech/feedback to interrupt
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        private const val DEBOUNCE_WINDOW_MS = 900L

        val STRICT_MODE_PROTECTED_PACKAGES = setOf(
            "com.android.settings",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller"
        )
    }
}
