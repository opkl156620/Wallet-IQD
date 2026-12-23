package com.waslayn.wallet.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waslayn.wallet.data.ActivationStatusResponse
import com.waslayn.wallet.data.KycStatusResponse
import com.waslayn.wallet.data.WalletRepository
import com.waslayn.wallet.domain.WalletFormat
import com.waslayn.wallet.ui.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class KycViewModel @Inject constructor(
    private val repository: WalletRepository,
) : ViewModel() {

    private val _status = MutableStateFlow<UiState<KycStatusResponse>>(UiState.Loading)
    val status: StateFlow<UiState<KycStatusResponse>> = _status.asStateFlow()

    private val _uploaded = MutableStateFlow<Map<String, Boolean>>(
        mapOf("id_front" to false, "id_back" to false, "selfie" to false),
    )
    val uploaded: StateFlow<Map<String, Boolean>> = _uploaded.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _submitted = MutableStateFlow(false)
    val submitted: StateFlow<Boolean> = _submitted.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            _status.value = UiState.Loading
            repository.kycStatus().fold(
                onSuccess = { _status.value = UiState.Success(it) },
                onFailure = { _status.value = UiState.Error(it.message ?: "error") },
            )
        }
    }

    fun upload(kind: String, uri: Uri) {
        _busy.value = true; _error.value = null
        viewModelScope.launch {
            repository.uploadKyc(kind, uri).fold(
                onSuccess = {
                    _uploaded.value = _uploaded.value + (kind to true)
                },
                onFailure = { _error.value = it.message ?: "network" },
            )
            _busy.value = false
        }
    }

    fun submit() {
        _busy.value = true; _error.value = null
        viewModelScope.launch {
            repository.submitKyc().fold(
                onSuccess = { _submitted.value = true; refresh() },
                onFailure = { _error.value = it.message ?: "network" },
            )
            _busy.value = false
        }
    }

    val allUploaded: Boolean get() = _uploaded.value.values.all { it }
}

@HiltViewModel
class ActivationViewModel @Inject constructor(
    private val repository: WalletRepository,
) : ViewModel() {

    private val _status = MutableStateFlow<UiState<ActivationStatusResponse>>(UiState.Loading)
    val status: StateFlow<UiState<ActivationStatusResponse>> = _status.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _pinSet = MutableStateFlow(false)
    val pinSet: StateFlow<Boolean> = _pinSet.asStateFlow()

    private val _completed = MutableStateFlow(false)
    val completed: StateFlow<Boolean> = _completed.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            repository.activationStatus().fold(
                onSuccess = { _status.value = UiState.Success(it) },
                onFailure = { _status.value = UiState.Error(it.message ?: "error") },
            )
        }
    }

    fun setPin(pin: String) {
        if (!WalletFormat.isValidPin(pin)) { _error.value = "pin_invalid"; return }
        _busy.value = true; _error.value = null
        viewModelScope.launch {
            repository.setPin(pin).fold(
                onSuccess = { _pinSet.value = true },
                onFailure = { _error.value = it.message ?: "network" },
            )
            _busy.value = false
        }
    }

    fun complete(deviceId: String, biometricEnabled: Boolean) {
        _busy.value = true; _error.value = null
        viewModelScope.launch {
            repository.completeActivation(deviceId, biometricEnabled).fold(
                onSuccess = { _completed.value = true },
                onFailure = { _error.value = it.message ?: "network" },
            )
            _busy.value = false
        }
    }
}
