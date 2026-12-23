package com.waslayn.wallet.ui.screens

import androidx.activity.ComponentActivity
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
import com.waslayn.wallet.data.SettingsStore
import com.waslayn.wallet.data.ThemeMode
import com.waslayn.wallet.ui.components.GlassCard
import com.waslayn.wallet.ui.components.PrimaryButton
import com.waslayn.wallet.ui.components.SegmentedSelector
import com.waslayn.wallet.ui.components.ToggleRow
import com.waslayn.wallet.ui.rememberL
import com.waslayn.wallet.viewmodel.HomeViewModel
import com.waslayn.wallet.viewmodel.SupportViewModel

@Composable
fun ProfileScreen(
    settingsStore: SettingsStore,
    sessionStore: com.waslayn.wallet.data.SessionStore,
    onBack: (() -> Unit)? = null,
    onGoToKyc: () -> Unit,
    onGoToActivation: () -> Unit,
    onSignOut: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current

    fun applyLanguage(language: String) {
        if (language == settings.language) return
        settingsStore.setLanguage(language)
        (context as? ComponentActivity)?.recreate()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        com.waslayn.wallet.ui.components.ScreenHeader(
            title = rememberL("حسابي", "My account"),
            onBack = onBack,
        )
        Spacer(Modifier.height(16.dp))
        GlassCard {
            val data = (state as? com.waslayn.wallet.ui.UiState.Success)?.value
            Text(
                text = data?.fullName?.ifBlank { "—" } ?: "—",
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = data?.walletNumber ?: rememberL("لا رقم محفظة بعد", "No wallet number yet"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = rememberL("التوثيق", "Verification"),
                onClick = onGoToKyc,
            )
            Spacer(Modifier.height(10.dp))
            PrimaryButton(
                text = rememberL("التفعيل", "Activation"),
                onClick = onGoToActivation,
            )
            Spacer(Modifier.height(10.dp))
            PrimaryButton(
                text = rememberL("تسجيل الخروج", "Sign out"),
                onClick = onSignOut,
            )
        }
        Spacer(Modifier.height(16.dp))
        GlassCard {
            Text(
                rememberL("الإعدادات", "Settings"),
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(12.dp))
            Text(rememberL("اللغة", "Language"), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            SegmentedSelector(
                options = listOf("ar" to "العربية", "en" to "English"),
                selected = settings.language,
                onSelect = ::applyLanguage,
            )
            Spacer(Modifier.height(14.dp))
            Text(rememberL("المظهر", "Theme"), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            SegmentedSelector(
                options = listOf(
                    ThemeMode.SYSTEM.name to rememberL("النظام", "System"),
                    ThemeMode.LIGHT.name to rememberL("فاتح", "Light"),
                    ThemeMode.DARK.name to rememberL("داكن", "Dark"),
                ),
                selected = settings.themeMode.name,
                onSelect = { settingsStore.setThemeMode(ThemeMode.valueOf(it)) },
            )
            Spacer(Modifier.height(8.dp))
            ToggleRow(
                label = rememberL("صوت الفتح", "Opening sound"),
                checked = settings.openingSoundEnabled,
                onCheckedChange = { settingsStore.setOpeningSoundEnabled(it) },
            )
            ToggleRow(
                label = rememberL("تقليل الحركة", "Reduce motion"),
                checked = settings.reduceMotion,
                onCheckedChange = { settingsStore.setReduceMotion(it) },
            )
            ToggleRow(
                label = rememberL("إخفاء الرصيد", "Hide balance"),
                checked = settings.hideBalance,
                onCheckedChange = { settingsStore.setHideBalance(it) },
            )
        }
        Spacer(Modifier.height(16.dp))
        SupportSection()
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SupportSection(
    viewModel: SupportViewModel = hiltViewModel(),
) {
    val tickets by viewModel.tickets.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    GlassCard {
        Text(
            rememberL("الدعم", "Support"),
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(12.dp))
        com.waslayn.wallet.ui.components.WaslaynTextField(
            value = title,
            onValueChange = { title = it },
            label = rememberL("عنوان التذكرة", "Ticket title"),
        )
        Spacer(Modifier.height(10.dp))
        com.waslayn.wallet.ui.components.WaslaynTextField(
            value = body,
            onValueChange = { body = it },
            label = rememberL("رسالتك", "Your message"),
            singleLine = false,
        )
        if (message != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (message == "ticket_created")
                    rememberL("تم إنشاء التذكرة", "Ticket created")
                else message ?: "",
                style = MaterialTheme.typography.bodyMedium,
                color = if (message == "ticket_created") MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(
            text = rememberL("إرسال التذكرة", "Send ticket"),
            onClick = { viewModel.create(title, "other", body) },
            enabled = title.isNotBlank() && body.isNotBlank(),
            loading = busy,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            rememberL("تذاكري", "My tickets"),
            style = MaterialTheme.typography.labelLarge,
        )
        when (val current = tickets) {
            com.waslayn.wallet.ui.UiState.Loading, is com.waslayn.wallet.ui.UiState.Error -> Unit
            is com.waslayn.wallet.ui.UiState.Success -> current.value.forEach { ticket ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${ticket.title} — ${ticket.status}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
