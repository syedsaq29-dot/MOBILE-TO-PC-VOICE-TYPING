package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.local.TransportMode
import com.example.data.ocr.OcrLanguage
import com.example.data.ocr.TranslatorEngine
import com.example.data.voice.VoiceDictationManager
import com.example.ui.components.AtmosphericBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.NexvoraLogoMark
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

    AtmosphericBackground {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("settings_title")
                )

                GlassCard(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                    Text("Connection & Relay", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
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

                    Spacer(Modifier.height(8.dp))

                    OutlinedTextField(
                        value = relayUrlDraft,
                        onValueChange = { relayUrlDraft = it },
                        label = { Text("Relay URL (for Mobile Data ↔ PC Ethernet)") },
                        placeholder = { Text("wss://your-relay.onrender.com/ws") },
                        supportingText = { Text("Pair once on same network. Adding a deployed relay-server URL lets phone & PC connect across different networks with AES-256 encryption.") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        FilledTonalButton(
                            onClick = { onSetCustomRelayUrl(relayUrlDraft) },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Save Relay URL")
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    SettingsSwitchRow(
                        title = "Auto-Reconnect (No Re-Pairing)",
                        subtitle = "Remembers your PC forever and auto-discovers IP changes on offline Wi-Fi or mobile hotspot",
                        checked = settings.autoReconnect,
                        onCheckedChange = onSetAutoReconnect
                    )

                    if (settings.pairedPc != null) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { showUnpairConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            shape = RoundedCornerShape(14.dp),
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

                GlassCard(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                    Text("PC Typing Behavior", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))

                    SettingsSwitchRow(
                        title = "Live Typing by Default",
                        subtitle = "Stream characters immediately while typing",
                        checked = settings.liveTypingDefault,
                        onCheckedChange = onSetLiveTypingDefault
                    )
                    Spacer(Modifier.height(6.dp))
                    SettingsSwitchRow(
                        title = "Append Enter After Send",
                        subtitle = "Automatically press Enter on PC after sending text",
                        checked = settings.appendNewlineOnSend,
                        onCheckedChange = onSetAppendNewline
                    )

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Clipboard Paste Threshold: ${settings.clipboardPasteThreshold} chars",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Longer texts use fast clipboard paste on PC.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = settings.clipboardPasteThreshold.toFloat(),
                        onValueChange = { onSetClipboardThreshold(it.roundToInt()) },
                        valueRange = 50f..1000f
                    )
                }

                GlassCard(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                    Text("Voice, OCR & Translation", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))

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
                            FilledTonalButton(onClick = { voiceMenuOpen = true }, shape = RoundedCornerShape(14.dp)) { Text("Change") }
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

                    Spacer(Modifier.height(10.dp))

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
                            FilledTonalButton(onClick = { ocrMenuOpen = true }, shape = RoundedCornerShape(14.dp)) { Text("Change") }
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

                    Spacer(Modifier.height(10.dp))

                    listOf(OcrLanguage.KANNADA, OcrLanguage.URDU).forEach { pack ->
                        val ready = isOcrModelReady(pack)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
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
                                FilledTonalButton(onClick = { onDownloadOcrModel(pack) }, shape = RoundedCornerShape(14.dp)) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Download")
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))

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
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { srcTransMenuOpen = true },
                                    shape = RoundedCornerShape(14.dp),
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
                                    shape = RoundedCornerShape(14.dp),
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

                GlassCard(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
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

                GlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Keyboard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("PC Shortcuts & Troubleshooting", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "• Click inside Word, Notepad, Excel, Chrome, or WhatsApp on Windows before sending.\n" +
                            "• Allow TCP 49215 and UDP 49216 in Windows Firewall on Private networks.\n" +
                            "• Elevated Windows admin tools block non-admin keyboard injection by Windows UIPI design.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "AES-256-GCM end-to-end encryption protects every packet. OCR runs locally on-device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                GlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        NexvoraLogoMark(size = 36.dp)
                        Column {
                            Text(
                                "About NEXVORA",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Connect Beyond Limits. • v${com.example.BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "NEXVORA connects your Android device to NEXVORA Desktop over encrypted WebSockets with real-time typing, voice dictation, and offline ML Kit + Tesseract OCR.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
