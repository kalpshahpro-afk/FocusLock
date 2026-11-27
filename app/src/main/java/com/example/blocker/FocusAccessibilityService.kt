package com.example.blocker

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import com.example.FocusLockApplication
import com.example.R
import com.example.data.local.AppBlockRuleEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

enum class BlockReason(val key: String) {
    FOCUS_SESSION("FOCUS_SESSION"),
    STRICT_MODE("STRICT_MODE"),
    DAILY_LIMIT("DAILY_LIMIT"),
    WEBSITE("WEBSITE"),
    MINDFUL_PAUSE("MINDFUL_PAUSE"),
    WHITELIST("WHITELIST"),
    WIND_DOWN("WIND_DOWN");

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

/** What one pass over YouTube's accessibility tree found. */
private class YoutubeScanResult {
    var shortsVisible = false
    var homeTabSelected = false
}

/** Minutes since local midnight (0..1439) on this device right now. */
internal fun currentMinuteOfDay(): Int {
    val now = Calendar.getInstance()
    return now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
}

/**
 * True when [nowMinutes] lies in the Wind-Down window [startMinutes, endMinutes), all expressed as
 * minutes since local midnight. A window whose start is later than its end wraps past midnight
 * (23:00 -> 07:00 covers 23:00..23:59 and 00:00..06:59). Start == end is an empty window.
 */
internal fun isMinuteInWindDownWindow(nowMinutes: Int, startMinutes: Int, endMinutes: Int): Boolean = when {
    startMinutes == endMinutes -> false
    startMinutes < endMinutes -> nowMinutes in startMinutes until endMinutes
    else -> nowMinutes >= startMinutes || nowMinutes < endMinutes
}

class FocusAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val rulesCache = ConcurrentHashMap<String, AppBlockRuleEntity>()
    @Volatile
    private var homePackages: Set<String> = emptySet()

    // Dialer, in-call UI and enabled keyboards that Whitelist (Allow-Only) Mode never blocks
    @Volatile
    private var whitelistExemptPackages: Set<String> = WHITELIST_ALWAYS_ALLOWED_PACKAGES

    @Volatile
    private var lastBlockedPackage: String? = null

    @Volatile
    private var lastBlockedTimestampMs: Long = 0L

