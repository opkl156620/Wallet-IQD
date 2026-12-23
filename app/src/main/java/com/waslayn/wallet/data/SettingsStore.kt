package com.waslayn.wallet.data

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val language: String = "ar", // "ar" default, "en"
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val openingSoundEnabled: Boolean = true,
    val reduceMotion: Boolean = false,
    val hideBalance: Boolean = false,
) {
    val isArabic: Boolean get() = language == "ar"
}

/**
 * Local-only preferences. No network, no analytics.
 * Passwords are never written here — only display preferences.
 */
@Singleton
class SettingsStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("waslayn_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    init {
        prefs.registerOnSharedPreferenceChangeListener { _, _ -> _settings.value = load() }
    }

    private fun load(): AppSettings = AppSettings(
        language = prefs.getString(KEY_LANGUAGE, "ar")?.takeIf { it == "ar" || it == "en" } ?: "ar",
        themeMode = when (prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name)) {
            ThemeMode.LIGHT.name -> ThemeMode.LIGHT
            ThemeMode.DARK.name -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        },
        openingSoundEnabled = prefs.getBoolean(KEY_SOUND, true),
        reduceMotion = prefs.getBoolean(KEY_REDUCE_MOTION, false),
        hideBalance = prefs.getBoolean(KEY_HIDE_BALANCE, false),
    )

    fun setLanguage(language: String) {
        prefs.edit().putString(KEY_LANGUAGE, language).apply()
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
    }

    fun setOpeningSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND, enabled).apply()
    }

    fun setReduceMotion(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REDUCE_MOTION, enabled).apply()
    }

    fun setHideBalance(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_BALANCE, enabled).apply()
    }

    /** Synchronous read used before the first frame (locale + theme). */
    fun current(): AppSettings = _settings.value

    companion object {
        const val KEY_LANGUAGE = "language"
        const val KEY_THEME = "theme"
        const val KEY_SOUND = "opening_sound"
        const val KEY_REDUCE_MOTION = "reduce_motion"
        const val KEY_HIDE_BALANCE = "hide_balance"
    }
}
