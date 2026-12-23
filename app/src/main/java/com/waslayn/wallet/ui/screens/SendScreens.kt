package com.waslayn.wallet.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Error
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.waslayn.wallet.R
import com.waslayn.wallet.data.SettingsStore
import com.waslayn.wallet.domain.TransferEngine
import com.waslayn.wallet.domain.TransferResult
import com.waslayn.wallet.ui.components.AmountKeypad
import com.waslayn.wallet.ui.components.GlassCard
import com.waslayn.wallet.ui.components.PrimaryButton
import com.waslayn.wallet.ui.components.ScreenHeader
import com.waslayn.wallet.ui.components.SecondaryButton
import com.waslayn.wallet.ui.components.SimulationBanner
import com.waslayn.wallet.ui.components.WaslaynTextField
import com.waslayn.wallet.viewmodel.SendViewModel
import kotlinx.coroutines.delay

@Composable
fun reasonString(reason: String?): String? {
    if (reason == null) return null
    return when (reason) {
        "Empty" -> stringResource(R.string.error_empty)
        "Zero" -> stringResource(R.string.error_zero)
        "NonInteger" -> stringResource(R.string.error_decimal)
        "Overflow" -> stringResource(R.string.error_amount_overflow)
        "ExceedsAvailable" -> stringResource(R.string.error_exceeds)
        "SelfTransfer" -> stringResource(R.string.error_self)
        "UnknownRecipient" -> stringResource(R.string.error_unknown_recipient)
        "InvalidNumber" -> stringResource(R.string.error_invalid_number)
        "NumberTooLong" -> stringResource(R.string.error_number_too_long)
        "Expired" -> stringResource(R.string.intent_expired_msg)
        else -> reason
    }
}

@Composable
fun RecipientScreen(
    onBack: () -> Unit,
    onContinue: () -> Unit,
    viewModel: SendViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = stringResource(R.string.send_recipient_title), onBack = onBack)
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.send_recipient_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        WaslaynTextField(
            value = TransferEngine.formatWalletNumber(state.recipientDigits),
            onValueChange = viewModel::onRecipientChange,
            label = stringResource(R.string.recipient_number),
            keyboardType = KeyboardType.Number,
            ltr = true,
            error = reasonString(state.recipientError),
        )
        Spacer(Modifier.height(16.dp))
        SecondaryButton(
            text = stringResource(R.string.use_sample_recipient),
            onClick = viewModel::useSampleRecipient,
        )
        Spacer(Modifier.height(28.dp))
        PrimaryButton(
            text = stringResource(R.string.continue_action),
            onClick = { if (viewModel.submitRecipient()) onContinue() },
        )
    }
}

@Composable
fun AmountScreen(
    settingsStore: SettingsStore,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    viewModel: SendViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    val amount = TransferEngine.parseAmount(state.amountDigits) ?: 0L
    val available = viewModel.currentSim().available

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = stringResource(R.string.amount_title), onBack = onBack)
        Spacer(Modifier.height(24.dp))
        GlassCard {
            Text(
                text = stringResource(R.string.amount_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (state.amountDigits.isEmpty()) "0"
                else TransferEngine.formatIqd(amount),
                style = MaterialTheme.typography.displayLarge,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "${stringResource(R.string.available)}: " +
                    if (settings.hideBalance) "••••••" else TransferEngine.formatIqd(available),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.amountError != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = reasonString(state.amountError) ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.amount_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        AmountKeypad(
            onDigit = viewModel::onAmountDigit,
            onDelete = viewModel::onAmountDelete,
        )
        Spacer(Modifier.height(20.dp))
        PrimaryButton(
            text = stringResource(R.string.confirm_amount),
            onClick = { if (viewModel.submitAmount()) onContinue() },
        )
    }
}

@Composable
private fun useCountdownTick(viewModel: SendViewModel) {
    LaunchedEffect(viewModel) {
        while (true) {
            viewModel.tick()
            delay(500)
        }
    }
}

@Composable
fun ReviewRecipientScreen(
    settingsStore: SettingsStore,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onEdit: () -> Unit,
    viewModel: SendViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    useCountdownTick(viewModel)
    val intent = state.intent
    val recipient = viewModel.recipient()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = stringResource(R.string.review_recipient_title), onBack = onBack)
        Spacer(Modifier.height(16.dp))
        SimulationBanner()
        Spacer(Modifier.height(16.dp))
        if (state.expired) {
            ExpiredCard(onRestart = onEdit)
        } else if (intent != null) {
            GlassCard {
                ReviewRow(stringResource(R.string.recipient_label), recipient?.displayName(settings.language) ?: "—")
                Spacer(Modifier.height(12.dp))
                ReviewRow(stringResource(R.string.wallet_number), TransferEngine.formatWalletNumber(intent.recipientDigits), ltr = true)
                Spacer(Modifier.height(12.dp))
                ReviewRow(stringResource(R.string.amount), "${TransferEngine.formatIqd(intent.amount)} ${stringResource(R.string.iqd_unit)}")
                Spacer(Modifier.height(12.dp))
                ReviewRow(stringResource(R.string.fee), "${TransferEngine.formatIqd(intent.fee)} ${stringResource(R.string.iqd_unit)}")
                Spacer(Modifier.height(12.dp))
                ReviewRow(stringResource(R.string.total_due), "${TransferEngine.formatIqd(intent.amount + intent.fee)} ${stringResource(R.string.iqd_unit)}")
                Spacer(Modifier.height(12.dp))
                ReviewRow(
                    stringResource(R.string.expected_available),
                    "${TransferEngine.formatIqd(viewModel.currentSim().available - intent.amount - intent.fee)} ${stringResource(R.string.iqd_unit)}",
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.seconds_left, ((state.remainingMs + 999) / 1000).toInt()),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(24.dp))
            PrimaryButton(text = stringResource(R.string.continue_action), onClick = onContinue)
            Spacer(Modifier.height(12.dp))
            SecondaryButton(text = stringResource(R.string.edit_recipient), onClick = onEdit)
        }
    }
}

