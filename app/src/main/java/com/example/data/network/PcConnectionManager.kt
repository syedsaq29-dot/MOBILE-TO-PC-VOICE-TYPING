package com.example.data.network

import android.os.Build
import com.example.data.local.TransportMode
import com.example.data.protocol.CryptoEngine
import com.example.data.protocol.InnerMessage
import com.example.data.protocol.PairingPayload
import com.example.data.protocol.ProtocolKeys
import com.example.data.protocol.WireEnvelope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING
}

enum class SignalQuality {
    OFFLINE,
    EXCELLENT,
    GOOD,
    FAIR,
    POOR
}

enum class ActiveTransport {
    NONE,
    LAN_DIRECT,
    INTERNET_RELAY
}

data class ConnectionUiState(
    val status: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val transport: ActiveTransport = ActiveTransport.NONE,
    val latencyMs: Long? = null,
    val signalQuality: SignalQuality = SignalQuality.OFFLINE,
    val activePcWindow: String = "",
    val pcTypingPaused: Boolean = false,
    val lastError: String? = null,
    val queuedCount: Int = 0
)

sealed interface ConnectionEvent {
    data class AckReceived(val messageId: String, val status: String, val error: String? = null) : ConnectionEvent
    data class Info(val message: String) : ConnectionEvent
}

data class TextDiff(val backspaceCount: Int, val insertText: String)

