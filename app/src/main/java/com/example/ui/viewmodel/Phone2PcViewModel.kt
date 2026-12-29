package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppSettings
import com.example.data.local.HistoryEntity
import com.example.data.local.HistoryRepository
import com.example.data.local.Phone2PcDatabase
import com.example.data.local.SettingsStore
import com.example.data.local.TransportMode
import com.example.data.network.ConnectionEvent
import com.example.data.network.ConnectionUiState
import com.example.data.network.LanDiscoveryService
import com.example.data.network.PcConnectionManager
import com.example.data.ocr.OcrEngine
import com.example.data.ocr.OcrLanguage
import com.example.data.ocr.PdfDocumentHelper
import com.example.data.ocr.TranslatorEngine
import com.example.data.protocol.LanBeacon
import com.example.data.protocol.MessageSources
import com.example.data.protocol.PairingPayload
import com.example.data.protocol.ProtocolKeys
import com.example.data.voice.VoiceDictationManager
import com.example.data.voice.VoiceUiState
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File

enum class TextFormatStyle {
    TRIM,
    UPPERCASE,
    LOWERCASE,
    TITLE_CASE,
    BULLET_LINES
}

data class ScannerUiState(
    val selectedImages: List<Uri> = emptyList(),
    val extractedText: String = "",
    val isProcessing: Boolean = false,
    val isDownloadingModel: Boolean = false,
    val lastPageCount: Int = 0,
    val errorMessage: String? = null,
    val pdfPickerUri: Uri? = null,
    val pdfDisplayName: String = "",
    val pdfPageCount: Int = 0,
    val isRenderingPdf: Boolean = false,
    val croppingImageIndex: Int? = null,
    val croppingSourceUri: Uri? = null,
    val croppingTitle: String = "Crop Image"
)

data class DashboardUiState(
    val discoveredPcs: List<LanBeacon> = emptyList(),
    val isScanningLan: Boolean = false,
    val showQrScanner: Boolean = false,
    val showManualPairDialog: Boolean = false,
    val showClearPcConfirm: Boolean = false
)

class Phone2PcViewModel(application: Application) : AndroidViewModel(application) {
    private val json = Json { ignoreUnknownKeys = true }
    private val settingsStore = SettingsStore(application)
    private val historyRepo = HistoryRepository(Phone2PcDatabase.getInstance(application).historyDao())
    private val lanDiscovery = LanDiscoveryService(application)
    private val ocrEngine = OcrEngine(application)
    private val voiceManager = VoiceDictationManager(application)
    @Volatile private var activeWifiNetwork: Network? = null
    private val connectionManager: PcConnectionManager = PcConnectionManager(
        deviceIdProvider = { settingsStore.ensureDeviceId() },
        onResolveLanUrls = { pairing ->
            lanDiscovery.resolveLanUrlsForPc(
                pcId = pairing.pcId,
                wifiNetwork = activeWifiNetwork
            )
        },
        onLanUrlsUpdated = { updatedPairing ->
            settingsStore.savePairedPc(updatedPairing)
        }
    )
    private val connectivityManager =
        application.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var internetCallback: ConnectivityManager.NetworkCallback? = null

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val connectionState: StateFlow<ConnectionUiState> = connectionManager.state
    val voiceState: StateFlow<VoiceUiState> = voiceManager.state

    val historyItems: StateFlow<List<HistoryEntity>> = historyRepo.allHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _dashboardState = MutableStateFlow(DashboardUiState())
    val dashboardState: StateFlow<DashboardUiState> = _dashboardState.asStateFlow()

    private val _keyboardText = MutableStateFlow("")
    val keyboardText: StateFlow<String> = _keyboardText.asStateFlow()

    private val _liveTypingEnabled = MutableStateFlow(false)
    val liveTypingEnabled: StateFlow<Boolean> = _liveTypingEnabled.asStateFlow()

    private val _voiceTranscript = MutableStateFlow("")
    val voiceTranscript: StateFlow<String> = _voiceTranscript.asStateFlow()

    private val _continuousDictation = MutableStateFlow(true)
    val continuousDictation: StateFlow<Boolean> = _continuousDictation.asStateFlow()

    private val _autoSendVoice = MutableStateFlow(true)
    val autoSendVoice: StateFlow<Boolean> = _autoSendVoice.asStateFlow()

