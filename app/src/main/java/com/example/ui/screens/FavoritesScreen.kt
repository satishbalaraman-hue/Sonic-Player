package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.neumorphic.*
import com.example.viewmodel.MusicViewModel
import com.example.data.MusicTrack

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    viewModel: MusicViewModel,
    onBack: () -> Unit,
    onNavigateToNowPlaying: () -> Unit
) {
    val context = LocalContext.current
    val favoriteTracks by viewModel.favoriteTracks.collectAsState()
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "Favorites",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = Color(0xFF0E1C2C),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    Box(modifier = Modifier.padding(start = 16.dp)) {
                        NeuButton(
                            onClick = onBack,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                tint = accentColor,
                                contentDescription = "Back back favorites navigation",
                                modifier = Modifier.size(20.dp).align(Alignment.Center)
                            )
                        }
                    }
                },
                actions = {
                    Box(modifier = Modifier.padding(end = 16.dp)) {
                        NeuButton(
                            onClick = {
                                if (favoriteTracks.isNotEmpty()) {
                                    viewModel.playAllShuffled(favoriteTracks)
                                    onNavigateToNowPlaying()
                                } else {
                                    Toast.makeText(context, "No favorites to shuffle", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shuffle,
                                tint = accentColor,
                                contentDescription = "Shuffle favorites lists",
                                modifier = Modifier.size(22.dp).align(Alignment.Center)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = NeuBackground
                )
            )
        },
        containerColor = NeuBackground
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                if (favoriteTracks.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No favorite tracks. Enable a track's favorite heart in Now Playing.",
                                color = Color(0xFF787587),
                                fontSize = 14.sp
                            )
                        }
                    }
                } else {
                    items(favoriteTracks) { track ->
                        val isActive = currentTrack?.id == track.id

                        NeuCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(80.dp),
                            cornerRadius = 20.dp,
                            offset = 4.dp,
                            isPressed = isActive
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            viewModel.playTrack(track, favoriteTracks)
                                            onNavigateToNowPlaying()
                                        }
                                ) {
                                    Text(
                                        text = track.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = if (isActive) accentColor else Color(0xFF0E1C2C),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = track.artist,
                                        fontSize = 13.sp,
                                        color = Color(0xFF787587),
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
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
                                        if (isActive) {
                                            viewModel.togglePlayPause()
                                        } else {
                                            viewModel.playTrack(track, favoriteTracks)
                                            onNavigateToNowPlaying()
                                        }
                                    },
                                    modifier = Modifier.size(48.dp),
                                    cornerRadius = 24.dp,
                                    isActive = isActive,
                                    accentColor = accentColor
                                ) {
                                    Icon(
                                        imageVector = if (isActive && isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        tint = if (isActive) accentColor else Color(0xFF787587),
                                        contentDescription = "Playback toggle button items list",
                                        modifier = Modifier.size(22.dp)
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
