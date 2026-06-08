package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.rememberAsyncImagePainter
import com.example.ui.neumorphic.*
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.MusicViewModel

import android.util.Log
import androidx.lifecycle.ViewModelProvider
import com.example.ui.screens.CrashReportScreen

class MainActivity : ComponentActivity() {
    private var errorText by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Capture uncaught exceptions from background threads
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val stackTrace = Log.getStackTraceString(throwable)
            Log.e("CRASH_HANDLER", "Uncaught Exception caught", throwable)
            try {
                val file = java.io.File(cacheDir, "crash_log.txt")
                file.writeText(stackTrace)
            } catch (e: Exception) {}
            
            runOnUiThread {
                errorText = "Uncaught Exception on key thread [${thread.name}]:\n\n$stackTrace"
            }
            
            if (defaultHandler != null) {
                // Let the process stop properly so we don't end in deadlocks
                defaultHandler.uncaughtException(thread, throwable)
            }
        }

        // Retrieve previous crash logs on startup to aid in diagnostics (do not block raw launch)
        try {
            val file = java.io.File(cacheDir, "crash_log.txt")
            if (file.exists()) {
                val lastCrash = file.readText()
                Log.e("MainActivity", "Last captured crash log (did not block startup):\n$lastCrash")
                file.delete()
            }
        } catch (e: Exception) {}

        // Safe ViewModel and Database Initialization outside Compose
        var viewModel: MusicViewModel? = null
        if (errorText == null) {
            try {
                viewModel = ViewModelProvider(this)[MusicViewModel::class.java]
            } catch (t: Throwable) {
                val stackTrace = Log.getStackTraceString(t)
                errorText = "ViewModel/Database Initialization Exception:\n\n$stackTrace"
                try {
                    val file = java.io.File(cacheDir, "crash_log.txt")
                    file.writeText(stackTrace)
                } catch (e: Exception) {}
            }
        }

        // Request POST_NOTIFICATIONS runtime permission on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }

        setContent {
            val currentError = errorText
            if (currentError != null) {
                CrashReportScreen(
                    errorText = currentError,
                    onClear = {
                        try {
                            java.io.File(cacheDir, "crash_log.txt").delete()
                        } catch (e: Exception) {}
                        errorText = null
                        // Safely re-create and restart MainActivity
                        recreate()
                    },
                    onResetDatabase = {
                        try {
                            deleteDatabase("sonic_player_database")
                            java.io.File(cacheDir, "crash_log.txt").delete()
                        } catch (e: Exception) {}
                        errorText = null
                        recreate()
                    }
                )
            } else if (viewModel != null) {
                val accentColor by viewModel!!.accentColor.collectAsState()
                val appBgColor by viewModel!!.appBackgroundColor.collectAsState()

                // Update the top-level mutable NeuBackground state dynamically!
                LaunchedEffect(appBgColor) {
                    com.example.ui.neumorphic.NeuBackground = appBgColor
                }

                MyApplicationTheme(accentColor = accentColor) {
                    MainAppContent(viewModel = viewModel!!)
                }
            } else {
                CrashReportScreen(
                    errorText = "An unknown issue prevented Sonic Player from launching.",
                    onClear = { recreate() },
                    onResetDatabase = {
                        try {
                            deleteDatabase("sonic_player_database")
                            java.io.File(cacheDir, "crash_log.txt").delete()
                        } catch (e: Exception) {}
                        errorText = null
                        recreate()
                    }
                )
            }
        }
    }
}

