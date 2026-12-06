package com.airmouse.app.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class HapticFeedbackHelper(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun click(enabled: Boolean) {
        if (!enabled) return
        vibrate(durationMs = 14L, amplitude = 95)
    }

    fun heavyClick(enabled: Boolean) {
        if (!enabled) return
        vibrate(durationMs = 26L, amplitude = 150)
    }

    private fun vibrate(durationMs: Long, amplitude: Int) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        runCatching {
            vib.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
        }
    }
}
