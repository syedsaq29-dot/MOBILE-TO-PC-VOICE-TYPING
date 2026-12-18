package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.AppSettings
import com.example.data.network.ConnectionUiState
import com.example.data.voice.DictationState
import com.example.data.voice.VoiceDictationManager
import com.example.data.voice.VoiceUiState
import com.example.ui.components.AtmosphericBackground
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientActionButton
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.BrandPurple
import com.example.ui.theme.BrandViolet
import com.example.ui.theme.GradientVoice
import com.example.ui.theme.GradientVoiceTheme

@Composable
fun VoiceScreen(
    settings: AppSettings,
    connectionState: ConnectionUiState,
    voiceState: VoiceUiState,
    transcript: String,
    continuousDictation: Boolean,
    autoSendVoice: Boolean,
    onSelectLanguage: (String) -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onToggleContinuous: (Boolean) -> Unit,
    onToggleAutoSend: (Boolean) -> Unit,
    onTranscriptChanged: (String) -> Unit,
    onInsertToken: (String) -> Unit,
    onSendTranscript: () -> Unit,
    onClearTranscript: () -> Unit
) {
    val context = LocalContext.current
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) onStartOrResume()
    }

    var langMenuExpanded by remember { mutableStateOf(false) }
    val currentLangLabel = remember(settings.voiceLanguageTag) {
        VoiceDictationManager.defaultLanguages
            .firstOrNull { it.tag == settings.voiceLanguageTag }
            ?.label ?: settings.voiceLanguageTag
    }

    val isListening = voiceState.dictationState == DictationState.LISTENING
    val isPaused = voiceState.dictationState == DictationState.PAUSED

    val waveTransition = rememberInfiniteTransition(label = "voice_waves")
    val phase1 by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1900, easing = LinearEasing), RepeatMode.Restart),
        label = "wave1"
    )
    val phase2 by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "wave2"
    )

    AtmosphericBackground(accentColors = listOf(BrandViolet, BrandBlue, BrandPurple)) {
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

                if (!hasMicPermission) {
                    GlassCard(
                        cornerRadius = 22.dp,
                        borderColors = listOf(BrandViolet.copy(alpha = 0.4f), BrandBlue.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Microphone Permission Required",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Phone2PC uses your microphone solely for speech-to-text dictation. Audio is never stored.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        GradientActionButton(
                            text = "Grant Microphone Access",
                            icon = Icons.Rounded.Mic,
                            gradientColors = GradientVoiceTheme,
                            onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            modifier = Modifier.testTag("voice_grant_permission_button")
                        )
                    }
                }

                // Purple & Blue Voice Stage Card
                GlassCard(
                    cornerRadius = 28.dp,
                    contentPadding = PaddingValues(20.dp),
                    borderColors = listOf(BrandViolet.copy(alpha = 0.35f), BrandBlue.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box {
                            FilledTonalButton(
                                onClick = { langMenuExpanded = true },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("voice_language_button")
                            ) {
                                Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(currentLangLabel)
                            }
                            DropdownMenu(
                                expanded = langMenuExpanded,
                                onDismissRequest = { langMenuExpanded = false }
                            ) {
                                VoiceDictationManager.defaultLanguages.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label) },
                                        onClick = {
                                            onSelectLanguage(option.tag)
                                            langMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Circular Sound-Wave Animation + Gradient Microphone
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(190.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val minR = size.minDimension * 0.27f
                                val maxR = size.minDimension * 0.49f
                                val rmsGain = if (isListening) (voiceState.rmsDb / 14f).coerceIn(0f, 0.35f) else 0f

                                if (isListening) {
                                    listOf(phase1, (phase1 + 0.5f) % 1f, phase2).forEachIndexed { idx, p ->
                                        val r = minR + (maxR - minR) * p * (1f + rmsGain)
                                        val alpha = (1f - p).coerceIn(0f, 1f) * 0.45f
                                        drawCircle(
                                            color = if (idx % 2 == 0) BrandViolet.copy(alpha = alpha) else BrandBlue.copy(alpha = alpha),
                                            radius = r,
                                            style = Stroke(width = 4.dp.toPx())
                                        )
                                    }
                                } else {
                                    drawCircle(
                                        brush = Brush.linearGradient(GradientVoiceTheme),
                                        radius = minR * 1.18f,
                                        alpha = 0.16f
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(98.dp)
                                    .shadow(16.dp, CircleShape, ambientColor = BrandViolet, spotColor = BrandBlue)
                                    .clip(CircleShape)
                                    .background(
                                        if (isListening) {
                                            Brush.linearGradient(listOf(Color(0xFFEF4444), Color(0xFFEC4899)))
                                        } else {
                                            Brush.linearGradient(GradientVoiceTheme)
                                        }
                                    )
                                    .clickable {
                                        if (!hasMicPermission) {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        } else if (isListening) {
                                            onPause()
                                        } else {
                                            onStartOrResume()
                                        }
                                    }
                                    .testTag("voice_mic_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isListening) Icons.Rounded.Pause else Icons.Rounded.Mic,
                                    contentDescription = if (isListening) "Pause dictation" else "Start dictation",
                                    tint = Color.White,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }

                        Text(
                            text = when (voiceState.dictationState) {
                                DictationState.LISTENING -> "Listening… speak naturally"
                                DictationState.PAUSED -> "Paused — tap mic or Resume"
                                DictationState.IDLE -> "Tap the microphone to start speaking"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (!isListening) {
                                Button(
                                    onClick = {
                                        if (!hasMicPermission) {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        } else {
                                            onStartOrResume()
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isPaused) "Resume" else "Start")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onPause,
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pause")
                                }
                            }

                            if (isListening || isPaused) {
                                OutlinedButton(
                                    onClick = onStop,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.testTag("voice_stop_button")
                                ) {
                                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Stop")
                                }
                            }
                        }

                        AnimatedVisibility(visible = voiceState.partialTranscript.isNotBlank()) {
                            Surface(
                                color = BrandViolet.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = voiceState.partialTranscript,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        voiceState.errorMessage?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                GlassCard(
                    cornerRadius = 20.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Continuous Dictation", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Keep listening across pauses",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = continuousDictation, onCheckedChange = onToggleContinuous)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Send to PC", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Type spoken text straight into Word or Notepad",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = autoSendVoice, onCheckedChange = onToggleAutoSend)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Period (.)" to ".",
                        "Comma (,)" to ",",
                        "Question (?)" to "?",
                        "New Line" to "\n",
                        "Paragraph" to "\n\n"
                    ).forEach { (label, token) ->
                        FilledTonalButton(
                            onClick = { onInsertToken(token) },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(label)
                        }
                    }
                }

                GlassCard(
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = transcript,
                        onValueChange = onTranscriptChanged,
                        label = { Text("Recognized Text Preview") },
                        placeholder = { Text("Your dictated words appear here…") },
                        minLines = 4,
                        maxLines = 8,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_transcript_input")
                    )

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GradientActionButton(
                            text = "Send to PC",
                            icon = Icons.AutoMirrored.Rounded.Send,
                            gradientColors = GradientVoice,
                            enabled = transcript.isNotBlank(),
                            onClick = onSendTranscript,
                            height = 50.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voice_send_button")
                        )
                        OutlinedButton(
                            onClick = onClearTranscript,
                            enabled = transcript.isNotBlank(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.height(50.dp)
                        ) {
                            Icon(Icons.Rounded.ClearAll, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clear")
                        }
                    }
                }
            }
        }
    }
}
