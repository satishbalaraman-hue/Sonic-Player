package com.example.viewmodel

import android.app.Application
import android.os.Build
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.player.TactileAudioPlayer
import com.example.ui.screens.ArtworkFetcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MusicViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val repository = MusicRepository(application, database.musicDao())
    val player = TactileAudioPlayer.getInstance(application)

    // State flows from Database
    val allTracks = repository.allTracks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val favoriteTracks = repository.favoriteTracks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val settings = repository.settingsFlow.map { it ?: UserSettings() }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserSettings()
    )

    // Expose active state indicators directly from our AudioEngine
    val currentTrack = player.currentTrack
    val isPlaying = player.isPlaying
    val playbackProgressMs = player.playbackProgressMs
    val trackDurationMs = player.trackDurationMs
    val isShuffleEnabled = player.isShuffleEnabled
    val repeatMode = player.repeatMode

    // Dynamic app background state derived from current album art
    private val _appBackgroundColor = MutableStateFlow<Color>(Color(0xFFF3F5F8))
    val appBackgroundColor: StateFlow<Color> = _appBackgroundColor

    // Selected artist and album navigation state filters
    private val _selectedArtistName = MutableStateFlow<String?>(null)
    val selectedArtistName: StateFlow<String?> = _selectedArtistName

    private val _selectedAlbumTitle = MutableStateFlow<String?>(null)
    val selectedAlbumTitle: StateFlow<String?> = _selectedAlbumTitle

    fun setSelectedArtist(name: String?) {
        _selectedArtistName.value = name
    }

    fun setSelectedAlbum(title: String?) {
        _selectedAlbumTitle.value = title
    }

    // Search query parameters
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _searchCategory = MutableStateFlow<String?>(null) // null, "Artists", "Albums", "Tracks"
    val searchCategory: StateFlow<String?> = _searchCategory

    val searchResults = combine(allTracks, searchQuery, searchCategory) { tracks, query, category ->
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) {
            return@combine emptyList<SearchResultItem>()
        }
        when (category) {
            "Artists" -> {
                val matchingArtists = tracks.groupBy { it.artist }.filter { (artist, _) ->
                    artist.contains(trimmedQuery, ignoreCase = true)
                }
                matchingArtists.map { (artist, artistTracks) ->
                    SearchResultItem.ArtistResult(
                        artist = artist,
                        artUrl = artistTracks.firstOrNull()?.artUrl ?: "",
                        tracks = artistTracks
                    )
                }
            }
            "Albums" -> {
                val matchingAlbums = tracks.groupBy { it.album to it.artist }.filter { (key, _) ->
                    key.first.contains(trimmedQuery, ignoreCase = true)
                }
                matchingAlbums.map { (key, albumTracks) ->
                    SearchResultItem.AlbumResult(
                        album = key.first,
                        artist = key.second,
                        artUrl = albumTracks.firstOrNull()?.artUrl ?: "",
                        tracks = albumTracks
                    )
                }
            }
            "Tracks" -> {
                val matchingTracks = tracks.filter { it.title.contains(trimmedQuery, ignoreCase = true) }
                matchingTracks.map { SearchResultItem.TrackResult(it) }
            }
            else -> { // null (No section selected / default state when typing, but before selecting a specific category)
                val matchingArtists = tracks.groupBy { it.artist }.filter { (artist, _) ->
                    artist.contains(trimmedQuery, ignoreCase = true)
                }.map { (artist, artistTracks) ->
                    SearchResultItem.ArtistResult(
                        artist = artist,
                        artUrl = artistTracks.firstOrNull()?.artUrl ?: "",
                        tracks = artistTracks
                    )
                }

                val matchingAlbums = tracks.groupBy { it.album to it.artist }.filter { (key, _) ->
                    key.first.contains(trimmedQuery, ignoreCase = true)
                }.map { (key, albumTracks) ->
                    SearchResultItem.AlbumResult(
                        album = key.first,
                        artist = key.second,
                        artUrl = albumTracks.firstOrNull()?.artUrl ?: "",
                        tracks = albumTracks
                    )
                }

                val matchingTracks = tracks.filter {
                    it.title.contains(trimmedQuery, ignoreCase = true)
                }.map { SearchResultItem.TrackResult(it) }

                matchingArtists + matchingAlbums + matchingTracks
            }
        }
    }.flowOn(Dispatchers.Default)
    .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    // Library page view state selectors
    val libraryArtists = allTracks.map { tracks ->
        tracks.groupBy { it.artist }.map { entry ->
            ArtistGroup(
                name = entry.key,
                trackCount = entry.value.size,
                tracks = entry.value,
                artUrl = entry.value.firstOrNull()?.artUrl ?: ""
            )
        }.sortedBy { it.name.lowercase() }
    }.flowOn(Dispatchers.Default)
    .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    val libraryAlbums = allTracks.map { tracks ->
        val albums = tracks.filter { track ->
            val albumTitle = track.album.trim()
            albumTitle.isNotEmpty() && 
            !albumTitle.equals("unknown", ignoreCase = true) && 
            !albumTitle.equals("unknown album", ignoreCase = true)
        }.groupBy { track ->
            val albumTitle = track.album.trim()
            val lastSlash = track.path.lastIndexOf('/')
            val folder = if (lastSlash != -1) track.path.substring(0, lastSlash) else ""
            
            val albumArtistCandidate = track.albumArtist?.trim()?.takeIf {
                it.isNotEmpty() && !it.equals("unknown", ignoreCase = true) && !it.equals("unknown artist", ignoreCase = true)
            } ?: track.artist.trim()
            
            val folderKey = folder.ifEmpty { albumArtistCandidate }
            Pair(albumTitle, folderKey)
        }
        albums.map { (key, albumTracks) ->
            val albumTitle = key.first
            val validAlbumArtists = albumTracks.mapNotNull { it.albumArtist?.trim() }
                .filter { it.isNotEmpty() && !it.equals("unknown", ignoreCase = true) && !it.equals("unknown artist", ignoreCase = true) }
            
            val albumArtist = if (validAlbumArtists.isNotEmpty()) {
                validAlbumArtists.groupBy { it }.maxByOrNull { it.value.size }?.key ?: "Unknown Artist"
            } else {
                val artistsInAlbum = albumTracks.map { it.artist }.filter { it.isNotEmpty() }
                if (artistsInAlbum.isNotEmpty()) {
                    artistsInAlbum.groupBy { it }.maxByOrNull { it.value.size }?.key ?: "Unknown Artist"
                } else {
                    "Unknown Artist"
                }
            }
            AlbumGroup(
                title = albumTitle,
                artist = albumArtist,
                trackCount = albumTracks.size,
                tracks = albumTracks,
                artUrl = albumTracks.firstOrNull()?.artUrl ?: ""
            )
        }.sortedBy { it.title.lowercase() }
    }.flowOn(Dispatchers.Default)
    .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    val libraryAlbumArtists = allTracks.map { tracks ->
        val albums = tracks.groupBy { it.album }
        val albumToArtistMap = mutableMapOf<String, String>()
        albums.forEach { (albumTitle, albumTracks) ->
            val validAlbumArtists = albumTracks.mapNotNull { it.albumArtist?.trim() }
                .filter { it.isNotEmpty() && !it.equals("unknown", ignoreCase = true) && !it.equals("unknown artist", ignoreCase = true) }
            
            val albumArtist = if (validAlbumArtists.isNotEmpty()) {
                validAlbumArtists.groupBy { it }.maxByOrNull { it.value.size }?.key ?: "Unknown Artist"
            } else {
                val artistsInAlbum = albumTracks.map { it.artist }.filter { it.isNotEmpty() }
                if (artistsInAlbum.isNotEmpty()) {
                    artistsInAlbum.groupBy { it }.maxByOrNull { it.value.size }?.key ?: "Unknown Artist"
                } else {
                    "Unknown Artist"
                }
            }
            albumToArtistMap[albumTitle] = albumArtist
        }

        val artistTracksMap = mutableMapOf<String, MutableList<MusicTrack>>()
        tracks.forEach { track ->
            val resolvedArtist = albumToArtistMap[track.album] ?: "Unknown Artist"
            if (!artistTracksMap.containsKey(resolvedArtist)) {
                artistTracksMap[resolvedArtist] = mutableListOf()
            }
            artistTracksMap[resolvedArtist]?.add(track)
        }

        artistTracksMap.map { (artistName, artistTracks) ->
            ArtistGroup(
                name = artistName,
                trackCount = artistTracks.size,
                tracks = artistTracks,
                artUrl = artistTracks.firstOrNull()?.artUrl ?: ""
            )
        }.sortedBy { it.name.lowercase() }
    }.flowOn(Dispatchers.Default)
    .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    // Active Highlight dynamic token
    val accentColor = settings.map { 
        val hex = it.accentColorHex
        val colorInt = try {
            if (hex.startsWith("#") && (hex.length == 7 || hex.length == 9)) {
                android.graphics.Color.parseColor(hex)
            } else {
                android.graphics.Color.parseColor("#4D77FF")
            }
        } catch (e: Exception) {
            android.graphics.Color.parseColor("#4D77FF")
        }
        Color(colorInt)
    }.stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = Color(0xFF4D77FF))

    // Recently played tracking
    val recentlyPlayedTracks = repository.recentlyPlayedTracks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val recentlyPlayedArtists = combine(recentlyPlayedTracks, allTracks) { recent, all ->
        recent.distinctBy { it.artist }.take(10).map { track ->
            val artistTracks = all.filter { it.artist == track.artist }
            ArtistGroup(
                name = track.artist,
                trackCount = artistTracks.size,
                tracks = artistTracks,
                artUrl = track.artUrl
            )
        }
    }.flowOn(Dispatchers.Default)
    .stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5000), initialValue = emptyList())

    // Scanning response visual alert
    private val _scanResultCount = MutableSharedFlow<Int>()
    val scanResultCount: SharedFlow<Int> = _scanResultCount

    init {
        viewModelScope.launch {
            try {
                // Guarantee DB is seeded when VM boots
                repository.seedDefaultDataIfNeeded()
                
                // Perform background audit to discover and fix any existing hi-res tracks metadata
                repository.auditAndFixHighResTracks()
                
                // Link player to initial crossfade duration configuration dynamically
                val currentSettings = repository.getSettings()
                player.crossfadeSeconds = currentSettings.crossfadeSeconds
            } catch (e: Exception) {
                Log.e("MusicViewModel", "Error in background repository initialization", e)
            }
        }

        // Dynamically change accent color based on currently playing track artwork
        viewModelScope.launch {
            try {
                player.currentTrack.collect { track ->
                    if (track != null) {
                        extractAndApplyAccentColor(track)
                        updateRecentlyPlayed(track)
                    }
                }
            } catch (e: Exception) {
                Log.e("MusicViewModel", "Error in currentTrack collector", e)
            }
        }
    }

    fun playTrack(track: MusicTrack, sourceQueue: List<MusicTrack>) {
        val index = sourceQueue.indexOfFirst { it.id == track.id }
        player.setQueue(sourceQueue, if (index >= 0) index else 0)
    }

    fun playAllShuffled(tracks: List<MusicTrack>) {
        if (tracks.isEmpty()) return
        player.isShuffleEnabled.value = true
        val randomTrack = tracks.random()
        playTrack(randomTrack, tracks)
    }

    // Sleep Timer logic
    private val _sleepTimerRemainingSeconds = MutableStateFlow<Int?>(null)
    val sleepTimerRemainingSeconds: StateFlow<Int?> = _sleepTimerRemainingSeconds

    private var sleepTimerJob: Job? = null

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _sleepTimerRemainingSeconds.value = null
            return
        }
        _sleepTimerRemainingSeconds.value = minutes * 60
        sleepTimerJob = viewModelScope.launch(Dispatchers.Default) {
            while (true) {
                kotlinx.coroutines.delay(1000)
                val current = _sleepTimerRemainingSeconds.value
                if (current == null || current <= 1) {
                    _sleepTimerRemainingSeconds.value = null
                    launch(Dispatchers.Main) {
                        if (player.isPlaying.value) {
                            player.togglePlayPause()
                        }
                    }
                    break
                } else {
                    _sleepTimerRemainingSeconds.value = current - 1
                }
            }
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        _sleepTimerRemainingSeconds.value = null
    }

    fun togglePlayPause() = player.togglePlayPause()
    fun skipToNext() = player.skipToNext()
    fun skipToPrevious() = player.skipToPrevious()
    fun seekTo(progressMs: Int) = player.seekTo(progressMs)
    fun toggleShuffle() = player.toggleShuffle()
    fun toggleRepeat() = player.toggleRepeat()

    fun toggleFavorite(track: MusicTrack) {
        viewModelScope.launch {
            repository.toggleFavorite(track)
            
            // Sync isFavorite change into currently playing track if relevant
            if (currentTrack.value?.id == track.id) {
                currentTrack.value = track.copy(isFavorite = !track.isFavorite)
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSearchCategory(category: String?) {
        _searchCategory.value = category
    }

    fun updateAccentColor(colorHex: String) {
        viewModelScope.launch {
            val updated = settings.value.copy(accentColorHex = colorHex)
            repository.saveSettings(updated)
        }
    }

    fun updateCrossfade(seconds: Int) {
        viewModelScope.launch {
            player.crossfadeSeconds = seconds
            val updated = settings.value.copy(crossfadeSeconds = seconds)
            repository.saveSettings(updated)
        }
    }

    fun toggleEqualizer() {
        viewModelScope.launch {
            val updated = settings.value.copy(isEqualizerEnabled = !settings.value.isEqualizerEnabled)
            repository.saveSettings(updated)
        }
    }

    fun scanMedia(folderRelativePath: String? = null) {
        viewModelScope.launch {
            val scannedCount = repository.scanLocalStorage(folderRelativePath)
            _scanResultCount.emit(scannedCount)
        }
    }

    private fun extractAndApplyAccentColor(track: MusicTrack) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val artData = ArtworkFetcher.getArtwork(track)
                val loader = coil.ImageLoader(getApplication())
                val request = coil.request.ImageRequest.Builder(getApplication())
                    .data(artData)
                    .allowHardware(false)
                    .build()
                val result = loader.execute(request)
                if (result is coil.request.SuccessResult) {
                    val drawable = result.drawable
                    var bitmap = when (val d = drawable) {
                        is android.graphics.drawable.BitmapDrawable -> d.bitmap
                        else -> {
                            try {
                                val bmp = android.graphics.Bitmap.createBitmap(
                                    d.intrinsicWidth.coerceAtLeast(100),
                                    d.intrinsicHeight.coerceAtLeast(100),
                                    android.graphics.Bitmap.Config.ARGB_8888
                                )
                                val canvas = android.graphics.Canvas(bmp)
                                d.setBounds(0, 0, canvas.width, canvas.height)
                                d.draw(canvas)
                                bmp
                            } catch (e: Exception) {
                                null
                            }
                        }
                    }
                    if (bitmap != null) {
                        // Crucial: Copy hardware-backed bitmaps to ARGB_8888 so we can read pixels securely
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && 
                            bitmap.config == android.graphics.Bitmap.Config.HARDWARE) {
                            bitmap = try {
                                bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                            } catch (e: Exception) {
                                bitmap
                            }
                        }
                        
                        // Extract raw prominent color from album art
                        val prominentColorInt = getRawDominantColor(bitmap)
                        
                        // Apply dark variant for active highlight accent tint
                        val dominantHex = makeColorDarker(prominentColorInt)
                        updateAccentColor(dominantHex)
                        
                        // Convert the extracted prominent color into a very mild background version
                        val mildBg = convertToMildBackground(prominentColorInt)
                        _appBackgroundColor.value = mildBg
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("MusicViewModel", "Failed to extract and apply accent color for ${track.title}", e)
            }
        }
    }

    /**
     * Extracts the most prominent (raw dominant) color from an album art bitmap
     */
    fun getRawDominantColor(bitmap: android.graphics.Bitmap): Int {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return android.graphics.Color.parseColor("#4D77FF")
        }

        val safeBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && 
            bitmap.config == android.graphics.Bitmap.Config.HARDWARE) {
            try {
                bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
            } catch (e: Exception) {
                bitmap
            }
        } else {
            bitmap
        }

        if (safeBitmap.isRecycled || safeBitmap.width <= 0 || safeBitmap.height <= 0) {
            return android.graphics.Color.parseColor("#4D77FF")
        }

        val smallBitmap = try {
            android.graphics.Bitmap.createScaledBitmap(safeBitmap, 16, 16, false)
        } catch (e: Exception) {
            null
        } ?: return android.graphics.Color.parseColor("#4D77FF")

        val width = smallBitmap.width
        val height = smallBitmap.height
        
        val colorCounts = mutableMapOf<Int, Int>()
        var maxCount = 0
        var dominantColor = android.graphics.Color.BLUE
        
        try {
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val pixel = smallBitmap.getPixel(x, y)
                    val alpha = android.graphics.Color.alpha(pixel)
                    if (alpha < 128) continue
                    
                    val r = android.graphics.Color.red(pixel)
                    val g = android.graphics.Color.green(pixel)
                    val b = android.graphics.Color.blue(pixel)
                    
                    val hsv = FloatArray(3)
                    android.graphics.Color.RGBToHSV(r, g, b, hsv)
                    val saturation = hsv[1]
                    val value = hsv[2]
                    
                    if (value < 0.2f || value > 0.95f && saturation < 0.1f || saturation < 0.15f) {
                        continue
                    }
                    
                    val roundedR = (r shr 4) shl 4
                    val roundedG = (g shr 4) shl 4
                    val roundedB = (b shr 4) shl 4
                    val roundedColor = android.graphics.Color.rgb(roundedR, roundedG, roundedB)
                    
                    val count = (colorCounts[roundedColor] ?: 0) + 1
                    colorCounts[roundedColor] = count
                    if (count > maxCount) {
                        maxCount = count
                        dominantColor = pixel
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("MusicViewModel", "Error scanning pixels", e)
        }
        
        if (maxCount == 0) {
            return try {
                if (!safeBitmap.isRecycled && safeBitmap.width > 0 && safeBitmap.height > 0) {
                    safeBitmap.getPixel(safeBitmap.width / 2, safeBitmap.height / 2)
                } else {
                    android.graphics.Color.parseColor("#4D77FF")
                }
            } catch (e: Exception) {
                android.graphics.Color.parseColor("#4D77FF")
            }
        }
        
        return dominantColor
    }

    /**
     * Converts a raw prominent color into a very mild background version.
     * Lightness is adjusted to a slightly darker, more elegant range (92% - 94% instead of 96%+),
     * saturation is capped to a beautiful soft tone, and an 88% white overlay (instead of 95%) is applied.
     * This brings out a richer dynamic tint while strictly ensuring perfect dark text readability
     * and high-contrast neumorphic shadow rendering.
     */
    fun convertToMildBackground(colorInt: Int): Color {
        val r = android.graphics.Color.red(colorInt)
        val g = android.graphics.Color.green(colorInt)
        val b = android.graphics.Color.blue(colorInt)
        
        // 1. Apply a 88% white opacity overlay (blending 12% color with 88% pure white)
        val overlayR = (r * 0.12f + 255 * 0.88f).toInt().coerceIn(0, 255)
        val overlayG = (g * 0.12f + 255 * 0.88f).toInt().coerceIn(0, 255)
        val overlayB = (b * 0.12f + 255 * 0.88f).toInt().coerceIn(0, 255)
        val overlayColorInt = android.graphics.Color.rgb(overlayR, overlayG, overlayB)
        
        // 2. Adjust and guarantee bounds inside the HSV color space
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(overlayColorInt, hsv)
        
        // Saturation strictly in a mild premium range (e.g. 8-15%)
        hsv[1] = hsv[1].coerceIn(0.08f, 0.15f)
        // Lightness strictly targeted to 92-94% for a slightly darker/richer background tone
        hsv[2] = hsv[2].coerceIn(0.92f, 0.94f)
        
        val finalColorInt = android.graphics.Color.HSVToColor(hsv)
        return Color(finalColorInt)
    }

    private fun getDominantColorHex(bitmap: android.graphics.Bitmap): String {
        return makeColorDarker(getRawDominantColor(bitmap))
    }

    private fun makeColorDarker(colorInt: Int): String {
        val r = android.graphics.Color.red(colorInt)
        val g = android.graphics.Color.green(colorInt)
        val b = android.graphics.Color.blue(colorInt)
        
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV(r, g, b, hsv)
        // Make it dynamic accent color a bit darker
        hsv[2] = (hsv[2] * 0.72f).coerceIn(0f, 1f)
        
        val darkerColorInt = android.graphics.Color.HSVToColor(hsv)
        return String.format("#%06X", 0xFFFFFF and darkerColorInt)
    }

    private fun updateRecentlyPlayed(track: MusicTrack) {
        viewModelScope.launch {
            repository.updateLastPlayed(track.id)
        }
    }

    override fun onCleared() {
        super.onCleared()
    }
}

// Support definitions for tab structures
data class ArtistGroup(
    val name: String,
    val trackCount: Int,
    val tracks: List<MusicTrack>,
    val artUrl: String
)

data class AlbumGroup(
    val title: String,
    val artist: String,
    val trackCount: Int,
    val tracks: List<MusicTrack>,
    val artUrl: String
)

sealed class SearchResultItem {
    data class ArtistResult(val artist: String, val artUrl: String, val tracks: List<MusicTrack>) : SearchResultItem()
    data class AlbumResult(val album: String, val artist: String, val artUrl: String, val tracks: List<MusicTrack>) : SearchResultItem()
    data class TrackResult(val track: MusicTrack) : SearchResultItem()
}
