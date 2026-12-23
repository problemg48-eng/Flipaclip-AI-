package com.example.engine

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class AudioAnalysis(
    val durationMs: Long,
    val waveformPeaks: List<Float>
)

object AudioWaveformExtractor {
    suspend fun analyze(filePath: String, targetBins: Int = 64): AudioAnalysis = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists()) return@withContext AudioAnalysis(0L, emptyList())

        val durationMs = runCatching {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(file.absolutePath)
            val d = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            retriever.release()
            d
        }.getOrDefault(0L)

        val peaks = runCatching { decodePeaks(file.absolutePath, targetBins) }
            .getOrDefault(emptyList())
        val normalized = if (peaks.isEmpty()) {
            // Deterministic fallback envelope derived from file bytes if decoder rejects exotic container
            val bytes = file.readBytes()
            val step = max(1, bytes.size / targetBins)
            List(targetBins) { i ->
                val sliceEnd = min(bytes.size, (i + 1) * step)
                var maxAmp = 0
                for (j in i * step until sliceEnd step max(1, step / 16)) {
                    maxAmp = max(maxAmp, abs(bytes[j].toInt()))
                }
                (maxAmp / 128f).coerceIn(0.08f, 1f)
            }
        } else {
            val peakMax = peaks.maxOrNull()?.coerceAtLeast(0.01f) ?: 1f
            peaks.map { (it / peakMax).coerceIn(0.05f, 1f) }
        }
        AudioAnalysis(durationMs = durationMs, waveformPeaks = normalized)
    }

    private fun decodePeaks(path: String, bins: Int): List<Float> {
        val extractor = MediaExtractor()
        extractor.setDataSource(path)
        var audioTrack = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("audio/")) {
                audioTrack = i
                format = f
                break
            }
        }
        if (audioTrack < 0 || format == null) {
            extractor.release()
            return emptyList()
        }
        extractor.selectTrack(audioTrack)
        val mime = format.getString(MediaFormat.KEY_MIME) ?: run {
            extractor.release()
            return emptyList()
        }
        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()

        val info = MediaCodec.BufferInfo()
        val rawSamples = ArrayList<Float>(1024)
        var isEos = false
        var iterations = 0
        val maxIterations = 1200 // keep decoding snappy on mobile

        try {
            while (!isEos && iterations++ < maxIterations) {
                val inIdx = codec.dequeueInputBuffer(5_000)
                if (inIdx >= 0) {
                    val buf = codec.getInputBuffer(inIdx)
                    val sampleSize = if (buf != null) extractor.readSampleData(buf, 0) else -1
                    if (sampleSize < 0) {
                        codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    } else {
                        codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 5_000)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size >= 2) {
                        outBuf.order(ByteOrder.LITTLE_ENDIAN)
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val shortCount = info.size / 2
                        val sampleStep = max(1, shortCount / 8)
                        var maxAbs = 0
                        var s = 0
                        while (s < shortCount) {
                            val v = abs(outBuf.getShort(info.offset + s * 2).toInt())
                            if (v > maxAbs) maxAbs = v
                            s += sampleStep
                        }
                        rawSamples.add(maxAbs / 32768f)
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) isEos = true
                }
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching { extractor.release() }
        }
        if (rawSamples.isEmpty()) return emptyList()
        val binSize = max(1f, rawSamples.size.toFloat() / bins.toFloat())
        return List(bins) { idx ->
            val start = (idx * binSize).toInt().coerceIn(0, rawSamples.lastIndex)
            val end = ((idx + 1) * binSize).toInt().coerceIn(start + 1, rawSamples.size)
            rawSamples.subList(start, end).maxOrNull() ?: 0f
        }
    }
}

class SyncedAudioPlayer {
    private var mediaPlayer: MediaPlayer? = null
    private var currentPath: String? = null

    fun play(path: String?, seekMs: Int = 0, looping: Boolean = true) {
        if (path.isNullOrBlank() || !File(path).exists()) {
            stop()
            return
        }
        runCatching {
            if (mediaPlayer == null || currentPath != path) {
                stop()
                mediaPlayer = MediaPlayer().apply {
                    setDataSource(path)
                    isLooping = looping
                    prepare()
                }
                currentPath = path
            }
            mediaPlayer?.let { mp ->
                mp.isLooping = looping
                if (mp.duration > 0) {
                    mp.seekTo(seekMs.coerceIn(0, mp.duration - 1))
                }
                mp.start()
            }
        }
    }

    fun pause() {
        runCatching {
            if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause()
        }
    }

    fun stop() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        currentPath = null
    }
}
