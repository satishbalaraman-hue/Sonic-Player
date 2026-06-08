package com.example.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import android.media.MediaPlayer
import android.media.MediaExtractor
import android.media.MediaFormat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.MusicTrack
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow

class TactileAudioPlayer private constructor(private val context: Context) {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private fun createPlayer(context: Context): ExoPlayer? {
        return try {
            ExoPlayer.Builder(context).build()
        } catch (e: Throwable) {
            Log.e("TactileAudioPlayer", "ExoPlayer creation failed, will fall back", e)
            null
        }
    }

    private var playerA: ExoPlayer? = createPlayer(context)
    private var playerB: ExoPlayer? = createPlayer(context)
    private var activePlayer: ExoPlayer? = playerA

    private var isUsingMediaPlayer = false
    private var nativeMediaPlayer: android.media.MediaPlayer? = null

    private fun isAlacTrack(path: String): Boolean {
        if (!path.endsWith(".m4a", ignoreCase = true)) return false
        if (path.startsWith("http://", ignoreCase = true) || path.startsWith("https://", ignoreCase = true)) {
            return false
        }
        val file = java.io.File(path)
        if (!file.exists()) return false
        try {
            java.io.FileInputStream(file).use { fis ->
                val buffer = ByteArray(minOf(file.length().toInt(), 256 * 1024))
                var bytesRead = 0
                while (bytesRead < buffer.size) {
                    val read = fis.read(buffer, bytesRead, buffer.size - bytesRead)
                    if (read == -1) break
                    bytesRead += read
                }
                for (i in 0 until bytesRead - 4) {
                    if (buffer[i] == 0x61.toByte() && 
                        buffer[i + 1] == 0x6C.toByte() && 
                        buffer[i + 2] == 0x61.toByte() && 
                        buffer[i + 3] == 0x63.toByte()) {
                        return true
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("TactileAudioPlayer", "Error checking if ALAC for $path", e)
        }
        return false
    }

    @Volatile
    var isServiceRunning = false

    val currentTrack = MutableStateFlow<MusicTrack?>(null)
    val isPlaying = MutableStateFlow(false)
    val playbackProgressMs = MutableStateFlow(0)
    val trackDurationMs = MutableStateFlow(0)

    val isShuffleEnabled = MutableStateFlow(false)
    val repeatMode = MutableStateFlow(0) // 0: None, 1: Repeat List, 2: Repeat One

    // crossfade settings
    var crossfadeSeconds = 5

    // Queue parameters
    var originalQueue = listOf<MusicTrack>()
    var playlistQueue = listOf<MusicTrack>()
    var currentQueueIndex = -1

    private var progressJob: Job? = null
    private var crossfadeJob: Job? = null

    init {
        playerA?.let { setupPlayer(it, "PlayerA") }
        playerB?.let { setupPlayer(it, "PlayerB") }
        val isUnderTest = try {
            Class.forName("org.robolectric.Robolectric") != null
        } catch (e: Exception) {
            false
        }
        if (!isUnderTest) {
            startProgressTracker()
        }
    }

    private fun setupPlayer(player: ExoPlayer, name: String) {
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    Log.d("TactileAudioPlayer", "$name prepared successfully")
                    if (player == activePlayer) {
                        player.play()
                        isPlaying.value = true
                        trackDurationMs.value = maxOf(1, player.duration.toInt())
                    }
                } else if (playbackState == Player.STATE_ENDED) {
                    Log.d("TactileAudioPlayer", "$name track completed")
                    if (player == activePlayer) {
                        when (repeatMode.value) {
                            2 -> { // Repeat current track
                                playTrack(currentTrack.value ?: return)
                            }
                            1 -> { // Repeat the track list
                                skipToNext()
                            }
                            else -> { // No repeat
                                if (currentQueueIndex >= 0 && currentQueueIndex < playlistQueue.size - 1) {
                                    skipToNext()
                                } else {
                                    isPlaying.value = false
                                }
                            }
                        }
                    }
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                Log.e("TactileAudioPlayer", "Error on $name: ${error.message}", error)
                val current = currentTrack.value
                if (current != null && player == activePlayer) {
                    Log.w("TactileAudioPlayer", "Triggering MediaPlayer fallback on PlayerError")
                    playWithMediaPlayer(current)
                }
            }
        })
    }

