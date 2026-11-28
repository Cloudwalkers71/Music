package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.AudioTrack
import com.example.model.SpectrumSnapshot
import com.example.model.formatDuration
import com.example.ui.components.MiniEqualizerBars
import com.example.ui.components.fluidPressScale
import com.example.ui.haptics.LocalHapticController
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.PulseMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PlaylistDetailScreen(
    playlistName: String,
    tracks: List<AudioTrack>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    snapshot: SpectrumSnapshot,
    frameTick: State<Long>,
    onBack: () -> Unit,
    onPlayFromIndex: (Int) -> Unit,
    onMoveTrack: (Int, Int) -> Unit,
    onRemoveTrack: (Long) -> Unit,
    contentTopPadding: Dp,
    contentBottomPadding: Dp
) {
    val haptics = LocalHapticController.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("playlist_detail_screen"),
        contentPadding = PaddingValues(
            top = contentTopPadding,
            bottom = contentBottomPadding,
            start = 16.dp,
            end = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = {
                            haptics?.lightClick()
                            onBack()
                        },
                        modifier = Modifier.testTag("playlist_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to playlists",
                            tint = TextPrimary
                        )
                    }
                    Column {
                        Text(
                            text = playlistName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${tracks.size} tracks",
                            style = MaterialTheme.typography.labelMedium,
                            color = HyperCyan
                        )
                    }
                }

                if (tracks.isNotEmpty()) {
                    Button(
                        onClick = {
                            haptics?.lightClick()
                            onPlayFromIndex(0)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play All")
                    }
                }
            }
        }

        if (tracks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(GlassSurface)
                        .border(1.dp, GlassBorder, RoundedCornerShape(20.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "This playlist is empty. Add songs from the Library menu.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        } else {
            itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
                val isCurrent = track.id == currentTrackId
                val rowInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fluidPressScale(rowInteraction, pressedScale = 0.97f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isCurrent) ElectricViolet.copy(alpha = 0.16f) else GlassSurface)
                        .border(
                            1.dp,
                            if (isCurrent) ElectricViolet.copy(alpha = 0.55f) else GlassBorder,
                            RoundedCornerShape(16.dp)
                        )
                        .clickable(
                            interactionSource = rowInteraction,
                            indication = androidx.compose.material3.ripple(color = HyperCyan)
                        ) {
                            haptics?.lightClick()
                            onPlayFromIndex(index)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isCurrent) {
                        MiniEqualizerBars(
                            snapshot = snapshot,
                            frameTick = frameTick,
                            isPlaying = isPlaying,
                            modifier = Modifier.size(width = 20.dp, height = 16.dp)
                        )
                    } else {
                        Text(
                            text = String.format("%02d", index + 1),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isCurrent) HyperCyan else TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${track.artist} • ${formatDuration(track.durationMs)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = {
                            if (index > 0) {
                                haptics?.lightClick()
                                onMoveTrack(index, index - 1)
                            }
                        },
                        enabled = index > 0
                    ) {
                        Icon(
                            Icons.Rounded.ArrowUpward,
                            contentDescription = "Move up",
                            tint = if (index > 0) TextPrimary else TextSecondary.copy(alpha = 0.3f)
                        )
                    }
                    IconButton(
                        onClick = {
                            if (index < tracks.lastIndex) {
                                haptics?.lightClick()
                                onMoveTrack(index, index + 1)
                            }
                        },
                        enabled = index < tracks.lastIndex
                    ) {
                        Icon(
                            Icons.Rounded.ArrowDownward,
                            contentDescription = "Move down",
                            tint = if (index < tracks.lastIndex) TextPrimary else TextSecondary.copy(alpha = 0.3f)
                        )
                    }
                    IconButton(onClick = {
                        haptics?.lightClick()
                        onRemoveTrack(track.id)
                    }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove from playlist",
                            tint = PulseMagenta
                        )
                    }
                }
            }
        }
    }
}
