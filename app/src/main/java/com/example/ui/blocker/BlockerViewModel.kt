package com.example.ui.blocker

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.blocker.ActiveFocusSessionStore
import com.example.blocker.BlockedWebsiteRule
import com.example.blocker.FocusModeSettings
import com.example.blocker.InstalledAppInfo
import com.example.blocker.PermissionsHelper
import com.example.blocker.SystemPermissionsStatus
import com.example.blocker.UsageStatsHelper
import com.example.blocker.WebsiteDomainUtils
import com.example.data.repository.FocusRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class BlockerAppFilter {
    ALL,
    FOCUS_BLOCKED,
    DAILY_LIMITED
}

data class BlockerAppItem(
    val packageName: String,
    val appName: String,
    val blockDuringFocus: Boolean = false,
    val dailyLimitMinutes: Int = 0,
    val todayUsageMinutes: Int = 0,
    val mindfulPause: Boolean = false
) {
    val isDailyLimitReached: Boolean
        get() = dailyLimitMinutes > 0 && todayUsageMinutes >= dailyLimitMinutes
}

data class BlockedWebsiteItem(
    val id: Long,
    val domain: String,
    val alwaysActive: Boolean
)

data class BlockerUiState(
    val permissionsStatus: SystemPermissionsStatus = SystemPermissionsStatus(),
    val strictModeEnabled: Boolean = false,
    val blockInstagramReels: Boolean = false,
    val instagramReelsAlwaysActive: Boolean = false,
    val blockYoutubeShorts: Boolean = false,
    val youtubeShortsAlwaysActive: Boolean = false,
    val youtubeStudyMode: Boolean = false,
    val whitelistModeEnabled: Boolean = false,
    /** Allowed study apps in the order they were picked. */
    val whitelistedPackages: List<String> = emptyList(),
    val whitelistedApps: List<InstalledAppInfo> = emptyList(),
    /** Every launchable app, for the Whitelist app picker. */
    val allApps: List<InstalledAppInfo> = emptyList(),
    val maxWhitelistedApps: Int = FocusRepository.MAX_WHITELISTED_PACKAGES,
    val windDownEnabled: Boolean = false,
    val windDownStartMinutes: Int = FocusModeSettings.DEFAULT_WIND_DOWN_START_MINUTES,
    val windDownEndMinutes: Int = FocusModeSettings.DEFAULT_WIND_DOWN_END_MINUTES,
    val blockedWebsites: List<BlockedWebsiteItem> = emptyList(),
    val isFocusSessionRunning: Boolean = false,
    val searchQuery: String = "",
    val activeFilter: BlockerAppFilter = BlockerAppFilter.ALL,
    val isLoadingApps: Boolean = true,
    val filteredApps: List<BlockerAppItem> = emptyList(),
    val blockedCount: Int = 0,
    val limitedCount: Int = 0
)

