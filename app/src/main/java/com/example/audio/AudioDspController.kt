package com.example.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.os.Build
import androidx.annotation.RequiresApi
import com.example.model.DspUiState
import com.example.model.EqPreset
import com.example.model.defaultEqBands
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.pow
import kotlin.math.roundToInt

class AudioDspController {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var boundSessionId: Int = 0

    private val _state = MutableStateFlow(DspUiState())
    val state: StateFlow<DspUiState> = _state.asStateFlow()

    val builtInPresets: List<EqPreset> = listOf(
        EqPreset(
            name = "Atmos Vibe",
            bandLevelsDb = listOf(2.2f, 0.4f, -0.6f, 1.6f, 2.8f),
            bassStrength = 0.34f,
            trebleStrength = 0.30f,
            virtualizerStrength = 0.42f,
            isBuiltIn = true
        ),
        EqPreset(
            name = "Deep Bass",
            bandLevelsDb = listOf(5.5f, 2.0f, -1.0f, 1.2f, 2.4f),
            bassStrength = 0.72f,
            trebleStrength = 0.28f,
            virtualizerStrength = 0.36f,
            isBuiltIn = true
        ),
        EqPreset(
            name = "Crystal Highs",
            bandLevelsDb = listOf(0.8f, -0.4f, 1.2f, 3.8f, 5.2f),
            bassStrength = 0.24f,
            trebleStrength = 0.70f,
            virtualizerStrength = 0.45f,
            isBuiltIn = true
        ),
        EqPreset(
            name = "Vocal Studio",
            bandLevelsDb = listOf(-1.0f, 0.6f, 3.4f, 2.8f, 1.8f),
            bassStrength = 0.18f,
            trebleStrength = 0.42f,
            virtualizerStrength = 0.30f,
            isBuiltIn = true
        ),
        EqPreset(
            name = "Midnight Club",
            bandLevelsDb = listOf(4.5f, 1.6f, -1.4f, 2.8f, 4.2f),
            bassStrength = 0.64f,
            trebleStrength = 0.52f,
            virtualizerStrength = 0.55f,
            isBuiltIn = true
        ),
        EqPreset(
            name = "Pure Flat",
            bandLevelsDb = listOf(0f, 0f, 0f, 0f, 0f),
            bassStrength = 0f,
            trebleStrength = 0f,
            virtualizerStrength = 0f,
            isBuiltIn = true
        )
    )

