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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.waslayn.wallet.domain.WalletFormat
import com.waslayn.wallet.ui.UiState
import com.waslayn.wallet.ui.components.GlassCard
import com.waslayn.wallet.ui.components.ScreenHeader
import com.waslayn.wallet.ui.rememberL
import com.waslayn.wallet.viewmodel.HistoryViewModel

@Composable
fun HistoryScreen(
    onBack: (() -> Unit)? = null,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = rememberL("السجل", "History"), onBack = onBack)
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
                Text(current.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                if (current.value.isEmpty()) {
                    GlassCard {
                        Text(
                            rememberL("لا عمليات بعد. تظهر هنا الحركات من الخادم فقط.", "No operations yet. Only server-side movements appear here."),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                } else {
                    current.value.forEach { op ->
                        GlassCard {
                            androidx.compose.foundation.layout.Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(
                                        text = when (op.kind) {
                                            "transfer" -> rememberL("تحويل", "Transfer")
                                            "deposit" -> rememberL("إيداع", "Deposit")
                                            "withdrawal" -> rememberL("سحب", "Withdrawal")
                                            "order" -> rememberL("طلب", "Order")
                                            else -> op.kind
                                        },
                                        style = MaterialTheme.typography.headlineSmall,
                                    )
                                    Text(
                                        text = op.reference,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Column {
                                    Text(
                                        text = "${WalletFormat.formatIqd(op.amount)} IQD",
                                        style = MaterialTheme.typography.headlineSmall,
                                    )
                                    Text(
                                        text = op.status,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}
