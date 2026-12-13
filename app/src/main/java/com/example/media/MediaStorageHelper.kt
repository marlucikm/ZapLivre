package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class StrokePath(
    val points: List<Pair<Float, Float>>,
    val colorInt: Int,
    val strokeWidth: Float
)

data class StoredFileInfo(
    val internalUri: String,
    val fileName: String,
    val sizeBytes: Long,
    val mimeType: String
)

sealed class FileImportResult {
    data class Success(val info: StoredFileInfo) : FileImportResult()
    data class Error(val message: String) : FileImportResult()
}

object MediaStorageHelper {
    const val MAX_AUDIO_BYTES = 180L * 1024L * 1024L // 180 MB
    const val MAX_DOC_BYTES = 180L * 1024L * 1024L

    private fun mediaDir(context: Context): File {
        return File(context.filesDir, "zap_media").apply { if (!exists()) mkdirs() }
    }

    private fun docsDir(context: Context): File {
        return File(context.filesDir, "zap_docs").apply { if (!exists()) mkdirs() }
    }

    fun copyUriToInternalFile(context: Context, uri: Uri, prefix: String, extension: String): String? {
        return try {
            val dest = File(mediaDir(context), "${prefix}_${UUID.randomUUID()}.$extension")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            Uri.fromFile(dest).toString()
        } catch (_: Exception) {
            null
        }
    }

    fun importFileWithSizeLimit(
        context: Context,
        uri: Uri,
        maxBytes: Long = MAX_DOC_BYTES
    ): FileImportResult {
        var displayName = "arquivo_${System.currentTimeMillis()}"
        var declaredSize = -1L

        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        declaredSize = cursor.getLong(sizeIdx)
                    }
                }
            }
        }

        if (declaredSize > maxBytes) {
            val mb = declaredSize / (1024 * 1024)
            return FileImportResult.Error("O arquivo tem ${mb} MB e ultrapassa o limite máximo de 180 MB.")
        }

        // Sanitize filename to prevent path traversal
        val safeName = displayName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace("..", "")
            .replace(Regex("[^A-Za-z0-9._\\- ()]"), "_")
            .ifBlank { "arquivo_${System.currentTimeMillis()}" }

        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        val baseDir = docsDir(context)
        val dest = File(baseDir, "${UUID.randomUUID()}_$safeName")
        val canonicalBase = baseDir.canonicalPath
        if (!dest.canonicalPath.startsWith(canonicalBase + File.separator)) {
            return FileImportResult.Error("Nome de arquivo inválido.")
        }

        return try {
            var copiedBytes = 0L
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        copiedBytes += read
                        if (copiedBytes > maxBytes) {
                            dest.delete()
                            return FileImportResult.Error("Arquivo excede o limite de 180 MB.")
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: return FileImportResult.Error("Não foi possível ler o arquivo selecionado.")

            FileImportResult.Success(
                StoredFileInfo(
                    internalUri = Uri.fromFile(dest).toString(),
                    fileName = safeName,
                    sizeBytes = copiedBytes,
                    mimeType = mime
                )
            )
        } catch (_: Exception) {
            dest.delete()
            FileImportResult.Error("Falha ao importar arquivo.")
        }
    }

    fun getContentUriForInternalFile(context: Context, internalUriString: String): Uri? {
        return try {
            val path = Uri.parse(internalUriString).path ?: return null
            val file = File(path)
            if (!file.exists()) return null
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (_: Exception) {
            null
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1.0) "%.1f MB".format(mb) else "%.0f KB".format(kb.coerceAtLeast(1.0))
    }

    fun createTempCameraUri(context: Context, prefix: String, extension: String): Pair<Uri, File> {
        val dir = File(context.cacheDir, "cam_temp").apply { if (!exists()) mkdirs() }
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}.$extension")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return uri to file
    }

    fun getVideoDurationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            durStr?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    fun getAudioDurationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            durStr?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    fun renderStickerBitmapToFile(
        context: Context,
        baseImageUri: Uri?,
        overlayText: String,
        textColorInt: Int,
        strokes: List<StrokePath>,
        canvasSizePx: Int = 512
    ): String? {
        return try {
            val bitmap = Bitmap.createBitmap(canvasSizePx, canvasSizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            if (baseImageUri != null) {
                context.contentResolver.openInputStream(baseImageUri)?.use { input ->
                    val decoded = BitmapFactory.decodeStream(input)
                    if (decoded != null) {
                        val scale = maxOf(
                            canvasSizePx.toFloat() / decoded.width,
                            canvasSizePx.toFloat() / decoded.height
                        )
                        val scaledW = (decoded.width * scale).toInt()
                        val scaledH = (decoded.height * scale).toInt()
                        val left = (canvasSizePx - scaledW) / 2
                        val top = (canvasSizePx - scaledH) / 2
                        val scaled = Bitmap.createScaledBitmap(decoded, scaledW, scaledH, true)
                        canvas.drawBitmap(scaled, left.toFloat(), top.toFloat(), null)
                        if (scaled !== decoded) scaled.recycle()
                        decoded.recycle()
                    }
                }
            } else {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.parseColor("#0A5C47")
                }
                canvas.drawRoundRect(
                    16f, 16f, (canvasSizePx - 16).toFloat(), (canvasSizePx - 16).toFloat(),
                    64f, 64f, bgPaint
                )
            }

            strokes.forEach { stroke ->
                if (stroke.points.size >= 2) {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = stroke.colorInt
                        style = Paint.Style.STROKE
                        strokeWidth = stroke.strokeWidth
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                    }
                    val path = Path()
                    stroke.points.forEachIndexed { index, (nx, ny) ->
                        val px = nx * canvasSizePx
                        val py = ny * canvasSizePx
                        if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    canvas.drawPath(path, paint)
                }
            }

            if (overlayText.isNotBlank()) {
                val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.BLACK
                    textSize = 56f
                    textAlign = Paint.Align.CENTER
                    style = Paint.Style.STROKE
                    strokeWidth = 10f
                    isFakeBoldText = true
                }
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textColorInt
                    textSize = 56f
                    textAlign = Paint.Align.CENTER
                    style = Paint.Style.FILL
                    isFakeBoldText = true
                }
                val lines = overlayText.chunked(18)
                val startY = canvasSizePx - 48f - (lines.size - 1) * 64f
                lines.forEachIndexed { idx, line ->
                    val y = startY + idx * 64f
                    canvas.drawText(line, canvasSizePx / 2f, y, outlinePaint)
                    canvas.drawText(line, canvasSizePx / 2f, y, fillPaint)
                }
            }

            val dest = File(mediaDir(context), "sticker_${UUID.randomUUID()}.png")
            FileOutputStream(dest).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bitmap.recycle()
            Uri.fromFile(dest).toString()
        } catch (_: Exception) {
            null
        }
    }
}
