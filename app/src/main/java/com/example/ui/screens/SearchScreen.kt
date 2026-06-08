package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.neumorphic.*
import com.example.viewmodel.MusicViewModel
import com.example.viewmodel.SearchResultItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: MusicViewModel,
    onNavigateToNowPlaying: () -> Unit,
    onNavigateToAlbums: () -> Unit,
    onNavigateToTracksList: () -> Unit
) {
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchCategory by viewModel.searchCategory.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NeuBackground)
            .padding(horizontal = 24.dp)
            .padding(top = 16.dp, bottom = 24.dp)
    ) {
        Text(
            text = "Search",
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF0E1C2C),
            modifier = Modifier.padding(vertical = 12.dp)
        )

        // Inset soft pneumatic searching bar with 3D carved basin look
        NeuCard(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .border(
                    width = 1.5.dp,
                    color = Color(0xFFCCD3DE).copy(alpha = 0.6f),
                    shape = RoundedCornerShape(29.dp)
                ),
            cornerRadius = 29.dp,
            offset = 6.dp,
            isPressed = true
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search icon label",
                    tint = Color(0xFF787587),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                TextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    placeholder = {
                        Text(
                            text = "Search artists, albums, tracks...",
                            color = Color(0xFF787587),
                            fontSize = 15.sp
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = Color.Black,
                        fontSize = 15.sp
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_field"),
                    colors = TextFieldDefaults.colors(
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    ),
                    singleLine = true
                )
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Microphone voice searching",
                    tint = Color(0xFF787587),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Horizontal Category selectors
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
        ) {
            val categories = listOf("Artists", "Albums", "Tracks")
            categories.forEach { category ->
                val isSelected = searchCategory == category
                NeuButton(
                    onClick = { 
                        if (isSelected) {
                            viewModel.setSearchCategory(null)
                        } else {
                            viewModel.setSearchCategory(category)
                        }
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .widthIn(min = 96.dp)
                        .testTag("search_tab_${category.lowercase()}"),
                    cornerRadius = 24.dp,
                    isActive = isSelected,
                    accentColor = accentColor
                ) {
                    Text(
                        text = category,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (isSelected) accentColor else Color(0xFF474555)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Searched outcome rows
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (searchResults.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (searchQuery.trim().isEmpty()) {
                                "Type above to search for tracks, artists, or albums."
                            } else {
                                "No results found for \"$searchQuery\""
                            },
                            color = Color(0xFF787587),
                            fontSize = 14.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            } else {
                items(searchResults) { resultItem ->
                    when (resultItem) {
                        is SearchResultItem.ArtistResult -> {
                            val artistArtwork = rememberArtwork(resultItem.tracks.firstOrNull(), resultItem.artUrl)
                            NeuCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(76.dp),
                                cornerRadius = 16.dp,
                                offset = 4.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                viewModel.setSelectedArtist(resultItem.artist)
                                                onNavigateToAlbums()
                                            }
                                    ) {
                                        androidx.compose.foundation.Image(
                                            painter = coil.compose.rememberAsyncImagePainter(artistArtwork),
                                            contentDescription = "Artist Art",
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                        )
                                        Spacer(modifier = Modifier.width(16.dp))
                                        Column {
                                            Text(
                                                text = resultItem.artist,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF0E1C2C)
                                            )
                                            Text(
                                                text = "Artist • ${resultItem.tracks.size} tracks",
                                                fontSize = 12.sp,
                                                color = Color(0xFF787587)
                                            )
                                        }
                                    }

                                    NeuButton(
                                        onClick = {
                                            if (resultItem.tracks.isNotEmpty()) {
                                                viewModel.playTrack(resultItem.tracks.first(), resultItem.tracks)
                                                onNavigateToNowPlaying()
                                            }
                                        },
                                        modifier = Modifier.size(40.dp),
                                        cornerRadius = 20.dp,
                                        accentColor = accentColor
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Play Artist",
                                            tint = accentColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                        is SearchResultItem.AlbumResult -> {
                            val albumArtwork = rememberArtwork(resultItem.tracks.firstOrNull(), resultItem.artUrl)
                            NeuCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(76.dp),
                                cornerRadius = 16.dp,
                                offset = 4.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                viewModel.setSelectedArtist(resultItem.artist)
                                                viewModel.setSelectedAlbum(resultItem.album)
                                                onNavigateToTracksList()
                                            }
                                    ) {
                                        androidx.compose.foundation.Image(
                                            painter = coil.compose.rememberAsyncImagePainter(albumArtwork),
                                            contentDescription = "Album Art",
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                        )
                                        Spacer(modifier = Modifier.width(16.dp))
                                        Column {
                                            Text(
                                                text = resultItem.album,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF0E1C2C)
                                            )
                                            Text(
                                                text = "Album • By ${resultItem.artist}",
                                                fontSize = 12.sp,
                                                color = Color(0xFF787587)
                                            )
                                        }
                                    }

                                    NeuButton(
                                        onClick = {
                                            if (resultItem.tracks.isNotEmpty()) {
                                                viewModel.playTrack(resultItem.tracks.first(), resultItem.tracks)
                                                onNavigateToNowPlaying()
                                            }
                                        },
                                        modifier = Modifier.size(40.dp),
                                        cornerRadius = 20.dp,
                                        accentColor = accentColor
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Play Album",
                                            tint = accentColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                        is SearchResultItem.TrackResult -> {
                            val track = resultItem.track
                            val trackArtwork = rememberArtwork(track)
                            val trackQueue = searchResults.filterIsInstance<SearchResultItem.TrackResult>().map { it.track }
                            val playQueue = if (trackQueue.contains(track)) trackQueue else listOf(track)
                            NeuCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(76.dp),
                                cornerRadius = 16.dp,
                                offset = 4.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                viewModel.playTrack(track, playQueue)
                                                onNavigateToNowPlaying()
                                            }
                                    ) {
                                        androidx.compose.foundation.Image(
                                            painter = coil.compose.rememberAsyncImagePainter(trackArtwork),
                                            contentDescription = "Track Art",
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                        )
                                        Spacer(modifier = Modifier.width(16.dp))
                                        Column {
                                            Text(
                                                text = track.title,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF0E1C2C)
                                            )
                                            Text(
                                                text = "${track.artist} • ${track.album}",
                                                fontSize = 12.sp,
                                                color = Color(0xFF787587)
                                            )
                                        }
                                    }

                                    if (track.isHiRes) {
                                        Box(
                                            modifier = Modifier
                                                .padding(end = 12.dp)
                                                .background(accentColor.copy(alpha = 0.12f), shape = RoundedCornerShape(6.dp))
                                                .border(1.5.dp, accentColor, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = "HR",
                                                color = accentColor,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    NeuButton(
                                        onClick = {
                                            viewModel.playTrack(track, playQueue)
                                            onNavigateToNowPlaying()
                                        },
                                        modifier = Modifier.size(40.dp),
                                        cornerRadius = 20.dp,
                                        accentColor = accentColor
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Play Track",
                                            tint = accentColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