@Composable
fun ReviewTransferScreen(
    settingsStore: SettingsStore,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
    onEditAmount: () -> Unit,
    viewModel: SendViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    useCountdownTick(viewModel)
    val intent = state.intent
    val recipient = viewModel.recipient()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = stringResource(R.string.review_transfer_title), onBack = onBack)
        Spacer(Modifier.height(16.dp))
        SimulationBanner()
        Spacer(Modifier.height(16.dp))
        if (state.expired) {
            ExpiredCard(onRestart = onEditAmount)
        } else if (intent != null) {
            GlassCard {
                ReviewRow(stringResource(R.string.recipient_label), recipient?.shortName(settings.language) ?: "—")
                Spacer(Modifier.height(12.dp))
                ReviewRow(stringResource(R.string.wallet_number), TransferEngine.formatWalletNumber(intent.recipientDigits), ltr = true)
                Spacer(Modifier.height(12.dp))
                ReviewRow(stringResource(R.string.amount), "${TransferEngine.formatIqd(intent.amount)} ${stringResource(R.string.iqd_unit)}")
                Spacer(Modifier.height(12.dp))
                ReviewRow(stringResource(R.string.fee), "${TransferEngine.formatIqd(intent.fee)} ${stringResource(R.string.iqd_unit)}")
                Spacer(Modifier.height(12.dp))
                ReviewRow(stringResource(R.string.total_due), "${TransferEngine.formatIqd(intent.amount + intent.fee)} ${stringResource(R.string.iqd_unit)}")
                Spacer(Modifier.height(12.dp))
                ReviewRow(
                    stringResource(R.string.expected_available),
                    "${TransferEngine.formatIqd(viewModel.currentSim().available - intent.amount - intent.fee)} ${stringResource(R.string.iqd_unit)}",
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.seconds_left, ((state.remainingMs + 999) / 1000).toInt()),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(24.dp))
            PrimaryButton(text = stringResource(R.string.confirm_transfer), onClick = onConfirm)
            Spacer(Modifier.height(12.dp))
            SecondaryButton(text = stringResource(R.string.edit_amount), onClick = onEditAmount)
        }
    }
}

@Composable
fun ConfirmScreen(
    onBack: () -> Unit,
    onConfirmed: () -> Unit,
    viewModel: SendViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val intent = state.intent

    LaunchedEffect(state.result) {
        if (state.result != null) onConfirmed()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = stringResource(R.string.confirm_code_title), onBack = onBack)
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.confirm_code_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        if (intent != null) {
            GlassCard {
                ReviewRow(stringResource(R.string.recipient_label), TransferEngine.formatWalletNumber(intent.recipientDigits), ltr = true)
                Spacer(Modifier.height(12.dp))
                ReviewRow(stringResource(R.string.amount), "${TransferEngine.formatIqd(intent.amount)} ${stringResource(R.string.iqd_unit)}")
            }
        }
        Spacer(Modifier.height(20.dp))
        WaslaynTextField(
            value = state.code,
            onValueChange = viewModel::onCodeChange,
            label = stringResource(R.string.confirm_code_label),
            keyboardType = KeyboardType.NumberPassword,
            ltr = true,
            supportingText = if (!state.codeError) stringResource(R.string.confirm_code_hint) else null,
            error = if (state.codeError) stringResource(R.string.confirm_code_invalid) else null,
        )
        Spacer(Modifier.height(28.dp))
        PrimaryButton(
            text = stringResource(R.string.confirm_transfer),
            onClick = viewModel::confirm,
            loading = state.processing,
        )
        Spacer(Modifier.height(12.dp))
        SecondaryButton(text = stringResource(R.string.cancel), onClick = onBack)
    }
}

