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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.waslayn.wallet.domain.WalletFormat
import com.waslayn.wallet.ui.UiState
import com.waslayn.wallet.ui.components.GlassCard
import com.waslayn.wallet.ui.components.PrimaryButton
import com.waslayn.wallet.ui.components.ScreenHeader
import com.waslayn.wallet.ui.components.WaslaynTextField
import com.waslayn.wallet.ui.rememberL
import com.waslayn.wallet.viewmodel.StoreViewModel

@Composable
fun StoreScreen(
    onBack: (() -> Unit)? = null,
    viewModel: StoreViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val delivered by viewModel.delivered.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = rememberL("المتجر", "Store"), onBack = onBack)
        Spacer(Modifier.height(16.dp))
        when (val current = state) {
            UiState.Loading -> GlassCard {
                Text(
                    rememberL("جارٍ تحميل المنتجات…", "Loading products…"),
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
                            rememberL("لا منتجات متاحة حالياً.", "No products available yet."),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                } else {
                    current.value.forEach { product ->
                        ProductCard(
                            product = product,
                            busy = busy,
                            onBuy = { quantity, pin -> viewModel.buy(product.id, quantity, pin) },
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        }
        if (message != null) {
            GlassCard {
                Text(
                    text = if (message == "fulfilled") rememberL("تم الدفع والتسليم", "Paid and delivered")
                    else message ?: "",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (message == "fulfilled") MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error,
                )
                delivered.forEach { code ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = code,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductCard(
    product: com.waslayn.wallet.data.ProductDto,
    busy: Boolean,
    onBuy: (Int, String) -> Unit,
) {
    var quantity by remember { mutableStateOf("1") }
    var pin by remember { mutableStateOf("") }
    GlassCard {
        Text(
            text = if (product.title_ar.isNotBlank() && com.waslayn.wallet.ui.theme.LocalLanguage.current == "ar")
                product.title_ar else product.title_en,
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "${WalletFormat.formatIqd(product.price)} IQD",
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(12.dp))
        WaslaynTextField(
            value = quantity,
            onValueChange = { quantity = it.filter { c -> c.isDigit() }.take(2) },
            label = rememberL("الكمية", "Quantity"),
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
            ltr = true,
        )
        Spacer(Modifier.height(12.dp))
        WaslaynTextField(
            value = pin,
            onValueChange = { pin = it.filter { c -> c.isDigit() }.take(6) },
            label = rememberL("الرقم السري PIN", "PIN"),
            isPassword = true,
            keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword,
            ltr = true,
        )
        Spacer(Modifier.height(12.dp))
        PrimaryButton(
            text = rememberL("شراء", "Buy"),
            onClick = {
                val q = quantity.toIntOrNull() ?: 0
                if (q > 0 && pin.length == 6) onBuy(q, pin)
            },
            enabled = !busy && (quantity.toIntOrNull() ?: 0) > 0 && pin.length == 6,
            loading = busy,
        )
    }
}
