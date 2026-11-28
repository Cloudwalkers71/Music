package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Color
import com.example.audio.VisualizerAnalyzer
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.PulseMagenta

/**
 * Steps the VisualizerAnalyzer in lockstep with the display refresh rate (60Hz or 120Hz)
 * using frame-delta nanoseconds, returning a monotonically increasing frame tick that
 * is read strictly inside draw lambdas to avoid Compose tree recompositions.
 */
@Composable
fun rememberRhythmFrameTick(
    analyzer: VisualizerAnalyzer,
    isPlaying: Boolean,
    bassGainHint: Float,
    trebleGainHint: Float,
    enabled: Boolean = true
): State<Long> {
    val frameTick = remember { mutableLongStateOf(0L) }
    val playingState by rememberUpdatedState(isPlaying)
    val bassHintState by rememberUpdatedState(bassGainHint)
    val trebleHintState by rememberUpdatedState(trebleGainHint)

    LaunchedEffect(analyzer, enabled) {
        if (!enabled) return@LaunchedEffect
        var lastFrameNs = 0L
        while (true) {
            withFrameNanos { frameTimeNs ->
                if (lastFrameNs != 0L) {
                    val dt = (frameTimeNs - lastFrameNs) / 1_000_000_000f
                    analyzer.stepFrame(
                        dtSeconds = dt,
                        isPlaying = playingState,
                        bassGainHint = bassHintState,
                        trebleGainHint = trebleHintState
                    )
                }
                lastFrameNs = frameTimeNs
                frameTick.longValue = frameTimeNs
            }
        }
    }
    return frameTick
}

/**
 * Computes a vivid rhythm-reactive primary and secondary neon color pair from live spectral energy.
 */
fun computeRhythmColors(
    bassEnergy: Float,
    midEnergy: Float,
    trebleEnergy: Float,
    hueNormalized: Float
): Pair<Color, Color> {
    // Interpolate dynamically between Cyan (highs), Violet (mids), and Magenta (bass drops)
    val bassWeight = bassEnergy.coerceIn(0f, 1f)
    val trebleWeight = trebleEnergy.coerceIn(0f, 1f)
    val primary = when {
        hueNormalized > 0.80f -> lerpColor(ElectricViolet, PulseMagenta, ((hueNormalized - 0.80f) / 0.15f).coerceIn(0f, 1f))
        hueNormalized < 0.64f -> lerpColor(HyperCyan, ElectricViolet, ((hueNormalized - 0.48f) / 0.16f).coerceIn(0f, 1f))
        else -> lerpColor(ElectricViolet, PulseMagenta, (bassWeight * 0.65f).coerceIn(0f, 1f))
    }
    val secondary = lerpColor(HyperCyan, PulseMagenta, (bassWeight * 0.55f + (1f - trebleWeight) * 0.25f).coerceIn(0f, 1f))
    return primary to secondary
}

fun lerpColor(start: Color, stop: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (stop.red - start.red) * t,
        green = start.green + (stop.green - start.green) * t,
        blue = start.blue + (stop.blue - start.blue) * t,
        alpha = start.alpha + (stop.alpha - start.alpha) * t
    )
}
