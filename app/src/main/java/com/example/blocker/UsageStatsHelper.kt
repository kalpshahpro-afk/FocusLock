package com.example.blocker

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class InstalledAppInfo(
    val packageName: String,
    val appName: String
)

data class AppUsageEntry(
    val packageName: String,
    val appName: String,
    val usageMillis: Long
) {
    val usageMinutes: Int get() = (usageMillis / 60_000L).toInt()
}

data class DailyScreenTimeBucket(
    val dayKey: Int,
    val dayLabel: String,
    val dayStartMillis: Long,
    val screenTimeMinutes: Int
)

data class UsageInsightsData(
    val todayTotalMillis: Long = 0L,
    val todayApps: List<AppUsageEntry> = emptyList(),
    val past7DaysApps: List<AppUsageEntry> = emptyList(),
    val dailyScreenTimeBuckets: List<DailyScreenTimeBucket> = emptyList()
)

object UsageStatsHelper {

    private val iconCache = ConcurrentHashMap<String, ImageBitmap>()

    // UsageEvents.Event.SCREEN_NON_INTERACTIVE / KEYGUARD_SHOWN only exist from API 28 (minSdk is 24)
    private const val EVENT_SCREEN_NON_INTERACTIVE = 16
    private const val EVENT_KEYGUARD_SHOWN = 17

    private val ignoredSystemPackages = setOf(
        "android",
        "com.android.systemui",
        "com.android.launcher",
        "com.android.launcher3",
        "com.google.android.apps.nexuslauncher",
        "com.sec.android.app.launcher",
        "com.miui.home",
        "com.oneplus.launcher",
        "com.oppo.launcher",
        "com.android.inputmethod.latin",
        "com.google.android.inputmethod.latin"
    )

    fun getLaunchableInstalledApps(
        context: Context,
        excludeSelf: Boolean = true
    ): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val seen = HashSet<String>()
        val result = ArrayList<InstalledAppInfo>()

