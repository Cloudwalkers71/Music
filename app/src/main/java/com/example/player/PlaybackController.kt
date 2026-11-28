package com.example.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.model.AudioTrack
import com.example.model.PlaybackProgress
import com.example.model.PlaybackUiState
import com.example.model.RepeatModeState
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PlaybackController(
    private val context: Context,
    private val onTrackStarted: (AudioTrack) -> Unit,
    private val onRepeatShuffleChanged: (RepeatModeState, Boolean) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null

    private val trackLookupByUri = LinkedHashMap<String, AudioTrack>()
    private var currentQueue: List<AudioTrack> = emptyList()

    private val _playbackState = MutableStateFlow(PlaybackUiState())
    val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

    private val _playbackProgress = MutableStateFlow(PlaybackProgress())
    val playbackProgress: StateFlow<PlaybackProgress> = _playbackProgress.asStateFlow()

    private var initialRepeat: RepeatModeState = RepeatModeState.OFF
    private var initialShuffle: Boolean = false

    fun initialize(repeatMode: RepeatModeState, shuffleEnabled: Boolean) {
        initialRepeat = repeatMode
        initialShuffle = shuffleEnabled
        if (controllerFuture != null) return

        val token = SessionToken(context, ComponentName(context, AuraPulseMediaService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future

        future.addListener({
            val controller = runCatching { future.get() }.getOrNull() ?: return@addListener
            mediaController = controller
            attachListener(controller)
            controller.repeatMode = initialRepeat.toMedia3()
            controller.shuffleModeEnabled = initialShuffle
            syncStateFromController(controller)
            startProgressTicker()
        }, ContextCompat.getMainExecutor(context))
    }

    private fun attachListener(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                syncStateFromController(controller)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                syncStateFromController(controller)
                val active = _playbackState.value.currentTrack
                if (active != null) {
                    onTrackStarted(active)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                syncStateFromController(controller)
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                syncStateFromController(controller)
                onRepeatShuffleChanged(repeatMode.toRepeatState(), controller.shuffleModeEnabled)
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                syncStateFromController(controller)
                onRepeatShuffleChanged(controller.repeatMode.toRepeatState(), shuffleModeEnabled)
            }
        })
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0L }
                        ?: _playbackState.value.currentTrack?.durationMs
                        ?: 0L
                    PlaybackSessionBus.currentPositionMs = pos
                    val prev = _playbackProgress.value
                    if (pos != prev.positionMs || dur != prev.durationMs) {
                        _playbackProgress.value = PlaybackProgress(positionMs = pos, durationMs = dur)
                    }
                }
                delay(if (_playbackState.value.isPlaying) 150L else 500L)
            }
        }
    }

    fun playQueue(tracks: List<AudioTrack>, startIndex: Int) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        currentQueue = tracks
        tracks.forEach { trackLookupByUri[it.uriString] = it }

        val controller = mediaController ?: return
        val mediaItems = tracks.map { it.toMediaItem() }
        controller.setMediaItems(mediaItems, safeIndex, 0L)
        controller.prepare()
        controller.play()
        syncStateFromController(controller)
        onTrackStarted(tracks[safeIndex])
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_IDLE && controller.mediaItemCount > 0) {
                controller.prepare()
            }
            controller.play()
        }
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else if (controller.mediaItemCount > 0) {
            controller.seekTo(0, 0L)
        }
        controller.play()
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3500L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else if (controller.mediaItemCount > 0) {
            controller.seekTo(controller.mediaItemCount - 1, 0L)
        }
        controller.play()
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        controller.seekTo(clamped)
        PlaybackSessionBus.currentPositionMs = clamped
        _playbackProgress.value = _playbackProgress.value.copy(positionMs = clamped)
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        val next = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = next
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
    }

    fun addTrackToQueueNext(track: AudioTrack) {
        val controller = mediaController ?: return
        trackLookupByUri[track.uriString] = track
        if (controller.mediaItemCount == 0) {
            playQueue(listOf(track), 0)
            return
        }
        val insertIndex = (controller.currentMediaItemIndex + 1).coerceAtMost(controller.mediaItemCount)
        controller.addMediaItem(insertIndex, track.toMediaItem())
        val updated = currentQueue.toMutableList()
        updated.add(insertIndex.coerceIn(0, updated.size), track)
        currentQueue = updated
        syncStateFromController(controller)
    }

    fun jumpToQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.seekTo(index, 0L)
            controller.play()
        }
    }

    fun removeFromQueue(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount && controller.mediaItemCount > 1) {
            controller.removeMediaItem(index)
            val updated = currentQueue.toMutableList()
            if (index in updated.indices) updated.removeAt(index)
            currentQueue = updated
            syncStateFromController(controller)
        }
    }

    private fun syncStateFromController(controller: MediaController) {
        val itemsCount = controller.mediaItemCount
        val resolvedQueue = if (itemsCount > 0) {
            (0 until itemsCount).mapNotNull { idx ->
                val item = controller.getMediaItemAt(idx)
                val uri = item.localConfiguration?.uri?.toString().orEmpty()
                trackLookupByUri[uri] ?: currentQueue.getOrNull(idx)
            }
        } else {
            currentQueue
        }

        val currentIdx = controller.currentMediaItemIndex.takeIf { it in resolvedQueue.indices } ?: -1
        val currentTrack = resolvedQueue.getOrNull(currentIdx)
        val duration = controller.duration.takeIf { it > 0L } ?: currentTrack?.durationMs ?: 0L

        _playbackState.value = _playbackState.value.copy(
            currentTrack = currentTrack,
            queue = resolvedQueue,
            currentIndex = currentIdx,
            isPlaying = controller.isPlaying,
            durationMs = duration,
            repeatMode = controller.repeatMode.toRepeatState(),
            shuffleEnabled = controller.shuffleModeEnabled,
            audioSessionId = PlaybackSessionBus.audioSessionId.value
        )
        _playbackProgress.value = PlaybackProgress(
            positionMs = controller.currentPosition.coerceAtLeast(0L),
            durationMs = duration
        )
    }

    fun release() {
        progressJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    private fun AudioTrack.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putString("FORMAT_LABEL", formatLabel)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artworkUriString?.let { Uri.parse(it) })
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(Uri.parse(uriString))
            .setMediaMetadata(metadata)
            .build()
    }

    private fun RepeatModeState.toMedia3(): Int = when (this) {
        RepeatModeState.OFF -> Player.REPEAT_MODE_OFF
        RepeatModeState.ALL -> Player.REPEAT_MODE_ALL
        RepeatModeState.ONE -> Player.REPEAT_MODE_ONE
    }

    private fun Int.toRepeatState(): RepeatModeState = when (this) {
        Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
        Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
        else -> RepeatModeState.OFF
    }
}
