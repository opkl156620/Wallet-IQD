package com.waslayn.wallet

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.waslayn.wallet.data.SettingsStore
import com.waslayn.wallet.ui.SplashSoundPlayer
import com.waslayn.wallet.ui.navigation.WaslaynApp
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsStore: SettingsStore

    @Inject
    lateinit var splashSoundPlayer: SplashSoundPlayer

    override fun attachBaseContext(newBase: Context) {
        // Apply the saved language before the first frame is drawn, so the
        // first background / first frame already matches the preference.
        super.attachBaseContext(wrapWithLocale(newBase, settingsLanguage(newBase)))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        applyLocale(settingsStore.current().language)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ) { isDark ->
                // Compose theme decides icon colour via isSystemInDarkTheme;
                // keep bars transparent and let the app background show through.
                !isDark
            },
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ) { _ -> true },
        )
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE,
        )
        setContent {
            WaslaynApp(
                settingsStore = settingsStore,
                soundPlayer = splashSoundPlayer,
            )
        }
    }

    private fun applyLocale(language: String) {
        val locale = Locale(if (language == "ar") "ar" else "en")
        Locale.setDefault(locale)
        val config = resources.configuration
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        @Suppress("DEPRECATION")
        resources.updateConfiguration(config, resources.displayMetrics)
    }

    companion object {
        private fun settingsLanguage(context: Context): String {
            return try {
                context.getSharedPreferences("waslayn_settings", Context.MODE_PRIVATE)
                    .getString(SettingsStore.KEY_LANGUAGE, "ar")
                    ?.takeIf { it == "ar" || it == "en" } ?: "ar"
            } catch (_: Exception) {
                "ar"
            }
        }

        private fun wrapWithLocale(context: Context, language: String): Context {
            val locale = Locale(if (language == "ar") "ar" else "en")
            Locale.setDefault(locale)
            val config = android.content.res.Configuration(context.resources.configuration)
            config.setLocale(locale)
            config.setLayoutDirection(locale)
            return context.createConfigurationContext(config)
        }
    }
}
