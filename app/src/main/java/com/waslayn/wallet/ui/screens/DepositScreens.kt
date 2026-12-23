package com.waslayn.wallet.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.waslayn.wallet.domain.WalletFormat
import com.waslayn.wallet.ui.UiState
import com.waslayn.wallet.ui.components.AmountKeypad
import com.waslayn.wallet.ui.components.GlassCard
import com.waslayn.wallet.ui.components.PrimaryButton
import com.waslayn.wallet.ui.components.ScreenHeader
import com.waslayn.wallet.ui.components.SecondaryButton
import com.waslayn.wallet.ui.components.WaslaynTextField
import com.waslayn.wallet.ui.rememberL
import com.waslayn.wallet.viewmodel.DepositsViewModel
import com.waslayn.wallet.ui.theme.LocalLanguage

@Composable
fun DepositScreen(
    onBack: () -> Unit,
    viewModel: DepositsViewModel = hiltViewModel(),
) {
    val channels by viewModel.channels.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    var selectedChannelId by remember { mutableStateOf<String?>(null) }
    var amountDigits by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = rememberL("إيداع", "Deposit"), onBack = onBack)
        Spacer(Modifier.height(16.dp))
        GlassCard {
            when (val current = channels) {
                UiState.Loading -> Text(
                    rememberL("جارٍ تحميل القنوات…", "Loading channels…"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                is UiState.Error -> Text(current.message, color = MaterialTheme.colorScheme.error)
                is UiState.Success -> {
                    if (current.value.isEmpty()) {
                        Text(
                            rememberL("لا قنوات إيداع مفعّلة حالياً.", "No deposit channels are enabled yet."),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    } else {
                        current.value.forEach { channel ->
                            val name = if (LocalLanguage.current == "ar") channel.name_ar else channel.name_en
                            val selected = selectedChannelId == channel.id
                            PrimaryButton(
                                text = if (selected) "✓ $name" else name,
                                onClick = { selectedChannelId = channel.id },
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        Spacer(Modifier.height(8.dp))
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
                            value = reference,
                            onValueChange = { reference = it },
                            label = rememberL("مرجع التحويل (اختياري)", "Transfer reference (optional)"),
                            ltr = true,
                        )
                        if (message != null) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = if (message == "deposit_created")
                                    rememberL("تم إنشاء الإيداع — بانتظار إثبات الدفع", "Deposit created — awaiting proof")
                                else message ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (message == "deposit_created") MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.error,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton(
                            text = rememberL("إنشاء طلب إيداع", "Create deposit request"),
                            onClick = {
                                val amount = WalletFormat.parseAmount(amountDigits)
                                val channelId = selectedChannelId
                                if (channelId != null && amount != null && amount > 0) {
                                    viewModel.create(channelId, amount, reference.ifBlank { null })
                                }
                            },
                            enabled = selectedChannelId != null && (WalletFormat.parseAmount(amountDigits) ?: 0) > 0,
                            loading = busy,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            rememberL("إيداعاتي", "My deposits"),
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(10.dp))
        when (val current = history) {
            UiState.Loading, is UiState.Error -> Unit
            is UiState.Success -> {
                if (current.value.isEmpty()) {
                    Text(
                        rememberL("لا إيداعات بعد.", "No deposits yet."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    current.value.forEach { deposit ->
                        GlassCard {
                            Text(
                                "${WalletFormat.formatIqd(deposit.amount)} IQD — ${deposit.status}",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun DepositProofScreen(
    depositId: String,
    onBack: () -> Unit,
    viewModel: DepositsViewModel = hiltViewModel(),
) {
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) viewModel.uploadProof(depositId, uri)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = rememberL("إثبات الدفع", "Payment proof"), onBack = onBack)
        Spacer(Modifier.height(16.dp))
        GlassCard {
            Text(
                rememberL("اختر صورة إثبات الدفع. سيُرسل الإيداع للمراجعة بعد الرفع.", "Choose a payment-proof image. The deposit goes to review after upload."),
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                text = rememberL("اختيار ورفع صورة", "Choose and upload image"),
                onClick = { picker.launch("image/*") },
                loading = busy,
            )
            if (message != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (message == "proof_uploaded")
                        rememberL("تم رفع الإثبات — بانتظار المراجعة", "Proof uploaded — pending review")
                    else message ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message == "proof_uploaded") MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(10.dp))
            SecondaryButton(text = rememberL("رجوع", "Back"), onClick = onBack)
        }
    }
}
