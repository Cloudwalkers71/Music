package com.example.di

import android.content.Context
import com.example.audio.AudioDspController
import com.example.audio.VisualizerAnalyzer
import com.example.data.DspPreferencesRepository
import com.example.data.LocalAudioScanner
import com.example.data.MusicRepository
import com.example.data.db.AuraPulseDatabase
import com.example.player.PlaybackController
import com.example.player.PlaybackSessionBus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val database = AuraPulseDatabase.getInstance(appContext)
    private val scanner = LocalAudioScanner(appContext)
    private val preferences = DspPreferencesRepository(appContext)

    val musicRepository = MusicRepository(
        scanner = scanner,
        dao = database.dao(),
        preferences = preferences
    )

    val dspController = AudioDspController()
    val visualizerAnalyzer = VisualizerAnalyzer()

    val playbackController = PlaybackController(
        context = appContext,
        onTrackStarted = { track ->
            scope.launch(Dispatchers.IO) {
                musicRepository.recordTrackPlay(track)
            }
        },
        onRepeatShuffleChanged = { repeat, shuffle ->
            scope.launch {
                preferences.saveRepeatAndShuffle(repeat, shuffle)
            }
        }
    )

    @Volatile
    var hasRecordAudioPermission: Boolean = false
        private set

    init {
        scope.launch {
            val saved = preferences.settingsFlow.first()
            dspController.restoreFromPersisted(
                isEnabled = saved.isEnabled,
                presetName = saved.activePresetName,
                bandLevelsDb = saved.bandLevelsDb,
                bassStrength = saved.bassStrength,
                trebleStrength = saved.trebleStrength,
                virtualizerStrength = saved.virtualizerStrength
            )
            playbackController.initialize(saved.repeatMode, saved.shuffleEnabled)
        }

        scope.launch {
            PlaybackSessionBus.audioSessionId.collect { sessionId ->
                if (sessionId > 0) {
                    dspController.attachToAudioSession(sessionId)
                    visualizerAnalyzer.attachIfPermitted(sessionId, hasRecordAudioPermission)
                }
            }
        }
    }

    fun updateRecordAudioPermission(granted: Boolean) {
        hasRecordAudioPermission = granted
        val sessionId = PlaybackSessionBus.audioSessionId.value
        if (sessionId > 0) {
            visualizerAnalyzer.attachIfPermitted(sessionId, granted)
        }
    }
}
