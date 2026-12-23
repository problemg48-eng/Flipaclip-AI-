package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class AnimationTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val aspectRatioLabel: String,
    val width: Int,
    val height: Int,
    val fps: Int,
    val frameCount: Int,
    val backgroundColorArgb: Long
)

object TemplateGenerator {
    val ALL_TEMPLATES = listOf(
        AnimationTemplate(
            id = "bouncing_ball",
            title = "Bouncing Ball Study",
            subtitle = "8 frames • Squash & stretch physics",
            aspectRatioLabel = "16:9",
            width = 960,
            height = 540,
            fps = 12,
            frameCount = 8,
            backgroundColorArgb = 0xFFFFFFFFL
        ),
        AnimationTemplate(
            id = "blinking_cat",
            title = "Blinking Cat Loop",
            subtitle = "6 frames • Cute line art & heart pulse",
            aspectRatioLabel = "1:1",
            width = 720,
            height = 720,
            fps = 8,
            frameCount = 6,
            backgroundColorArgb = 0xFFFFFFFFL
        ),
        AnimationTemplate(
            id = "walk_cycle",
            title = "Stick Walk Cycle",
            subtitle = "8 frames • Classic run/walk keyframes",
            aspectRatioLabel = "16:9",
            width = 960,
            height = 540,
            fps = 12,
            frameCount = 8,
            backgroundColorArgb = 0xFFF8FAFFL
        ),
        AnimationTemplate(
            id = "night_parallax",
            title = "Night Sky Parallax",
            subtitle = "6 frames • Glowing hills & drifting moon",
            aspectRatioLabel = "9:16",
            width = 540,
            height = 960,
            fps = 10,
            frameCount = 6,
            backgroundColorArgb = 0xFF0A1228L
        ),
        AnimationTemplate(
            id = "blank_cinema",
            title = "Blank Cinema 16:9",
            subtitle = "1 frame • Clean wide canvas",
            aspectRatioLabel = "16:9",
            width = 1280,
            height = 720,
            fps = 12,
            frameCount = 1,
            backgroundColorArgb = 0xFFFFFFFFL
        )
    )

    fun renderTemplateFrames(template: AnimationTemplate): List<Pair<Bitmap, Bitmap>> {
        // Returns list of (BackgroundLayerBitmap, ForegroundArtLayerBitmap)
        return (0 until template.frameCount).map { idx ->
            val bg = Bitmap.createBitmap(template.width, template.height, Bitmap.Config.ARGB_8888)
            val fg = Bitmap.createBitmap(template.width, template.height, Bitmap.Config.ARGB_8888)
            val bgCanvas = Canvas(bg)
            val fgCanvas = Canvas(fg)
            when (template.id) {
                "bouncing_ball" -> drawBouncingBall(bgCanvas, fgCanvas, template.width, template.height, idx, template.frameCount)
                "blinking_cat" -> drawBlinkingCat(bgCanvas, fgCanvas, template.width, template.height, idx)
                "walk_cycle" -> drawWalkCycle(bgCanvas, fgCanvas, template.width, template.height, idx, template.frameCount)
                "night_parallax" -> drawNightParallax(bgCanvas, fgCanvas, template.width, template.height, idx, template.frameCount)
                else -> Unit
            }
            bg to fg
        }
    }

    private fun drawBouncingBall(bg: Canvas, fg: Canvas, w: Int, h: Int, idx: Int, total: Int) {
        val groundY = h * 0.80f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 4f
        }
        bg.drawLine(w * 0.08f, groundY, w * 0.92f, groundY, linePaint)

        val t = idx.toFloat() / total.toFloat()
        val bounce = kotlin.math.abs(sin(t * PI.toFloat()))
        val cx = w * (0.18f + 0.64f * t)
        val topY = h * 0.22f
        val r = h * 0.11f
        val cy = groundY - r - bounce * (groundY - topY - r)

        val squash = if (bounce < 0.16f) 1.24f else if (bounce > 0.85f) 0.96f else 0.90f
        val stretch = 1f / squash

