package com.waslayn.wallet.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.waslayn.wallet.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A-Glass opening chime (2.25s, assets). Plays at most once per cold start,
 * only when the user enabled it, the ringer is on, the volume is non-zero,
 * and the device is not in Do Not Disturb. Never retries after being blocked.
 */
@Singleton
class SplashSoundPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private var player: MediaPlayer? = null

    fun canPlay(openingSoundEnabled: Boolean): Boolean {
        if (!openingSoundEnabled) return false
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return false
        if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) <= 0) return false
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            if (NotificationManagerCompat.from(context).currentInterruptionFilter ==
                NotificationManagerCompat.INTERRUPTION_FILTER_NONE
            ) return false
        }
        return true
    }

    fun play() {
        try {
            stop()
            val mediaPlayer = MediaPlayer.create(context, R.raw.a_glass) ?: return
            mediaPlayer.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            mediaPlayer.setOnCompletionListener { it.release() }
            player = mediaPlayer
            mediaPlayer.start()
        } catch (_: Exception) {
            // Audio is decorative; the app must remain fully usable without it.
            stop()
        }
    }

    fun stop() {
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
    }
}

/** System-level reduced motion (Animator duration scale == 0). */
fun systemReduceMotion(context: Context): Boolean {
    return try {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    } catch (_: Exception) {
        false
    }
}
