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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.model.SpectrumSnapshot
import com.example.ui.theme.AbyssNavy
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldMint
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
 * Zero-allocation 60Hz/120Hz Liquid Glass Aurora & Caustic Silk background.
 * Pre-caches brushes and reusable Paths inside drawWithCache so zero allocations occur per frame.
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
            val skyBrush = Brush.linearGradient(
                colors = listOf(
                    OledBlack,
                    AbyssNavy,
                    Color(0xFF081B33),
                    OledBlack
                ),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height)
            )
            val cobaltOrb = Brush.radialGradient(
                colors = listOf(
                    ElectricViolet,
                    ElectricViolet.copy(alpha = 0.34f),
                    Color.Transparent
                ),
                center = Offset.Zero,
                radius = 1f
            )
            val aquaOrb = Brush.radialGradient(
                colors = listOf(
                    HyperCyan,
                    HyperCyan.copy(alpha = 0.32f),
                    Color.Transparent
                ),
                center = Offset.Zero,
                radius = 1f
            )
            val coralOrb = Brush.radialGradient(
                colors = listOf(
                    PulseMagenta,
                    PulseMagenta.copy(alpha = 0.30f),
                    Color.Transparent
                ),
                center = Offset.Zero,
                radius = 1f
            )
            val seafoamOrb = Brush.radialGradient(
                colors = listOf(
                    EmeraldMint,
                    EmeraldMint.copy(alpha = 0.24f),
                    Color.Transparent
                ),
                center = Offset.Zero,
                radius = 1f
            )
            val ribbonBrushPrimary = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    HyperCyan.copy(alpha = 0.55f),
                    ElectricViolet.copy(alpha = 0.50f),
                    PulseMagenta.copy(alpha = 0.45f),
                    Color.Transparent
                )
            )
            val ribbonBrushSecondary = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    ElectricViolet.copy(alpha = 0.45f),
                    EmeraldMint.copy(alpha = 0.42f),
                    HyperCyan.copy(alpha = 0.50f),
                    Color.Transparent
                )
            )
            val ribbonPath1 = Path()
            val ribbonPath2 = Path()

            onDrawBehind {
                val tick = frameTick.value
                val dt = if (orbit.lastFrameNs == 0L) 0.016f
                else ((tick - orbit.lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                orbit.lastFrameNs = tick

                val bass = snapshot.bassEnergy
                val mid = snapshot.midEnergy
                val treble = snapshot.trebleEnergy
                val beat = snapshot.beatPulse

                val speed = if (isPlaying) 0.36f + bass * 0.85f + beat * 0.65f else 0.14f
                orbit.phase += dt * speed

                drawRect(brush = skyBrush)

                val w = size.width
                val h = size.height
                val minDim = size.minDimension
                val baseAlpha = (if (isPlaying) 0.28f + beat * 0.20f + bass * 0.14f else 0.17f) * intensityMultiplier
                val hue = snapshot.rhythmHueNormalized

                // Orb 1: Iridescent Cobalt-Indigo Mesh
                val c1x = w * (0.24f + 0.18f * cos(orbit.phase * 0.85f))
                val c1y = h * (0.22f + 0.14f * sin(orbit.phase * 0.65f))
                val r1 = minDim * (0.68f + mid * 0.22f + beat * 0.10f)
                val cobaltAlpha = (baseAlpha * (0.80f + mid * 0.42f)).coerceIn(0.08f, 0.58f)
                withTransform({
                    translate(c1x, c1y)
                    scale(r1, r1, Offset.Zero)
                }) {
                    drawCircle(brush = cobaltOrb, radius = 1f, center = Offset.Zero, alpha = cobaltAlpha)
                }

                // Orb 2: Glacial Aqua Caustic Glow
                val c2x = w * (0.78f + 0.16f * sin(orbit.phase * 1.05f))
                val c2y = h * (0.30f + 0.16f * cos(orbit.phase * 0.82f))
                val r2 = minDim * (0.62f + treble * 0.24f)
                val aquaWeight = ((0.88f - hue) * 2.1f + treble * 0.75f).coerceIn(0.45f, 1.2f)
                val aquaAlpha = (baseAlpha * aquaWeight).coerceIn(0.08f, 0.56f)
                withTransform({
                    translate(c2x, c2y)
                    scale(r2, r2, Offset.Zero)
                }) {
                    drawCircle(brush = aquaOrb, radius = 1f, center = Offset.Zero, alpha = aquaAlpha)
                }

                // Orb 3: Liquid Rose-Coral Prism (Bass reactive)
                val c3x = w * (0.48f + 0.24f * sin(orbit.phase * 0.62f + 1.4f))
                val c3y = h * (0.74f + 0.12f * cos(orbit.phase * 0.90f))
                val r3 = minDim * (0.68f + beat * 0.22f + bass * 0.16f)
                val coralAlpha = (baseAlpha * (0.42f + bass * 0.82f + beat * 0.32f)).coerceIn(0.07f, 0.54f)
                withTransform({
                    translate(c3x, c3y)
                    scale(r3, r3, Offset.Zero)
                }) {
                    drawCircle(brush = coralOrb, radius = 1f, center = Offset.Zero, alpha = coralAlpha)
                }

                // Orb 4: Bioluminescent Seafoam Refraction
                val c4x = w * (0.18f + 0.16f * sin(orbit.phase * 0.72f + 2.6f))
                val c4y = h * (0.58f + 0.14f * cos(orbit.phase * 0.60f + 0.9f))
                val r4 = minDim * (0.50f + treble * 0.18f)
                val seafoamAlpha = (baseAlpha * (0.45f + treble * 0.55f)).coerceIn(0.05f, 0.42f)
                withTransform({
                    translate(c4x, c4y)
                    scale(r4, r4, Offset.Zero)
                }) {
                    drawCircle(brush = seafoamOrb, radius = 1f, center = Offset.Zero, alpha = seafoamAlpha)
                }

                // Flowing Liquid Silk Ribbons across the glass depth
                val amp1 = h * (0.045f + mid * 0.04f + beat * 0.025f)
                val baseY1 = h * 0.44f
                ribbonPath1.reset()
                ribbonPath1.moveTo(-w * 0.05f, baseY1 + sin(orbit.phase) * amp1)
                ribbonPath1.cubicTo(
                    w * 0.28f, baseY1 - amp1 * 1.4f * cos(orbit.phase * 0.9f),
                    w * 0.65f, baseY1 + amp1 * 1.5f * sin(orbit.phase * 1.1f),
                    w * 1.05f, baseY1 - amp1 * cos(orbit.phase * 0.7f)
                )

                val amp2 = h * (0.040f + bass * 0.045f)
                val baseY2 = h * 0.62f
                ribbonPath2.reset()
                ribbonPath2.moveTo(-w * 0.05f, baseY2 - cos(orbit.phase * 0.8f) * amp2)
                ribbonPath2.cubicTo(
                    w * 0.35f, baseY2 + amp2 * 1.5f * sin(orbit.phase * 0.75f + 1.0f),
                    w * 0.72f, baseY2 - amp2 * 1.3f * cos(orbit.phase * 0.95f),
                    w * 1.05f, baseY2 + amp2 * sin(orbit.phase * 0.85f)
                )

                val ribbonAlpha = ((if (isPlaying) 0.24f + beat * 0.22f else 0.14f) * intensityMultiplier)
                    .coerceIn(0.08f, 0.48f)

                drawPath(
                    path = ribbonPath1,
                    brush = ribbonBrushPrimary,
                    alpha = ribbonAlpha,
                    style = Stroke(width = minDim * 0.14f, cap = StrokeCap.Round)
                )
                drawPath(
                    path = ribbonPath1,
                    brush = ribbonBrushPrimary,
                    alpha = (ribbonAlpha * 1.15f).coerceIn(0f, 0.55f),
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                )
                drawPath(
                    path = ribbonPath2,
                    brush = ribbonBrushSecondary,
                    alpha = ribbonAlpha * 0.9f,
                    style = Stroke(width = minDim * 0.11f, cap = StrokeCap.Round)
                )
            }
        }
    )
}
