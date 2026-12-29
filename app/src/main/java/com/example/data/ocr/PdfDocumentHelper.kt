package com.example.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

data class PdfInfo(
    val displayName: String,
    val pageCount: Int
)

/**
 * Pure normalized [0f..1f] crop rectangle, kept UI-independent for easy math & testing.
 */
data class NormalizedCropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)

    fun isFullImage(): Boolean = left <= 0.005f && top <= 0.005f && right >= 0.995f && bottom >= 0.995f

    fun clamped(minSize: Float = 0.08f): NormalizedCropRect {
        val safeL = left.coerceIn(0f, 1f - minSize)
        val safeT = top.coerceIn(0f, 1f - minSize)
        val safeR = right.coerceIn(safeL + minSize, 1f)
        val safeB = bottom.coerceIn(safeT + minSize, 1f)
        return NormalizedCropRect(safeL, safeT, safeR, safeB)
    }

    fun toPixelBounds(bitmapWidth: Int, bitmapHeight: Int): PixelCropBounds {
        val x = (left * bitmapWidth).roundToInt().coerceIn(0, (bitmapWidth - 1).coerceAtLeast(0))
        val y = (top * bitmapHeight).roundToInt().coerceIn(0, (bitmapHeight - 1).coerceAtLeast(0))
        val rightPx = (right * bitmapWidth).roundToInt().coerceIn(x + 1, bitmapWidth.coerceAtLeast(1))
        val bottomPx = (bottom * bitmapHeight).roundToInt().coerceIn(y + 1, bitmapHeight.coerceAtLeast(1))
        return PixelCropBounds(
            x = x,
            y = y,
            width = (rightPx - x).coerceAtLeast(1),
            height = (bottomPx - y).coerceAtLeast(1)
        )
    }
}

data class PixelCropBounds(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int
)

object PdfDocumentHelper {
    private val renderMutex = Mutex()

    suspend fun inspectPdf(context: Context, uri: Uri): Result<PdfInfo> = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            runCatching {
                val displayName = queryDisplayName(context, uri) ?: "document.pdf"
                val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: error("Could not open selected PDF")
                pfd.use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        if (renderer.pageCount <= 0) {
                            error("The selected PDF has no pages")
                        }
                        PdfInfo(displayName = displayName, pageCount = renderer.pageCount)
                    }
                }
            }
        }
    }

    suspend fun renderPdfThumbnail(
        context: Context,
        uri: Uri,
        pageIndex: Int,
        maxWidthPx: Int = 360
    ): Bitmap? = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            runCatching {
                renderPageBitmapLocked(context, uri, pageIndex, maxSidePx = maxWidthPx)
            }.getOrNull()
        }
    }

    suspend fun renderPdfPageToCacheFile(
        context: Context,
        uri: Uri,
        pageIndex: Int,
        maxSidePx: Int = 2200
    ): Result<Uri> = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            runCatching {
                val bitmap = renderPageBitmapLocked(context, uri, pageIndex, maxSidePx = maxSidePx)
                try {
                    val file = createCaptureFile(context, "pdf_p${pageIndex + 1}", "png")
                    FileOutputStream(file).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    Uri.fromFile(file)
                } finally {
                    bitmap.recycle()
                }
            }
        }
    }

    suspend fun loadOrientedBitmap(
        context: Context,
        uri: Uri,
        maxDim: Int = 2200
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > maxDim || (bounds.outHeight / sampleSize) > maxDim) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: error("Unable to read image")

            val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val rotationDegrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (rotationDegrees == 0f) return@runCatching decoded

            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (rotated !== decoded) decoded.recycle()
            rotated
        }
    }

    suspend fun cropAndSaveToCache(
        context: Context,
        sourceUri: Uri,
        cropRect: NormalizedCropRect
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = loadOrientedBitmap(context, sourceUri, maxDim = 2600).getOrThrow()
            try {
                val bounds = cropRect.clamped().toPixelBounds(bitmap.width, bitmap.height)
                val cropped = Bitmap.createBitmap(
                    bitmap,
                    bounds.x,
                    bounds.y,
                    bounds.width,
                    bounds.height
                )
                try {
                    val file = createCaptureFile(context, "crop", "png")
                    FileOutputStream(file).use { out ->
                        cropped.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    Uri.fromFile(file)
                } finally {
                    if (cropped !== bitmap) cropped.recycle()
                }
            } finally {
                bitmap.recycle()
            }
        }
    }

    private fun renderPageBitmapLocked(
        context: Context,
        uri: Uri,
        pageIndex: Int,
        maxSidePx: Int
    ): Bitmap {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
            ?: error("Could not open PDF")
        return pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                if (pageIndex !in 0 until renderer.pageCount) {
                    error("PDF page ${pageIndex + 1} is out of range")
                }
                renderer.openPage(pageIndex).use { page ->
                    val longest = maxOf(page.width, page.height).coerceAtLeast(1)
                    val scale = (maxSidePx.toFloat() / longest.toFloat()).coerceIn(0.4f, 4.0f)
                    val outW = (page.width * scale).roundToInt().coerceAtLeast(1)
                    val outH = (page.height * scale).roundToInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                    Canvas(bitmap).drawColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun createCaptureFile(context: Context, prefix: String, ext: String): File {
        val dir = File(context.cacheDir, "captures").apply { mkdirs() }
        return File(dir, "${prefix}_${System.currentTimeMillis()}_${System.nanoTime() % 10000}.$ext")
    }
}