    // In-app content scan state (Reels / Shorts / Study Mode / Chrome); main thread only
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastShortFormScanMs: Long = 0L
    private var lastShortFormBlockMs: Long = 0L
    private var trailingScanPackage: String? = null
    private val trailingScanRunnable = Runnable {
        val pkg = trailingScanPackage
        trailingScanPackage = null
        if (pkg != null) {
            lastShortFormScanMs = SystemClock.elapsedRealtime()
            scanAndBlock(pkg)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        refreshWhitelistExemptions()
        val app = applicationContext as? FocusLockApplication ?: return

        serviceScope.launch {
            app.repository.appBlockRules.collect { rules ->
                rulesCache.clear()
                rules.forEach { rule ->
                    rulesCache[rule.packageName] = rule
                }
                ActiveFocusSessionStore.setMindfulPausePackages(
                    rules.filter { it.mindfulPause }.map { it.packageName }.toSet()
                )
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
                        youtubeShortsAlwaysActive = settings.youtubeShortsAlwaysActive,
                        youtubeStudyMode = settings.youtubeStudyMode
                    )
                )
                ActiveFocusSessionStore.setFocusModeSettings(
                    FocusModeSettings(
                        whitelistModeEnabled = settings.whitelistModeEnabled,
                        whitelistedPackages = FocusModeSettings.parsePackages(settings.whitelistedPackages),
                        windDownEnabled = settings.windDownEnabled,
                        windDownStartMinutes = settings.windDownStartMinutes,
                        windDownEndMinutes = settings.windDownEndMinutes
                    )
                )
                // Pick up a changed default launcher / newly enabled keyboard when the mode is on
                if (settings.whitelistModeEnabled) refreshWhitelistExemptions()
            }
        }
        serviceScope.launch {
            app.repository.blockedWebsites.collect { sites ->
                ActiveFocusSessionStore.setBlockedWebsites(
                    sites.map { BlockedWebsiteRule(domain = it.domain, alwaysActive = it.alwaysActive) }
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

        // Content changes only matter for in-app detection (Reels, Shorts, Study Mode, Chrome URL)
        if (eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            maybeScanForegroundContent(packageName)
            return
        }

        // Whole-app rules win; only inspect in-app content if no app-level block was applied
        val appBlocked = enforceAppBlockRules(packageName)
        if (!appBlocked) {
            maybeScanForegroundContent(packageName)
        }
    }

    /**
     * Returns true if an app-level block (strict mode, whitelist mode, focus session / wind-down,
     * daily limit or Mindful Pause) was applied.
     */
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

        // 2. Whitelist (Allow-Only) Mode: during a focus session everything outside the allow list
        //    is blocked, whether or not it has a rule. Strict Mode above still wins for Settings
        //    and Package Installer even if the user allowed them.
        val modeSettings = ActiveFocusSessionStore.focusModeSettings.value
        if (runtime.isFocusSessionRunning &&
            modeSettings.whitelistModeEnabled &&
            !isAllowedInWhitelistMode(packageName, modeSettings)
        ) {
            enforceBlock(
                packageName = packageName,
                appName = rulesCache[packageName]?.appName?.takeIf { it.isNotBlank() }
                    ?: UsageStatsHelper.loadAppLabel(this, packageName),
                reason = BlockReason.WHITELIST,
                dailyLimitMinutes = 0
            )
            return true
        }

        val rule = rulesCache[packageName] ?: return false

        // 3. "Block During Focus" blocklist: during a focus session, or inside the Wind-Down window
        val windDownActive = isWindDownActiveNow()
        if ((runtime.isFocusSessionRunning || windDownActive) && rule.blockDuringFocus) {
            enforceBlock(
                packageName = packageName,
                appName = rule.appName.ifBlank { UsageStatsHelper.loadAppLabel(this, packageName) },
                reason = if (runtime.isFocusSessionRunning) BlockReason.FOCUS_SESSION else BlockReason.WIND_DOWN,
                dailyLimitMinutes = rule.dailyLimitMinutes
            )
            return true
        }

        // 4. Daily Usage Limit check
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

        // 5. Mindful Pause ("Take a Breath"). Only reached when nothing above hard-blocked the app,
        //    and skipped while the user holds an active 5-minute temporary pass for it.
        if (packageName in ActiveFocusSessionStore.mindfulPausePackages.value &&
            !ActiveFocusSessionStore.hasActiveTemporaryPass(packageName)
        ) {
            enforceBlock(
                packageName = packageName,
                appName = rule.appName.ifBlank { UsageStatsHelper.loadAppLabel(this, packageName) },
                reason = BlockReason.MINDFUL_PAUSE,
                dailyLimitMinutes = 0
            )
            return true
        }
        return false
    }

    /** True while Wind-Down is enabled and the current local time is inside its schedule. */
    private fun isWindDownActiveNow(): Boolean {
        val settings = ActiveFocusSessionStore.focusModeSettings.value
        return settings.windDownEnabled &&
            isMinuteInWindDownWindow(
                nowMinutes = currentMinuteOfDay(),
                startMinutes = settings.windDownStartMinutes,
                endMinutes = settings.windDownEndMinutes
            )
    }

    /**
     * Whitelist Mode exemptions: FocusLock, the home launcher(s), SystemUI, the default dialer and
     * in-call UI, enabled keyboards, plus the user's allowed study apps.
     */
    private fun isAllowedInWhitelistMode(packageName: String, settings: FocusModeSettings): Boolean {
        return packageName == this.packageName ||
            packageName in homePackages ||
            packageName in whitelistExemptPackages ||
            packageName in settings.whitelistedPackages
    }

    /** Re-resolves the home launcher(s), default dialer and enabled keyboards. */
    private fun refreshWhitelistExemptions() {
        homePackages = UsageStatsHelper.getHomeLauncherPackages(this)

        val exempt = HashSet<String>(WHITELIST_ALWAYS_ALLOWED_PACKAGES)
        try {
            (getSystemService(Context.TELECOM_SERVICE) as? TelecomManager)
                ?.defaultDialerPackage
                ?.let { exempt.add(it) }
        } catch (_: Throwable) {
            // Dialer lookup is best-effort
        }
        try {
            (getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                ?.enabledInputMethodList
                ?.forEach { exempt.add(it.packageName) }
        } catch (_: Throwable) {
            // Keyboard lookup is best-effort
        }
        whitelistExemptPackages = exempt
    }

    /**
     * Wind-Down counts as "focus on" for Reels/Shorts blocking, but not for Study Mode, which
     * stays tied to a running focus session.
     */
    private fun shortsBlockingApplies(
        settings: ShortFormBlockSettings,
        focusRunning: Boolean,
        windDownActive: Boolean
    ): Boolean =
        settings.shortsBlockingApplies(focusRunning) || (windDownActive && settings.blockYoutubeShorts)

    // ---------------------------------------------------------------------------------------
    // In-app content blocking: Instagram Reels, YouTube Shorts / Study Mode, Chrome websites
    // ---------------------------------------------------------------------------------------

    private fun isContentScanApplicable(packageName: String): Boolean {
        val settings = ActiveFocusSessionStore.shortFormSettings.value
        val focusRunning = ActiveFocusSessionStore.current.isFocusSessionRunning
        val windDownActive = isWindDownActiveNow()
        return when (packageName) {
            INSTAGRAM_PACKAGE -> settings.reelsBlockingApplies(focusRunning || windDownActive)
            YOUTUBE_PACKAGE ->
                shortsBlockingApplies(settings, focusRunning, windDownActive) ||
                    settings.studyModeApplies(focusRunning)
            CHROME_PACKAGE ->
                ActiveFocusSessionStore.blockedWebsites.value.any { it.alwaysActive || focusRunning }
            else -> false
        }
    }

    /**
     * Throttled entry point: scans at most once every [SHORT_FORM_SCAN_INTERVAL_MS]. If an event
     * arrives inside the window, a single trailing scan is scheduled so the last change is not lost.
     */
    private fun maybeScanForegroundContent(packageName: String) {
        if (packageName != INSTAGRAM_PACKAGE &&
            packageName != YOUTUBE_PACKAGE &&
            packageName != CHROME_PACKAGE
        ) {
            return
        }
        if (!isContentScanApplicable(packageName)) return

        val now = SystemClock.elapsedRealtime()
        val elapsed = now - lastShortFormScanMs
        if (elapsed >= SHORT_FORM_SCAN_INTERVAL_MS) {
            lastShortFormScanMs = now
            scanAndBlock(packageName)
        } else {
            val alreadyPending = trailingScanPackage != null
            trailingScanPackage = packageName
            if (!alreadyPending) {
                mainHandler.postDelayed(trailingScanRunnable, SHORT_FORM_SCAN_INTERVAL_MS - elapsed)
            }
        }
    }

    private fun scanAndBlock(packageName: String) {
        if (!isContentScanApplicable(packageName)) return
        val root = rootInActiveWindow ?: return
        try {
            // Only act when the app we care about is actually the one on screen
            if (root.packageName?.toString() != packageName) return
            when (packageName) {
                INSTAGRAM_PACKAGE -> scanInstagram(root)
                YOUTUBE_PACKAGE -> scanYoutube(root)
                CHROME_PACKAGE -> scanChrome(root)
            }
        } catch (_: RuntimeException) {
            // Stale or recycled nodes during rapid UI changes: skip this scan
        } finally {
            safeRecycle(root)
        }
    }

    private fun scanInstagram(root: AccessibilityNodeInfo) {
        if (containsShortFormView(root, INSTAGRAM_REELS_MATCHERS, 0)) {
            blockWithBack(R.string.shortform_toast_reels_blocked)
        }
    }

    private fun scanYoutube(root: AccessibilityNodeInfo) {
        val settings = ActiveFocusSessionStore.shortFormSettings.value
        val focusRunning = ActiveFocusSessionStore.current.isFocusSessionRunning
        val result = YoutubeScanResult()
        scanYoutubeTree(
            node = root,
            checkShorts = shortsBlockingApplies(settings, focusRunning, isWindDownActiveNow()),
            checkHome = settings.studyModeApplies(focusRunning),
            depth = 0,
            inPivotBar = false,
            out = result
        )
        when {
            result.shortsVisible -> blockWithBack(R.string.shortform_toast_shorts_blocked)
            result.homeTabSelected -> blockWithBack(R.string.studymode_toast_home_blocked)
        }
    }

    /**
     * One depth-capped DFS that looks for the Shorts player and for a selected, on-screen Home tab
     * in the bottom pivot bar. Returns true when the scan can stop early (Shorts found).
     *
     * Home is detected from the bottom tab being selected, not from a feed recycler view, because
     * YouTube reuses the same recycler ids on Search results.
     */
    private fun scanYoutubeTree(
        node: AccessibilityNodeInfo,
        checkShorts: Boolean,
        checkHome: Boolean,
        depth: Int,
        inPivotBar: Boolean,
        out: YoutubeScanResult
    ): Boolean {
        val viewId = node.viewIdResourceName
        if (viewId != null && checkShorts && YOUTUBE_SHORTS_MATCHERS.any { viewId.contains(it.fragment) }) {
            out.shortsVisible = true
            return true
        }
        if (checkHome && node.isSelected && node.isVisibleToUser) {
            val isHomeById = viewId != null && viewId.contains(YOUTUBE_HOME_TAB_ID_FRAGMENT)
            if (isHomeById || (inPivotBar && isHomeTabDescription(node.contentDescription))) {
                out.homeTabSelected = true
            }
        }
        if (depth >= SHORT_FORM_MAX_DEPTH) return false

        val childrenInPivotBar =
            inPivotBar || (viewId != null && viewId.contains(YOUTUBE_PIVOT_BAR_ID_FRAGMENT))
        val childCount = node.childCount
        for (i in 0 until childCount) {
            val child = node.getChild(i) ?: continue
            try {
                if (scanYoutubeTree(child, checkShorts, checkHome, depth + 1, childrenInPivotBar, out)) {
                    return true
                }
            } finally {
                safeRecycle(child)
            }
        }
        return false
    }

    private fun isHomeTabDescription(description: CharSequence?): Boolean {
        val text = description?.toString()?.trim() ?: return false
        return text.equals("Home", ignoreCase = true) ||
            text.startsWith("Home,", ignoreCase = true) ||
            text.startsWith("Home ", ignoreCase = true)
    }

    /**
     * Chrome: read the address bar and block when its host is (a subdomain of) an active blocked
     * domain. Skipped while the bar has focus so typing a query does not trigger before navigation.
     */
    private fun scanChrome(root: AccessibilityNodeInfo) {
        val urlBars = root.findAccessibilityNodeInfosByViewId(CHROME_URL_BAR_ID) ?: return
        try {
            val urlBar = urlBars.firstOrNull() ?: return
            if (urlBar.isFocused) return

            val host = WebsiteDomainUtils.normalizeDomain(urlBar.text?.toString().orEmpty()) ?: return
            val blockedDomain = findActiveBlockedDomain(host) ?: return

            enforceBlock(
                packageName = CHROME_PACKAGE,
                appName = blockedDomain,
                reason = BlockReason.WEBSITE,
                dailyLimitMinutes = 0
            )
        } finally {
            urlBars.forEach { safeRecycle(it) }
        }
    }

    private fun findActiveBlockedDomain(host: String): String? {
        val focusRunning = ActiveFocusSessionStore.current.isFocusSessionRunning
        for (site in ActiveFocusSessionStore.blockedWebsites.value) {
            if (!(site.alwaysActive || focusRunning)) continue
            if (WebsiteDomainUtils.hostMatchesDomain(host, site.domain)) return site.domain
        }
        return null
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

    /** Sends BACK and shows a toast, at most once per [SHORT_FORM_BLOCK_COOLDOWN_MS]. */
    private fun blockWithBack(messageRes: Int) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastShortFormBlockMs < SHORT_FORM_BLOCK_COOLDOWN_MS) return
        lastShortFormBlockMs = now

        performGlobalAction(GLOBAL_ACTION_BACK)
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
        private const val CHROME_PACKAGE = "com.android.chrome"
        private const val CHROME_URL_BAR_ID = "com.android.chrome:id/url_bar"
        private const val YOUTUBE_PIVOT_BAR_ID_FRAGMENT = "pivot_bar"
        private const val YOUTUBE_HOME_TAB_ID_FRAGMENT = "tab_home"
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

        // Never blocked by Whitelist Mode so calls (including emergency calls) always work
        private val WHITELIST_ALWAYS_ALLOWED_PACKAGES = setOf(
            "com.android.systemui",
            "com.android.incallui",
            "com.samsung.android.incallui",
            "com.android.phone",
            "com.android.emergency"
        )

        val STRICT_MODE_PROTECTED_PACKAGES = setOf(
            "com.android.settings",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller"
        )
    }
}
