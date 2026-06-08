package com.example.data

import android.content.ContentResolver
import android.content.Context
import android.media.AudioFormat
import android.media.MediaExtractor
import android.media.MediaFormat
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MusicRepository(private val context: Context, private val musicDao: MusicDao) {
    val allTracks: Flow<List<MusicTrack>> = musicDao.getAllTracks()
    val favoriteTracks: Flow<List<MusicTrack>> = musicDao.getFavoriteTracks()
    val recentlyPlayedTracks: Flow<List<MusicTrack>> = musicDao.getRecentlyPlayedTracks()
    val settingsFlow: Flow<UserSettings?> = musicDao.getSettingsFlow()

    private fun getAlacBitDepth(path: String): Int {
        val file = java.io.File(path)
        if (!file.exists()) return 16
        try {
            java.io.FileInputStream(file).use { fis ->
                val size = file.length().toInt()
                val bufferSize = minOf(size, 512 * 1024)
                val buffer = ByteArray(bufferSize)
                var bytesRead = 0
                while (bytesRead < bufferSize) {
                    val read = fis.read(buffer, bytesRead, bufferSize - bytesRead)
                    if (read == -1) break
                    bytesRead += read
                }
                
                for (i in 0 until bytesRead - 16) {
                    if (buffer[i] == 0x61.toByte() && 
                        buffer[i + 1] == 0x6C.toByte() && 
                        buffer[i + 2] == 0x61.toByte() && 
                        buffer[i + 3] == 0x63.toByte()) {
                        
                        val bitDepth = buffer[i + 13].toInt() and 0xFF
                        if (bitDepth == 16 || bitDepth == 20 || bitDepth == 24 || bitDepth == 32) {
                            return bitDepth
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error reading ALAC bit depth for $path", e)
        }
        return 16
    }

    private fun isTrackHighRes(path: String): Boolean {
        if (path.startsWith("http://", ignoreCase = true) || path.startsWith("https://", ignoreCase = true)) {
            return false
        }
        val lower = path.lowercase()
        // Fast paths: lossy/standard compressed files can NEVER be high-res. This avoids disk/native IO overhead
        if (lower.endsWith(".mp3") || lower.endsWith(".ogg") || lower.endsWith(".aac") || 
            lower.endsWith(".3gp") || lower.endsWith(".wma") || lower.endsWith(".m4p") || lower.endsWith(".amr")) {
            return false
        }
        
        // Fast paths: high fidelity lossless formats typically tagged as hi-res
        if (lower.endsWith(".flac") || lower.endsWith(".dsf") || lower.endsWith(".dff") || lower.endsWith(".ape")) {
            return true
        }

        if (lower.endsWith(".wav")) {
            return true
        }

        if (lower.endsWith(".m4a")) {
            try {
                // Read ALAC depth only if suspicious
                val alacDepth = getAlacBitDepth(path)
                if (alacDepth > 16) return true
            } catch (e: Exception) {
                Log.e("MusicRepository", "Error reading ALAC bit depth for $path", e)
            }
            return false
        }

        // Defer or fallback to false to completely prevent heavy / non-essential MediaExtractor disk queries
        return false
    }

    suspend fun auditAndFixHighResTracks() = withContext(Dispatchers.IO) {
        try {
            val tracks = musicDao.getAllTracks().first()
            val toUpdate = mutableListOf<MusicTrack>()
            // Rate-limit checking to prevent extensive file checking locks on startup
            var checkedCount = 0
            for (track in tracks) {
                if (checkedCount >= 100) break  // Scan a max of 100 files per session
                if (!track.isHiRes && !track.path.startsWith("http://") && !track.path.startsWith("https://")) {
                    checkedCount++
                    if (isTrackHighRes(track.path)) {
                        toUpdate.add(track.copy(isHiRes = true))
                    }
                }
            }
            if (toUpdate.isNotEmpty()) {
                musicDao.insertTracks(toUpdate)
                Log.d("MusicRepository", "Audit complete: Marked ${toUpdate.size} tracks as Hi-Res.")
            }
        } catch (e: Exception) {
            Log.e("MusicRepository", "Failed to complete background Hi-Res audit", e)
        }
    }

    suspend fun updateLastPlayed(trackId: String) {
        musicDao.updateLastPlayed(trackId, System.currentTimeMillis())
    }

    suspend fun toggleFavorite(track: MusicTrack) {
        musicDao.updateTrack(track.copy(isFavorite = !track.isFavorite))
    }

    suspend fun saveSettings(settings: UserSettings) {
        musicDao.saveSettings(settings)
    }

    suspend fun getSettings(): UserSettings {
        return musicDao.getSettings() ?: UserSettings().also { musicDao.saveSettings(it) }
    }

    suspend fun seedDefaultDataIfNeeded() {
        val existingTracks = musicDao.getAllTracks().first()
        val sampleTrackIdsToRemove = setOf(
            "res_midnight_city",
            "res_resonance",
            "res_starboy",
            "res_walking_on_dream",
            "res_nightcall",
            "res_acoustic_mornings",
            "res_polyphonic_vistas"
        )
        
        val containsDaftPunk = existingTracks.any { it.id == "res_digital_love" }
        val hasSampleTracksToRemove = existingTracks.any { it.id in sampleTrackIdsToRemove }
        
        if (existingTracks.isEmpty() || !containsDaftPunk || hasSampleTracksToRemove) {
            val remainingTracks = existingTracks.filterNot { it.id in sampleTrackIdsToRemove }
            val daftPunkTrack = MusicTrack(
                id = "res_digital_love",
                title = "Digital Love",
                artist = "Daft Punk",
                album = "Analog Warmth",
                durationMs = 301000,
                path = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3",
                artUrl = "https://lh3.googleusercontent.com/aida-public/AB6AXuCbn-tK9S886_m2R5feL-Os26NgCg4qNR1i6zJa4RY1DFEoC7dG49tafPjW3KK0sjKGEkTb5u6eEmflBvoAJDOudv1Qu6Sr1h-1ySN5u2BNnevgtR2vacmGWwAuYW_34DdVFrIE5iJiIsEdVJD-vtfmKZSwuf3QJDToETOKnp2OeCNUtjYsAsgyW9aoa3vLqJegMm30tWCWH5zCBD0fITkdSrORe3vpEo5KhtfmxhiTWQgmoea55Ety5JTdgwEha4bNdmXHIOnDaj5P",
                isHiRes = true,
                trackNumber = 3,
                albumArtist = "Daft Punk"
            )
            
            val tracksToSave = if (remainingTracks.any { it.id == "res_digital_love" }) {
                remainingTracks
            } else {
                remainingTracks + daftPunkTrack
            }
            
            musicDao.clearAllTracks()
            musicDao.insertTracks(tracksToSave)
        }

        val settings = musicDao.getSettings()
        if (settings == null) {
            musicDao.saveSettings(UserSettings())
        }
    }

    private fun parseTrackNumber(title: String, path: String, rawTrack: Int): Int {
        if (rawTrack > 0) {
            return rawTrack % 1000
        }
        val titleClean = title.trim()
        val matchTitle = "^(\\d+)".toRegex().find(titleClean)
        if (matchTitle != null) {
            return matchTitle.value.toIntOrNull() ?: 0
        }
        val fileName = path.substringAfterLast('/').substringBeforeLast('.')
        val matchFile = "^(\\d+)".toRegex().find(fileName)
        if (matchFile != null) {
            return matchFile.value.toIntOrNull() ?: 0
        }
        return 0
    }

    private fun isFileInFolder(filePath: String, relativePath: String?): Boolean {
        if (relativePath.isNullOrEmpty()) {
            return true
        }
        val cleanRelative = relativePath.trim('/').lowercase().split("/")
        val cleanFile = filePath.lowercase().split("/")
        
        if (cleanRelative.size > cleanFile.size) return false
        
        for (i in 0..cleanFile.size - cleanRelative.size) {
            var match = true
            for (j in cleanRelative.indices) {
                if (cleanFile[i + j] != cleanRelative[j]) {
                    match = false
                    break
                }
            }
            if (match) return true
        }
        return false
    }

    suspend fun scanLocalStorage(folderRelativePath: String? = null): Int = withContext(Dispatchers.IO) {
        val storageTracks = mutableListOf<MusicTrack>()
        val existingTracksMap = try {
            musicDao.getAllTracks().first().associateBy { it.id }
        } catch (e: Exception) {
            emptyMap()
        }
        val resolver: ContentResolver = context.contentResolver
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val selectClause = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        
        val projectionWithAlbumArtist = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.TRACK,
            "album_artist"
        )
        val projectionWithoutAlbumArtist = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.TRACK
        )

        try {
            var cursor: android.database.Cursor? = null
            try {
                cursor = resolver.query(uri, projectionWithAlbumArtist, selectClause, null, null)
            } catch (e: Exception) {
                try {
                    cursor = resolver.query(uri, projectionWithoutAlbumArtist, selectClause, null, null)
                } catch (ex: Exception) {
                    Log.e("MusicRepository", "Failed both MediaStore queries", ex)
                }
            }

            cursor?.use { c ->
                val idIdx = c.getColumnIndex(MediaStore.Audio.Media._ID)
                val titleIdx = c.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistIdx = c.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumIdx = c.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val durIdx = c.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val dataIdx = c.getColumnIndex(MediaStore.Audio.Media.DATA)
                val trackIdx = c.getColumnIndex(MediaStore.Audio.Media.TRACK)
                val albumArtistIdx = c.getColumnIndex("album_artist")

                while (c.moveToNext()) {
                    val filePath = c.getString(dataIdx)
                    if (folderRelativePath != null && !isFileInFolder(filePath, folderRelativePath)) {
                        continue
                    }
                    val title = if (titleIdx >= 0) c.getString(titleIdx) else "Unknown"
                    val artist = if (artistIdx >= 0) c.getString(artistIdx) else "Unknown Artist"
                    val album = if (albumIdx >= 0) c.getString(albumIdx) else "Unknown Album"
                    val duration = if (durIdx >= 0) c.getLong(durIdx) else 180000L
                    val rawTrack = if (trackIdx >= 0) c.getInt(trackIdx) else 0
                    val trackNumberVal = parseTrackNumber(title, filePath, rawTrack)

                    var albumArtistCol = if (albumArtistIdx >= 0) c.getString(albumArtistIdx) else null
                    if (albumArtistCol.isNullOrEmpty() && !filePath.startsWith("http://") && !filePath.startsWith("https://")) {
                        try {
                            val retriever = android.media.MediaMetadataRetriever()
                            retriever.setDataSource(filePath)
                            albumArtistCol = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                            retriever.release()
                        } catch (e: Exception) {
                            // ignore
                        }
                    }

                    // Generic high-res vinyl artwork for scanned contents
                    val art = "https://lh3.googleusercontent.com/aida-public/AB6AXuCbn-tK9S886_m2R5feL-Os26NgCg4qNR1i6zJa4RY1DFEoC7dG49tafPjW3KK0sjKGEkTb5u6eEmflBvoAJDOudv1Qu6Sr1h-1ySN5u2BNnevgtR2vacmGWwAuYW_34DdVFrIE5iJiIsEdVJD-vtfmKZSwuf3QJDToETOKnp2OeCNUtjYsAsgyW9aoa3vLqJegMm30tWCWH5zCBD0fITkdSrORe3vpEo5KhtfmxhiTWQgmoea55Ety5JTdgwEha4bNdmXHIOnDaj5P"

                    val existing = existingTracksMap[filePath]
                    val isFav = existing?.isFavorite ?: false
                    val lastPl = existing?.lastPlayed ?: 0L
                    val dtAdd = existing?.dateAdded ?: System.currentTimeMillis()

                    storageTracks.add(
                        MusicTrack(
                            id = filePath,
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = duration,
                            path = filePath,
                            artUrl = art,
                            isFavorite = isFav,
                            isHiRes = isTrackHighRes(filePath),
                            dateAdded = dtAdd,
                            lastPlayed = lastPl,
                            trackNumber = trackNumberVal,
                            albumArtist = albumArtistCol
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e("MusicRepository", "Device storage music scan threw exception", e)
        }

        if (storageTracks.isNotEmpty()) {
            // Bulk insert in chunks to avoid TransactionTooLargeException or SQLite limitations
            storageTracks.chunked(250).forEach { chunk ->
                try {
                    musicDao.insertTracks(chunk)
                } catch (e: Exception) {
                    Log.e("MusicRepository", "Failed to insert batch of tracks", e)
                }
            }
        }

        // Clean up tracks that were deleted from storage or are no longer in our scanned scope
        val foundPaths = storageTracks.map { it.path }.toSet()
        val tracksToDelete = mutableListOf<MusicTrack>()
        existingTracksMap.values.forEach { track ->
            val isLocal = !track.path.startsWith("http://", ignoreCase = true) && !track.path.startsWith("https://", ignoreCase = true)
            if (isLocal) {
                if (foundPaths.contains(track.path)) {
                    return@forEach
                }
                val file = java.io.File(track.path)
                val isPhysicallyDeleted = !file.exists()
                val inScannedFolder = folderRelativePath == null || isFileInFolder(track.path, folderRelativePath)
                if (isPhysicallyDeleted || inScannedFolder) {
                    tracksToDelete.add(track)
                }
            }
        }

        if (tracksToDelete.isNotEmpty()) {
            try {
                musicDao.deleteTracks(tracksToDelete)
                Log.d("MusicRepository", "Deleted ${tracksToDelete.size} obsolete database entries for deleted files.")
            } catch (e: Exception) {
                Log.e("MusicRepository", "Failed to delete obsolete tracks", e)
            }
        }

        return@withContext storageTracks.size
    }
}