    private val _scannerState = MutableStateFlow(ScannerUiState())
    val scannerState: StateFlow<ScannerUiState> = _scannerState.asStateFlow()

    private val _isTranslating = MutableStateFlow(false)
    val isTranslating: StateFlow<Boolean> = _isTranslating.asStateFlow()

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val uiMessages: SharedFlow<String> = _uiMessages.asSharedFlow()

    init {
        viewModelScope.launch {
            settingsStore.ensureDeviceId()
            val initial = settingsStore.settingsFlow.first()
            _liveTypingEnabled.value = initial.liveTypingDefault
            if (initial.pairedPc != null && initial.autoReconnect) {
                connectionManager.connect(
                    pairing = initial.pairedPc,
                    mode = initial.transportMode,
                    relayOverride = initial.customRelayUrl,
                    autoReconnect = initial.autoReconnect
                )
            }
        }
        registerOfflineLanNetworkCallback()

        viewModelScope.launch {
            connectionManager.events.collect { event ->
                when (event) {
                    is ConnectionEvent.AckReceived -> {
                        if (event.status == "paused") {
                            _uiMessages.tryEmit("PC typing is currently paused on desktop")
                        } else if (event.status == "error" && !event.error.isNullOrBlank()) {
                            _uiMessages.tryEmit(event.error)
                        }
                        historyRepo.markDelivered(event.messageId, event.status == "ok")
                    }
                    is ConnectionEvent.Info -> _uiMessages.tryEmit(event.message)
                }
            }
        }

        viewModelScope.launch {
            voiceManager.finalizedSegments.collect { segment ->
                val cleaned = segment.trim()
                if (cleaned.isEmpty()) return@collect
                val updated = buildString {
                    val prev = _voiceTranscript.value
                    if (prev.isNotEmpty()) {
                        append(prev)
                        if (!prev.endsWith("\n") && !prev.endsWith(" ")) append(" ")
                    }
                    append(cleaned)
                }
                _voiceTranscript.value = updated

                if (_autoSendVoice.value) {
                    sendToPcInternal(
                        rawText = "$cleaned ",
                        source = MessageSources.VOICE,
                        forceClipboard = false
                    )
                }
            }
        }
    }

    // --- Connection & Pairing ---

    fun connectToPairedPc() {
        val current = settings.value
        val paired = current.pairedPc
        if (paired == null) {
            _uiMessages.tryEmit("Pair a PC first using QR code or manual setup")
            return
        }
        connectionManager.connect(
            pairing = paired,
            mode = current.transportMode,
            relayOverride = current.customRelayUrl,
            autoReconnect = current.autoReconnect
        )
    }

    fun disconnectPc() {
        connectionManager.disconnect()
        _uiMessages.tryEmit("Disconnected (still paired — tap Connect PC anytime)")
    }

    fun setQrScannerVisible(visible: Boolean) {
        _dashboardState.update { it.copy(showQrScanner = visible) }
    }

    fun setManualPairVisible(visible: Boolean) {
        _dashboardState.update { it.copy(showManualPairDialog = visible) }
    }

    fun setClearPcConfirmVisible(visible: Boolean) {
        _dashboardState.update { it.copy(showClearPcConfirm = visible) }
    }

    fun pairFromQrContent(rawQr: String): Boolean {
        val payload = runCatching { json.decodeFromString<PairingPayload>(rawQr.trim()) }.getOrNull()
        if (payload == null || payload.token.isBlank() || payload.encKey.isBlank()) {
            _uiMessages.tryEmit("Invalid NEXVORA QR code")
            return false
        }
        viewModelScope.launch {
            settingsStore.savePairedPc(payload)
            val current = settings.value
            _dashboardState.update { it.copy(showQrScanner = false) }
            connectionManager.connect(
                pairing = payload,
                mode = current.transportMode,
                relayOverride = current.customRelayUrl,
                autoReconnect = current.autoReconnect
            )
            _uiMessages.tryEmit("Paired with ${payload.pcName}")
        }
        return true
    }