        for (ri in resolveInfos) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (excludeSelf && pkg == context.packageName) continue
            if (!seen.add(pkg)) continue
            val label = ri.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
            result.add(InstalledAppInfo(packageName = pkg, appName = label))
        }

        return result.sortedBy { it.appName.lowercase(Locale.getDefault()) }
    }

    fun getHomeLauncherPackages(context: Context): Set<String> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val infos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return infos.mapNotNull { it.activityInfo?.packageName }.toSet()
    }

    fun loadAppLabel(context: Context, packageName: String): String {
        return try {
            val pm = context.packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo)?.toString()?.takeIf { it.isNotBlank() } ?: packageName
        } catch (_: Throwable) {
            packageName
        }
    }

    fun loadAppIconBitmap(context: Context, packageName: String): ImageBitmap? {
        iconCache[packageName]?.let { return it }
        return try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bitmap = drawableToBitmap(drawable, sizePx = 96)
            val imageBitmap = bitmap.asImageBitmap()
            iconCache[packageName] = imageBitmap
            imageBitmap
        } catch (_: Throwable) {
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            return if (src.width > sizePx || src.height > sizePx) {
                Bitmap.createScaledBitmap(src, sizePx, sizePx, true)
            } else {
                src
            }
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    fun getTodayUsageMinutesMap(context: Context): Map<String, Int> {
        if (!PermissionsHelper.isUsageAccessGranted(context)) return emptyMap()
        val now = System.currentTimeMillis()
        val dayStart = startOfLocalDay(now)
        val launchableMap = getLaunchableInstalledApps(context, excludeSelf = false)
            .associate { it.packageName to it.appName }
        val launchers = getHomeLauncherPackages(context)
        val rawMap = queryWindowPerAppMillis(context, dayStart, now, launchableMap.keys, launchers)
        return rawMap.mapValues { (_, ms) -> (ms / 60_000L).toInt() }
    }

    fun getTodayUsageMinutesForPackage(context: Context, packageName: String): Int {
        if (!PermissionsHelper.isUsageAccessGranted(context)) return 0
        val now = System.currentTimeMillis()
        val dayStart = startOfLocalDay(now)
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return 0
        val eventMap = aggregateEventsPerPackage(usm, dayStart, now, setOf(packageName), emptySet())
        val eventMs = eventMap[packageName] ?: 0L
        if (eventMs > 0L) return (eventMs / 60_000L).toInt()

        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, dayStart, now)
        val fallbackMs = stats
            ?.filter { it.packageName == packageName && it.lastTimeUsed >= dayStart }
            ?.sumOf { it.totalTimeInForeground } ?: 0L
        return (fallbackMs / 60_000L).toInt()
    }

    /**
     * How many times [packageName] was opened (brought to the foreground from somewhere else)
     * since local midnight, including the open that is happening right now. Returns 0 when Usage
     * Access is not granted.
     *
     * Moving between screens inside the same app is one open. Screen-off and keyguard events
     * start a fresh open. A resume that directly follows FocusLock itself is not counted, so the
     * relaunch after "Continue for 5 mins" on the Mindful Pause screen does not inflate the count.
     */
    fun getTodayOpenCountForPackage(context: Context, packageName: String): Int {
        if (!PermissionsHelper.isUsageAccessGranted(context)) return 0
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return 0
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(startOfLocalDay(now), now) ?: return 0
        val event = UsageEvents.Event()
        val ownPackage = context.packageName

        var opens = 0
        var lastForegroundPkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    val pkg = event.packageName ?: continue
                    if (pkg != lastForegroundPkg) {
                        if (pkg == packageName && lastForegroundPkg != ownPackage) opens++
                        lastForegroundPkg = pkg
                    }
                }
                EVENT_SCREEN_NON_INTERACTIVE, EVENT_KEYGUARD_SHOWN -> lastForegroundPkg = null
            }
        }
        return opens
    }

    fun fetchUsageInsights(context: Context): UsageInsightsData {
        if (!PermissionsHelper.isUsageAccessGranted(context)) {
            return UsageInsightsData(dailyScreenTimeBuckets = emptyLast7DayBuckets())
        }

        val now = System.currentTimeMillis()
        val launchableMap = getLaunchableInstalledApps(context, excludeSelf = false)
            .associate { it.packageName to it.appName }
        val allowedPackages = launchableMap.keys
        val homeLaunchers = getHomeLauncherPackages(context)

        val fmt = SimpleDateFormat("EEE", Locale.getDefault())
        val todayCal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val dailyBuckets = ArrayList<DailyScreenTimeBucket>(7)
        val aggregated7Days = HashMap<String, Long>()
        var todayMap: Map<String, Long> = emptyMap()

        for (daysAgo in 6 downTo 0) {
            val dayStartCal = (todayCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, -daysAgo)
            }
            val dayStart = dayStartCal.timeInMillis
            val dayEnd = if (daysAgo == 0) {
                now
            } else {
                (dayStartCal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, 1)
                }.timeInMillis
            }

            val perAppMillis = queryWindowPerAppMillis(
                context = context,
                startMillis = dayStart,
                endMillis = dayEnd,
                allowedPackages = allowedPackages,
                homeLaunchers = homeLaunchers
            )

            if (daysAgo == 0) {
                todayMap = perAppMillis
            }

            var dayTotalMs = 0L
            for ((pkg, ms) in perAppMillis) {
                dayTotalMs += ms
                aggregated7Days[pkg] = (aggregated7Days[pkg] ?: 0L) + ms
            }

            dailyBuckets.add(
                DailyScreenTimeBucket(
                    dayKey = toDayKey(dayStart),
                    dayLabel = fmt.format(dayStartCal.time),
                    dayStartMillis = dayStart,
                    screenTimeMinutes = (dayTotalMs / 60_000L).toInt()
                )
            )
        }

        val todayApps = todayMap.entries
            .filter { it.value >= 30_000L }
            .sortedByDescending { it.value }
            .map { (pkg, ms) ->
                AppUsageEntry(
                    packageName = pkg,
                    appName = launchableMap[pkg] ?: loadAppLabel(context, pkg),
                    usageMillis = ms
                )
            }

        val past7DaysApps = aggregated7Days.entries
            .filter { it.value >= 60_000L }
            .sortedByDescending { it.value }
            .map { (pkg, ms) ->
                AppUsageEntry(
                    packageName = pkg,
                    appName = launchableMap[pkg] ?: loadAppLabel(context, pkg),
                    usageMillis = ms
                )
            }

        val todayTotalMillis = todayMap.values.sum()

        return UsageInsightsData(
            todayTotalMillis = todayTotalMillis,
            todayApps = todayApps,
            past7DaysApps = past7DaysApps,
            dailyScreenTimeBuckets = dailyBuckets
        )
    }

    private fun queryWindowPerAppMillis(
        context: Context,
        startMillis: Long,
        endMillis: Long,
        allowedPackages: Set<String>,
        homeLaunchers: Set<String>
    ): Map<String, Long> {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyMap()

        val fromEvents = aggregateEventsPerPackage(
            usm = usm,
            startMillis = startMillis,
            endMillis = endMillis,
            allowedPackages = allowedPackages,
            homeLaunchers = homeLaunchers
        )
        if (fromEvents.isNotEmpty()) {
            return fromEvents
        }

        // Fallback to queryUsageStats if event stream is unavailable on a given device/emulator
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMillis, endMillis)
            ?: return emptyMap()
        val totals = HashMap<String, Long>()
        for (stat in stats) {
            val pkg = stat.packageName ?: continue
            if (!isTrackableUserApp(pkg, allowedPackages, homeLaunchers)) continue
            if (stat.totalTimeInForeground <= 0L) continue
            if (stat.lastTimeUsed < startMillis) continue
            totals[pkg] = (totals[pkg] ?: 0L) + stat.totalTimeInForeground
        }
        return totals
    }

    private fun aggregateEventsPerPackage(
        usm: UsageStatsManager,
        startMillis: Long,
        endMillis: Long,
        allowedPackages: Set<String>,
        homeLaunchers: Set<String>
    ): Map<String, Long> {
        val usageEvents = usm.queryEvents(startMillis, endMillis) ?: return emptyMap()
        val event = UsageEvents.Event()
        val totals = HashMap<String, Long>()
        var currentPkg: String? = null
        var currentStart = 0L

        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            val pkg = event.packageName ?: continue
            val ts = event.timeStamp

            val isResume = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                @Suppress("DEPRECATION") (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND)
            val isPause = event.eventType == UsageEvents.Event.ACTIVITY_PAUSED ||
                event.eventType == UsageEvents.Event.ACTIVITY_STOPPED ||
                @Suppress("DEPRECATION") (event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND)

            if (isResume) {
                if (currentPkg != null && currentStart > 0L && ts > currentStart) {
                    val prev = currentPkg!!
                    if (isTrackableUserApp(prev, allowedPackages, homeLaunchers)) {
                        val delta = (ts - currentStart).coerceAtMost(4 * 3_600_000L)
                        totals[prev] = (totals[prev] ?: 0L) + delta
                    }
                }
                currentPkg = pkg
                currentStart = ts
            } else if (isPause && pkg == currentPkg && currentStart > 0L) {
                if (ts > currentStart && isTrackableUserApp(pkg, allowedPackages, homeLaunchers)) {
                    val delta = (ts - currentStart).coerceAtMost(4 * 3_600_000L)
                    totals[pkg] = (totals[pkg] ?: 0L) + delta
                }
                currentPkg = null
                currentStart = 0L
            }
        }

        // Close any still-foreground session up to endMillis (capped to avoid stale locks)
        if (currentPkg != null && currentStart > 0L && endMillis > currentStart) {
            val activePkg = currentPkg!!
            if (isTrackableUserApp(activePkg, allowedPackages, homeLaunchers)) {
                val delta = (endMillis - currentStart).coerceAtMost(30 * 60_000L)
                totals[activePkg] = (totals[activePkg] ?: 0L) + delta
            }
        }

        return totals
    }

    private fun isTrackableUserApp(
        packageName: String,
        allowedPackages: Set<String>,
        homeLaunchers: Set<String>
    ): Boolean {
        if (packageName in ignoredSystemPackages) return false
        if (packageName in homeLaunchers) return false
        return packageName in allowedPackages
    }

    fun emptyLast7DayBuckets(): List<DailyScreenTimeBucket> {
        val fmt = SimpleDateFormat("EEE", Locale.getDefault())
        val todayCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return (6 downTo 0).map { daysAgo ->
            val cal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
            DailyScreenTimeBucket(
                dayKey = toDayKey(cal.timeInMillis),
                dayLabel = fmt.format(cal.time),
                dayStartMillis = cal.timeInMillis,
                screenTimeMinutes = 0
            )
        }
    }

    private fun startOfLocalDay(epochMillis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun toDayKey(epochMillis: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }

    fun formatDurationMillis(millis: Long): String {
        val totalMinutes = (millis / 60_000L).toInt()
        if (totalMinutes <= 0) {
            val seconds = (millis / 1_000L).toInt()
            return if (seconds > 0) "${seconds}s" else "0m"
        }
        return formatMinutes(totalMinutes)
    }

    fun formatMinutes(totalMinutes: Int): String {
        if (totalMinutes <= 0) return "0m"
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours > 0 && mins > 0 -> "${hours}h ${mins}m"
            hours > 0 -> "${hours}h"
            else -> "${mins}m"
        }
    }
}
