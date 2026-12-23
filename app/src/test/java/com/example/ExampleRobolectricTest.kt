package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.ai.MultiProviderAiClient
import com.example.data.db.FlipaclipDatabase
import com.example.engine.DrawingEngine
import com.example.engine.GifEncoder
import com.example.engine.TemplateGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches Flipaclip AI`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Flipaclip AI", appName)
    }

    @Test
    fun `gif89a encoder self test passes`() {
        assertTrue("Expected GIF89a self-test to emit valid GIF bytes", GifEncoder.selfTest())
    }

    @Test
    fun `template generator produces real multi-frame layers`() {
        val tpl = TemplateGenerator.ALL_TEMPLATES.first { it.id == "bouncing_ball" }
        val frames = TemplateGenerator.renderTemplateFrames(tpl)
        assertEquals(8, frames.size)
        assertTrue(frames.first().second.width == tpl.width)
        frames.forEach { (bg, fg) ->
            bg.recycle()
            fg.recycle()
        }
    }

    @Test
    fun `flood fill actually updates bitmap pixels`() {
        val bmp = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
        }
        val changed = DrawingEngine.floodFill(bmp, 16, 16, Color.CYAN)
        assertTrue("Expected flood fill to repaint connected region", changed)
        assertEquals(Color.CYAN, bmp.getPixel(0, 0))
        assertEquals(Color.CYAN, bmp.getPixel(31, 31))
        bmp.recycle()
    }

    @Test
    fun `default providers include all requested AI services`() {
        val ids = FlipaclipDatabase.DEFAULT_PROVIDERS.map { it.id }.toSet()
        listOf("opencode", "openrouter", "deepseek", "claude", "gemini", "grok", "openai", "custom").forEach { required ->
            assertTrue("Missing provider preset: $required", required in ids)
        }
    }

    @Test
    fun `sanitizeApiKey strips invisible bidi marks and whitespace`() {
        val dirty = "\u200E\uFEFF sk-or-v1-\u200Babc_123\u200F\n\t "
        assertEquals("sk-or-v1-abc_123", MultiProviderAiClient.sanitizeApiKey(dirty))
    }
}
