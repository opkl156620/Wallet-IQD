package com.waslayn.wallet.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.waslayn.wallet.R
import com.waslayn.wallet.ui.components.GlassCard
import com.waslayn.wallet.ui.components.PrimaryButton
import com.waslayn.wallet.ui.components.ScreenHeader
import com.waslayn.wallet.ui.components.SecondaryButton
import com.waslayn.wallet.ui.components.SimulationBanner
import com.waslayn.wallet.ui.components.WaslaynTextField
import com.waslayn.wallet.viewmodel.AuthViewModel

@Composable
fun SignInScreen(
    onBack: () -> Unit,
    onSignedIn: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val state by viewModel.signIn.collectAsStateWithLifecycle()

    LaunchedEffect(state.signedIn) {
        if (state.signedIn) {
            viewModel.resetSignIn()
            onSignedIn()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
    ) {
        ScreenHeader(title = stringResource(R.string.sign_in_title), onBack = onBack)
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.sign_in_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        WaslaynTextField(
            value = state.email,
            onValueChange = viewModel::onSignInEmail,
            label = stringResource(R.string.email),
            keyboardType = KeyboardType.Email,
            ltr = true,
            supportingText = if (state.emailError == null) stringResource(R.string.sign_in_test_hint) else null,
            error = state.emailError?.let { resFor(it) },
        )
        Spacer(Modifier.height(16.dp))
        WaslaynTextField(
            value = state.password,
            onValueChange = viewModel::onSignInPassword,
            label = stringResource(R.string.password),
            isPassword = true,
            keyboardType = KeyboardType.Password,
            ltr = true,
            error = state.passwordError?.let { resFor(it) },
        )
        Spacer(Modifier.height(28.dp))
        PrimaryButton(text = stringResource(R.string.sign_in_button), onClick = viewModel::submitSignIn)
    }
}

@Composable
fun CreateAccountScreen(
    onBack: () -> Unit,
    onSubmitted: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val state by viewModel.create.collectAsStateWithLifecycle()

    LaunchedEffect(state.submitted) {
        if (state.submitted) {
            viewModel.resetCreate()
            onSubmitted()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
    ) {
        ScreenHeader(title = stringResource(R.string.create_title), onBack = onBack)
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.create_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        WaslaynTextField(
            value = state.name,
            onValueChange = viewModel::onCreateName,
            label = stringResource(R.string.full_name),
            error = state.nameError?.let { resFor(it) },
        )
        Spacer(Modifier.height(16.dp))
        WaslaynTextField(
            value = state.email,
            onValueChange = viewModel::onCreateEmail,
            label = stringResource(R.string.email),
            keyboardType = KeyboardType.Email,
            ltr = true,
            error = state.emailError?.let { resFor(it) },
        )
        Spacer(Modifier.height(16.dp))
        WaslaynTextField(
            value = state.password,
            onValueChange = viewModel::onCreatePassword,
            label = stringResource(R.string.password),
            isPassword = true,
            keyboardType = KeyboardType.Password,
            ltr = true,
            error = state.passwordError?.let { resFor(it) },
        )
        Spacer(Modifier.height(16.dp))
        WaslaynTextField(
            value = state.confirm,
            onValueChange = viewModel::onCreateConfirm,
            label = stringResource(R.string.confirm_password),
            isPassword = true,
            keyboardType = KeyboardType.Password,
            ltr = true,
            error = state.confirmError?.let { resFor(it) },
        )
        Spacer(Modifier.height(28.dp))
        PrimaryButton(text = stringResource(R.string.create_button), onClick = viewModel::submitCreate)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PendingKycScreen(
    onExit: () -> Unit,
) {
    var showSupport by remember { mutableStateOf(false) }
    BackHandler(onBack = onExit)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.Top,
    ) {
        Text(
            text = stringResource(R.string.pending_title),
            style = MaterialTheme.typography.headlineLarge,
        )
        Spacer(Modifier.height(20.dp))
        GlassCard {
            RowItem(stringResource(R.string.pending_request), "DEMO-KYC-001")
            Spacer(Modifier.height(12.dp))
            RowItem(stringResource(R.string.pending_date), "23-12-2026")
            Spacer(Modifier.height(12.dp))
            RowItem(stringResource(R.string.pending_status), stringResource(R.string.pending_status))
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.pending_no_wallet),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(16.dp))
        SimulationBanner()
        Text(
            text = stringResource(R.string.pending_simulation_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp),
        )
        Spacer(Modifier.height(28.dp))
        PrimaryButton(text = stringResource(R.string.pending_support), onClick = { showSupport = true })
        Spacer(Modifier.height(12.dp))
        SecondaryButton(text = stringResource(R.string.pending_exit), onClick = onExit)
    }

    if (showSupport) {
        ModalBottomSheet(onDismissRequest = { showSupport = false }) {
            Column(Modifier.padding(24.dp)) {
                Text(
                    text = stringResource(R.string.support_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(Modifier.height(12.dp))
                Text(text = stringResource(R.string.support_reply), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.support_reply_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(20.dp))
                PrimaryButton(text = stringResource(R.string.close), onClick = { showSupport = false })
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun TestProfileScreen(
    onExit: () -> Unit,
) {
    BackHandler(onBack = onExit)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
    ) {
        Text(
            text = stringResource(R.string.test_profile_title),
            style = MaterialTheme.typography.headlineLarge,
        )
        Spacer(Modifier.height(20.dp))
        GlassCard {
            Text(
                text = stringResource(R.string.test_profile_limited),
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.test_profile_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(16.dp))
        SimulationBanner()
        Spacer(Modifier.height(28.dp))
        PrimaryButton(text = stringResource(R.string.exit_to_welcome), onClick = onExit)
    }
}

@Composable
private fun RowItem(label: String, value: String) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge)
    }
}

/** Maps AuthViewModel error tokens to localized strings. */
@Composable
private fun resFor(token: String): String = when (token) {
    "sign_in_email_required" -> stringResource(R.string.sign_in_email_required)
    "sign_in_invalid_domain" -> stringResource(R.string.sign_in_invalid_domain)
    "sign_in_password_required" -> stringResource(R.string.sign_in_password_required)
    "validation_name" -> stringResource(R.string.validation_name)
    "validation_email" -> stringResource(R.string.validation_email)
    "validation_password" -> stringResource(R.string.validation_password)
    "validation_confirm" -> stringResource(R.string.validation_confirm)
    "validation_mismatch" -> stringResource(R.string.validation_mismatch)
    else -> token
}
