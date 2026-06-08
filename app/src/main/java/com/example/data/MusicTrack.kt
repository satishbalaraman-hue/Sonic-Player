package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "music_tracks")
data class MusicTrack(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val path: String,
    val artUrl: String,
    val isFavorite: Boolean = false,
    val isHiRes: Boolean = false,
    val dateAdded: Long = System.currentTimeMillis(),
    val lastPlayed: Long = 0,
    val trackNumber: Int = 0,
    val albumArtist: String? = null
)
