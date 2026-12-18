package com.example.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

enum class OcrLanguage(
    val code: String,
    val displayName: String,
    val engineLabel: String,
    val tessDataCode: String? = null
) {
    ENGLISH("en", "English (Printed & Handwriting)", "ML Kit On-Device"),
    HINDI("hi", "Hindi / Devanagari", "ML Kit On-Device"),
    KANNADA("kn", "Kannada (ಕನ್ನಡ)", "Tesseract On-Device", "kan"),
    URDU("ur", "Urdu (اردو)", "Tesseract On-Device", "urd")
}

data class OcrPageResult(
    val uri: Uri,
    val text: String,
    val blockCount: Int
)

class OcrEngine(private val context: Context) {
    private val httpClient = OkHttpClient()

    private val latinRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private val devanagariRecognizer by lazy {
        TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    }

    fun isTessModelDownloaded(language: OcrLanguage): Boolean {
        val code = language.tessDataCode ?: return true
        val file = File(File(context.filesDir, "tessdata"), "$code.traineddata")
        return file.exists() && file.length() > 10_000L
    }

    suspend fun downloadTessModel(language: OcrLanguage): Result<Unit> = withContext(Dispatchers.IO) {
        val code = language.tessDataCode ?: return@withContext Result.success(Unit)
        runCatching {
            val tessDir = File(context.filesDir, "tessdata").apply { mkdirs() }
            val targetFile = File(tessDir, "$code.traineddata")
            val tempFile = File(tessDir, "$code.traineddata.tmp")
            val url = "https://github.com/tesseract-ocr/tessdata_fast/raw/main/$code.traineddata"
            val request = Request.Builder().url(url).build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Failed to download $code OCR pack (HTTP ${response.code})")
                }
                val body = response.body ?: error("Empty response body")
                FileOutputStream(tempFile).use { out ->
                    body.byteStream().copyTo(out)
                }
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
        }
    }

    suspend fun extractFromImages(
        uris: List<Uri>,
        language: OcrLanguage
    ): Result<List<OcrPageResult>> = withContext(Dispatchers.IO) {
        runCatching {
            if (language.tessDataCode != null && !isTessModelDownloaded(language)) {
                downloadTessModel(language).getOrThrow()
            }
            uris.map { uri ->
                val bitmap = loadOrientedBitmap(uri)
                try {
                    when (language) {
                        OcrLanguage.ENGLISH -> {
                            val visionText = latinRecognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
                            OcrPageResult(
                                uri = uri,
                                text = reconstructStructuredText(visionText),
                                blockCount = visionText.textBlocks.size
                            )
                        }
                        OcrLanguage.HINDI -> {
                            val visionText = devanagariRecognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
                            OcrPageResult(
                                uri = uri,
                                text = reconstructStructuredText(visionText),
                                blockCount = visionText.textBlocks.size
                            )
                        }
                        OcrLanguage.KANNADA, OcrLanguage.URDU -> {
                            val tessCode = language.tessDataCode!!
                            val extracted = runTesseract(bitmap, tessCode)
                            OcrPageResult(
                                uri = uri,
                                text = extracted,
                                blockCount = extracted.split("\n\n").count { it.isNotBlank() }
                            )
                        }
                    }
                } finally {
                    bitmap.recycle()
                }
            }
        }
    }

    private fun runTesseract(bitmap: Bitmap, tessCode: String): String {
        val tess = TessBaseAPI()
        return try {
            val initialized = tess.init(context.filesDir.absolutePath, tessCode)
            if (!initialized) {
                error("Could not initialize local OCR engine for '$tessCode'")
            }
            tess.setImage(bitmap)
            (tess.utF8Text ?: "").trim()
        } finally {
            runCatching { tess.recycle() }
        }
    }

    private fun loadOrientedBitmap(uri: Uri): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val maxDim = 2200
        var sampleSize = 1
        while ((bounds.outWidth / sampleSize) > maxDim || (bounds.outHeight / sampleSize) > maxDim) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: error("Unable to read selected image")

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
        if (rotationDegrees == 0f) return decoded

        val matrix = Matrix().apply { postRotate(rotationDegrees) }
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (rotated !== decoded) decoded.recycle()
        return rotated
    }

    companion object {
        fun reconstructStructuredText(visionText: Text): String {
            if (visionText.textBlocks.isEmpty()) return visionText.text.trim()

            // Sort blocks top-to-bottom, then left-to-right for reading order
            val sortedBlocks = visionText.textBlocks.sortedWith(
                compareBy<Text.TextBlock> { it.boundingBox?.top ?: 0 }
                    .thenBy { it.boundingBox?.left ?: 0 }
            )

            val sb = StringBuilder()
            var prevBottom: Int? = null
            var prevAvgLineHeight = 32f

            for (block in sortedBlocks) {
                val lines = block.lines.sortedBy { it.boundingBox?.top ?: 0 }
                if (lines.isEmpty()) continue

                val avgHeight = lines.mapNotNull { it.boundingBox?.height()?.toFloat() }
                    .average()
                    .toFloat()
                    .takeIf { it > 0f } ?: prevAvgLineHeight

                val blockTop = block.boundingBox?.top ?: 0
                if (sb.isNotEmpty()) {
                    val gap = if (prevBottom != null) blockTop - prevBottom else 0
                    if (gap > avgHeight * 0.9f) {
                        sb.append("\n\n")
                    } else {
                        sb.append("\n")
                    }
                }

                lines.forEachIndexed { idx, line ->
                    if (idx > 0) sb.append("\n")
                    sb.append(line.text.trim())
                }

                prevBottom = block.boundingBox?.bottom
                prevAvgLineHeight = avgHeight
            }
            return sb.toString().trim()
        }

        fun combinePages(pages: List<OcrPageResult>): String {
            return pages
                .map { it.text.trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n\n")
        }
    }
}
