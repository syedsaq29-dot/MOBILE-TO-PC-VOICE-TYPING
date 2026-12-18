package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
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
import com.example.ui.components.GradientActionButton
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.BrandViolet
import com.example.ui.theme.GradientKeyboard
import com.example.ui.theme.GradientPrimaryCta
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

    AtmosphericBackground(accentColors = listOf(BrandBlue, BrandCyan, BrandViolet)) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ConnectionStatusPill(
                    connectionState = connectionState,
                    pcName = settings.pairedPc?.pcName
                )

                GlassCard(
                    cornerRadius = 20.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Live Typing Mode",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Stream characters to your PC as you type",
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
                            Text("Auto-Translate: ${settings.translationSourceCode.uppercase()} -> ${settings.translationTargetCode.uppercase()}")
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    )
                }

                GlassCard(
                    cornerRadius = 24.dp,
                    contentPadding = PaddingValues(14.dp),
                    borderColors = listOf(BrandBlue.copy(alpha = 0.25f), BrandCyan.copy(alpha = 0.25f)),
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
                        label = { Text("Wireless Keyboard Editor") },
                        placeholder = { Text("Type with your phone keyboard…") },
                        minLines = 6,
                        maxLines = 12,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BrandBlue,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 190.dp)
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
                        connectionState.pcTypingPaused -> "Delivery Paused on PC"
                        connectionState.status == ConnectionStatus.CONNECTED && liveTypingEnabled ->
                            "Delivery: Live Streaming to PC"
                        connectionState.status == ConnectionStatus.CONNECTED ->
                            "Delivery: Ready (${connectionState.activePcWindow.ifBlank { "Active App" }})"
                        connectionState.status == ConnectionStatus.CONNECTING -> "Delivery: Connecting to PC…"
                        connectionState.status == ConnectionStatus.RECONNECTING -> "Delivery: Reconnecting…"
                        else -> "Delivery: Offline (Messages queued safely)"
                    }
                    androidx.compose.material3.Surface(
                        color = deliveryColor.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .testTag("keyboard_delivery_status")
                    ) {
                        Text(
                            text = deliveryLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = deliveryColor,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }

                    Spacer(Modifier.size(12.dp))

                    GradientActionButton(
                        text = if (isTranslating) "Translating…" else "Send to PC",
                        icon = Icons.AutoMirrored.Rounded.Send,
                        gradientColors = GradientPrimaryCta,
                        enabled = keyboardText.isNotBlank() && !isTranslating,
                        onClick = { onSendText(null) },
                        height = 56.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("keyboard_send_button")
                    )

                    if (selectedText.isNotEmpty()) {
                        Spacer(Modifier.size(8.dp))
                        GradientActionButton(
                            text = "Send Selected Text",
                            icon = Icons.AutoMirrored.Rounded.Send,
                            gradientColors = GradientKeyboard,
                            onClick = { onSendText(selectedText) },
                            height = 48.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("keyboard_send_selected_button")
                        )
                    }
                }

                // Backspace, Enter, Clear, Copy, Paste Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onSendSpecialKey(ProtocolKeys.BACKSPACE) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("key_backspace")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Backspace")
                    }
                    FilledTonalButton(
                        onClick = { onSendSpecialKey(ProtocolKeys.ENTER) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("key_enter")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardReturn, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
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
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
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
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Paste")
                    }
                    OutlinedButton(
                        onClick = onClearLocalText,
                        enabled = keyboardText.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("keyboard_clear_local_button")
                    ) {
                        Icon(Icons.Rounded.ClearAll, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear")
                    }
                }

                Text("More PC Keys & Formatting", style = MaterialTheme.typography.titleSmall)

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
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier.testTag("key_${label.lowercase().replace(" ", "_")}")
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label)
    }
}
