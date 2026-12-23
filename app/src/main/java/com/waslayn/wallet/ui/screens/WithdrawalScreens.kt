package com.waslayn.wallet.ui.screens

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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.waslayn.wallet.domain.WalletFormat
import com.waslayn.wallet.ui.UiState
import com.waslayn.wallet.ui.components.AmountKeypad
import com.waslayn.wallet.ui.components.GlassCard
import com.waslayn.wallet.ui.components.PrimaryButton
import com.waslayn.wallet.ui.components.ScreenHeader
import com.waslayn.wallet.ui.components.WaslaynTextField
import com.waslayn.wallet.ui.rememberL
import com.waslayn.wallet.ui.theme.LocalLanguage
import com.waslayn.wallet.viewmodel.WithdrawalsViewModel

@Composable
fun WithdrawalScreen(
    onBack: () -> Unit,
    viewModel: WithdrawalsViewModel = hiltViewModel(),
) {
    val channels by viewModel.channels.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    var channelId by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var amountDigits by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = rememberL("سحب", "Withdraw"), onBack = onBack)
        Spacer(Modifier.height(16.dp))
        GlassCard {
            Text(
                rememberL("قناة السحب", "Withdrawal channel"),
                style = MaterialTheme.typography.labelLarge,
            )
            Spacer(Modifier.height(8.dp))
            when (val current = channels) {
                UiState.Loading -> Text(
                    rememberL("جارٍ التحميل…", "Loading…"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                is UiState.Error -> Text(current.message, color = MaterialTheme.colorScheme.error)
                is UiState.Success -> {
                    if (current.value.isEmpty()) {
                        Text(
                            rememberL("لا قنوات سحب مفعّلة حالياً.", "No withdrawal channels are enabled yet."),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    } else {
                        current.value.forEach { channel ->
                            val name = if (LocalLanguage.current == "ar") channel.name_ar else channel.name_en
                            PrimaryButton(
                                text = if (channelId == channel.id) "✓ $name" else name,
                                onClick = { channelId = channel.id },
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            WaslaynTextField(
                value = destination,
                onValueChange = { destination = it },
                label = rememberL("وجهة السحب الموثّقة", "Verified withdrawal destination"),
                ltr = true,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (amountDigits.isEmpty()) "0" else WalletFormat.formatIqd(WalletFormat.parseAmount(amountDigits) ?: 0),
                style = MaterialTheme.typography.displayLarge,
            )
            Spacer(Modifier.height(8.dp))
            AmountKeypad(
                onDigit = { if (amountDigits.length < 15) amountDigits += it },
                onDelete = { if (amountDigits.isNotEmpty()) amountDigits = amountDigits.dropLast(1) },
            )
            Spacer(Modifier.height(12.dp))
            WaslaynTextField(
                value = pin,
                onValueChange = { pin = it.filter { c -> c.isDigit() }.take(6) },
                label = rememberL("الرقم السري PIN", "PIN"),
                isPassword = true,
                keyboardType = KeyboardType.NumberPassword,
                ltr = true,
            )
            if (message != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = when (message) {
                        "withdrawal_created" -> rememberL("تم احتجاز المبلغ بانتظار الصرف", "Amount held pending payout")
                        "withdrawal_cancelled" -> rememberL("تم إلغاء السحب وإعادة المبلغ", "Withdrawal cancelled and funds released")
                        else -> message ?: ""
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message in listOf("withdrawal_created", "withdrawal_cancelled"))
                        MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = rememberL("تأكيد السحب", "Confirm withdrawal"),
                onClick = {
                    val amount = WalletFormat.parseAmount(amountDigits)
                    if (channelId.isNotBlank() && destination.isNotBlank() && amount != null && amount > 0 && pin.length == 6) {
                        viewModel.create(channelId, destination, amount, pin)
                    }
                },
                enabled = channelId.isNotBlank() && destination.isNotBlank() &&
                    (WalletFormat.parseAmount(amountDigits) ?: 0) > 0 && pin.length == 6,
                loading = busy,
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            rememberL("سحوباتي", "My withdrawals"),
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(10.dp))
        when (val current = history) {
            UiState.Loading, is UiState.Error -> Unit
            is UiState.Success -> {
                if (current.value.isEmpty()) {
                    Text(
                        rememberL("لا سحوبات بعد.", "No withdrawals yet."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    current.value.forEach { w ->
                        GlassCard {
                            Text(
                                "${WalletFormat.formatIqd(w.amount)} IQD — ${w.status}",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            if (w.status == "held") {
                                Spacer(Modifier.height(10.dp))
                                com.waslayn.wallet.ui.components.SecondaryButton(
                                    text = rememberL("إلغاء السحب", "Cancel withdrawal"),
                                    onClick = { viewModel.cancel(w.id) },
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}
