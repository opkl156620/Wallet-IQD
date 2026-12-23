package com.waslayn.wallet.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.waslayn.wallet.data.ApiException
import com.waslayn.wallet.data.SessionStore
import com.waslayn.wallet.data.WalletRepository
import com.waslayn.wallet.domain.WalletFormat
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface AuthUiState {
    data object Idle : AuthUiState
    data object Loading : AuthUiState
    data class Success(val needsEmailConfirmation: Boolean) : AuthUiState
    data class Error(val message: String) : AuthUiState
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val repository: WalletRepository,
    val sessionStore: SessionStore,
) : ViewModel() {

    private val _state = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun signIn(email: String, password: String) {
        if (!WalletFormat.isValidEmail(email)) {
            _state.value = AuthUiState.Error("invalid_email"); return
        }
        if (password.length < 8) {
            _state.value = AuthUiState.Error("password_short"); return
        }
        _state.value = AuthUiState.Loading
        viewModelScope.launch {
            repository.signIn(email.trim(), password).fold(
                onSuccess = { response ->
                    if (response.session == null) {
                        _state.value = AuthUiState.Error("email_not_confirmed")
                    } else {
                        repository.saveSession(response)
                        _state.value = AuthUiState.Success(false)
                    }
                },
                onFailure = { _state.value = AuthUiState.Error(mapError(it)) },
            )
        }
    }

    fun signUp(email: String, password: String, confirm: String, fullName: String) {
        when {
            fullName.isBlank() -> _state.value = AuthUiState.Error("name_required")
            !WalletFormat.isValidEmail(email) -> _state.value = AuthUiState.Error("invalid_email")
            password.length < 8 -> _state.value = AuthUiState.Error("password_short")
            password != confirm -> _state.value = AuthUiState.Error("password_mismatch")
            else -> doSignUp(email.trim(), password, fullName.trim())
        }
    }

    private fun doSignUp(email: String, password: String, fullName: String) {
        _state.value = AuthUiState.Loading
        viewModelScope.launch {
            repository.signUp(email, password, fullName).fold(
                onSuccess = { response ->
                    if (response.session != null) {
                        repository.saveSession(response)
                        _state.value = AuthUiState.Success(false)
                    } else {
                        _state.value = AuthUiState.Success(true)
                    }
                },
                onFailure = { _state.value = AuthUiState.Error(mapError(it)) },
            )
        }
    }

    fun reset() { _state.value = AuthUiState.Idle }

    private fun mapError(e: Throwable): String =
        if (e is ApiException) e.message ?: "error" else "network"
}
