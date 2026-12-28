package org.openokeyboard.input

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class KeyFeedbackManager(context: Context) {

    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    enum class SoundKind { STANDARD, SPACE, DELETE, ENTER }

    fun performKeyFeedback(vibrationPercent: Int, soundPercent: Int, kind: SoundKind = SoundKind.STANDARD) {
        if (vibrationPercent > 0) vibrate(vibrationPercent)
        if (soundPercent > 0) playClick(soundPercent, kind)
    }

    private fun vibrate(percent: Int) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        val clamped = percent.coerceIn(1, 100)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val ms = (8L + clamped * 0.35f).toLong().coerceIn(8L, 45L)
                val amp = (clamped * 2.55f).toInt().coerceIn(1, 255)
                vib.vibrate(VibrationEffect.createOneShot(ms, amp))
            } else {
                val ms = (8L + clamped * 0.30f).toLong().coerceIn(8L, 40L)
                @Suppress("DEPRECATION")
                vib.vibrate(ms)
            }
        }
    }

    private fun playClick(percent: Int, kind: SoundKind) {
        val am = audioManager ?: return
        if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val effect = when (kind) {
            SoundKind.STANDARD -> AudioManager.FX_KEYPRESS_STANDARD
            SoundKind.SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR
            SoundKind.DELETE -> AudioManager.FX_KEYPRESS_DELETE
            SoundKind.ENTER -> AudioManager.FX_KEYPRESS_RETURN
        }
        val volume = (percent.coerceIn(1, 100) / 100f)
        runCatching { am.playSoundEffect(effect, volume) }
    }
}
