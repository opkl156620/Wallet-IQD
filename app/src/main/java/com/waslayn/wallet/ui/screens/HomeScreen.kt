package com.waslayn.wallet.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.waslayn.wallet.R
import com.waslayn.wallet.data.SettingsStore
import com.waslayn.wallet.domain.WalletFormat
import com.waslayn.wallet.ui.UiState
import com.waslayn.wallet.ui.components.BalanceRow
import com.waslayn.wallet.ui.components.GlassCard
import com.waslayn.wallet.ui.components.QuickAction
import com.waslayn.wallet.ui.components.VisibilityToggle
import com.waslayn.wallet.ui.rememberL
import com.waslayn.wallet.ui.theme.LocalIsDarkTheme
import com.waslayn.wallet.viewmodel.HomeViewModel

@Composable
fun HomeScreen(
    settingsStore: SettingsStore,
    onSend: () -> Unit,
    onReceive: () -> Unit,
    onDeposit: () -> Unit,
    onWithdraw: () -> Unit,
    onNotifications: () -> Unit,
    onGoToKyc: () -> Unit,
    onGoToActivation: () -> Unit,
    onSignOut: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by settingsStore.settings.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = stringResource(R.string.home_greeting),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val name = (state as? UiState.Success)?.value?.fullName.orEmpty()
                if (name.isNotBlank()) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            IconButton(onClick = onNotifications) {
                Icon(Icons.Outlined.Notifications, contentDescription = rememberL("الإشعارات", "Notifications"))
            }
        }
        Spacer(Modifier.height(16.dp))

        when (val current = state) {
            UiState.Loading -> GlassCard {
                Text(
                    rememberL("جارٍ تحميل رصيدك…", "Loading your balance…"),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            is UiState.Error -> GlassCard {
                Text(
                    current.message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.height(12.dp))
                androidx.compose.material3.TextButton(onClick = { viewModel.refresh() }) {
                    Text(rememberL("إعادة المحاولة", "Retry"))
                }
            }
            is UiState.Success -> {
                val data = current.value
                if (data.walletNumber == null) {
                    GlassCard {
                        Text(
                            rememberL(
                                "حسابك بانتظار التوثيق. أكمل رفع المستندات ليُصدر لك رقم محفظة.",
                                "Your account is awaiting verification. Upload your documents to receive a wallet number.",
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Spacer(Modifier.height(12.dp))
                        com.waslayn.wallet.ui.components.PrimaryButton(
                            text = rememberL("إكمال التوثيق", "Complete verification"),
                            onClick = onGoToKyc,
                        )
                    }
                } else if (!data.isActivated) {
                    GlassCard {
                        Text(
                            rememberL(
                                "تم إصدار محفظتك. فعّل حسابك بتعيين الرقم السري PIN.",
                                "Your wallet is issued. Activate your account by setting a PIN.",
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Spacer(Modifier.height(12.dp))
                        com.waslayn.wallet.ui.components.PrimaryButton(
                            text = rememberL("تفعيل الحساب", "Activate account"),
                            onClick = onGoToActivation,
                        )
                    }
                } else {
                    BalanceCard(
                        available = data.available ?: 0,
                        reserved = data.reserved ?: 0,
                        walletNumber = data.walletNumber,
                        hidden = settings.hideBalance,
                        onToggleVisibility = { settingsStore.setHideBalance(!settings.hideBalance) },
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QuickAction(Icons.Outlined.ArrowUpward, rememberL("إرسال", "Send"), onSend, Modifier.weight(1f))
            QuickAction(Icons.Outlined.ArrowDownward, rememberL("استلام", "Receive"), onReceive, Modifier.weight(1f))
            QuickAction(Icons.Outlined.Wallet, rememberL("إيداع", "Deposit"), onDeposit, Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        GlassCard {
            Text(
                rememberL("الحالة", "Status"),
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(8.dp))
            val st = (state as? UiState.Success)?.value?.status ?: "pending_kyc"
            Text(
                text = when (st) {
                    "verified" -> rememberL("موثّق", "Verified")
                    "pending_kyc" -> rememberL("بانتظار التوثيق", "Pending verification")
                    "rejected" -> rememberL("مرفوض", "Rejected")
                    "suspended" -> rememberL("موقوف", "Suspended")
                    else -> st
                },
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(12.dp))
            androidx.compose.material3.TextButton(onClick = onSignOut) {
                Text(rememberL("تسجيل الخروج", "Sign out"))
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BalanceCard(
    available: Long,
    reserved: Long,
    walletNumber: String,
    hidden: Boolean,
    onToggleVisibility: () -> Unit,
) {
    val animated by animateFloatAsState(available.toFloat(), label = "balance")
    val dark = LocalIsDarkTheme.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(24.dp), spotColor = Color(0xFF1056FA).copy(alpha = 0.35f))
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        if (dark) Color(0xFF0E2A5E) else Color(0xFF1056FA),
                        if (dark) Color(0xFF06283B) else Color(0xFF00CAA8),
                    ),
                ),
            )
            .padding(20.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = rememberL("المتاح", "Available"),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.85f),
                )
                VisibilityToggle(hidden = hidden, onToggle = onToggleVisibility)
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = if (hidden) "••••••" else WalletFormat.formatIqd(animated.toLong()),
                    style = MaterialTheme.typography.displayLarge,
                    color = Color.White,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "IQD",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BalanceRow(
                    label = rememberL("المحجوز", "Reserved"),
                    value = reserved,
                    hidden = hidden,
                    emphasized = true,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = walletNumber,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
    }
}
