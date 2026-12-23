package com.waslayn.wallet.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waslayn.wallet.data.SimRepository
import com.waslayn.wallet.domain.DEMO_RECIPIENTS
import com.waslayn.wallet.domain.DemoRecipient
import com.waslayn.wallet.domain.SimState
import com.waslayn.wallet.domain.TransferEngine
import com.waslayn.wallet.domain.TransferIntent
import com.waslayn.wallet.domain.TransferResult
import com.waslayn.wallet.domain.knownRecipientDigits
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class SendUiState(
    val recipientDigits: String = "",
    val recipientError: String? = null,
    val amountDigits: String = "",
    val amountError: String? = null,
    val intent: TransferIntent? = null,
    val remainingMs: Long = TransferEngine.INTENT_TTL_MS,
    val expired: Boolean = false,
    val code: String = "",
    val codeError: Boolean = false,
    val processing: Boolean = false,
    val result: TransferResult? = null,
    val verifying: Boolean = false,
)

@HiltViewModel
class SendViewModel @Inject constructor(
    private val simRepository: SimRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SendUiState())
    val state: StateFlow<SendUiState> = _state.asStateFlow()
    private var confirmJob: Job? = null

    fun recipient(): DemoRecipient? =
        DEMO_RECIPIENTS.firstOrNull { it.walletDigits == _state.value.recipientDigits }

    fun onRecipientChange(value: String) {
        // Keep digits only, preserve leading zeros, cap at 16 digits.
        _state.value = _state.value.copy(
            recipientDigits = TransferEngine.digitsOnly(value).take(12),
            recipientError = null,
        )
    }

    fun useSampleRecipient() {
        _state.value = _state.value.copy(
            recipientDigits = DEMO_RECIPIENTS.first().walletDigits,
            recipientError = null,
        )
    }

    fun submitRecipient(): Boolean {
        val digits = _state.value.recipientDigits
        // Recipient-only gate: the amount is checked on the next screen, so
        // availability must not leak into this step.
        val reason = when {
            digits.isEmpty() -> TransferEngine.ValidationReason.Empty
            digits.length > 12 -> TransferEngine.ValidationReason.NumberTooLong
            !TransferEngine.isValidWalletFormat(digits) -> TransferEngine.ValidationReason.InvalidNumber
            digits == TransferEngine.DEMO_WALLET_DIGITS -> TransferEngine.ValidationReason.SelfTransfer
            digits !in knownRecipientDigits() -> TransferEngine.ValidationReason.UnknownRecipient
            else -> null
        }
        if (reason != null) {
            _state.value = _state.value.copy(recipientError = reason.name)
            return false
        }
        _state.value = _state.value.copy(recipientError = null)
        return true
    }

    fun onAmountDigit(digit: String) {
        val current = _state.value.amountDigits
        if (current.length >= 15) return
        // Avoid silently growing a leading-zero-only amount; keep the raw digits.
        _state.value = _state.value.copy(amountDigits = current + digit, amountError = null)
    }

    fun onAmountDelete() {
        _state.value = _state.value.copy(
            amountDigits = _state.value.amountDigits.dropLast(1),
            amountError = null,
        )
    }

    fun submitAmount(): Boolean {
        val s = _state.value
        val validation = TransferEngine.validate(
            recipientDigits = s.recipientDigits,
            amountDigits = s.amountDigits,
            available = simRepository.current().available,
            knownRecipients = knownRecipientDigits(),
        )
        when (validation) {
            TransferEngine.Validation.Ok -> {
                val amount = TransferEngine.parseAmount(s.amountDigits) ?: 0L
                val now = System.currentTimeMillis()
                val id = UUID.randomUUID().toString()
                val intent = TransferIntent(
                    id = id,
                    recipientDigits = s.recipientDigits,
                    amount = amount,
                    fee = TransferEngine.DEMO_FEE,
                    createdAtMillis = now,
                    idempotencyKey = TransferEngine.idempotencyKey(s.recipientDigits, amount, id),
                    reference = "DEMO-${id.take(8).uppercase()}",
                )
                simRepository.saveIntent(intent)
                _state.value = s.copy(
                    amountError = null,
                    intent = intent,
                    remainingMs = TransferEngine.INTENT_TTL_MS,
                    expired = false,
                    result = null,
                )
                return true
            }
            is TransferEngine.Validation.Invalid -> {
                _state.value = s.copy(amountError = validation.reason.name)
                return false
            }
        }
    }

    /** Called on a 500ms ticker while a review is shown. */
    fun tick() {
        val intent = _state.value.intent ?: return
        val remaining = TransferEngine.remainingMillis(intent.createdAtMillis, System.currentTimeMillis())
        _state.value = _state.value.copy(
            remainingMs = remaining,
            expired = !TransferEngine.isIntentValid(intent.createdAtMillis, System.currentTimeMillis()),
        )
    }

    fun onCodeChange(value: String) {
        _state.value = _state.value.copy(
            code = TransferEngine.digitsOnly(value).take(6),
            codeError = false,
        )
    }

    fun confirm() {
        val s = _state.value
        if (s.processing || s.intent == null) return
        if (s.code.length != 6) {
            _state.value = s.copy(codeError = true)
            return
        }
        val intent = s.intent
        if (!TransferEngine.isIntentValid(intent.createdAtMillis, System.currentTimeMillis())) {
            val failed = simRepository.failIntent(intent, TransferEngine.ValidationReason.Expired)
            _state.value = s.copy(expired = true, remainingMs = 0L, result = failed, processing = false)
            return
        }
        // Re-validate against the live available balance before executing.
        val validation = TransferEngine.validate(
            recipientDigits = intent.recipientDigits,
            amountDigits = intent.amount.toString(),
            available = simRepository.current().available,
            knownRecipients = knownRecipientDigits(),
        )
        if (validation is TransferEngine.Validation.Invalid) {
            val failed = simRepository.failIntent(intent, validation.reason)
            _state.value = s.copy(result = failed, processing = false)
            return
        }
        if (confirmJob?.isActive == true) return
        confirmJob = viewModelScope.launch {
            _state.value = _state.value.copy(processing = true)
            simRepository.markExecuting(intent.id)
            delay(700) // simulated local processing; outcome is persisted exactly once
            val result = simRepository.completeTransfer(intent, System.currentTimeMillis())
            _state.value = _state.value.copy(processing = false, result = result)
        }
    }

    /** Recovers an EXECUTING intent after process death: check the same intent, never re-send. */
    fun verifyPending() {
        val pending = simRepository.current().pendingIntent ?: return
        _state.value = _state.value.copy(verifying = true)
        when (pending.status) {
            com.waslayn.wallet.domain.TransferIntentStatus.EXECUTING -> {
                val result = simRepository.completeTransfer(pending, System.currentTimeMillis())
                _state.value = _state.value.copy(
                    intent = pending,
                    verifying = false,
                    result = result,
                )
            }
            com.waslayn.wallet.domain.TransferIntentStatus.CREATED -> {
                if (TransferEngine.isIntentValid(pending.createdAtMillis, System.currentTimeMillis())) {
                    _state.value = _state.value.copy(
                        intent = pending,
                        verifying = false,
                        recipientDigits = pending.recipientDigits,
                        amountDigits = pending.amount.toString(),
                    )
                } else {
                    val failed = simRepository.failIntent(pending, TransferEngine.ValidationReason.Expired)
                    _state.value = _state.value.copy(intent = pending, verifying = false, result = failed)
                }
            }
            else -> {
                simRepository.current().lastResult?.let { result ->
                    _state.value = _state.value.copy(intent = pending, verifying = false, result = result)
                }
            }
        }
    }

    /** Called when leaving the result screen: balances persist, the intent is closed. */
    fun finishResult() {
        simRepository.clearPendingIntent()
        _state.value = SendUiState()
    }

    fun resetForNewSend() {
        if (simRepository.current().pendingIntent?.status ==
            com.waslayn.wallet.domain.TransferIntentStatus.COMPLETED
        ) {
            simRepository.clearPendingIntent()
        }
        _state.value = SendUiState()
    }

    fun currentSim(): SimState = simRepository.current()
}
