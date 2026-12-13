package com.example.media

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.UUID

/**
 * Reliable PCM->WAV voice recorder using AudioRecord so even very short clips (0.2s - 1s)
 * record and save cleanly without MediaRecorder.stop() RuntimeException crashes.
 */
class VoiceNoteRecorder(private val context: Context) {
    private var audioRecord: AudioRecord? = null
    private var recordJob: Job? = null
    private var outputFile: File? = null
    private var startTimeMs: Long = 0L
    private val sampleRate = 16000

    @SuppressLint("MissingPermission")
    fun startRecording(scope: CoroutineScope): Boolean {
        if (recordJob != null) return false
        val bufferSize = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val dir = File(context.filesDir, "zap_audio").apply { if (!exists()) mkdirs() }
        val file = File(dir, "voice_${UUID.randomUUID()}.wav")
        outputFile = file

        return try {
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                return false
            }
            audioRecord = recorder
            startTimeMs = System.currentTimeMillis()
            recorder.startRecording()

            recordJob = scope.launch(Dispatchers.IO) {
                FileOutputStream(file).use { fos ->
                    // Reserve 44 bytes for WAV header
                    fos.write(ByteArray(44))
                    val buffer = ByteArray(bufferSize)
                    var totalAudioBytes = 0L
                    while (isActive) {
                        val read = recorder.read(buffer, 0, buffer.size)
                        if (read > 0) {
                            fos.write(buffer, 0, read)
                            totalAudioBytes += read
                        }
                    }
                    fos.flush()
                }
            }
            true
        } catch (_: Exception) {
            cleanupFailed()
            false
        }
    }

    suspend fun stopRecording(cancel: Boolean = false): Pair<String, Long>? {
        val job = recordJob
        recordJob = null
        val recorder = audioRecord
        audioRecord = null
        val durationMs = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(0L)

        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        job?.cancel()
        try {
            job?.join()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }

        val file = outputFile
        outputFile = null
        if (cancel || file == null || !file.exists() || durationMs < 200L || file.length() <= 44L) {
            file?.delete()
            return null
        }

        writeWavHeader(file, sampleRate, 1, 16)
        return Uri.fromFile(file).toString() to durationMs
    }

    private fun cleanupFailed() {
        recordJob?.cancel()
        recordJob = null
        try {
            audioRecord?.release()
        } catch (_: Exception) {
        }
        audioRecord = null
        outputFile?.delete()
        outputFile = null
    }

    private fun writeWavHeader(file: File, sampleRate: Int, channels: Int, bitsPerSample: Int) {
        val totalAudioLen = (file.length() - 44L).coerceAtLeast(0L)
        val totalDataLen = totalAudioLen + 36L
        val byteRate = sampleRate * channels * bitsPerSample / 8L

        val header = ByteArray(44)
        header[0] = 'R'.code.toByte(); header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte(); header[3] = 'F'.code.toByte()
        header[4] = (totalDataLen and 0xff).toByte()
        header[5] = ((totalDataLen shr 8) and 0xff).toByte()
        header[6] = ((totalDataLen shr 16) and 0xff).toByte()
        header[7] = ((totalDataLen shr 24) and 0xff).toByte()
        header[8] = 'W'.code.toByte(); header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte(); header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte(); header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte(); header[15] = ' '.code.toByte()
        header[16] = 16; header[17] = 0; header[18] = 0; header[19] = 0
        header[20] = 1; header[21] = 0 // PCM
        header[22] = channels.toByte(); header[23] = 0
        header[24] = (sampleRate and 0xff).toByte()
        header[25] = ((sampleRate shr 8) and 0xff).toByte()
        header[26] = ((sampleRate shr 16) and 0xff).toByte()
        header[27] = ((sampleRate shr 24) and 0xff).toByte()
        header[28] = (byteRate and 0xff).toByte()
        header[29] = ((byteRate shr 8) and 0xff).toByte()
        header[30] = ((byteRate shr 16) and 0xff).toByte()
        header[31] = ((byteRate shr 24) and 0xff).toByte()
        header[32] = (channels * bitsPerSample / 8).toByte(); header[33] = 0
        header[34] = bitsPerSample.toByte(); header[35] = 0
        header[36] = 'd'.code.toByte(); header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte(); header[39] = 'a'.code.toByte()
        header[40] = (totalAudioLen and 0xff).toByte()
        header[41] = ((totalAudioLen shr 8) and 0xff).toByte()
        header[42] = ((totalAudioLen shr 16) and 0xff).toByte()
        header[43] = ((totalAudioLen shr 24) and 0xff).toByte()

        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0)
            raf.write(header)
        }
    }
}

data class AudioPlaybackState(
    val activeMessageId: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val speed: Float = 1.0f
)

class AudioPlaybackManager(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    fun togglePlayPause(messageId: String, uriString: String) {
        val current = _state.value
        if (current.activeMessageId == messageId && mediaPlayer != null) {
            if (current.isPlaying) {
                mediaPlayer?.pause()
                _state.value = current.copy(isPlaying = false)
            } else {
                mediaPlayer?.start()
                _state.value = current.copy(isPlaying = true)
                startProgressLoop()
            }
            return
        }

        stop()
        try {
            val mp = MediaPlayer()
            mp.setDataSource(context, Uri.parse(uriString))
            mp.prepare()
            val speed = _state.value.speed
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                mp.playbackParams = mp.playbackParams.setSpeed(speed)
            }
            mp.setOnCompletionListener {
                _state.value = _state.value.copy(isPlaying = false, positionMs = 0)
                progressJob?.cancel()
            }
            mp.start()
            mediaPlayer = mp
            _state.value = AudioPlaybackState(
                activeMessageId = messageId,
                isPlaying = true,
                positionMs = 0,
                durationMs = mp.duration.coerceAtLeast(1),
                speed = speed
            )
            startProgressLoop()
        } catch (_: Exception) {
            stop()
        }
    }

    fun seekTo(messageId: String, positionMs: Int) {
        if (_state.value.activeMessageId != messageId) return
        val mp = mediaPlayer ?: return
        val clamped = positionMs.coerceIn(0, mp.duration.coerceAtLeast(0))
        mp.seekTo(clamped)
        _state.value = _state.value.copy(positionMs = clamped)
    }

    fun rewindOrForward(messageId: String, uriString: String, deltaMs: Int) {
        if (_state.value.activeMessageId != messageId) {
            togglePlayPause(messageId, uriString)
        }
        val mp = mediaPlayer ?: return
        val target = (mp.currentPosition + deltaMs).coerceIn(0, mp.duration.coerceAtLeast(0))
        mp.seekTo(target)
        _state.value = _state.value.copy(positionMs = target)
    }

    fun cycleSpeed() {
        val next = when (_state.value.speed) {
            1.0f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        _state.value = _state.value.copy(speed = next)
        mediaPlayer?.let { mp ->
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                try {
                    val wasPlaying = mp.isPlaying
                    mp.playbackParams = mp.playbackParams.setSpeed(next)
                    if (!wasPlaying) mp.pause()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive && _state.value.isPlaying) {
                val pos = mediaPlayer?.currentPosition ?: 0
                _state.value = _state.value.copy(positionMs = pos)
                delay(80L)
            }
        }
    }

    fun stop() {
        progressJob?.cancel()
        progressJob = null
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        _state.value = _state.value.copy(activeMessageId = null, isPlaying = false, positionMs = 0)
    }
}
