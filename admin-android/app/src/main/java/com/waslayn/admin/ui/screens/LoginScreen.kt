package com.waslayn.admin.ui.screens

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.waslayn.admin.ui.components.AdminTextField
import com.waslayn.admin.ui.components.GlassCard
import com.waslayn.admin.ui.components.PrimaryButton
import com.waslayn.admin.viewmodel.LoginViewModel

@Composable
fun LoginScreen(
    onLoggedIn: (Boolean) -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var totp by remember { mutableStateOf("") }
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val loggedIn by viewModel.loggedIn.collectAsStateWithLifecycle()
    val mfaEnrolled by viewModel.mfaEnrolled.collectAsStateWithLifecycle()

    LaunchedEffect(loggedIn) {
        if (loggedIn) {
            onLoggedIn(mfaEnrolled == true)
            viewModel.reset()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
    ) {
        Text(
            text = "وصلين — لوحة الإدارة",
            style = MaterialTheme.typography.displayLarge,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "مالك فقط. يتطلب كلمة مرور + رمز تحقق TOTP بعد التفعيل.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        GlassCard {
            AdminTextField(
                value = email,
                onValueChange = { email = it },
                label = "البريد الإلكتروني",
                keyboardType = KeyboardType.Email,
                ltr = true,
            )
            Spacer(Modifier.height(12.dp))
            AdminTextField(
                value = password,
                onValueChange = { password = it },
                label = "كلمة المرور",
                isPassword = true,
                keyboardType = KeyboardType.Password,
                ltr = true,
            )
            Spacer(Modifier.height(12.dp))
            AdminTextField(
                value = totp,
                onValueChange = { totp = it.filter { c -> c.isDigit() }.take(6) },
                label = "رمز TOTP (عند تفعيله)",
                keyboardType = KeyboardType.NumberPassword,
                ltr = true,
            )
            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = error ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                text = "دخول",
                onClick = { viewModel.login(email, password, totp.ifBlank { null }) },
                enabled = email.isNotBlank() && password.length >= 8,
                loading = busy,
            )
        }
    }
}
