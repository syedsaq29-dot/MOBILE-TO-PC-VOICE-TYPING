package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.automirrored.rounded.KeyboardTab
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.network.ConnectionStatus
import com.example.data.network.ConnectionUiState
import com.example.data.protocol.ProtocolKeys
import com.example.ui.components.AtmosphericBackground
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.GlassCard
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.viewmodel.TextFormatStyle

@Composable
fun KeyboardScreen(
    settings: AppSettings,
    connectionState: ConnectionUiState,
    keyboardText: String,
    liveTypingEnabled: Boolean,
    isTranslating: Boolean,
    onTextChanged: (String) -> Unit,
    onToggleLiveTyping: (Boolean) -> Unit,
    onSendText: (String?) -> Unit,
    onClearLocalText: () -> Unit,
    onFormatText: (TextFormatStyle) -> Unit,
    onSendSpecialKey: (String) -> Unit,
    onRequestClearPcInput: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var textFieldValue by remember { mutableStateOf(TextFieldValue(keyboardText)) }

    LaunchedEffect(keyboardText) {
        if (textFieldValue.text != keyboardText) {
            textFieldValue = TextFieldValue(
                text = keyboardText,
                selection = TextRange(keyboardText.length)
            )
        }
    }

    val selectedText = remember(textFieldValue) {
        val sel = textFieldValue.selection
        if (!sel.collapsed) {
            val start = minOf(sel.start, sel.end).coerceIn(0, textFieldValue.text.length)
            val end = maxOf(sel.start, sel.end).coerceIn(0, textFieldValue.text.length)
            textFieldValue.text.substring(start, end)
        } else {
            ""
        }
    }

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
                ConnectionStatusPill(
                    connectionState = connectionState,
                    pcName = settings.pairedPc?.pcName
                )

                GlassCard(
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Live typing",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Stream characters to PC as you type",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = liveTypingEnabled,
                            onCheckedChange = onToggleLiveTyping,
                            modifier = Modifier.testTag("live_typing_switch")
                        )
                    }
                }

                if (settings.translationEnabled && settings.translationSourceCode != settings.translationTargetCode) {
                    AssistChip(
                        onClick = {},
                        label = {
                            Text("Auto-translate: ${settings.translationSourceCode.uppercase()} -> ${settings.translationTargetCode.uppercase()}")
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )
                }

                GlassCard(
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = textFieldValue,
                        onValueChange = { next ->
                            textFieldValue = next
                            if (next.text != keyboardText) {
                                onTextChanged(next.text)
                            }
                        },
                        placeholder = { Text("Type here to send to your PC…") },
                        minLines = 6,
                        maxLines = 12,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp)
                            .testTag("keyboard_text_input")
                    )

                    val deliveryColor = when {
                        connectionState.pcTypingPaused -> StatusAmber
                        connectionState.status == ConnectionStatus.CONNECTED -> StatusGreen
                        connectionState.status == ConnectionStatus.CONNECTING ||
                            connectionState.status == ConnectionStatus.RECONNECTING -> StatusAmber
                        else -> StatusRed
                    }
                    val deliveryLabel = when {
                        connectionState.pcTypingPaused -> "Paused on PC"
                        connectionState.status == ConnectionStatus.CONNECTED && liveTypingEnabled ->
                            "Live streaming to PC"
                        connectionState.status == ConnectionStatus.CONNECTED ->
                            "Ready · ${connectionState.activePcWindow.ifBlank { "Active App" }}"
                        connectionState.status == ConnectionStatus.CONNECTING -> "Connecting…"
                        connectionState.status == ConnectionStatus.RECONNECTING -> "Reconnecting…"
                        else -> "Offline · Queued locally"
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .testTag("keyboard_delivery_status"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(deliveryColor)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = deliveryLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Button(
                        onClick = { onSendText(null) },
                        enabled = keyboardText.isNotBlank() && !isTranslating,
                        shape = RoundedCornerShape(12.dp),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("keyboard_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isTranslating) "Translating…" else "Send to PC")
                    }

                    if (selectedText.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        FilledTonalButton(
                            onClick = { onSendText(selectedText) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("keyboard_send_selected_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Send Selected")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onSendSpecialKey(ProtocolKeys.BACKSPACE) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("key_backspace")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Backspace")
                    }
                    FilledTonalButton(
                        onClick = { onSendSpecialKey(ProtocolKeys.ENTER) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("key_enter")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardReturn, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Enter")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { clipboard.setText(AnnotatedString(keyboardText)) },
                        enabled = keyboardText.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy")
                    }
                    OutlinedButton(
                        onClick = {
                            val pasted = clipboard.getText()?.text.orEmpty()
                            if (pasted.isNotEmpty()) {
                                onTextChanged(keyboardText + pasted)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Paste")
                    }
                    OutlinedButton(
                        onClick = onClearLocalText,
                        enabled = keyboardText.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("keyboard_clear_local_button")
                    ) {
                        Icon(Icons.Rounded.ClearAll, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear")
                    }
                }

                Text(
                    "Keys & Formatting",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KeyPill("Tab", Icons.AutoMirrored.Rounded.KeyboardTab) { onSendSpecialKey(ProtocolKeys.TAB) }
                    KeyPill("Space", Icons.Rounded.SpaceBar) { onSendSpecialKey(ProtocolKeys.SPACE) }
                    KeyPill("Select All", Icons.Rounded.SelectAll) { onSendSpecialKey(ProtocolKeys.SELECT_ALL) }
                    KeyPill("Undo", Icons.AutoMirrored.Rounded.Undo) { onSendSpecialKey(ProtocolKeys.UNDO) }
                    KeyPill("Clear PC", Icons.Rounded.DeleteSweep) { onRequestClearPcInput() }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = false, onClick = { onFormatText(TextFormatStyle.TRIM) }, label = { Text("Trim Spaces") })
                    FilterChip(selected = false, onClick = { onFormatText(TextFormatStyle.TITLE_CASE) }, label = { Text("Title Case") })
                    FilterChip(selected = false, onClick = { onFormatText(TextFormatStyle.UPPERCASE) }, label = { Text("UPPERCASE") })
                    FilterChip(selected = false, onClick = { onFormatText(TextFormatStyle.LOWERCASE) }, label = { Text("lowercase") })
                    FilterChip(selected = false, onClick = { onFormatText(TextFormatStyle.BULLET_LINES) }, label = { Text("• Bullets") })
                }
            }
        }
    }
}

@Composable
private fun KeyPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier
            .height(48.dp)
            .testTag("key_${label.lowercase().replace(" ", "_")}")
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label)
    }
}
