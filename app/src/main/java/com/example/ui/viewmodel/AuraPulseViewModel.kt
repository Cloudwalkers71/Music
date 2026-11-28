package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.VisualizerAnalyzer
import com.example.di.AppContainer
import com.example.model.AudioTrack
import com.example.model.DspUiState
import com.example.model.EqPreset
import com.example.model.PlaybackUiState
import com.example.model.PlaylistSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FormatFilter(val label: String) {
    ALL("All Formats"),
    LOSSLESS("Lossless"),
    COMPRESSED("MP3 / AAC / OGG")
}

enum class LibraryTab(val label: String) {
    TRACKS("Tracks"),
    ALBUMS("Albums"),
    ARTISTS("Artists")
}

class AuraPulseViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.musicRepository
    private val dsp = container.dspController
    private val playback = container.playbackController

    val visualizerAnalyzer: VisualizerAnalyzer = container.visualizerAnalyzer

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _formatFilter = MutableStateFlow(FormatFilter.ALL)
    val formatFilter: StateFlow<FormatFilter> = _formatFilter.asStateFlow()

    private val _libraryTab = MutableStateFlow(LibraryTab.TRACKS)
    val libraryTab: StateFlow<LibraryTab> = _libraryTab.asStateFlow()

    val isScanning: StateFlow<Boolean> = repo.isScanning

    val allTracks: StateFlow<List<AudioTrack>> = repo.allTracksFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val filteredTracks: StateFlow<List<AudioTrack>> = combine(
        allTracks,
        _searchQuery,
        _formatFilter
    ) { tracks, query, filter ->
        val q = query.trim().lowercase()
        tracks.filter { track ->
            val matchesQuery = q.isEmpty() ||
                track.title.lowercase().contains(q) ||
                track.artist.lowercase().contains(q) ||
                track.album.lowercase().contains(q) ||
                track.formatLabel.lowercase().contains(q)

            val matchesFilter = when (filter) {
                FormatFilter.ALL -> true
                FormatFilter.LOSSLESS -> track.isLossless
                FormatFilter.COMPRESSED -> !track.isLossless
            }
            matchesQuery && matchesFilter
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val playlists: StateFlow<List<PlaylistSummary>> = repo.playlistsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val favoriteIds: StateFlow<Set<Long>> = repo.favoriteIdsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptySet()
    )

    val favoriteTracks: StateFlow<List<AudioTrack>> = repo.favoriteTracksFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val recentTracks: StateFlow<List<AudioTrack>> = repo.recentTracksFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val playbackState: StateFlow<PlaybackUiState> = playback.playbackState
    val playbackProgress: StateFlow<com.example.model.PlaybackProgress> = playback.playbackProgress

    val dspState: StateFlow<DspUiState> = dsp.state

    val allPresets: StateFlow<List<EqPreset>> = repo.customPresetsFlow.combine(
        MutableStateFlow(dsp.builtInPresets)
    ) { custom, builtIn ->
        builtIn + custom
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = dsp.builtInPresets
    )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFormatFilter(filter: FormatFilter) {
        _formatFilter.value = filter
    }

    fun setLibraryTab(tab: LibraryTab) {
        _libraryTab.value = tab
    }

    fun rescanLibrary() {
        viewModelScope.launch {
            repo.rescanDeviceLibrary()
        }
    }

    fun importAudioFiles(uris: List<Uri>, autoPlayFirst: Boolean = false) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val imported = repo.importSafAudioUris(uris)
            if (autoPlayFirst && imported.isNotEmpty()) {
                playback.playQueue(imported, 0)
            }
        }
    }

    fun onRecordAudioPermissionChanged(granted: Boolean) {
        container.updateRecordAudioPermission(granted)
    }

    // Playback Controls
    fun playQueue(tracks: List<AudioTrack>, startIndex: Int) {
        playback.playQueue(tracks, startIndex)
    }

    fun playNext(track: AudioTrack) {
        playback.addTrackToQueueNext(track)
    }

    fun togglePlayPause() = playback.togglePlayPause()

    fun skipNext() = playback.skipNext()

    fun skipPrevious() = playback.skipPrevious()

    fun seekTo(positionMs: Long) = playback.seekTo(positionMs)

    fun cycleRepeatMode() = playback.cycleRepeatMode()

    fun toggleShuffle() = playback.toggleShuffle()

    fun jumpToQueueIndex(index: Int) = playback.jumpToQueueIndex(index)

    fun removeFromQueue(index: Int) = playback.removeFromQueue(index)

    // Favorites & Playlists
    fun toggleFavorite(track: AudioTrack) {
        viewModelScope.launch {
            repo.toggleFavorite(track)
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            repo.createPlaylist(name)
        }
    }

    fun createPlaylistAndAddTrack(name: String, track: AudioTrack) {
        viewModelScope.launch {
            val playlistId = repo.createPlaylist(name)
            if (playlistId > 0L) {
                repo.addTrackToPlaylist(playlistId, track)
            }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            repo.renamePlaylist(playlistId, newName)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repo.deletePlaylist(playlistId)
        }
    }

    fun addTrackToPlaylist(playlistId: Long, track: AudioTrack) {
        viewModelScope.launch {
            repo.addTrackToPlaylist(playlistId, track)
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch {
            repo.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    fun movePlaylistTrack(playlistId: Long, tracks: List<AudioTrack>, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            repo.movePlaylistTrack(playlistId, tracks, fromIndex, toIndex)
        }
    }

    fun observePlaylistName(playlistId: Long): Flow<String?> =
        repo.observePlaylist(playlistId).combine(MutableStateFlow(Unit)) { entity, _ -> entity?.name }

    fun observePlaylistTracks(playlistId: Long): Flow<List<AudioTrack>> =
        repo.observePlaylistTracks(playlistId)

    // DSP Equalizer & Spatial Controls
    fun setDspEnabled(enabled: Boolean) {
        dsp.setEnabled(enabled)
        persistDsp()
    }

    fun setEqBand(bandIndex: Int, levelDb: Float) {
        dsp.setBandLevel(bandIndex, levelDb)
        persistDsp()
    }

    fun setBassStrength(strength: Float) {
        dsp.setBassStrength(strength)
        persistDsp()
    }

    fun setTrebleStrength(strength: Float) {
        dsp.setTrebleStrength(strength)
        persistDsp()
    }

    fun setVirtualizerStrength(strength: Float) {
        dsp.setVirtualizerStrength(strength)
        persistDsp()
    }

    fun applyPreset(preset: EqPreset) {
        dsp.applyPreset(preset)
        persistDsp()
    }

    fun saveCustomPreset(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val current = dsp.state.value
        val preset = EqPreset(
            name = trimmed,
            bandLevelsDb = current.bands.map { it.levelDb },
            bassStrength = current.bassStrength,
            trebleStrength = current.trebleStrength,
            virtualizerStrength = current.virtualizerStrength,
            isBuiltIn = false
        )
        viewModelScope.launch {
            repo.saveCustomPreset(preset)
            dsp.applyPreset(preset)
            persistDsp()
        }
    }

    fun deleteCustomPreset(name: String) {
        viewModelScope.launch {
            repo.deleteCustomPreset(name)
        }
    }

    private fun persistDsp() {
        val current = dsp.state.value
        viewModelScope.launch {
            repo.preferences.saveDspSettings(
                isEnabled = current.isEnabled,
                activePresetName = current.activePresetName,
                bandLevelsDb = current.bands.map { it.levelDb },
                bassStrength = current.bassStrength,
                trebleStrength = current.trebleStrength,
                virtualizerStrength = current.virtualizerStrength
            )
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuraPulseViewModel(container) as T
        }
    }
}
