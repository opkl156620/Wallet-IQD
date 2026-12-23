package com.waslayn.wallet.ui.screens

import androidx.compose.foundation.clickable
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
import com.waslayn.wallet.ui.UiState
import com.waslayn.wallet.ui.components.GlassCard
import com.waslayn.wallet.ui.components.ScreenHeader
import com.waslayn.wallet.ui.rememberL
import com.waslayn.wallet.ui.theme.LocalLanguage
import com.waslayn.wallet.viewmodel.NotificationsViewModel

@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    viewModel: NotificationsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = rememberL("الإشعارات", "Notifications"), onBack = onBack)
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
                            rememberL("لا إشعارات بعد.", "No notifications yet."),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                } else {
                    current.value.forEach { n ->
                        GlassCard {
                            Column(
                                modifier = Modifier.clickable {
                                    if (!n.is_read) viewModel.markRead(n.id)
                                },
                            ) {
                                Text(
                                    text = if (LocalLanguage.current == "ar") n.title_ar else n.title_en,
                                    style = MaterialTheme.typography.headlineSmall,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (LocalLanguage.current == "ar") n.body_ar else n.body_en,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}
