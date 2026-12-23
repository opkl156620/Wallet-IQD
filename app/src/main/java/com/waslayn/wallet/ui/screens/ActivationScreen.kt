package com.waslayn.wallet.ui.screens

import android.provider.Settings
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.waslayn.wallet.ui.UiState
import com.waslayn.wallet.ui.components.AmountKeypad
import com.waslayn.wallet.ui.components.GlassCard
import com.waslayn.wallet.ui.components.PrimaryButton
import com.waslayn.wallet.ui.components.ScreenHeader
import com.waslayn.wallet.ui.components.ToggleRow
import com.waslayn.wallet.ui.rememberL
import com.waslayn.wallet.viewmodel.ActivationViewModel

@Composable
fun ActivationScreen(
    onBack: () -> Unit,
    onActivated: () -> Unit,
    viewModel: ActivationViewModel = hiltViewModel(),
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val pinSet by viewModel.pinSet.collectAsStateWithLifecycle()
    val completed by viewModel.completed.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var pin by remember { mutableStateOf("") }
    var biometric by remember { mutableStateOf(false) }

    val current = (status as? UiState.Success)?.value
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = rememberL("تفعيل الحساب", "Activate account"), onBack = onBack)
        Spacer(Modifier.height(16.dp))
        GlassCard {
            when {
                current == null -> Text(
                    rememberL("جارٍ التحميل…", "Loading…"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                current.is_activated -> Text(
                    rememberL("الحساب مفعّل بالفعل.", "Account already activated."),
                    style = MaterialTheme.typography.bodyLarge,
                )
                current.needs_activation && !pinSet -> {
                    Text(
                        rememberL("أنشئ الرقم السري PIN المكوّن من 6 أرقام", "Create a 6-digit PIN"),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Spacer(Modifier.height(12.dp))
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
                            text = error ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton(
                        text = rememberL("حفظ الرقم السري", "Save PIN"),
                        onClick = { viewModel.setPin(pin) },
                        enabled = pin.length == 6,
                        loading = busy,
                    )
                }
                current.needs_activation && pinSet -> {
                    Text(
                        rememberL("إكمال التفعيل", "Finish activation"),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                    ToggleRow(
                        label = rememberL("تفعيل البصمة / التعرف على الوجه", "Enable fingerprint / face unlock"),
                        checked = biometric,
                        onCheckedChange = { biometric = it },
                    )
                    if (error != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = error ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton(
                        text = rememberL("تفعيل الآن", "Activate now"),
                        onClick = {
                            viewModel.complete(
                                Settings.Secure.getString(
                                    context.contentResolver,
                                    Settings.Secure.ANDROID_ID,
                                ),
                                biometric,
                            )
                        },
                        loading = busy,
                    )
                }
                else -> Text(
                    rememberL(
                        "التوثيق مطلوب قبل التفعيل. حالة الحساب: ${current.status}",
                        "Verification is required before activation. Status: ${current.status}",
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
    if (completed) onActivated()
}