    private fun playWithMediaPlayer(track: MusicTrack) {
        try {
            isUsingMediaPlayer = true
            
            try {
                activePlayer?.stop()
                activePlayer?.clearMediaItems()
            } catch (e: Exception) {}

            nativeMediaPlayer?.let {
                try {
                    it.stop()
                    it.release()
                } catch (e: Exception) {}
                nativeMediaPlayer = null
            }

            val mp = android.media.MediaPlayer().apply {
                setDataSource(context, Uri.parse(track.path))
                setOnPreparedListener {
                    start()
                    this@TactileAudioPlayer.isPlaying.value = true
                    this@TactileAudioPlayer.trackDurationMs.value = maxOf(1, duration)
                }
                setOnCompletionListener {
                    Log.d("TactileAudioPlayer", "MediaPlayer completed playback")
                    when (this@TactileAudioPlayer.repeatMode.value) {
                        2 -> {
                            playWithMediaPlayer(track)
                        }
                        1 -> {
                            skipToNext()
                        }
                        else -> {
                            if (currentQueueIndex >= 0 && currentQueueIndex < playlistQueue.size - 1) {
                                skipToNext()
                            } else {
                                this@TactileAudioPlayer.isPlaying.value = false
                            }
                        }
                    }
                }
                setOnErrorListener { _, what, extra ->
                    Log.e("TactileAudioPlayer", "MediaPlayer error: $what, $extra")
                    this@TactileAudioPlayer.isPlaying.value = false
                    true
                }
                prepareAsync()
            }
            nativeMediaPlayer = mp
        } catch (e: Exception) {
            Log.e("TactileAudioPlayer", "Double-fallback MediaPlayer also failed for ${track.title}", e)
            this@TactileAudioPlayer.isPlaying.value = false
        }
    }

    fun setQueue(tracks: List<MusicTrack>, startIndex: Int) {
        originalQueue = tracks
        if (isShuffleEnabled.value) {
            val currentTrackToPlay = if (startIndex in tracks.indices) tracks[startIndex] else null
            val rest = tracks.filter { it != currentTrackToPlay }.shuffled()
            playlistQueue = if (currentTrackToPlay != null) listOf(currentTrackToPlay) + rest else rest
            currentQueueIndex = 0
        } else {
            playlistQueue = tracks
            currentQueueIndex = startIndex
        }
        if (currentQueueIndex in playlistQueue.indices) {
            playTrack(playlistQueue[currentQueueIndex])
        }
    }

