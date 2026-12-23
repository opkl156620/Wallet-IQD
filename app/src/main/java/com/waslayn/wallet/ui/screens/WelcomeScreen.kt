package com.waslayn.wallet.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.waslayn.wallet.R
import com.waslayn.wallet.data.SettingsStore
import com.waslayn.wallet.data.ThemeMode
import com.waslayn.wallet.ui.components.GlassCard
import com.waslayn.wallet.ui.components.PrimaryButton
import com.waslayn.wallet.ui.components.SegmentedSelector
import com.waslayn.wallet.ui.components.ToggleRow
import com.waslayn.wallet.ui.theme.LocalIsDarkTheme

@Composable
fun WelcomeScreen(
    settingsStore: SettingsStore,
    onSignIn: () -> Unit,
    onCreateAccount: () -> Unit,
    onExploreDemo: () -> Unit,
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
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        Spacer(Modifier.height(16.dp))
        Image(
            painter = painterResource(
                if (dark) R.drawable.waslayn_wordmark_dark else R.drawable.waslayn_wordmark_light,
            ),
            contentDescription = stringResource(R.string.app_name),
            modifier = Modifier.width(200.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.welcome_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.welcome_demo_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))

        PrimaryButton(text = stringResource(R.string.sign_in), onClick = onSignIn)
        Spacer(Modifier.height(12.dp))
        PrimaryButton(text = stringResource(R.string.create_account), onClick = onCreateAccount)
        Spacer(Modifier.height(12.dp))
        PrimaryButton(
            text = stringResource(R.string.explore_demo),
            onClick = onExploreDemo,
        )
        Text(
            text = stringResource(R.string.demo_account_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        Spacer(Modifier.height(28.dp))

        GlassCard {
            Text(
                text = stringResource(R.string.display_settings),
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(12.dp))
            Text(text = stringResource(R.string.language), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            SegmentedSelector(
                options = listOf("ar" to "العربية", "en" to "English"),
                selected = settings.language,
                onSelect = ::applyLanguage,
            )
            Spacer(Modifier.height(14.dp))
            Text(text = stringResource(R.string.theme), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            SegmentedSelector(
                options = listOf(
                    ThemeMode.SYSTEM.name to stringResource(R.string.theme_system),
                    ThemeMode.LIGHT.name to stringResource(R.string.theme_light),
                    ThemeMode.DARK.name to stringResource(R.string.theme_dark),
                ),
                selected = settings.themeMode.name,
                onSelect = { value ->
                    settingsStore.setThemeMode(ThemeMode.valueOf(value))
                },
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
        }
    }
}