    fun pairManually(
        pcName: String,
        lanUrl: String,
        relayUrl: String,
        roomId: String,
        token: String,
        encKey: String
    ) {
        if (token.isBlank() || encKey.isBlank() || (lanUrl.isBlank() && relayUrl.isBlank())) {
            _uiMessages.tryEmit("Provide a LAN or Relay URL along with Token and Encryption Key")
            return
        }
        val payload = PairingPayload(
            pcId = pcName.ifBlank { "windows-pc" },
            pcName = pcName.ifBlank { "Windows PC" },
            lanUrls = listOfNotNull(lanUrl.trim().takeIf { it.isNotEmpty() }),
            relayUrl = relayUrl.trim().takeIf { it.isNotEmpty() },
            roomId = roomId.trim().takeIf { it.isNotEmpty() },
            token = token.trim(),
            encKey = encKey.trim()
        )
        viewModelScope.launch {
            settingsStore.savePairedPc(payload)
            val current = settings.value
            _dashboardState.update { it.copy(showManualPairDialog = false) }
            connectionManager.connect(
                pairing = payload,
                mode = current.transportMode,
                relayOverride = current.customRelayUrl,
                autoReconnect = current.autoReconnect
            )
            _uiMessages.tryEmit("Saved pairing for ${payload.pcName}")
        }
    }

    fun unpairPc() {
        connectionManager.disconnect(clearQueue = true)
        viewModelScope.launch {
            settingsStore.savePairedPc(null)
            _uiMessages.tryEmit("PC unpaired and credentials removed")
        }
    }

    fun scanLanForPcs() {
        viewModelScope.launch {
            _dashboardState.update { it.copy(isScanningLan = true) }
            val pcs = lanDiscovery.discoverPcs(wifiNetwork = activeWifiNetwork)
            _dashboardState.update { it.copy(discoveredPcs = pcs, isScanningLan = false) }
            if (pcs.isEmpty()) {
                _uiMessages.tryEmit("No NEXVORA Desktop found on current Wi-Fi or hotspot")
                return@launch
            }
            val paired = settings.value.pairedPc
            val matching = if (paired != null) pcs.firstOrNull { it.pcId == paired.pcId } else null
            if (matching != null && paired != null) {
                reconnectWithBeacon(matching, paired)
            }
        }
    }

    fun reconnectDiscoveredPc(beacon: LanBeacon) {
        val paired = settings.value.pairedPc ?: return
        if (beacon.pcId != paired.pcId) return
        viewModelScope.launch {
            reconnectWithBeacon(beacon, paired)
        }
    }

    private suspend fun reconnectWithBeacon(beacon: LanBeacon, paired: PairingPayload) {
        val freshUrls = LanDiscoveryService.extractUrls(beacon)
        val merged = PcConnectionManager.mergeLanUrls(freshUrls, paired.lanUrls)
        val updated = paired.copy(pcName = beacon.pcName.ifBlank { paired.pcName }, lanUrls = merged)
        if (updated != paired) {
            settingsStore.savePairedPc(updated)
        }
        val current = settings.value
        connectionManager.connect(
            pairing = updated,
            mode = current.transportMode,
            relayOverride = current.customRelayUrl,
            autoReconnect = current.autoReconnect
        )
        _uiMessages.tryEmit("Found paired PC ${updated.pcName} — connecting automatically")
    }

    private fun registerOfflineLanNetworkCallback() {
        val cm = connectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                activeWifiNetwork = network
                connectionManager.setWifiNetwork(network)
            }

