package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ocr.NormalizedCropRect
import com.example.data.ocr.PdfDocumentHelper
import kotlinx.coroutines.launch
import kotlin.math.hypot

@Composable
fun PdfPagePickerDialog(
    pdfUri: Uri,
    displayName: String,
    pageCount: Int,
    isRenderingPages: Boolean,
    onAddPages: (List<Int>) -> Unit,
    onCropPage: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val selectedPages = remember(pdfUri, pageCount) {
        mutableStateListOf<Int>().apply {
            if (pageCount > 0) add(0)
        }
    }

    Dialog(
        onDismissRequest = { if (!isRenderingPages) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Select PDF Pages",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "$displayName · $pageCount page${if (pageCount == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        enabled = !isRenderingPages
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close PDF picker")
                    }
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedPages.size} selected · Tap crop to trim a page",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row {
                        TextButton(
                            onClick = {
                                selectedPages.clear()
                                selectedPages.addAll(0 until pageCount)
                            },
                            enabled = !isRenderingPages
                        ) {
                            Text("All")
                        }
                        TextButton(
                            onClick = { selectedPages.clear() },
                            enabled = !isRenderingPages && selectedPages.isNotEmpty()
                        ) {
                            Text("None")
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(12.dp))

                val pageIndices = remember(pageCount) { (0 until pageCount).toList() }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .testTag("pdf_pages_grid")
                ) {
                    items(pageIndices, key = { it }) { pageIndex ->
                        val isSelected = selectedPages.contains(pageIndex)
                        PdfPageThumbnailCard(
                            pdfUri = pdfUri,
                            pageIndex = pageIndex,
                            isSelected = isSelected,
                            enabled = !isRenderingPages,
                            onToggle = {
                                if (isSelected) selectedPages.remove(pageIndex)
                                else selectedPages.add(pageIndex)
                            },
                            onCropClick = { onCropPage(pageIndex) }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isRenderingPages,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { onAddPages(selectedPages.sorted()) },
                        enabled = !isRenderingPages && selectedPages.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("pdf_add_selected_button")
                    ) {
                        if (isRenderingPages) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Preparing…")
                        } else {
                            Text("Add ${selectedPages.size} Page${if (selectedPages.size == 1) "" else "s"}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageThumbnailCard(
    pdfUri: Uri,
    pageIndex: Int,
    isSelected: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    onCropClick: () -> Unit
) {
    val context = LocalContext.current
    var thumbBitmap by remember(pdfUri, pageIndex) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(pdfUri, pageIndex) { mutableStateOf(false) }

    LaunchedEffect(pdfUri, pageIndex) {
        val rendered = PdfDocumentHelper.renderPdfThumbnail(context, pdfUri, pageIndex, maxWidthPx = 360)
        if (rendered != null) {
            thumbBitmap = rendered
        } else {
            failed = true
        }
    }

    DisposableEffect(thumbBitmap) {
        val bmp = thumbBitmap
        onDispose {
            if (bmp != null && !bmp.isRecycled) {
                bmp.recycle()
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onToggle)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.75f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                val bmp = thumbBitmap
                if (bmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "PDF page ${pageIndex + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (failed) {
                    Text(
                        "Preview error",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.DarkGray
                    )
                } else {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else Color.Black.copy(alpha = 0.35f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Page ${pageIndex + 1}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.padding(start = 4.dp)
                )
                IconButton(
                    onClick = onCropClick,
                    enabled = enabled,
                    modifier = Modifier.testTag("pdf_crop_page_${pageIndex + 1}")
                ) {
                    Icon(
                        Icons.Rounded.Crop,
                        contentDescription = "Crop page ${pageIndex + 1}",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private enum class DragHandle {
    NONE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, MOVE
}

@Composable
fun ImageCropDialog(
    sourceUri: Uri,
    title: String = "Crop Image",
    onApplyCrop: (Uri) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var previewBitmap by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var loadError by remember(sourceUri) { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var cropRect by remember(sourceUri) { mutableStateOf(NormalizedCropRect()) }

    LaunchedEffect(sourceUri) {
        PdfDocumentHelper.loadOrientedBitmap(context, sourceUri, maxDim = 1600)
            .onSuccess { previewBitmap = it }
            .onFailure { loadError = it.message ?: "Unable to load image" }
    }

    DisposableEffect(previewBitmap) {
        val bmp = previewBitmap
        onDispose {
            if (bmp != null && !bmp.isRecycled) {
                bmp.recycle()
            }
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val handleRadiusPx = with(LocalDensity.current) { 32.dp.toPx() }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Drag corners to select the text area",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { cropRect = NormalizedCropRect() },
                        enabled = !isSaving
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset crop")
                    }
                }

                Spacer(Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF0F172A)),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = previewBitmap
                    if (bmp != null && !bmp.isRecycled) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val boxW = constraints.maxWidth.toFloat()
                            val boxH = constraints.maxHeight.toFloat()
                            val bmpAspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                            val boxAspect = boxW / boxH.coerceAtLeast(1f)

                            val dispW: Float
                            val dispH: Float
                            if (bmpAspect > boxAspect) {
                                dispW = boxW
                                dispH = boxW / bmpAspect
                            } else {
                                dispH = boxH
                                dispW = boxH * bmpAspect
                            }

                            val density = LocalDensity.current
                            val dispWDp = with(density) { dispW.toDp() }
                            val dispHDp = with(density) { dispH.toDp() }

                            Box(
                                modifier = Modifier
                                    .size(dispWDp, dispHDp)
                                    .pointerInput(dispW, dispH) {
                                        var activeHandle = DragHandle.NONE
                                        detectDragGestures(
                                            onDragStart = { startOffset ->
                                                val l = cropRect.left * dispW
                                                val t = cropRect.top * dispH
                                                val r = cropRect.right * dispW
                                                val b = cropRect.bottom * dispH

                                                activeHandle = when {
                                                    hypot(startOffset.x - l, startOffset.y - t) <= handleRadiusPx ->
                                                        DragHandle.TOP_LEFT
                                                    hypot(startOffset.x - r, startOffset.y - t) <= handleRadiusPx ->
                                                        DragHandle.TOP_RIGHT
                                                    hypot(startOffset.x - l, startOffset.y - b) <= handleRadiusPx ->
                                                        DragHandle.BOTTOM_LEFT
                                                    hypot(startOffset.x - r, startOffset.y - b) <= handleRadiusPx ->
                                                        DragHandle.BOTTOM_RIGHT
                                                    startOffset.x in l..r && startOffset.y in t..b ->
                                                        DragHandle.MOVE
                                                    else -> DragHandle.NONE
                                                }
                                            },
                                            onDragEnd = { activeHandle = DragHandle.NONE },
                                            onDragCancel = { activeHandle = DragHandle.NONE },
                                            onDrag = { change, dragAmount ->
                                                if (activeHandle == DragHandle.NONE) return@detectDragGestures
                                                change.consume()
                                                val dx = dragAmount.x / dispW.coerceAtLeast(1f)
                                                val dy = dragAmount.y / dispH.coerceAtLeast(1f)
                                                val cur = cropRect
                                                cropRect = when (activeHandle) {
                                                    DragHandle.TOP_LEFT -> cur.copy(
                                                        left = cur.left + dx,
                                                        top = cur.top + dy
                                                    ).clamped()
                                                    DragHandle.TOP_RIGHT -> cur.copy(
                                                        right = cur.right + dx,
                                                        top = cur.top + dy
                                                    ).clamped()
                                                    DragHandle.BOTTOM_LEFT -> cur.copy(
                                                        left = cur.left + dx,
                                                        bottom = cur.bottom + dy
                                                    ).clamped()
                                                    DragHandle.BOTTOM_RIGHT -> cur.copy(
                                                        right = cur.right + dx,
                                                        bottom = cur.bottom + dy
                                                    ).clamped()
                                                    DragHandle.MOVE -> {
                                                        val w = cur.width
                                                        val h = cur.height
                                                        val newL = (cur.left + dx).coerceIn(0f, 1f - w)
                                                        val newT = (cur.top + dy).coerceIn(0f, 1f - h)
                                                        NormalizedCropRect(newL, newT, newL + w, newT + h)
                                                    }
                                                    DragHandle.NONE -> cur
                                                }
                                            }
                                        )
                                    }
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Image to crop",
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize()
                                )

                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val l = cropRect.left * size.width
                                    val t = cropRect.top * size.height
                                    val r = cropRect.right * size.width
                                    val b = cropRect.bottom * size.height
                                    val shade = Color.Black.copy(alpha = 0.56f)

                                    // Dimmed areas outside crop box
                                    drawRect(shade, Offset(0f, 0f), Size(size.width, t))
                                    drawRect(shade, Offset(0f, b), Size(size.width, size.height - b))
                                    drawRect(shade, Offset(0f, t), Size(l, b - t))
                                    drawRect(shade, Offset(r, t), Size(size.width - r, b - t))

                                    // Crisp crop border
                                    drawRect(
                                        color = Color.White,
                                        topLeft = Offset(l, t),
                                        size = Size(r - l, b - t),
                                        style = Stroke(width = 2.dp.toPx())
                                    )

                                    // Subtle rule-of-thirds guides
                                    val thirdW = (r - l) / 3f
                                    val thirdH = (b - t) / 3f
                                    val guideColor = Color.White.copy(alpha = 0.35f)
                                    for (i in 1..2) {
                                        drawLine(
                                            guideColor,
                                            Offset(l + thirdW * i, t),
                                            Offset(l + thirdW * i, b),
                                            strokeWidth = 1.dp.toPx()
                                        )
                                        drawLine(
                                            guideColor,
                                            Offset(l, t + thirdH * i),
                                            Offset(r, t + thirdH * i),
                                            strokeWidth = 1.dp.toPx()
                                        )
                                    }

                                    // Corner handles
                                    val handleR = 7.dp.toPx()
                                    listOf(
                                        Offset(l, t),
                                        Offset(r, t),
                                        Offset(l, b),
                                        Offset(r, b)
                                    ).forEach { corner ->
                                        drawCircle(primaryColor, radius = handleR, center = corner)
                                        drawCircle(
                                            Color.White,
                                            radius = handleR,
                                            center = corner,
                                            style = Stroke(width = 2.dp.toPx())
                                        )
                                    }
                                }
                            }
                        }
                    } else if (loadError != null) {
                        Text(
                            text = loadError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        CircularProgressIndicator(color = Color.White)
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            if (cropRect.isFullImage()) {
                                onApplyCrop(sourceUri)
                                return@Button
                            }
                            isSaving = true
                            scope.launch {
                                val result = PdfDocumentHelper.cropAndSaveToCache(context, sourceUri, cropRect)
                                isSaving = false
                                result.onSuccess { croppedUri ->
                                    onApplyCrop(croppedUri)
                                }.onFailure { err ->
                                    loadError = err.message ?: "Failed to crop image"
                                }
                            }
                        },
                        enabled = !isSaving && previewBitmap != null,
                        shape = RoundedCornerShape(12.dp),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("crop_apply_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Cropping…")
                        } else {
                            Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Apply Crop")
                        }
                    }
                }
            }
        }
    }
}