@Composable
fun TransferResultScreen(
    settingsStore: SettingsStore,
    onDone: () -> Unit,
    viewModel: SendViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    val result = state.result

    BackHandler(onBack = onDone)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (result == null) {
            Icon(Icons.Outlined.HourglassEmpty, contentDescription = null, modifier = Modifier.size(64.dp))
            Spacer(Modifier.height(16.dp))
            Text(text = stringResource(R.string.processing), style = MaterialTheme.typography.headlineMedium)
            return@Column
        }
        if (result.success) {
            Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.result_success),
                style = MaterialTheme.typography.headlineLarge,
            )
            Spacer(Modifier.height(20.dp))
            GlassCard {
                Text(text = stringResource(R.string.receipt_title), style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(12.dp))
                ReviewRow(stringResource(R.string.receipt_reference), result.reference ?: "—", ltr = true)
                Spacer(Modifier.height(10.dp))
                ReviewRow(
                    stringResource(R.string.receipt_recipient),
                    com.waslayn.wallet.domain.findRecipient(result.recipientDigits)?.displayName(settings.language)
                        ?: TransferEngine.formatWalletNumber(result.recipientDigits),
                )
                Spacer(Modifier.height(10.dp))
                ReviewRow(stringResource(R.string.receipt_amount), "${TransferEngine.formatIqd(result.amount)} ${stringResource(R.string.iqd_unit)}")
                Spacer(Modifier.height(10.dp))
                ReviewRow(stringResource(R.string.receipt_fee), "${TransferEngine.formatIqd(result.fee)} ${stringResource(R.string.iqd_unit)}")
                Spacer(Modifier.height(10.dp))
                ReviewRow(stringResource(R.string.receipt_total), "${TransferEngine.formatIqd(result.amount + result.fee)} ${stringResource(R.string.iqd_unit)}")
                Spacer(Modifier.height(10.dp))
                ReviewRow(stringResource(R.string.receipt_date), formatDate(result.createdAtMillis))
            }
            Spacer(Modifier.height(16.dp))
            // The simulation badge stays attached to every receipt and result.
            SimulationBanner()
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.receipt_simulation_badge),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Error,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(64.dp),
            )
            Spacer(Modifier.height(12.dp))
            val messageRes = when (result.reason) {
                com.waslayn.wallet.domain.TransferEngine.ValidationReason.Expired -> R.string.result_expired
                com.waslayn.wallet.domain.TransferEngine.ValidationReason.ExceedsAvailable -> R.string.result_insufficient
                com.waslayn.wallet.domain.TransferEngine.ValidationReason.UnknownRecipient -> R.string.result_unknown
                com.waslayn.wallet.domain.TransferEngine.ValidationReason.SelfTransfer -> R.string.result_self
                else -> R.string.result_invalid
            }
            Text(
                text = stringResource(messageRes),
                style = MaterialTheme.typography.headlineLarge,
            )
            Spacer(Modifier.height(16.dp))
            SimulationBanner()
        }
        Spacer(Modifier.height(28.dp))
        PrimaryButton(text = stringResource(R.string.done), onClick = onDone)
    }
}

@Composable
fun VerifyingScreen(
    onBack: () -> Unit,
    onVerified: () -> Unit,
    viewModel: SendViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.result) {
        if (state.result != null) onVerified()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Outlined.HourglassEmpty,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.verifying_title),
            style = MaterialTheme.typography.headlineLarge,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.verifying_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
        PrimaryButton(
            text = stringResource(R.string.verify_result),
            onClick = viewModel::verifyPending,
            loading = state.verifying,
        )
        Spacer(Modifier.height(12.dp))
        SecondaryButton(text = stringResource(R.string.back), onClick = onBack)
    }
}

@Composable
private fun ReviewRow(label: String, value: String, ltr: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (ltr) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides
                    androidx.compose.ui.unit.LayoutDirection.Ltr,
            ) {
                Text(text = value, style = MaterialTheme.typography.labelLarge)
            }
        } else {
            Text(text = value, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ExpiredCard(onRestart: () -> Unit) {
    GlassCard {
        Text(
            text = stringResource(R.string.result_expired),
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.intent_expired_msg),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        PrimaryButton(text = stringResource(R.string.continue_action), onClick = onRestart)
    }
}

