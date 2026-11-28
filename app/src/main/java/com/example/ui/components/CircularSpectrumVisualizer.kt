package com.example.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.model.SpectrumSnapshot
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.PulseMagenta
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private class RingRotationState {
    var angleRad: Float = 0f
    var lastFrameNs: Long = 0L
}

/**
 * Optimized Circular Spectrum Visualizer using drawWithCache to reuse sweep gradients
 * and zero-allocation color math across 60Hz/120Hz frames.
 */
@Composable
fun CircularSpectrumVisualizer(
    snapshot: SpectrumSnapshot,
    frameTick: State<Long>,
    isPlaying: Boolean,
    innerRadiusFraction: Float = 0.62f,
    modifier: Modifier = Modifier
) {
    val rotation = remember { RingRotationState() }

    Spacer(
        modifier = modifier.drawWithCache {
            val center = Offset(size.width / 2f, size.height / 2f)
            val sweepBrush = Brush.sweepGradient(
                colors = listOf(PulseMagenta, ElectricViolet, HyperCyan, ElectricViolet, PulseMagenta),
                center = center
            )

            onDrawBehind {
                val tick = frameTick.value
                val dt = if (rotation.lastFrameNs == 0L) 0.016f
                else ((tick - rotation.lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                rotation.lastFrameNs = tick

                val bass = snapshot.bassEnergy
                val mid = snapshot.midEnergy
                val treble = snapshot.trebleEnergy
                val beat = snapshot.beatPulse

                rotation.angleRad += dt * (if (isPlaying) 0.25f + mid * 0.45f else 0.04f)

                val maxRadius = size.minDimension / 2f
                val baseRadius = maxRadius * innerRadiusFraction + (beat * maxRadius * 0.035f)

                val (primaryColor, secondaryColor) = computeRhythmColors(
                    bassEnergy = bass,
                    midEnergy = mid,
                    trebleEnergy = treble,
                    hueNormalized = snapshot.rhythmHueNormalized
                )

                drawCircle(
                    brush = sweepBrush,
                    radius = baseRadius - 4f,
                    center = center,
                    alpha = if (isPlaying) 0.45f + beat * 0.45f else 0.22f,
                    style = Stroke(width = 3.5f + beat * 3f)
                )

                val bins = snapshot.bins
                val halfCount = bins.size
                val totalBars = halfCount * 2
                val maxBarLength = (maxRadius - baseRadius) * 0.88f
                val strokeWidth = ((2f * PI.toFloat() * baseRadius) / totalBars * 0.56f).coerceIn(3f, 8f)
                val stepAngle = (2f * PI.toFloat()) / totalBars
                val baseAngleOffset = -(PI.toFloat() / 2f) + rotation.angleRad

                for (i in 0 until totalBars) {
                    val binIdx = if (i < halfCount) i else (totalBars - 1 - i)
                    val energy = bins[binIdx].coerceIn(0.03f, 1f)
                    val angle = i * stepAngle + baseAngleOffset

                    val cosA = cos(angle)
                    val sinA = sin(angle)

                    val barLen = maxBarLength * (0.08f + energy * 0.92f)
                    val startX = center.x + cosA * baseRadius
                    val startY = center.y + sinA * baseRadius
                    val endX = center.x + cosA * (baseRadius + barLen)
                    val endY = center.y + sinA * (baseRadius + barLen)

                    val binRatio = binIdx.toFloat() / halfCount
                    val barColor = when {
                        binRatio < 0.28f -> lerpColor(PulseMagenta, primaryColor, energy)
                        binRatio < 0.65f -> lerpColor(primaryColor, secondaryColor, energy)
                        else -> lerpColor(HyperCyan, secondaryColor, 1f - energy * 0.5f)
                    }

                    drawLine(
                        color = barColor.copy(alpha = (0.48f + energy * 0.52f).coerceIn(0f, 1f)),
                        start = Offset(startX, startY),
                        end = Offset(endX, endY),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    )
}
