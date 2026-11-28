package com.example.audio

import android.media.audiofx.Visualizer
import com.example.model.SpectrumSnapshot
import com.example.player.PlaybackSessionBus
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin

class VisualizerAnalyzer {

    val snapshot = SpectrumSnapshot(binCount = 48)

    private var visualizer: Visualizer? = null
    private var attachedSessionId: Int = 0
    private val rawBins = FloatArray(48)
    private var runningBassAvg = 0.15f
    private var synthPhase = 0f
    private var lastLiveFftTimestampNs = 0L

    @Synchronized
    fun attachIfPermitted(sessionId: Int, hasRecordAudioPermission: Boolean) {
        if (!hasRecordAudioPermission || sessionId <= 0) {
            release()
            return
        }
        if (sessionId == attachedSessionId && visualizer != null) return

        release()
        attachedSessionId = sessionId

        runCatching {
            val sizeRange = Visualizer.getCaptureSizeRange()
            val captureSize = 256.coerceIn(sizeRange[0], sizeRange[1])
            val vis = Visualizer(sessionId).apply {
                this.captureSize = captureSize
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            visualizer: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) = Unit

                        override fun onFftDataCapture(
                            visualizer: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (fft != null) {
                                processFftBytes(fft)
                            }
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    false,
                    true
                )
                enabled = true
            }
            visualizer = vis
            snapshot.isLiveHardwareFft = true
        }.onFailure {
            visualizer = null
            snapshot.isLiveHardwareFft = false
        }
    }

    private fun processFftBytes(fft: ByteArray) {
        val n = fft.size / 2
        if (n < 4) return

        var nonZeroFound = false
        val binCount = rawBins.size

        for (i in 0 until binCount) {
            // Logarithmic frequency mapping for human-ear musical balance
            val t0 = i.toFloat() / binCount
            val t1 = (i + 1).toFloat() / binCount
            val startIdx = (1f + (n - 2) * t0.pow(1.65f)).toInt().coerceIn(1, n - 1)
            val endIdx = (1f + (n - 2) * t1.pow(1.65f)).toInt().coerceIn(startIdx, n - 1)

            var peak = 0f
            for (k in startIdx..endIdx) {
                val real = fft[2 * k].toFloat()
                val imag = if (2 * k + 1 < fft.size) fft[2 * k + 1].toFloat() else 0f
                val mag = hypot(real, imag)
                if (mag > 0.5f) nonZeroFound = true
                if (mag > peak) peak = mag
            }
            // Compress dynamic range logarithmically for punchy visual response
            val normalized = (ln(1f + peak) / ln(1f + 92f)).coerceIn(0f, 1f)
            rawBins[i] = normalized
        }

        if (nonZeroFound) {
            lastLiveFftTimestampNs = System.nanoTime()
            snapshot.isLiveHardwareFft = true
        }
    }

    /**
     * Frame-rate-independent animation step called at display refresh rate (60Hz or 120Hz).
     */
    fun stepFrame(
        dtSeconds: Float,
        isPlaying: Boolean,
        bassGainHint: Float,
        trebleGainHint: Float
    ) {
        val dt = dtSeconds.coerceIn(0.001f, 0.05f)
        val nowNs = System.nanoTime()
        val hasRecentHardwareFft = snapshot.isLiveHardwareFft &&
            (nowNs - lastLiveFftTimestampNs) < 350_000_000L

        if (isPlaying && !hasRecentHardwareFft) {
            synthesizeHarmonicSpectrum(dt, bassGainHint, trebleGainHint)
        } else if (!isPlaying) {
            // Gentle idle decay when paused
            for (i in rawBins.indices) {
                rawBins[i] = 0f
            }
        }

        // Exponential attack/release smoothing normalized by dt so 120Hz & 60Hz feel identical
        val attackAlpha = 1f - kotlin.math.exp(-26f * dt)
        val releaseAlpha = 1f - kotlin.math.exp(-11f * dt)

        val bins = snapshot.bins
        var bassSum = 0f
        var midSum = 0f
        var trebleSum = 0f

        for (i in bins.indices) {
            val target = if (isPlaying) rawBins[i] else 0f
            val alpha = if (target > bins[i]) attackAlpha else releaseAlpha
            bins[i] += (target - bins[i]) * alpha

            when {
                i < 10 -> bassSum += bins[i]
                i < 28 -> midSum += bins[i]
                else -> trebleSum += bins[i]
            }
        }

        val bass = (bassSum / 10f).coerceIn(0f, 1f)
        val mid = (midSum / 18f).coerceIn(0f, 1f)
        val treble = (trebleSum / 20f).coerceIn(0f, 1f)

        snapshot.bassEnergy = bass
        snapshot.midEnergy = mid
        snapshot.trebleEnergy = treble

        // Beat onset detection: spikes when bass jumps above moving average
        val avgAlpha = 1f - kotlin.math.exp(-3.5f * dt)
        runningBassAvg += (bass - runningBassAvg) * avgAlpha
        val onset = ((bass - runningBassAvg) * 3.4f).coerceIn(0f, 1f)
        val beatDecay = 1f - kotlin.math.exp(-10f * dt)
        snapshot.beatPulse = if (onset > snapshot.beatPulse) {
            onset
        } else {
            snapshot.beatPulse + (onset - snapshot.beatPulse) * beatDecay
        }

        // Dynamic rhythm hue:
        // Heavy bass -> Pulse Magenta (~0.90), Mid groove -> Electric Violet (~0.73), Crisp highs -> Hyper Cyan (~0.52)
        val total = (bass + mid + treble).coerceAtLeast(0.01f)
        val targetHue = ((bass * 0.92f) + (mid * 0.74f) + (treble * 0.51f)) / total
        val hueAlpha = 1f - kotlin.math.exp(-5f * dt)
        snapshot.rhythmHueNormalized += (targetHue - snapshot.rhythmHueNormalized) * hueAlpha
    }

    private fun synthesizeHarmonicSpectrum(
        dt: Float,
        bassGainHint: Float,
        trebleGainHint: Float
    ) {
        val posSec = PlaybackSessionBus.currentPositionMs / 1000f
        val seed = abs(PlaybackSessionBus.activeTrackSeed.value % 997L).toFloat()
        synthPhase += dt * (2.2f + (seed % 5f) * 0.18f)

        val bpmFactor = 2.0f + ((seed % 7f) * 0.12f)
        val beatWave = (0.5f + 0.5f * sin(posSec * PI.toFloat() * bpmFactor)).pow(3.2f)
        val subGroove = 0.5f + 0.5f * cos(synthPhase * 1.4f + posSec * 1.7f)

        for (i in rawBins.indices) {
            val norm = i.toFloat() / rawBins.size
            val harmonic = 0.5f + 0.5f * sin(norm * 14f - synthPhase * 2.5f + seed * 0.1f)
            val ripple = 0.5f + 0.5f * cos(norm * 27f + synthPhase * 3.8f)

            val bandWeight = when {
                norm < 0.22f -> (0.45f + 0.55f * beatWave) * (0.75f + bassGainHint * 0.45f)
                norm < 0.60f -> (0.30f + 0.45f * subGroove + 0.25f * harmonic)
                else -> (0.20f + 0.50f * ripple * harmonic) * (0.75f + trebleGainHint * 0.45f)
            }
            rawBins[i] = (bandWeight * (0.62f + 0.38f * beatWave)).coerceIn(0.05f, 1f)
        }
    }

    @Synchronized
    fun release() {
        runCatching {
            visualizer?.enabled = false
            visualizer?.release()
        }
        visualizer = null
        attachedSessionId = 0
        snapshot.isLiveHardwareFft = false
    }
}
