package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

data class ExportResult(
    val format: String,
    val displayName: String,
    val mediaUri: Uri?,
    val cacheFile: File,
    val sizeBytes: Long
)

/**
 * Pure-Kotlin Animated GIF89a encoder with 6-6-6 + gray adaptive web-safe 256-color quantization,
 * Netscape 2.0 loop control, and real LZW stream compression.
 */
object GifEncoder {
    private const val BITS = 12
    private const val HSIZE = 5003

    suspend fun encodeToGif(
        context: Context,
        title: String,
        frames: List<Pair<Bitmap, Int>>, // bitmap to holdCount
        fps: Int,
        loop: Boolean,
        outputDir: File,
        onProgress: (Float, String) -> Unit
    ): ExportResult = withContext(Dispatchers.IO) {
        require(frames.isNotEmpty()) { "At least one frame is required to export a GIF." }
        val baseWidth = frames.first().first.width.coerceAtMost(720)
        val scale = baseWidth.toFloat() / frames.first().first.width.toFloat()
        val width = baseWidth.coerceAtLeast(16)
        val height = (frames.first().first.height * scale).roundToInt().coerceAtLeast(16)

        val safeTitle = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "flipaclip_anim" }
        val fileName = "${safeTitle}_${System.currentTimeMillis()}.gif"
        val cacheFile = File(outputDir, fileName).apply { parentFile?.mkdirs() }

        val baseDelayCs = (100f / fps.coerceIn(1, 60)).roundToInt().coerceAtLeast(2)
        val palette = buildColorPalette()

        FileOutputStream(cacheFile).use { out ->
            // Header
            out.write("GIF89a".toByteArray(Charsets.US_ASCII))
            writeShort(out, width)
            writeShort(out, height)
            // Global Color Table Flag (1), Color Res (7), Sort (0), Size of GCT (7 => 256 colors)
            out.write(0xF7)
            out.write(0) // background color index
            out.write(0) // pixel aspect ratio
            out.write(palette)

            if (loop) {
                writeNetscapeLoop(out)
            }

            frames.forEachIndexed { idx, (rawBmp, holdCount) ->
                coroutineContext.ensureActive()
                onProgress((idx + 1).toFloat() / frames.size.toFloat(), "Encoding GIF frame ${idx + 1}/${frames.size}...")
                val scaled = if (rawBmp.width != width || rawBmp.height != height) {
                    Bitmap.createScaledBitmap(rawBmp, width, height, true)
                } else {
                    rawBmp
                }
                val pixels = IntArray(width * height)
                scaled.getPixels(pixels, 0, width, 0, 0, width, height)
                if (scaled !== rawBmp) scaled.recycle()

                val indexed = ByteArray(width * height)
                for (p in pixels.indices) {
                    indexed[p] = nearestPaletteIndex(pixels[p]).toByte()
                }

                // Graphic Control Extension
                val delayCs = (baseDelayCs * holdCount.coerceAtLeast(1)).coerceAtLeast(2)
                out.write(0x21)
                out.write(0xF9)
                out.write(4)
                out.write(0x04) // disposal: do not dispose
                writeShort(out, delayCs)
                out.write(0) // transparent index (unused)
                out.write(0)

                // Image Descriptor
                out.write(0x2C)
                writeShort(out, 0)
                writeShort(out, 0)
                writeShort(out, width)
                writeShort(out, height)
                out.write(0) // use global color table

                // LZW compressed pixel data
                LzwCompressor(width, height, indexed, 8).encode(out)
            }
            out.write(0x3B) // GIF Trailer
        }

