package com.example.ui.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import kotlin.math.roundToInt

class HapticController(
    private val context: Context,
    private val view: View?
) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private var lastSliderTickMs = 0L
    private var lastSliderQuantized = -1

    /**
     * Ultra-light tactile tick for standard button taps, navigation tabs, and list selections.
     */
    fun lightClick() {
        val vib = vibrator
        if (vib != null && vib.hasVibrator()) {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    vib.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    vib.vibrate(VibrationEffect.createOneShot(8L, 52))
                }
                else -> {
                    @Suppress("DEPRECATION")
                    vib.vibrate(8L)
                }
            }
        } else {
            view?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    /**
     * Distinct crisp pulse for Play/Pause, Skip Next/Previous, Loop, and Shuffle toggles.
     */
    fun playbackToggle() {
        val vib = vibrator
        if (vib != null && vib.hasVibrator()) {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    vib.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    vib.vibrate(VibrationEffect.createOneShot(18L, 145))
                }
                else -> {
                    @Suppress("DEPRECATION")
                    vib.vibrate(18L)
                }
            }
        } else {
            view?.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        }
    }

    /**
     * Detent-style micro-vibration when dragging EQ bands or Bass/Treble/Spatial sliders.
     * Quantized & throttled so dragging remains crisp and never buzzes continuously.
     */
    fun eqSliderStep(normalizedValue: Float, steps: Int = 24) {
        val quantized = (normalizedValue.coerceIn(0f, 1f) * steps).roundToInt()
        if (quantized == lastSliderQuantized) return
        val now = System.currentTimeMillis()
        if (now - lastSliderTickMs < 26L) return

        lastSliderQuantized = quantized
        lastSliderTickMs = now

        val vib = vibrator
        if (vib != null && vib.hasVibrator()) {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    vib.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    vib.vibrate(VibrationEffect.createOneShot(7L, 70))
                }
                else -> {
                    @Suppress("DEPRECATION")
                    vib.vibrate(7L)
                }
            }
        } else {
            view?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    fun resetSliderTracking() {
        lastSliderQuantized = -1
    }
}

val LocalHapticController = staticCompositionLocalOf<HapticController?> { null }

@Composable
fun rememberHapticController(): HapticController {
    val context = LocalContext.current
    val view = LocalView.current
    return remember(context, view) { HapticController(context, view) }
}
