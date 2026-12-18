package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.local.TransportMode
import com.example.data.ocr.OcrLanguage
import com.example.data.ocr.TranslatorEngine
import com.example.data.voice.VoiceDictationManager
import com.example.ui.theme.ThemePreference
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppSettings,
    isOcrModelReady: (OcrLanguage) -> Boolean,
    onDownloadOcrModel: (OcrLanguage) -> Unit,
    onSetTransportMode: (TransportMode) -> Unit,
    onSetCustomRelayUrl: (String) -> Unit,
    onSetAutoReconnect: (Boolean) -> Unit,
    onSetLiveTypingDefault: (Boolean) -> Unit,
    onSetAppendNewline: (Boolean) -> Unit,
    onSetClipboardThreshold: (Int) -> Unit,
    onSetVoiceLanguage: (String) -> Unit,
    onSetOcrLanguage: (String) -> Unit,
    onSetTranslationConfig: (Boolean, String, String) -> Unit,
    onSetThemePreference: (ThemePreference) -> Unit,
    onUnpairPc: () -> Unit
) {
    var relayUrlDraft by remember(settings.customRelayUrl) { mutableStateOf(settings.customRelayUrl) }
    var voiceMenuOpen by remember { mutableStateOf(false) }
    var ocrMenuOpen by remember { mutableStateOf(false) }
    var srcTransMenuOpen by remember { mutableStateOf(false) }
    var dstTransMenuOpen by remember { mutableStateOf(false) }
    var showUnpairConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "Settings",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.testTag("settings_title")
            )

            // Connection & Transport
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Connection & Relay", style = MaterialTheme.typography.titleMedium)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            TransportMode.AUTO to "Auto",
                            TransportMode.LAN_ONLY to "Wi-Fi LAN",
                            TransportMode.RELAY_ONLY to "Relay"
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = settings.transportMode == mode,
                                onClick = { onSetTransportMode(mode) },
                                label = { Text(label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = relayUrlDraft,
                        onValueChange = { relayUrlDraft = it },
                        label = { Text("Internet Relay WebSocket URL (optional)") },
                        placeholder = { Text("wss://your-relay.example.com/ws") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        FilledTonalButton(onClick = { onSetCustomRelayUrl(relayUrlDraft) }) {
                            Text("Save Relay URL")
                        }
                    }

                    SettingsSwitchRow(
                        title = "Auto-Reconnect",
                        subtitle = "Automatically recover connection after Wi-Fi interruptions",
                        checked = settings.autoReconnect,
                        onCheckedChange = onSetAutoReconnect
                    )

                    if (settings.pairedPc != null) {
                        OutlinedButton(
                            onClick = { showUnpairConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_unpair_button")
                        ) {
                            Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Unpair ${settings.pairedPc.pcName}")
                        }
                    }
                }
            }

            // Typing & Transfer
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("PC Typing Behavior", style = MaterialTheme.typography.titleMedium)

                    SettingsSwitchRow(
                        title = "Live Typing by Default",
                        subtitle = "Stream characters immediately while typing on Keyboard tab",
                        checked = settings.liveTypingDefault,
                        onCheckedChange = onSetLiveTypingDefault
                    )
                    SettingsSwitchRow(
                        title = "Append Enter After Send",
                        subtitle = "Automatically press Enter on PC after sending text",
                        checked = settings.appendNewlineOnSend,
                        onCheckedChange = onSetAppendNewline
                    )

                    Column {
                        Text(
                            text = "Clipboard Paste Threshold: ${settings.clipboardPasteThreshold} chars",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Longer messages use fast clipboard paste on PC for reliable multi-paragraph insertion.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = settings.clipboardPasteThreshold.toFloat(),
                            onValueChange = { onSetClipboardThreshold(it.roundToInt()) },
                            valueRange = 50f..1000f
                        )
                    }
                }
            }

            // Languages & Translation
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Voice, OCR & Translation", style = MaterialTheme.typography.titleMedium)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Default Voice Language", style = MaterialTheme.typography.titleSmall)
                            Text(
                                VoiceDictationManager.defaultLanguages
                                    .firstOrNull { it.tag == settings.voiceLanguageTag }?.label
                                    ?: settings.voiceLanguageTag,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box {
                            FilledTonalButton(onClick = { voiceMenuOpen = true }) { Text("Change") }
                            DropdownMenu(expanded = voiceMenuOpen, onDismissRequest = { voiceMenuOpen = false }) {
                                VoiceDictationManager.defaultLanguages.forEach { lang ->
                                    DropdownMenuItem(
                                        text = { Text(lang.label) },
                                        onClick = {
                                            onSetVoiceLanguage(lang.tag)
                                            voiceMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val activeOcr = OcrLanguage.entries.firstOrNull { it.code == settings.ocrLanguageCode }
                            ?: OcrLanguage.ENGLISH
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Default OCR Language", style = MaterialTheme.typography.titleSmall)
                            Text(
                                activeOcr.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box {
                            FilledTonalButton(onClick = { ocrMenuOpen = true }) { Text("Change") }
                            DropdownMenu(expanded = ocrMenuOpen, onDismissRequest = { ocrMenuOpen = false }) {
                                OcrLanguage.entries.forEach { lang ->
                                    DropdownMenuItem(
                                        text = { Text(lang.displayName) },
                                        onClick = {
                                            onSetOcrLanguage(lang.code)
                                            ocrMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Offline Kannada & Urdu OCR Pack Manager
                    listOf(OcrLanguage.KANNADA, OcrLanguage.URDU).forEach { pack ->
                        val ready = isOcrModelReady(pack)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${pack.displayName} Offline OCR Pack",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            if (ready) {
                                Text(
                                    "Installed",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                FilledTonalButton(onClick = { onDownloadOcrModel(pack) }) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Download")
                                }
                            }
                        }
                    }

                    SettingsSwitchRow(
                        title = "Translate Before Sending",
                        subtitle = "Translate keyboard, voice, or OCR text locally before typing on PC",
                        checked = settings.translationEnabled,
                        onCheckedChange = { enabled ->
                            onSetTranslationConfig(
                                enabled,
                                settings.translationSourceCode,
                                settings.translationTargetCode
                            )
                        }
                    )

                    if (settings.translationEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { srcTransMenuOpen = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val label = TranslatorEngine.supportedLanguages
                                        .firstOrNull { it.code == settings.translationSourceCode }?.label
                                        ?: settings.translationSourceCode
                                    Text("From: $label")
                                }
                                DropdownMenu(
                                    expanded = srcTransMenuOpen,
                                    onDismissRequest = { srcTransMenuOpen = false }
                                ) {
                                    TranslatorEngine.supportedLanguages.forEach { opt ->
                                        DropdownMenuItem(
                                            text = { Text(opt.label) },
                                            onClick = {
                                                onSetTranslationConfig(true, opt.code, settings.translationTargetCode)
                                                srcTransMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { dstTransMenuOpen = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val label = TranslatorEngine.supportedLanguages
                                        .firstOrNull { it.code == settings.translationTargetCode }?.label
                                        ?: settings.translationTargetCode
                                    Text("To: $label")
                                }
                                DropdownMenu(
                                    expanded = dstTransMenuOpen,
                                    onDismissRequest = { dstTransMenuOpen = false }
                                ) {
                                    TranslatorEngine.supportedLanguages.forEach { opt ->
                                        DropdownMenuItem(
                                            text = { Text(opt.label) },
                                            onClick = {
                                                onSetTranslationConfig(true, settings.translationSourceCode, opt.code)
                                                dstTransMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Appearance
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ThemePreference.SYSTEM to "System",
                            ThemePreference.LIGHT to "Light",
                            ThemePreference.DARK to "Dark"
                        ).forEach { (pref, label) ->
                            FilterChip(
                                selected = settings.themePreference == pref,
                                onClick = { onSetThemePreference(pref) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            // Keyboard shortcuts & Troubleshooting
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Keyboard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("PC Desktop Shortcuts", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "• Ctrl + Shift + P (on PC): Pause or resume remote typing\n" +
                            "• Click inside Word, Notepad, Chrome, Excel, or WhatsApp before sending\n" +
                            "• Elevated Windows apps (Task Manager / Admin CMD) block non-admin input by Windows UIPI security design.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.HelpOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Troubleshooting", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "1. Ensure both Android and Windows PC are on the same Wi-Fi (not Guest isolation) or enable Relay mode.\n" +
                            "2. Allow TCP port 49215 & UDP port 49216 in Windows Defender Firewall.\n" +
                            "3. If token mismatch occurs, click Rotate Key on PC Desktop and re-scan the QR code.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        Icons.Rounded.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Security & Privacy: All messages use authenticated WebSockets with AES-256-GCM end-to-end encryption. OCR images stay on your phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }

    if (showUnpairConfirm) {
        AlertDialog(
            onDismissRequest = { showUnpairConfirm = false },
            title = { Text("Unpair PC?") },
            text = { Text("This removes stored pairing tokens and encryption keys from this phone.") },
            confirmButton = {
                Button(
                    onClick = {
                        showUnpairConfirm = false
                        onUnpairPc()
                    }
                ) {
                    Text("Unpair")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showUnpairConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
