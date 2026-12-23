package com.waslayn.admin.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waslayn.admin.data.AdminRepository
import com.waslayn.admin.data.AdminSessionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Success<T>(val value: T) : LoadState<T>
    data class Error(val message: String) : LoadState<Nothing>
}

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val repository: AdminRepository,
    val sessionStore: AdminSessionStore,
) : ViewModel() {

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    private val _loggedIn = MutableStateFlow(false)
    val loggedIn: StateFlow<Boolean> = _loggedIn.asStateFlow()
    private val _mfaEnrolled = MutableStateFlow<Boolean?>(null)
    val mfaEnrolled: StateFlow<Boolean?> = _mfaEnrolled.asStateFlow()

    fun login(email: String, password: String, totpCode: String?) {
        _busy.value = true; _error.value = null
        viewModelScope.launch {
            repository.login(email, password, totpCode).fold(
                onSuccess = {
                    repository.saveToken(it.access_token)
                    _mfaEnrolled.value = it.mfa_enrolled
                    _loggedIn.value = true
                },
                onFailure = { _error.value = it.message ?: "error" },
            )
            _busy.value = false
        }
    }

    fun reset() {
        _loggedIn.value = false
        _mfaEnrolled.value = null
        _error.value = null
    }
}

@HiltViewModel
class EnrollViewModel @Inject constructor(
    private val repository: AdminRepository,
) : ViewModel() {

    private val _secret = MutableStateFlow<String?>(null)
    val secret: StateFlow<String?> = _secret.asStateFlow()
    private val _otpauthUri = MutableStateFlow<String?>(null)
    val otpauthUri: StateFlow<String?> = _otpauthUri.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    private val _done = MutableStateFlow(false)
    val done: StateFlow<Boolean> = _done.asStateFlow()

    init { start() }

    fun start() {
        _busy.value = true; _error.value = null
        viewModelScope.launch {
            repository.enroll().fold(
                onSuccess = {
                    _secret.value = it.secret
                    _otpauthUri.value = it.otpauth_uri
                },
                onFailure = { _error.value = it.message ?: "error" },
            )
            _busy.value = false
        }
    }

    fun confirm(code: String) {
        _busy.value = true; _error.value = null
        viewModelScope.launch {
            repository.enrollConfirm(code).fold(
                onSuccess = { _done.value = true },
                onFailure = { _error.value = it.message ?: "error" },
            )
            _busy.value = false
        }
    }
}

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val repository: AdminRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<LoadState<com.waslayn.admin.data.DashboardResponse>>(LoadState.Loading)
    val state: StateFlow<LoadState<com.waslayn.admin.data.DashboardResponse>> = _state.asStateFlow()

    private val _recon = MutableStateFlow<LoadState<com.waslayn.admin.data.ReconciliationResponse>>(LoadState.Loading)
    val recon: StateFlow<LoadState<com.waslayn.admin.data.ReconciliationResponse>> = _recon.asStateFlow()

    init { refresh() }

    fun refresh() = viewModelScope.launch {
        repository.dashboard().fold(
            onSuccess = { _state.value = LoadState.Success(it) },
            onFailure = { _state.value = LoadState.Error(it.message ?: "error") },
        )
        repository.reconciliation().fold(
            onSuccess = { _recon.value = LoadState.Success(it) },
            onFailure = { _recon.value = LoadState.Error(it.message ?: "error") },
        )
    }

    fun logout() = viewModelScope.launch { repository.logout(); repository.clearToken() }
}
