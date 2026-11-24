package com.example.ui.insights

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.blocker.AppUsageEntry
import com.example.blocker.PermissionsHelper
import com.example.blocker.SystemPermissionsStatus
import com.example.blocker.UsageInsightsData
import com.example.blocker.UsageStatsHelper
import com.example.data.repository.DailyFocusDayBucket
import com.example.data.repository.FocusRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class InsightsTimeRange {
    TODAY,
    PAST_7_DAYS
}

data class DailyComparisonPoint(
    val dayLabel: String,
    val focusMinutes: Int,
    val screenTimeMinutes: Int
)

data class InsightsUiState(
    val permissionsStatus: SystemPermissionsStatus = SystemPermissionsStatus(),
    val isLoading: Boolean = true,
    val selectedRange: InsightsTimeRange = InsightsTimeRange.TODAY,
    val selectedDayIndex: Int = 6,
    val todayScreenTimeMillis: Long = 0L,
    val todayFocusMinutes: Int = 0,
    val streakDays: Int = 0,
    val dailyComparison: List<DailyComparisonPoint> = emptyList(),
    val todayApps: List<AppUsageEntry> = emptyList(),
    val past7DaysApps: List<AppUsageEntry> = emptyList()
) {
    val activeRankedApps: List<AppUsageEntry>
        get() = when (selectedRange) {
            InsightsTimeRange.TODAY -> todayApps
            InsightsTimeRange.PAST_7_DAYS -> past7DaysApps
        }
}

class InsightsViewModel(
    private val application: Application,
    private val repository: FocusRepository
) : ViewModel() {

    private val permissionsState = MutableStateFlow(PermissionsHelper.checkStatus(application))
    private val usageDataState = MutableStateFlow(
        UsageInsightsData(dailyScreenTimeBuckets = UsageStatsHelper.emptyLast7DayBuckets())
    )
    private val loadingState = MutableStateFlow(true)
    private val selectedRangeState = MutableStateFlow(InsightsTimeRange.TODAY)
    private val selectedDayIndexState = MutableStateFlow(6)

    val uiState: StateFlow<InsightsUiState> = combine(
        permissionsState,
        usageDataState,
        repository.observePast7DaysFocusMinutes(),
        repository.focusStats,
        combine(loadingState, selectedRangeState, selectedDayIndexState) { loading, range, dayIdx ->
            Triple(loading, range, dayIdx)
        }
    ) { perms, usage, focus7Days, focusStats, uiMeta ->
        val (isLoading, range, dayIdx) = uiMeta
        val mergedDays = mergeDailyComparison(focus7Days, usage)

        InsightsUiState(
            permissionsStatus = perms,
            isLoading = isLoading,
            selectedRange = range,
            selectedDayIndex = dayIdx.coerceIn(0, (mergedDays.size - 1).coerceAtLeast(0)),
            todayScreenTimeMillis = usage.todayTotalMillis,
            todayFocusMinutes = focusStats.todayFocusMinutes,
            streakDays = focusStats.streakDays,
            dailyComparison = mergedDays,
            todayApps = usage.todayApps,
            past7DaysApps = usage.past7DaysApps
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InsightsUiState()
    )

    init {
        refresh()
    }

    fun selectRange(range: InsightsTimeRange) {
        selectedRangeState.value = range
    }

    fun selectDayIndex(index: Int) {
        selectedDayIndexState.value = index.coerceIn(0, 6)
    }

    fun refresh() {
        viewModelScope.launch {
            loadingState.value = true
            val perms = PermissionsHelper.checkStatus(application)
            permissionsState.value = perms
            val usage = withContext(Dispatchers.IO) {
                UsageStatsHelper.fetchUsageInsights(application)
            }
            usageDataState.value = usage
            loadingState.value = false
        }
    }

    private fun mergeDailyComparison(
        focusBuckets: List<DailyFocusDayBucket>,
        usage: UsageInsightsData
    ): List<DailyComparisonPoint> {
        val screenByDayKey = usage.dailyScreenTimeBuckets.associateBy { it.dayKey }
        if (focusBuckets.isNotEmpty()) {
            return focusBuckets.map { focusDay ->
                val screenDay = screenByDayKey[focusDay.dayKey]
                DailyComparisonPoint(
                    dayLabel = focusDay.dayLabel,
                    focusMinutes = focusDay.focusMinutes,
                    screenTimeMinutes = screenDay?.screenTimeMinutes ?: 0
                )
            }
        }
        return usage.dailyScreenTimeBuckets.map { screenDay ->
            DailyComparisonPoint(
                dayLabel = screenDay.dayLabel,
                focusMinutes = 0,
                screenTimeMinutes = screenDay.screenTimeMinutes
            )
        }
    }

    class Factory(
        private val application: Application,
        private val repository: FocusRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return InsightsViewModel(application, repository) as T
        }
    }
}
