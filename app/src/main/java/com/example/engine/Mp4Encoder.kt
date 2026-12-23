package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

/**
 * Real on-device H.264 MP4 video encoder using Android MediaCodec + MediaMuxer.
 * Supports frame hold multipliers and optional AAC/M4A audio muxing when compatible.
 */
object Mp4Encoder {
    private const val MIME_AVC = MediaFormat.MIMETYPE_VIDEO_AVC

    fun isH264EncoderAvailable(): Boolean = runCatching {
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        list.codecInfos.any { info ->
            info.isEncoder && info.supportedTypes.any { it.equals(MIME_AVC, ignoreCase = true) }
        }
    }.getOrDefault(false)

    suspend fun encodeToMp4(
        context: Context,
        title: String,
        frames: List<Pair<Bitmap, Int>>, // bitmap to holdCount
        fps: Int,
        audioFilePath: String?,
        outputDir: File,
        onProgress: (Float, String) -> Unit
    ): ExportResult = withContext(Dispatchers.IO) {
        require(frames.isNotEmpty()) { "At least one frame is required to export MP4." }

        // Ensure even dimensions required by H.264 YUV420 encoders
        val rawW = frames.first().first.width.coerceIn(128, 1280)
        val rawH = frames.first().first.height.coerceIn(128, 1280)
        val width = (rawW / 2) * 2
        val height = (rawH / 2) * 2
        val safeFps = fps.coerceIn(1, 60)

        val safeTitle = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "flipaclip_anim" }
        val fileName = "${safeTitle}_${System.currentTimeMillis()}.mp4"
        val cacheFile = File(outputDir, fileName).apply { parentFile?.mkdirs() }

