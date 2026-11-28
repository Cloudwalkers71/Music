package com.example.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.model.SpectrumSnapshot
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.OledBlack
import com.example.ui.theme.PulseMagenta
import kotlin.math.cos
import kotlin.math.sin

private class AuroraOrbitState {
    var phase: Float = 0f
    var lastFrameNs: Long = 0L
}

/**
 * Zero-allocation 60Hz/120Hz fluid aurora mesh background.
 * Pre-caches unit radial brushes via drawWithCache and transforms them with GPU matrices
 * so zero Brush/List allocations occur during animation frames.
 */
@Composable
fun FluidAuroraBackground(
    snapshot: SpectrumSnapshot,
    frameTick: State<Long>,
    isPlaying: Boolean,
    intensityMultiplier: Float = 1f,
    modifier: Modifier = Modifier
) {
    val orbit = remember { AuroraOrbitState() }

    Spacer(
        modifier = modifier.drawWithCache {
            val violetOrb = Brush.radialGradient(
                colors = listOf(
                    ElectricViolet,
                    ElectricViolet.copy(alpha = 0.32f),
                    Color.Transparent
                ),
                center = Offset.Zero,
                radius = 1f
            )
            val cyanOrb = Brush.radialGradient(
                colors = listOf(
                    HyperCyan,
                    HyperCyan.copy(alpha = 0.28f),
                    Color.Transparent
                ),
                center = Offset.Zero,
                radius = 1f
            )
            val magentaOrb = Brush.radialGradient(
                colors = listOf(
                    PulseMagenta,
                    PulseMagenta.copy(alpha = 0.30f),
                    Color.Transparent
                ),
                center = Offset.Zero,
                radius = 1f
            )

            onDrawBehind {
                val tick = frameTick.value
                val dt = if (orbit.lastFrameNs == 0L) 0.016f
                else ((tick - orbit.lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                orbit.lastFrameNs = tick

                val bass = snapshot.bassEnergy
                val mid = snapshot.midEnergy
                val treble = snapshot.trebleEnergy
                val beat = snapshot.beatPulse

                val speed = if (isPlaying) 0.35f + bass * 0.85f + beat * 0.65f else 0.12f
                orbit.phase += dt * speed

                drawRect(color = OledBlack)

                val w = size.width
                val h = size.height
                val minDim = size.minDimension
                val baseAlpha = (if (isPlaying) 0.26f + beat * 0.22f + bass * 0.14f else 0.13f) * intensityMultiplier
                val hue = snapshot.rhythmHueNormalized

                // Orb 1: Violet/Mid Grooves
                val c1x = w * (0.28f + 0.18f * cos(orbit.phase * 0.9f))
                val c1y = h * (0.24f + 0.14f * sin(orbit.phase * 0.7f))
                val r1 = minDim * (0.64f + mid * 0.22f + beat * 0.10f)
                val violetAlpha = (baseAlpha * (0.75f + mid * 0.45f)).coerceIn(0.06f, 0.56f)
                withTransform({
                    translate(c1x, c1y)
                    scale(r1, r1, Offset.Zero)
                }) {
                    drawCircle(brush = violetOrb, radius = 1f, center = Offset.Zero, alpha = violetAlpha)
                }

                // Orb 2: Cyan/Treble Shimmer
                val c2x = w * (0.76f + 0.16f * sin(orbit.phase * 1.1f))
                val c2y = h * (0.34f + 0.18f * cos(orbit.phase * 0.85f))
                val r2 = minDim * (0.58f + treble * 0.25f)
                val cyanWeight = ((0.85f - hue) * 2.2f + treble * 0.7f).coerceIn(0.35f, 1.15f)
                val cyanAlpha = (baseAlpha * cyanWeight).coerceIn(0.06f, 0.52f)
                withTransform({
                    translate(c2x, c2y)
                    scale(r2, r2, Offset.Zero)
                }) {
                    drawCircle(brush = cyanOrb, radius = 1f, center = Offset.Zero, alpha = cyanAlpha)
                }

                // Orb 3: Magenta/Bass Drops
                val c3x = w * (0.50f + 0.24f * sin(orbit.phase * 0.65f + 1.4f))
                val c3y = h * (0.72f + 0.12f * cos(orbit.phase * 0.95f))
                val r3 = minDim * (0.68f + beat * 0.22f + bass * 0.16f)
                val bassWeight = (0.45f + bass * 0.85f + beat * 0.35f)
                val magentaAlpha = (baseAlpha * bassWeight).coerceIn(0.05f, 0.55f)
                withTransform({
                    translate(c3x, c3y)
                    scale(r3, r3, Offset.Zero)
                }) {
                    drawCircle(brush = magentaOrb, radius = 1f, center = Offset.Zero, alpha = magentaAlpha)
                }
            }
        }
    )
}
