package com.waslayn.wallet.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waslayn.wallet.data.WalletRepository
import com.waslayn.wallet.ui.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeData(
    val fullName: String,
    val walletNumber: String?,
    val status: String,
    val isActivated: Boolean,
    val available: Long?,
    val reserved: Long?,
    val currency: String,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: WalletRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<UiState<HomeData>>(UiState.Loading)
    val state: StateFlow<UiState<HomeData>> = _state.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            _state.value = UiState.Loading
            val me = repository.me()
            if (me.isFailure) {
                _state.value = UiState.Error(me.exceptionOrNull()?.message ?: "error")
                return@launch
            }
            val data = me.getOrNull() ?: run {
                _state.value = UiState.Error("error"); return@launch
            }
            val profile = data.profile
            val wallet = data.wallet
            _state.value = UiState.Success(
                HomeData(
                    fullName = profile?.full_name ?: "",
                    walletNumber = profile?.wallet_number ?: wallet?.wallet_number,
                    status = profile?.status ?: "pending_kyc",
                    isActivated = profile?.is_activated ?: false,
                    available = wallet?.available,
                    reserved = wallet?.reserved,
                    currency = wallet?.currency ?: "IQD",
                ),
            )
        }
    }

    fun signOut() {
        viewModelScope.launch { repository.signOut() }
    }
}
