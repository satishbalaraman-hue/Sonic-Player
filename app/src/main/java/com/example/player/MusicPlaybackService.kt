package com.example.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.util.Log
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.MainActivity
import com.example.data.MusicTrack
import com.example.ui.screens.ArtworkFetcher
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.combine

class MusicPlaybackService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var mediaSession: MediaSession? = null
    private var job: Job? = null

    companion object {
        const val CHANNEL_ID = "music_playback_channel_id"
        const val NOTIFICATION_ID = 101

        const val ACTION_START = "com.example.ACTION_START"
        const val ACTION_PLAY_PAUSE = "com.example.ACTION_PLAY_PAUSE"
        const val ACTION_PREVIOUS = "com.example.ACTION_PREVIOUS"
        const val ACTION_NEXT = "com.example.ACTION_NEXT"
        const val ACTION_STOP = "com.example.ACTION_STOP"
    }

    override fun onCreate() {
        super.onCreate()
        Log.d("MusicPlaybackService", "Service created")
        try {
            TactileAudioPlayer.getInstance(this).isServiceRunning = true
        } catch (e: Exception) {}
        createNotificationChannel()

        mediaSession = MediaSession(this, "SonicPlayerSession").apply {
            isActive = true
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    TactileAudioPlayer.getInstance(this@MusicPlaybackService).togglePlayPause()
                }
                override fun onPause() {
                    TactileAudioPlayer.getInstance(this@MusicPlaybackService).togglePlayPause()
                }
                override fun onSkipToNext() {
                    TactileAudioPlayer.getInstance(this@MusicPlaybackService).skipToNext()
                }
                override fun onSkipToPrevious() {
                    TactileAudioPlayer.getInstance(this@MusicPlaybackService).skipToPrevious()
                }
                override fun onSeekTo(pos: Long) {
                    TactileAudioPlayer.getInstance(this@MusicPlaybackService).seekTo(pos.toInt())
                }
            })
        }

        // Call startForeground immediately to prevent Context.startForegroundService() crashes
        val initialNotification = createInitialNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, initialNotification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIFICATION_ID, initialNotification)
            }
        } catch (e: Exception) {
            Log.e("MusicPlaybackService", "Failed to start foreground on create", e)
            try {
                stopSelf()
            } catch (ex: Exception) {}
            return
        }

        var hasStarted = false
        var lastTrackId: String? = null
        var lastPlayingState: Boolean? = null

        // Observe player changes reactively
        job = serviceScope.launch {
            val player = TactileAudioPlayer.getInstance(this@MusicPlaybackService)
            combine(player.currentTrack, player.isPlaying, player.playbackProgressMs) { track, playing, progress ->
                Triple(track, playing, progress)
            }.collect { (track, playing, progress) ->
                if (track != null) {
                    hasStarted = true
                    updatePlaybackState(playing, progress.toLong())
                    if (track.id != lastTrackId || playing != lastPlayingState) {
                        lastTrackId = track.id
                        lastPlayingState = playing
                        updateMetadataAndNotification(track, playing)
                    }
                } else if (hasStarted) {
                    lastTrackId = null
                    lastPlayingState = null
                    try {
                        stopForeground(true)
                    } catch (e: Exception) {
                        Log.e("MusicPlaybackService", "Error calling stopForeground in collector", e)
                    }
                    stopSelf()
                }
            }
        }
    }

    private fun createInitialNotification(): Notification {
        val clickIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pClick = PendingIntent.getActivity(this, 0, clickIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            Notification.Builder(this)
        }

        val style = Notification.MediaStyle()
        mediaSession?.let {
            style.setMediaSession(it.sessionToken)
        }

        return builder.setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Sonic Player")
            .setContentText("Initializing...")
            .setContentIntent(pClick)
            .setOngoing(true)
            .setStyle(style)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        Log.d("MusicPlaybackService", "onStartCommand action: $action")
        val player = TactileAudioPlayer.getInstance(this)

        when (action) {
            ACTION_START -> {
                val initialTrack = player.currentTrack.value
                val isPlayingTrack = player.isPlaying.value
                if (initialTrack != null) {
                    showForegroundNotification(initialTrack, isPlayingTrack, null)
                }
            }
            ACTION_PLAY_PAUSE -> {
                player.togglePlayPause()
            }
            ACTION_PREVIOUS -> {
                player.skipToPrevious()
            }
            ACTION_NEXT -> {
                player.skipToNext()
            }
            ACTION_STOP -> {
                if (player.isPlaying.value) {
                    player.togglePlayPause()
                }
                try {
                    stopForeground(true)
                } catch (e: Exception) {
                    Log.e("MusicPlaybackService", "Error calling stopForeground in ACTION_STOP", e)
                }
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun updatePlaybackState(playing: Boolean, positionMs: Long) {
        val stateBuilder = PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_SKIP_TO_NEXT or
                PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                PlaybackState.ACTION_SEEK_TO
            )
            .setState(
                if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                positionMs,
                if (playing) 1.0f else 0.0f
            )
        mediaSession?.setPlaybackState(stateBuilder.build())
    }

    private fun updateMetadataAndNotification(track: MusicTrack, playing: Boolean) {
        val metadataBuilder = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, track.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, track.artist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, track.album)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, track.durationMs)

        serviceScope.launch(Dispatchers.IO) {
            var artBitmap: Bitmap? = null
            try {
                val artData = ArtworkFetcher.getArtwork(track)
                val imageLoader = ImageLoader(this@MusicPlaybackService)
                val request = ImageRequest.Builder(this@MusicPlaybackService)
                    .data(artData)
                    .allowHardware(false)
                    .build()
                val result = imageLoader.execute(request)
                if (result is SuccessResult) {
                    artBitmap = (result.drawable as? BitmapDrawable)?.bitmap
                }
            } catch (e: Exception) {
                Log.e("MusicPlaybackService", "Error loading notification artwork", e)
            }

            withContext(Dispatchers.Main) {
                if (artBitmap != null) {
                    metadataBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artBitmap)
                }
                mediaSession?.setMetadata(metadataBuilder.build())
                showForegroundNotification(track, playing, artBitmap)
            }
        }
    }

    private fun showForegroundNotification(track: MusicTrack, playing: Boolean, artBitmap: Bitmap?) {
        val playPauseIcon = if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val playPauseTitle = if (playing) "Pause" else "Play"

        val playPauseIntent = Intent(this, MusicPlaybackService::class.java).apply { action = ACTION_PLAY_PAUSE }
        val prevIntent = Intent(this, MusicPlaybackService::class.java).apply { action = ACTION_PREVIOUS }
        val nextIntent = Intent(this, MusicPlaybackService::class.java).apply { action = ACTION_NEXT }
        val stopIntent = Intent(this, MusicPlaybackService::class.java).apply { action = ACTION_STOP }

        val pPlayPause = PendingIntent.getService(this, 0, playPauseIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val pPrev = PendingIntent.getService(this, 1, prevIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val pNext = PendingIntent.getService(this, 2, nextIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val pStop = PendingIntent.getService(this, 3, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val clickIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pClick = PendingIntent.getActivity(this, 0, clickIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            Notification.Builder(this)
        }

        val style = Notification.MediaStyle()
        mediaSession?.let {
            style.setMediaSession(it.sessionToken)
        }
        style.setShowActionsInCompactView(0, 1, 2)

        builder.setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(track.title)
            .setContentText(track.artist)
            .setSubText(track.album)
            .setOngoing(playing)
            .setContentIntent(pClick)
            .setStyle(style)
            .setVisibility(Notification.VISIBILITY_PUBLIC)

        val actionPrev = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_media_previous),
            "Previous",
            pPrev
        ).build()

        val actionPlayPause = Notification.Action.Builder(
            Icon.createWithResource(this, playPauseIcon),
            playPauseTitle,
            pPlayPause
        ).build()

        val actionNext = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_media_next),
            "Next",
            pNext
        ).build()

        val actionStop = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
            "Stop",
            pStop
        ).build()

        builder.addAction(actionPrev)
        builder.addAction(actionPlayPause)
        builder.addAction(actionNext)
        builder.addAction(actionStop)

        if (artBitmap != null) {
            builder.setLargeIcon(artBitmap)
        }

        val notification = builder.build()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.e("MusicPlaybackService", "Failed to start foreground service", e)
            try {
                stopSelf()
            } catch (ex: Exception) {}
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Music Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows media playback controls"
                setShowBadge(false)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        Log.d("MusicPlaybackService", "Service destroyed")
        try {
            TactileAudioPlayer.getInstance(this).isServiceRunning = false
        } catch (e: Exception) {}
        job?.cancel()
        serviceScope.cancel()
        mediaSession?.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
