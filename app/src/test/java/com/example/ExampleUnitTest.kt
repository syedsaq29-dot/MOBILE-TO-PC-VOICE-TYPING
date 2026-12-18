package com.example

import com.example.data.local.TransportMode
import com.example.data.network.ActiveTransport
import com.example.data.network.PcConnectionManager
import com.example.data.protocol.PairingPayload
import com.example.ui.viewmodel.Phone2PcViewModel
import com.example.ui.viewmodel.TextFormatStyle
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun computeTextDiff_appendingCharacters_returnsZeroBackspaces() {
        val diff = PcConnectionManager.computeTextDiff("Hello", "Hello World")
        assertEquals(0, diff.backspaceCount)
        assertEquals(" World", diff.insertText)
    }

    @Test
    fun computeTextDiff_deletingCharacters_returnsBackspaceCount() {
        val diff = PcConnectionManager.computeTextDiff("Hello World", "Hello")
        assertEquals(6, diff.backspaceCount)
        assertEquals("", diff.insertText)
    }

    @Test
    fun computeTextDiff_midReplacement_returnsExactDelta() {
        val diff = PcConnectionManager.computeTextDiff("Dear Sir", "Dear Madam")
        assertEquals(3, diff.backspaceCount)
        assertEquals("Madam", diff.insertText)
    }

    @Test
    fun buildCandidateUrls_respectsTransportMode() {
        val pairing = PairingPayload(
            pcId = "pc-1",
            pcName = "Office-PC",
            lanUrls = listOf("ws://192.168.1.50:49215/ws"),
            relayUrl = "wss://relay.example.com/ws",
            roomId = "room123",
            token = "secret",
            encKey = "key"
        )

        val autoUrls = PcConnectionManager.buildCandidateUrls(pairing, TransportMode.AUTO, "")
        assertEquals(2, autoUrls.size)
        assertEquals(ActiveTransport.LAN_DIRECT, autoUrls[0].second)
        assertEquals(ActiveTransport.INTERNET_RELAY, autoUrls[1].second)

        val lanOnly = PcConnectionManager.buildCandidateUrls(pairing, TransportMode.LAN_ONLY, "")
        assertEquals(1, lanOnly.size)
        assertEquals(ActiveTransport.LAN_DIRECT, lanOnly[0].second)

        val relayOnly = PcConnectionManager.buildCandidateUrls(
            pairing,
            TransportMode.RELAY_ONLY,
            "wss://custom.relay.net/ws"
        )
        assertEquals(1, relayOnly.size)
        assertEquals("wss://custom.relay.net/ws", relayOnly[0].first)
        assertEquals(ActiveTransport.INTERNET_RELAY, relayOnly[0].second)
    }

    @Test
    fun applyTextFormat_formatsCorrectly() {
        assertEquals("Hello World", Phone2PcViewModel.applyTextFormat("  hello world  ", TextFormatStyle.TITLE_CASE))
        assertEquals("• First\n• Second", Phone2PcViewModel.applyTextFormat("First\n\nSecond", TextFormatStyle.BULLET_LINES))
        assertEquals("LINE 1", Phone2PcViewModel.applyTextFormat("line 1", TextFormatStyle.UPPERCASE))
    }

    @Test
    fun pairingPayload_roundTripsJson() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val original = PairingPayload(
            pcId = "pc-42",
            pcName = "HomeDesktop",
            lanUrls = listOf("ws://192.168.0.12:49215/ws"),
            relayUrl = "wss://relay.test/ws",
            roomId = "abc123",
            token = "tok_999",
            encKey = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
        )
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<PairingPayload>(encoded)
        assertEquals(original, decoded)
        assertTrue(encoded.contains("\"lanUrls\""))
    }
}
