package com.waslayn.wallet.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.waslayn.wallet.R
import com.waslayn.wallet.data.ThemeMode

val Navy = Color(0xFF091124)
val NavyDeep = Color(0xFF060D1F)
val NavySurface = Color(0xFF0E1C3A)
val NavySurfaceHigh = Color(0xFF16264D)
val Teal = Color(0xFF00CAA8)
val Mint = Color(0xFF6DFBD3)
val RiverBlue = Color(0xFF1056FA)
val BlueLight = Color(0xFFA7BEFF)
val Ink = Color(0xFF091124)
val InkSecondary = Color(0xFF5A6B8A)
val LightBg = Color(0xFFF3F6FB)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFE8EEF7)
val LightOutline = Color(0xFFCBD6EA)
val DarkText = Color(0xFFF2F6FF)
val DarkSecondary = Color(0xFFA9B8D9)
val DarkOutline = Color(0xFF2A3E66)
val Success = Color(0xFF0FA37E)
val ErrorRed = Color(0xFFD64545)
val WarningAmber = Color(0xFFC98A12)

val WaslaynFont = FontFamily(
    Font(R.font.ibm_plex_sans_arabic_regular, FontWeight.W400),
    Font(R.font.ibm_plex_sans_arabic_medium, FontWeight.W500),
    Font(R.font.ibm_plex_sans_arabic_semibold, FontWeight.W600),
    Font(R.font.ibm_plex_sans_arabic_bold, FontWeight.W700),
)

val WaslaynTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = WaslaynFont, fontWeight = FontWeight.Bold,
        fontSize = 32.sp, lineHeight = 44.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = WaslaynFont, fontWeight = FontWeight.Bold,
        fontSize = 24.sp, lineHeight = 36.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = WaslaynFont, fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp, lineHeight = 28.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = WaslaynFont, fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp, lineHeight = 24.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = WaslaynFont, fontWeight = FontWeight.Normal,
        fontSize = 16.sp, lineHeight = 26.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = WaslaynFont, fontWeight = FontWeight.Normal,
        fontSize = 14.sp, lineHeight = 22.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = WaslaynFont, fontWeight = FontWeight.Normal,
        fontSize = 12.sp, lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = WaslaynFont, fontWeight = FontWeight.Medium,
        fontSize = 16.sp, lineHeight = 24.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = WaslaynFont, fontWeight = FontWeight.Medium,
        fontSize = 14.sp, lineHeight = 20.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = WaslaynFont, fontWeight = FontWeight.Medium,
        fontSize = 12.sp, lineHeight = 16.sp,
    ),
)

private val LightColors = lightColorScheme(
    primary = Teal,
    onPrimary = Color(0xFF06251F),
    secondary = RiverBlue,
    onSecondary = Color.White,
    tertiary = Mint,
    background = LightBg,
    onBackground = Ink,
    surface = LightSurface,
    onSurface = Ink,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = LightOutline,
    outlineVariant = Color(0xFFDCE5F3),
    error = ErrorRed,
    onError = Color.White,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceVariant,
    surfaceContainerLow = LightBg,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF2FE6C0),
    onPrimary = Color(0xFF04241C),
    secondary = BlueLight,
    onSecondary = Navy,
    tertiary = Mint,
    background = Navy,
    onBackground = DarkText,
    surface = NavySurface,
    onSurface = DarkText,
    surfaceVariant = NavySurfaceHigh,
    onSurfaceVariant = DarkSecondary,
    outline = DarkOutline,
    outlineVariant = Color(0xFF22355E),
    error = Color(0xFFFF8A8A),
    onError = Color(0xFF2B0A0A),
    surfaceContainer = NavySurface,
    surfaceContainerHigh = NavySurfaceHigh,
    surfaceContainerLow = NavyDeep,
)

val LocalIsDarkTheme = staticCompositionLocalOf { false }
val LocalLanguage = staticCompositionLocalOf { "ar" }

@Composable
fun WaslaynTheme(
    themeMode: ThemeMode,
    language: String = "ar",
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    CompositionLocalProvider(
        LocalIsDarkTheme provides dark,
        LocalLanguage provides language,
        LocalLayoutDirection provides if (language == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = WaslaynTypography,
            content = content,
        )
    }
}
