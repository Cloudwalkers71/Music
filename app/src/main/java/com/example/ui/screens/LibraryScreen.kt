package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassElevated
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.OledBlack
import com.example.ui.theme.PulseMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.FormatFilter
import com.example.ui.viewmodel.LibraryTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    tracks: List<AudioTrack>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    snapshot: SpectrumSnapshot,
    frameTick: State<Long>,
    favoriteIds: Set<Long>,
    playlists: List<PlaylistSummary>,
    searchQuery: String,
    formatFilter: FormatFilter,
    libraryTab: LibraryTab,
    isScanning: Boolean,
    hasStoragePermission: Boolean,
    hasRecordAudioPermission: Boolean,
    onRequestStoragePermission: () -> Unit,
    onRequestRecordAudioPermission: () -> Unit,
    onImportAudioFiles: () -> Unit,
    onRescan: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onFormatFilterChange: (FormatFilter) -> Unit,
    onLibraryTabChange: (LibraryTab) -> Unit,
    onPlayTrackList: (List<AudioTrack>, Int) -> Unit,
    onToggleFavorite: (AudioTrack) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onAddTrackToPlaylist: (Long, AudioTrack) -> Unit,
    onCreatePlaylistAndAdd: (String, AudioTrack) -> Unit,
    contentTopPadding: androidx.compose.ui.unit.Dp,
    contentBottomPadding: androidx.compose.ui.unit.Dp
) {
    val haptics = LocalHapticController.current
    var trackForPlaylistSheet by remember { mutableStateOf<AudioTrack?>(null) }
    var newPlaylistName by remember { mutableStateOf("") }

    val albums = remember(tracks) {
        tracks.groupBy { it.album }.entries.sortedBy { it.key.lowercase() }.toList()
    }
    val artists = remember(tracks) {
        tracks.groupBy { it.artist }.entries.sortedBy { it.key.lowercase() }.toList()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_screen"),
        contentPadding = PaddingValues(
            top = contentTopPadding,
            bottom = contentBottomPadding,
            start = 16.dp,
            end = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Local Library",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "${tracks.size} offline tracks ready",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = {
                            haptics?.lightClick()
                            onRescan()
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(GlassSurface)
                            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                            .testTag("rescan_library_button")
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = HyperCyan
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Rescan local audio",
                                tint = HyperCyan
                            )
                        }
                    }

                    Button(
                        onClick = {
                            haptics?.lightClick()
                            onImportAudioFiles()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricViolet,
                            contentColor = TextPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("import_audio_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Import", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Storage permission banner if needed
        if (!hasStoragePermission) {
            item {
                PermissionCard(
                    title = "Scan Device Music Storage",
                    subtitle = "Grant local audio access to automatically list MP3, FLAC, WAV, AAC, OGG, and OPUS tracks.",
                    buttonText = "Allow Storage Scan",
                    accentColor = ElectricViolet,
                    onAction = onRequestStoragePermission,
                    tag = "grant_storage_permission_button"
                )
            }
        }

        // Live FFT Visualizer prompt if RECORD_AUDIO not yet granted
        if (!hasRecordAudioPermission) {
            item {
                PermissionCard(
                    title = "Unlock Live Audio FFT Visualizer",
                    subtitle = "Enable audio-capture permission for real-time hardware spectrum reactivity (harmonic sync is active meanwhile).",
                    buttonText = "Enable Live FFT",
                    accentColor = HyperCyan,
                    onAction = onRequestRecordAudioPermission,
                    tag = "grant_fft_permission_button"
                )
            }
        }

        // Search input
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search songs, artists, FLAC, MP3...", color = TextSecondary) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = HyperCyan)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = GlassSurface,
                    unfocusedContainerColor = GlassSurface,
                    focusedBorderColor = ElectricViolet,
                    unfocusedBorderColor = GlassBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_search_input")
            )
        }

        // Library tabs & Format filter chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LibraryTab.entries.forEach { tab ->
                        val selected = tab == libraryTab
                        FilterChip(
                            selected = selected,
                            onClick = {
                                haptics?.lightClick()
                                onLibraryTabChange(tab)
                            },
                            label = { Text(tab.label) },
                            leadingIcon = {
                                val icon = when (tab) {
                                    LibraryTab.TRACKS -> Icons.Rounded.LibraryMusic
                                    LibraryTab.ALBUMS -> Icons.Rounded.Album
                                    LibraryTab.ARTISTS -> Icons.Rounded.Person
                                }
                                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = GlassSurface,
                                labelColor = TextSecondary,
                                iconColor = TextSecondary,
                                selectedContainerColor = ElectricViolet.copy(alpha = 0.25f),
                                selectedLabelColor = TextPrimary,
                                selectedLeadingIconColor = HyperCyan
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = GlassBorder,
                                selectedBorderColor = ElectricViolet
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FormatFilter.entries.forEach { filter ->
                        val selected = filter == formatFilter
                        FilterChip(
                            selected = selected,
                            onClick = {
                                haptics?.lightClick()
                                onFormatFilterChange(filter)
                            },
                            label = { Text(filter.label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = GlassSurface,
                                labelColor = TextSecondary,
                                selectedContainerColor = HyperCyan.copy(alpha = 0.2f),
                                selectedLabelColor = HyperCyan
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = GlassBorder,
                                selectedBorderColor = HyperCyan
                            )
                        )
                    }
                }
            }
        }

        // Empty State
        if (tracks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(GlassSurface)
                        .border(1.dp, GlassBorder, RoundedCornerShape(24.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AudioFile,
                            contentDescription = null,
                            tint = HyperCyan,
                            modifier = Modifier.size(52.dp)
                        )
                        Text(
                            text = "No Offline Audio Found Yet",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "Scan your device music folders or import local MP3, FLAC, WAV, AAC, OGG, or OPUS files directly.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onImportAudioFiles,
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                            ) {
                                Text("Pick Audio Files")
                            }
                            if (!hasStoragePermission) {
                                OutlinedButton(onClick = onRequestStoragePermission) {
                                    Text("Allow Scan", color = HyperCyan)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            when (libraryTab) {
                LibraryTab.TRACKS -> {
                    itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
                        TrackRow(
                            track = track,
                            isCurrent = track.id == currentTrackId,
                            isPlaying = isPlaying,
                            isFavorite = track.id in favoriteIds,
                            snapshot = snapshot,
                            frameTick = frameTick,
                            onClick = { onPlayTrackList(tracks, index) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToPlaylist = { trackForPlaylistSheet = track }
                        )
                    }
                }

                LibraryTab.ALBUMS -> {
                    items(albums, key = { it.key }) { (albumName, albumTracks) ->
                        GroupCardRow(
                            title = albumName,
                            subtitle = "${albumTracks.firstOrNull()?.artist ?: "Various"} • ${albumTracks.size} tracks",
                            artworkUri = albumTracks.firstOrNull { it.artworkUriString != null }?.artworkUriString,
                            onPlayAll = { onPlayTrackList(albumTracks, 0) }
                        )
                    }
                }

                LibraryTab.ARTISTS -> {
                    items(artists, key = { it.key }) { (artistName, artistTracks) ->
                        GroupCardRow(
                            title = artistName,
                            subtitle = "${artistTracks.size} tracks • ${artistTracks.map { it.formatLabel }.distinct().joinToString(", ")}",
                            artworkUri = artistTracks.firstOrNull { it.artworkUriString != null }?.artworkUriString,
                            onPlayAll = { onPlayTrackList(artistTracks, 0) }
                        )
                    }
                }
            }
        }
    }

    // Add to Playlist Modal Sheet
    trackForPlaylistSheet?.let { selectedTrack ->
        ModalBottomSheet(
            onDismissRequest = { trackForPlaylistSheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = GlassElevated,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Add \"${selectedTrack.title}\" to Playlist",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        placeholder = { Text("New playlist name", color = TextSecondary) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (newPlaylistName.isNotBlank()) {
                                onCreatePlaylistAndAdd(newPlaylistName, selectedTrack)
                                newPlaylistName = ""
                                trackForPlaylistSheet = null
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                    ) {
                        Text("Create")
                    }
                }

                if (playlists.isEmpty()) {
                    Text(
                        text = "No custom playlists yet. Create one above!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                } else {
                    playlists.forEach { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(GlassSurface)
                                .clickable {
                                    onAddTrackToPlaylist(pl.id, selectedTrack)
                                    trackForPlaylistSheet = null
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(pl.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("${pl.trackCount} tracks", style = MaterialTheme.typography.labelMedium, color = HyperCyan)
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    subtitle: String,
    buttonText: String,
    accentColor: androidx.compose.ui.graphics.Color,
    onAction: () -> Unit,
    tag: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(accentColor.copy(alpha = 0.12f))
            .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = accentColor)
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        TextButton(
            onClick = onAction,
            modifier = Modifier
                .align(Alignment.End)
                .testTag(tag)
        ) {
            Text(buttonText, color = accentColor, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun GroupCardRow(
    title: String,
    subtitle: String,
    artworkUri: String?,
    onPlayAll: () -> Unit
) {
    val haptics = LocalHapticController.current
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fluidPressScale(interactionSource, pressedScale = 0.97f)
            .clip(RoundedCornerShape(18.dp))
            .background(GlassSurface.copy(alpha = 0.8f))
            .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = HyperCyan)
            ) {
                haptics?.lightClick()
                onPlayAll()
            }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (artworkUri != null) {
            AsyncImage(
                model = artworkUri,
                contentDescription = title,
                placeholder = painterResource(R.drawable.img_default_album_art),
                error = painterResource(R.drawable.img_default_album_art),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
        } else {
            Image(
                painter = painterResource(R.drawable.img_default_album_art),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ElectricViolet.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play $title", tint = HyperCyan)
        }
    }
}
