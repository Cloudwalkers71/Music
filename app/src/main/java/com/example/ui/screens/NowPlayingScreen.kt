package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.model.DspUiState
import com.example.model.EqPreset
import com.example.model.PlaybackProgress
import com.example.model.PlaybackUiState
import com.example.model.RepeatModeState
import com.example.model.SpectrumSnapshot
import com.example.model.formatDuration
import com.example.ui.components.CircularSpectrumVisualizer
import com.example.ui.components.LiveEqualizerBarsCanvas
import com.example.ui.components.fluidPressScale
import com.example.ui.haptics.LocalHapticController
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassElevated
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.PulseMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.flow.StateFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    playbackState: PlaybackUiState,
    progressFlow: StateFlow<PlaybackProgress>,
    dspState: DspUiState,
    presets: List<EqPreset>,
    snapshot: SpectrumSnapshot,
    frameTick: State<Long>,
    isFavorite: Boolean,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleFavorite: () -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onToggleDspEnabled: (Boolean) -> Unit,
    onApplyPreset: (EqPreset) -> Unit,
    onBassChange: (Float) -> Unit,
    onTrebleChange: (Float) -> Unit,
    onVirtualizerChange: (Float) -> Unit,
    contentTopPadding: Dp
) {
    val haptics = LocalHapticController.current
    val track = playbackState.currentTrack
    var showQueueSheet by remember { mutableStateOf(false) }
    var showQuickDspSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(top = contentTopPadding, start = 20.dp, end = 20.dp, bottom = 18.dp)
            .testTag("now_playing_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = {
                    haptics?.lightClick()
                    onCollapse()
                },
                modifier = Modifier.testTag("now_playing_back_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimize player",
                    tint = TextPrimary
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (snapshot.isLiveHardwareFft) "LIVE FFT SPECTRUM" else "RHYTHM SYNC",
                    style = MaterialTheme.typography.labelSmall,
                    color = HyperCyan
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (track != null) {
                        Text(
                            text = track.formatLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (track.isLossless) EmeraldMint else TextSecondary
                        )
                        Text("•", color = TextSecondary)
                    }
                    Text(
                        text = if (dspState.isEnabled) dspState.activePresetName else "DSP Off",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (dspState.isEnabled) ElectricViolet else TextSecondary
                    )
                }
            }

            IconButton(
                onClick = {
                    haptics?.lightClick()
                    showQueueSheet = true
                },
                modifier = Modifier.testTag("now_playing_queue_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.QueueMusic,
                    contentDescription = "Open playback queue",
                    tint = TextPrimary
                )
            }
        }

        // Centerpiece: Circular Spectrum Visualizer + Beat-Pulsing Album Artwork
        Box(
            modifier = Modifier
                .widthIn(max = 276.dp)
                .fillMaxWidth(0.74f)
                .aspectRatio(1f),
            contentAlignment = Alignment.Center
        ) {
            CircularSpectrumVisualizer(
                snapshot = snapshot,
                frameTick = frameTick,
                isPlaying = playbackState.isPlaying,
                innerRadiusFraction = 0.62f,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxSize(0.58f)
                    .graphicsLayer {
                        @Suppress("UNUSED_VARIABLE")
                        val tick = frameTick.value
                        val beatScale = if (playbackState.isPlaying) {
                            1f + snapshot.beatPulse * 0.06f
                        } else 1f
                        scaleX = beatScale
                        scaleY = beatScale
                    }
                    .clip(CircleShape)
                    .border(
                        width = 2.dp,
                        brush = Brush.linearGradient(listOf(ElectricViolet, HyperCyan, PulseMagenta)),
                        shape = CircleShape
                    )
            ) {
                if (track?.artworkUriString != null) {
                    AsyncImage(
                        model = track.artworkUriString,
                        contentDescription = track.title,
                        placeholder = painterResource(R.drawable.img_default_album_art),
                        error = painterResource(R.drawable.img_default_album_art),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(R.drawable.img_default_album_art),
                        contentDescription = "Album artwork",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // On-Screen Live Equalizer of Bars with Peak-Hold Gravity & Mirror Reflection
        LiveEqualizerBarsCanvas(
            snapshot = snapshot,
            frameTick = frameTick,
            isPlaying = playbackState.isPlaying,
            barCount = 28,
            showMirrorReflection = true,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 6.dp)
                .testTag("now_playing_live_bars")
        )

        // Track Title, Artist, Favorite & Isolated Progress Scrubber
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(Modifier.size(48.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = track?.title ?: "Select a Track",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track?.artist ?: "Local Offline Audio",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        haptics?.lightClick()
                        onToggleFavorite()
                    },
                    enabled = track != null,
                    modifier = Modifier.testTag("now_playing_favorite_button")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Toggle favorite",
                        tint = if (isFavorite) PulseMagenta else TextSecondary
                    )
                }
            }

            PlaybackSeekbarSection(
                progressFlow = progressFlow,
                onSeekTo = onSeekTo
            )
        }

        // Primary Transport Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(
                onClick = {
                    haptics?.playbackToggle()
                    onToggleShuffle()
                },
                modifier = Modifier.testTag("now_playing_shuffle_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Toggle shuffle",
                    tint = if (playbackState.shuffleEnabled) HyperCyan else TextSecondary
                )
            }

            IconButton(
                onClick = {
                    haptics?.playbackToggle()
                    onSkipPrevious()
                },
                modifier = Modifier
                    .size(54.dp)
                    .testTag("now_playing_prev_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous track",
                    tint = TextPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }

            val playInteraction = remember { MutableInteractionSource() }
            Box(contentAlignment = Alignment.Center) {
                // Rhythm-reactive outer beat halo behind hero play button
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .graphicsLayer {
                            @Suppress("UNUSED_VARIABLE")
                            val tick = frameTick.value
                            val beat = if (playbackState.isPlaying) snapshot.beatPulse else 0f
                            val haloScale = 0.94f + beat * 0.24f
                            scaleX = haloScale
                            scaleY = haloScale
                            alpha = if (playbackState.isPlaying) 0.28f + beat * 0.45f else 0.12f
                        }
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(ElectricViolet, PulseMagenta.copy(alpha = 0.4f), Color.Transparent)))
                )
                Box(
                    modifier = Modifier
                        .size(70.dp)
                        .fluidPressScale(playInteraction, pressedScale = 0.90f)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(ElectricViolet, HyperCyan, PulseMagenta)))
                        .clickable(
                            interactionSource = playInteraction,
                            indication = androidx.compose.material3.ripple(color = TextPrimary)
                        ) {
                            haptics?.playbackToggle()
                            onTogglePlayPause()
                        }
                        .testTag("now_playing_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                        tint = TextPrimary,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }

            IconButton(
                onClick = {
                    haptics?.playbackToggle()
                    onSkipNext()
                },
                modifier = Modifier
                    .size(54.dp)
                    .testTag("now_playing_next_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next track",
                    tint = TextPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }

            IconButton(
                onClick = {
                    haptics?.playbackToggle()
                    onCycleRepeat()
                },
                modifier = Modifier.testTag("now_playing_loop_button")
            ) {
                val (icon, tint) = when (playbackState.repeatMode) {
                    RepeatModeState.OFF -> Icons.Rounded.Repeat to TextSecondary
                    RepeatModeState.ALL -> Icons.Rounded.Repeat to HyperCyan
                    RepeatModeState.ONE -> Icons.Rounded.RepeatOne to PulseMagenta
                }
                Icon(icon, contentDescription = "Cycle loop mode", tint = tint)
            }
        }

        // Bottom Quick DSP & Queue Pill Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(GlassSurface.copy(alpha = 0.85f))
                    .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
                    .clickable {
                        haptics?.lightClick()
                        showQuickDspSheet = true
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("now_playing_quick_dsp_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = HyperCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Live EQ • Atmos ${(dspState.virtualizerStrength * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(GlassSurface.copy(alpha = 0.85f))
                    .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
                    .clickable {
                        haptics?.lightClick()
                        showQueueSheet = true
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = ElectricViolet, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${playbackState.queue.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary
                )
            }
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = GlassElevated,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Up Next Queue (${playbackState.queue.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(playbackState.queue) { index, qTrack ->
                        val active = index == playbackState.currentIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) ElectricViolet.copy(alpha = 0.22f) else GlassSurface)
                                .clickable {
                                    haptics?.lightClick()
                                    onJumpToQueueIndex(index)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = qTrack.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (active) HyperCyan else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${qTrack.artist} • ${qTrack.formatLabel}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (playbackState.queue.size > 1) {
                                IconButton(onClick = {
                                    haptics?.lightClick()
                                    onRemoveFromQueue(index)
                                }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove from queue", tint = TextSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQuickDspSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuickDspSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = GlassElevated,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Quick Live DSP", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    IconButton(onClick = {
                        haptics?.lightClick()
                        showQuickDspSheet = false
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextSecondary)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.take(3).forEach { preset ->
                        val selected = dspState.isEnabled && dspState.activePresetName == preset.name
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) ElectricViolet.copy(alpha = 0.28f) else GlassSurface)
                                .border(1.dp, if (selected) HyperCyan else GlassBorder, RoundedCornerShape(12.dp))
                                .clickable {
                                    haptics?.lightClick()
                                    onToggleDspEnabled(true)
                                    onApplyPreset(preset)
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) TextPrimary else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                QuickDspSlider("Bass Boost", dspState.bassStrength, PulseMagenta, onBassChange)
                QuickDspSlider("Higher / Treble", dspState.trebleStrength, HyperCyan, onTrebleChange)
                QuickDspSlider("3D Spatial (Atmos Vibes)", dspState.virtualizerStrength, ElectricViolet, onVirtualizerChange)

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PlaybackSeekbarSection(
    progressFlow: StateFlow<PlaybackProgress>,
    onSeekTo: (Long) -> Unit
) {
    val haptics = LocalHapticController.current
    val progress by progressFlow.collectAsStateWithLifecycle()
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(0f) }

    val durationMs = progress.durationMs.coerceAtLeast(1L)
    val liveProgress = (progress.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    val sliderValue = if (isScrubbing) scrubProgress else liveProgress
    val displayedPositionMs = if (isScrubbing) (scrubProgress * durationMs).toLong() else progress.positionMs

    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = sliderValue,
            onValueChange = { next ->
                isScrubbing = true
                scrubProgress = next
                haptics?.eqSliderStep(next, steps = 30)
            },
            onValueChangeFinished = {
                haptics?.resetSliderTracking()
                haptics?.lightClick()
                onSeekTo((scrubProgress * durationMs).toLong())
                isScrubbing = false
            },
            colors = SliderDefaults.colors(
                thumbColor = TextPrimary,
                activeTrackColor = HyperCyan,
                inactiveTrackColor = GlassElevated
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("now_playing_seekbar")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDuration(displayedPositionMs),
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Text(
                text = formatDuration(progress.durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun QuickDspSlider(
    label: String,
    value: Float,
    accent: Color,
    onChange: (Float) -> Unit
) {
    val haptics = LocalHapticController.current
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = accent)
        }
        Slider(
            value = value,
            onValueChange = { next ->
                haptics?.eqSliderStep(next, steps = 25)
                onChange(next)
            },
            onValueChangeFinished = { haptics?.resetSliderTracking() },
            colors = SliderDefaults.colors(
                thumbColor = TextPrimary,
                activeTrackColor = accent,
                inactiveTrackColor = GlassSurface
            )
        )
    }
}
