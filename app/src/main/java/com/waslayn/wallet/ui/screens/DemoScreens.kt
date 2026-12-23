package com.waslayn.wallet.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.waslayn.wallet.R
import com.waslayn.wallet.data.SettingsStore
import com.waslayn.wallet.data.ThemeMode
import com.waslayn.wallet.domain.TransferEngine
import com.waslayn.wallet.domain.TransferIntentStatus
import com.waslayn.wallet.domain.findRecipient
import com.waslayn.wallet.ui.components.BalanceGradient
import com.waslayn.wallet.ui.components.CopyRow
import com.waslayn.wallet.ui.components.DemoNavIcons
import com.waslayn.wallet.ui.components.GlassCard
import com.waslayn.wallet.ui.components.PrimaryButton
import com.waslayn.wallet.ui.components.QuickAction
import com.waslayn.wallet.ui.components.ScreenHeader
import com.waslayn.wallet.ui.components.SecondaryButton
import com.waslayn.wallet.ui.components.SegmentedSelector
import com.waslayn.wallet.ui.components.SimulationBanner
import com.waslayn.wallet.ui.components.ToggleRow
import com.waslayn.wallet.ui.components.VisibilityToggle
import com.waslayn.wallet.ui.components.WaslaynMark
import com.waslayn.wallet.ui.theme.LocalIsDarkTheme
import com.waslayn.wallet.ui.theme.Mint
import com.waslayn.wallet.viewmodel.DemoViewModel
import com.waslayn.wallet.viewmodel.SendViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DemoHomeScreen(
    settingsStore: SettingsStore,
    onSend: () -> Unit,
    onReceive: () -> Unit,
    onWallet: () -> Unit,
    onRecovery: (route: String) -> Unit,
    viewModel: DemoViewModel = hiltViewModel(),
    sendViewModel: SendViewModel = hiltViewModel(),
) {
    val sim by viewModel.simRepository.state.collectAsStateWithLifecycle()
    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    val dark = LocalIsDarkTheme.current
    var recoveryShown by remember { androidx.compose.runtime.mutableStateOf(false) }

    // Restore a completed / executing intent exactly once after process death.
    LaunchedEffect(sim.pendingIntent, sim.lastResult) {
        if (recoveryShown) return@LaunchedEffect
        val pending = sim.pendingIntent ?: return@LaunchedEffect
        when (pending.status) {
            TransferIntentStatus.EXECUTING -> {
                recoveryShown = true
                onRecovery("verifying")
            }
            TransferIntentStatus.COMPLETED -> {
                if (sim.lastResult != null) {
                    recoveryShown = true
                    onRecovery("result")
                }
            }
            else -> Unit
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WaslaynMark(modifier = Modifier.width(44.dp))
            Spacer(Modifier.size(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_greeting),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (settings.isArabic) "مستخدم تجريبي" else "Demo User",
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Mint, Color(0xFF0E9BFF))))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (settings.isArabic) "د" else "D",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        SimulationBanner()
        Spacer(Modifier.height(16.dp))

        // Balance card — gradient with glass glow, number stays readable.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(BalanceGradient)
                .padding(20.dp),
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.available),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.demo_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.22f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                        VisibilityToggle(
                            hidden = settings.hideBalance,
                            onToggle = { settingsStore.setHideBalance(!settings.hideBalance) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (settings.hideBalance) "••••••"
                    else "${TransferEngine.formatIqd(sim.available)} ${stringResource(R.string.iqd_unit)}",
                    style = MaterialTheme.typography.displayLarge,
                    color = Color.White,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${stringResource(R.string.reserved)}: " +
                            if (settings.hideBalance) "••••" else TransferEngine.formatIqd(sim.reserved),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                    Text(
                        text = "${stringResource(R.string.total)}: " +
                            if (settings.hideBalance) "••••" else TransferEngine.formatIqd(sim.total),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickAction(
                        icon = DemoNavIcons.Send,
                        label = stringResource(R.string.quick_send),
                        onClick = {
                            sendViewModel.resetForNewSend()
                            onSend()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    QuickAction(
                        icon = DemoNavIcons.Receive,
                        label = stringResource(R.string.quick_receive),
                        onClick = onReceive,
                        modifier = Modifier.weight(1f),
                    )
                    QuickAction(
                        icon = DemoNavIcons.Wallet,
                        label = stringResource(R.string.quick_wallet),
                        onClick = onWallet,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.recent_movements),
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(12.dp))
        if (sim.transactions.isEmpty()) {
            GlassCard {
                Text(
                    text = stringResource(R.string.no_movements),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            sim.transactions.asReversed().take(5).forEach { tx ->
                val recipient = findRecipient(tx.recipientDigits)
                GlassCard(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ArrowDownward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.size(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = recipient?.displayName(settings.language)
                                    ?: tx.recipientDigits,
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(
                                text = formatDate(tx.createdAtMillis),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "-${TransferEngine.formatIqd(tx.amount)}",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun DemoWalletScreen(
    settingsStore: SettingsStore,
    onSend: () -> Unit,
    onReceive: () -> Unit,
    onBack: () -> Unit,
    viewModel: DemoViewModel = hiltViewModel(),
    sendViewModel: SendViewModel = hiltViewModel(),
) {
    val sim by viewModel.simRepository.state.collectAsStateWithLifecycle()
    val settings by settingsStore.settings.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = stringResource(R.string.wallet_title), onBack = onBack)
        Spacer(Modifier.height(16.dp))
        SimulationBanner()
        Spacer(Modifier.height(16.dp))
        GlassCard {
            BalanceRowLocal(
                stringResource(R.string.available),
                sim.available,
                settings.hideBalance,
            )
            Spacer(Modifier.height(12.dp))
            BalanceRowLocal(stringResource(R.string.reserved), sim.reserved, settings.hideBalance)
            Spacer(Modifier.height(12.dp))
            BalanceRowLocal(stringResource(R.string.total), sim.total, settings.hideBalance)
        }
        Spacer(Modifier.height(16.dp))
        Text(text = stringResource(R.string.wallet_number), style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        CopyRow(value = TransferEngine.DEMO_WALLET_NUMBER)
        Spacer(Modifier.height(24.dp))
        PrimaryButton(
            text = stringResource(R.string.send),
            onClick = {
                sendViewModel.resetForNewSend()
                onSend()
            },
        )
        Spacer(Modifier.height(12.dp))
        SecondaryButton(text = stringResource(R.string.receive_title), onClick = onReceive)
    }
}

@Composable
fun ReceiveScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = stringResource(R.string.receive_title), onBack = onBack)
        Spacer(Modifier.height(16.dp))
        SimulationBanner()
        Spacer(Modifier.height(16.dp))
        GlassCard {
            Text(
                text = stringResource(R.string.receive_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            CopyRow(value = TransferEngine.DEMO_WALLET_NUMBER)
        }
    }
}

@Composable
fun LockedStationScreen(
    titleRes: Int,
    bodyRes: Int,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        ScreenHeader(title = stringResource(titleRes), onBack = onBack)
        Spacer(Modifier.height(20.dp))
        GlassCard {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.locked_badge),
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(bodyRes),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun MyAccountScreen(
    settingsStore: SettingsStore,
    onExitDemo: () -> Unit,
) {
    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val dark = LocalIsDarkTheme.current

    fun applyLanguage(language: String) {
        if (language == settings.language) return
        settingsStore.setLanguage(language)
        (context as? ComponentActivity)?.recreate()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Text(
            text = stringResource(R.string.account_title),
            style = MaterialTheme.typography.headlineLarge,
        )
        Spacer(Modifier.height(16.dp))
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.waslayn_mark),
                    contentDescription = null,
                    modifier = Modifier.size(width = 56.dp, height = 28.dp),
                )
                Spacer(Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.account_demo_name),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = stringResource(R.string.account_demo_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        SimulationBanner()
        Spacer(Modifier.height(16.dp))
        GlassCard {
            Text(text = stringResource(R.string.settings_language), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            SegmentedSelector(
                options = listOf("ar" to "العربية", "en" to "English"),
                selected = settings.language,
                onSelect = ::applyLanguage,
            )
            Spacer(Modifier.height(14.dp))
            Text(text = stringResource(R.string.settings_theme), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            SegmentedSelector(
                options = listOf(
                    ThemeMode.SYSTEM.name to stringResource(R.string.theme_system),
                    ThemeMode.LIGHT.name to stringResource(R.string.theme_light),
                    ThemeMode.DARK.name to stringResource(R.string.theme_dark),
                ),
                selected = settings.themeMode.name,
                onSelect = { settingsStore.setThemeMode(ThemeMode.valueOf(it)) },
            )
            Spacer(Modifier.height(8.dp))
            ToggleRow(
                label = stringResource(R.string.opening_sound),
                checked = settings.openingSoundEnabled,
                onCheckedChange = { settingsStore.setOpeningSoundEnabled(it) },
            )
            ToggleRow(
                label = stringResource(R.string.reduce_motion),
                checked = settings.reduceMotion,
                onCheckedChange = { settingsStore.setReduceMotion(it) },
            )
            ToggleRow(
                label = stringResource(R.string.hide_balance),
                checked = settings.hideBalance,
                onCheckedChange = { settingsStore.setHideBalance(it) },
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(text = stringResource(R.string.version_label), style = MaterialTheme.typography.labelLarge)
                Text(
                    text = com.waslayn.wallet.BuildConfig.VERSION_NAME,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        SecondaryButton(text = stringResource(R.string.exit_demo), onClick = onExitDemo)
        Spacer(Modifier.height(16.dp))
        Text(
            text = if (dark) "WASLAYN • Phase 1" else "WASLAYN • Phase 1",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BalanceRowLocal(label: String, value: Long, hidden: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = if (hidden) "••••••"
            else "${TransferEngine.formatIqd(value)} ${stringResource(R.string.iqd_unit)}",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

fun formatDate(millis: Long): String {
    val locale = if (Locale.getDefault().language == "ar") Locale("ar") else Locale.US
    return SimpleDateFormat("yyyy-MM-dd HH:mm", locale).format(Date(millis))
}
