package com.waslayn.admin.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waslayn.admin.data.AdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

abstract class QueueViewModel<T>(
    private val loader: suspend (AdminRepository) -> Result<T>,
    protected val repository: AdminRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<LoadState<T>>(LoadState.Loading)
    val state: StateFlow<LoadState<T>> = _state.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init { refresh() }

    fun refresh() = viewModelScope.launch {
        loader(repository).fold(
            onSuccess = { _state.value = LoadState.Success(it) },
            onFailure = { _state.value = LoadState.Error(it.message ?: "error") },
        )
    }

    protected fun act(block: suspend () -> Result<*>) {
        _busy.value = true; _message.value = null
        viewModelScope.launch {
            block().fold(
                onSuccess = { _message.value = "تم"; refresh() },
                onFailure = { _message.value = it.message ?: "error" },
            )
            _busy.value = false
        }
    }
}

@HiltViewModel
class KycQueueViewModel @Inject constructor(repository: AdminRepository) :
    QueueViewModel<List<com.waslayn.admin.data.KycRequestDto>>({ it.kycQueue().map { r -> r.requests } }, repository) {
    fun approve(id: String) = act { repository.kycApprove(id) }
    fun reject(id: String, reason: String) = act { repository.kycReject(id, reason) }
    fun correction(id: String, reason: String) = act { repository.kycCorrection(id, reason) }
}

@HiltViewModel
class DepositsQueueViewModel @Inject constructor(repository: AdminRepository) :
    QueueViewModel<List<com.waslayn.admin.data.DepositDto>>({ it.depositsQueue().map { r -> r.deposits } }, repository) {
    fun approve(id: String) = act { repository.depositApprove(id) }
    fun reject(id: String, reason: String) = act { repository.depositReject(id, reason) }
}

@HiltViewModel
class WithdrawalsQueueViewModel @Inject constructor(repository: AdminRepository) :
    QueueViewModel<List<com.waslayn.admin.data.WithdrawalDto>>({ it.withdrawalsQueue().map { r -> r.withdrawals } }, repository) {
    fun startPayout(id: String) = act { repository.startPayout(id) }
    fun settle(id: String, outcome: String) = act { repository.settle(id, outcome) }
}

@HiltViewModel
class UsersViewModel @Inject constructor(repository: AdminRepository) :
    QueueViewModel<List<com.waslayn.admin.data.UserDto>>({ it.users().map { r -> r.users } }, repository) {
    fun setStatus(id: String, status: String) = act { repository.updateUser(id, mapOf("status" to status)) }
    fun verifyEmail(id: String) = act { repository.verifyUserEmail(id) }
}

@HiltViewModel
class ProductsViewModel @Inject constructor(repository: AdminRepository) :
    QueueViewModel<List<com.waslayn.admin.data.ProductDto>>({ it.products().map { r -> r.products } }, repository) {
    fun toggle(id: String, active: Boolean) = act { repository.updateProduct(id, mapOf("is_active" to active)) }
}

@HiltViewModel
class FeesViewModel @Inject constructor(repository: AdminRepository) :
    QueueViewModel<List<com.waslayn.admin.data.FeeDto>>({ it.fees().map { r -> r.fees } }, repository) {
    fun create(service: String, kind: String, fixed: Long?, percent: Double?) = act {
        repository.createFee(
            buildMap {
                put("service", service)
                put("kind", kind)
                if (fixed != null) put("fixed_amount", fixed)
                if (percent != null) put("percent", percent)
            },
        )
    }
}

@HiltViewModel
class ChannelsViewModel @Inject constructor(repository: AdminRepository) :
    QueueViewModel<List<com.waslayn.admin.data.ChannelDto>>({ it.channels().map { r -> r.channels } }, repository) {
    fun toggle(id: String, enabled: Boolean) = act { repository.updateChannel(id, mapOf("is_enabled" to enabled)) }
}

@HiltViewModel
class SupportViewModel @Inject constructor(repository: AdminRepository) :
    QueueViewModel<List<com.waslayn.admin.data.TicketDto>>({ it.tickets().map { r -> r.tickets } }, repository) {
    fun reply(id: String, message: String) = act { repository.replyTicket(id, message) }
}

@HiltViewModel
class AuditViewModel @Inject constructor(repository: AdminRepository) :
    QueueViewModel<List<com.waslayn.admin.data.AuditDto>>({ it.audit().map { r -> r.audit } }, repository)
