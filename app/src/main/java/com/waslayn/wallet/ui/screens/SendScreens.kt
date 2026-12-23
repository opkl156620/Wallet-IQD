package com.waslayn.wallet.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.waslayn.wallet.domain.WalletFormat
import com.waslayn.wallet.ui.components.AmountKeypad
import com.waslayn.wallet.ui.components.GlassCard
import com.waslayn.wallet.ui.components.PrimaryButton
import com.waslayn.wallet.ui.components.ScreenHeader
import com.waslayn.wallet.ui.components.SecondaryButton
import com.waslayn.wallet.ui.components.WaslaynTextField
import com.waslayn.wallet.ui.rememberL
import com.waslayn.wallet.viewmodel.SendViewModel
import kotlinx.coroutines.delay

@Composable
fun SendScreen(
    onBack: () -> Unit,
    viewModel: SendViewModel = hiltViewModel(),
) {
    val stage by viewModel.stage.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = rememberL("إرسال", "Send"), onBack = onBack)
        Spacer(Modifier.height(16.dp))

        when (val current = stage) {
            is SendViewModel.Stage.Recipient -> RecipientStep(
                busy = busy,
                error = error,
                onResolve = viewModel::resolve,
            )
            is SendViewModel.Stage.Resolved -> AmountStep(
                recipientName = current.recipient.display_name,
                walletNumber = current.recipient.wallet_number,
                busy = busy,
                error = error,
                onCreateIntent = { digits, amount -> viewModel.createIntent(digits, amount) },
                onBack = viewModel::reset,
            )
            is SendViewModel.Stage.Intent -> {
                LaunchedEffect(current.intent.intent_id) {
                    // 120-second intent countdown; expiry requires a fresh review.
                    while (WalletFormat.remainingMillis(
                        current.createdAtMillis, System.currentTimeMillis(),
                    ) > 0) delay(250)
                    viewModel.expireIntent()
                }
                ConfirmStep(
                    intent = current.intent,
                    createdAtMillis = current.createdAtMillis,
                    busy = busy,
                    error = error,
                    onConfirm = viewModel::confirm,
                    onCancel = viewModel::reset,
                )
            }
            is SendViewModel.Stage.Done -> DoneStep(
                reference = current.reference,
                amount = current.amount,
                fee = current.fee,
                duplicate = current.duplicate,
                onAgain = viewModel::reset,
            )
        }
    }
}

