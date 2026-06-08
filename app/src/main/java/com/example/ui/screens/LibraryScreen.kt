package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.rememberAsyncImagePainter
import com.example.data.MusicTrack
import com.example.ui.screens.ArtworkFetcher
import com.example.ui.neumorphic.*
import com.example.viewmodel.MusicViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: MusicViewModel,
    onNavigateToNowPlaying: () -> Unit,
    onNavigateToTracksList: () -> Unit,
    onNavigateToArtistDetail: () -> Unit,
    onNavigateToAlbumArtists: () -> Unit,
    onNavigateToAlbums: () -> Unit,
    onNavigateToFavorites: () -> Unit
) {
    val context = LocalContext.current
    val allTracks by viewModel.allTracks.collectAsState()
    val favoriteTracks by viewModel.favoriteTracks.collectAsState()
    val libraryArtists by viewModel.libraryArtists.collectAsState()
    val libraryAlbums by viewModel.libraryAlbums.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()
    val recentlyPlayedArtists by viewModel.recentlyPlayedArtists.collectAsState()

    var showAlbumsDialog by remember { mutableStateOf(false) }
    var showPermissionPromptDialog by remember { mutableStateOf(false) }

    val sharedPrefs = remember(context) { context.getSharedPreferences("music_player_prefs", android.content.Context.MODE_PRIVATE) }

    // Scan result notification mapping and selection filters reset when entering Library screen
    LaunchedEffect(Unit) {
        viewModel.setSelectedArtist(null)
        viewModel.setSelectedAlbum(null)
        viewModel.scanResultCount.collect { count ->
            Toast.makeText(context, "Scan complete! Found $count local tracks.", Toast.LENGTH_LONG).show()
        }
    }

    // Storage permissions launcher
    val permissionToRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            val path = sharedPrefs.getString("selected_folder_path", null)
            if (path == null) {
                Toast.makeText(context, "Permission granted! Please configure your Music Folder in Settings.", Toast.LENGTH_LONG).show()
            } else {
                viewModel.scanMedia(path)
            }
        } else {
            Toast.makeText(context, "Storage access permission denied. Seeded tracks remain available.", Toast.LENGTH_LONG).show()
        }
    }

    val performScanClick = {
        val permissionCheck = ContextCompat.checkSelfPermission(context, permissionToRequest)
        if (permissionCheck == PackageManager.PERMISSION_GRANTED) {
            val path = sharedPrefs.getString("selected_folder_path", null)
            if (path == null) {
                Toast.makeText(context, "Please configure your Music Folder in Settings first.", Toast.LENGTH_LONG).show()
            } else {
                viewModel.scanMedia(path)
            }
        } else {
            val hasPrompted = sharedPrefs.getBoolean("has_prompted_file_access", false)
            if (!hasPrompted) {
                showPermissionPromptDialog = true
            } else {
                permissionLauncher.launch(permissionToRequest)
            }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "Library",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = Color(0xFF0E1C2C)
                    )
                },
                navigationIcon = {
                    Box(modifier = Modifier.padding(start = 16.dp)) {
                        NeuButton(
                            onClick = {
                                Toast.makeText(context, "Sonic Tactility Neumorphic Music Player", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Menu icon bar",
                                tint = Color(0xFF787587),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                },
                actions = {
                    Box(modifier = Modifier.padding(end = 16.dp)) {
                        NeuButton(
                            onClick = performScanClick,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("scan_button"),
                            accentColor = accentColor
                        ) {
                            Icon(
                                imageVector = Icons.Default.Autorenew,
                                contentDescription = "Scan button",
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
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
            Spacer(modifier = Modifier.height(16.dp))

            // Scrollable Category Selection Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Button 1: Artists shortcut
                NeuButton(
                    onClick = { onNavigateToArtistDetail() },
                    modifier = Modifier
                        .width(105.dp)
                        .fillMaxHeight()
                        .testTag("button_artists"),
                    cornerRadius = 16.dp,
                    accentColor = accentColor
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Artists",
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Artists",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFF0E1C2C)
                        )
                    }
                }

                // Button 2: Album Artists shortcut
                NeuButton(
                    onClick = { onNavigateToAlbumArtists() },
                    modifier = Modifier
                        .width(135.dp)
                        .fillMaxHeight()
                        .testTag("button_album_artists"),
                    cornerRadius = 16.dp,
                    accentColor = accentColor
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Group,
                            contentDescription = "Album Artists",
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Album Artists",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFF0E1C2C)
                        )
                    }
                }

                // Button 3: Albums shortcut
                NeuButton(
                    onClick = {
                        viewModel.setSelectedArtist(null)
                        onNavigateToAlbums()
                    },
                    modifier = Modifier
                        .width(105.dp)
                        .fillMaxHeight()
                        .testTag("button_albums"),
                    cornerRadius = 16.dp,
                    accentColor = accentColor
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Album,
                            contentDescription = "Albums",
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Albums",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFF0E1C2C)
                        )
                    }
                }

                // Button 4: Tracks shortcut
                NeuButton(
                    onClick = {
                        viewModel.setSelectedArtist(null)
                        viewModel.setSelectedAlbum(null)
                        onNavigateToTracksList()
                    },
                    modifier = Modifier
                        .width(105.dp)
                        .fillMaxHeight()
                        .testTag("button_tracks"),
                    cornerRadius = 16.dp,
                    accentColor = accentColor
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = "Tracks",
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Tracks",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFF0E1C2C)
                        )
                    }
                }

                // Button 5: Favorites shortcut
                NeuButton(
                    onClick = { onNavigateToFavorites() },
                    modifier = Modifier
                        .width(115.dp)
                        .fillMaxHeight()
                        .testTag("button_favorites"),
                    cornerRadius = 16.dp,
                    accentColor = accentColor
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = "Favorites",
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Favorites",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFF0E1C2C)
                        )
                    }
                }
            }



            Spacer(modifier = Modifier.height(28.dp))

            // Main Display Switch depending on selector indices
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Recent Artists Grid preview
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = "Recent Artists",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0E1C2C)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (recentlyPlayedArtists.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .width(100.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                NeuCard(
                                    modifier = Modifier.size(88.dp),
                                    cornerRadius = 44.dp
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MusicNote,
                                            contentDescription = "No recent artists",
                                            tint = Color(0xFF787587),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No Recent Artists",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF787587),
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            recentlyPlayedArtists.forEach { artist ->
                                Column(
                                    modifier = Modifier
                                        .width(100.dp)
                                        .clickable {
                                            viewModel.setSelectedArtist(artist.name)
                                            onNavigateToAlbums()
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    val artistArtwork = rememberArtwork(artist.tracks.firstOrNull(), artist.artUrl)
                                    NeuCard(
                                        modifier = Modifier.size(88.dp),
                                        cornerRadius = 44.dp
                                    ) {
                                        Image(
                                            painter = rememberAsyncImagePainter(artistArtwork),
                                            contentDescription = artist.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(6.dp)
                                                .clip(CircleShape)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = artist.name,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF0E1C2C),
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }

        if (showPermissionPromptDialog) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { showPermissionPromptDialog = false }
            ) {
                NeuCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .wrapContentHeight(),
                    cornerRadius = 24.dp,
                    offset = 1.dp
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
                                .neuShadow(cornerRadius = 32.dp, offset = 1.dp)
                                .background(
                                    brush = Brush.linearGradient(
                                        colors = listOf(Color.White, Color(0xFFEFF3FA))
                                    ),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = "Storage Folder icon",
                                tint = accentColor,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Text(
                            text = "Access files in mobile?",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color(0xFF0E1C2C),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "To find and library local music tracks stored in your mobile device, please allow access to media files.",
                            color = Color(0xFF787587),
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            NeuButton(
                                onClick = { showPermissionPromptDialog = false },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                cornerRadius = 14.dp,
                                accentColor = accentColor
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Cancel",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = Color(0xFF787587)
                                    )
                                }
                            }

                            NeuButton(
                                onClick = {
                                    val sharedPrefs = context.getSharedPreferences("music_player_prefs", android.content.Context.MODE_PRIVATE)
                                    sharedPrefs.edit().putBoolean("has_prompted_file_access", true).apply()
                                    showPermissionPromptDialog = false
                                    permissionLauncher.launch(permissionToRequest)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                cornerRadius = 14.dp,
                                accentColor = accentColor
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Allow Access",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = accentColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }



        // Beautiful Neumorphic Dialog for listing Albums
        if (showAlbumsDialog) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { showAlbumsDialog = false }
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
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Library Albums",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = Color(0xFF0E1C2C)
                            )
                            IconButton(
                                onClick = { showAlbumsDialog = false }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close dialog",
                                    tint = Color(0xFF787587)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (libraryAlbums.isEmpty()) {
                            Text(
                                text = "No albums found",
                                color = Color(0xFF787587),
                                fontSize = 14.sp,
                                modifier = Modifier
                                    .padding(vertical = 16.dp)
                                    .fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.heightIn(max = 300.dp)
                            ) {
                                items(libraryAlbums) { album ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                if (album.tracks.isNotEmpty()) {
                                                    viewModel.playTrack(album.tracks.first(), album.tracks)
                                                    showAlbumsDialog = false
                                                    onNavigateToNowPlaying()
                                                }
                                            }
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Image(
                                            painter = rememberAsyncImagePainter(album.artUrl),
                                            contentDescription = "Album Art",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = album.title,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = Color(0xFF0E1C2C),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${album.artist} • ${album.trackCount} tracks",
                                                fontSize = 12.sp,
                                                color = Color(0xFF787587),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Play",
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


