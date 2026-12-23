package com.waslayn.wallet.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.waslayn.wallet.ui.UiState
import com.waslayn.wallet.ui.components.CopyRow
import com.waslayn.wallet.ui.components.GlassCard
import com.waslayn.wallet.ui.rememberL
import com.waslayn.wallet.ui.QrUtil
import com.waslayn.wallet.viewmodel.WalletViewModel

@Composable
fun WalletScreen(
    onBack: () -> Unit,
    viewModel: WalletViewModel = hiltViewModel(),
) {
    val state by viewModel.receive.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        com.waslayn.wallet.ui.components.ScreenHeader(
            title = rememberL("محفظتي", "My wallet"),
            onBack = onBack,
        )
        Spacer(Modifier.height(16.dp))
        when (val current = state) {
            UiState.Loading -> GlassCard {
                Text(
                    rememberL("جارٍ التحميل…", "Loading…"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            is UiState.Error -> GlassCard {
                Text(
                    rememberL("تعذّر التحميل. يجب أن يكون الحساب مفعّلاً.", "Could not load. The account must be activated."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            is UiState.Success -> {
                val info = current.value
                GlassCard {
                    Text(
                        rememberL("استلام الأموال", "Receive money"),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Spacer(Modifier.height(16.dp))
                    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null) {
                        value = QrUtil.encode(info.qr_payload)
                    }
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = rememberL("رمز QR لرقم المحفظة", "Wallet QR code"),
                            modifier = Modifier
                                .size(220.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        rememberL("رقم المحفظة", "Wallet number"),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Spacer(Modifier.height(8.dp))
                    CopyRow(value = info.wallet_number)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        rememberL(
                            "شارك رقم المحفظة أو رمز QR فقط. لا تشارك كلمات المرور أو الرقم السري.",
                            "Share only the wallet number or QR code. Never share passwords or PINs.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
