package com.example

import com.example.data.local.TransportMode
import com.example.data.network.ActiveTransport
import com.example.data.network.LanDiscoveryService
import com.example.data.network.PcConnectionManager
import com.example.data.protocol.LanBeacon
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

    @Test
    fun mergeLanUrls_prependsFreshUrlsDeduplicatesAndCapsAtEight() {
        val fresh = listOf(
            "  ws://192.168.43.10:49215/ws  ",
            "",
            "ws://192.168.1.2:49215/ws",
            "ws://192.168.43.10:49215/ws"
        )
        val existing = (1..9).map { "ws://192.168.1.$it:49215/ws" } + "   "

        val merged = PcConnectionManager.mergeLanUrls(fresh, existing)
        assertEquals(8, merged.size)
        assertEquals("ws://192.168.43.10:49215/ws", merged[0])
        assertEquals("ws://192.168.1.2:49215/ws", merged[1])
        assertEquals(merged.distinct().size, merged.size)
        assertTrue(merged.none { it.isBlank() })
    }

    @Test
    fun lanBeacon_deserializesLegacyAndNewJson() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val legacyJson = """{"pcId":"pc-old","pcName":"OldPC","wsUrl":"ws://192.168.1.5:49215/ws","port":49215}"""
        val legacyDecoded = json.decodeFromString<LanBeacon>(legacyJson)
        assertEquals("pc-old", legacyDecoded.pcId)
        assertEquals(emptyList<String>(), legacyDecoded.lanUrls)

        val modern = LanBeacon(
            pcId = "pc-new",
            pcName = "Workstation",
            wsUrl = "ws://192.168.43.5:49215/ws",
            port = 49215,
            requiresPairing = true,
            lanUrls = listOf("ws://192.168.43.5:49215/ws", "ws://192.168.1.5:49215/ws")
        )
        val encoded = json.encodeToString(modern)
        val decoded = json.decodeFromString<LanBeacon>(encoded)
        assertEquals(modern, decoded)
    }

    @Test
    fun extractUrls_combinesLanUrlsAndWsUrlWithoutDuplicates() {
        val beacon = LanBeacon(
            pcId = "pc-1",
            pcName = "HomePC",
            wsUrl = " ws://192.168.1.20:49215/ws ",
            port = 49215,
            lanUrls = listOf(
                "ws://192.168.43.12:49215/ws",
                "ws://192.168.1.20:49215/ws",
                ""
            )
        )
        assertEquals(
            listOf("ws://192.168.43.12:49215/ws", "ws://192.168.1.20:49215/ws"),
            LanDiscoveryService.extractUrls(beacon)
        )
    }

    @Test
    fun hasNewCandidateUrls_detectsOnlyTrulyNewEndpoints() {
        val prev = listOf("ws://192.168.1.10:49215/ws", "ws://192.168.43.5:49215/ws")
        assertEquals(
            false,
            PcConnectionManager.hasNewCandidateUrls(
                prev,
                listOf(" ws://192.168.43.5:49215/ws ", "ws://192.168.1.10:49215/ws")
            )
        )
        assertEquals(
            true,
            PcConnectionManager.hasNewCandidateUrls(
                prev,
                listOf("ws://192.168.1.99:49215/ws", "ws://192.168.1.10:49215/ws")
            )
        )
    }

    @Test
    fun formatConnectionError_explainsCommonLanFailures() {
        val refused = PcConnectionManager.formatConnectionError(
            "ws://192.168.1.50:49215/ws",
            "Failed to connect to /192.168.1.50:49215: ECONNREFUSED"
        )
        assertTrue(refused.contains("192.168.1.50:49215"))
        assertTrue(refused.contains("49215"))

        val timeout = PcConnectionManager.formatConnectionError(
            "ws://192.168.43.2:49215/ws",
            "connect timed out"
        )
        assertTrue(timeout.contains("Timed out"))
        assertTrue(timeout.contains("192.168.43.2:49215"))
    }

    @Test
    fun normalizeRelayUrl_convertsSchemesAndAppendsWsPath() {
        assertEquals("", PcConnectionManager.normalizeRelayUrl("   "))
        assertEquals(
            "wss://nexvora-relay.onrender.com/ws",
            PcConnectionManager.normalizeRelayUrl("https://nexvora-relay.onrender.com")
        )
        assertEquals(
            "wss://nexvora-relay.onrender.com/ws",
            PcConnectionManager.normalizeRelayUrl("nexvora-relay.onrender.com/")
        )
        assertEquals(
            "ws://192.168.1.5:8080/ws",
            PcConnectionManager.normalizeRelayUrl("http://192.168.1.5:8080/ws")
        )
    }

    @Test
    fun buildCandidateUrls_prioritizesRelayWhenOffWifi() {
        val pairing = PairingPayload(
            pcId = "pc-9",
            pcName = "OfficeDesktop",
            lanUrls = listOf("ws://192.168.1.50:49215/ws"),
            relayUrl = "https://relay.example.com",
            roomId = "room9",
            token = "secret",
            encKey = "key"
        )
        val relayFirst = PcConnectionManager.buildCandidateUrls(
            pairing = pairing,
            mode = TransportMode.AUTO,
            customRelayUrl = "",
            preferRelayFirst = true
        )
        assertEquals(2, relayFirst.size)
        assertEquals(ActiveTransport.INTERNET_RELAY, relayFirst[0].second)
        assertEquals("wss://relay.example.com/ws", relayFirst[0].first)
        assertEquals(ActiveTransport.LAN_DIRECT, relayFirst[1].second)

        assertTrue(PcConnectionManager.shouldPreferRelay(TransportMode.AUTO, null))
        assertTrue(PcConnectionManager.shouldPreferRelay(TransportMode.RELAY_ONLY, null))
        assertEquals(false, PcConnectionManager.shouldPreferRelay(TransportMode.LAN_ONLY, null))
    }
}
