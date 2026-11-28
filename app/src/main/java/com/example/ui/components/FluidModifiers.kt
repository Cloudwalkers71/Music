package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.SpectrumSnapshot
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassHighlight
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.PulseMagenta

/**
 * Adds liquid spring press compression to any interactive component using graphicsLayer
 * (zero layout invalidation, buttery 60Hz/120Hz).
 */
fun Modifier.fluidPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.955f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "fluidPressScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Applies translucent frosted Liquid Glass styling with a top-left specular sheen
 * and a subtle refractive rim highlight.
 */
fun Modifier.liquidGlass(
    shape: Shape,
    baseColor: Color = GlassSurface,
    accentRim: Color? = null,
    borderWidth: Dp = 1.dp
): Modifier = this
    .clip(shape)
    .background(
        brush = Brush.linearGradient(
            colors = listOf(
                GlassHighlight.copy(alpha = 0.14f),
                baseColor,
                baseColor.copy(alpha = (baseColor.alpha * 0.92f).coerceIn(0f, 1f))
            )
        ),
        shape = shape
    )
    .border(
        width = borderWidth,
        brush = Brush.linearGradient(
            colors = listOf(
                accentRim?.copy(alpha = 0.65f) ?: Color.White.copy(alpha = 0.28f),
                accentRim?.copy(alpha = 0.25f) ?: GlassBorder,
                ElectricViolet.copy(alpha = 0.18f)
            )
        ),
        shape = shape
    )

private class PeakHoldState(barCount: Int) {
    val peaks = FloatArray(barCount)
    val peakVelocities = FloatArray(barCount)
    var lastFrameNs: Long = 0L
}

/**
 * Studio-grade Live Equalizer Bar Spectrum with floating peak-hold caps and mirror reflection,
 * driven by frame-delta physics for identical fluidity at 60Hz and 120Hz.
 */
@Composable
fun LiveEqualizerBarsCanvas(
    snapshot: SpectrumSnapshot,
    frameTick: State<Long>,
    isPlaying: Boolean,
    barCount: Int = 28,
    showMirrorReflection: Boolean = true,
    modifier: Modifier = Modifier
) {
    val peakState = remember(barCount) { PeakHoldState(barCount) }

    Spacer(
        modifier = modifier.drawWithCache {
            val barBrush = Brush.verticalGradient(
                colors = listOf(PulseMagenta, ElectricViolet, HyperCyan)
            )
            val reflectionBrush = Brush.verticalGradient(
                colors = listOf(
                    HyperCyan.copy(alpha = 0.28f),
                    ElectricViolet.copy(alpha = 0.08f),
                    Color.Transparent
                )
            )

            onDrawBehind {
                val tick = frameTick.value
                val dt = if (peakState.lastFrameNs == 0L) 0.016f
                else ((tick - peakState.lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                peakState.lastFrameNs = tick

                val w = size.width
                val h = size.height
                val mainHeight = if (showMirrorReflection) h * 0.76f else h
                val reflectionHeight = h - mainHeight

                val gap = (w / barCount) * 0.30f
                val barW = ((w - gap * (barCount - 1)) / barCount).coerceAtLeast(3f)
                val radius = barW / 2f

                val bins = snapshot.bins
                val binCount = bins.size
                val beat = snapshot.beatPulse
                val (primary, secondary) = computeRhythmColors(
                    bassEnergy = snapshot.bassEnergy,
                    midEnergy = snapshot.midEnergy,
                    trebleEnergy = snapshot.trebleEnergy,
                    hueNormalized = snapshot.rhythmHueNormalized
                )

                for (i in 0 until barCount) {
                    val binStart = (i * binCount) / barCount
                    val binEnd = (((i + 1) * binCount) / barCount).coerceAtLeast(binStart + 1)
                    var energySum = 0f
                    for (b in binStart until binEnd) {
                        energySum += bins[b]
                    }
                    val rawEnergy = (energySum / (binEnd - binStart)).coerceIn(0.05f, 1f)
                    val energy = if (isPlaying) rawEnergy else 0.08f

                    // Frame-rate-independent peak-hold gravity physics
                    val prevPeak = peakState.peaks[i]
                    if (energy >= prevPeak) {
                        peakState.peaks[i] = energy
                        peakState.peakVelocities[i] = 0f
                    } else {
                        peakState.peakVelocities[i] += 1.85f * dt
                        peakState.peaks[i] = (prevPeak - peakState.peakVelocities[i] * dt)
                            .coerceAtLeast(energy)
                    }

                    val barH = (mainHeight * energy).coerceAtLeast(4f)
                    val x = i * (barW + gap)
                    val y = mainHeight - barH

                    // Active equalizer bar
                    drawRoundRect(
                        brush = barBrush,
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(radius, radius),
                        alpha = if (isPlaying) (0.72f + energy * 0.28f) else 0.35f
                    )

                    // Floating peak-hold cap
                    val peakY = (mainHeight - mainHeight * peakState.peaks[i] - 4f)
                        .coerceIn(0f, mainHeight - 3f)
                    val capColor = if (i < barCount / 3) PulseMagenta else if (i < (barCount * 2) / 3) primary else secondary
                    drawRoundRect(
                        color = capColor.copy(alpha = if (isPlaying) 0.95f else 0.35f),
                        topLeft = Offset(x, peakY),
                        size = Size(barW, 3.2f),
                        cornerRadius = CornerRadius(radius, radius)
                    )

                    // Mirror reflection beneath baseline
                    if (showMirrorReflection && reflectionHeight > 2f) {
                        val refH = (reflectionHeight * energy * 0.85f).coerceAtLeast(2f)
                        drawRoundRect(
                            brush = reflectionBrush,
                            topLeft = Offset(x, mainHeight + 2f),
                            size = Size(barW, refH),
                            cornerRadius = CornerRadius(radius, radius),
                            alpha = (0.35f + beat * 0.25f).coerceIn(0.15f, 0.65f)
                        )
                    }
                }
            }
        }
    )
}
