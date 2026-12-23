package com.waslayn.admin.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ArrowCircleDown
import androidx.compose.material.icons.outlined.ArrowCircleUp
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.waslayn.admin.ui.components.ErrorState
import com.waslayn.admin.ui.components.GlassCard
import com.waslayn.admin.ui.components.Row2
import com.waslayn.admin.ui.components.formatIqd
import com.waslayn.admin.viewmodel.DashboardViewModel
import com.waslayn.admin.viewmodel.LoadState

@Composable
fun DashboardScreen(
    onNavigate: (String) -> Unit,
    onLogout: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recon by viewModel.recon.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("وصلين — الإدارة", style = MaterialTheme.typography.headlineLarge)
            androidx.compose.material3.TextButton(onClick = onLogout) {
                Text("تسجيل الخروج")
            }
        }
        Spacer(Modifier.height(16.dp))

        when (val current = state) {
            LoadState.Loading -> GlassCard {
                Text("جارٍ التحميل…", style = MaterialTheme.typography.bodyLarge)
            }
            is LoadState.Error -> ErrorState(current.message, onRetry = { viewModel.refresh() })
            is LoadState.Success -> {
                val d = current.value
                GlassCard {
                    Row2("المحافظ", d.wallets?.count?.toString() ?: "0")
                    Spacer(Modifier.height(6.dp))
                    Row2("متاح (د.ع)", formatIqd(d.wallets?.total_available ?: 0))
                    Spacer(Modifier.height(6.dp))
                    Row2("محجوز (د.ع)", formatIqd(d.wallets?.total_reserved ?: 0))
                    Spacer(Modifier.height(6.dp))
                    Row2("طلبات التوثيق", d.queues?.pending_kyc?.toString() ?: "0")
                    Spacer(Modifier.height(6.dp))
                    Row2("إيداعات معلقة", d.queues?.pending_deposits?.toString() ?: "0")
                    Spacer(Modifier.height(6.dp))
                    Row2("سحوبات معلقة", d.queues?.pending_withdrawals?.toString() ?: "0")
                    Spacer(Modifier.height(6.dp))
                    Row2("العمليات المالية", if (d.financial_enabled) "مفعّلة" else "معطّلة")
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        when (val current = recon) {
            LoadState.Loading -> Unit
            is LoadState.Error -> Unit
            is LoadState.Success -> {
                GlassCard {
                    Text("التوافق مع دفتر الأستاذ", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(8.dp))
                    Row2("مدين", formatIqd(current.value.ledger_debits))
                    Spacer(Modifier.height(6.dp))
                    Row2("دائن", formatIqd(current.value.ledger_credits))
                    Spacer(Modifier.height(6.dp))
                    Row2("متوازن", if (current.value.ledger_balanced) "نعم" else "لا")
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        val sections = listOf(
            Triple("kyc", Icons.Outlined.FactCheck, "التوثيق"),
            Triple("deposits", Icons.Outlined.ArrowCircleDown, "الإيداعات"),
            Triple("withdrawals", Icons.Outlined.ArrowCircleUp, "السحوبات"),
            Triple("users", Icons.Outlined.Group, "المستخدمون"),
            Triple("products", Icons.Outlined.Storefront, "المنتجات"),
            Triple("channels", Icons.Outlined.ManageAccounts, "قنوات السحب والإيداع"),
            Triple("fees", Icons.Outlined.Percent, "الرسوم"),
            Triple("support", Icons.Outlined.History, "الدعم"),
            Triple("audit", Icons.Outlined.Assessment, "سجل التدقيق"),
        )
        sections.forEach { (route, icon, label) ->
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clickable { onNavigate(route) },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(icon, contentDescription = null)
                    Text(label, style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
