package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.local.HistoryEntity
import com.example.data.network.ActiveTransport
import com.example.data.network.ConnectionStatus
import com.example.data.network.ConnectionUiState
import com.example.data.protocol.LanBeacon
import com.example.data.protocol.ProtocolKeys
import com.example.ui.components.AtmosphericBackground
import com.example.ui.components.FeatureGradientCard
import com.example.ui.components.GlassCard
import com.example.ui.components.ManualPairDialog
import com.example.ui.components.NexvoraLogoMark
import com.example.ui.components.QrScannerDialog
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.ThemePreference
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
    onReconnectDiscoveredPc: (LanBeacon) -> Unit,
    onRequestClearPcInput: () -> Unit,
    onSendSpecialKey: (String) -> Unit,
    onNavigateKeyboard: () -> Unit,
    onNavigateVoice: () -> Unit,
    onNavigateScanner: () -> Unit,
    onNavigateHistory: () -> Unit,
    onResendHistory: (HistoryEntity) -> Unit,
    onToggleTheme: (ThemePreference) -> Unit = {}
) {
    val isDarkTheme = LocalIsDarkTheme.current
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
        ConnectionStatus.DISCONNECTED -> "Offline"
    }

    AtmosphericBackground {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .testTag("home_list"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Minimal Brand Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            NexvoraLogoMark(size = 34.dp)
                            Text(
                                text = "NEXVORA",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    onToggleTheme(
                                        if (isDarkTheme) ThemePreference.LIGHT else ThemePreference.DARK
                                    )
                                },
                                modifier = Modifier.testTag("home_theme_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = if (isDarkTheme) "Switch to light mode" else "Switch to dark mode",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant
                                )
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
                                    Spacer(Modifier.width(7.dp))
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Clean PC Connection Card (no hero banner image)
                item {
                    GlassCard(
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pairedPc?.pcName ?: "No PC paired",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))

                                val hasRelayConfigured = settings.customRelayUrl.isNotBlank() ||
                                    !pairedPc?.relayUrl.isNullOrBlank()
                                val sub = when {
                                    isConnected -> {
                                        val win = connectionState.activePcWindow.ifBlank { "Active Windows App" }
                                        val transport = if (connectionState.transport == ActiveTransport.INTERNET_RELAY) {
                                            "Relay"
                                        } else {
                                            "LAN"
                                        }
                                        val ms = connectionState.latencyMs?.let { " · ${it}ms" }.orEmpty()
                                        "$transport · $win$ms"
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
                                                "Finding ${pairedPc?.pcName ?: "PC"}…"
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
                                            "Ready on LAN, hotspot & mobile data"
                                        } else {
                                            "Ready on Wi-Fi or hotspot"
                                        }
                                    else -> "Scan the QR code in NEXVORA Desktop to pair once"
                                }

                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (isConnecting) {
                            Spacer(Modifier.height(14.dp))
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (pairedPc != null) {
                                if (isConnected || isConnecting) {
                                    OutlinedButton(
                                        onClick = onDisconnectClick,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("home_disconnect_button")
                                    ) {
                                        Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Disconnect", maxLines = 1)
                                    }
                                } else {
                                    Button(
                                        onClick = onConnectClick,
                                        shape = RoundedCornerShape(12.dp),
                                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("home_connect_button")
                                    ) {
                                        Icon(Icons.Rounded.Power, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Connect", maxLines = 1)
                                    }
                                }

                                OutlinedButton(
                                    onClick = onOpenQrScanner,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("home_scan_qr_button")
                                ) {
                                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Scan QR", maxLines = 1)
                                }
                            } else {
                                Button(
                                    onClick = onOpenQrScanner,
                                    shape = RoundedCornerShape(12.dp),
                                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("home_scan_qr_button")
                                ) {
                                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Scan PC QR", maxLines = 1)
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))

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
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.WifiFind, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Wi-Fi Discovery", style = MaterialTheme.typography.labelLarge)
                            }

                            TextButton(
                                onClick = onOpenManualPair,
                                modifier = Modifier.testTag("home_manual_pair_button")
                            ) {
                                Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Manual Pair", style = MaterialTheme.typography.labelLarge)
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
                        GlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Available on Wi-Fi",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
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
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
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
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(if (isAlreadyPaired) "Reconnect" else "Pair QR")
                                    }
                                }
                            }
                        }
                    }
                }

                // Clean 2×2 Feature Grid
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Tools",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 2.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FeatureGradientCard(
                                title = "Smart Keyboard",
                                subtitle = "Type live to PC",
                                icon = Icons.Rounded.Keyboard,
                                onClick = onNavigateKeyboard,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_keyboard_card")
                            )
                            FeatureGradientCard(
                                title = "Voice",
                                subtitle = "Speak and insert",
                                icon = Icons.Rounded.Mic,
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
                                title = "Scanner",
                                subtitle = "Images & PDFs",
                                icon = Icons.Rounded.DocumentScanner,
                                onClick = onNavigateScanner,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_scanner_card")
                            )
                            FeatureGradientCard(
                                title = "PC Control",
                                subtitle = "Keys & connection",
                                icon = Icons.Rounded.Devices,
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
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PC Control",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = pairedPc?.pcName?.let { "$it · $statusLabel" } ?: "Not paired",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                }

                if (isConnecting) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            showConnectionManagerSheet = false
                            onOpenQrScanner()
                        },
                        shape = RoundedCornerShape(12.dp),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Scan QR")
                    }
                    FilledTonalButton(
                        onClick = { onScanLanClick() },
                        shape = RoundedCornerShape(12.dp),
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
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Manual Pair")
                    }

                    if (pairedPc != null) {
                        OutlinedButton(
                            onClick = if (isConnected || isConnecting) onDisconnectClick else onConnectClick,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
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

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = "Quick Keys",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 8.dp),
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
