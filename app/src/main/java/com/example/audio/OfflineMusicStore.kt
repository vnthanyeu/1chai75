package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class OfflineMusicStore(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onProgress: (ratio: Float, currentMs: Long, durationMs: Long) -> Unit,
    private val onCompletion: () -> Unit,
    private val onError: (String) -> Unit,
) {
    private val tracksDir = File(context.filesDir, "offline_tracks").apply { mkdirs() }
    private val indexFile = File(context.filesDir, "offline_tracks.json")

    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var currentPath: String? = null

    suspend fun loadSavedTracks(): List<Song> = withContext(Dispatchers.IO) {
        if (!indexFile.exists()) return@withContext emptyList()
        val list = mutableListOf<Song>()
        try {
            val arr = JSONArray(indexFile.readText())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val path = obj.optString("path", "")
                if (path.isBlank() || !File(path).exists()) continue
                val rawName = obj.optString("name", "Bài hát")
                val durationMs = obj.optLong("durationMs", 0L)
                list.add(
                    Song(
                        id = obj.optString("id", "off_$i"),
                        title = TitleFormatter.cleanSongTitle(rawName),
                        fullTitle = rawName,
                        artist = obj.optString("artist", "Nhạc offline • 1chai65"),
                        durationText = TitleFormatter.formatMs(durationMs),
                        durationMs = durationMs,
                        isSoundCloud = false,
                        localPath = path,
                        isLoadedMeta = true,
                    )
                )
            }
        } catch (_: Exception) {
        }
        list
    }

    suspend fun importAudioUris(uris: List<Uri>): List<Song> = withContext(Dispatchers.IO) {
        val existing = loadSavedTracks().toMutableList()
        for (uri in uris) {
            try {
                val displayName = queryDisplayName(uri) ?: "track_${System.currentTimeMillis()}.mp3"
                val baseName = displayName.substringBeforeLast('.')
                val ext = displayName.substringAfterLast('.', "mp3").take(8)
                val id = UUID.randomUUID().toString()
                val destFile = File(tracksDir, "$id.$ext")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    destFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: continue

                val meta = extractMetadata(destFile.absolutePath)
                val durationMs = meta.first
                val artist = meta.second.ifBlank { "Nhạc offline • 1chai65" }
                existing.add(
                    Song(
                        id = id,
                        title = TitleFormatter.cleanSongTitle(baseName),
                        fullTitle = baseName,
                        artist = artist,
                        durationText = TitleFormatter.formatMs(durationMs),
                        durationMs = durationMs,
                        isSoundCloud = false,
                        localPath = destFile.absolutePath,
                        isLoadedMeta = true,
                    )
                )
            } catch (_: Exception) {
            }
        }
        saveIndex(existing)
        existing
    }

    suspend fun clearAllTracks() = withContext(Dispatchers.IO) {
        tracksDir.listFiles()?.forEach { it.delete() }
        if (indexFile.exists()) indexFile.delete()
    }

    fun prepareAndPlay(path: String, autoPlay: Boolean) {
        stop()
        currentPath = path
        val file = File(path)
        if (!file.exists()) {
            onError("Không tìm thấy file nhạc offline.")
            return
        }
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(path)
                setOnPreparedListener { player ->
                    val dur = player.duration.toLong().coerceAtLeast(0L)
                    onProgress(0f, 0L, dur)
                    if (autoPlay) {
                        player.start()
                        startProgressLoop()
                    }
                }
                setOnCompletionListener {
                    stopProgressLoop()
                    onCompletion()
                }
                setOnErrorListener { _, _, _ ->
                    stopProgressLoop()
                    onError("Không phát được file nhạc này.")
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (_: Exception) {
            onError("Lỗi mở file nhạc offline.")
        }
    }

    fun play() {
        val mp = mediaPlayer ?: return
        try {
            if (!mp.isPlaying) {
                mp.start()
                startProgressLoop()
            }
        } catch (_: Exception) {
        }
    }

    fun pause() {
        stopProgressLoop()
        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        } catch (_: Exception) {
        }
    }

    fun seekToRatio(ratio: Float) {
        val mp = mediaPlayer ?: return
        try {
            val dur = mp.duration
            if (dur > 0) {
                val target = (dur * ratio.coerceIn(0f, 1f)).toInt()
                mp.seekTo(target)
                onProgress(ratio.coerceIn(0f, 1f), target.toLong(), dur.toLong())
            }
        } catch (_: Exception) {
        }
    }

    fun seekBySeconds(deltaSeconds: Int) {
        val mp = mediaPlayer ?: return
        try {
            val dur = mp.duration
            if (dur > 0) {
                val target = (mp.currentPosition + deltaSeconds * 1000).coerceIn(0, dur)
                mp.seekTo(target)
                onProgress(target.toFloat() / dur.toFloat(), target.toLong(), dur.toLong())
            }
        } catch (_: Exception) {
        }
    }

    fun stop() {
        stopProgressLoop()
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        currentPath = null
    }

    private fun startProgressLoop() {
        stopProgressLoop()
        progressJob = scope.launch {
            while (isActive) {
                val mp = mediaPlayer
                if (mp != null) {
                    try {
                        val dur = mp.duration.toLong().coerceAtLeast(0L)
                        val cur = mp.currentPosition.toLong().coerceAtLeast(0L)
                        val ratio = if (dur > 0L) (cur.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
                        onProgress(ratio, cur, dur)
                    } catch (_: Exception) {
                    }
                }
                delay(200L)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun saveIndex(songs: List<Song>) {
        val arr = JSONArray()
        for (song in songs) {
            val obj = JSONObject()
            obj.put("id", song.id)
            obj.put("name", song.fullTitle)
            obj.put("artist", song.artist)
            obj.put("durationMs", song.durationMs)
            obj.put("path", song.localPath ?: "")
            arr.put(obj)
        }
        indexFile.writeText(arr.toString())
    }

    private fun queryDisplayName(uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment
    }

    private fun extractMetadata(path: String): Pair<Long, String> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty()
            val durMs = durStr?.toLongOrNull() ?: 0L
            durMs to artist
        } catch (_: Exception) {
            0L to ""
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }
}
