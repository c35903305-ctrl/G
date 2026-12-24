package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ProfitSplit
import com.example.core.UiState
import com.example.core.toUserFriendlyMessage
import com.example.data.model.AppConfig
import com.example.data.model.TaskLog
import com.example.data.model.TaskType
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawMethod
import com.example.data.model.WithdrawRequest
import com.example.data.repository.FirestoreRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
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

class MainViewModel(
    private val uid: String,
    private val repo: FirestoreRepository,
) : ViewModel() {

    val isOwner: Boolean = repo.isCurrentUserOwner()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _lastSplit = MutableStateFlow<ProfitSplit?>(null)
    val lastSplit: StateFlow<ProfitSplit?> = _lastSplit.asStateFlow()

    val appConfig: StateFlow<AppConfig> = repo.observeAppConfig()
        .catch { error ->
            val fsErr = error.unwrapFirestore()
            if (fsErr == null && error is CancellationException) throw error
            emit(AppConfig())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppConfig())

    val userState: StateFlow<UiState<UserProfile?>> = repo.observeCurrentUser(uid)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = error.unwrapFirestore()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).toUserFriendlyMessage("প্রোফাইল লোড করা যায়নি।")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val taskLogsState: StateFlow<UiState<List<TaskLog>>> = repo.observeMyTaskLogs(uid)
        .map<List<TaskLog>, UiState<List<TaskLog>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = error.unwrapFirestore()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).toUserFriendlyMessage("টাস্ক হিস্ট্রি লোড করা যায়নি।")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val withdrawsState: StateFlow<UiState<List<WithdrawRequest>>> = repo.observeMyWithdrawRequests(uid)
        .map<List<WithdrawRequest>, UiState<List<WithdrawRequest>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = error.unwrapFirestore()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).toUserFriendlyMessage("উইথড্র হিস্ট্রি লোড করা যায়নি।")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                repo.ensureUserProfileExists(user)
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    fun clearLastSplit() {
        _lastSplit.value = null
    }

    fun postMessage(text: String) {
        _message.value = text
    }

    fun claimReward(
        taskType: TaskType,
        referenceId: String,
        grossCoins: Int,
        adVerified: Boolean,
        onDone: (Boolean) -> Unit = {},
    ) {
        val cfg = appConfig.value
        if (cfg.maintenance && !isOwner) {
            _message.value = "অ্যাপটি এখন মেইনটেন্যান্সে আছে। একটু পরে চেষ্টা করুন।"
            onDone(false)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repo.claimTaskReward(
                uid = uid,
                taskType = taskType,
                referenceId = referenceId,
                grossCoins = grossCoins,
                config = cfg,
                adVerified = adVerified,
            )
            _isBusy.value = false
            result.onSuccess { split ->
                _lastSplit.value = split
                _message.value = "অভিনন্দন! +${split.userCoins} কয়েন আপনার ওয়ালেটে যোগ হয়েছে।"
                onDone(true)
            }.onFailure { err ->
                _message.value = err.toUserFriendlyMessage()
                onDone(false)
            }
        }
    }

    fun submitWithdraw(
        method: WithdrawMethod,
        accountDetails: String,
        coins: Long,
        onSuccess: () -> Unit,
    ) {
        val cfg = appConfig.value
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.submitWithdrawRequest(
                uid = uid,
                method = method,
                accountDetails = accountDetails,
                coins = coins,
                config = cfg,
            )
            _isBusy.value = false
            res.onSuccess {
                _message.value = "${method.label} উইথড্র রিকোয়েস্ট পাঠানো হয়েছে! যাচাই শেষে পেমেন্ট পাবেন।"
                onSuccess()
            }.onFailure { err ->
                _message.value = err.toUserFriendlyMessage()
            }
        }
    }

    fun updateProfile(
        displayName: String,
        socialUsername: String,
        referralCode: String?,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.updateProfileDetails(uid, displayName, socialUsername, referralCode)
            _isBusy.value = false
            res.onSuccess {
                _message.value = "প্রোফাইল তথ্য সফলভাবে সেভ হয়েছে।"
                onSuccess()
            }.onFailure { err ->
                _message.value = err.toUserFriendlyMessage()
            }
        }
    }

    private fun Throwable.unwrapFirestore(): FirebaseFirestoreException? =
        generateSequence(this) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
