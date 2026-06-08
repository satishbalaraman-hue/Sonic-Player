package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.ui.neumorphic.*
import com.example.viewmodel.MusicViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    viewModel: MusicViewModel,
    onBack: () -> Unit
) {
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val progressMs by viewModel.playbackProgressMs.collectAsState()
    val durationMs by viewModel.trackDurationMs.collectAsState()

    val isShuffleEnabled by viewModel.isShuffleEnabled.collectAsState()
    val repeatMode by viewModel.repeatMode.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()

    val currentArtwork = rememberArtwork(currentTrack)

    val sleepTimerRemainingSeconds by viewModel.sleepTimerRemainingSeconds.collectAsState()
    var showSleepTimerDialog by remember { mutableStateOf(false) }

    val formattedProgress = formatTime(progressMs)
    val formattedDuration = "-" + formatTime(maxOf(0, durationMs - progressMs))

    val fileType = remember(currentTrack) {
        val path = currentTrack?.path ?: ""
        if (path.startsWith("http://", ignoreCase = true) || path.startsWith("https://", ignoreCase = true)) {
            "STREAM"
        } else {
            val ext = path.substringAfterLast('.', "").uppercase()
            if (ext.isNotEmpty() && ext.length in 2..5) ext else "AUDIO"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NeuBackground)
            .padding(horizontal = 24.dp)
            .padding(top = 16.dp, bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Now Playing Custom Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NeuButton(
                onClick = onBack,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("now_playing_back")
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Collapse playing view",
                    tint = Color(0xFF787587),
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "PLAYING FROM",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = Color(0xFF787587),
                    letterSpacing = 2.sp
                )
                Text(
                    text = "Library",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color(0xFF0E1C2C)
                )
            }

            NeuButton(
                onClick = { showSleepTimerDialog = true },
                modifier = Modifier
                    .size(40.dp)
                    .testTag("sleep_timer_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = "Sleep Timer",
                        tint = if (sleepTimerRemainingSeconds != null) accentColor else Color(0xFF787587),
                        modifier = Modifier.size(20.dp)
                    )
                    if (sleepTimerRemainingSeconds != null) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .align(Alignment.TopEnd)
                                .background(accentColor, shape = CircleShape)
                        )
                    }
                }
            }
        }

        // Heavy Extruded Picture frame for Album Art with 32dp corner-rounding
        NeuCard(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(vertical = 12.dp),
            cornerRadius = 32.dp,
            offset = 12.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFFE5EEFF))
            ) {
                if (currentTrack != null) {
                    Image(
                        painter = rememberAsyncImagePainter(currentArtwork),
                        contentDescription = "Album art picture",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = "Placeholder music art",
                            tint = accentColor,
                            modifier = Modifier.size(80.dp)
                        )
                    }
                }
            }
        }

        // Song details header + Favoriting Love Heart toggler
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = currentTrack?.title ?: "No Sound Selected",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0E1C2C),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = currentTrack?.artist ?: "Sonic Player Team",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF787587),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            NeuButton(
                onClick = {
                    currentTrack?.let { viewModel.toggleFavorite(it) }
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("favorite_button"),
                isActive = currentTrack?.isFavorite == true,
                accentColor = accentColor
            ) {
                Icon(
                    imageVector = if (currentTrack?.isFavorite == true) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Like favorite core tracker",
                    tint = if (currentTrack?.isFavorite == true) accentColor else Color(0xFF787587),
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Sliding custom Track seeker node
        Column(modifier = Modifier.fillMaxWidth()) {
            val progressRatio = if (durationMs > 0) {
                (progressMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }

            // Align secondary track representation and active thumbs perfectly in a overlay Box
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterStart
            ) {
                // Neumorphic Sliding track
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(NeuBackground)
                ) {
                    // Active timeline fill matching user chosen color
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progressRatio)
                            .background(accentColor)
                    )
                }

                // Interactive basic progress control mimicking neumorphism sliders
                Slider(
                    value = progressRatio,
                    onValueChange = { ratio ->
                        viewModel.seekTo((ratio * durationMs).toInt())
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.Transparent,
                        inactiveTrackColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("progress_slider"),
                    thumb = {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .neuShadow(cornerRadius = 12.dp, offset = 2.dp)
                                .background(Color.White, shape = CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(accentColor, shape = CircleShape)
                            )
                        }
                    }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formattedProgress,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF787587)
                )

                Box(
                    modifier = Modifier
                        .background(NeuBackground, shape = RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = fileType,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        letterSpacing = 0.5.sp
                    )
                }

                Text(
                    text = formattedDuration,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF787587)
                )
            }
        }

        // Tactile Control buttons stack
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Shuffle Control
            NeuButton(
                onClick = { viewModel.toggleShuffle() },
                modifier = Modifier.size(48.dp),
                isActive = isShuffleEnabled,
                accentColor = accentColor
            ) {
                Icon(
                    imageVector = Icons.Default.Shuffle,
                    contentDescription = "Shuffle toggle button",
                    tint = if (isShuffleEnabled) accentColor else Color(0xFF787587),
                    modifier = Modifier.size(20.dp)
                )
            }

            // Previous Control
            NeuButton(
                onClick = { viewModel.skipToPrevious() },
                modifier = Modifier
                    .size(64.dp)
                    .testTag("prev_button")
            ) {
                Icon(
                    imageVector = Icons.Default.SkipPrevious,
                    contentDescription = "Skip back",
                    tint = Color(0xFF0E1C2C),
                    modifier = Modifier.size(28.dp)
                )
            }

            // Primary core Play/Pause controller with thick molding
            NeuButton(
                onClick = { viewModel.togglePlayPause() },
                modifier = Modifier
                    .size(80.dp)
                    .testTag("play_pause_button"),
                isActive = isPlaying,
                accentColor = accentColor
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(NeuBackground)
                        .align(Alignment.Center),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Trigger playback actions",
                        tint = accentColor,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            // Next Control
            NeuButton(
                onClick = { viewModel.skipToNext() },
                modifier = Modifier
                    .size(64.dp)
                    .testTag("next_button")
            ) {
                Icon(
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = "Skip forwards",
                    tint = Color(0xFF0E1C2C),
                    modifier = Modifier.size(28.dp)
                )
            }

            // Repeat Control
            NeuButton(
                onClick = { viewModel.toggleRepeat() },
                modifier = Modifier.size(48.dp),
                isActive = repeatMode != 0,
                accentColor = accentColor
            ) {
                Icon(
                    imageVector = if (repeatMode == 2) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    contentDescription = when (repeatMode) {
                        1 -> "Repeat list"
                        2 -> "Repeat track"
                        else -> "Repeat off"
                    },
                    tint = if (repeatMode != 0) accentColor else Color(0xFF787587),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Devices/Podcasts queues footings
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .height(32.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (currentTrack?.isHiRes == true) {
                Box(
                    modifier = Modifier
                        .background(accentColor, shape = RoundedCornerShape(6.dp))
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "HR",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
            }
        }

        if (showSleepTimerDialog) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { showSleepTimerDialog = false }
            ) {
                NeuCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .wrapContentHeight(),
                    cornerRadius = 24.dp,
                    offset = 3.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .neuShadow(cornerRadius = 32.dp, offset = 3.dp)
                                .background(
                                    brush = Brush.linearGradient(
                                        colors = listOf(Color.White, Color(0xFFEFF3FA))
                                    ),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = "Sleep Timer Clock",
                                tint = accentColor,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Text(
                            text = "Sleep Timer",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color(0xFF0E1C2C),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        if (sleepTimerRemainingSeconds != null) {
                            val mins = sleepTimerRemainingSeconds!! / 60
                            val secs = sleepTimerRemainingSeconds!! % 60
                            Text(
                                text = "Pausing playback in ${mins}m ${secs}s",
                                color = accentColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Text(
                                text = "Choose a countdown to automatically pause your music playback when you fall asleep.",
                                color = Color(0xFF787587),
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        val timerMinutes = listOf(5, 15, 30, 45, 60)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            timerMinutes.chunked(3).forEach { chunk ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    chunk.forEach { mins ->
                                        NeuButton(
                                            onClick = {
                                                viewModel.setSleepTimer(mins)
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(38.dp),
                                            cornerRadius = 10.dp,
                                            accentColor = accentColor
                                        ) {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "${mins} Min",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = Color(0xFF0E1C2C)
                                                )
                                            }
                                        }
                                    }
                                    if (chunk.size < 3) {
                                        repeat(3 - chunk.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            if (sleepTimerRemainingSeconds != null) {
                                NeuButton(
                                    onClick = {
                                        viewModel.cancelSleepTimer()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp),
                                    cornerRadius = 14.dp,
                                    accentColor = accentColor
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Cancel",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = Color(0xFFE57373)
                                        )
                                    }
                                }
                            }

                            NeuButton(
                                onClick = { showSleepTimerDialog = false },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                                cornerRadius = 14.dp,
                                accentColor = accentColor
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Close",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = accentColor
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

// Convert track milliseconds to standard MM:SS display
fun formatTime(ms: Int): String {
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format("%02d:%02d", min, sec)
}
