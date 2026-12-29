package com.example.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.network.ActiveTransport
import com.example.data.network.ConnectionStatus
import com.example.data.network.ConnectionUiState
import com.example.data.network.SignalQuality
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed

@Composable
fun ConnectionStatusPill(
    connectionState: ConnectionUiState,
    pcName: String?,
    modifier: Modifier = Modifier
) {
    val dotColor by animateColorAsState(
        targetValue = when (connectionState.status) {
            ConnectionStatus.CONNECTED -> StatusGreen
            ConnectionStatus.CONNECTING, ConnectionStatus.RECONNECTING -> StatusAmber
            ConnectionStatus.DISCONNECTED -> StatusRed
        },
        label = "status_dot"
    )

    val statusText = when (connectionState.status) {
        ConnectionStatus.CONNECTED -> pcName ?: "PC Connected"
        ConnectionStatus.CONNECTING -> "Connecting…"
        ConnectionStatus.RECONNECTING -> "Reconnecting…"
        ConnectionStatus.DISCONNECTED -> pcName ?: "Not connected"
    }

    val transportLabel = when (connectionState.transport) {
        ActiveTransport.LAN_DIRECT -> "LAN"
        ActiveTransport.INTERNET_RELAY -> "Relay"
        ActiveTransport.NONE -> "Offline"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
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
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (connectionState.pcTypingPaused) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.PauseCircle,
                        contentDescription = "PC typing paused",
                        tint = StatusAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Paused",
                        style = MaterialTheme.typography.labelSmall,
                        color = StatusAmber
                    )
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
        SignalQuality.EXCELLENT, SignalQuality.GOOD -> "Ready"
        SignalQuality.FAIR -> "Fair"
        SignalQuality.POOR -> "Weak"
        SignalQuality.OFFLINE -> "Offline"
    }
    val tint = when (quality) {
        SignalQuality.EXCELLENT, SignalQuality.GOOD -> StatusGreen
        SignalQuality.FAIR -> StatusAmber
        SignalQuality.POOR, SignalQuality.OFFLINE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = tint
    )
}
