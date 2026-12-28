package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.NexvoraLogoMark
import com.example.ui.navigation.HistoryRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.KeyboardRoute
import com.example.ui.navigation.ScannerRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.VoiceRoute
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImageScannerScreen
import com.example.ui.screens.KeyboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceScreen
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.MidnightNavyDeep
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NexvoraTheme
import com.example.ui.theme.RoyalViolet
import com.example.ui.viewmodel.Phone2PcViewModel
import kotlinx.coroutines.delay

private data class NavTab(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val useNavRail = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
            NexvoraAppShell(useNavRail = useNavRail)
        }
    }
}

@Composable
fun NexvoraAppShell(
    useNavRail: Boolean,
    viewModel: Phone2PcViewModel = viewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val keyboardText by viewModel.keyboardText.collectAsStateWithLifecycle()
    val liveTypingEnabled by viewModel.liveTypingEnabled.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val voiceTranscript by viewModel.voiceTranscript.collectAsStateWithLifecycle()
    val continuousDictation by viewModel.continuousDictation.collectAsStateWithLifecycle()
    val autoSendVoice by viewModel.autoSendVoice.collectAsStateWithLifecycle()
    val scannerState by viewModel.scannerState.collectAsStateWithLifecycle()
    val historyItems by viewModel.historyItems.collectAsStateWithLifecycle()
    val isTranslating by viewModel.isTranslating.collectAsStateWithLifecycle()

    var showSplash by remember { mutableStateOf(true) }
    var splashReveal by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        splashReveal = true
        delay(650)
        showSplash = false
    }
    val splashScale by animateFloatAsState(
        targetValue = if (splashReveal) 1f else 0.82f,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "splash_logo_scale"
    )

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val tabs = remember {
        listOf(
            NavTab(HomeRoute, "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
            NavTab(KeyboardRoute, "Keyboard", Icons.Rounded.Keyboard, Icons.Outlined.Keyboard, "nav_keyboard"),
            NavTab(VoiceRoute, "Voice", Icons.Rounded.Mic, Icons.Outlined.Mic, "nav_voice"),
            NavTab(ScannerRoute, "Scanner", Icons.Rounded.DocumentScanner, Icons.Outlined.DocumentScanner, "nav_scanner"),
            NavTab(HistoryRoute, "History", Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
            NavTab(SettingsRoute, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
        )
    }

    fun navigateTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    NexvoraTheme(themePreference = settings.themePreference) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar {
                            tabs.forEach { tab ->
                                val selected = currentDest?.hasRoute(tab.route::class) == true
                                val iconScale by animateFloatAsState(
                                    targetValue = if (selected) 1.12f else 1.0f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "nav_icon_scale_${tab.testTag}"
                                )
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                            modifier = Modifier.scale(iconScale)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    alwaysShowLabel = false,
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavRail) {
                        NavigationRail {
                            tabs.forEach { tab ->
                                val selected = currentDest?.hasRoute(tab.route::class) == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute,
                        enterTransition = { fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 24 } },
                        exitTransition = { fadeOut(tween(180)) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable<HomeRoute> {
                            HomeScreen(
                                settings = settings,
                                connectionState = connectionState,
                                dashboardState = dashboardState,
                                recentHistory = historyItems,
                                onConnectClick = viewModel::connectToPairedPc,
                                onDisconnectClick = viewModel::disconnectPc,
                                onOpenQrScanner = { viewModel.setQrScannerVisible(true) },
                                onDismissQrScanner = { viewModel.setQrScannerVisible(false) },
                                onQrScanned = viewModel::pairFromQrContent,
                                onOpenManualPair = { viewModel.setManualPairVisible(true) },
                                onDismissManualPair = { viewModel.setManualPairVisible(false) },
                                onConfirmManualPair = viewModel::pairManually,
                                onScanLanClick = viewModel::scanLanForPcs,
                                onReconnectDiscoveredPc = viewModel::reconnectDiscoveredPc,
                                onRequestClearPcInput = { viewModel.setClearPcConfirmVisible(true) },
                                onSendSpecialKey = viewModel::sendSpecialKey,
                                onNavigateKeyboard = { navigateTab(KeyboardRoute) },
                                onNavigateVoice = { navigateTab(VoiceRoute) },
                                onNavigateScanner = { navigateTab(ScannerRoute) },
                                onNavigateHistory = { navigateTab(HistoryRoute) },
                                onResendHistory = viewModel::resendHistoryItem
                            )
                        }

                        composable<KeyboardRoute> {
                            KeyboardScreen(
                                settings = settings,
                                connectionState = connectionState,
                                keyboardText = keyboardText,
                                liveTypingEnabled = liveTypingEnabled,
                                isTranslating = isTranslating,
                                onTextChanged = viewModel::updateKeyboardText,
                                onToggleLiveTyping = viewModel::toggleLiveTyping,
                                onSendText = viewModel::sendKeyboardText,
                                onClearLocalText = viewModel::clearLocalKeyboardText,
                                onFormatText = viewModel::formatKeyboardText,
                                onSendSpecialKey = viewModel::sendSpecialKey,
                                onRequestClearPcInput = { viewModel.setClearPcConfirmVisible(true) }
                            )
                        }

                        composable<VoiceRoute> {
                            VoiceScreen(
                                settings = settings,
                                connectionState = connectionState,
                                voiceState = voiceState,
                                transcript = voiceTranscript,
                                continuousDictation = continuousDictation,
                                autoSendVoice = autoSendVoice,
                                onSelectLanguage = viewModel::setVoiceLanguage,
                                onStartOrResume = viewModel::startOrResumeVoice,
                                onPause = viewModel::pauseVoice,
                                onStop = viewModel::stopVoice,
                                onToggleContinuous = viewModel::setContinuousDictation,
                                onToggleAutoSend = viewModel::setAutoSendVoice,
                                onTranscriptChanged = viewModel::updateVoiceTranscript,
                                onInsertToken = viewModel::insertVoiceToken,
                                onSendTranscript = viewModel::sendVoiceTranscript,
                                onClearTranscript = viewModel::clearVoiceTranscript
                            )
                        }

                        composable<ScannerRoute> {
                            ImageScannerScreen(
                                settings = settings,
                                connectionState = connectionState,
                                scannerState = scannerState,
                                currentOcrLanguage = viewModel.currentOcrLanguage(),
                                isTranslating = isTranslating,
                                createCameraCaptureFile = viewModel::createCameraCaptureFile,
                                onSelectOcrLanguage = viewModel::setOcrLanguage,
                                onAddImages = viewModel::addScannedImages,
                                onRemoveImage = viewModel::removeScannedImage,
                                onMoveImage = viewModel::moveScannedImage,
                                onRunOcr = viewModel::runOcrOnSelectedImages,
                                onUpdateExtractedText = viewModel::updateExtractedText,
                                onFormatExtractedText = viewModel::formatExtractedText,
                                onSendText = viewModel::sendScannedText,
                                onClearSession = viewModel::clearScannerSession
                            )
                        }

                        composable<HistoryRoute> {
                            HistoryScreen(
                                items = historyItems,
                                onResend = viewModel::resendHistoryItem,
                                onDeleteItem = viewModel::deleteHistoryItem,
                                onClearAll = viewModel::clearAllHistory
                            )
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(
                                settings = settings,
                                isOcrModelReady = viewModel::isOcrModelReady,
                                onDownloadOcrModel = viewModel::downloadOcrLanguagePack,
                                onSetTransportMode = viewModel::setTransportMode,
                                onSetCustomRelayUrl = viewModel::setCustomRelayUrl,
                                onSetAutoReconnect = viewModel::setAutoReconnect,
                                onSetLiveTypingDefault = viewModel::toggleLiveTyping,
                                onSetAppendNewline = viewModel::setAppendNewline,
                                onSetClipboardThreshold = viewModel::setClipboardThreshold,
                                onSetVoiceLanguage = viewModel::setVoiceLanguage,
                                onSetOcrLanguage = viewModel::setOcrLanguage,
                                onSetTranslationConfig = viewModel::setTranslationConfig,
                                onSetThemePreference = viewModel::setThemePreference,
                                onUnpairPc = viewModel::unpairPc
                            )
                        }
                    }
                }
            }

            if (dashboardState.showClearPcConfirm) {
                AlertDialog(
                    onDismissRequest = { viewModel.setClearPcConfirmVisible(false) },
                    title = { Text("Clear Active PC Input?") },
                    text = { Text("This sends Ctrl+A followed by Backspace to the currently focused text field on your PC.") },
                    confirmButton = {
                        Button(
                            onClick = viewModel::confirmClearPcInput,
                            modifier = Modifier.testTag("confirm_clear_pc_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null)
                            Text("Confirm Clear")
                        }
                    },
                    dismissButton = {
                        OutlinedButton(onClick = { viewModel.setClearPcConfirmVisible(false) }) {
                            Text("Cancel")
                        }
                    }
                )
            }

            // NEXVORA Animated Brand Splash Overlay
            AnimatedVisibility(
                visible = showSplash,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(380))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(listOf(MidnightNavyDeep, MidnightNavy))
                        )
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(ElectricBlue.copy(alpha = 0.36f), Color.Transparent),
                                    center = Offset(size.width * 0.28f, size.height * 0.36f),
                                    radius = size.maxDimension * 0.48f
                                )
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(RoyalViolet.copy(alpha = 0.30f), Color.Transparent),
                                    center = Offset(size.width * 0.72f, size.height * 0.44f),
                                    radius = size.maxDimension * 0.45f
                                )
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(NeonCyan.copy(alpha = 0.24f), Color.Transparent),
                                    center = Offset(size.width * 0.50f, size.height * 0.62f),
                                    radius = size.maxDimension * 0.42f
                                )
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.scale(splashScale)
                    ) {
                        NexvoraLogoMark(size = 104.dp)
                        Spacer(Modifier.height(20.dp))
                        Text(
                            text = "NEXVORA",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Connect Beyond Limits.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = NeonCyan.copy(alpha = 0.92f)
                        )
                        Spacer(Modifier.height(24.dp))
                        LinearProgressIndicator(
                            modifier = Modifier
                                .width(140.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(50)),
                            color = NeonCyan,
                            trackColor = Color.White.copy(alpha = 0.16f)
                        )
                    }
                }
            }
        }
    }
}
