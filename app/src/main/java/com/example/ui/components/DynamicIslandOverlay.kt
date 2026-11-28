package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.model.PlaybackProgress
import com.example.model.PlaybackUiState
import com.example.model.RepeatModeState
import com.example.model.SpectrumSnapshot
import com.example.model.formatDuration
import com.example.ui.haptics.LocalHapticController
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassElevated
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.OledBlack
import com.example.ui.theme.PulseMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.flow.StateFlow

/**
 * Always-visible top Dynamic Island pill that morphs smoothly between collapsed mini-status
 * and expanded live playback controls on tap, with tactile haptic feedback and zero idle recompositions.
 */
@Composable
fun DynamicIslandOverlay(
    playbackState: PlaybackUiState,
    progressFlow: StateFlow<PlaybackProgress>,
    snapshot: SpectrumSnapshot,
    frameTick: State<Long>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenDsp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticController.current
    val interactionSource = remember { MutableInteractionSource() }
    val targetWidth by animateDpAsState(
        targetValue = if (expanded) 380.dp else 256.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "islandWidth"
    )
    val targetRadius by animateDpAsState(
        targetValue = if (expanded) 28.dp else 26.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "islandRadius"
    )

    val glowAlpha by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) 0.65f else 0.25f,
        label = "islandGlow"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 8.dp, start = 14.dp, end = 14.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        val islandShape = RoundedCornerShape(targetRadius)
        Surface(
            modifier = Modifier
                .widthIn(max = targetWidth)
                .fillMaxWidth()
                .fluidPressScale(interactionSource, pressedScale = 0.96f)
                .clip(islandShape)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            androidx.compose.ui.graphics.Color.White.copy(alpha = 0.10f),
                            OledBlack.copy(alpha = 0.76f)
                        )
                    ),
                    shape = islandShape
                )
                .border(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            androidx.compose.ui.graphics.Color.White.copy(alpha = 0.32f),
                            HyperCyan.copy(alpha = glowAlpha),
                            ElectricViolet.copy(alpha = glowAlpha),
                            PulseMagenta.copy(alpha = glowAlpha * 0.85f)
                        )
                    ),
                    shape = islandShape
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(color = HyperCyan)
                ) {
                    haptics?.lightClick()
                    onToggleExpanded()
                }
                .testTag("dynamic_island_pill"),
            shape = islandShape,
            color = androidx.compose.ui.graphics.Color.Transparent,
            tonalElevation = 8.dp,
            shadowElevation = 18.dp
        ) {
            AnimatedContent(
                targetState = expanded,
                transitionSpec = {
                    (fadeIn(spring(stiffness = Spring.StiffnessMedium)) +
                        scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)))
                        .togetherWith(
                            fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                                scaleOut(targetScale = 0.94f)
                        )
                },
                label = "islandContent"
            ) { isExpanded ->
                if (!isExpanded) {
                    CollapsedIslandContent(
                        playbackState = playbackState,
                        snapshot = snapshot,
                        frameTick = frameTick
                    )
                } else {
                    ExpandedIslandContent(
                        playbackState = playbackState,
                        progressFlow = progressFlow,
                        snapshot = snapshot,
                        frameTick = frameTick,
                        onCollapse = {
                            haptics?.lightClick()
                            onToggleExpanded()
                        },
                        onTogglePlayPause = {
                            haptics?.playbackToggle()
                            onTogglePlayPause()
                        },
                        onSkipPrevious = {
                            haptics?.playbackToggle()
                            onSkipPrevious()
                        },
                        onSkipNext = {
                            haptics?.playbackToggle()
                            onSkipNext()
                        },
                        onCycleRepeat = {
                            haptics?.playbackToggle()
                            onCycleRepeat()
                        },
                        onOpenNowPlaying = {
                            haptics?.lightClick()
                            onOpenNowPlaying()
                        },
                        onOpenDsp = {
                            haptics?.lightClick()
                            onOpenDsp()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CollapsedIslandContent(
    playbackState: PlaybackUiState,
    snapshot: SpectrumSnapshot,
    frameTick: State<Long>
) {
    val track = playbackState.currentTrack
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IslandArtworkThumb(
            artworkUri = track?.artworkUriString,
            sizeDp = 28
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track?.title ?: stringResource(R.string.island_idle_title),
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (track != null) {
                Text(
                    text = "${track.artist} • ${track.formatLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        MiniEqualizerBars(
            snapshot = snapshot,
            frameTick = frameTick,
            isPlaying = playbackState.isPlaying,
            modifier = Modifier.size(width = 26.dp, height = 18.dp)
        )
    }
}

@Composable
private fun ExpandedIslandContent(
    playbackState: PlaybackUiState,
    progressFlow: StateFlow<PlaybackProgress>,
    snapshot: SpectrumSnapshot,
    frameTick: State<Long>,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenDsp: () -> Unit
) {
    val track = playbackState.currentTrack
    val progressState by progressFlow.collectAsStateWithLifecycle()
    val progress = if (progressState.durationMs > 0L) {
        (progressState.positionMs.toFloat() / progressState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IslandArtworkThumb(
                artworkUri = track?.artworkUriString,
                sizeDp = 46
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track?.title ?: "No Track Selected",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = track?.artist ?: "Pick music from Library",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (track != null) {
                        Box(
                            modifier = Modifier
                                .background(
                                    color = if (track.isLossless) EmeraldMint.copy(alpha = 0.2f) else GlassElevated,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = track.formatLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (track.isLossless) EmeraldMint else HyperCyan
                            )
                        }
                    }
                }
            }

            MiniEqualizerBars(
                snapshot = snapshot,
                frameTick = frameTick,
                isPlaying = playbackState.isPlaying,
                modifier = Modifier.size(width = 30.dp, height = 22.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(GlassBorder)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(4.dp)
                        .background(
                            Brush.horizontalGradient(listOf(ElectricViolet, HyperCyan, PulseMagenta)),
                            shape = CircleShape
                        )
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDuration(progressState.positionMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = formatDuration(progressState.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onCycleRepeat,
                modifier = Modifier.testTag("island_loop_button")
            ) {
                val (icon, tint) = when (playbackState.repeatMode) {
                    RepeatModeState.OFF -> Icons.Rounded.Repeat to TextSecondary
                    RepeatModeState.ALL -> Icons.Rounded.Repeat to HyperCyan
                    RepeatModeState.ONE -> Icons.Rounded.RepeatOne to PulseMagenta
                }
                Icon(icon, contentDescription = "Cycle Loop Mode", tint = tint)
            }

            IconButton(
                onClick = onSkipPrevious,
                modifier = Modifier.testTag("island_prev_button")
            ) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = TextPrimary)
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(ElectricViolet, HyperCyan)))
                    .clickable(onClick = onTogglePlayPause)
                    .testTag("island_play_pause_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                    tint = TextPrimary
                )
            }

            IconButton(
                onClick = onSkipNext,
                modifier = Modifier.testTag("island_next_button")
            ) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = TextPrimary)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        onCollapse()
                        onOpenDsp()
                    },
                    modifier = Modifier.testTag("island_dsp_button")
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = "Open DSP Equalizer", tint = HyperCyan)
                }

                IconButton(
                    onClick = {
                        onCollapse()
                        onOpenNowPlaying()
                    },
                    modifier = Modifier.testTag("island_expand_player_button")
                ) {
                    Icon(Icons.Rounded.OpenInFull, contentDescription = "Open Now Playing", tint = TextPrimary)
                }

                IconButton(onClick = onCollapse) {
                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Collapse Dynamic Island", tint = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun IslandArtworkThumb(
    artworkUri: String?,
    sizeDp: Int
) {
    if (artworkUri != null) {
        AsyncImage(
            model = artworkUri,
            contentDescription = "Track artwork",
            placeholder = painterResource(R.drawable.img_default_album_art),
            error = painterResource(R.drawable.img_default_album_art),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
        )
    } else {
        Image(
            painter = painterResource(R.drawable.img_default_album_art),
            contentDescription = "Default artwork",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
        )
    }
}

@Composable
fun MiniEqualizerBars(
    snapshot: SpectrumSnapshot,
    frameTick: State<Long>,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick.value
        val barCount = 4
        val gap = size.width * 0.12f
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val (primary, secondary) = computeRhythmColors(
            bassEnergy = snapshot.bassEnergy,
            midEnergy = snapshot.midEnergy,
            trebleEnergy = snapshot.trebleEnergy,
            hueNormalized = snapshot.rhythmHueNormalized
        )

        val sampleIndices = intArrayOf(3, 12, 24, 38)
        for (i in 0 until barCount) {
            val energy = if (isPlaying) {
                snapshot.bins[sampleIndices[i]].coerceIn(0.18f, 1f)
            } else {
                0.22f
            }
            val barH = size.height * energy
            val x = i * (barWidth + gap)
            val y = size.height - barH
            val color = if (i % 2 == 0) primary else secondary
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
