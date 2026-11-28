package com.example.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import com.example.model.DspUiState
import com.example.model.EqBandInfo
import com.example.model.EqPreset
import com.example.model.defaultEqBands
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

class AudioDspController {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var boundSessionId: Int = 0

    private val _state = MutableStateFlow(DspUiState())
    val state: StateFlow<DspUiState> = _state.asStateFlow()

    val builtInPresets: List<EqPreset> = listOf(
        EqPreset(
            name = "Atmos Vibe",
            bandLevelsDb = listOf(3.5f, 1.5f, -0.5f, 2.5f, 4.0f),
            bassStrength = 0.52f,
            trebleStrength = 0.45f,
            virtualizerStrength = 0.78f,
            isBuiltIn = true
        ),
        EqPreset(
            name = "Deep Bass",
            bandLevelsDb = listOf(7.5f, 4.5f, 0.0f, 1.0f, 2.5f),
            bassStrength = 0.88f,
            trebleStrength = 0.25f,
            virtualizerStrength = 0.45f,
            isBuiltIn = true
        ),
        EqPreset(
            name = "Crystal Highs",
            bandLevelsDb = listOf(0.5f, 0.0f, 1.5f, 5.0f, 7.0f),
            bassStrength = 0.25f,
            trebleStrength = 0.85f,
            virtualizerStrength = 0.55f,
            isBuiltIn = true
        ),
        EqPreset(
            name = "Vocal Studio",
            bandLevelsDb = listOf(-1.5f, 1.0f, 4.5f, 3.5f, 2.0f),
            bassStrength = 0.20f,
            trebleStrength = 0.50f,
            virtualizerStrength = 0.40f,
            isBuiltIn = true
        ),
        EqPreset(
            name = "Midnight Club",
            bandLevelsDb = listOf(6.0f, 3.0f, -1.5f, 3.5f, 5.5f),
            bassStrength = 0.78f,
            trebleStrength = 0.62f,
            virtualizerStrength = 0.72f,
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

        try {
            val virt = Virtualizer(0, sessionId)
            virtualizer = virt
            virtSupported = virt.strengthSupported
        } catch (_: Throwable) {
            virtualizer = null
        }

        try {
            loudnessEnhancer = LoudnessEnhancer(sessionId)
        } catch (_: Throwable) {
            loudnessEnhancer = null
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

        // Equalizer: blend user 5-band levels with low-end bass shelf and high-end treble clarity shelf
        equalizer?.let { eq ->
            runCatching {
                eq.enabled = enabled
                if (enabled) {
                    val range = eq.bandLevelRange
                    val minMb = range[0].toInt()
                    val maxMb = range[1].toInt()
                    val numBands = eq.numberOfBands.toInt()
                    for (i in 0 until numBands) {
                        val userDb = state.bands.getOrElse(i) { defaultEqBands()[i.coerceAtMost(4)] }.levelDb
                        val bassShelfDb = if (i == 0) state.bassStrength * 3.0f else if (i == 1) state.bassStrength * 1.2f else 0f
                        val trebleShelfDb = if (i >= numBands - 1) state.trebleStrength * 4.5f else if (i == numBands - 2) state.trebleStrength * 2.5f else 0f
                        val atmosContourDb = if (i == 2 && state.virtualizerStrength > 0.3f) -state.virtualizerStrength * 1.2f else 0f
                        val totalMb = ((userDb + bassShelfDb + trebleShelfDb + atmosContourDb) * 100f)
                            .roundToInt()
                            .coerceIn(minMb, maxMb)
                        eq.setBandLevel(i.toShort(), totalMb.toShort())
                    }
                }
            }
        }

        // Hardware BassBoost
        bassBoost?.let { bb ->
            runCatching {
                bb.enabled = enabled && state.bassStrength > 0.01f
                if (bb.enabled && bb.strengthSupported) {
                    val strength = (state.bassStrength * 1000f).roundToInt().coerceIn(0, 1000).toShort()
                    bb.setStrength(strength)
                }
            }
        }

        // Hardware 3D Spatial Virtualizer (Dolby Atmos-inspired widening)
        virtualizer?.let { virt ->
            runCatching {
                virt.enabled = enabled && state.virtualizerStrength > 0.01f
                if (virt.enabled && virt.strengthSupported) {
                    val strength = (state.virtualizerStrength * 1000f).roundToInt().coerceIn(0, 1000).toShort()
                    virt.setStrength(strength)
                }
            }
        }

        // Presence / Clarity Enhancer coupled gently to Treble + Atmos warmth
        loudnessEnhancer?.let { le ->
            runCatching {
                val boostRatio = (state.trebleStrength * 0.65f + state.virtualizerStrength * 0.35f)
                le.enabled = enabled && boostRatio > 0.05f
                if (le.enabled) {
                    val targetGainMb = (boostRatio * 420f).roundToInt().coerceIn(0, 500)
                    le.setTargetGain(targetGainMb)
                }
            }
        }
    }

    @Synchronized
    fun releaseEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        boundSessionId = 0
    }

    private fun formatFreqLabel(hz: Int): String = when {
        hz >= 1000 -> {
            val khz = hz / 1000f
            if (khz == khz.toInt().toFloat()) "${khz.toInt()}kHz" else String.format("%.1fkHz", khz)
        }
        else -> "${hz}Hz"
    }
}