@Composable
private fun RecipientStep(
    busy: Boolean,
    error: String?,
    onResolve: (String) -> Unit,
) {
    var input by remember { mutableStateOf("") }
    GlassCard {
        Text(
            rememberL("رقم محفظة المستلم", "Recipient wallet number"),
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(16.dp))
        WaslaynTextField(
            value = WalletFormat.formatWalletNumber(input),
            onValueChange = { input = WalletFormat.digitsOnly(it).take(12) },
            label = rememberL("رقم المحفظة", "Wallet number"),
            keyboardType = KeyboardType.Number,
            ltr = true,
            imeAction = ImeAction.Done,
            supportingText = rememberL("12 رقماً", "12 digits"),
        )
        if (error != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = sendErrorText(error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            text = rememberL("تحقق من المستلم", "Verify recipient"),
            onClick = { onResolve(input) },
            enabled = WalletFormat.isValidWalletFormat(WalletFormat.digitsOnly(input)),
            loading = busy,
        )
    }
}

@Composable
private fun AmountStep(
    recipientName: String,
    walletNumber: String,
    busy: Boolean,
    error: String?,
    onCreateIntent: (String, Long) -> Unit,
    onBack: () -> Unit,
) {
    var amountDigits by remember { mutableStateOf("") }
    GlassCard {
        Text(
            rememberL("إلى", "To"),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(recipientName, style = MaterialTheme.typography.headlineMedium)
        Text(
            walletNumber,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = if (amountDigits.isEmpty()) "0" else WalletFormat.formatIqd(WalletFormat.parseAmount(amountDigits) ?: 0),
            style = MaterialTheme.typography.displayLarge,
        )
        Text(
            rememberL("دينار عراقي", "Iraqi dinars"),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        AmountKeypad(
            onDigit = { if (amountDigits.length < 15) amountDigits += it },
            onDelete = { if (amountDigits.isNotEmpty()) amountDigits = amountDigits.dropLast(1) },
        )
        if (error != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = sendErrorText(error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(
            text = rememberL("مراجعة التحويل", "Review transfer"),
            onClick = {
                val amount = WalletFormat.parseAmount(amountDigits)
                if (amount != null && amount > 0) {
                    onCreateIntent(WalletFormat.digitsOnly(walletNumber), amount)
                }
            },
            enabled = (WalletFormat.parseAmount(amountDigits) ?: 0) > 0,
            loading = busy,
        )
        Spacer(Modifier.height(10.dp))
        SecondaryButton(text = rememberL("تغيير المستلم", "Change recipient"), onClick = onBack)
    }
}

@Composable
private fun ConfirmStep(
    intent: com.waslayn.wallet.data.IntentResponse,
    createdAtMillis: Long,
    busy: Boolean,
    error: String?,
    onConfirm: (String, String) -> Unit,
    onCancel: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(250); now = System.currentTimeMillis() } }
    val remaining = WalletFormat.remainingMillis(createdAtMillis, now)

    GlassCard {
        Text(
            rememberL("تأكيد التحويل", "Confirm transfer"),
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(16.dp))
        Row2(rememberL("المستلم", "Recipient"), intent.recipient_number)
        Spacer(Modifier.height(8.dp))
        Row2(rememberL("المبلغ", "Amount"), "${WalletFormat.formatIqd(intent.amount)} IQD")
        Spacer(Modifier.height(8.dp))
        Row2(rememberL("الرسوم", "Fee"), "${WalletFormat.formatIqd(intent.fee)} IQD")
        Spacer(Modifier.height(8.dp))
        Row2(rememberL("الإجمالي", "Total"), "${WalletFormat.formatIqd(intent.total)} IQD")
        Spacer(Modifier.height(8.dp))
        Row2(
            rememberL("الوقت المتبقي", "Time remaining"),
            "${remaining / 1000} ${rememberL("ث", "s")}",
        )
        Spacer(Modifier.height(16.dp))
        Text(
            rememberL("أدخل الرقم السري PIN", "Enter your PIN"),
            style = MaterialTheme.typography.labelLarge,
        )
        Text(
            text = if (pin.length == 6) pin.chunked(1).joinToString(" ") else pin.ifEmpty { "••••••" },
            style = MaterialTheme.typography.displayLarge,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        AmountKeypad(
            onDigit = { if (pin.length < 6) pin += it },
            onDelete = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
        )
        if (error != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = sendErrorText(error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(
            text = rememberL("تأكيد وإرسال", "Confirm & send"),
            onClick = { onConfirm(intent.intent_id, pin) },
            enabled = pin.length == 6,
            loading = busy,
        )
        Spacer(Modifier.height(10.dp))
        SecondaryButton(text = rememberL("إلغاء", "Cancel"), onClick = onCancel)
    }
}

@Composable
private fun DoneStep(
    reference: String,
    amount: Long,
    fee: Long,
    duplicate: Boolean,
    onAgain: () -> Unit,
) {
    GlassCard {
        Text(
            if (duplicate)
                rememberL("تم تنفيذ هذا التحويل مسبقاً", "This transfer was already executed")
            else
                rememberL("تم إرسال التحويل بنجاح", "Transfer sent successfully"),
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(16.dp))
        Row2(rememberL("المرجع", "Reference"), reference)
        Spacer(Modifier.height(8.dp))
        Row2(rememberL("المبلغ", "Amount"), "${WalletFormat.formatIqd(amount)} IQD")
        Spacer(Modifier.height(8.dp))
        Row2(rememberL("الرسوم", "Fee"), "${WalletFormat.formatIqd(fee)} IQD")
        Spacer(Modifier.height(16.dp))
        PrimaryButton(text = rememberL("تحويل آخر", "Another transfer"), onClick = onAgain)
    }
}

@Composable
private fun Row2(label: String, value: String) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun sendErrorText(code: String): String = when (code) {
    "invalid_number" -> rememberL("أدخل رقم محفظة من 12 رقماً", "Enter a 12-digit wallet number")
    "recipient_not_found" -> rememberL("لم يتم العثور على مستلم موثّق", "No verified recipient found")
    "pin_invalid" -> rememberL("الرقم السري PIN مكوّن من 6 أرقام", "PIN is 6 digits")
    "network" -> rememberL("تعذّر الاتصال بالخادم", "Could not reach the server")
    else -> code
}
