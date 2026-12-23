package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

enum class EditorTool(val label: String) {
    BRUSH("Brush"),
    ERASER("Eraser"),
    FILL("Fill"),
    SHAPE("Shape"),
    TEXT("Text"),
    TRANSFORM("Move"),
    EYEDROPPER("Picker"),
    HAND("Pan")
}

enum class BrushStyle(val label: String) {
    PEN("Pen"),
    PENCIL("Pencil"),
    MARKER("Marker"),
    AIRBRUSH("Airbrush")
}

enum class ShapeKind(val label: String) {
    LINE("Line"),
    RECT("Rect"),
    OVAL("Oval")
}

object DrawingEngine {

    fun buildStrokePaint(
        colorArgb: Int,
        brushSize: Float,
        opacity: Float,
        brushStyle: BrushStyle,
        isEraser: Boolean
    ): Paint {
        val alphaInt = (opacity.coerceIn(0.05f, 1f) * 255f).roundToInt()
        return Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = when (brushStyle) {
                BrushStyle.MARKER -> Paint.Cap.SQUARE
                else -> Paint.Cap.ROUND
            }
            strokeWidth = when (brushStyle) {
                BrushStyle.MARKER -> brushSize * 1.6f
                BrushStyle.AIRBRUSH -> brushSize * 2.2f
                else -> brushSize
            }
            if (isEraser) {
                color = Color.TRANSPARENT
                alpha = 255
                xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            } else {
                color = colorArgb
                alpha = when (brushStyle) {
                    BrushStyle.PENCIL -> (alphaInt * 0.72f).roundToInt()
                    BrushStyle.MARKER -> (alphaInt * 0.58f).roundToInt()
                    else -> alphaInt
                }
            }
        }
    }

    fun stampAirbrush(
        canvas: Canvas,
        x: Float,
        y: Float,
        colorArgb: Int,
        radius: Float,
        opacity: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorArgb
            alpha = (opacity.coerceIn(0.05f, 1f) * 42f).roundToInt().coerceAtLeast(4)
            style = Paint.Style.FILL
        }
        val dots = (radius * 1.1f).roundToInt().coerceIn(8, 36)
        val rng = Random(System.nanoTime())
        repeat(dots) {
            val angle = rng.nextDouble() * Math.PI * 2.0
            val dist = Math.sqrt(rng.nextDouble()) * radius
            val px = x + (Math.cos(angle) * dist).toFloat()
            val py = y + (Math.sin(angle) * dist).toFloat()
            val dotR = (rng.nextFloat() * 1.6f + 0.6f)
            canvas.drawCircle(px, py, dotR, paint)
        }
    }

    fun drawShape(
        canvas: Canvas,
        kind: ShapeKind,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        colorArgb: Int,
        strokeWidth: Float,
        opacity: Float,
        filled: Boolean
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorArgb
            alpha = (opacity.coerceIn(0.05f, 1f) * 255f).roundToInt()
            this.strokeWidth = strokeWidth
            style = if (filled && kind != ShapeKind.LINE) Paint.Style.FILL else Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val left = min(startX, endX)
        val top = min(startY, endY)
        val right = max(startX, endX)
        val bottom = max(startY, endY)
        when (kind) {
            ShapeKind.LINE -> canvas.drawLine(startX, startY, endX, endY, paint)
            ShapeKind.RECT -> canvas.drawRoundRect(RectF(left, top, right, bottom), 6f, 6f, paint)
            ShapeKind.OVAL -> canvas.drawOval(RectF(left, top, right, bottom), paint)
        }
    }

    fun drawText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        colorArgb: Int,
        textSize: Float,
        opacity: Float
    ) {
        if (text.isBlank()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorArgb
            alpha = (opacity.coerceIn(0.05f, 1f) * 255f).roundToInt()
            this.textSize = textSize.coerceIn(16f, 220f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val lines = text.split("\n")
        val lineHeight = paint.fontSpacing
        lines.forEachIndexed { idx, line ->
            canvas.drawText(line, x, y + idx * lineHeight, paint)
        }
    }

    fun shiftBitmap(source: Bitmap, dx: Float, dy: Float): Bitmap {
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawBitmap(source, dx, dy, null)
        return result
    }

    /**
     * Fast scanline-assisted BFS flood fill directly on an ARGB_8888 mutable bitmap.
     */
    fun floodFill(bitmap: Bitmap, startX: Int, startY: Int, replacementColor: Int, tolerance: Int = 32): Boolean {
        val w = bitmap.width
        val h = bitmap.height
        if (startX !in 0 until w || startY !in 0 until h) return false

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val target = pixels[startY * w + startX]
        if (colorsClose(target, replacementColor, 4)) return false

        val visited = BooleanArray(w * h)
        val queue = ArrayDeque<Int>(1024)
        val startIdx = startY * w + startX
        queue.add(startIdx)
        visited[startIdx] = true

        var changed = false
        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            val x = idx % w
            val y = idx / w
            if (!colorsClose(pixels[idx], target, tolerance)) continue

            pixels[idx] = replacementColor
            changed = true

            if (x > 0) {
                val left = idx - 1
                if (!visited[left]) {
                    visited[left] = true
                    queue.add(left)
                }
            }
            if (x < w - 1) {
                val right = idx + 1
                if (!visited[right]) {
                    visited[right] = true
                    queue.add(right)
                }
            }
            if (y > 0) {
                val up = idx - w
                if (!visited[up]) {
                    visited[up] = true
                    queue.add(up)
                }
            }
            if (y < h - 1) {
                val down = idx + w
                if (!visited[down]) {
                    visited[down] = true
                    queue.add(down)
                }
            }
        }
        if (changed) {
            bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
        }
        return changed
    }

    private fun colorsClose(c1: Int, c2: Int, tolerance: Int): Boolean {
        val a1 = Color.alpha(c1)
        val a2 = Color.alpha(c2)
        if (a1 < 12 && a2 < 12) return true
        return abs(a1 - a2) <= tolerance &&
            abs(Color.red(c1) - Color.red(c2)) <= tolerance &&
            abs(Color.green(c1) - Color.green(c2)) <= tolerance &&
            abs(Color.blue(c1) - Color.blue(c2)) <= tolerance
    }

    fun compositeFrame(
        width: Int,
        height: Int,
        backgroundColorArgb: Int,
        transparentBg: Boolean,
        layerBitmaps: List<Pair<Bitmap, Float>>,
        flattenBackgroundForExport: Boolean = false
    ): Bitmap {
        val out = Bitmap.createBitmap(width.coerceAtLeast(16), height.coerceAtLeast(16), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        if (!transparentBg || flattenBackgroundForExport) {
            canvas.drawColor(if (transparentBg) Color.WHITE else backgroundColorArgb)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val destRect = Rect(0, 0, out.width, out.height)
        for ((bmp, opacity) in layerBitmaps) {
            paint.alpha = (opacity.coerceIn(0f, 1f) * 255f).roundToInt()
            canvas.drawBitmap(bmp, null, destRect, paint)
        }
        return out
    }

    fun drawTintedBitmap(canvas: Canvas, bitmap: Bitmap, tintColor: Int, alpha: Float, dest: RectF) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.alpha = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
            colorFilter = PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_IN)
        }
        canvas.drawBitmap(bitmap, null, dest, paint)
    }

    fun smoothQuadPath(points: List<Pair<Float, Float>>): Path {
        val path = Path()
        if (points.isEmpty()) return path
        path.moveTo(points[0].first, points[0].second)
        if (points.size == 1) {
            path.lineTo(points[0].first + 0.1f, points[0].second + 0.1f)
            return path
        }
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            val midX = (prev.first + curr.first) / 2f
            val midY = (prev.second + curr.second) / 2f
            path.quadTo(prev.first, prev.second, midX, midY)
        }
        val last = points.last()
        path.lineTo(last.first, last.second)
        return path
    }
}