@Composable
fun MainAppContent(viewModel: MusicViewModel) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: "library"

    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()

    // Determine if we should show standard persistent navigation components on this route
    val showScaffoldBars = currentRoute in listOf("library", "search", "settings", "artist_detail", "album_artists", "tracks_list", "albums", "favorites")

    Scaffold(
        bottomBar = {
            if (showScaffoldBars) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(NeuBackground)
                ) {
                    // Reactive Floating Mini Player
                    currentTrack?.let { track ->
                        val miniPlayerArtwork = rememberArtwork(track)
                        Box(modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)) {
                            NeuCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .clickable { navController.navigate("now_playing") },
                                cornerRadius = 16.dp,
                                offset = 4.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Image(
                                            painter = rememberAsyncImagePainter(miniPlayerArtwork),
                                            contentDescription = "Mini player art",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = track.title,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = Color(0xFF0E1C2C),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = track.artist,
                                                color = Color(0xFF787587),
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    // Small play pause toggle button
                                    NeuButton(
                                        onClick = { viewModel.togglePlayPause() },
                                        modifier = Modifier.size(40.dp),
                                        cornerRadius = 20.dp,
                                        accentColor = accentColor
                                    ) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = "Mini play pause",
                                            tint = accentColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Neumorphic persistent Bottom Nav Bar with three separate buttons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(start = 24.dp, end = 24.dp, bottom = 12.dp, top = 6.dp)
                            .height(68.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BottomNavItem(
                            route = "library",
                            title = "Library",
                            icon = Icons.Default.LibraryMusic,
                            currentRoute = currentRoute,
                            accentColor = accentColor,
                            navController = navController,
                            testTag = "nav_library"
                        )
                        BottomNavItem(
                            route = "search",
                            title = "Search",
                            icon = Icons.Default.Search,
                            currentRoute = currentRoute,
                            accentColor = accentColor,
                            navController = navController,
                            testTag = "nav_search"
                        )
                        BottomNavItem(
                            route = "settings",
                            title = "Settings",
                            icon = Icons.Default.Settings,
                            currentRoute = currentRoute,
                            accentColor = accentColor,
                            navController = navController,
                            testTag = "nav_settings"
                        )
                    }
                }
            }
        },
        containerColor = NeuBackground
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "library",
            modifier = Modifier.padding(
                bottom = if (showScaffoldBars) innerPadding.calculateBottomPadding() else 0.dp
            )
        ) {
            composable("library") {
                LibraryScreen(
                    viewModel = viewModel,
                    onNavigateToNowPlaying = { navController.navigate("now_playing") },
                    onNavigateToTracksList = { navController.navigate("tracks_list") },
                    onNavigateToArtistDetail = { navController.navigate("artist_detail") },
                    onNavigateToAlbumArtists = { navController.navigate("album_artists") },
                    onNavigateToAlbums = { navController.navigate("albums") },
                    onNavigateToFavorites = { navController.navigate("favorites") }
                )
            }
            composable("now_playing") {
                NowPlayingScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("search") {
                SearchScreen(
                    viewModel = viewModel,
                    onNavigateToNowPlaying = { navController.navigate("now_playing") },
                    onNavigateToAlbums = { navController.navigate("albums") },
                    onNavigateToTracksList = { navController.navigate("tracks_list") }
                )
            }
            composable("settings") {
                SettingsScreen(viewModel = viewModel)
            }
            composable("artist_detail") {
                ArtistDetailScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onNavigateToAlbums = { navController.navigate("albums") }
                )
            }
            composable("album_artists") {
                AlbumArtistsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onNavigateToAlbums = { navController.navigate("albums") }
                )
            }
            composable("favorites") {
                FavoritesScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onNavigateToNowPlaying = { navController.navigate("now_playing") }
                )
            }
            composable("tracks_list") {
                TracksListScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onNavigateToNowPlaying = { navController.navigate("now_playing") }
                )
            }
            composable("albums") {
                AlbumsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onNavigateToNowPlaying = { navController.navigate("now_playing") },
                    onNavigateToTracksList = { navController.navigate("tracks_list") }
                )
            }
        }
    }
}

@Composable
fun RowScope.BottomNavItem(
    route: String,
    title: String,
    icon: ImageVector,
    currentRoute: String,
    accentColor: Color,
    navController: NavController,
    testTag: String
) {
    val isActive = currentRoute == route
    NeuButton(
        onClick = {
            if (currentRoute != route) {
                navController.navigate(route) {
                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        },
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .testTag(testTag),
        cornerRadius = 18.dp,
        isActive = isActive,
        accentColor = accentColor
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (isActive) accentColor else Color(0xFF787587),
                modifier = Modifier.size(30.dp)
            )
        }
    }
}