    fun playTrack(track: MusicTrack) {
        currentTrack.value = track
        playbackProgressMs.value = 0
        trackDurationMs.value = maxOf(1, track.durationMs.toInt())

        if (!isServiceRunning) {
            try {
                val intent = Intent(context, MusicPlaybackService::class.java).apply {
                    action = MusicPlaybackService.ACTION_START
                }
                try {
                    context.startService(intent)
                } catch (e: Exception) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(intent)
                    } else {
                        context.startService(intent)
                    }
                }
                isServiceRunning = true
            } catch (e: Exception) {
                Log.e("TactileAudioPlayer", "Failed to start MusicPlaybackService in playTrack", e)
            }
        }

        scope.launch {
            try {
                // Determine next queue index for safe keeping
                currentQueueIndex = playlistQueue.indexOfFirst { it.id == track.id }
                
                // Stop any previous fade job
                crossfadeJob?.cancel()
                crossfadeJob = null

                // Release previous MediaPlayer if any
                nativeMediaPlayer?.let {
                    try {
                        it.stop()
                        it.release()
                    } catch (e: Exception) {}
                    nativeMediaPlayer = null
                }

                val checkIsAlac = isAlacTrack(track.path)
                if (checkIsAlac) {
                    Log.d("TactileAudioPlayer", "ALAC track detected: ${track.title}. Utilizing ExoPlayer FFmpeg extension decoder.")
                }

                val currentActivePlayer = activePlayer
                if (currentActivePlayer == null) {
                    Log.w("TactileAudioPlayer", "No activePlayer available. Loading track using native MediaPlayer fallback.")
                    playWithMediaPlayer(track)
                } else {
                    isUsingMediaPlayer = false
                    // Set the current track to start playing on the active player
                    currentActivePlayer.stop()
                    currentActivePlayer.clearMediaItems()
                    currentActivePlayer.volume = 1.0f
                    
                    val mediaItem = MediaItem.fromUri(Uri.parse(track.path))
                    currentActivePlayer.setMediaItem(mediaItem)
                    currentActivePlayer.prepare()
                    currentActivePlayer.play()
                    isPlaying.value = true
                }
            } catch (e: Exception) {
                Log.e("TactileAudioPlayer", "Error starting track ${track.title}. Falling back to standard MediaPlayer.", e)
                playWithMediaPlayer(track)
            }
        }
    }

    fun seekTo(progressMs: Int) {
        try {
            if (currentTrack.value != null) {
                if (isUsingMediaPlayer) {
                    nativeMediaPlayer?.seekTo(progressMs)
                } else {
                    activePlayer?.seekTo(progressMs.toLong())
                }
                playbackProgressMs.value = progressMs
            }
        } catch (e: Exception) {
            Log.e("TactileAudioPlayer", "Error during seekTo()", e)
        }
    }

    fun togglePlayPause() {
        if (currentTrack.value == null) return
        try {
            if (isUsingMediaPlayer) {
                nativeMediaPlayer?.let { mp ->
                    if (mp.isPlaying) {
                        mp.pause()
                        isPlaying.value = false
                    } else {
                        mp.start()
                        isPlaying.value = true
                    }
                }
            } else {
                activePlayer?.let { player ->
                    if (player.isPlaying) {
                        player.pause()
                        isPlaying.value = false
                    } else {
                        player.play()
                        isPlaying.value = true
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("TactileAudioPlayer", "Error during togglePlayPause()", e)
        }
    }

    fun skipToNext() {
        if (playlistQueue.isEmpty()) return
        currentQueueIndex = (currentQueueIndex + 1) % playlistQueue.size
        if (currentQueueIndex in playlistQueue.indices) {
            playTrack(playlistQueue[currentQueueIndex])
        }
    }

    fun skipToPrevious() {
        if (playlistQueue.isEmpty()) return
        currentQueueIndex = if (currentQueueIndex - 1 < 0) playlistQueue.size - 1 else currentQueueIndex - 1
        if (currentQueueIndex in playlistQueue.indices) {
            playTrack(playlistQueue[currentQueueIndex])
        }
    }

    fun toggleShuffle() {
        val nextShuffleState = !isShuffleEnabled.value
        isShuffleEnabled.value = nextShuffleState
        val current = currentTrack.value
        if (nextShuffleState) {
            if (playlistQueue.isNotEmpty()) {
                val rest = playlistQueue.filter { it.id != current?.id }.shuffled()
                playlistQueue = if (current != null) listOf(current) + rest else rest
                currentQueueIndex = if (current != null) 0 else 0
            }
        } else {
            playlistQueue = originalQueue
            if (current != null) {
                val idx = playlistQueue.indexOfFirst { it.id == current.id }
                if (idx != -1) {
                    currentQueueIndex = idx
                }
            }
        }
    }

    fun toggleRepeat() {
        repeatMode.value = (repeatMode.value + 1) % 3
    }

    private fun startProgressTracker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                delay(500)
                if (isPlaying.value) {
                    try {
                        if (isUsingMediaPlayer) {
                            nativeMediaPlayer?.let { mp ->
                                if (mp.isPlaying) {
                                    val currentPos = mp.currentPosition
                                    playbackProgressMs.value = currentPos
                                    val duration = mp.duration
                                    if (duration > 0) {
                                        trackDurationMs.value = duration
                                    }
                                }
                            }
                        } else {
                            activePlayer?.let { player ->
                                val currentPos = player.currentPosition.toInt()
                                playbackProgressMs.value = currentPos

                                val duration = player.duration.toInt()
                                if (duration > 0) {
                                    trackDurationMs.value = duration
                                    
                                    // Check for Crossfade trigger condition
                                    val timeRemainingMs = duration - currentPos
                                    val crossfadeTriggerBoundMs = crossfadeSeconds * 1000
                                    
                                    val hasNextTrack = when (repeatMode.value) {
                                        2 -> false // Repeat current track, no crossfade to next track
                                        1 -> true  // Repeat list always loops
                                        else -> currentQueueIndex < playlistQueue.size - 1 // Off, only crossfade if not last track
                                    }
                                    
                                    if (timeRemainingMs in 1..crossfadeTriggerBoundMs && crossfadeJob == null && playlistQueue.isNotEmpty() && hasNextTrack) {
                                        val nextIndex = (currentQueueIndex + 1) % playlistQueue.size
                                        val isNextAlac = if (nextIndex in playlistQueue.indices) {
                                            isAlacTrack(playlistQueue[nextIndex].path)
                                        } else false

                                        if (!isNextAlac) {
                                            triggerCrossfadeTransition()
                                        }
                                    }
                                }
                            }
                        }
                    } catch (e: Exception) {
                        // Player state may be transient
                    }
                }
            }
        }
    }

    private fun triggerCrossfadeTransition() {
        if (playlistQueue.isEmpty()) return

        val nextIndex = (currentQueueIndex + 1) % playlistQueue.size

        if (nextIndex == currentQueueIndex) return

        val nextTrackItem = playlistQueue[nextIndex]
        currentQueueIndex = nextIndex

        crossfadeJob = scope.launch {
            try {
                Log.d("TactileAudioPlayer", "Triggering crossfade from ${currentTrack.value?.title} to ${nextTrackItem.title}")
                
                // The inactive player will now prepare and start
                val fadingOutPlayer = activePlayer ?: return@launch
                val fadingInPlayer = (if (activePlayer == playerA) playerB else playerA) ?: return@launch
                
                // Prepare fading in player
                fadingInPlayer.stop()
                fadingInPlayer.clearMediaItems()
                fadingInPlayer.volume = 0.0f
                
                val mediaItem = MediaItem.fromUri(Uri.parse(nextTrackItem.path))
                fadingInPlayer.setMediaItem(mediaItem)
                
                // Prepare asynchronously, let's wait until prepared
                val isPrepared = CompletableDeferred<Boolean>()
                val listener = object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            isPrepared.complete(true)
                        }
                    }
                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        isPrepared.complete(false)
                    }
                }
                fadingInPlayer.addListener(listener)
                fadingInPlayer.prepare()
                
                // Wait for prepare
                val success = isPrepared.await()
                fadingInPlayer.removeListener(listener)
                
                if (!success) {
                    Log.e("TactileAudioPlayer", "Failed to prepare crossfade track")
                    return@launch
                }
                
                // Start secondary playback on fading-in line
                fadingInPlayer.play()
                
                // Expose next metadata immediately
                currentTrack.value = nextTrackItem
                playbackProgressMs.value = 0
                trackDurationMs.value = maxOf(1, fadingInPlayer.duration.toInt())
                
                // Switch reference to new active player early so controls hit the new target
                activePlayer = fadingInPlayer
                
                // Crossfade volumes over crossfadeSeconds
                val steps = crossfadeSeconds * 10
                val fadeIntervalMs = 100L
                
                for (step in 1..steps) {
                    val fadeRatio = step.toFloat() / steps.toFloat()
                    
                    try {
                        fadingOutPlayer.volume = 1.0f - fadeRatio
                        fadingInPlayer.volume = fadeRatio
                    } catch (e: Exception) {
                        // Protect against native release interrupts
                    }
                    
                    delay(fadeIntervalMs)
                }
                
                // Complete crossfade
                fadingOutPlayer.stop()
                fadingInPlayer.volume = 1.0f
                
                Log.d("TactileAudioPlayer", "Crossfade finished. Active track is now: ${nextTrackItem.title}")
            } catch (e: Exception) {
                Log.e("TactileAudioPlayer", "Crossfade failed midway", e)
            } finally {
                crossfadeJob = null
            }
        }
    }

    fun release() {
        scope.cancel()
        playerA?.release()
        playerB?.release()
        nativeMediaPlayer?.release()
    }

    companion object {
        @Volatile
        private var INSTANCE: TactileAudioPlayer? = null

        fun getInstance(context: Context): TactileAudioPlayer {
            return INSTANCE ?: synchronized(this) {
                val appContext = context.applicationContext
                INSTANCE ?: TactileAudioPlayer(appContext).also { INSTANCE = it }
            }
        }
    }
}
