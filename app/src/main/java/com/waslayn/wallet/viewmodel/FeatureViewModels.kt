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

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val repository: WalletRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<List<com.waslayn.wallet.data.OperationDto>>>(UiState.Loading)
    val state: StateFlow<UiState<List<com.waslayn.wallet.data.OperationDto>>> = _state.asStateFlow()
    init { refresh() }
    fun refresh() = viewModelScope.launch {
        repository.history().fold(
            onSuccess = { _state.value = UiState.Success(it.operations) },
            onFailure = { _state.value = UiState.Error(it.message ?: "error") },
        )
    }
}

@HiltViewModel
class StoreViewModel @Inject constructor(
    private val repository: WalletRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<List<com.waslayn.wallet.data.ProductDto>>>(UiState.Loading)
    val state: StateFlow<UiState<List<com.waslayn.wallet.data.ProductDto>>> = _state.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    private val _delivered = MutableStateFlow<List<String>>(emptyList())
    val delivered: StateFlow<List<String>> = _delivered.asStateFlow()

    init { refresh() }

    fun refresh() = viewModelScope.launch {
        repository.catalog().fold(
            onSuccess = { _state.value = UiState.Success(it.products) },
            onFailure = { _state.value = UiState.Error(it.message ?: "error") },
        )
    }

    fun buy(productId: String, quantity: Int, pin: String) {
        _busy.value = true; _message.value = null; _delivered.value = emptyList()
        viewModelScope.launch {
            repository.createOffer(productId, quantity).fold(
                onSuccess = { offer ->
                    repository.payOrder(offer.offer_id, pin).fold(
                        onSuccess = { result ->
                            _delivered.value = result.delivered.map { it.code }
                            _message.value = result.status
                        },
                        onFailure = { _message.value = it.message ?: "network" },
                    )
                },
                onFailure = { _message.value = it.message ?: "network" },
            )
            _busy.value = false
        }
    }
}

@HiltViewModel
class DepositsViewModel @Inject constructor(
    private val repository: WalletRepository,
) : ViewModel() {
    private val _channels = MutableStateFlow<UiState<List<com.waslayn.wallet.data.ChannelDto>>>(UiState.Loading)
    val channels: StateFlow<UiState<List<com.waslayn.wallet.data.ChannelDto>>> = _channels.asStateFlow()
    private val _history = MutableStateFlow<UiState<List<com.waslayn.wallet.data.DepositDto>>>(UiState.Loading)
    val history: StateFlow<UiState<List<com.waslayn.wallet.data.DepositDto>>> = _history.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init { refresh() }

    fun refresh() = viewModelScope.launch {
        repository.depositChannels().fold(
            onSuccess = { _channels.value = UiState.Success(it.channels) },
            onFailure = { _channels.value = UiState.Error(it.message ?: "error") },
        )
        repository.myDeposits().fold(
            onSuccess = { _history.value = UiState.Success(it.deposits) },
            onFailure = { _history.value = UiState.Error(it.message ?: "error") },
        )
    }

    fun create(channelId: String, amount: Long, reference: String?) {
        _busy.value = true; _message.value = null
        viewModelScope.launch {
            repository.createDeposit(channelId, amount, reference).fold(
                onSuccess = { _message.value = "deposit_created"; refresh() },
                onFailure = { _message.value = it.message ?: "network" },
            )
            _busy.value = false
        }
    }

    fun uploadProof(depositId: String, uri: android.net.Uri) {
        _busy.value = true; _message.value = null
        viewModelScope.launch {
            repository.uploadDepositProof(depositId, uri).fold(
                onSuccess = { _message.value = "proof_uploaded"; refresh() },
                onFailure = { _message.value = it.message ?: "network" },
            )
            _busy.value = false
        }
    }
}