        // Ground shadow
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(((1f - bounce * 0.65f) * 70).toInt(), 15, 23, 42)
        }
        val shadowW = r * (0.95f - bounce * 0.3f) * squash
        bg.drawOval(RectF(cx - shadowW, groundY - 8f, cx + shadowW, groundY + 12f), shadowPaint)

        // Ball with cyan-purple gradient
        val ballPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx - r, cy - r, cx + r, cy + r,
                Color.parseColor("#22D3EE"), Color.parseColor("#6366F1"),
                Shader.TileMode.CLAMP
            )
        }
        val oval = RectF(cx - r * squash, cy - r * stretch, cx + r * squash, cy + r * stretch)
        fg.drawOval(oval, ballPaint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        fg.drawOval(oval, strokePaint)

        val shinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 255, 255, 255)
        }
        fg.drawOval(RectF(cx - r * 0.45f, cy - r * 0.58f, cx - r * 0.08f, cy - r * 0.25f), shinePaint)
    }

    private fun drawBlinkingCat(bg: Canvas, fg: Canvas, w: Int, h: Int, idx: Int) {
        val cx = w / 2f
        val cy = h * 0.56f
        val s = w * 0.0014f

        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            style = Paint.Style.STROKE
            strokeWidth = 10f * s
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val softBlush = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FDA4AF")
            alpha = 150
        }

        // Subtle bob
        val bob = sin(idx * PI.toFloat() / 3f) * 8f * s

        // Cat body
        fg.drawOval(RectF(cx - 190 * s, cy - 20 * s + bob, cx + 190 * s, cy + 200 * s + bob), ink)
        // Head
        fg.drawOval(RectF(cx - 140 * s, cy - 190 * s + bob, cx + 140 * s, cy + 60 * s + bob), ink)
        // Ears
        val leftEar = Path().apply {
            moveTo(cx - 108 * s, cy - 145 * s + bob)
            lineTo(cx - 138 * s, cy - 265 * s + bob)
            lineTo(cx - 42 * s, cy - 185 * s + bob)
        }
        val rightEar = Path().apply {
            moveTo(cx + 108 * s, cy - 145 * s + bob)
            lineTo(cx + 138 * s, cy - 265 * s + bob)
            lineTo(cx + 42 * s, cy - 185 * s + bob)
        }
        fg.drawPath(leftEar, ink)
        fg.drawPath(rightEar, ink)

        // Blush
        fg.drawOval(RectF(cx - 102 * s, cy - 58 * s + bob, cx - 54 * s, cy - 30 * s + bob), softBlush)
        fg.drawOval(RectF(cx + 54 * s, cy - 58 * s + bob, cx + 102 * s, cy - 30 * s + bob), softBlush)

        // Eyes (blink on frame 3)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#111827") }
        if (idx == 3 || idx == 4) {
            fg.drawLine(cx - 72 * s, cy - 82 * s + bob, cx - 34 * s, cy - 82 * s + bob, ink)
            fg.drawLine(cx + 34 * s, cy - 82 * s + bob, cx + 72 * s, cy - 82 * s + bob, ink)
        } else {
            fg.drawCircle(cx - 52 * s, cy - 82 * s + bob, 14 * s, dotPaint)
            fg.drawCircle(cx + 52 * s, cy - 82 * s + bob, 14 * s, dotPaint)
        }

        // Mouth 'w'
        val mouth = Path().apply {
            moveTo(cx - 24 * s, cy - 42 * s + bob)
            quadTo(cx - 12 * s, cy - 24 * s + bob, cx, cy - 42 * s + bob)
            quadTo(cx + 12 * s, cy - 24 * s + bob, cx + 24 * s, cy - 42 * s + bob)
        }
        fg.drawPath(mouth, ink)

        // Whiskers
        fg.drawLine(cx - 100 * s, cy - 66 * s + bob, cx - 175 * s, cy - 78 * s + bob, ink)
        fg.drawLine(cx - 100 * s, cy - 44 * s + bob, cx - 172 * s, cy - 34 * s + bob, ink)
        fg.drawLine(cx + 100 * s, cy - 66 * s + bob, cx + 175 * s, cy - 78 * s + bob, ink)
        fg.drawLine(cx + 100 * s, cy - 44 * s + bob, cx + 172 * s, cy - 34 * s + bob, ink)

        // Floating pulsing heart
        val heartScale = 1f + 0.16f * sin(idx * PI.toFloat() / 3f)
        val hx = cx + 175 * s
        val hy = cy - 175 * s - idx * 6f * s
        val heartPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F43F5E") }
        val hs = 28 * s * heartScale
        val heart = Path().apply {
            moveTo(hx, hy + hs * 0.7f)
            cubicTo(hx - hs * 1.4f, hy - hs * 0.1f, hx - hs * 0.7f, hy - hs * 1.2f, hx, hy - hs * 0.3f)
            cubicTo(hx + hs * 0.7f, hy - hs * 1.2f, hx + hs * 1.4f, hy - hs * 0.1f, hx, hy + hs * 0.7f)
        }
        bg.drawPath(heart, heartPaint)
    }

    private fun drawWalkCycle(bg: Canvas, fg: Canvas, w: Int, h: Int, idx: Int, total: Int) {
        val groundY = h * 0.82f
        val floorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            strokeWidth = 4f
        }
        bg.drawLine(w * 0.05f, groundY, w * 0.95f, groundY, floorPaint)

        val phase = (idx.toFloat() / total.toFloat()) * 2f * PI.toFloat()
        val cx = w * 0.5f
        val bob = -kotlin.math.abs(sin(phase)) * 18f
        val headY = h * 0.32f + bob
        val shoulderY = headY + 62f
        val hipY = shoulderY + 110f

        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            style = Paint.Style.STROKE
            strokeWidth = 10f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2563EB")
            style = Paint.Style.STROKE
            strokeWidth = 10f
            strokeCap = Paint.Cap.ROUND
        }

        // Head
        fg.drawCircle(cx, headY, 38f, ink)
        // Torso
        fg.drawLine(cx, headY + 38f, cx, hipY, ink)

        // Arms swinging
        val armSwing = sin(phase) * 0.75f
        drawLimb(fg, cx, shoulderY, 55f, 52f, armSwing, armSwing - 0.5f, accent)
        drawLimb(fg, cx, shoulderY, 55f, 52f, -armSwing, -armSwing - 0.5f, ink)

        // Legs walking
        val legSwing = sin(phase) * 0.7f
        drawLimb(fg, cx, hipY, 72f, 68f, legSwing, legSwing + 0.3f, ink)
        drawLimb(fg, cx, hipY, 72f, 68f, -legSwing, -legSwing + 0.3f, accent)
    }

    private fun drawLimb(
        canvas: Canvas,
        sx: Float,
        sy: Float,
        len1: Float,
        len2: Float,
        angle1: Float,
        angle2: Float,
        paint: Paint
    ) {
        val jx = sx + sin(angle1) * len1
        val jy = sy + cos(angle1) * len1
        val ex = jx + sin(angle2) * len2
        val ey = jy + cos(angle2) * len2
        canvas.drawLine(sx, sy, jx, jy, paint)
        canvas.drawLine(jx, jy, ex, ey, paint)
    }

    private fun drawNightParallax(bg: Canvas, fg: Canvas, w: Int, h: Int, idx: Int, total: Int) {
        val skyPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                Color.parseColor("#070A1E"), Color.parseColor("#1E1B4B"),
                Shader.TileMode.CLAMP
            )
        }
        bg.drawRect(0f, 0f, w.toFloat(), h.toFloat(), skyPaint)

        // Moon glow
        val moonX = w * (0.28f + idx * 0.04f)
        val moonY = h * 0.24f
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(40, 34, 211, 238) }
        bg.drawCircle(moonX, moonY, 108f, glow)
        val moon = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E0F2FE") }
        bg.drawCircle(moonX, moonY, 54f, moon)

        // Twinkling stars
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        repeat(16) { i ->
            val sx = ((i * 97 + 41) % w).toFloat()
            val sy = ((i * 73 + 29) % (h / 2)).toFloat()
            val twinkle = 2f + 2.5f * kotlin.math.abs(sin((idx + i) * 0.9f))
            starPaint.alpha = (110 + 145 * kotlin.math.abs(sin((idx + i) * 1.1f))).toInt()
            bg.drawCircle(sx, sy, twinkle, starPaint)
        }

        // Far hills (parallax drift)
        val shift = (idx.toFloat() / total.toFloat()) * w * 0.16f
        val farHill = Path().apply {
            moveTo(-w * 0.2f - shift, h.toFloat())
            lineTo(-w * 0.2f - shift, h * 0.66f)
            quadTo(w * 0.2f - shift, h * 0.50f, w * 0.55f - shift, h * 0.64f)
            quadTo(w * 0.9f - shift, h * 0.52f, w * 1.3f - shift, h * 0.66f)
            lineTo(w * 1.3f - shift, h.toFloat())
            close()
        }
        fg.drawPath(farHill, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1D4ED8") })

        // Near hill
        val nearShift = shift * 1.8f
        val nearHill = Path().apply {
            moveTo(-w * 0.3f - nearShift, h.toFloat())
            lineTo(-w * 0.3f - nearShift, h * 0.78f)
            quadTo(w * 0.3f - nearShift, h * 0.66f, w * 0.8f - nearShift, h * 0.78f)
            quadTo(w * 1.1f - nearShift, h * 0.72f, w * 1.4f - nearShift, h * 0.80f)
            lineTo(w * 1.4f - nearShift, h.toFloat())
            close()
        }
        fg.drawPath(nearHill, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") })
    }
}
