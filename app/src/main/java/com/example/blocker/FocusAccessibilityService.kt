package com.example.blocker

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.example.FocusLockApplication
import com.example.R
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

/**
 * A view-id fragment to look for in the accessibility tree. [requireSelected] is for tab-bar
 * buttons that are always present and only mean "the user is on this tab" when selected.
 */
private class ViewIdMatcher(val fragment: String, val requireSelected: Boolean = false)

class FocusAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val rulesCache = ConcurrentHashMap<String, AppBlockRuleEntity>()
    private var homePackages: Set<String> = emptySet()

    @Volatile
    private var lastBlockedPackage: String? = null

    @Volatile
    private var lastBlockedTimestampMs: Long = 0L

    // Short-form video detection state (touched only on the main thread)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastShortFormScanMs: Long = 0L
    private var lastShortFormBlockMs: Long = 0L
    private var trailingScanPackage: String? = null
    private val trailingScanRunnable = Runnable {
        val pkg = trailingScanPackage
        trailingScanPackage = null
        if (pkg != null) {
            lastShortFormScanMs = SystemClock.elapsedRealtime()
            scanAndBlockShortForm(pkg)
        }
    }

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
                ActiveFocusSessionStore.setShortFormSettings(
                    ShortFormBlockSettings(
                        blockInstagramReels = settings.blockInstagramReels,
                        instagramReelsAlwaysActive = settings.instagramReelsAlwaysActive,
                        blockYoutubeShorts = settings.blockYoutubeShorts,
                        youtubeShortsAlwaysActive = settings.youtubeShortsAlwaysActive
                    )
                )
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val eventType = event.eventType
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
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

        // Content changes only matter for in-app short-form video detection
        if (eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            maybeBlockShortFormVideo(packageName)
            return
        }

        // Whole-app rules win; only look for Reels/Shorts if no app-level block was applied
        val appBlocked = enforceAppBlockRules(packageName)
        if (!appBlocked) {
            maybeBlockShortFormVideo(packageName)
        }
    }

    /** Returns true if an app-level block (strict mode, focus session or daily limit) was applied. */
    private fun enforceAppBlockRules(packageName: String): Boolean {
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
            return true
        }

        val rule = rulesCache[packageName] ?: return false

        // 2. Active Focus Session blocklist
        if (runtime.isFocusSessionRunning && rule.blockDuringFocus) {
            enforceBlock(
                packageName = packageName,
                appName = rule.appName.ifBlank { UsageStatsHelper.loadAppLabel(this, packageName) },
                reason = BlockReason.FOCUS_SESSION,
                dailyLimitMinutes = rule.dailyLimitMinutes
            )
            return true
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
                return true
            }
        }
        return false
    }

    // ---------------------------------------------------------------------------------------
    // Short-form video blocking (Instagram Reels / YouTube Shorts)
    // ---------------------------------------------------------------------------------------

    private fun isShortFormBlockingApplicable(packageName: String): Boolean {
        val settings = ActiveFocusSessionStore.shortFormSettings.value
        val focusRunning = ActiveFocusSessionStore.current.isFocusSessionRunning
        return when (packageName) {
            INSTAGRAM_PACKAGE -> settings.reelsBlockingApplies(focusRunning)
            YOUTUBE_PACKAGE -> settings.shortsBlockingApplies(focusRunning)
            else -> false
        }
    }

    /**
     * Throttled entry point: scans at most once every [SHORT_FORM_SCAN_INTERVAL_MS]. If an event
     * arrives inside the window, a single trailing scan is scheduled so the last change is not lost.
     */
    private fun maybeBlockShortFormVideo(packageName: String) {
        if (packageName != INSTAGRAM_PACKAGE && packageName != YOUTUBE_PACKAGE) return
        if (!isShortFormBlockingApplicable(packageName)) return

        val now = SystemClock.elapsedRealtime()
        val elapsed = now - lastShortFormScanMs
        if (elapsed >= SHORT_FORM_SCAN_INTERVAL_MS) {
            lastShortFormScanMs = now
            scanAndBlockShortForm(packageName)
        } else {
            val alreadyPending = trailingScanPackage != null
            trailingScanPackage = packageName
            if (!alreadyPending) {
                mainHandler.postDelayed(trailingScanRunnable, SHORT_FORM_SCAN_INTERVAL_MS - elapsed)
            }
        }
    }

    private fun scanAndBlockShortForm(packageName: String) {
        if (!isShortFormBlockingApplicable(packageName)) return
        val matchers = when (packageName) {
            INSTAGRAM_PACKAGE -> INSTAGRAM_REELS_MATCHERS
            YOUTUBE_PACKAGE -> YOUTUBE_SHORTS_MATCHERS
            else -> return
        }
        val root = rootInActiveWindow ?: return
        try {
            // Only act when the app we care about is actually the one on screen
            if (root.packageName?.toString() != packageName) return
            if (containsShortFormView(root, matchers, 0)) {
                blockShortFormVideo(packageName)
            }
        } catch (_: RuntimeException) {
            // Stale or recycled nodes during rapid UI changes: skip this scan
        } finally {
            safeRecycle(root)
        }
    }

    /** Depth-capped DFS over the accessibility tree; every child node obtained is recycled. */
    private fun containsShortFormView(
        node: AccessibilityNodeInfo,
        matchers: List<ViewIdMatcher>,
        depth: Int
    ): Boolean {
        val viewId = node.viewIdResourceName
        if (viewId != null) {
            for (matcher in matchers) {
                if (viewId.contains(matcher.fragment) && (!matcher.requireSelected || node.isSelected)) {
                    return true
                }
            }
        }
        if (depth >= SHORT_FORM_MAX_DEPTH) return false

        val childCount = node.childCount
        for (i in 0 until childCount) {
            val child = node.getChild(i) ?: continue
            try {
                if (containsShortFormView(child, matchers, depth + 1)) return true
            } finally {
                safeRecycle(child)
            }
        }
        return false
    }

    private fun blockShortFormVideo(packageName: String) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastShortFormBlockMs < SHORT_FORM_BLOCK_COOLDOWN_MS) return
        lastShortFormBlockMs = now

        performGlobalAction(GLOBAL_ACTION_BACK)

        val messageRes = if (packageName == INSTAGRAM_PACKAGE) {
            R.string.shortform_toast_reels_blocked
        } else {
            R.string.shortform_toast_shorts_blocked
        }
        Toast.makeText(applicationContext, getString(messageRes), Toast.LENGTH_SHORT).show()
    }

    @Suppress("DEPRECATION")
    private fun safeRecycle(node: AccessibilityNodeInfo) {
        try {
            node.recycle()
        } catch (_: Throwable) {
            // Already recycled / no-op on API 33+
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
        mainHandler.removeCallbacksAndMessages(null)
        serviceScope.cancel()
    }

    companion object {
        private const val DEBOUNCE_WINDOW_MS = 900L

        private const val INSTAGRAM_PACKAGE = "com.instagram.android"
        private const val YOUTUBE_PACKAGE = "com.google.android.youtube"
        private const val SHORT_FORM_SCAN_INTERVAL_MS = 400L
        private const val SHORT_FORM_BLOCK_COOLDOWN_MS = 1200L
        private const val SHORT_FORM_MAX_DEPTH = 12

        // clips_tab is the always-present Reels button in Instagram's bottom bar, so it only
        // counts when selected; the viewer pager is only in the tree while Reels is open.
        private val INSTAGRAM_REELS_MATCHERS = listOf(
            ViewIdMatcher("clips_viewer_view_pager"),
            ViewIdMatcher("clips_tab", requireSelected = true)
        )
        private val YOUTUBE_SHORTS_MATCHERS = listOf(
            ViewIdMatcher("reel_recycler"),
            ViewIdMatcher("reel_player_page_container"),
            ViewIdMatcher("shorts_player")
        )

        val STRICT_MODE_PROTECTED_PACKAGES = setOf(
            "com.android.settings",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller"
        )
    }
}
