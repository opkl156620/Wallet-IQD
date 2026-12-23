package com.waslayn.wallet.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waslayn.wallet.data.IntentResponse
import com.waslayn.wallet.data.RecipientResolveResponse
import com.waslayn.wallet.data.WalletRepository
import com.waslayn.wallet.domain.WalletFormat
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/** Server-driven send flow: resolve -> intent (120s) -> PIN confirm -> result. */
@HiltViewModel
class SendViewModel @Inject constructor(
    private val repository: WalletRepository,
) : ViewModel() {

    sealed interface Stage {
        data object Recipient : Stage
        data class Resolved(val recipient: RecipientResolveResponse) : Stage
        data class Intent(val intent: IntentResponse, val createdAtMillis: Long) : Stage
        data class Done(val reference: String, val amount: Long, val fee: Long, val duplicate: Boolean) : Stage
    }

    private val _stage = MutableStateFlow<Stage>(Stage.Recipient)
    val stage: StateFlow<Stage> = _stage.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun resolve(digitsRaw: String) {
        val digits = WalletFormat.digitsOnly(digitsRaw)
        if (!WalletFormat.isValidWalletFormat(digits)) {
            _error.value = "invalid_number"; return
        }
        _busy.value = true; _error.value = null
        viewModelScope.launch {
            repository.resolveRecipient(WalletFormat.formatWalletNumber(digits)).fold(
                onSuccess = { resolved ->
                    if (resolved.found) _stage.value = Stage.Resolved(resolved)
                    else _error.value = "recipient_not_found"
                },
                onFailure = { _error.value = it.message ?: "network" },
            )
            _busy.value = false
        }
    }

    fun createIntent(recipientDigits: String, amount: Long) {
        _busy.value = true; _error.value = null
        viewModelScope.launch {
            repository.createIntent(recipientDigits, amount).fold(
                onSuccess = { intent ->
                    _stage.value = Stage.Intent(intent, System.currentTimeMillis())
                },
                onFailure = { _error.value = it.message ?: "network" },
            )
            _busy.value = false
        }
    }

    fun confirm(intentId: String, pin: String) {
        if (!WalletFormat.isValidPin(pin)) {
            _error.value = "pin_invalid"; return
        }
        _busy.value = true; _error.value = null
        viewModelScope.launch {
            repository.confirmTransfer(intentId, pin).fold(
                onSuccess = { result ->
                    val current = _stage.value as? Stage.Intent
                    _stage.value = Stage.Done(
                        reference = result.reference,
                        amount = current?.intent?.amount ?: 0,
                        fee = current?.intent?.fee ?: 0,
                        duplicate = result.duplicate,
                    )
                },
                onFailure = { _error.value = it.message ?: "network" },
            )
            _busy.value = false
        }
    }

    fun expireIntent() { _stage.value = Stage.Recipient }

    fun reset() {
        _stage.value = Stage.Recipient
        _error.value = null
        _busy.value = false
    }

    companion object {
        fun newIdempotencyKey(): String = "android:${UUID.randomUUID()}"
    }
}
