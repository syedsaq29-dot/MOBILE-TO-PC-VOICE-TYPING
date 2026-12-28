package com.example.data.protocol

import kotlinx.serialization.Serializable

@Serializable
data class PairingPayload(
    val v: Int = 1,
    val pcId: String,
    val pcName: String,
    val lanUrls: List<String> = emptyList(),
    val relayUrl: String? = null,
    val roomId: String? = null,
    val token: String,
    val encKey: String
)

@Serializable
data class WireEnvelope(
    val v: Int = 1,
    val type: String,
    val roomId: String? = null,
    val role: String? = null,
    val deviceId: String? = null,
    val deviceName: String? = null,
    val token: String? = null,
    val nonce: String? = null,
    val ciphertext: String? = null,
    val reason: String? = null
)

@Serializable
data class InnerMessage(
    val id: String,
    val seq: Long,
    val msgType: String,
    val text: String? = null,
    val source: String? = null,
    val appendNewline: Boolean = false,
    val useClipboardPaste: Boolean = false,
    val backspaceCount: Int = 0,
    val insertText: String? = null,
    val key: String? = null,
    val repeat: Int = 1,
    val transferId: String? = null,
    val chunkIndex: Int = 0,
    val totalChunks: Int = 1,
    val timestampMs: Long = System.currentTimeMillis(),
    val status: String? = null,
    val errorMessage: String? = null,
    val paused: Boolean? = null,
    val activeWindowTitle: String? = null,
    val liveTypingEnabled: Boolean? = null,
    val relayUrl: String? = null,
    val roomId: String? = null
)

@Serializable
data class LanBeacon(
    val pcId: String,
    val pcName: String,
    val wsUrl: String,
    val port: Int,
    val requiresPairing: Boolean = true,
    val lanUrls: List<String> = emptyList()
)

object ProtocolKeys {
    const val ENTER = "ENTER"
    const val BACKSPACE = "BACKSPACE"
    const val TAB = "TAB"
    const val SPACE = "SPACE"
    const val SELECT_ALL = "SELECT_ALL"
    const val CLEAR_ALL = "CLEAR_ALL"
    const val UNDO = "UNDO"
    const val COPY = "COPY"
    const val PASTE = "PASTE"
}

object MessageSources {
    const val KEYBOARD = "keyboard"
    const val VOICE = "voice"
    const val OCR = "ocr"
    const val CLIPBOARD = "clipboard"
}
