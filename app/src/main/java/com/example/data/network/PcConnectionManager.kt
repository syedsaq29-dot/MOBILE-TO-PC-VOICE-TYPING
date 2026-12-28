package com.example.data.network

import android.net.Network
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
    val activeTargetUrl: String? = null,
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

    private val stateLock = Any()
    @Volatile private var activeWebSocket: WebSocket? = null
    @Volatile private var currentPairing: PairingPayload? = null
    @Volatile private var currentMode: TransportMode = TransportMode.AUTO
    @Volatile private var customRelayUrl: String = ""
    @Volatile private var autoReconnectEnabled: Boolean = true
    @Volatile private var manualDisconnect: Boolean = true
    @Volatile private var candidateUrls: List<Pair<String, ActiveTransport>> = emptyList()
    @Volatile private var urlIndex = 0
    @Volatile private var reconnectAttempt = 0
    @Volatile private var activeWifiNetwork: Network? = null
    @Volatile private var wifiSocketClient: OkHttpClient? = null
    @Volatile private var wifiSocketNetwork: Network? = null
    @Volatile private var tryDefaultSocketFallback: Boolean = false
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    @Volatile private var lastPingSentAtMs: Long = 0L
    @Volatile private var lastDiscoveryAttemptMs: Long = 0L

    fun setWifiNetwork(network: Network?) {
        val changed = synchronized(stateLock) {
            val prev = activeWifiNetwork
            if (prev == network) {
                false
            } else {
                activeWifiNetwork = network
                if (network == null) {
                    wifiSocketClient = null
                    wifiSocketNetwork = null
                }
                true
            }
        }
        if (changed && !manualDisconnect && _state.value.status != ConnectionStatus.CONNECTED) {
            // Re-evaluate routing: Wi-Fi joined -> try LAN first; Wi-Fi lost -> switch straight to Relay if configured
            triggerImmediateReconnect()
        }
    }

    fun onInternetNetworkAvailable() {
        val shouldSwitchToRelay = synchronized(stateLock) {
            if (manualDisconnect) return@synchronized false
            if (_state.value.status == ConnectionStatus.CONNECTED) return@synchronized false
            val pairing = currentPairing ?: return@synchronized false
            val relay = normalizeRelayUrl(customRelayUrl.ifBlank { pairing.relayUrl.orEmpty() })
            relay.isNotBlank() && (currentMode == TransportMode.RELAY_ONLY ||
                (currentMode == TransportMode.AUTO && activeWifiNetwork == null))
        }
        if (shouldSwitchToRelay) {
            triggerImmediateReconnect()
        }
    }

    fun getActiveWifiNetwork(): Network? = activeWifiNetwork

    private fun clientForTransport(transport: ActiveTransport, useWifiBinding: Boolean): OkHttpClient {
        if (transport != ActiveTransport.LAN_DIRECT || !useWifiBinding) return okHttpClient
        val network = activeWifiNetwork ?: return okHttpClient
        synchronized(stateLock) {
            if (wifiSocketNetwork == network && wifiSocketClient != null) {
                return wifiSocketClient!!
            }
            val bound = okHttpClient.newBuilder()
                .socketFactory(network.socketFactory)
                .build()
            wifiSocketNetwork = network
            wifiSocketClient = bound
            return bound
        }
    }

    fun connect(
        pairing: PairingPayload,
        mode: TransportMode,
        relayOverride: String,
        autoReconnect: Boolean
    ) {
        synchronized(stateLock) {
            reconnectJob?.cancel()
            currentPairing = pairing
            currentMode = mode
            customRelayUrl = normalizeRelayUrl(relayOverride)
            autoReconnectEnabled = autoReconnect
            manualDisconnect = false
            reconnectAttempt = 0
            urlIndex = 0
            tryDefaultSocketFallback = false
            candidateUrls = buildCandidateUrls(
                pairing = pairing,
                mode = mode,
                customRelayUrl = customRelayUrl,
                preferRelayFirst = shouldPreferRelay(mode, activeWifiNetwork)
            )
        }

        if (candidateUrls.isEmpty()) {
            // Try offline LAN discovery before giving up if LAN mode is allowed
            if ((mode == TransportMode.AUTO || mode == TransportMode.LAN_ONLY) && onResolveLanUrls != null) {
                _state.update {
                    it.copy(
                        status = ConnectionStatus.CONNECTING,
                        signalQuality = SignalQuality.OFFLINE,
                        lastError = "Searching Wi-Fi / hotspot for ${pairing.pcName}…"
                    )
                }
                scope.launch {
                    val found = runCatching { onResolveLanUrls.invoke(pairing) }.getOrDefault(emptyList())
                    if (found.isNotEmpty() && !manualDisconnect) {
                        val updated = applyDiscoveredUrls(pairing, found)
                        synchronized(stateLock) {
                            candidateUrls = buildCandidateUrls(updated, mode, customRelayUrl)
                            urlIndex = 0
                            tryDefaultSocketFallback = false
                        }
                        openNextCandidate(isReconnect = false)
                    } else if (!manualDisconnect) {
                        _state.update {
                            it.copy(
                                status = ConnectionStatus.DISCONNECTED,
                                signalQuality = SignalQuality.OFFLINE,
                                activeTargetUrl = null,
                                lastError = "PC not found on Wi-Fi / hotspot. Confirm NEXVORA Desktop is running and firewall allows TCP 49215 / UDP 49216."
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
                    activeTargetUrl = null,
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
        val pairing = synchronized(stateLock) {
            if (manualDisconnect) return
            if (_state.value.status == ConnectionStatus.CONNECTED) return
            val p = currentPairing ?: return
            reconnectJob?.cancel()
            reconnectAttempt = 0
            urlIndex = 0
            tryDefaultSocketFallback = false
            lastDiscoveryAttemptMs = 0L
            p
        }
        val preferRelay = shouldPreferRelay(currentMode, activeWifiNetwork) &&
            normalizeRelayUrl(customRelayUrl.ifBlank { pairing.relayUrl.orEmpty() }).isNotBlank()
        if (!preferRelay && (currentMode == TransportMode.AUTO || currentMode == TransportMode.LAN_ONLY)) {
            reconnectJob = scope.launch {
                val resolved = resolveAndPersistLanUrls(pairing)
                val targetPairing = resolved ?: pairing
                synchronized(stateLock) {
                    candidateUrls = buildCandidateUrls(
                        pairing = targetPairing,
                        mode = currentMode,
                        customRelayUrl = customRelayUrl,
                        preferRelayFirst = shouldPreferRelay(currentMode, activeWifiNetwork)
                    )
                    urlIndex = 0
                }
                if (!manualDisconnect && _state.value.status != ConnectionStatus.CONNECTED && candidateUrls.isNotEmpty()) {
                    openNextCandidate(isReconnect = true)
                }
            }
        } else {
            synchronized(stateLock) {
                candidateUrls = buildCandidateUrls(
                    pairing = pairing,
                    mode = currentMode,
                    customRelayUrl = customRelayUrl,
                    preferRelayFirst = true
                )
                urlIndex = 0
            }
            openNextCandidate(isReconnect = true)
        }
    }

    fun disconnect(clearQueue: Boolean = false) {
        val wsToClose: WebSocket?
        synchronized(stateLock) {
            manualDisconnect = true
            reconnectJob?.cancel()
            heartbeatJob?.cancel()
            wsToClose = activeWebSocket
            activeWebSocket = null
        }
        wsToClose?.close(1000, "User disconnected")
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
                activeTargetUrl = null,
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
        val pairing: PairingPayload
        val targetUrl: String
        val transport: ActiveTransport
        val useWifiBinding: Boolean
        val previousWs: WebSocket?

        synchronized(stateLock) {
            if (manualDisconnect) return
            pairing = currentPairing ?: return
            if (candidateUrls.isEmpty()) return
            val entry = candidateUrls[urlIndex % candidateUrls.size]
            targetUrl = entry.first
            transport = entry.second
            useWifiBinding = transport == ActiveTransport.LAN_DIRECT &&
                activeWifiNetwork != null &&
                !tryDefaultSocketFallback
            previousWs = activeWebSocket
            activeWebSocket = null
        }

        previousWs?.cancel()
        _state.update {
            it.copy(
                status = if (isReconnect) ConnectionStatus.RECONNECTING else ConnectionStatus.CONNECTING,
                transport = transport,
                activeTargetUrl = targetUrl,
                lastError = if (isReconnect) it.lastError else null
            )
        }

        val client = clientForTransport(transport, useWifiBinding)
        val request = Request.Builder().url(targetUrl).build()
        synchronized(stateLock) {
            if (manualDisconnect) return
            activeWebSocket = client.newWebSocket(request, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    if (activeWebSocket !== webSocket || manualDisconnect) {
                        webSocket.cancel()
                        return
                    }
                    scope.launch {
                        val deviceId = deviceIdProvider()
                        val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
                        if (activeWebSocket !== webSocket || manualDisconnect) return@launch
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
                    if (activeWebSocket !== webSocket) return
                    handleIncomingRaw(text)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (activeWebSocket !== webSocket) return
                    handleSocketDrop(targetUrl, transport, useWifiBinding, t.message ?: "Connection failed")
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (activeWebSocket !== webSocket) return
                    handleSocketDrop(targetUrl, transport, useWifiBinding, reason.ifBlank { "Connection closed ($code)" })
                }
            })
        }
    }

    private fun handleIncomingRaw(raw: String) {
        val pairing = currentPairing ?: return
        val envelope = runCatching { json.decodeFromString<WireEnvelope>(raw) }.getOrNull() ?: return
        when (envelope.type) {
            "auth_ok" -> {
                synchronized(stateLock) {
                    reconnectAttempt = 0
                    tryDefaultSocketFallback = false
                }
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
                val wsToClose: WebSocket?
                synchronized(stateLock) {
                    manualDisconnect = true
                    wsToClose = activeWebSocket
                    activeWebSocket = null
                }
                _state.update {
                    it.copy(
                        status = ConnectionStatus.DISCONNECTED,
                        signalQuality = SignalQuality.OFFLINE,
                        lastError = envelope.reason ?: "Authentication rejected by PC. Re-scan QR code."
                    )
                }
                wsToClose?.close(1008, "Auth failed")
            }
            "relay_peer_online" -> {
                // PC joined the relay room after mobile — resend auth immediately so handshake finishes in milliseconds
                val ws = activeWebSocket
                if (ws != null && !manualDisconnect) {
                    scope.launch {
                        val deviceId = deviceIdProvider()
                        val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
                        if (activeWebSocket !== ws || manualDisconnect) return@launch
                        val authEnv = WireEnvelope(
                            v = 1,
                            type = "auth",
                            deviceId = deviceId,
                            deviceName = deviceName,
                            token = pairing.token
                        )
                        runCatching { ws.send(json.encodeToString(authEnv)) }
                    }
                }
            }
            "relay_peer_offline" -> {
                _state.update {
                    it.copy(
                        status = ConnectionStatus.RECONNECTING,
                        signalQuality = SignalQuality.OFFLINE,
                        lastError = "Relay connected • waiting for PC Desktop to come online…"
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
                // Auto-sync cross-network relay settings from encrypted pc_status so no re-pairing is needed
                val incomingRelay = normalizeRelayUrl(inner.relayUrl.orEmpty()).takeIf { it.isNotBlank() }
                val incomingRoom = inner.roomId?.trim()?.takeIf { it.isNotBlank() }
                val current = currentPairing
                if (current != null && (incomingRelay != null || incomingRoom != null)) {
                    val updated = current.copy(
                        relayUrl = incomingRelay ?: current.relayUrl,
                        roomId = incomingRoom ?: current.roomId
                    )
                    if (updated != current) {
                        currentPairing = updated
                        scope.launch {
                            runCatching { onLanUrlsUpdated?.invoke(updated) }
                        }
                    }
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

    private fun handleSocketDrop(
        failedUrl: String,
        transport: ActiveTransport,
        usedWifiBinding: Boolean,
        errorMessage: String
    ) {
        heartbeatJob?.cancel()
        val readableError = formatConnectionError(failedUrl, errorMessage)

        val retryDefaultRouteNow: Boolean
        val advanceImmediately: Boolean
        synchronized(stateLock) {
            activeWebSocket = null
            if (manualDisconnect) return

            // If a bound Wi-Fi socket failed on LAN (e.g., phone is hosting a hotspot), immediately retry default routing
            if (transport == ActiveTransport.LAN_DIRECT && usedWifiBinding && !tryDefaultSocketFallback) {
                tryDefaultSocketFallback = true
                retryDefaultRouteNow = true
                advanceImmediately = false
            } else {
                tryDefaultSocketFallback = false
                retryDefaultRouteNow = false
                // Try remaining candidate URLs immediately during the initial pass
                advanceImmediately = reconnectAttempt == 0 && urlIndex + 1 < candidateUrls.size
                if (advanceImmediately) {
                    urlIndex++
                }
            }
        }

        if (retryDefaultRouteNow) {
            openNextCandidate(isReconnect = reconnectAttempt > 0)
            return
        }

        if (advanceImmediately) {
            openNextCandidate(isReconnect = false)
            return
        }

        if (!autoReconnectEnabled) {
            _state.update {
                it.copy(
                    status = ConnectionStatus.DISCONNECTED,
                    signalQuality = SignalQuality.OFFLINE,
                    latencyMs = null,
                    lastError = readableError
                )
            }
            return
        }

        _state.update {
            it.copy(
                status = ConnectionStatus.RECONNECTING,
                signalQuality = SignalQuality.OFFLINE,
                latencyMs = null,
                lastError = readableError
            )
        }

        val job = scope.launch {
            val shouldDiscoverLan = (currentMode == TransportMode.AUTO || currentMode == TransportMode.LAN_ONLY) &&
                onResolveLanUrls != null &&
                (System.currentTimeMillis() - lastDiscoveryAttemptMs >= 6000L)

            val pairing = currentPairing
            if (shouldDiscoverLan && pairing != null) {
                val previousUrls = candidateUrls.map { it.first }
                val updated = resolveAndPersistLanUrls(pairing)
                if (updated != null && !manualDisconnect) {
                    val refreshed = buildCandidateUrls(updated, currentMode, customRelayUrl)
                    val discoveredNewUrl = hasNewCandidateUrls(previousUrls, refreshed.map { it.first })
                    synchronized(stateLock) {
                        candidateUrls = refreshed
                        if (discoveredNewUrl) {
                            urlIndex = 0
                            reconnectAttempt = 0
                            tryDefaultSocketFallback = false
                        }
                    }
                    if (discoveredNewUrl) {
                        openNextCandidate(isReconnect = true)
                        return@launch
                    }
                }
            }

            val backoffMs = synchronized(stateLock) {
                val delayMs = (1500L * (1L shl reconnectAttempt.coerceAtMost(3))).coerceAtMost(8000L)
                reconnectAttempt++
                urlIndex++
                delayMs
            }
            delay(backoffMs)
            if (!manualDisconnect) {
                openNextCandidate(isReconnect = true)
            }
        }
        synchronized(stateLock) {
            reconnectJob?.cancel()
            reconnectJob = job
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
        fun shouldPreferRelay(mode: TransportMode, wifiNetwork: Network?): Boolean {
            return mode == TransportMode.RELAY_ONLY || (mode == TransportMode.AUTO && wifiNetwork == null)
        }

        fun normalizeRelayUrl(raw: String): String {
            var trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            trimmed = when {
                trimmed.startsWith("https://", ignoreCase = true) ->
                    "wss://" + trimmed.substring("https://".length)
                trimmed.startsWith("http://", ignoreCase = true) ->
                    "ws://" + trimmed.substring("http://".length)
                !trimmed.startsWith("wss://", ignoreCase = true) &&
                    !trimmed.startsWith("ws://", ignoreCase = true) ->
                    "wss://$trimmed"
                else -> trimmed
            }
            trimmed = trimmed.trimEnd('/')
            if (!trimmed.endsWith("/ws", ignoreCase = true)) {
                trimmed += "/ws"
            }
            return trimmed
        }

        fun buildCandidateUrls(
            pairing: PairingPayload,
            mode: TransportMode,
            customRelayUrl: String,
            preferRelayFirst: Boolean = false
        ): List<Pair<String, ActiveTransport>> {
            val lanList = if (mode == TransportMode.AUTO || mode == TransportMode.LAN_ONLY) {
                pairing.lanUrls.filter { it.isNotBlank() }.distinct().map { it to ActiveTransport.LAN_DIRECT }
            } else {
                emptyList()
            }
            val relay = normalizeRelayUrl(customRelayUrl.ifBlank { pairing.relayUrl.orEmpty() })
            val relayList = if ((mode == TransportMode.AUTO || mode == TransportMode.RELAY_ONLY) && relay.isNotBlank()) {
                listOf(relay to ActiveTransport.INTERNET_RELAY)
            } else {
                emptyList()
            }
            return if (preferRelayFirst) relayList + lanList else lanList + relayList
        }

        fun mergeLanUrls(freshUrls: List<String>, existingUrls: List<String>): List<String> {
            return (freshUrls + existingUrls)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(8)
        }

        fun hasNewCandidateUrls(previousUrls: List<String>, refreshedUrls: List<String>): Boolean {
            val prevSet = previousUrls.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            return refreshedUrls.any { url ->
                val cleaned = url.trim()
                cleaned.isNotEmpty() && cleaned !in prevSet
            }
        }

        fun formatConnectionError(url: String, rawError: String): String {
            val host = url
                .removePrefix("ws://")
                .removePrefix("wss://")
                .substringBefore("/")
                .ifBlank { url }
            val lower = rawError.lowercase()
            return when {
                lower.contains("econnrefused") || lower.contains("connection refused") ->
                    "PC refused $host — start NEXVORA Desktop & allow TCP 49215 in Windows Firewall."
                lower.contains("timeout") || lower.contains("timed out") ->
                    "Timed out reaching $host — check same Wi-Fi/hotspot & Windows Firewall (TCP 49215)."
                lower.contains("unreachable") || lower.contains("no route to host") ->
                    "Can't reach $host — ensure phone and PC share the same Wi-Fi or hotspot."
                lower.contains("reset") || lower.contains("eof") ->
                    "PC closed connection at $host — update NEXVORA Desktop or check firewall."
                else -> "Reconnecting to $host ($rawError)"
            }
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
