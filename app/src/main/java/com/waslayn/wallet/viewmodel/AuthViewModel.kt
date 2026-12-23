package com.waslayn.wallet.viewmodel

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/**
 * Sign-in / create-account simulation. Passwords are validated in memory only:
 * never stored, never logged, never sent. The pending profile issues no
 * wallet number and cannot reach the five stations.
 */
@HiltViewModel
class AuthViewModel @Inject constructor() : ViewModel() {

    data class SignInUiState(
        val email: String = "",
        val password: String = "",
        val emailError: String? = null, // resource-key style token, resolved in UI
        val passwordError: String? = null,
        val signedIn: Boolean = false,
    )

    data class CreateUiState(
        val name: String = "",
        val email: String = "",
        val password: String = "",
        val confirm: String = "",
        val nameError: String? = null,
        val emailError: String? = null,
        val passwordError: String? = null,
        val confirmError: String? = null,
        val submitted: Boolean = false,
    )

    private val _signIn = MutableStateFlow(SignInUiState())
    val signIn: StateFlow<SignInUiState> = _signIn.asStateFlow()

    private val _create = MutableStateFlow(CreateUiState())
    val create: StateFlow<CreateUiState> = _create.asStateFlow()

    fun onSignInEmail(value: String) {
        _signIn.value = _signIn.value.copy(email = value, emailError = null)
    }

    fun onSignInPassword(value: String) {
        _signIn.value = _signIn.value.copy(password = value, passwordError = null)
    }

    fun submitSignIn() {
        val s = _signIn.value
        val emailError = when {
            s.email.isBlank() -> "sign_in_email_required"
            !isTestEmail(s.email) -> "sign_in_invalid_domain"
            else -> null
        }
        val passwordError = if (s.password.isEmpty()) "sign_in_password_required" else null
        _signIn.value = s.copy(emailError = emailError, passwordError = passwordError)
        if (emailError == null && passwordError == null) {
            // Password is dropped immediately after the check.
            _signIn.value = _signIn.value.copy(password = "", signedIn = true)
        }
    }

    fun onCreateName(value: String) {
        _create.value = _create.value.copy(name = value, nameError = null)
    }

    fun onCreateEmail(value: String) {
        _create.value = _create.value.copy(email = value, emailError = null)
    }

    fun onCreatePassword(value: String) {
        _create.value = _create.value.copy(password = value, passwordError = null)
    }

    fun onCreateConfirm(value: String) {
        _create.value = _create.value.copy(confirm = value, confirmError = null)
    }

    fun submitCreate() {
        val c = _create.value
        val nameError = if (c.name.isBlank()) "validation_name" else null
        val emailError = if (!isTestEmail(c.email)) "validation_email" else null
        val passwordError = if (c.password.length < 4) "validation_password" else null
        val confirmError = when {
            c.confirm.isBlank() -> "validation_confirm"
            c.password != c.confirm -> "validation_mismatch"
            else -> null
        }
        _create.value = c.copy(
            nameError = nameError,
            emailError = emailError,
            passwordError = passwordError,
            confirmError = confirmError,
        )
        if (nameError == null && emailError == null && passwordError == null && confirmError == null) {
            // Passwords are discarded; the pending profile is a local simulation only.
            _create.value = _create.value.copy(password = "", confirm = "", submitted = true)
        }
    }

    fun resetSignIn() {
        _signIn.value = SignInUiState()
    }

    fun resetCreate() {
        _create.value = CreateUiState()
    }

    companion object {
        fun isTestEmail(email: String): Boolean {
            val e = email.trim().lowercase()
            return e.endsWith("@example.invalid") && e.indexOf('@') > 0
        }
    }
}
