package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.ocr.NormalizedCropRect
import com.example.data.protocol.CryptoEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun appName_matchesNexvora() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("NEXVORA", context.getString(R.string.app_name))
    }

    @Test
    fun cryptoEngine_encryptsAndDecryptsUnicodePayload() {
        val key = CryptoEngine.generateKeyBase64()
        val message = "Dear Sir, ನಮಸ್ಕಾರ! नमस्ते।"
        val encrypted = CryptoEngine.encrypt(message, key)

        assertNotEquals(message, encrypted.ciphertextBase64)
        val decrypted = CryptoEngine.decrypt(encrypted.nonceBase64, encrypted.ciphertextBase64, key)
        assertEquals(message, decrypted)
    }

    @Test
    fun bottomNavigation_switchesBetweenAllSixScreens() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_scan_qr_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("home_scan_lan_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("home_manual_pair_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("home_list").performScrollToNode(hasTestTag("quick_keyboard_card"))
        composeRule.onNodeWithTag("quick_keyboard_card").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_voice_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_list").performScrollToNode(hasTestTag("quick_scanner_card"))
        composeRule.onNodeWithTag("quick_scanner_card").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_pc_control_card").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_keyboard").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("keyboard_text_input").performScrollTo().performTextInput("Hello Notepad")
        composeRule.onNodeWithTag("keyboard_delivery_status").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("keyboard_send_button").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("nav_voice").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("voice_mic_button").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("nav_scanner").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("scanner_camera_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("scanner_gallery_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("scanner_pdf_button").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("nav_history").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_title").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_title").assertIsDisplayed()
    }

    @Test
    fun normalizedCropRect_clampsAndConvertsToPixels() {
        assertTrue(NormalizedCropRect().isFullImage())

        val partial = NormalizedCropRect(left = 0.25f, top = 0.1f, right = 0.75f, bottom = 0.6f)
        assertFalse(partial.isFullImage())
        val bounds = partial.toPixelBounds(bitmapWidth = 1000, bitmapHeight = 2000)
        assertEquals(250, bounds.x)
        assertEquals(200, bounds.y)
        assertEquals(500, bounds.width)
        assertEquals(1000, bounds.height)

        val invalid = NormalizedCropRect(left = 0.99f, top = 0.99f, right = 0.1f, bottom = 0.2f).clamped()
        assertEquals(0.08f, invalid.width, 1e-4f)
        assertEquals(0.08f, invalid.height, 1e-4f)
        assertTrue(invalid.right <= 1f && invalid.bottom <= 1f)
    }
}