        val codec = MediaCodec.createEncoderByType(MIME_AVC)
        val colorFormat = selectColorFormat(codec)
        val format = MediaFormat.createVideoFormat(MIME_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, colorFormat)
            setInteger(MediaFormat.KEY_BIT_RATE, (width * height * 6).coerceIn(800_000, 6_000_000))
            setInteger(MediaFormat.KEY_FRAME_RATE, safeFps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()

        val muxer = MediaMuxer(cacheFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var videoTrackIndex = -1
        var muxerStarted = false

        // Optional audio pass-through if source container exposes AAC/MP4 audio track
        var audioExtractor: MediaExtractor? = null
        var selectedAudioTrackIndex = -1
        var audioTrackIndex = -1
        if (!audioFilePath.isNullOrBlank() && File(audioFilePath).exists()) {
            runCatching {
                val ex = MediaExtractor()
                ex.setDataSource(audioFilePath)
                for (i in 0 until ex.trackCount) {
                    val f = ex.getTrackFormat(i)
                    val m = f.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (m.startsWith("audio/mp4a")) {
                        ex.selectTrack(i)
                        selectedAudioTrackIndex = i
                        audioExtractor = ex
                        break
                    }
                }
                if (audioExtractor == null) ex.release()
            }
        }

        val expandedTotal = frames.sumOf { it.second.coerceAtLeast(1) }
        val frameDurationUs = 1_000_000L / safeFps
        val totalDurationUs = expandedTotal * frameDurationUs
        val bufferInfo = MediaCodec.BufferInfo()
        val yuvBufferSize = width * height * 3 / 2
        var frameIndex = 0L

        fun drainEncoder(endOfStream: Boolean) {
            if (endOfStream) {
                val eosIn = codec.dequeueInputBuffer(10_000)
                if (eosIn >= 0) {
                    codec.queueInputBuffer(eosIn, 0, 0, frameIndex * frameDurationUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                }
            }
            while (true) {
                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                when {
                    outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (!endOfStream) break
                    }
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (muxerStarted) break
                        videoTrackIndex = muxer.addTrack(codec.outputFormat)
                        audioExtractor?.let { ex ->
                            if (selectedAudioTrackIndex >= 0) {
                                runCatching {
                                    audioTrackIndex = muxer.addTrack(ex.getTrackFormat(selectedAudioTrackIndex))
                                }
                            }
                        }
                        muxer.start()
                        muxerStarted = true
                    }
                    outIdx >= 0 -> {
                        val encoded = codec.getOutputBuffer(outIdx)
                        if (encoded != null && bufferInfo.size > 0 && muxerStarted) {
                            if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                                encoded.position(bufferInfo.offset)
                                encoded.limit(bufferInfo.offset + bufferInfo.size)
                                muxer.writeSampleData(videoTrackIndex, encoded, bufferInfo)
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                    }
                }
            }
        }

        try {
            frames.forEachIndexed { idx, (rawBmp, holdCount) ->
                val scaled = if (rawBmp.width != width || rawBmp.height != height) {
                    Bitmap.createScaledBitmap(rawBmp, width, height, true)
                } else {
                    rawBmp
                }
                val argb = IntArray(width * height)
                scaled.getPixels(argb, 0, width, 0, 0, width, height)
                if (scaled !== rawBmp) scaled.recycle()

                val isSemiPlanar = colorFormat == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
                val yuv = ByteArray(yuvBufferSize)
                encodeYuv420(yuv, argb, width, height, isSemiPlanar)

                val repeats = holdCount.coerceAtLeast(1)
                repeat(repeats) {
                    coroutineContext.ensureActive()
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        inBuf?.clear()
                        inBuf?.put(yuv)
                        codec.queueInputBuffer(inIdx, 0, yuv.size, frameIndex * frameDurationUs, 0)
                    }
                    frameIndex++
                    drainEncoder(false)
                }
                onProgress(
                    (idx + 1).toFloat() / frames.size.toFloat() * 0.9f,
                    "Encoding MP4 frame ${idx + 1}/${frames.size}..."
                )
            }

            drainEncoder(true)

            // Copy compatible AAC audio samples trimmed to animation length
            val ex = audioExtractor
            if (ex != null && audioTrackIndex >= 0 && muxerStarted) {
                onProgress(0.95f, "Muxing audio track...")
                val audioBuf = ByteBuffer.allocate(64 * 1024)
                val audioInfo = MediaCodec.BufferInfo()
                while (true) {
                    val sampleSize = ex.readSampleData(audioBuf, 0)
                    if (sampleSize < 0) break
                    val sampleTime = ex.sampleTime
                    if (sampleTime > totalDurationUs) break
                    audioInfo.offset = 0
                    audioInfo.size = sampleSize
                    audioInfo.presentationTimeUs = sampleTime
                    val sampleFlags = ex.sampleFlags
                    var bufferFlags = 0
                    if (sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) {
                        bufferFlags = bufferFlags or MediaCodec.BUFFER_FLAG_KEY_FRAME
                    }
                    if (sampleFlags and MediaExtractor.SAMPLE_FLAG_PARTIAL_FRAME != 0) {
                        bufferFlags = bufferFlags or MediaCodec.BUFFER_FLAG_PARTIAL_FRAME
                    }
                    audioInfo.flags = bufferFlags
                    muxer.writeSampleData(audioTrackIndex, audioBuf, audioInfo)
                    ex.advance()
                }
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching { audioExtractor?.release() }
            if (muxerStarted) {
                runCatching { muxer.stop() }
            }
            runCatching { muxer.release() }
        }

        onProgress(1f, "Saving to gallery...")
        val mediaUri = saveVideoToMediaStore(context, cacheFile, fileName)
        ExportResult(
            format = "MP4",
            displayName = fileName,
            mediaUri = mediaUri,
            cacheFile = cacheFile,
            sizeBytes = cacheFile.length()
        )
    }

    private fun selectColorFormat(codec: MediaCodec): Int {
        val caps = codec.codecInfo.getCapabilitiesForType(MIME_AVC)
        val formats = caps.colorFormats
        return when {
            formats.contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar) ->
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
            formats.contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar) ->
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar
            else -> MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
        }
    }

    private fun encodeYuv420(yuv: ByteArray, argb: IntArray, width: Int, height: Int, semiPlanar: Boolean) {
        val frameSize = width * height
        var yIndex = 0
        var uvIndex = frameSize
        val halfFrame = frameSize / 4
        var index = 0
        for (j in 0 until height) {
            for (i in 0 until width) {
                val c = argb[index]
                val r = Color.red(c)
                val g = Color.green(c)
                val b = Color.blue(c)
                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                yuv[yIndex++] = y.coerceIn(0, 255).toByte()
                if (j % 2 == 0 && i % 2 == 0) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    if (semiPlanar) {
                        yuv[uvIndex++] = u.coerceIn(0, 255).toByte()
                        yuv[uvIndex++] = v.coerceIn(0, 255).toByte()
                    } else {
                        val offset = (j / 2) * (width / 2) + (i / 2)
                        yuv[frameSize + offset] = u.coerceIn(0, 255).toByte()
                        yuv[frameSize + halfFrame + offset] = v.coerceIn(0, 255).toByte()
                    }
                }
                index++
            }
        }
    }

    private fun saveVideoToMediaStore(context: Context, file: File, displayName: String): Uri? {
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/FlipaclipAI")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { dst ->
                file.inputStream().use { src -> src.copyTo(dst) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }.getOrNull()
    }
}
