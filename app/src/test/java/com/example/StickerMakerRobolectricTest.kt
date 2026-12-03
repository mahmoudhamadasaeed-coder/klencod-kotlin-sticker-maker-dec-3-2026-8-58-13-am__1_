package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.sticker.AnimatedWebpMuxer
import com.example.whatsapp.WhatsAppIntegrationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StickerMakerRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun animatedWebpMuxerBuildsValidContainerAndExtractsVp8Chunks() {
        val vp8Payload = byteArrayOf(1, 2, 3, 4, 5)
        val riffPayloadSize = 4 + 8 + vp8Payload.size + 1
        val fakeSingleWebp = ByteArrayOutputStream().apply {
            write("RIFF".toByteArray(Charsets.US_ASCII))
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(riffPayloadSize).array())
            write("WEBP".toByteArray(Charsets.US_ASCII))
            write("VP8 ".toByteArray(Charsets.US_ASCII))
            write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(vp8Payload.size).array())
            write(vp8Payload)
            write(0)
        }.toByteArray()

        val extracted = AnimatedWebpMuxer.extractBitstreamChunks(fakeSingleWebp)
        assertEquals("VP8 ", String(extracted, 0, 4, Charsets.US_ASCII))
        assertEquals(8 + vp8Payload.size + 1, extracted.size)

        val frame1 = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.parseColor("#2EAD9C"))
        }
        val frame2 = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
        }
        val animatedBytes = AnimatedWebpMuxer.encodeAnimatedWebp(listOf(frame1, frame2), 120)
        assertTrue(animatedBytes.size <= 500 * 1024)
        assertEquals("RIFF", String(animatedBytes, 0, 4, Charsets.US_ASCII))
        assertEquals("WEBP", String(animatedBytes, 8, 4, Charsets.US_ASCII))
        assertEquals("VP8X", String(animatedBytes, 12, 4, Charsets.US_ASCII))
        val textContent = String(animatedBytes, Charsets.ISO_8859_1)
        assertTrue(textContent.contains("ANIM"))
        assertTrue(textContent.contains("ANMF"))
    }

    @Test
    fun whatsappHelperDoesNotFallbackToWebWhenUninstalled() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (intent, pkg) = WhatsAppIntegrationHelper.createAddStickerPackIntent(
            context = context,
            packId = "pack_test",
            packName = "Test"
        )
        assertNull(intent)
        assertNull(pkg)
    }

    @Test
    fun homeScreenDisplaysAllCoreFeaturesAndThemeSwitcher() {
        composeRule.setContent {
            StickerMakerApp()
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("add_to_whatsapp_button").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("theme_mode_SYSTEM").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_mode_LIGHT").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_mode_DARK").assertIsDisplayed()

        composeRule.onNodeWithTag("studio_lazy_list")
            .performScrollToNode(hasTestTag("create_static_sticker_button"))
        composeRule.onNodeWithTag("create_static_sticker_button").assertIsDisplayed()
        composeRule.onNodeWithTag("create_animated_sticker_button").assertIsDisplayed()
        composeRule.onNodeWithTag("create_video_sticker_button").assertIsDisplayed()

        composeRule.onNodeWithTag("studio_lazy_list")
            .performScrollToNode(hasTestTag("message_developer_button"))
        composeRule.onNodeWithTag("message_developer_button").assertIsDisplayed()

        composeRule.onNodeWithTag("studio_lazy_list")
            .performScrollToNode(hasTestTag("developer_message_input"))
        composeRule.onNodeWithTag("developer_message_input").assertIsDisplayed()

        composeRule.onNodeWithTag("studio_lazy_list")
            .performScrollToNode(hasTestTag("theme_mode_DARK"))
        composeRule.onNodeWithTag("theme_mode_DARK").performClick()

        // Navigate to Developer chat tab and send an in-app message
        composeRule.onNodeWithTag("nav_item_DEVELOPER").performClick()
        composeRule.onNodeWithTag("chat_message_input").performTextInput("مرحباً، تطبيق رائع!")
        composeRule.onNodeWithTag("chat_send_in_app_button").performClick()
    }
}
