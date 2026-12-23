package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.MultiProviderAiClient
import com.example.data.db.FlipaclipDatabase
import com.example.data.model.ChatMessageEntity
import com.example.data.model.ChatThreadEntity
import com.example.data.model.FrameEntity
import com.example.data.model.LayerEntity
import com.example.data.model.ProjectEntity
import com.example.engine.DrawingEngine
import com.example.engine.GifEncoder
import com.example.engine.TemplateGenerator
import kotlinx.coroutines.test.runTest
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

    @Test
    fun `updating chat thread meta preserves all chat messages`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FlipaclipDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val chatDao = db.chatDao()
            val thread = ChatThreadEntity(
                id = "t1",
                title = "New Chat",
                providerId = "openrouter",
                modelId = "openrouter/free"
            )
            chatDao.insertThread(thread)
            chatDao.upsertMessage(ChatMessageEntity(id = "m1", threadId = "t1", role = "user", content = "Hello"))
            chatDao.updateThreadMeta("t1", "Hello", System.currentTimeMillis())
            chatDao.upsertMessage(ChatMessageEntity(id = "m2", threadId = "t1", role = "assistant", content = "Hi animator!"))
            chatDao.updateThreadMeta("t1", "Hello", System.currentTimeMillis() + 10)

            val saved = chatDao.getMessages("t1")
            assertEquals("Expected both user and assistant messages to remain intact", 2, saved.size)
            assertEquals(listOf("user", "assistant"), saved.map { it.role })
        } finally {
            db.close()
        }
    }

    @Test
    fun `updating frame order hold and thumbnail preserves all layers`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FlipaclipDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            db.projectDao().upsert(
                ProjectEntity(
                    id = "p1",
                    title = "Test",
                    width = 320,
                    height = 240,
                    aspectRatioLabel = "4:3",
                    fps = 12,
                    backgroundColorArgb = 0xFFFFFFFFL,
                    transparentBg = false,
                    highQuality = true
                )
            )
            db.frameDao().insert(FrameEntity(id = "f1", projectId = "p1", orderIndex = 0))
            db.layerDao().upsert(
                LayerEntity(
                    id = "l1",
                    frameId = "f1",
                    projectId = "p1",
                    name = "Layer 1",
                    orderIndex = 0,
                    bitmapPath = "/tmp/l1.png"
                )
            )
            db.frameDao().updateOrder("f1", 1)
            db.frameDao().updateHold("f1", 3)
            db.frameDao().updateThumbnail("f1", "/tmp/thumb1.png")

            val layers = db.layerDao().getByFrame("f1")
            assertEquals("Expected layer to survive frame updates", 1, layers.size)
            assertEquals("l1", layers.first().id)
        } finally {
            db.close()
        }
    }
}
