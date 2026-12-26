package com.dominotactico.app.audio

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log

/**
 * Native haptic feedback compatible from Android 8.0 (API 26) through Android 17 (API 37).
 */
class DominoHaptics(context: Context) {
    @Volatile
    var enabled: Boolean = true

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (e: Exception) {
        Log.w("DominoHaptics", "Vibrador no disponible: ${e.message}")
        null
    }

    fun tick() = vibrateOneShot(durationMs = 14L, amplitude = 75)

    fun placeTile(isDouble: Boolean) {
        if (isDouble) {
            vibrateWaveform(longArrayOf(0L, 28L, 35L, 22L), intArrayOf(0, 175, 0, 125))
        } else {
            vibrateOneShot(durationMs = 24L, amplitude = 135)
        }
    }

    fun passKnock() = vibrateWaveform(
        longArrayOf(0L, 24L, 55L, 24L),
        intArrayOf(0, 130, 0, 130)
    )

    fun roundEnd() = vibrateWaveform(
        longArrayOf(0L, 36L, 45L, 42L, 45L, 58L),
        intArrayOf(0, 160, 0, 190, 0, 220)
    )

    private fun vibrateOneShot(durationMs: Long, amplitude: Int) {
        if (!enabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            val amp = if (v.hasAmplitudeControl()) amplitude else VibrationEffect.DEFAULT_AMPLITUDE
            v.vibrate(VibrationEffect.createOneShot(durationMs, amp))
        } catch (e: Exception) {
            Log.w("DominoHaptics", "No se pudo ejecutar vibración: ${e.message}")
        }
    }

    private fun vibrateWaveform(timings: LongArray, amplitudes: IntArray) {
        if (!enabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            val effect = if (v.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(timings, amplitudes, -1)
            } else {
                VibrationEffect.createWaveform(timings, -1)
            }
            v.vibrate(effect)
        } catch (e: Exception) {
            Log.w("DominoHaptics", "No se pudo ejecutar patrón háptico: ${e.message}")
        }
    }
}
