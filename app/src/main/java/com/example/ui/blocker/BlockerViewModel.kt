package com.example.ui.blocker

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.blocker.ActiveFocusSessionStore
import com.example.blocker.InstalledAppInfo
import com.example.blocker.PermissionsHelper
import com.example.blocker.SystemPermissionsStatus
import com.example.blocker.UsageStatsHelper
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
    val todayUsageMinutes: Int = 0
) {
    val isDailyLimitReached: Boolean
        get() = dailyLimitMinutes > 0 && todayUsageMinutes >= dailyLimitMinutes
}

data class BlockerUiState(
    val permissionsStatus: SystemPermissionsStatus = SystemPermissionsStatus(),
    val strictModeEnabled: Boolean = false,
    val blockInstagramReels: Boolean = false,
    val instagramReelsAlwaysActive: Boolean = false,
    val blockYoutubeShorts: Boolean = false,
    val youtubeShortsAlwaysActive: Boolean = false,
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
        combine(searchQueryState, filterState) { q, f -> q to f }
    ) { systemTuple, rules, settings, runtime, queryAndFilter ->
        val (perms, apps, usageMap, isLoading) = systemTuple
        val (query, filter) = queryAndFilter
        val rulesMap = rules.associateBy { it.packageName }

        val merged = apps.map { app ->
            val rule = rulesMap[app.packageName]
            BlockerAppItem(
                packageName = app.packageName,
                appName = app.appName,
                blockDuringFocus = rule?.blockDuringFocus ?: false,
                dailyLimitMinutes = rule?.dailyLimitMinutes ?: 0,
                todayUsageMinutes = usageMap[app.packageName] ?: 0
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
            compareByDescending<BlockerAppItem> { it.blockDuringFocus || it.dailyLimitMinutes > 0 }
                .thenBy { it.appName.lowercase() }
        )

        BlockerUiState(
            permissionsStatus = perms,
            strictModeEnabled = settings.strictModeEnabled,
            blockInstagramReels = settings.blockInstagramReels,
            instagramReelsAlwaysActive = settings.instagramReelsAlwaysActive,
            blockYoutubeShorts = settings.blockYoutubeShorts,
            youtubeShortsAlwaysActive = settings.youtubeShortsAlwaysActive,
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
