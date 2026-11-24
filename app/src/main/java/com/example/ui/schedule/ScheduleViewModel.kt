package com.example.ui.schedule

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ScheduleBlockEntity
import com.example.data.local.SubjectTagEntity
import com.example.data.repository.FocusRepository
import com.example.notifications.ScheduleAlarmManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ScheduleUiState(
    val blocks: List<ScheduleBlockEntity> = emptyList(),
    val tags: List<SubjectTagEntity> = emptyList()
)

class ScheduleViewModel(
    private val appContext: Context,
    private val repository: FocusRepository
) : ViewModel() {

    val uiState: StateFlow<ScheduleUiState> = combine(
        repository.scheduleBlocks,
        repository.subjectTags
    ) { blocks, tags ->
        ScheduleUiState(blocks = blocks, tags = tags)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ScheduleUiState()
    )

    fun createScheduleBlock(
        title: String,
        hour: Int,
        minute: Int,
        durationMinutes: Int,
        daysOfWeekMask: Int,
        tagName: String
    ) {
        val cleanTitle = title.trim().ifEmpty { "Focus Block" }
        viewModelScope.launch {
            val block = ScheduleBlockEntity(
                title = cleanTitle,
                hour = hour.coerceIn(0, 23),
                minute = minute.coerceIn(0, 59),
                durationMinutes = durationMinutes.coerceIn(10, 180),
                daysOfWeekMask = daysOfWeekMask,
                tagName = tagName.ifBlank { "General" },
                isEnabled = true
            )
            val savedId = repository.saveScheduleBlock(block)
            ScheduleAlarmManager.scheduleBlock(appContext, block.copy(id = savedId))
        }
    }

    fun toggleBlockEnabled(block: ScheduleBlockEntity, enabled: Boolean) {
        viewModelScope.launch {
            repository.setScheduleBlockEnabled(block.id, enabled)
            if (enabled) {
                ScheduleAlarmManager.scheduleBlock(appContext, block.copy(isEnabled = true))
            } else {
                ScheduleAlarmManager.cancelBlock(appContext, block.id)
            }
        }
    }

    fun deleteBlock(block: ScheduleBlockEntity) {
        viewModelScope.launch {
            ScheduleAlarmManager.cancelBlock(appContext, block.id)
            repository.deleteScheduleBlock(block.id)
        }
    }

    class Factory(
        private val appContext: Context,
        private val repository: FocusRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ScheduleViewModel(appContext.applicationContext, repository) as T
        }
    }
}