@HiltViewModel
class WithdrawalsViewModel @Inject constructor(
    private val repository: WalletRepository,
) : ViewModel() {
    private val _channels = MutableStateFlow<UiState<List<com.waslayn.wallet.data.ChannelDto>>>(UiState.Loading)
    val channels: StateFlow<UiState<List<com.waslayn.wallet.data.ChannelDto>>> = _channels.asStateFlow()
    private val _history = MutableStateFlow<UiState<List<com.waslayn.wallet.data.WithdrawalDto>>>(UiState.Loading)
    val history: StateFlow<UiState<List<com.waslayn.wallet.data.WithdrawalDto>>> = _history.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init { refresh() }

    fun refresh() = viewModelScope.launch {
        repository.withdrawalChannels().fold(
            onSuccess = { _channels.value = UiState.Success(it.channels) },
            onFailure = { _channels.value = UiState.Error(it.message ?: "error") },
        )
        repository.myWithdrawals().fold(
            onSuccess = { _history.value = UiState.Success(it.withdrawals) },
            onFailure = { _history.value = UiState.Error(it.message ?: "error") },
        )
    }

    fun create(channelId: String, destination: String, amount: Long, pin: String) {
        _busy.value = true; _message.value = null
        viewModelScope.launch {
            repository.createWithdrawal(channelId, destination, amount, pin).fold(
                onSuccess = { _message.value = "withdrawal_created"; refresh() },
                onFailure = { _message.value = it.message ?: "network" },
            )
            _busy.value = false
        }
    }

    fun cancel(id: String) {
        _busy.value = true
        viewModelScope.launch {
            repository.cancelWithdrawal(id).fold(
                onSuccess = { _message.value = "withdrawal_cancelled"; refresh() },
                onFailure = { _message.value = it.message ?: "network" },
            )
            _busy.value = false
        }
    }
}

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val repository: WalletRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<List<com.waslayn.wallet.data.NotificationDto>>>(UiState.Loading)
    val state: StateFlow<UiState<List<com.waslayn.wallet.data.NotificationDto>>> = _state.asStateFlow()

    init { refresh() }

    fun refresh() = viewModelScope.launch {
        repository.notifications().fold(
            onSuccess = { _state.value = UiState.Success(it.notifications) },
            onFailure = { _state.value = UiState.Error(it.message ?: "error") },
        )
    }

    fun markRead(id: String) = viewModelScope.launch {
        repository.markNotificationRead(id)
        refresh()
    }
}

@HiltViewModel
class SupportViewModel @Inject constructor(
    private val repository: WalletRepository,
) : ViewModel() {
    private val _tickets = MutableStateFlow<UiState<List<com.waslayn.wallet.data.TicketDto>>>(UiState.Loading)
    val tickets: StateFlow<UiState<List<com.waslayn.wallet.data.TicketDto>>> = _tickets.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init { refresh() }

    fun refresh() = viewModelScope.launch {
        repository.myTickets().fold(
            onSuccess = { _tickets.value = UiState.Success(it.tickets) },
            onFailure = { _tickets.value = UiState.Error(it.message ?: "error") },
        )
    }

    fun create(title: String, category: String, message: String) {
        _busy.value = true; _message.value = null
        viewModelScope.launch {
            repository.createTicket(title, category, message).fold(
                onSuccess = { _message.value = "ticket_created"; refresh() },
                onFailure = { _message.value = it.message ?: "network" },
            )
            _busy.value = false
        }
    }
}

@HiltViewModel
class WalletViewModel @Inject constructor(
    private val repository: WalletRepository,
) : ViewModel() {
    private val _receive = MutableStateFlow<UiState<com.waslayn.wallet.data.ReceiveInfoResponse>>(UiState.Loading)
    val receive: StateFlow<UiState<com.waslayn.wallet.data.ReceiveInfoResponse>> = _receive.asStateFlow()

    init {
        viewModelScope.launch {
            repository.receiveInfo().fold(
                onSuccess = { _receive.value = UiState.Success(it) },
                onFailure = { _receive.value = UiState.Error(it.message ?: "error") },
            )
        }
    }
}
