package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.network.ActiveTransport
import com.example.data.network.ConnectionStatus
import com.example.data.network.ConnectionUiState
import com.example.data.network.SignalQuality
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed

@Composable
fun ConnectionStatusPill(
    connectionState: ConnectionUiState,
    pcName: String?,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val dotColor by animateColorAsState(
        targetValue = when (connectionState.status) {
            ConnectionStatus.CONNECTED -> StatusGreen
            ConnectionStatus.CONNECTING, ConnectionStatus.RECONNECTING -> StatusAmber
            ConnectionStatus.DISCONNECTED -> StatusRed
        },
        label = "status_dot"
    )

    val pulse = rememberInfiniteTransition(label = "status_pulse")
    val pulseScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (connectionState.status == ConnectionStatus.CONNECTED ||
            connectionState.status == ConnectionStatus.CONNECTING ||
            connectionState.status == ConnectionStatus.RECONNECTING
        ) 1.6f else 1f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "pulse_scale"
    )

    val statusText = when (connectionState.status) {
        ConnectionStatus.CONNECTED -> pcName ?: "PC Connected"
        ConnectionStatus.CONNECTING -> "Connecting…"
        ConnectionStatus.RECONNECTING -> "Reconnecting…"
        ConnectionStatus.DISCONNECTED -> if (pcName != null) "$pcName • Offline" else "Not Connected"
    }

    val transportLabel = when (connectionState.transport) {
        ActiveTransport.LAN_DIRECT -> "Wi-Fi LAN"
        ActiveTransport.INTERNET_RELAY -> "Encrypted Relay"
        ActiveTransport.NONE -> "Disconnected"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (isDark) Color(0xFF111A33).copy(alpha = 0.86f) else Color.White.copy(alpha = 0.90f),
        border = BorderStroke(
            1.dp,
            if (connectionState.status == ConnectionStatus.CONNECTED) {
                StatusGreen.copy(alpha = 0.35f)
            } else {
                BrandBlue.copy(alpha = 0.16f)
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(18.dp)) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(dotColor.copy(alpha = 0.28f))
                    )
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Icon(
                    imageVector = Icons.Rounded.Computer,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = buildString {
                        append(transportLabel)
                        connectionState.latencyMs?.let { append(" • ${it}ms") }
                        if (connectionState.activePcWindow.isNotBlank()) {
                            append(" • ${connectionState.activePcWindow}")
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (connectionState.pcTypingPaused) {
                Surface(
                    color = StatusAmber.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PauseCircle,
                            contentDescription = "PC Typing Paused",
                            tint = StatusAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Paused",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusAmber
                        )
                    }
                }
            } else {
                SignalBarsBadge(quality = connectionState.signalQuality)
            }
        }
    }
}

@Composable
fun SignalBarsBadge(quality: SignalQuality) {
    val label = when (quality) {
        SignalQuality.EXCELLENT -> "Excellent"
        SignalQuality.GOOD -> "Good"
        SignalQuality.FAIR -> "Fair"
        SignalQuality.POOR -> "Weak"
        SignalQuality.OFFLINE -> "Offline"
    }
    val tint: Color = when (quality) {
        SignalQuality.EXCELLENT, SignalQuality.GOOD -> StatusGreen
        SignalQuality.FAIR -> StatusAmber
        SignalQuality.POOR, SignalQuality.OFFLINE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (quality == SignalQuality.OFFLINE) Icons.Rounded.WifiOff else Icons.Rounded.Wifi,
            contentDescription = "Signal quality: $label",
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint
        )
    }
}