class BlockerViewModel(
    private val application: Application,
    private val repository: FocusRepository
) : ViewModel() {

    private val permissionsState = MutableStateFlow(PermissionsHelper.checkStatus(application))
    private val installedAppsState = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val todayUsageMinutesState = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val loadingState = MutableStateFlow(true)
    private val searchQueryState = MutableStateFlow("")
    private val filterState = MutableStateFlow(BlockerAppFilter.ALL)

    val uiState: StateFlow<BlockerUiState> = combine(
        combine(permissionsState, installedAppsState, todayUsageMinutesState, loadingState) { perms, apps, usage, loading ->
            Quad(perms, apps, usage, loading)
        },
        repository.appBlockRules,
        repository.userSettings,
        ActiveFocusSessionStore.state,
        combine(searchQueryState, filterState, repository.blockedWebsites) { q, f, sites -> Triple(q, f, sites) }
    ) { systemTuple, rules, settings, runtime, queryFilterAndSites ->
        val (perms, apps, usageMap, isLoading) = systemTuple
        val (query, filter, sites) = queryFilterAndSites
        val rulesMap = rules.associateBy { it.packageName }

        val merged = apps.map { app ->
            val rule = rulesMap[app.packageName]
            BlockerAppItem(
                packageName = app.packageName,
                appName = app.appName,
                blockDuringFocus = rule?.blockDuringFocus ?: false,
                dailyLimitMinutes = rule?.dailyLimitMinutes ?: 0,
                todayUsageMinutes = usageMap[app.packageName] ?: 0,
                mindfulPause = rule?.mindfulPause ?: false
            )
        }

        val trimmed = query.trim()
        val filtered = merged.filter { item ->
            val matchesSearch = trimmed.isEmpty() ||
                item.appName.contains(trimmed, ignoreCase = true) ||
                item.packageName.contains(trimmed, ignoreCase = true)
            val matchesFilter = when (filter) {
                BlockerAppFilter.ALL -> true
                BlockerAppFilter.FOCUS_BLOCKED -> item.blockDuringFocus
                BlockerAppFilter.DAILY_LIMITED -> item.dailyLimitMinutes > 0
            }
            matchesSearch && matchesFilter
        }.sortedWith(
            compareByDescending<BlockerAppItem> { it.blockDuringFocus || it.dailyLimitMinutes > 0 || it.mindfulPause }
                .thenBy { it.appName.lowercase() }
        )

        val whitelistedPackages = FocusModeSettings.parsePackages(settings.whitelistedPackages).toList()
        val appNamesByPackage = apps.associate { it.packageName to it.appName }
        val whitelistedApps = whitelistedPackages.map { pkg ->
            InstalledAppInfo(packageName = pkg, appName = appNamesByPackage[pkg] ?: pkg)
        }

        BlockerUiState(
            permissionsStatus = perms,
            strictModeEnabled = settings.strictModeEnabled,
            blockInstagramReels = settings.blockInstagramReels,
            instagramReelsAlwaysActive = settings.instagramReelsAlwaysActive,
            blockYoutubeShorts = settings.blockYoutubeShorts,
            youtubeShortsAlwaysActive = settings.youtubeShortsAlwaysActive,
            youtubeStudyMode = settings.youtubeStudyMode,
            whitelistModeEnabled = settings.whitelistModeEnabled,
            whitelistedPackages = whitelistedPackages,
            whitelistedApps = whitelistedApps,
            allApps = apps,
            windDownEnabled = settings.windDownEnabled,
            windDownStartMinutes = settings.windDownStartMinutes,
            windDownEndMinutes = settings.windDownEndMinutes,
            blockedWebsites = sites.map { BlockedWebsiteItem(it.id, it.domain, it.alwaysActive) },
            isFocusSessionRunning = runtime.isFocusSessionRunning,
            searchQuery = query,
            activeFilter = filter,
            isLoadingApps = isLoading,
            filteredApps = filtered,
            blockedCount = merged.count { it.blockDuringFocus },
            limitedCount = merged.count { it.dailyLimitMinutes > 0 }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BlockerUiState()
    )

    init {
        refresh()
        // Keep the service-facing mirror warm even before the accessibility service reconnects
        viewModelScope.launch {
            repository.blockedWebsites.collect { sites ->
                ActiveFocusSessionStore.setBlockedWebsites(
                    sites.map { BlockedWebsiteRule(domain = it.domain, alwaysActive = it.alwaysActive) }
                )
            }
        }
        viewModelScope.launch {
            repository.appBlockRules.collect { rules ->
                ActiveFocusSessionStore.setMindfulPausePackages(
                    rules.filter { it.mindfulPause }.map { it.packageName }.toSet()
                )
            }
        }
    }

    fun updateSearchQuery(query: String) {
        searchQueryState.value = query
    }

    fun selectFilter(filter: BlockerAppFilter) {
        filterState.value = filter
    }

    fun toggleBlockDuringFocus(app: BlockerAppItem, enabled: Boolean) {
        viewModelScope.launch {
            repository.setBlockDuringFocus(app.packageName, app.appName, enabled)
        }
    }

    fun toggleMindfulPause(app: BlockerAppItem, enabled: Boolean) {
        viewModelScope.launch {
            repository.setMindfulPause(app.packageName, app.appName, enabled)
        }
    }

    fun setDailyLimitMinutes(app: BlockerAppItem, minutes: Int) {
        viewModelScope.launch {
            repository.setDailyLimitMinutes(app.packageName, app.appName, minutes)
        }
    }

    fun toggleStrictMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateStrictMode(enabled)
            ActiveFocusSessionStore.updateStrictModeFlag(enabled)
        }
    }

    fun setBlockInstagramReels(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateBlockInstagramReels(enabled)
            ActiveFocusSessionStore.updateShortFormSettings { it.copy(blockInstagramReels = enabled) }
        }
    }

    fun setInstagramReelsAlwaysActive(alwaysActive: Boolean) {
        viewModelScope.launch {
            repository.updateInstagramReelsAlwaysActive(alwaysActive)
            ActiveFocusSessionStore.updateShortFormSettings { it.copy(instagramReelsAlwaysActive = alwaysActive) }
        }
    }

    fun setBlockYoutubeShorts(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateBlockYoutubeShorts(enabled)
            ActiveFocusSessionStore.updateShortFormSettings { it.copy(blockYoutubeShorts = enabled) }
        }
    }

    fun setYoutubeShortsAlwaysActive(alwaysActive: Boolean) {
        viewModelScope.launch {
            repository.updateYoutubeShortsAlwaysActive(alwaysActive)
            ActiveFocusSessionStore.updateShortFormSettings { it.copy(youtubeShortsAlwaysActive = alwaysActive) }
        }
    }

    fun setYoutubeStudyMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateYoutubeStudyMode(enabled)
            ActiveFocusSessionStore.updateShortFormSettings { it.copy(youtubeStudyMode = enabled) }
        }
    }

    fun setWhitelistModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateWhitelistModeEnabled(enabled)
            ActiveFocusSessionStore.updateFocusModeSettings { it.copy(whitelistModeEnabled = enabled) }
        }
    }

    fun setWhitelistedPackages(packages: List<String>) {
        viewModelScope.launch {
            val saved = repository.updateWhitelistedPackages(packages)
            ActiveFocusSessionStore.updateFocusModeSettings { it.copy(whitelistedPackages = saved.toSet()) }
        }
    }

    fun setWindDownEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateWindDownEnabled(enabled)
            ActiveFocusSessionStore.updateFocusModeSettings { it.copy(windDownEnabled = enabled) }
        }
    }

    fun setWindDownStartMinutes(minutes: Int) {
        viewModelScope.launch {
            val saved = repository.updateWindDownStartMinutes(minutes)
            ActiveFocusSessionStore.updateFocusModeSettings { it.copy(windDownStartMinutes = saved) }
        }
    }

    fun setWindDownEndMinutes(minutes: Int) {
        viewModelScope.launch {
            val saved = repository.updateWindDownEndMinutes(minutes)
            ActiveFocusSessionStore.updateFocusModeSettings { it.copy(windDownEndMinutes = saved) }
        }
    }

    /**
     * Normalizes and saves a domain (new sites default to "during focus sessions only").
     * Returns false, saving nothing, when [rawInput] is not a usable domain.
     */
    fun addBlockedWebsite(rawInput: String): Boolean {
        val domain = WebsiteDomainUtils.normalizeDomain(rawInput) ?: return false
        viewModelScope.launch {
            repository.addBlockedWebsite(domain = domain, alwaysActive = false)
        }
        return true
    }

    fun setBlockedWebsiteAlwaysActive(item: BlockedWebsiteItem, alwaysActive: Boolean) {
        viewModelScope.launch {
            repository.setBlockedWebsiteAlwaysActive(item.id, alwaysActive)
        }
    }

    fun removeBlockedWebsite(item: BlockedWebsiteItem) {
        viewModelScope.launch {
            repository.removeBlockedWebsite(item.id)
        }
    }

    fun refresh() {
        viewModelScope.launch {
            permissionsState.value = PermissionsHelper.checkStatus(application)
            val (apps, usageMap) = withContext(Dispatchers.IO) {
                val installed = UsageStatsHelper.getLaunchableInstalledApps(
                    context = application,
                    excludeSelf = true
                )
                val usage = UsageStatsHelper.getTodayUsageMinutesMap(application)
                installed to usage
            }
            installedAppsState.value = apps
            todayUsageMinutesState.value = usageMap
            loadingState.value = false
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    class Factory(
        private val application: Application,
        private val repository: FocusRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BlockerViewModel(application, repository) as T
        }
    }
}
