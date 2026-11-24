package com.example.ui.groups

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.remote.GroupMemberDoc
import com.example.data.remote.GroupsRepository
import com.example.data.remote.StudyGroupDoc
import com.example.data.remote.UserProfileDoc
import com.example.data.repository.FocusRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface GroupsLoadState<out T> {
    data object Loading : GroupsLoadState<Nothing>
    data class Success<T>(val data: T) : GroupsLoadState<T>
    data class Error(val message: String) : GroupsLoadState<Nothing>
}

data class GroupDetailState(
    val group: StudyGroupDoc? = null,
    val members: List<GroupMemberDoc> = emptyList()
)

sealed interface GroupsUiEvent {
    data class Message(val text: String) : GroupsUiEvent
    data class Error(val text: String) : GroupsUiEvent
    data object ProfileSaved : GroupsUiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class GroupsViewModel(
    private val groupsRepository: GroupsRepository,
    private val focusRepository: FocusRepository,
    val currentUserId: String
) : ViewModel() {

    private val _selectedGroupId = MutableStateFlow<String?>(null)
    val selectedGroupId: StateFlow<String?> = _selectedGroupId.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _events = MutableSharedFlow<GroupsUiEvent>()
    val events: SharedFlow<GroupsUiEvent> = _events.asSharedFlow()

    val profileState: StateFlow<GroupsLoadState<UserProfileDoc?>> =
        groupsRepository.observeUserProfile(currentUserId)
            .map<UserProfileDoc?, GroupsLoadState<UserProfileDoc?>> { GroupsLoadState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing profile", rootError)
                emit(GroupsLoadState.Error(rootError.localizedMessage ?: "Failed to load profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = GroupsLoadState.Loading
            )

    val myGroupsState: StateFlow<GroupsLoadState<List<StudyGroupDoc>>> =
        groupsRepository.observeMyGroups(currentUserId)
            .map<List<StudyGroupDoc>, GroupsLoadState<List<StudyGroupDoc>>> { GroupsLoadState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing groups", rootError)
                emit(GroupsLoadState.Error(rootError.localizedMessage ?: "Failed to load study groups"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = GroupsLoadState.Loading
            )

    val groupDetailState: StateFlow<GroupsLoadState<GroupDetailState>> =
        _selectedGroupId.flatMapLatest { groupId ->
            if (groupId.isNullOrBlank()) {
                flowOf(GroupsLoadState.Success(GroupDetailState()))
            } else {
                combine(
                    groupsRepository.observeGroup(groupId),
                    groupsRepository.observeGroupMembers(groupId)
                ) { group, members ->
                    GroupsLoadState.Success(GroupDetailState(group = group, members = members)) as GroupsLoadState<GroupDetailState>
                }.catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing group detail", rootError)
                    emit(GroupsLoadState.Error(rootError.localizedMessage ?: "Failed to load study room"))
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = GroupsLoadState.Loading
        )

    fun openGroup(groupId: String) {
        _selectedGroupId.value = groupId
    }

    fun closeGroupDetail() {
        _selectedGroupId.value = null
    }

    fun saveProfile(displayName: String, avatarEmoji: String, avatarColorHex: Long) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val (daily, weekly) = focusRepository.getVerifiedDailyAndWeeklyMinutes()
                val result = groupsRepository.saveUserProfile(
                    displayName = displayName,
                    avatarEmoji = avatarEmoji,
                    avatarColorHex = avatarColorHex,
                    verifiedDailyMinutes = daily,
                    verifiedWeeklyMinutes = weekly
                )
                result.onSuccess {
                    _events.emit(GroupsUiEvent.ProfileSaved)
                    _events.emit(GroupsUiEvent.Message("Study profile saved"))
                }.onFailure { err ->
                    _events.emit(GroupsUiEvent.Error(err.localizedMessage ?: "Could not save profile"))
                }
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun createGroup(groupName: String) {
        val profile = (profileState.value as? GroupsLoadState.Success)?.data ?: return
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val (daily, weekly) = focusRepository.getVerifiedDailyAndWeeklyMinutes()
                val result = groupsRepository.createStudyGroup(
                    groupName = groupName,
                    profile = profile,
                    verifiedDailyMinutes = daily,
                    verifiedWeeklyMinutes = weekly
                )
                result.onSuccess { created ->
                    _selectedGroupId.value = created.id
                    _events.emit(GroupsUiEvent.Message("Created \"${created.name}\" (${created.inviteCode})"))
                }.onFailure { err ->
                    _events.emit(GroupsUiEvent.Error(err.localizedMessage ?: "Could not create group"))
                }
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun joinGroupByCode(code: String) {
        val profile = (profileState.value as? GroupsLoadState.Success)?.data ?: return
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val (daily, weekly) = focusRepository.getVerifiedDailyAndWeeklyMinutes()
                val result = groupsRepository.joinGroupByInviteCode(
                    rawCode = code,
                    profile = profile,
                    verifiedDailyMinutes = daily,
                    verifiedWeeklyMinutes = weekly
                )
                result.onSuccess { groupId ->
                    _selectedGroupId.value = groupId
                    _events.emit(GroupsUiEvent.Message("Joined study group!"))
                }.onFailure { err ->
                    _events.emit(GroupsUiEvent.Error(err.localizedMessage ?: "Could not join group"))
                }
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun leaveGroup(group: StudyGroupDoc) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val result = groupsRepository.leaveGroup(group)
                result.onSuccess {
                    _selectedGroupId.value = null
                    _events.emit(GroupsUiEvent.Message("Left \"${group.name}\""))
                }.onFailure { err ->
                    _events.emit(GroupsUiEvent.Error(err.localizedMessage ?: "Could not leave group"))
                }
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun deleteGroup(group: StudyGroupDoc) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val result = groupsRepository.deleteGroup(group)
                result.onSuccess {
                    _selectedGroupId.value = null
                    _events.emit(GroupsUiEvent.Message("Deleted \"${group.name}\""))
                }.onFailure { err ->
                    _events.emit(GroupsUiEvent.Error(err.localizedMessage ?: "Could not delete group"))
                }
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    class Factory(
        private val groupsRepository: GroupsRepository,
        private val focusRepository: FocusRepository,
        private val currentUserId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GroupsViewModel(groupsRepository, focusRepository, currentUserId) as T
        }
    }

    private companion object {
        const val TAG = "GroupsViewModel"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
