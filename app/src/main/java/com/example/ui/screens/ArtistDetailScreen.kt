package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.ui.neumorphic.*
import com.example.viewmodel.MusicViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistDetailScreen(
    viewModel: MusicViewModel,
    onBack: () -> Unit,
    onNavigateToAlbums: () -> Unit
) {
    val context = LocalContext.current
    val libraryArtists by viewModel.libraryArtists.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "Artists",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = Color(0xFF0E1C2C)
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
                                contentDescription = "Back back details navigation",
                                tint = accentColor,
                                modifier = Modifier.size(20.dp).align(Alignment.Center)
                            )
                        }
                    }
                },
                actions = {
                    Box(modifier = Modifier.padding(end = 16.dp)) {
                        NeuButton(
                            onClick = {
                                Toast.makeText(context, "More artist properties", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreHoriz,
                                contentDescription = "More details list options",
                                tint = Color(0xFF787587),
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
                if (libraryArtists.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Empty library artists list. Add/Scan music files.",
                                color = Color(0xFF787587),
                                fontSize = 14.sp
                            )
                        }
                    }
                } else {
                    items(libraryArtists) { artistGroup ->
                        NeuCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(88.dp)
                                .clickable {
                                    viewModel.setSelectedArtist(artistGroup.name)
                                    onNavigateToAlbums()
                                },
                            cornerRadius = 20.dp,
                            offset = 4.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val artistArtwork = rememberArtwork(artistGroup.tracks.firstOrNull(), artistGroup.artUrl)
                                Image(
                                    painter = rememberAsyncImagePainter(artistArtwork),
                                    contentDescription = artistGroup.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE5EEFF))
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = artistGroup.name,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = Color(0xFF0E1C2C)
                                    )
                                    Text(
                                        text = "${artistGroup.trackCount} Tracks",
                                        fontSize = 13.sp,
                                        color = Color(0xFF787587),
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                                Box(modifier = Modifier.padding(end = 12.dp)) {
                                    Icon(
                                        imageVector = Icons.Default.MoreHoriz,
                                        contentDescription = "Dots indicator row options",
                                        tint = Color(0xFFC8C4D8),
                                        modifier = Modifier.size(24.dp)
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
