package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppSettings
import com.example.data.local.HistoryEntity
import com.example.data.network.ConnectionStatus
import com.example.data.network.ConnectionUiState
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.ManualPairDialog
import com.example.ui.components.QrScannerDialog
import com.example.ui.viewmodel.DashboardUiState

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
    onRequestClearPcInput: () -> Unit,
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

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ConnectionStatusPill(
                    connectionState = connectionState,
                    pcName = pairedPc?.pcName
                )
            }

            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_bridge_1797606130086),
                            contentDescription = "Phone2PC wireless bridge illustration",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(116.dp)
                                .clip(RoundedCornerShape(18.dp))
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = if (pairedPc != null) pairedPc.pcName else "Connect Your Windows PC",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (pairedPc == null) {
                                "Run Phone2PC Desktop on Windows and scan its QR code to type, dictate, and scan documents directly into Word, Notepad, Excel, or any app."
                            } else if (isConnected) {
                                val win = connectionState.activePcWindow.ifBlank { "Active Windows application" }
                                "Live link active • Inserting into: $win"
                            } else {
                                connectionState.lastError ?: "Ready to connect to ${pairedPc.pcName}."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (connectionState.queuedCount > 0) {
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "${connectionState.queuedCount} queued message(s) waiting for delivery",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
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
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("home_disconnect_button")
                                    ) {
                                        Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Disconnect")
                                    }
                                } else {
                                    Button(
                                        onClick = onConnectClick,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("home_connect_button")
                                    ) {
                                        Icon(Icons.Rounded.Power, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Connect PC")
                                    }
                                }
                            }

                            Button(
                                onClick = onOpenQrScanner,
                                colors = if (pairedPc == null) {
                                    ButtonDefaults.buttonColors()
                                } else {
                                    ButtonDefaults.filledTonalButtonColors()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_scan_qr_button")
                            ) {
                                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (pairedPc == null) "Scan PC QR" else "Re-pair QR")
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onScanLanClick,
                                enabled = !dashboardState.isScanningLan,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_scan_lan_button")
                            ) {
                                if (dashboardState.isScanningLan) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.WifiFind, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Scan Wi-Fi")
                            }

                            OutlinedButton(
                                onClick = onOpenManualPair,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_manual_pair_button")
                            ) {
                                Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Manual Pair")
                            }
                        }
                    }
                }
            }

            item {
                AnimatedVisibility(visible = dashboardState.discoveredPcs.isNotEmpty()) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "PCs Found on Wi-Fi",
                                style = MaterialTheme.typography.titleMedium
                            )
                            dashboardState.discoveredPcs.forEach { beacon ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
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
                                        FilledTonalButton(onClick = onOpenQrScanner) {
                                            Text("Pair QR")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Quick Input Modes",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickActionCard(
                        title = "Keyboard",
                        subtitle = "Live typing & keys",
                        icon = Icons.Rounded.Keyboard,
                        onClick = onNavigateKeyboard,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_keyboard_card")
                    )
                    QuickActionCard(
                        title = "Voice",
                        subtitle = "Multi-language mic",
                        icon = Icons.Rounded.Mic,
                        onClick = onNavigateVoice,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_voice_card")
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickActionCard(
                        title = "Image Scanner",
                        subtitle = "Camera & OCR to PC",
                        icon = Icons.Rounded.DocumentScanner,
                        onClick = onNavigateScanner,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_scanner_card")
                    )
                    QuickActionCard(
                        title = "Clear PC Field",
                        subtitle = "Ctrl+A + Backspace",
                        icon = Icons.AutoMirrored.Rounded.Backspace,
                        onClick = onRequestClearPcInput,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_clear_pc_card")
                    )
                }
            }

            if (recentHistory.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Transfers",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        FilledTonalButton(onClick = onNavigateHistory) {
                            Text("View All")
                        }
                    }
                }
                items(recentHistory.take(3).size) { index ->
                    val item = recentHistory[index]
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.source.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = item.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = { onResendHistory(item) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Send")
                            }
                        }
                    }
                }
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
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