class PcConnectionManager(
    private val deviceIdProvider: suspend () -> String,
    private val onResolveLanUrls: (suspend (PairingPayload) -> List<String>)? = null,
    private val onLanUrlsUpdated: (suspend (PairingPayload) -> Unit)? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val _state = MutableStateFlow(ConnectionUiState())
    val state: StateFlow<ConnectionUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<ConnectionEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<ConnectionEvent> = _events.asSharedFlow()

    private val seqCounter = AtomicLong(1L)
    private val pendingQueue = ArrayDeque<InnerMessage>()
    private val queueLock = Any()

    private var activeWebSocket: WebSocket? = null
    private var currentPairing: PairingPayload? = null
    private var currentMode: TransportMode = TransportMode.AUTO
    private var customRelayUrl: String = ""
    private var autoReconnectEnabled: Boolean = true
    private var manualDisconnect: Boolean = true
    private var candidateUrls: List<Pair<String, ActiveTransport>> = emptyList()
    private var urlIndex = 0
    private var reconnectAttempt = 0
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var lastPingSentAtMs: Long = 0L
    private var lastDiscoveryAttemptMs: Long = 0L

    fun connect(
        pairing: PairingPayload,
        mode: TransportMode,
        relayOverride: String,
        autoReconnect: Boolean
    ) {
        currentPairing = pairing
        currentMode = mode
        customRelayUrl = relayOverride.trim()
        autoReconnectEnabled = autoReconnect
        manualDisconnect = false
        reconnectAttempt = 0
        urlIndex = 0

        candidateUrls = buildCandidateUrls(pairing, mode, customRelayUrl)
        if (candidateUrls.isEmpty()) {
            // Try offline LAN discovery before giving up if LAN mode is allowed
            if ((mode == TransportMode.AUTO || mode == TransportMode.LAN_ONLY) && onResolveLanUrls != null) {
                scope.launch {
                    val found = onResolveLanUrls.invoke(pairing)
                    if (found.isNotEmpty() && !manualDisconnect) {
                        val updated = applyDiscoveredUrls(pairing, found)
                        candidateUrls = buildCandidateUrls(updated, mode, customRelayUrl)
                        urlIndex = 0
                        openNextCandidate(isReconnect = false)
                    } else {
                        _state.update {
                            it.copy(
                                status = ConnectionStatus.DISCONNECTED,
                                signalQuality = SignalQuality.OFFLINE,
                                lastError = "No LAN or Relay endpoint available. Re-scan PC QR code or configure a Relay URL."
                            )
                        }
                    }
                }
                return
            }
            _state.update {
                it.copy(
                    status = ConnectionStatus.DISCONNECTED,
                    signalQuality = SignalQuality.OFFLINE,
                    lastError = "No LAN or Relay endpoint available. Re-scan PC QR code or configure a Relay URL."
                )
            }
            return
        }
        openNextCandidate(isReconnect = false)
    }

    /**
     * Triggers an immediate reconnect (and fresh LAN IP lookup) when Wi-Fi or a hotspot becomes available.
     * Respects manual disconnect so we never surprise-connect after the user taps Disconnect.
     */
    fun triggerImmediateReconnect() {
        if (manualDisconnect) return
        val pairing = currentPairing ?: return
        if (_state.value.status == ConnectionStatus.CONNECTED) return
        reconnectJob?.cancel()
        reconnectAttempt = 0
        urlIndex = 0
        lastDiscoveryAttemptMs = 0L
        if (currentMode == TransportMode.AUTO || currentMode == TransportMode.LAN_ONLY) {
            scope.launch {
                val resolved = resolveAndPersistLanUrls(pairing)
                val targetPairing = resolved ?: pairing
                candidateUrls = buildCandidateUrls(targetPairing, currentMode, customRelayUrl)
                if (!manualDisconnect && _state.value.status != ConnectionStatus.CONNECTED && candidateUrls.isNotEmpty()) {
                    openNextCandidate(isReconnect = true)
                }
            }
        } else {
            openNextCandidate(isReconnect = true)
        }
    }

    fun disconnect(clearQueue: Boolean = false) {
        manualDisconnect = true
        reconnectJob?.cancel()
        heartbeatJob?.cancel()
        activeWebSocket?.close(1000, "User disconnected")
        activeWebSocket = null
        if (clearQueue) {
            synchronized(queueLock) { pendingQueue.clear() }
        }
        _state.update {
            it.copy(
                status = ConnectionStatus.DISCONNECTED,
                transport = ActiveTransport.NONE,
                latencyMs = null,
                signalQuality = SignalQuality.OFFLINE,
                activePcWindow = "",
                queuedCount = synchronized(queueLock) { pendingQueue.size }
            )
        }
    }

    fun sendTextCommit(
        text: String,
        source: String,
        appendNewline: Boolean = false,
        useClipboardPaste: Boolean = false,
        clipboardThreshold: Int = 250
    ): String {
        val messageId = UUID.randomUUID().toString()
        if (text.isEmpty()) return messageId
        val shouldPaste = useClipboardPaste || text.length >= clipboardThreshold

        // Split large documents (> 12,000 chars) into reliable indexed chunks
        val chunkSize = 12_000
        if (text.length > chunkSize) {
            val totalChunks = (text.length + chunkSize - 1) / chunkSize
            for (index in 0 until totalChunks) {
                val start = index * chunkSize
                val end = minOf(text.length, start + chunkSize)
                val chunkMsg = InnerMessage(
                    id = "$messageId-$index",
                    seq = seqCounter.getAndIncrement(),
                    msgType = "doc_chunk",
                    text = text.substring(start, end),
                    source = source,
                    appendNewline = appendNewline && index == totalChunks - 1,
                    useClipboardPaste = shouldPaste,
                    transferId = messageId,
                    chunkIndex = index,
                    totalChunks = totalChunks
                )
                enqueueOrSend(chunkMsg)
            }
        } else {
            val msg = InnerMessage(
                id = messageId,
                seq = seqCounter.getAndIncrement(),
                msgType = "text_commit",
                text = text,
                source = source,
                appendNewline = appendNewline,
                useClipboardPaste = shouldPaste
            )
            enqueueOrSend(msg)
        }
        return messageId
    }

    fun sendLiveDiff(previousText: String, newText: String) {
        val diff = computeTextDiff(previousText, newText)
        if (diff.backspaceCount == 0 && diff.insertText.isEmpty()) return
        val msg = InnerMessage(
            id = UUID.randomUUID().toString(),
            seq = seqCounter.getAndIncrement(),
            msgType = "live_diff",
            backspaceCount = diff.backspaceCount,
            insertText = diff.insertText
        )
        // Live typing only sends when connected (never replays stale keystrokes after disconnect)
        if (_state.value.status == ConnectionStatus.CONNECTED) {
            sendEncrypted(msg)
        }
    }

    fun sendKeyCommand(key: String, repeat: Int = 1): String {
        val messageId = UUID.randomUUID().toString()
        val msg = InnerMessage(
            id = messageId,
            seq = seqCounter.getAndIncrement(),
            msgType = "key_command",
            key = key,
            repeat = repeat.coerceIn(1, 50)
        )
        enqueueOrSend(msg)
        return messageId
    }

    fun sendClearPcInput(): String = sendKeyCommand(ProtocolKeys.CLEAR_ALL)

    private fun enqueueOrSend(msg: InnerMessage) {
        val ws = activeWebSocket
        if (_state.value.status == ConnectionStatus.CONNECTED && ws != null) {
            if (!sendEncrypted(msg)) {
                synchronized(queueLock) {
                    pendingQueue.addLast(msg)
                    _state.update { it.copy(queuedCount = pendingQueue.size) }
                }
            }
        } else {
            synchronized(queueLock) {
                if (pendingQueue.size < 200) {
                    pendingQueue.addLast(msg)
                }
                _state.update { it.copy(queuedCount = pendingQueue.size) }
            }
        }
    }

    private fun flushQueue() {
        val toSend = mutableListOf<InnerMessage>()
        synchronized(queueLock) {
            while (pendingQueue.isNotEmpty()) {
                toSend.add(pendingQueue.removeFirst())
            }
            _state.update { it.copy(queuedCount = 0) }
        }
        toSend.forEach { msg ->
            if (!sendEncrypted(msg)) {
                synchronized(queueLock) {
                    pendingQueue.addFirst(msg)
                    _state.update { it.copy(queuedCount = pendingQueue.size) }
                }
                return
            }
        }
    }

    private fun sendEncrypted(msg: InnerMessage): Boolean {
        val pairing = currentPairing ?: return false
        val ws = activeWebSocket ?: return false
        return runCatching {
            val plaintext = json.encodeToString(msg)
            val encrypted = CryptoEngine.encrypt(plaintext, pairing.encKey)
            val envelope = WireEnvelope(
                v = 1,
                type = "enc",
                nonce = encrypted.nonceBase64,
                ciphertext = encrypted.ciphertextBase64
            )
            ws.send(json.encodeToString(envelope))
        }.getOrDefault(false)
    }

    private fun openNextCandidate(isReconnect: Boolean) {
        val pairing = currentPairing ?: return
        if (candidateUrls.isEmpty()) return
        val (targetUrl, transport) = candidateUrls[urlIndex % candidateUrls.size]

        activeWebSocket?.cancel()
        _state.update {
            it.copy(
                status = if (isReconnect) ConnectionStatus.RECONNECTING else ConnectionStatus.CONNECTING,
                transport = transport,
                lastError = null
            )
        }

        val request = Request.Builder().url(targetUrl).build()
        activeWebSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                scope.launch {
                    val deviceId = deviceIdProvider()
                    val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
                    if (transport == ActiveTransport.INTERNET_RELAY && !pairing.roomId.isNullOrBlank()) {
                        val joinEnv = WireEnvelope(
                            v = 1,
                            type = "relay_join",
                            roomId = pairing.roomId,
                            role = "mobile"
                        )
                        webSocket.send(json.encodeToString(joinEnv))
                    }
                    val authEnv = WireEnvelope(
                        v = 1,
                        type = "auth",
                        deviceId = deviceId,
                        deviceName = deviceName,
                        token = pairing.token
                    )
                    webSocket.send(json.encodeToString(authEnv))
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingRaw(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (activeWebSocket !== webSocket) return
                handleSocketDrop(t.message ?: "Connection failed")
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (activeWebSocket !== webSocket) return
                handleSocketDrop(reason.ifBlank { "Connection closed ($code)" })
            }
        })
    }

    private fun handleIncomingRaw(raw: String) {
        val pairing = currentPairing ?: return
        val envelope = runCatching { json.decodeFromString<WireEnvelope>(raw) }.getOrNull() ?: return
        when (envelope.type) {
            "auth_ok" -> {
                reconnectAttempt = 0
                _state.update {
                    it.copy(
                        status = ConnectionStatus.CONNECTED,
                        signalQuality = SignalQuality.GOOD,
                        lastError = null
                    )
                }
                startHeartbeat()
                flushQueue()
            }
            "auth_err" -> {
                manualDisconnect = true
                _state.update {
                    it.copy(
                        status = ConnectionStatus.DISCONNECTED,
                        signalQuality = SignalQuality.OFFLINE,
                        lastError = envelope.reason ?: "Authentication rejected by PC. Re-scan QR code."
                    )
                }
                activeWebSocket?.close(1008, "Auth failed")
            }
            "relay_peer_offline" -> {
                _state.update {
                    it.copy(
                        lastError = "Relay connected, waiting for PC Desktop app to come online…"
                    )
                }
            }
            "enc" -> {
                val nonce = envelope.nonce ?: return
                val ciphertext = envelope.ciphertext ?: return
                val innerJson = runCatching {
                    CryptoEngine.decrypt(nonce, ciphertext, pairing.encKey)
                }.getOrNull() ?: return
                val inner = runCatching { json.decodeFromString<InnerMessage>(innerJson) }.getOrNull() ?: return
                handleInnerMessage(inner)
            }
        }
    }

    private fun handleInnerMessage(inner: InnerMessage) {
        when (inner.msgType) {
            "pong" -> {
                val rtt = (System.currentTimeMillis() - lastPingSentAtMs).coerceAtLeast(1L)
                val quality = when {
                    rtt < 40L -> SignalQuality.EXCELLENT
                    rtt < 120L -> SignalQuality.GOOD
                    rtt < 300L -> SignalQuality.FAIR
                    else -> SignalQuality.POOR
                }
                _state.update { it.copy(latencyMs = rtt, signalQuality = quality) }
            }
            "ack" -> {
                scope.launch {
                    _events.emit(
                        ConnectionEvent.AckReceived(
                            messageId = inner.id,
                            status = inner.status ?: "ok",
                            error = inner.errorMessage
                        )
                    )
                }
            }
            "pc_status" -> {
                _state.update {
                    it.copy(
                        pcTypingPaused = inner.paused ?: it.pcTypingPaused,
                        activePcWindow = inner.activeWindowTitle ?: it.activePcWindow
                    )
                }
            }
        }
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (_state.value.status == ConnectionStatus.CONNECTED) {
                lastPingSentAtMs = System.currentTimeMillis()
                sendEncrypted(
                    InnerMessage(
                        id = UUID.randomUUID().toString(),
                        seq = seqCounter.getAndIncrement(),
                        msgType = "ping"
                    )
                )
                delay(5000L)
            }
        }
    }

    private fun handleSocketDrop(errorMessage: String) {
        heartbeatJob?.cancel()
        activeWebSocket = null
        if (manualDisconnect) return

        // Try next candidate URL immediately if multiple endpoints exist during initial connect
        if (reconnectAttempt == 0 && urlIndex + 1 < candidateUrls.size) {
            urlIndex++
            openNextCandidate(isReconnect = false)
            return
        }

        if (!autoReconnectEnabled) {
            _state.update {
                it.copy(
                    status = ConnectionStatus.DISCONNECTED,
                    signalQuality = SignalQuality.OFFLINE,
                    latencyMs = null,
                    lastError = errorMessage
                )
            }
            return
        }

        _state.update {
            it.copy(
                status = ConnectionStatus.RECONNECTING,
                signalQuality = SignalQuality.OFFLINE,
                latencyMs = null,
                lastError = errorMessage
            )
        }

        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            val shouldDiscoverLan = (currentMode == TransportMode.AUTO || currentMode == TransportMode.LAN_ONLY) &&
                onResolveLanUrls != null &&
                (System.currentTimeMillis() - lastDiscoveryAttemptMs >= 4000L)

            val pairing = currentPairing
            if (shouldDiscoverLan && pairing != null) {
                val updated = resolveAndPersistLanUrls(pairing)
                if (updated != null && !manualDisconnect) {
                    candidateUrls = buildCandidateUrls(updated, currentMode, customRelayUrl)
                    urlIndex = 0
                    reconnectAttempt = 0
                    openNextCandidate(isReconnect = true)
                    return@launch
                }
            }

            val backoffMs = (1000L * (1L shl reconnectAttempt.coerceAtMost(3))).coerceAtMost(8000L)
            reconnectAttempt++
            urlIndex++
            delay(backoffMs)
            if (!manualDisconnect) {
                openNextCandidate(isReconnect = true)
            }
        }
    }

    private suspend fun resolveAndPersistLanUrls(pairing: PairingPayload): PairingPayload? {
        val resolver = onResolveLanUrls ?: return null
        lastDiscoveryAttemptMs = System.currentTimeMillis()
        val discovered = runCatching { resolver(pairing) }.getOrDefault(emptyList())
        if (discovered.isEmpty()) return null
        return applyDiscoveredUrls(pairing, discovered)
    }

    private suspend fun applyDiscoveredUrls(pairing: PairingPayload, discoveredUrls: List<String>): PairingPayload {
        val merged = mergeLanUrls(discoveredUrls, pairing.lanUrls)
        val updated = if (merged != pairing.lanUrls) pairing.copy(lanUrls = merged) else pairing
        currentPairing = updated
        if (updated != pairing) {
            runCatching { onLanUrlsUpdated?.invoke(updated) }
        }
        return updated
    }

    companion object {
        fun buildCandidateUrls(
            pairing: PairingPayload,
            mode: TransportMode,
            customRelayUrl: String
        ): List<Pair<String, ActiveTransport>> {
            val list = mutableListOf<Pair<String, ActiveTransport>>()
            val relay = customRelayUrl.ifBlank { pairing.relayUrl.orEmpty() }
            if (mode == TransportMode.AUTO || mode == TransportMode.LAN_ONLY) {
                pairing.lanUrls.filter { it.isNotBlank() }.forEach { url ->
                    list.add(url to ActiveTransport.LAN_DIRECT)
                }
            }
            if ((mode == TransportMode.AUTO || mode == TransportMode.RELAY_ONLY) && relay.isNotBlank()) {
                list.add(relay to ActiveTransport.INTERNET_RELAY)
            }
            return list
        }

        fun mergeLanUrls(freshUrls: List<String>, existingUrls: List<String>): List<String> {
            return (freshUrls + existingUrls)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(8)
        }

        fun computeTextDiff(previous: String, current: String): TextDiff {
            if (previous == current) return TextDiff(0, "")
            val minLen = minOf(previous.length, current.length)
            var prefix = 0
            while (prefix < minLen && previous[prefix] == current[prefix]) {
                prefix++
            }
            val backspaceCount = previous.length - prefix
            val insertText = current.substring(prefix)
            return TextDiff(backspaceCount = backspaceCount, insertText = insertText)
        }
    }
}
