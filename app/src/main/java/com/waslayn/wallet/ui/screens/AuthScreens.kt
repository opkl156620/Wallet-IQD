package com.waslayn.wallet.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.waslayn.wallet.ui.components.GlassCard
import com.waslayn.wallet.ui.components.PrimaryButton
import com.waslayn.wallet.ui.components.ScreenHeader
import com.waslayn.wallet.ui.components.SecondaryButton
import com.waslayn.wallet.ui.components.WaslaynTextField
import com.waslayn.wallet.ui.rememberL
import com.waslayn.wallet.viewmodel.AuthUiState
import com.waslayn.wallet.viewmodel.AuthViewModel

@Composable
fun SignInScreen(
    onBack: () -> Unit,
    onSuccess: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = (state as? AuthUiState.Error)?.message

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = rememberL("تسجيل الدخول", "Sign in"), onBack = onBack)
        Spacer(Modifier.height(16.dp))
        GlassCard {
            Text(
                rememberL("مرحباً بعودتك", "Welcome back"),
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(16.dp))
            WaslaynTextField(
                value = email,
                onValueChange = { email = it },
                label = rememberL("البريد الإلكتروني", "Email"),
                keyboardType = KeyboardType.Email,
                ltr = true,
                imeAction = ImeAction.Next,
            )
            Spacer(Modifier.height(12.dp))
            WaslaynTextField(
                value = password,
                onValueChange = { password = it },
                label = rememberL("كلمة المرور", "Password"),
                isPassword = true,
                ltr = true,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            )
            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = authErrorText(error),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                text = rememberL("دخول", "Sign in"),
                onClick = { viewModel.signIn(email, password) },
                loading = state is AuthUiState.Loading,
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            rememberL(
                "إذا لم تصلك رسالة التأكيد، تحقق من صندوق البريد غير الهام.",
                "If the confirmation email is missing, check your spam folder.",
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (state is AuthUiState.Success) {
        onSuccess()
        viewModel.reset()
    }
}

@Composable
fun CreateAccountScreen(
    onBack: () -> Unit,
    onSuccess: () -> Unit,
    onEmailConfirmationRequired: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error = (state as? AuthUiState.Error)?.message

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Top,
    ) {
        ScreenHeader(title = rememberL("إنشاء حساب", "Create account"), onBack = onBack)
        Spacer(Modifier.height(16.dp))
        GlassCard {
            Text(
                rememberL("أنشئ حسابك", "Create your account"),
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(16.dp))
            WaslaynTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = rememberL("الاسم الكامل", "Full name"),
            )
            Spacer(Modifier.height(12.dp))
            WaslaynTextField(
                value = email,
                onValueChange = { email = it },
                label = rememberL("البريد الإلكتروني", "Email"),
                keyboardType = KeyboardType.Email,
                ltr = true,
            )
            Spacer(Modifier.height(12.dp))
            WaslaynTextField(
                value = password,
                onValueChange = { password = it },
                label = rememberL("كلمة المرور", "Password"),
                isPassword = true,
                ltr = true,
                keyboardType = KeyboardType.Password,
            )
            Spacer(Modifier.height(12.dp))
            WaslaynTextField(
                value = confirm,
                onValueChange = { confirm = it },
                label = rememberL("تأكيد كلمة المرور", "Confirm password"),
                isPassword = true,
                ltr = true,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            )
            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = authErrorText(error),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                text = rememberL("إنشاء الحساب", "Create account"),
                onClick = { viewModel.signUp(email, password, confirm, fullName) },
                loading = state is AuthUiState.Loading,
            )
        }
        Spacer(Modifier.height(16.dp))
        SecondaryButton(
            text = rememberL("لدي حساب بالفعل", "I already have an account"),
            onClick = onBack,
        )
    }
    val success = state as? AuthUiState.Success
    if (success != null) {
        if (success.needsEmailConfirmation) onEmailConfirmationRequired() else onSuccess()
        viewModel.reset()
    }
}

@Composable
private fun authErrorText(code: String): String = when (code) {
    "invalid_email" -> rememberL("أدخل بريداً إلكترونياً صحيحاً", "Enter a valid email address")
    "password_short" -> rememberL("كلمة المرور يجب أن تكون 8 أحرف على الأقل", "Password must be at least 8 characters")
    "password_mismatch" -> rememberL("كلمتا المرور غير متطابقتين", "Passwords do not match")
    "name_required" -> rememberL("الاسم الكامل مطلوب", "Full name is required")
    "email_not_confirmed" -> rememberL("لم يتم تأكيد البريد بعد. تحقق من بريدك الإلكتروني.", "Email not confirmed yet. Check your inbox.")
    "network" -> rememberL("تعذّر الاتصال بالخادم. حاول مرة أخرى.", "Could not reach the server. Try again.")
    else -> rememberL("حدث خطأ. حاول مرة أخرى.", "Something went wrong. Try again.")
}
