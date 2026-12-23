package com.waslayn.wallet.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.waslayn.wallet.ui.theme.LocalLanguage

/** Bilingual text helper: L("النص العربي", "English text") follows the app language. */
@Composable
fun rememberL(ar: String, en: String): String {
    val lang = LocalLanguage.current
    return remember(lang, ar, en) { if (lang == "ar") ar else en }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val value: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

fun Result<*>.toUiMessage(): String = exceptionOrNull()?.message ?: "Unknown error"
