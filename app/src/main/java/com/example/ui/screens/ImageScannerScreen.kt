package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.local.AppSettings
import com.example.data.network.ConnectionUiState
import com.example.data.ocr.OcrLanguage
import com.example.ui.components.AtmosphericBackground
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.GlassCard
import com.example.ui.components.ImageCropDialog
import com.example.ui.components.PdfPagePickerDialog
import com.example.ui.viewmodel.ScannerUiState
import com.example.ui.viewmodel.TextFormatStyle
import java.io.File

@Composable
fun ImageScannerScreen(
    settings: AppSettings,
    connectionState: ConnectionUiState,
    scannerState: ScannerUiState,
    currentOcrLanguage: OcrLanguage,
    isTranslating: Boolean,
    createCameraCaptureFile: () -> File,
    onSelectOcrLanguage: (String) -> Unit,
    onAddImages: (List<Uri>) -> Unit,
    onRemoveImage: (Int) -> Unit,
    onMoveImage: (Int, Int) -> Unit,
    onOpenPdf: (Uri) -> Unit,
    onDismissPdfPicker: () -> Unit,
    onAddPdfPages: (List<Int>) -> Unit,
    onCropPdfPage: (Int) -> Unit,
    onOpenCropImage: (Int) -> Unit,
    onApplyCrop: (Uri) -> Unit,
    onDismissCrop: () -> Unit,
    onRunOcr: () -> Unit,
    onUpdateExtractedText: (String) -> Unit,
    onFormatExtractedText: (TextFormatStyle) -> Unit,
    onSendText: (String?) -> Unit,
    onClearSession: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var langMenuExpanded by remember { mutableStateOf(false) }

    var textFieldValue by remember { mutableStateOf(TextFieldValue(scannerState.extractedText)) }
    LaunchedEffect(scannerState.extractedText) {
        if (textFieldValue.text != scannerState.extractedText) {
            textFieldValue = TextFieldValue(
                text = scannerState.extractedText,
                selection = TextRange(scannerState.extractedText.length)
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

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            onAddImages(listOf(uri))
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val file = createCameraCaptureFile()
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 12)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAddImages(uris)
        }
    }

    val pdfFallbackLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            onOpenPdf(uri)
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onOpenPdf(uri)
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
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Image & PDF to Text",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "${currentOcrLanguage.displayName} · ${currentOcrLanguage.engineLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box {
                            FilledTonalButton(
                                onClick = { langMenuExpanded = true },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("scanner_language_button")
                            ) {
                                Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Language")
                            }
                            DropdownMenu(
                                expanded = langMenuExpanded,
                                onDismissRequest = { langMenuExpanded = false }
                            ) {
                                OcrLanguage.entries.forEach { lang ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(lang.displayName)
                                                Text(
                                                    lang.engineLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        },
                                        onClick = {
                                            onSelectOcrLanguage(lang.code)
                                            langMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Camera & Gallery Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    val file = createCameraCaptureFile()
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        file
                                    )
                                    pendingCameraUri = uri
                                    takePictureLauncher.launch(uri)
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("scanner_camera_button")
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Camera", maxLines = 1)
                        }

                        FilledTonalButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("scanner_gallery_button")
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Gallery", maxLines = 1)
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Prominent Full-Width PDF Document Upload Button
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                pdfPickerLauncher.launch(arrayOf("application/pdf"))
                            }.onFailure {
                                pdfFallbackLauncher.launch("application/pdf")
                            }
                        },
                        enabled = !scannerState.isRenderingPdf,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("scanner_pdf_button")
                    ) {
                        Icon(
                            Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Upload PDF Document", maxLines = 1)
                    }

                    if (scannerState.isRenderingPdf && scannerState.pdfPickerUri == null) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Opening PDF…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    if (scannerState.selectedImages.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.DocumentScanner,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    "Take a photo, pick images, or import a PDF. Select pages and crop before extracting text on your device.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "${scannerState.selectedImages.size} page(s) ready · Tap crop to trim",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(scannerState.selectedImages) { index, uri ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.width(156.dp)
                                ) {
                                    Column(modifier = Modifier.padding(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(118.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        ) {
                                            AsyncImage(
                                                model = uri,
                                                contentDescription = "Selected page ${index + 1}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(4.dp)
                                            ) {
                                                Text(
                                                    text = "${index + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onRemoveImage(index) },
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .background(
                                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                                        RoundedCornerShape(50)
                                                    )
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Close,
                                                    contentDescription = "Remove page ${index + 1}",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(
                                                onClick = { onMoveImage(index, index - 1) },
                                                enabled = index > 0
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Rounded.ArrowBack,
                                                    contentDescription = "Move page left",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onOpenCropImage(index) },
                                                modifier = Modifier.testTag("scanner_crop_page_${index + 1}")
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Crop,
                                                    contentDescription = "Crop page ${index + 1}",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onMoveImage(index, index + 1) },
                                                enabled = index < scannerState.selectedImages.lastIndex
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Rounded.ArrowForward,
                                                    contentDescription = "Move page right",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        if (scannerState.isProcessing) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        if (scannerState.isDownloadingModel) {
                                            "Downloading ${currentOcrLanguage.displayName} OCR pack…"
                                        } else {
                                            "Extracting text…"
                                        },
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        } else {
                            Button(
                                onClick = onRunOcr,
                                shape = RoundedCornerShape(12.dp),
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("scanner_extract_button")
                            ) {
                                Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Extract Text")
                            }
                        }
                    }

                    scannerState.errorMessage?.let { err ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                if (settings.translationEnabled && settings.translationSourceCode != settings.translationTargetCode) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Sending translates ${settings.translationSourceCode.uppercase()} -> ${settings.translationTargetCode.uppercase()}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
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
                            onUpdateExtractedText(next.text)
                        },
                        placeholder = { Text("Extracted text appears here…") },
                        minLines = 7,
                        maxLines = 16,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp)
                            .testTag("scanner_extracted_text_input")
                    )

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                textFieldValue = textFieldValue.copy(
                                    selection = TextRange(0, textFieldValue.text.length)
                                )
                            },
                            label = { Text("Select All") },
                            leadingIcon = { Icon(Icons.Rounded.SelectAll, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { clipboard.setText(AnnotatedString(textFieldValue.text)) },
                            label = { Text("Copy") },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { onFormatExtractedText(TextFormatStyle.TRIM) },
                            label = { Text("Clean Spaces") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { onFormatExtractedText(TextFormatStyle.BULLET_LINES) },
                            label = { Text("• Bullets") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = onClearSession,
                            label = { Text("Reset") },
                            leadingIcon = { Icon(Icons.Rounded.ClearAll, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onSendText(null) },
                            enabled = scannerState.extractedText.isNotBlank() && !isTranslating,
                            shape = RoundedCornerShape(12.dp),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("scanner_send_all_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isTranslating) "Translating…" else "Send to PC")
                        }

                        if (selectedText.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onSendText(selectedText) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("scanner_send_selected_button")
                            ) {
                                Text("Send Selected")
                            }
                        }
                    }
                }
            }
        }
    }

    val pdfUri = scannerState.pdfPickerUri
    if (pdfUri != null && scannerState.pdfPageCount > 0) {
        PdfPagePickerDialog(
            pdfUri = pdfUri,
            displayName = scannerState.pdfDisplayName,
            pageCount = scannerState.pdfPageCount,
            isRenderingPages = scannerState.isRenderingPdf,
            onAddPages = onAddPdfPages,
            onCropPage = onCropPdfPage,
            onDismiss = onDismissPdfPicker
        )
    }

    val cropUri = scannerState.croppingSourceUri
    if (cropUri != null) {
        ImageCropDialog(
            sourceUri = cropUri,
            title = scannerState.croppingTitle,
            onApplyCrop = onApplyCrop,
            onDismiss = onDismissCrop
        )
    }
}