            override fun onLost(network: Network) {
                if (activeWifiNetwork == network) {
                    activeWifiNetwork = null
                    connectionManager.setWifiNetwork(null)
                }
            }
        }
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            cm.registerNetworkCallback(request, callback)
            networkCallback = callback
        }

        val inetCb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                connectionManager.onInternetNetworkAvailable()
            }
        }
        val inetRequest = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            cm.registerNetworkCallback(inetRequest, inetCb)
            internetCallback = inetCb
        }
    }

    fun confirmClearPcInput() {
        _dashboardState.update { it.copy(showClearPcConfirm = false) }
        connectionManager.sendClearPcInput()
        _uiMessages.tryEmit("Sent Clear PC Input command")
    }

    // --- Keyboard ---

    fun updateKeyboardText(newText: String) {
        val oldText = _keyboardText.value
        _keyboardText.value = newText
        if (_liveTypingEnabled.value) {
            connectionManager.sendLiveDiff(oldText, newText)
        }
    }

    fun toggleLiveTyping(enabled: Boolean) {
        _liveTypingEnabled.value = enabled
        viewModelScope.launch { settingsStore.setLiveTypingDefault(enabled) }
    }

    fun clearLocalKeyboardText() {
        _keyboardText.value = ""
    }

    fun formatKeyboardText(style: TextFormatStyle) {
        val formatted = applyTextFormat(_keyboardText.value, style)
        updateKeyboardText(formatted)
    }

    fun sendKeyboardText(selectedOnlyText: String? = null) {
        val text = (selectedOnlyText ?: _keyboardText.value)
        if (text.isBlank()) {
            _uiMessages.tryEmit("Enter text before sending")
            return
        }
        viewModelScope.launch {
            sendToPcInternal(
                rawText = text,
                source = MessageSources.KEYBOARD,
                forceClipboard = false
            )
            if (selectedOnlyText == null && !_liveTypingEnabled.value) {
                _keyboardText.value = ""
            }
        }
    }

    fun sendSpecialKey(key: String) {
        connectionManager.sendKeyCommand(key)
    }

    // --- Voice Dictation ---

    fun startOrResumeVoice() {
        val lang = settings.value.voiceLanguageTag
        voiceManager.start(languageTag = lang, continuous = _continuousDictation.value)
    }

    fun pauseVoice() {
        voiceManager.pause()
    }

    fun stopVoice() {
        voiceManager.stop()
    }

    fun setContinuousDictation(enabled: Boolean) {
        _continuousDictation.value = enabled
    }

    fun setAutoSendVoice(enabled: Boolean) {
        _autoSendVoice.value = enabled
    }

    fun updateVoiceTranscript(newText: String) {
        _voiceTranscript.value = newText
    }

    fun insertVoiceToken(token: String) {
        val current = _voiceTranscript.value
        val next = if (token == "\n" || token == "\n\n" || current.isEmpty() || current.endsWith("\n")) {
            current + token
        } else {
            current.trimEnd() + token + " "
        }
        _voiceTranscript.value = next
        if (_autoSendVoice.value) {
            viewModelScope.launch {
                sendToPcInternal(rawText = token, source = MessageSources.VOICE, forceClipboard = false)
            }
        }
    }

    fun sendVoiceTranscript() {
        val text = _voiceTranscript.value.trim()
        if (text.isEmpty()) return
        viewModelScope.launch {
            sendToPcInternal(rawText = text, source = MessageSources.VOICE, forceClipboard = false)
            _voiceTranscript.value = ""
        }
    }

    fun clearVoiceTranscript() {
        _voiceTranscript.value = ""
    }

    // --- Image Scanner (OCR) ---

    fun createCameraCaptureFile(): File {
        val dir = File(getApplication<Application>().cacheDir, "captures").apply { mkdirs() }
        return File(dir, "scan_${System.currentTimeMillis()}.jpg")
    }

    fun addScannedImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _scannerState.update { state ->
            state.copy(selectedImages = state.selectedImages + uris, errorMessage = null)
        }
    }

    fun removeScannedImage(index: Int) {
        _scannerState.update { state ->
            if (index !in state.selectedImages.indices) return@update state
            val updated = state.selectedImages.toMutableList().apply { removeAt(index) }
            state.copy(selectedImages = updated)
        }
    }

    fun moveScannedImage(fromIndex: Int, toIndex: Int) {
        _scannerState.update { state ->
            if (fromIndex !in state.selectedImages.indices || toIndex !in state.selectedImages.indices) {
                return@update state
            }
            val updated = state.selectedImages.toMutableList()
            val item = updated.removeAt(fromIndex)
            updated.add(toIndex, item)
            state.copy(selectedImages = updated)
        }
    }

    fun openPdfForSelection(uri: Uri) {
        viewModelScope.launch {
            _scannerState.update { it.copy(isRenderingPdf = true, errorMessage = null) }
            PdfDocumentHelper.inspectPdf(getApplication(), uri)
                .onSuccess { info ->
                    _scannerState.update {
                        it.copy(
                            pdfPickerUri = uri,
                            pdfDisplayName = info.displayName,
                            pdfPageCount = info.pageCount,
                            isRenderingPdf = false
                        )
                    }
                }
                .onFailure { err ->
                    _scannerState.update {
                        it.copy(
                            isRenderingPdf = false,
                            errorMessage = err.message ?: "Could not open PDF file"
                        )
                    }
                }
        }
    }

    fun dismissPdfPicker() {
        _scannerState.update {
            it.copy(
                pdfPickerUri = null,
                pdfDisplayName = "",
                pdfPageCount = 0,
                isRenderingPdf = false
            )
        }
    }

    fun addPdfPages(pageIndices: List<Int>) {
        val pdfUri = _scannerState.value.pdfPickerUri ?: return
        if (pageIndices.isEmpty()) return
        viewModelScope.launch {
            _scannerState.update { it.copy(isRenderingPdf = true, errorMessage = null) }
            val renderedUris = mutableListOf<Uri>()
            var failureMessage: String? = null
            for (pageIndex in pageIndices.sorted()) {
                val res = PdfDocumentHelper.renderPdfPageToCacheFile(getApplication(), pdfUri, pageIndex)
                res.onSuccess { renderedUris.add(it) }
                    .onFailure { err -> failureMessage = err.message ?: "Failed to render PDF page ${pageIndex + 1}" }
            }
            _scannerState.update { state ->
                state.copy(
                    selectedImages = state.selectedImages + renderedUris,
                    pdfPickerUri = null,
                    pdfDisplayName = "",
                    pdfPageCount = 0,
                    isRenderingPdf = false,
                    errorMessage = failureMessage
                )
            }
            if (renderedUris.isNotEmpty()) {
                _uiMessages.tryEmit("Added ${renderedUris.size} PDF page${if (renderedUris.size == 1) "" else "s"}")
            }
        }
    }

    fun cropAndAddPdfPage(pageIndex: Int) {
        val pdfUri = _scannerState.value.pdfPickerUri ?: return
        viewModelScope.launch {
            _scannerState.update { it.copy(isRenderingPdf = true, errorMessage = null) }
            PdfDocumentHelper.renderPdfPageToCacheFile(getApplication(), pdfUri, pageIndex)
                .onSuccess { renderedUri ->
                    _scannerState.update {
                        it.copy(
                            isRenderingPdf = false,
                            croppingImageIndex = null,
                            croppingSourceUri = renderedUri,
                            croppingTitle = "Crop PDF Page ${pageIndex + 1}"
                        )
                    }
                }
                .onFailure { err ->
                    _scannerState.update {
                        it.copy(
                            isRenderingPdf = false,
                            errorMessage = err.message ?: "Failed to render PDF page ${pageIndex + 1}"
                        )
                    }
                }
        }
    }

    fun openCropForSelectedImage(index: Int) {
        val state = _scannerState.value
        if (index !in state.selectedImages.indices) return
        _scannerState.update {
            it.copy(
                croppingImageIndex = index,
                croppingSourceUri = state.selectedImages[index],
                croppingTitle = "Crop Image #${index + 1}"
            )
        }
    }

    fun applyCroppedImage(croppedUri: Uri) {
        val wasDirectPdfCrop = _scannerState.value.croppingImageIndex == null
        _scannerState.update { state ->
            val idx = state.croppingImageIndex
            val updatedImages = if (idx != null && idx in state.selectedImages.indices) {
                state.selectedImages.toMutableList().apply { set(idx, croppedUri) }
            } else {
                state.selectedImages + croppedUri
            }
            state.copy(
                selectedImages = updatedImages,
                pdfPickerUri = if (wasDirectPdfCrop) null else state.pdfPickerUri,
                pdfDisplayName = if (wasDirectPdfCrop) "" else state.pdfDisplayName,
                pdfPageCount = if (wasDirectPdfCrop) 0 else state.pdfPageCount,
                croppingImageIndex = null,
                croppingSourceUri = null,
                croppingTitle = "Crop Image"
            )
        }
        _uiMessages.tryEmit(if (wasDirectPdfCrop) "Cropped PDF page added" else "Crop applied")
    }

    fun dismissCropDialog() {
        _scannerState.update {
            it.copy(
                croppingImageIndex = null,
                croppingSourceUri = null,
                croppingTitle = "Crop Image"
            )
        }
    }

    fun clearScannerSession() {
        _scannerState.value = ScannerUiState()
    }

    fun updateExtractedText(text: String) {
        _scannerState.update { it.copy(extractedText = text) }
    }

    fun formatExtractedText(style: TextFormatStyle) {
        _scannerState.update { it.copy(extractedText = applyTextFormat(it.extractedText, style)) }
    }

    fun runOcrOnSelectedImages() {
        val uris = _scannerState.value.selectedImages
        if (uris.isEmpty()) {
            _uiMessages.tryEmit("Capture a photo or pick an image first")
            return
        }
        val lang = currentOcrLanguage()
        viewModelScope.launch {
            val needsDownload = lang.tessDataCode != null && !ocrEngine.isTessModelDownloaded(lang)
            _scannerState.update {
                it.copy(
                    isProcessing = true,
                    isDownloadingModel = needsDownload,
                    errorMessage = null
                )
            }
            val result = ocrEngine.extractFromImages(uris, lang)
            result.onSuccess { pages ->
                val combined = OcrEngine.combinePages(pages)
                _scannerState.update {
                    it.copy(
                        isProcessing = false,
                        isDownloadingModel = false,
                        extractedText = combined,
                        lastPageCount = pages.size,
                        errorMessage = if (combined.isBlank()) "No readable text found in the selected image(s)." else null
                    )
                }
            }.onFailure { err ->
                _scannerState.update {
                    it.copy(
                        isProcessing = false,
                        isDownloadingModel = false,
                        errorMessage = err.message ?: "OCR extraction failed"
                    )
                }
            }
        }
    }

    fun sendScannedText(selectedSlice: String? = null) {
        val text = (selectedSlice ?: _scannerState.value.extractedText).trim()
        if (text.isEmpty()) {
            _uiMessages.tryEmit("No extracted text to send")
            return
        }
        viewModelScope.launch {
            sendToPcInternal(
                rawText = text,
                source = MessageSources.OCR,
                forceClipboard = text.length > 150
            )
        }
    }

    fun isOcrModelReady(language: OcrLanguage): Boolean = ocrEngine.isTessModelDownloaded(language)

    fun downloadOcrLanguagePack(language: OcrLanguage) {
        viewModelScope.launch {
            _scannerState.update { it.copy(isDownloadingModel = true) }
            ocrEngine.downloadTessModel(language)
                .onSuccess {
                    _scannerState.update { it.copy(isDownloadingModel = false) }
                    _uiMessages.tryEmit("${language.displayName} offline pack downloaded")
                }
                .onFailure { err ->
                    _scannerState.update { it.copy(isDownloadingModel = false) }
                    _uiMessages.tryEmit(err.message ?: "Download failed")
                }
        }
    }

    // --- History ---

    fun resendHistoryItem(item: HistoryEntity) {
        viewModelScope.launch {
            sendToPcInternal(
                rawText = item.content,
                source = item.source,
                forceClipboard = item.content.length > settings.value.clipboardPasteThreshold
            )
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { historyRepo.deleteItem(id) }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            historyRepo.clearAll()
            _uiMessages.tryEmit("History cleared")
        }
    }

    // --- Settings ---

    fun setTransportMode(mode: TransportMode) {
        viewModelScope.launch {
            settingsStore.setTransportMode(mode)
            val current = settings.value
            val paired = current.pairedPc
            if (paired != null && current.autoReconnect) {
                connectionManager.connect(
                    pairing = paired,
                    mode = mode,
                    relayOverride = current.customRelayUrl,
                    autoReconnect = current.autoReconnect
                )
            }
        }
    }

    fun setCustomRelayUrl(url: String) {
        val normalized = PcConnectionManager.normalizeRelayUrl(url)
        viewModelScope.launch {
            settingsStore.setCustomRelayUrl(normalized)
            val current = settings.value
            val paired = current.pairedPc
            if (paired != null) {
                val updated = if (normalized.isNotBlank()) paired.copy(relayUrl = normalized) else paired
                settingsStore.savePairedPc(updated)
                connectionManager.connect(
                    pairing = updated,
                    mode = current.transportMode,
                    relayOverride = normalized,
                    autoReconnect = current.autoReconnect
                )
                _uiMessages.tryEmit(
                    if (normalized.isNotBlank()) "Saved Relay URL — connecting cross-network"
                    else "Relay URL cleared"
                )
            } else {
                _uiMessages.tryEmit("Relay URL saved")
            }
        }
    }

    fun setAutoReconnect(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAutoReconnect(enabled) }
    }

    fun setClipboardThreshold(chars: Int) {
        viewModelScope.launch { settingsStore.setClipboardThreshold(chars) }
    }

    fun setVoiceLanguage(tag: String) {
        viewModelScope.launch { settingsStore.setVoiceLanguage(tag) }
    }

    fun setOcrLanguage(code: String) {
        viewModelScope.launch { settingsStore.setOcrLanguage(code) }
    }

    fun setTranslationConfig(enabled: Boolean, sourceCode: String, targetCode: String) {
        viewModelScope.launch { settingsStore.setTranslationConfig(enabled, sourceCode, targetCode) }
    }

    fun setThemePreference(preference: ThemePreference) {
        viewModelScope.launch { settingsStore.setThemePreference(preference) }
    }

    fun setAppendNewline(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAppendNewline(enabled) }
    }

    fun currentOcrLanguage(): OcrLanguage {
        val code = settings.value.ocrLanguageCode
        return OcrLanguage.entries.firstOrNull { it.code == code } ?: OcrLanguage.ENGLISH
    }

    // --- Shared Send Pipeline ---

    private suspend fun sendToPcInternal(
        rawText: String,
        source: String,
        forceClipboard: Boolean
    ) {
        val cfg = settings.value
        val pcName = cfg.pairedPc?.pcName ?: "Unpaired PC"

        val finalText = if (cfg.translationEnabled && cfg.translationSourceCode != cfg.translationTargetCode) {
            _isTranslating.value = true
            val translated = TranslatorEngine.translateText(
                text = rawText,
                sourceCode = cfg.translationSourceCode,
                targetCode = cfg.translationTargetCode
            )
            _isTranslating.value = false
            translated.getOrElse { err ->
                _uiMessages.tryEmit("Translation failed (${err.message}); sending original text")
                rawText
            }
        } else {
            rawText
        }

        val messageId = connectionManager.sendTextCommit(
            text = finalText,
            source = source,
            appendNewline = cfg.appendNewlineOnSend && source != MessageSources.VOICE,
            useClipboardPaste = forceClipboard,
            clipboardThreshold = cfg.clipboardPasteThreshold
        )

        val trimmedLog = finalText.trim()
        if (trimmedLog.isNotEmpty()) {
            historyRepo.recordMessage(
                messageId = messageId,
                content = trimmedLog,
                source = source,
                targetPcName = pcName,
                languageTag = if (source == MessageSources.OCR) cfg.ocrLanguageCode else cfg.voiceLanguageTag,
                delivered = connectionState.value.status == com.example.data.network.ConnectionStatus.CONNECTED
            )
        }

        if (connectionState.value.status != com.example.data.network.ConnectionStatus.CONNECTED) {
            _uiMessages.tryEmit("Queued for delivery once PC reconnects")
        } else if (source != MessageSources.VOICE) {
            _uiMessages.tryEmit("Sent to $pcName")
        }
    }

    override fun onCleared() {
        super.onCleared()
        networkCallback?.let { cb ->
            runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
        internetCallback?.let { cb ->
            runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
        }
        internetCallback = null
        voiceManager.destroy()
        connectionManager.disconnect()
    }

    companion object {
        fun applyTextFormat(input: String, style: TextFormatStyle): String {
            return when (style) {
                TextFormatStyle.TRIM -> input.lines().joinToString("\n") { it.trim() }.trim()
                TextFormatStyle.UPPERCASE -> input.uppercase()
                TextFormatStyle.LOWERCASE -> input.lowercase()
                TextFormatStyle.TITLE_CASE -> input.trim().lowercase().split(Regex("(?<=\\s)|(?=\\s)")).joinToString("") { token ->
                    if (token.isNotBlank()) token.replaceFirstChar { it.titlecase() } else token
                }
                TextFormatStyle.BULLET_LINES -> input.lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .joinToString("\n") { line ->
                        if (line.startsWith("• ")) line else "• $line"
                    }
            }
        }
    }
}
