package com.example.processing

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.EditedPhotoResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class GallerySaveSummary(
    val saved: Int,
    val failed: Int
)

class BatchExportManager(private val context: Context) {

    companion object {
        const val ALBUM_NAME = "OvaAI"
    }

    suspend fun saveToGallery(
        results: List<EditedPhotoResult>,
        onProgress: suspend (done: Int, saved: Int, failed: Int) -> Unit
    ): GallerySaveSummary = withContext(Dispatchers.IO) {
        var saved = 0
        var failed = 0

        results.forEachIndexed { index, result ->
            val ok = saveSingleImage(result)
            if (ok) saved++ else failed++
            onProgress(index + 1, saved, failed)
        }

        GallerySaveSummary(saved = saved, failed = failed)
    }

    private fun saveSingleImage(result: EditedPhotoResult): Boolean {
        if (!result.file.exists()) return false
        val resolver = context.contentResolver

        return try {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, result.fileName)
                put(MediaStore.Images.Media.MIME_TYPE, result.mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/$ALBUM_NAME"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }

            val insertedUri = resolver.insert(collection, values) ?: return false

            try {
                resolver.openOutputStream(insertedUri)?.use { out ->
                    FileInputStream(result.file).use { input ->
                        input.copyTo(out, bufferSize = 32 * 1024)
                    }
                } ?: run {
                    resolver.delete(insertedUri, null, null)
                    return false
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val doneValues = ContentValues().apply {
                        put(MediaStore.Images.Media.IS_PENDING, 0)
                    }
                    resolver.update(insertedUri, doneValues, null, null)
                }
                true
            } catch (_: Throwable) {
                resolver.delete(insertedUri, null, null)
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun createZipShareUri(
        results: List<EditedPhotoResult>,
        outputDir: File,
        onProgress: suspend (done: Int, total: Int) -> Unit
    ): Uri = withContext(Dispatchers.IO) {
        if (!outputDir.exists()) outputDir.mkdirs()

        // Clean up any previous ZIP exports in session cache
        outputDir.listFiles { file -> file.extension.equals("zip", ignoreCase = true) }
            ?.forEach { it.delete() }

        val canonicalDir = outputDir.canonicalFile
        val zipFile = File(canonicalDir, "OvaAI-${System.currentTimeMillis()}.zip").canonicalFile
        val dirPrefix = canonicalDir.path.trimEnd(File.separatorChar) + File.separator
        require(zipFile.path.startsWith(dirPrefix)) { "Invalid ZIP export destination." }
        val buffer = ByteArray(32 * 1024)

        ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zipOut ->
            results.forEachIndexed { index, result ->
                if (result.file.exists()) {
                    val safeEntryName = File(result.fileName).name
                        .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                        .ifBlank { "photo_${index + 1}.jpg" }
                    val entry = ZipEntry(safeEntryName)
                    zipOut.putNextEntry(entry)
                    BufferedInputStream(FileInputStream(result.file)).use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            zipOut.write(buffer, 0, read)
                        }
                    }
                    zipOut.closeEntry()
                }
                onProgress(index + 1, results.size)
            }
        }

        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            zipFile
        )
    }

    suspend fun saveHistoryThumbnail(sourceFile: File, historyId: String): File? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || historyId.isBlank()) return@withContext null
        try {
            val destFile = historyThumbnailFile(historyId)
            destFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
            val maxDim = kotlin.math.max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (maxDim / (sample * 2) >= 240) {
                sample *= 2
            }
            val decodeOpts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = android.graphics.BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts)
                ?: return@withContext null
            try {
                FileOutputStream(destFile).use { fos ->
                    bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, fos)
                }
            } finally {
                bmp.recycle()
            }
            destFile
        } catch (_: Throwable) {
            null
        }
    }

    fun historyThumbnailFile(historyId: String): File {
        val thumbsDir = File(context.filesDir, "history_thumbs").canonicalFile
        val safeId = historyId.replace(Regex("[^a-zA-Z0-9_-]"), "").take(128)
            .ifEmpty { "invalid_thumb" }
        val target = File(thumbsDir, "$safeId.jpg").canonicalFile
        val prefix = thumbsDir.path.trimEnd(File.separatorChar) + File.separator
        require(target.path.startsWith(prefix)) { "Invalid history thumbnail path." }
        return target
    }

    fun deleteHistoryThumbnail(historyId: String) {
        if (historyId.isBlank()) return
        try {
            historyThumbnailFile(historyId).delete()
        } catch (_: Throwable) {
        }
    }
}
