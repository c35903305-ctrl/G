package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.toUserFriendlyMessage
import com.example.data.model.AppConfig
import com.example.data.model.AuditLog
import com.example.data.model.TaskLog
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawRequest
import com.example.data.repository.FirestoreRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class OwnerViewModel(
    private val repo: FirestoreRepository,
) : ViewModel() {

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _selectedUserLogs = MutableStateFlow<List<TaskLog>>(emptyList())
    val selectedUserLogs: StateFlow<List<TaskLog>> = _selectedUserLogs.asStateFlow()

    val usersState: StateFlow<UiState<List<UserProfile>>> = repo.observeAllUsers()
        .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = error.unwrapFirestore()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).toUserFriendlyMessage("ইউজার তালিকা লোড হয়নি।")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val withdrawsState: StateFlow<UiState<List<WithdrawRequest>>> = repo.observeAllWithdrawRequests()
        .map<List<WithdrawRequest>, UiState<List<WithdrawRequest>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = error.unwrapFirestore()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).toUserFriendlyMessage("উইথড্র তালিকা লোড হয়নি।")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val auditLogsState: StateFlow<UiState<List<AuditLog>>> = repo.observeAuditLogs()
        .map<List<AuditLog>, UiState<List<AuditLog>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = error.unwrapFirestore()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).toUserFriendlyMessage("অডিট লগ লোড হয়নি।")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun clearFeedback() {
        _feedback.value = null
    }

    fun inspectUserLogs(userId: String) {
        viewModelScope.launch {
            _selectedUserLogs.value = emptyList()
            repo.fetchUserTaskLogsForOwner(userId)
                .onSuccess { _selectedUserLogs.value = it }
                .onFailure { _feedback.value = it.toUserFriendlyMessage() }
        }
    }

    fun processWithdraw(req: WithdrawRequest, approve: Boolean, note: String) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repo.processWithdrawRequest(req, approve, note)
            _isSaving.value = false
            res.onSuccess {
                _feedback.value = if (approve) {
                    "উইথড্র রিকোয়েস্ট অ্যাপ্রুভ করা হয়েছে।"
                } else {
                    "রিকোয়েস্ট রিজেক্ট করে ${req.coins} কয়েন ফেরত দেওয়া হয়েছে।"
                }
            }.onFailure {
                _feedback.value = it.toUserFriendlyMessage()
            }
        }
    }

    fun toggleUserBan(user: UserProfile) {
        viewModelScope.launch {
            _isSaving.value = true
            val next = !user.banned
            val res = repo.setUserBanned(user.userId, next)
            _isSaving.value = false
            res.onSuccess {
                _feedback.value = if (next) "${user.displayName}-কে ব্যান করা হয়েছে।" else "${user.displayName}-কে আনব্যান করা হয়েছে।"
            }.onFailure {
                _feedback.value = it.toUserFriendlyMessage()
            }
        }
    }

    fun clearRiskFlag(user: UserProfile) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repo.clearUserRiskFlag(user.userId)
            _isSaving.value = false
            res.onSuccess {
                _feedback.value = "${user.displayName}-এর রিস্ক ফ্ল্যাগ পরিষ্কার করা হয়েছে।"
            }.onFailure {
                _feedback.value = it.toUserFriendlyMessage()
            }
        }
    }

    fun saveConfig(config: AppConfig) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repo.saveAppConfig(config)
            _isSaving.value = false
            res.onSuccess {
                _feedback.value = "সব সেটিংস, প্রফিট মার্জিন ও অ্যাড নেটওয়ার্ক সংরক্ষিত হয়েছে।"
            }.onFailure {
                _feedback.value = it.toUserFriendlyMessage()
            }
        }
    }

    private fun Throwable.unwrapFirestore(): FirebaseFirestoreException? =
        generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
