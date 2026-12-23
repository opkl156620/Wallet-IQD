package com.waslayn.wallet.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.waslayn.wallet.data.SettingsStore
import com.waslayn.wallet.ui.SplashSoundPlayer
import com.waslayn.wallet.ui.components.WaslaynMark
import com.waslayn.wallet.ui.theme.Navy
import com.waslayn.wallet.viewmodel.SplashViewModel

/**
 * Single opening, 1.19s mark draw (0-480 teal, 260-870 blue, 400-1190 glow,
 * 660-1030 Arabic name, 800-1160 English wordmark). The first interactive
 * screen is composed behind this overlay in parallel; the overlay never
 * waits for the 2.25s chime and never blocks navigation beyond the draw.
 */
@Composable
fun SplashScreen(
    settingsStore: SettingsStore,
    soundPlayer: SplashSoundPlayer,
    viewModel: SplashViewModel = hiltViewModel(),
    onFinished: () -> Unit,
) {
    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val reduceMotion = settings.reduceMotion ||
        remember(context) { com.waslayn.wallet.ui.systemReduceMotion(context) }

    var elapsedMs by remember { mutableFloatStateOf(0f) }
    var finished by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (viewModel.shouldPlayOpening() && soundPlayer.canPlay(settings.openingSoundEnabled)) {
            soundPlayer.play()
        }
    }
    DisposableEffect(Unit) {
        onDispose { soundPlayer.stop() }
    }

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            elapsedMs = 1190f
            kotlinx.coroutines.delay(350)
            if (!finished) {
                finished = true
                onFinished()
            }
        } else {
            val start = System.currentTimeMillis()
            while (System.currentTimeMillis() - start < 1190) {
                elapsedMs = (System.currentTimeMillis() - start).toFloat()
                kotlinx.coroutines.delay(16)
            }
            elapsedMs = 1190f
            if (!finished) {
                finished = true
                onFinished()
            }
        }
    }

    val receiveProgress = (elapsedMs / 480f).coerceIn(0f, 1f)
    val sendProgress = ((elapsedMs - 260f) / 610f).coerceIn(0f, 1f)
    val nameAlpha = ((elapsedMs - 660f) / 370f).coerceIn(0f, 1f)
    val englishAlpha = ((elapsedMs - 800f) / 360f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
        ) {
            WaslaynMark(
                modifier = Modifier.width(220.dp),
                receiveProgress = receiveProgress,
                sendProgress = sendProgress,
            )
            Spacer(Modifier.height(28.dp))
            Text(
                text = "وصلين",
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 42.sp),
                color = Color.White,
                modifier = Modifier.alpha(nameAlpha),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "W A S L A Y N",
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFFB9C9EE),
                letterSpacing = 4.sp,
                modifier = Modifier.alpha(englishAlpha),
            )
        }
    }
}
