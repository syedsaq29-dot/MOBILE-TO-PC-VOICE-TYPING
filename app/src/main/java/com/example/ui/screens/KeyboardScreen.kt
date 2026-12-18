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
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.network.ConnectionUiState
import com.example.data.protocol.ProtocolKeys
import com.example.ui.components.ConnectionStatusPill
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
            ConnectionStatusPill(
                connectionState = connectionState,
                pcName = settings.pairedPc?.pcName
            )

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Live Typing Mode", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Characters appear on your PC as you type",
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

            OutlinedTextField(
                value = textFieldValue,
                onValueChange = { next ->
                    textFieldValue = next
                    if (next.text != keyboardText) {
                        onTextChanged(next.text)
                    }
                },
                label = { Text("Type or paste text for PC") },
                placeholder = { Text("Type with your phone keyboard…") },
                minLines = 6,
                maxLines = 12,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp)
                    .testTag("keyboard_text_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onSendText(null) },
                    enabled = keyboardText.isNotBlank() && !isTranslating,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("keyboard_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isTranslating) "Translating…" else "Send to PC")
                }

                if (selectedText.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = { onSendText(selectedText) },
                        modifier = Modifier.testTag("keyboard_send_selected_button")
                    ) {
                        Text("Send Selected")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(keyboardText))
                    },
                    enabled = keyboardText.isNotEmpty(),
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
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Paste")
                }
                OutlinedButton(
                    onClick = onClearLocalText,
                    enabled = keyboardText.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("keyboard_clear_local_button")
                ) {
                    Icon(Icons.Rounded.ClearAll, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Clear")
                }
            }

            Text("PC Keyboard Controls", style = MaterialTheme.typography.titleSmall)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KeyActionButton("Backspace", Icons.AutoMirrored.Rounded.Backspace) {
                    onSendSpecialKey(ProtocolKeys.BACKSPACE)
                }
                KeyActionButton("Enter", Icons.AutoMirrored.Rounded.KeyboardReturn) {
                    onSendSpecialKey(ProtocolKeys.ENTER)
                }
                KeyActionButton("Tab", Icons.AutoMirrored.Rounded.KeyboardTab) {
                    onSendSpecialKey(ProtocolKeys.TAB)
                }
                KeyActionButton("Space", Icons.Rounded.SpaceBar) {
                    onSendSpecialKey(ProtocolKeys.SPACE)
                }
                KeyActionButton("Select All", Icons.Rounded.SelectAll) {
                    onSendSpecialKey(ProtocolKeys.SELECT_ALL)
                }
                KeyActionButton("Undo", Icons.AutoMirrored.Rounded.Undo) {
                    onSendSpecialKey(ProtocolKeys.UNDO)
                }
                KeyActionButton("Clear PC", Icons.Rounded.DeleteSweep) {
                    onRequestClearPcInput()
                }
            }

            Text("Quick Text Formatting", style = MaterialTheme.typography.titleSmall)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = false,
                    onClick = { onFormatText(TextFormatStyle.TRIM) },
                    label = { Text("Trim Spaces") }
                )
                FilterChip(
                    selected = false,
                    onClick = { onFormatText(TextFormatStyle.TITLE_CASE) },
                    label = { Text("Title Case") }
                )
                FilterChip(
                    selected = false,
                    onClick = { onFormatText(TextFormatStyle.UPPERCASE) },
                    label = { Text("UPPERCASE") }
                )
                FilterChip(
                    selected = false,
                    onClick = { onFormatText(TextFormatStyle.LOWERCASE) },
                    label = { Text("lowercase") }
                )
                FilterChip(
                    selected = false,
                    onClick = { onFormatText(TextFormatStyle.BULLET_LINES) },
                    label = { Text("• Bullet List") }
                )
            }
        }
    }
}

@Composable
private fun KeyActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier.testTag("key_${label.lowercase().replace(" ", "_")}")
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label)
    }
}
