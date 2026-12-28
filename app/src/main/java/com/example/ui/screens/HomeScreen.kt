package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.automirrored.rounded.KeyboardTab
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppSettings
import com.example.data.local.HistoryEntity
import com.example.data.network.ConnectionStatus
import com.example.data.network.ConnectionUiState
import com.example.data.protocol.ProtocolKeys
import com.example.ui.components.AtmosphericBackground
import com.example.ui.components.FeatureGradientCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientActionButton
import com.example.ui.components.ManualPairDialog
import com.example.ui.components.NexvoraLogoMark
import com.example.ui.components.QrScannerDialog
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GradientControl
import com.example.ui.theme.GradientKeyboard
import com.example.ui.theme.GradientPrimaryCta
import com.example.ui.theme.GradientScanner
import com.example.ui.theme.GradientVoice
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.viewmodel.DashboardUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    settings: AppSettings,
    connectionState: ConnectionUiState,
    dashboardState: DashboardUiState,
    recentHistory: List<HistoryEntity>,
    onConnectClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onDismissQrScanner: () -> Unit,
    onQrScanned: (String) -> Boolean,
    onOpenManualPair: () -> Unit,
    onDismissManualPair: () -> Unit,
    onConfirmManualPair: (String, String, String, String, String, String) -> Unit,
    onScanLanClick: () -> Unit,
    onReconnectDiscoveredPc: (com.example.data.protocol.LanBeacon) -> Unit,
    onRequestClearPcInput: () -> Unit,
    onSendSpecialKey: (String) -> Unit,
    onNavigateKeyboard: () -> Unit,
    onNavigateVoice: () -> Unit,
    onNavigateScanner: () -> Unit,
    onNavigateHistory: () -> Unit,
    onResendHistory: (HistoryEntity) -> Unit
) {
    val pairedPc = settings.pairedPc
    val isConnected = connectionState.status == ConnectionStatus.CONNECTED
    val isConnecting = connectionState.status == ConnectionStatus.CONNECTING ||
        connectionState.status == ConnectionStatus.RECONNECTING

    var showConnectionManagerSheet by remember { mutableStateOf(false) }

    val statusColor by animateColorAsState(
        targetValue = when (connectionState.status) {
            ConnectionStatus.CONNECTED -> StatusGreen
            ConnectionStatus.CONNECTING, ConnectionStatus.RECONNECTING -> StatusAmber
            ConnectionStatus.DISCONNECTED -> StatusRed
        },
        label = "home_status_color"
    )

    val statusLabel = when (connectionState.status) {
        ConnectionStatus.CONNECTED -> "Connected"
        ConnectionStatus.CONNECTING -> "Connecting…"
        ConnectionStatus.RECONNECTING -> "Reconnecting…"
        ConnectionStatus.DISCONNECTED -> "Disconnected"
    }

    AtmosphericBackground(accentColors = listOf(ElectricBlue, RoyalViolet, NeonCyan)) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .testTag("home_list"),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Top Branding Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            NexvoraLogoMark(size = 48.dp)
                            Column {
                                Text(
                                    text = "Welcome to Nexvora.",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Connect Beyond Limits.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = statusColor.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(statusColor)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = statusColor
                                )
                            }
                        }
                    }
                }

                // Premium PC Connection Hero Card
                item {
                    GlassCard(
                        cornerRadius = 26.dp,
                        contentPadding = PaddingValues(16.dp),
                        borderColors = if (isConnected) {
                            listOf(StatusGreen.copy(alpha = 0.48f), NeonCyan.copy(alpha = 0.42f))
                        } else {
                            listOf(ElectricBlue.copy(alpha = 0.28f), RoyalViolet.copy(alpha = 0.28f))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(136.dp)
                                .clip(RoundedCornerShape(18.dp))
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_nexvora_connect_1797609268948),
                                contentDescription = "NEXVORA smartphone to PC wireless bridge",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                color = Color(0xCC111827),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = if (isConnected) "AES-256 Encrypted" else "Pair via QR or Wi-Fi",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pairedPc?.pcName ?: "No PC Connected",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                val hasRelayConfigured = settings.customRelayUrl.isNotBlank() ||
                                    !pairedPc?.relayUrl.isNullOrBlank()
                                val sub = when {
                                    isConnected -> {
                                        val win = connectionState.activePcWindow.ifBlank { "Active Windows App" }
                                        val transport = if (connectionState.transport == com.example.data.network.ActiveTransport.INTERNET_RELAY) {
                                            "Relay"
                                        } else {
                                            "LAN"
                                        }
                                        val ms = connectionState.latencyMs?.let { " • ${it}ms" }.orEmpty()
                                        "$transport • Typing into: $win$ms"
                                    }
                                    isConnecting -> {
                                        val detail = connectionState.lastError
                                        val base = if (!detail.isNullOrBlank()) {
                                            detail
                                        } else {
                                            val target = connectionState.activeTargetUrl
                                                ?.removePrefix("ws://")
                                                ?.removePrefix("wss://")
                                                ?.substringBefore("/")
                                            if (!target.isNullOrBlank()) {
                                                "Connecting to $target…"
                                            } else {
                                                "Finding ${pairedPc?.pcName ?: "PC"} over Wi-Fi / hotspot…"
                                            }
                                        }
                                        if (!hasRelayConfigured && connectionState.status == ConnectionStatus.RECONNECTING) {
                                            "$base\nUsing mobile data + PC Ethernet? Add a Relay URL in Settings."
                                        } else {
                                            base
                                        }
                                    }
                                    pairedPc != null -> connectionState.lastError
                                        ?: if (hasRelayConfigured) {
                                            "Paired permanently • Works on LAN, hotspot & mobile data"
                                        } else {
                                            "Paired permanently • Works offline over Wi-Fi or hotspot"
                                        }
                                    else -> "Scan the QR code once in NEXVORA Desktop"
                                }
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (isConnecting) {
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(50)),
                                color = NeonCyan
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (pairedPc != null) {
                                if (isConnected || isConnecting) {
                                    OutlinedButton(
                                        onClick = onDisconnectClick,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("home_disconnect_button")
                                    ) {
                                        Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Disconnect")
                                    }
                                } else {
                                    GradientActionButton(
                                        text = "Connect PC",
                                        icon = Icons.Rounded.Power,
                                        gradientColors = GradientPrimaryCta,
                                        onClick = onConnectClick,
                                        height = 50.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("home_connect_button")
                                    )
                                }
                            }

                            GradientActionButton(
                                text = "Scan PC QR",
                                icon = Icons.Rounded.QrCodeScanner,
                                gradientColors = if (pairedPc == null) GradientPrimaryCta else GradientControl,
                                onClick = onOpenQrScanner,
                                height = 50.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_scan_qr_button")
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = onScanLanClick,
                                enabled = !dashboardState.isScanningLan,
                                modifier = Modifier.testTag("home_scan_lan_button")
                            ) {
                                if (dashboardState.isScanningLan) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.WifiFind, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Wi-Fi Discovery")
                            }

                            TextButton(
                                onClick = onOpenManualPair,
                                modifier = Modifier.testTag("home_manual_pair_button")
                            ) {
                                Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Manual Pairing")
                            }
                        }
                    }
                }

                // Discovered Wi-Fi PCs
                item {
                    AnimatedVisibility(
                        visible = dashboardState.discoveredPcs.isNotEmpty(),
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        GlassCard(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                            Text("PCs Found on Wi-Fi", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            dashboardState.discoveredPcs.forEach { beacon ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Computer,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(beacon.pcName, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                beacon.wsUrl,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    val isAlreadyPaired = pairedPc?.pcId == beacon.pcId
                                    FilledTonalButton(
                                        onClick = {
                                            if (isAlreadyPaired) {
                                                onReconnectDiscoveredPc(beacon)
                                            } else {
                                                onOpenQrScanner()
                                            }
                                        }
                                    ) {
                                        Text(if (isAlreadyPaired) "Reconnect" else "Pair QR")
                                    }
                                }
                            }
                        }
                    }
                }

                // Four Large NEXVORA Feature Cards
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FeatureGradientCard(
                                title = "Smart Keyboard",
                                subtitle = "Type from your phone to PC.",
                                icon = Icons.Rounded.Keyboard,
                                gradientColors = GradientKeyboard,
                                onClick = onNavigateKeyboard,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_keyboard_card")
                            )
                            FeatureGradientCard(
                                title = "Voice Assistant",
                                subtitle = "Speak and instantly type.",
                                icon = Icons.Rounded.Mic,
                                gradientColors = GradientVoice,
                                onClick = onNavigateVoice,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_voice_card")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FeatureGradientCard(
                                title = "Smart Scanner",
                                subtitle = "Scan documents and send text to PC.",
                                icon = Icons.Rounded.DocumentScanner,
                                gradientColors = GradientScanner,
                                onClick = onNavigateScanner,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_scanner_card")
                            )
                            FeatureGradientCard(
                                title = "PC Connection",
                                subtitle = "Connect and manage your devices.",
                                icon = Icons.Rounded.Devices,
                                gradientColors = GradientControl,
                                onClick = { showConnectionManagerSheet = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_pc_control_card")
                            )
                        }
                    }
                }
            }
        }
    }

    if (showConnectionManagerSheet) {
        ModalBottomSheet(onDismissRequest = { showConnectionManagerSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NexvoraLogoMark(size = 38.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PC Connection & Control",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = pairedPc?.pcName?.let { "$it • $statusLabel" } ?: "Not paired yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor
                        )
                    }
                }

                if (isConnecting) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50)),
                        color = NeonCyan
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GradientActionButton(
                        text = "Scan PC QR",
                        icon = Icons.Rounded.QrCodeScanner,
                        gradientColors = GradientPrimaryCta,
                        onClick = {
                            showConnectionManagerSheet = false
                            onOpenQrScanner()
                        },
                        height = 48.dp,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = {
                            onScanLanClick()
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.WifiFind, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Wi-Fi Scan")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            showConnectionManagerSheet = false
                            onOpenManualPair()
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Manual Pair")
                    }

                    if (pairedPc != null) {
                        OutlinedButton(
                            onClick = if (isConnected || isConnecting) onDisconnectClick else onConnectClick,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                if (isConnected || isConnecting) Icons.Rounded.LinkOff else Icons.Rounded.Power,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isConnected || isConnecting) "Disconnect" else "Connect")
                        }
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Quick PC Actions",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ControlActionPill("Enter", Icons.AutoMirrored.Rounded.KeyboardReturn, Modifier.weight(1f)) {
                        onSendSpecialKey(ProtocolKeys.ENTER)
                    }
                    ControlActionPill("Backspace", Icons.AutoMirrored.Rounded.Backspace, Modifier.weight(1f)) {
                        onSendSpecialKey(ProtocolKeys.BACKSPACE)
                    }
                    ControlActionPill("Tab", Icons.AutoMirrored.Rounded.KeyboardTab, Modifier.weight(1f)) {
                        onSendSpecialKey(ProtocolKeys.TAB)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ControlActionPill("Space", Icons.Rounded.SpaceBar, Modifier.weight(1f)) {
                        onSendSpecialKey(ProtocolKeys.SPACE)
                    }
                    ControlActionPill("Select All", Icons.Rounded.SelectAll, Modifier.weight(1f)) {
                        onSendSpecialKey(ProtocolKeys.SELECT_ALL)
                    }
                    ControlActionPill("Undo", Icons.AutoMirrored.Rounded.Undo, Modifier.weight(1f)) {
                        onSendSpecialKey(ProtocolKeys.UNDO)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ControlActionPill("Copy PC", Icons.Rounded.ContentCopy, Modifier.weight(1f)) {
                        onSendSpecialKey(ProtocolKeys.COPY)
                    }
                    ControlActionPill("Paste PC", Icons.Rounded.ContentPaste, Modifier.weight(1f)) {
                        onSendSpecialKey(ProtocolKeys.PASTE)
                    }
                    ControlActionPill("Clear PC", Icons.Rounded.DeleteSweep, Modifier.weight(1f)) {
                        showConnectionManagerSheet = false
                        onRequestClearPcInput()
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (dashboardState.showQrScanner) {
        QrScannerDialog(
            onQrScanned = onQrScanned,
            onDismiss = onDismissQrScanner
        )
    }

    if (dashboardState.showManualPairDialog) {
        ManualPairDialog(
            onConfirm = onConfirmManualPair,
            onDismiss = onDismissManualPair
        )
    }
}

@Composable
private fun ControlActionPill(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 8.dp),
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}
