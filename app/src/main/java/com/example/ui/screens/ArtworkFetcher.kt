package com.example.ui.screens

import android.media.MediaMetadataRetriever
import androidx.compose.runtime.*
import com.example.data.MusicTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ArtworkFetcher {
    fun getArtwork(track: MusicTrack): Any {
        if (track.path.startsWith("http://") || track.path.startsWith("https://")) {
            return track.artUrl
        }
        val artBytes = try {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(track.path)
            val embedded = retriever.embeddedPicture
            retriever.release()
            embedded
        } catch (e: Exception) {
            null
        }
        return artBytes ?: track.artUrl
    }
}

@Composable
fun rememberArtwork(track: MusicTrack?, fallbackUrl: String = ""): Any {
    if (track == null) return fallbackUrl
    var artwork by remember(track) { mutableStateOf<Any>(track.artUrl) }
    LaunchedEffect(track) {
        val result = withContext(Dispatchers.IO) {
            ArtworkFetcher.getArtwork(track)
        }
        artwork = result
    }
    return artwork
}

