package com.example.chat

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class VoiceAudioHelper(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private var recorder: MediaRecorder? = null
    private var recordFile: File? = null
    private var recordStartMs: Long = 0L
    private val amplitudeSamples = mutableListOf<Float>()
    private var recordTickerJob: Job? = null

    private var player: MediaPlayer? = null
    private var playFile: File? = null
    private var playTickerJob: Job? = null
    private var onPlaybackComplete: (() -> Unit)? = null

    fun startRecording(
        onTick: (elapsedSec: Float) -> Unit,
        onMaxReached: () -> Unit,
        onError: (String) -> Unit,
    ): Boolean {
        stopRecordingInternal(discard = true)
        val outFile = File(context.cacheDir, "voice_rec_${System.currentTimeMillis()}.m4a")
        return try {
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(32000)
                setAudioSamplingRate(22050)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = mr
            recordFile = outFile
            recordStartMs = System.currentTimeMillis()
            amplitudeSamples.clear()

            recordTickerJob = scope.launch {
                while (isActive) {
                    val amp = try {
                        (recorder?.maxAmplitude ?: 0) / 32767f
                    } catch (_: Exception) {
                        0.2f
                    }
                    amplitudeSamples.add(amp.coerceIn(0.05f, 1f))
                    val elapsedSec = (System.currentTimeMillis() - recordStartMs) / 1000f
                    onTick(elapsedSec)
                    if (elapsedSec >= 60f) {
                        onMaxReached()
                        break
                    }
                    delay(80L)
                }
            }
            true
        } catch (_: Exception) {
            outFile.delete()
            stopRecordingInternal(discard = true)
            onError("Không mở được micro để ghi âm.")
            false
        }
    }

    data class RecordedVoice(
        val dataUri: String,
        val durationSec: Float,
        val waveformDigits: String,
    )

    fun finishRecording(): Result<RecordedVoice> {
        val file = recordFile
        val start = recordStartMs
        val samples = amplitudeSamples.toList()
        stopRecordingInternal(discard = false)

        val durationSec = (System.currentTimeMillis() - start) / 1000f
        if (file == null || !file.exists()) {
            return Result.failure(IllegalStateException("Không có dữ liệu ghi âm."))
        }
        if (durationSec < 0.8f) {
            file.delete()
            return Result.failure(IllegalArgumentException("Ghi âm quá ngắn, hãy ghi lâu hơn."))
        }
        return try {
            val bytes = file.readBytes()
            file.delete()
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val dataUri = "data:audio/mp4;base64,$b64"
            if (dataUri.length > 800_000) {
                return Result.failure(IllegalArgumentException("Tin nhắn thoại quá lớn."))
            }
            val wave = buildWaveformDigits(samples, 28)
            Result.success(
                RecordedVoice(
                    dataUri = dataUri,
                    durationSec = ((durationSec * 10f).roundToInt() / 10f),
                    waveformDigits = wave,
                )
            )
        } catch (_: Exception) {
            file.delete()
            Result.failure(IllegalStateException("Lỗi xử lý tệp ghi âm."))
        }
    }

    fun cancelRecording() {
        stopRecordingInternal(discard = true)
    }

    private fun stopRecordingInternal(discard: Boolean) {
        recordTickerJob?.cancel()
        recordTickerJob = null
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        if (discard) {
            recordFile?.delete()
            recordFile = null
        }
    }

    fun playVoiceDataUri(
        dataUri: String,
        onProgress: (progressRatio: Float, currentSec: Float) -> Unit,
        onFinished: () -> Unit,
        onError: (String) -> Unit,
    ) {
        stopVoicePlayback(notify = false)
        val commaIdx = dataUri.indexOf(',')
        if (commaIdx <= 0) {
            onError("Không phát được tin nhắn thoại này.")
            return
        }
        val header = dataUri.substring(0, commaIdx).lowercase()
        val ext = when {
            header.contains("webm") -> "webm"
            header.contains("ogg") -> "ogg"
            else -> "m4a"
        }
        val b64 = dataUri.substring(commaIdx + 1)
        val tmpFile = File(context.cacheDir, "voice_play_${System.currentTimeMillis()}.$ext")
        try {
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            tmpFile.writeBytes(bytes)
            playFile = tmpFile
            onPlaybackComplete = onFinished
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(tmpFile.absolutePath)
                setOnPreparedListener { p ->
                    p.start()
                    playTickerJob = scope.launch {
                        while (isActive) {
                            val curMp = player
                            if (curMp != null) {
                                try {
                                    val dur = curMp.duration.coerceAtLeast(1)
                                    val pos = curMp.currentPosition.coerceAtLeast(0)
                                    onProgress((pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f), pos / 1000f)
                                } catch (_: Exception) {
                                }
                            }
                            delay(80L)
                        }
                    }
                }
                setOnCompletionListener {
                    stopVoicePlayback(notify = true)
                }
                setOnErrorListener { _, _, _ ->
                    stopVoicePlayback(notify = false)
                    onError("Không phát được tin nhắn thoại này.")
                    true
                }
                prepareAsync()
            }
            player = mp
        } catch (_: Exception) {
            tmpFile.delete()
            stopVoicePlayback(notify = false)
            onError("Không phát được tin nhắn thoại này.")
        }
    }

    fun stopVoicePlayback(notify: Boolean = true) {
        playTickerJob?.cancel()
        playTickerJob = null
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        playFile?.delete()
        playFile = null
        val cb = onPlaybackComplete
        onPlaybackComplete = null
        if (notify) cb?.invoke()
    }

    private fun buildWaveformDigits(samples: List<Float>, bars: Int): String {
        if (samples.isEmpty()) return "4567543678654356787654345676"
        val maxPeak = max(0.05f, samples.maxOrNull() ?: 0.05f)
        val sb = StringBuilder(bars)
        for (i in 0 until bars) {
            val start = (i * samples.size) / bars
            val end = max(start + 1, ((i + 1) * samples.size) / bars).coerceAtMost(samples.size)
            var peak = 0f
            for (j in start until end) {
                if (samples[j] > peak) peak = samples[j]
            }
            val digit = min(9, max(1, ((peak / maxPeak) * 9f).roundToInt()))
            sb.append(digit)
        }
        return sb.toString()
    }
}
