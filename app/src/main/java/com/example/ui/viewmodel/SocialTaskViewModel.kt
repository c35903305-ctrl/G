package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ProfitCalculator
import com.example.data.model.AppConfig
import com.example.data.model.TaskType
import com.example.data.repository.FirestoreRepository
import com.example.data.repository.PrSocialRepository
import com.example.data.repository.PrSocialResult
import com.example.data.repository.SocialOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface SocialTaskUiState {
    data object Idle : SocialTaskUiState
    data object Fetching : SocialTaskUiState
    data class OrderReady(
        val order: SocialOrder,
        val expectedUserCoins: Int,
        val ownerMarginPercent: Int,
    ) : SocialTaskUiState
    data class Verifying(val order: SocialOrder) : SocialTaskUiState
    data class Credited(val userCoins: Int, val orderId: String) : SocialTaskUiState
    data class Error(val message: String) : SocialTaskUiState
}

class SocialTaskViewModel(
    private val uid: String,
    private val firestoreRepo: FirestoreRepository,
    private val prSocialRepo: PrSocialRepository = PrSocialRepository(),
) : ViewModel() {

    val isApiKeyConfigured: Boolean = prSocialRepo.isApiKeyConfigured()

    private val _healthStatus = MutableStateFlow<String?>(null)
    val healthStatus: StateFlow<String?> = _healthStatus.asStateFlow()

    private val _state = MutableStateFlow<SocialTaskUiState>(SocialTaskUiState.Idle)
    val state: StateFlow<SocialTaskUiState> = _state.asStateFlow()

    private val _selectedNetwork = MutableStateFlow("all")
    val selectedNetwork: StateFlow<String> = _selectedNetwork.asStateFlow()

    init {
        checkHealth()
    }

    fun selectNetwork(network: String) {
        _selectedNetwork.value = network
    }

    fun checkHealth() {
        viewModelScope.launch {
            when (val res = prSocialRepo.checkHealth()) {
                is PrSocialResult.Success -> _healthStatus.value = "সার্ভার অনলাইন (${res.data})"
                is PrSocialResult.Failure -> _healthStatus.value = "সার্ভার অফলাইন"
            }
        }
    }

    fun fetchNextOrder(username: String, config: AppConfig) {
        if (username.trim().removePrefix("@").length < 2) {
            _state.value = SocialTaskUiState.Error("প্রথমে আপনার সোশ্যাল ইউজারনেম সেভ করুন।")
            return
        }
        viewModelScope.launch {
            _state.value = SocialTaskUiState.Fetching
            when (val res = prSocialRepo.fetchOrder(username, _selectedNetwork.value)) {
                is PrSocialResult.Success -> {
                    val gross = ProfitCalculator.grossCoinsFromPrSocialPrice(res.data.reportedPriceUsd, config)
                    val split = ProfitCalculator.computeSplit(gross, config.ownerMarginPercent)
                    _state.value = SocialTaskUiState.OrderReady(
                        order = res.data,
                        expectedUserCoins = split.userCoins,
                        ownerMarginPercent = split.ownerMarginPercent,
                    )
                }
                is PrSocialResult.Failure -> {
                    _state.value = SocialTaskUiState.Error(res.messageBn)
                }
            }
        }
    }

    /**
     * NO ads shown for PR.SOCIAL tasks (per owner preference).
     * Verifies directly via /check, then computes profit-margin split BEFORE crediting Firestore.
     */
    fun verifyAndClaim(order: SocialOrder, username: String, config: AppConfig, onFeedback: (String) -> Unit) {
        viewModelScope.launch {
            _state.value = SocialTaskUiState.Verifying(order)
            when (val verify = prSocialRepo.verifyOrder(order.orderId, username)) {
                is PrSocialResult.Failure -> {
                    _state.value = SocialTaskUiState.Error(verify.messageBn)
                    onFeedback(verify.messageBn)
                }
                is PrSocialResult.Success -> {
                    val priceUsd = verify.data ?: order.reportedPriceUsd
                    val grossCoins = ProfitCalculator.grossCoinsFromPrSocialPrice(priceUsd, config)
                    val claim = firestoreRepo.claimTaskReward(
                        uid = uid,
                        taskType = TaskType.PR_SOCIAL,
                        referenceId = order.orderId,
                        grossCoins = grossCoins,
                        config = config,
                        adVerified = false, // No ad for social tasks
                    )
                    claim.onSuccess { split ->
                        _state.value = SocialTaskUiState.Credited(split.userCoins, order.orderId)
                        onFeedback("ভেরিফাই সফল! +${split.userCoins} কয়েন যুক্ত হয়েছে (কোনো অ্যাড ছাড়াই)।")
                    }.onFailure { err ->
                        val msg = err.localizedMessage ?: "কয়েন যোগ করতে সমস্যা হয়েছে।"
                        _state.value = SocialTaskUiState.Error(msg)
                        onFeedback(msg)
                    }
                }
            }
        }
    }

    fun skipOrder(order: SocialOrder, username: String, config: AppConfig) {
        viewModelScope.launch {
            prSocialRepo.ignoreOrder(order.orderId)
            fetchNextOrder(username, config)
        }
    }

    fun reset() {
        _state.value = SocialTaskUiState.Idle
    }
}