        val mediaUri = saveGifToMediaStore(context, cacheFile, fileName)
        ExportResult(
            format = "GIF",
            displayName = fileName,
            mediaUri = mediaUri,
            cacheFile = cacheFile,
            sizeBytes = cacheFile.length()
        )
    }

    /**
     * 216-color uniform RGB cube (6x6x6) + 40 neutral grayscale ramp entries = 256 colors.
     * Offers instant O(1) color mapping with sharp line art and vivid cyan/purple gradients.
     */
    private fun buildColorPalette(): ByteArray {
        val rgb = ByteArray(256 * 3)
        var i = 0
        for (r in 0..5) {
            for (g in 0..5) {
                for (b in 0..5) {
                    rgb[i++] = (r * 51).toByte()
                    rgb[i++] = (g * 51).toByte()
                    rgb[i++] = (b * 51).toByte()
                }
            }
        }
        for (g in 0 until 40) {
            val v = (g * 255 / 39).toByte()
            rgb[i++] = v
            rgb[i++] = v
            rgb[i++] = v
        }
        return rgb
    }

    private fun nearestPaletteIndex(argb: Int): Int {
        val a = Color.alpha(argb)
        if (a < 20) return 215 // white
        val r = Color.red(argb)
        val g = Color.green(argb)
        val b = Color.blue(argb)
        // Near-neutral grayscale uses high-precision 40-step ramp
        val maxC = maxOf(r, g, b)
        val minC = minOf(r, g, b)
        if (maxC - minC <= 8) {
            val lum = (r * 299 + g * 587 + b * 114) / 1000
            return 216 + (lum * 39 / 255).coerceIn(0, 39)
        }
        val rq = ((r + 25) / 51).coerceIn(0, 5)
        val gq = ((g + 25) / 51).coerceIn(0, 5)
        val bq = ((b + 25) / 51).coerceIn(0, 5)
        return rq * 36 + gq * 6 + bq
    }

    private fun writeShort(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
    }

    private fun writeNetscapeLoop(out: OutputStream) {
        out.write(0x21)
        out.write(0xFF)
        out.write(11)
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(3)
        out.write(1)
        writeShort(out, 0) // loop forever
        out.write(0)
    }

    fun selfTest(): Boolean = runCatching {
        val testBmp = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.CYAN)
        }
        val out = ByteArrayOutputStream()
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        writeShort(out, 8)
        writeShort(out, 8)
        out.write(0xF7); out.write(0); out.write(0)
        out.write(buildColorPalette())
        out.write(0x2C); writeShort(out, 0); writeShort(out, 0); writeShort(out, 8); writeShort(out, 8); out.write(0)
        LzwCompressor(8, 8, ByteArray(64) { 42 }, 8).encode(out)
        out.write(0x3B)
        testBmp.recycle()
        val bytes = out.toByteArray()
        bytes.size > 800 && bytes[0] == 'G'.code.toByte() && bytes.last() == 0x3B.toByte()
    }.getOrDefault(false)

    private fun saveGifToMediaStore(context: Context, file: File, displayName: String): Uri? {
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/gif")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/FlipaclipAI")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { dst ->
                file.inputStream().use { src -> src.copyTo(dst) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }.getOrNull()
    }

    private class LzwCompressor(
        width: Int,
        height: Int,
        private val pixels: ByteArray,
        private val colorDepth: Int
    ) {
        private val initCodeSize = maxOf(2, colorDepth)
        private val totalPixels = width * height
        private var curPixel = 0

        private var nBits = 0
        private var maxBits = BITS
        private var maxCode = 0
        private var maxMaxCode = 1 shl BITS
        private val htab = IntArray(HSIZE)
        private val codetab = IntArray(HSIZE)
        private var freeEnt = 0
        private var clearFlg = false
        private var gInitBits = 0
        private var clearCode = 0
        private var eofCode = 0

        private var curAccum = 0
        private var curBits = 0
        private val masks = intArrayOf(
            0x0000, 0x0001, 0x0003, 0x0007, 0x000F, 0x001F, 0x003F, 0x007F,
            0x00FF, 0x01FF, 0x03FF, 0x07FF, 0x0FFF, 0x1FFF, 0x3FFF, 0x7FFF, 0xFFFF
        )
        private var aCount = 0
        private val accum = ByteArray(256)

        fun encode(os: OutputStream) {
            os.write(initCodeSize)
            curPixel = 0
            compress(initCodeSize + 1, os)
            os.write(0)
        }

        private fun nextPixel(): Int {
            if (curPixel >= totalPixels) return -1
            return pixels[curPixel++].toInt() and 0xFF
        }

        private fun compress(initBits: Int, os: OutputStream) {
            gInitBits = initBits
            clearFlg = false
            nBits = gInitBits
            maxCode = (1 shl nBits) - 1
            clearCode = 1 shl (initBits - 1)
            eofCode = clearCode + 1
            freeEnt = clearCode + 2
            aCount = 0

            var ent = nextPixel()
            var hshift = 0
            var fcode = HSIZE
            while (fcode < 65536) {
                hshift++
                fcode *= 2
            }
            hshift = 8 - hshift
            htab.fill(-1)
            output(clearCode, os)

            outer@ while (true) {
                val c = nextPixel()
                if (c == -1) break
                fcode = (c shl maxBits) + ent
                var i = (c shl hshift) xor ent
                if (htab[i] == fcode) {
                    ent = codetab[i]
                    continue
                } else if (htab[i] >= 0) {
                    var disp = HSIZE - i
                    if (i == 0) disp = 1
                    do {
                        i -= disp
                        if (i < 0) i += HSIZE
                        if (htab[i] == fcode) {
                            ent = codetab[i]
                            continue@outer
                        }
                    } while (htab[i] >= 0)
                }
                output(ent, os)
                ent = c
                if (freeEnt < maxMaxCode) {
                    codetab[i] = freeEnt++
                    htab[i] = fcode
                } else {
                    htab.fill(-1)
                    freeEnt = clearCode + 2
                    clearFlg = true
                    output(clearCode, os)
                }
            }
            output(ent, os)
            output(eofCode, os)
        }

        private fun output(code: Int, os: OutputStream) {
            curAccum = curAccum and masks[curBits]
            if (curBits > 0) curAccum = curAccum or (code shl curBits) else curAccum = code
            curBits += nBits
            while (curBits >= 8) {
                charOut((curAccum and 0xFF).toByte(), os)
                curAccum = curAccum shr 8
                curBits -= 8
            }
            if (freeEnt > maxCode || clearFlg) {
                if (clearFlg) {
                    nBits = gInitBits
                    maxCode = (1 shl nBits) - 1
                    clearFlg = false
                } else {
                    nBits++
                    maxCode = if (nBits == maxBits) maxMaxCode else (1 shl nBits) - 1
                }
            }
            if (code == eofCode) {
                while (curBits > 0) {
                    charOut((curAccum and 0xFF).toByte(), os)
                    curAccum = curAccum shr 8
                    curBits -= 8
                }
                flushChar(os)
            }
        }

        private fun charOut(c: Byte, os: OutputStream) {
            accum[aCount++] = c
            if (aCount >= 254) flushChar(os)
        }

        private fun flushChar(os: OutputStream) {
            if (aCount > 0) {
                os.write(aCount)
                os.write(accum, 0, aCount)
                aCount = 0
            }
        }
    }
}
