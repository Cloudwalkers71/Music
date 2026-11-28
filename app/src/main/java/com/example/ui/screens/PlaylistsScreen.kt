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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AudioTrack
import com.example.model.PlaylistSummary
import com.example.model.SpectrumSnapshot
import com.example.ui.components.TrackRow
import com.example.ui.components.fluidPressScale
import com.example.ui.haptics.LocalHapticController
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassElevated
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.PulseMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistSummary>,
    favoriteTracks: List<AudioTrack>,
    recentTracks: List<AudioTrack>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    snapshot: SpectrumSnapshot,
    frameTick: State<Long>,
    favoriteIds: Set<Long>,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onPlayTrackList: (List<AudioTrack>, Int) -> Unit,
    onToggleFavorite: (AudioTrack) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    contentTopPadding: Dp,
    contentBottomPadding: Dp
) {
    val haptics = LocalHapticController.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PlaylistSummary?>(null) }
    var playlistNameDraft by remember { mutableStateOf("") }
    var selectedSmartView by remember { mutableStateOf<String?>(null) } // null, "favorites", "recent"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("playlists_screen"),
        contentPadding = PaddingValues(
            top = contentTopPadding,
            bottom = contentBottomPadding,
            start = 16.dp,
            end = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Playlists",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "${playlists.size} custom • ${favoriteTracks.size} favorites",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }

                Button(
                    onClick = {
                        haptics?.lightClick()
                        playlistNameDraft = ""
                        showCreateDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("create_playlist_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Playlist", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Smart Collections Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SmartCollectionCard(
                    title = "Favorites",
                    count = favoriteTracks.size,
                    icon = Icons.Rounded.Favorite,
                    accent = PulseMagenta,
                    selected = selectedSmartView == "favorites",
                    onClick = {
                        haptics?.lightClick()
                        selectedSmartView = if (selectedSmartView == "favorites") null else "favorites"
                    },
                    onPlayAll = {
                        haptics?.lightClick()
                        if (favoriteTracks.isNotEmpty()) onPlayTrackList(favoriteTracks, 0)
                    },
                    modifier = Modifier.weight(1f)
                )

                SmartCollectionCard(
                    title = "Recents",
                    count = recentTracks.size,
                    icon = Icons.Rounded.History,
                    accent = HyperCyan,
                    selected = selectedSmartView == "recent",
                    onClick = {
                        haptics?.lightClick()
                        selectedSmartView = if (selectedSmartView == "recent") null else "recent"
                    },
                    onPlayAll = {
                        haptics?.lightClick()
                        if (recentTracks.isNotEmpty()) onPlayTrackList(recentTracks, 0)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (selectedSmartView != null) {
            val activeList = if (selectedSmartView == "favorites") favoriteTracks else recentTracks
            val heading = if (selectedSmartView == "favorites") "Favorite Tracks" else "Recently Played"
            item {
                Text(
                    text = heading,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (activeList.isEmpty()) {
                item {
                    Text(
                        text = "Nothing here yet. Tap the heart icon or play tracks from Library.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            } else {
                itemsIndexed(activeList, key = { _, t -> "smart_${selectedSmartView}_${t.id}" }) { idx, track ->
                    TrackRow(
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        isPlaying = isPlaying,
                        isFavorite = track.id in favoriteIds,
                        snapshot = snapshot,
                        frameTick = frameTick,
                        onClick = { onPlayTrackList(activeList, idx) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToPlaylist = {}
                    )
                }
            }
        }

        item {
            Text(
                text = "Your Playlists",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        if (playlists.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(GlassSurface)
                        .border(1.dp, GlassBorder, RoundedCornerShape(22.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = ElectricViolet,
                            modifier = Modifier.size(44.dp)
                        )
                        Text("Create Your First Playlist", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            "Organize offline mixes for workouts, late-night drives, or studio sessions.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(playlists, key = { it.id }) { playlist ->
                PlaylistCard(
                    playlist = playlist,
                    onOpen = { onOpenPlaylist(playlist.id) },
                    onRename = {
                        playlistNameDraft = playlist.name
                        renameTarget = playlist
                    },
                    onDelete = { onDeletePlaylist(playlist.id) }
                )
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = GlassElevated,
            title = { Text("Create Playlist", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = playlistNameDraft,
                    onValueChange = { playlistNameDraft = it },
                    placeholder = { Text("e.g. Late Night Bass", color = TextSecondary) },
                    singleLine = true,
                    modifier = Modifier.testTag("playlist_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (playlistNameDraft.isNotBlank()) {
                            onCreatePlaylist(playlistNameDraft)
                            showCreateDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = GlassElevated,
            title = { Text("Rename Playlist", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = playlistNameDraft,
                    onValueChange = { playlistNameDraft = it },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (playlistNameDraft.isNotBlank()) {
                            onRenamePlaylist(target.id, playlistNameDraft)
                            renameTarget = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SmartCollectionCard(
    title: String,
    count: Int,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    onPlayAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .fluidPressScale(interactionSource, pressedScale = 0.96f)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(accent.copy(alpha = if (selected) 0.28f else 0.16f), GlassSurface)
                )
            )
            .border(
                width = 1.dp,
                color = if (selected) accent else GlassBorder,
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = accent),
                onClick = onClick
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = accent)
            if (count > 0) {
                IconButton(onClick = onPlayAll, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play $title", tint = TextPrimary)
                }
            }
        }
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text("$count tracks", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        }
    }
}

@Composable
private fun PlaylistCard(
    playlist: PlaylistSummary,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val haptics = LocalHapticController.current
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fluidPressScale(interactionSource, pressedScale = 0.97f)
            .clip(RoundedCornerShape(20.dp))
            .background(GlassSurface.copy(alpha = 0.8f))
            .border(1.dp, GlassBorder, RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = HyperCyan)
            ) {
                haptics?.lightClick()
                onOpen()
            }
            .padding(12.dp)
            .testTag("playlist_card_${playlist.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (playlist.coverUriString != null) {
            AsyncImage(
                model = playlist.coverUriString,
                contentDescription = playlist.name,
                placeholder = painterResource(R.drawable.img_default_album_art),
                error = painterResource(R.drawable.img_default_album_art),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
        } else {
            Image(
                painter = painterResource(R.drawable.img_default_album_art),
                contentDescription = playlist.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${playlist.trackCount} tracks",
                style = MaterialTheme.typography.labelMedium,
                color = HyperCyan
            )
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Playlist options", tint = TextSecondary)
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = GlassElevated
            ) {
                DropdownMenuItem(
                    text = { Text("Rename", color = TextPrimary) },
                    leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null, tint = HyperCyan) },
                    onClick = {
                        menuExpanded = false
                        onRename()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Delete", color = PulseMagenta) },
                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = PulseMagenta) },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}