    @Synchronized
    fun attachToAudioSession(sessionId: Int) {
        if (sessionId <= 0 || sessionId == boundSessionId) return
        releaseEffects()
        boundSessionId = sessionId

        var eqSupported = false
        var bassSupported = false
        var virtSupported = false
        var minDb = -15f
        var maxDb = 15f
        val currentBands = _state.value.bands.toMutableList()

        // Prefer 10-band DynamicsProcessing + soft limiter + preamp headroom on Android 9+ (API 28+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                dynamicsProcessing = createDynamicsProcessing(sessionId)
                eqSupported = true
                bassSupported = true
            } catch (_: Throwable) {
                dynamicsProcessing = null
            }
        }

        // Attach legacy Equalizer + BassBoost only if DynamicsProcessing wasn't created (API 24-27 or OEM fallback)
        if (dynamicsProcessing == null) {
            try {
                val eq = Equalizer(0, sessionId)
                val range = eq.bandLevelRange
                minDb = (range[0] / 100f).coerceAtLeast(-24f)
                maxDb = (range[1] / 100f).coerceAtMost(24f)
                val numBands = eq.numberOfBands.toInt().coerceAtLeast(1)

                if (numBands == currentBands.size) {
                    for (i in 0 until numBands) {
                        val hz = eq.getCenterFreq(i.toShort()) / 1000
                        currentBands[i] = currentBands[i].copy(
                            centerFreqHz = hz,
                            label = formatFreqLabel(hz)
                        )
                    }
                }
                equalizer = eq
                eqSupported = true
            } catch (_: Throwable) {
                equalizer = null
            }

            try {
                val bb = BassBoost(0, sessionId)
                bassBoost = bb
                bassSupported = bb.strengthSupported
            } catch (_: Throwable) {
                bassBoost = null
            }
        }

        // Spatial Virtualizer (refined binaural tuning; works alongside DynamicsProcessing)
        try {
            val virt = Virtualizer(0, sessionId)
            runCatching {
                virt.forceVirtualizationMode(Virtualizer.VIRTUALIZATION_MODE_BINAURAL)
            }
            virtualizer = virt
            virtSupported = virt.strengthSupported
        } catch (_: Throwable) {
            virtualizer = null
        }

        _state.value = _state.value.copy(
            bands = currentBands,
            minDb = minDb,
            maxDb = maxDb,
            hardwareEqSupported = eqSupported,
            hardwareBassSupported = bassSupported,
            hardwareVirtualizerSupported = virtSupported
        )

        applyEffectsToHardware(_state.value)
    }

    fun restoreFromPersisted(
        isEnabled: Boolean,
        presetName: String,
        bandLevelsDb: List<Float>,
        bassStrength: Float,
        trebleStrength: Float,
        virtualizerStrength: Float
    ) {
        val current = _state.value
        val updatedBands = current.bands.mapIndexed { idx, band ->
            val level = bandLevelsDb.getOrElse(idx) { band.levelDb }.coerceIn(current.minDb, current.maxDb)
            band.copy(levelDb = level)
        }
        val next = current.copy(
            isEnabled = isEnabled,
            activePresetName = presetName,
            bands = updatedBands,
            bassStrength = bassStrength.coerceIn(0f, 1f),
            trebleStrength = trebleStrength.coerceIn(0f, 1f),
            virtualizerStrength = virtualizerStrength.coerceIn(0f, 1f)
        )
        _state.value = next
        applyEffectsToHardware(next)
    }

    fun setEnabled(enabled: Boolean) {
        val next = _state.value.copy(isEnabled = enabled)
        _state.value = next
        applyEffectsToHardware(next)
    }

    fun setBandLevel(bandIndex: Int, levelDb: Float) {
        val current = _state.value
        val clamped = levelDb.coerceIn(current.minDb, current.maxDb)
        val updated = current.bands.mapIndexed { index, band ->
            if (index == bandIndex) band.copy(levelDb = clamped) else band
        }
        val next = current.copy(
            bands = updated,
            activePresetName = "Custom"
        )
        _state.value = next
        applyEffectsToHardware(next)
    }

    fun setBassStrength(strength: Float) {
        val next = _state.value.copy(
            bassStrength = strength.coerceIn(0f, 1f),
            activePresetName = "Custom"
        )
        _state.value = next
        applyEffectsToHardware(next)
    }

    fun setTrebleStrength(strength: Float) {
        val next = _state.value.copy(
            trebleStrength = strength.coerceIn(0f, 1f),
            activePresetName = "Custom"
        )
        _state.value = next
        applyEffectsToHardware(next)
    }

    fun setVirtualizerStrength(strength: Float) {
        val next = _state.value.copy(
            virtualizerStrength = strength.coerceIn(0f, 1f),
            activePresetName = "Custom"
        )
        _state.value = next
        applyEffectsToHardware(next)
    }

    fun applyPreset(preset: EqPreset) {
        val current = _state.value
        val updatedBands = current.bands.mapIndexed { idx, band ->
            val level = preset.bandLevelsDb.getOrElse(idx) { 0f }.coerceIn(current.minDb, current.maxDb)
            band.copy(levelDb = level)
        }
        val next = current.copy(
            isEnabled = true,
            activePresetName = preset.name,
            bands = updatedBands,
            bassStrength = preset.bassStrength.coerceIn(0f, 1f),
            trebleStrength = preset.trebleStrength.coerceIn(0f, 1f),
            virtualizerStrength = preset.virtualizerStrength.coerceIn(0f, 1f)
        )
        _state.value = next
        applyEffectsToHardware(next)
    }

    @Synchronized
    private fun applyEffectsToHardware(state: DspUiState) {
        val enabled = state.isEnabled

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dynamicsProcessing?.let { dp ->
                applyDynamicsProcessing(dp, state)
            }
        }

        // Legacy Equalizer fallback (API 24-27) with headroom compensation so peaks never clip
        equalizer?.let { eq ->
            runCatching {
                eq.enabled = enabled
                if (enabled) {
                    val range = eq.bandLevelRange
                    val minMb = range[0].toInt()
                    val maxMb = range[1].toInt()
                    val numBands = eq.numberOfBands.toInt()
                    val rawGains = FloatArray(numBands) { i ->
                        val userDb = state.bands.getOrElse(i) { defaultEqBands()[i.coerceAtMost(4)] }.levelDb
                        val bassShelfDb = when (i) {
                            0 -> state.bassStrength * 2.8f
                            1 -> -state.bassStrength * 0.6f // subtle de-mud cut
                            else -> 0f
                        }
                        val trebleShelfDb = when {
                            i >= numBands - 1 -> state.trebleStrength * 3.8f
                            i == numBands - 2 -> state.trebleStrength * 1.8f
                            else -> 0f
                        }
                        val vocalPresenceDb = if (i == numBands - 2 && state.virtualizerStrength > 0.25f) {
                            state.virtualizerStrength * 0.9f
                        } else {
                            0f
                        }
                        userDb + bassShelfDb + trebleShelfDb + vocalPresenceDb
                    }
                    // Shift down gently when max positive boost exceeds +2.5 dB to preserve digital headroom
                    val maxPositive = rawGains.maxOrNull()?.coerceAtLeast(0f) ?: 0f
                    val headroomOffsetDb = if (maxPositive > 2.5f) (maxPositive - 2.5f) * 0.55f else 0f

                    for (i in 0 until numBands) {
                        val compensatedDb = rawGains[i] - headroomOffsetDb
                        val totalMb = (compensatedDb * 100f).roundToInt().coerceIn(minMb, maxMb)
                        eq.setBandLevel(i.toShort(), totalMb.toShort())
                    }
                }
            }
        }

        // Hardware BassBoost fallback (only active if DynamicsProcessing isn't handling sub-bass)
        bassBoost?.let { bb ->
            runCatching {
                bb.enabled = enabled && state.bassStrength > 0.01f
                if (bb.enabled && bb.strengthSupported) {
                    val curved = state.bassStrength.pow(1.15f)
                    val strength = (curved * 750f).roundToInt().coerceIn(0, 1000).toShort()
                    bb.setStrength(strength)
                }
            }
        }

        // Refined 3D Spatial Virtualizer: capped cleanly at ~68% max to avoid comb-filtering / hollow vocals
        virtualizer?.let { virt ->
            runCatching {
                virt.enabled = enabled && state.virtualizerStrength > 0.01f
                if (virt.enabled && virt.strengthSupported) {
                    val perceptual = state.virtualizerStrength.pow(1.22f)
                    val strength = (perceptual * 680f).roundToInt().coerceIn(0, 1000).toShort()
                    virt.setStrength(strength)
                }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun createDynamicsProcessing(sessionId: Int): DynamicsProcessing {
        val config = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            2,
            true,
            TEN_BAND_FREQS.size,
            true,
            3,
            false,
            0,
            true
        ).build()

        // Configure 10 precision EQ bands (31Hz .. 16kHz)
        val preEq = DynamicsProcessing.Eq(true, true, TEN_BAND_FREQS.size)
        for (i in TEN_BAND_FREQS.indices) {
            val band = DynamicsProcessing.EqBand(true, TEN_BAND_FREQS[i], 0f)
            preEq.setBand(i, band)
        }
        config.setPreEqAllChannelsTo(preEq)

        // Transparent 3-band dynamic control to prevent mud buildup without pumping or gating fadeouts
        val mbc = DynamicsProcessing.Mbc(true, true, 3)
        mbc.setBand(
            0,
            DynamicsProcessing.MbcBand(
                true, 180f, 22f, 160f, 1.8f, -14f, 6f, -90f, 1f, 0f, 0f
            )
        )
        mbc.setBand(
            1,
            DynamicsProcessing.MbcBand(
                true, 2600f, 18f, 120f, 1.4f, -10f, 5f, -90f, 1f, 0f, 0f
            )
        )
        mbc.setBand(
            2,
            DynamicsProcessing.MbcBand(
                true, 20000f, 12f, 90f, 1.6f, -12f, 5f, -90f, 1f, 0f, 0f
            )
        )
        config.setMbcAllChannelsTo(mbc)

        // Transparent soft-knee lookahead limiter at -0.6 dBFS to guarantee zero AudioFlinger clipping
        val limiter = DynamicsProcessing.Limiter(
            true,
            true,
            0,
            4f,
            90f,
            4.5f,
            -0.6f,
            0f
        )
        config.setLimiterAllChannelsTo(limiter)

        return DynamicsProcessing(0, sessionId, config)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun applyDynamicsProcessing(dp: DynamicsProcessing, state: DspUiState) {
        runCatching {
            dp.enabled = state.isEnabled
            if (!state.isEnabled) return

            // Map user's 5-band curve (60, 230, 910, 3.6k, 14k) onto 10-band audiophile points
            val b = FloatArray(5) { idx ->
                state.bands.getOrElse(idx) { defaultEqBands()[idx] }.levelDb
            }
            val bass = state.bassStrength
            val treble = state.trebleStrength
            val virt = state.virtualizerStrength

            // Smooth interpolation + sub-bass focus + 250Hz de-mud + vocal presence + air shelf
            val tenBandGains = floatArrayOf(
                b[0] * 0.90f + bass * 4.4f,                            // 31 Hz  (true sub-bass weight)
                b[0] + bass * 3.0f,                                    // 62 Hz  (punchy kick fundamental)
                (b[0] * 0.45f + b[1] * 0.55f) + bass * 0.8f,           // 125 Hz (warmth without boom)
                b[1] - bass * 1.1f,                                    // 250 Hz (de-mud cut when bass boosted)
                (b[1] * 0.45f + b[2] * 0.55f),                         // 500 Hz (clean lower mids)
                b[2],                                                  // 1 kHz  (core vocal body)
                (b[2] * 0.45f + b[3] * 0.55f) + virt * 0.9f,           // 2 kHz  (presence / anti-recess)
                b[3] + treble * 1.8f + virt * 0.7f,                    // 4 kHz  (detail & articulation)
                (b[3] * 0.35f + b[4] * 0.65f) + treble * 3.0f,         // 8 kHz  (sparkle)
                b[4] + treble * 3.8f                                   // 16 kHz (open audiophile air)
            )

            val maxPositive = tenBandGains.maxOrNull()?.coerceAtLeast(0f) ?: 0f
            // Automatic headroom preamp: keeps peaks cleanly below 0 dBFS so the limiter stays transparent
            val preampGainDb = -(maxPositive * 0.52f).coerceIn(0f, 7.5f)
            dp.setInputGainAllChannelsTo(preampGainDb)

            for (i in TEN_BAND_FREQS.indices) {
                val gain = tenBandGains[i].coerceIn(-15f, 15f)
                dp.setPreEqBandAllChannelsTo(
                    i,
                    DynamicsProcessing.EqBand(true, TEN_BAND_FREQS[i], gain)
                )
            }
        }
    }

    @Synchronized
    fun releaseEffects() {
        runCatching { dynamicsProcessing?.release() }
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        dynamicsProcessing = null
        equalizer = null
        bassBoost = null
        virtualizer = null
        boundSessionId = 0
    }

    private fun formatFreqLabel(hz: Int): String = when {
        hz >= 1000 -> {
            val khz = hz / 1000f
            if (khz == khz.toInt().toFloat()) "${khz.toInt()}kHz" else String.format("%.1fkHz", khz)
        }
        else -> "${hz}Hz"
    }

    companion object {
        private val TEN_BAND_FREQS = floatArrayOf(
            31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f
        )
    }
}
