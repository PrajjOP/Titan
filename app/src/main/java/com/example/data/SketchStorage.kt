package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private const val TAG = "SketchStorage"

data class PdfDocumentHandle(
    val uri: Uri,
    val fileName: String,
    val pageCount: Int,
    val currentPage: Int = 0
)

class SketchStorage(private val context: Context) {

    private fun userDir(userId: String): File {
        val safeUser = userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val dir = File(context.filesDir, "sketches/$safeUser")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getSketchFile(userId: String, fileName: String): File {
        val cleanName = File(fileName).name
        return File(userDir(userId), cleanName)
    }

    suspend fun saveBitmap(userId: String, bitmap: Bitmap, prefix: String = "sketch"): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val fileName = "${prefix}_${UUID.randomUUID().toString().take(12)}.png"
                val outFile = getSketchFile(userId, fileName)
                FileOutputStream(outFile).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
                }
                Result.success(fileName)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save sketch bitmap", e)
                Result.failure(e)
            }
        }

    suspend fun loadSketchBitmap(userId: String, fileName: String): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val file = getSketchFile(userId, fileName)
                if (!file.exists()) return@withContext null
                BitmapFactory.decodeFile(file.absolutePath)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load sketch bitmap", e)
                null
            }
        }

    suspend fun deleteSketchFile(userId: String, fileName: String) = withContext(Dispatchers.IO) {
        try {
            val file = getSketchFile(userId, fileName)
            if (file.exists()) file.delete()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to delete sketch file: $fileName", e)
        }
    }

    /**
     * Safely decodes a photo chosen via Android Photo Picker into a bounded bitmap
     * suitable for canvas annotation and multimodal AI input.
     */
    suspend fun decodePhotoUri(uri: Uri, maxDimension: Int = 1600): Result<Bitmap> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    return@withContext Result.failure(IllegalArgumentException("Could not read selected image."))
                }
                var sampleSize = 1
                while (bounds.outWidth / sampleSize > maxDimension || bounds.outHeight / sampleSize > maxDimension) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                } ?: return@withContext Result.failure(IllegalStateException("Failed to decode selected image."))
                Result.success(decoded)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode photo URI", e)
                Result.failure(e)
            }
        }

    /**
     * Copies a SAF PDF URI into an app-local temp file and reads its page count
     * so multi-page PDF annotation works smoothly across page turns.
     */
    suspend fun openPdf(uri: Uri, displayName: String = "Document.pdf"): Result<Pair<File, PdfDocumentHandle>> =
        withContext(Dispatchers.IO) {
            try {
                val pdfCache = File(context.cacheDir, "imported_pdfs").apply { if (!exists()) mkdirs() }
                val localPdf = File(pdfCache, "pdf_${UUID.randomUUID().toString().take(8)}.pdf")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(localPdf).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext Result.failure(IllegalStateException("Unable to open PDF stream."))

                ParcelFileDescriptor.open(localPdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val pages = renderer.pageCount
                        if (pages <= 0) {
                            return@withContext Result.failure(IllegalStateException("PDF contains no readable pages."))
                        }
                        val handle = PdfDocumentHandle(
                            uri = Uri.fromFile(localPdf),
                            fileName = displayName,
                            pageCount = pages,
                            currentPage = 0
                        )
                        return@withContext Result.success(localPdf to handle)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to open PDF document", e)
                Result.failure(e)
            }
        }

    suspend fun renderPdfPage(pdfFile: File, pageIndex: Int, targetWidth: Int = 1400): Result<Bitmap> =
        withContext(Dispatchers.IO) {
            try {
                ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val safeIndex = pageIndex.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                        renderer.openPage(safeIndex).use { page ->
                            val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                            val outW = (page.width * scale).toInt().coerceIn(320, 2000)
                            val outH = (page.height * scale).toInt().coerceIn(320, 2600)
                            val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bitmap)
                            canvas.drawColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            Result.success(bitmap)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to render PDF page $pageIndex", e)
                Result.failure(e)
            }
        }
}
