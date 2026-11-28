package com.example.model

import androidx.compose.runtime.Immutable

@Immutable
data class AudioTrack(
    val id: Long,
    val uriString: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUriString: String? = null,
    val mimeType: String = "audio/mpeg",
    val formatLabel: String = "MP3",
    val bitrateKbps: Int = 0,
    val sizeBytes: Long = 0L,
    val dateAddedSec: Long = 0L,
    val isImportedSaf: Boolean = false
) {
    val isLossless: Boolean
        get() = formatLabel in setOf("FLAC", "WAV", "ALAC", "AIFF", "DSD")
}

enum class RepeatModeState {
    OFF,
    ALL,
    ONE
}

@Immutable
data class PlaybackProgress(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

@Immutable
data class PlaybackUiState(
    val currentTrack: AudioTrack? = null,
    val queue: List<AudioTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val durationMs: Long = 0L,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val shuffleEnabled: Boolean = false,
    val audioSessionId: Int = 0
)

@Immutable
data class EqBandInfo(
    val index: Int,
    val centerFreqHz: Int,
    val label: String,
    val levelDb: Float
)

@Immutable
data class EqPreset(
    val name: String,
    val bandLevelsDb: List<Float>,
    val bassStrength: Float,
    val trebleStrength: Float,
    val virtualizerStrength: Float,
    val isBuiltIn: Boolean = true
)

@Immutable
data class DspUiState(
    val isEnabled: Boolean = true,
    val activePresetName: String = "Atmos Vibe",
    val bands: List<EqBandInfo> = defaultEqBands(),
    val minDb: Float = -15f,
    val maxDb: Float = 15f,
    val bassStrength: Float = 0.34f,      // 0f..1f
    val trebleStrength: Float = 0.30f,    // 0f..1f
    val virtualizerStrength: Float = 0.42f, // 0f..1f (Dolby Atmos-style 3D stage)
    val hardwareEqSupported: Boolean = true,
    val hardwareBassSupported: Boolean = true,
    val hardwareVirtualizerSupported: Boolean = true
)

fun defaultEqBands(): List<EqBandInfo> = listOf(
    EqBandInfo(0, 60, "60Hz", 2.2f),
    EqBandInfo(1, 230, "230Hz", 0.4f),
    EqBandInfo(2, 910, "910Hz", -0.6f),
    EqBandInfo(3, 3600, "3.6kHz", 1.6f),
    EqBandInfo(4, 14000, "14kHz", 2.8f)
)

@Immutable
data class PlaylistSummary(
    val id: Long,
    val name: String,
    val trackCount: Int,
    val coverUriString: String?,
    val createdAtMs: Long
)

class SpectrumSnapshot(
    val binCount: Int = 48
) {
    val bins = FloatArray(binCount)
    @Volatile var bassEnergy: Float = 0f
    @Volatile var midEnergy: Float = 0f
    @Volatile var trebleEnergy: Float = 0f
    @Volatile var beatPulse: Float = 0f
    @Volatile var rhythmHueNormalized: Float = 0.72f
    @Volatile var isLiveHardwareFft: Boolean = false
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}
