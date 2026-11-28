package com.example.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object PlaybackSessionBus {
    private val _audioSessionId = MutableStateFlow(0)
    val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _activeTrackSeed = MutableStateFlow(0L)
    val activeTrackSeed: StateFlow<Long> = _activeTrackSeed.asStateFlow()

    @Volatile
    var currentPositionMs: Long = 0L

    fun updateAudioSessionId(sessionId: Int) {
        if (sessionId > 0) {
            _audioSessionId.value = sessionId
        }
    }

    fun updatePlaybackState(isPlaying: Boolean, trackSeed: Long) {
        _isPlaying.value = isPlaying
        _activeTrackSeed.value = trackSeed
    }
}
