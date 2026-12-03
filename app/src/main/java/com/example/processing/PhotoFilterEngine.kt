package com.example.processing

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import com.example.model.BatchPhoto
import com.example.model.EditedPhotoResult
import com.example.model.FilterPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

class PhotoFilterEngine(private val context: Context) {

    suspend fun inspectPhotoMetadata(uri: Uri): Pair<String, String> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri)?.lowercase() ?: "image/jpeg"
        var displayName = "photo"
        try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    }
                }
            }
        } catch (_: Throwable) {
            // Fall back to default photo name if provider blocks metadata query
        }
        displayName to mimeType
    }

    suspend fun processPhoto(
        photo: BatchPhoto,
        index: Int,
        filter: FilterPreset,
        strength: Float,
        fullResolution: Boolean,
        outputDir: File
    ): EditedPhotoResult = withTimeout(PER_PHOTO_TIMEOUT_MS) {
        withContext(Dispatchers.IO) {
            if (!outputDir.exists()) outputDir.mkdirs()

            val unchanged = filter == FilterPreset.Original || strength <= 0f
            val prefix = (index + 1).toString().padStart(3, '0')
            val cleanBase = cleanBaseName(photo.displayName)

            if (unchanged) {
                val ext = getOriginalExtension(photo.displayName, photo.mimeType)
                val fileName = "${prefix}_${cleanBase}_${filter.label.lowercase()}.$ext"
                val outFile = File(outputDir, fileName)
                try {
                    copyOriginalBytes(context.contentResolver, photo.sourceUri, outFile)
                } catch (t: Throwable) {
                    outFile.delete()
                    throw t
                }
                return@withContext EditedPhotoResult(
                    file = outFile,
                    fileName = fileName,
                    mimeType = photo.mimeType,
                    cacheBust = System.currentTimeMillis()
                )
            }

            val maxEdge = if (fullResolution) Int.MAX_VALUE else FAST_HIGH_RES_MAX_EDGE
            val srcBitmap = decodeBitmapCapped(photo.sourceUri, maxEdge)
            var outBitmap: Bitmap? = null
            var outFile: File? = null

            try {
                val targetMime = preferredOutputMime(
                    inputMime = photo.mimeType,
                    hasAlpha = srcBitmap.hasAlpha()
                )
                val ext = getOutputExtension(targetMime)
                val fileName = "${prefix}_${cleanBase}_${filter.label.lowercase()}.$ext"
                outFile = File(outputDir, fileName)

                outBitmap = Bitmap.createBitmap(
                    srcBitmap.width.coerceAtLeast(1),
                    srcBitmap.height.coerceAtLeast(1),
                    Bitmap.Config.ARGB_8888
                )

                val blendedMatrix = buildBlendedFilterMatrix(filter, strength)
                val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = ColorMatrixColorFilter(blendedMatrix)
                }
                val canvas = Canvas(outBitmap)
                canvas.drawBitmap(srcBitmap, 0f, 0f, paint)

                FileOutputStream(outFile).use { fos ->
                    val format = when (targetMime) {
                        "image/png" -> Bitmap.CompressFormat.PNG
                        "image/webp" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            Bitmap.CompressFormat.WEBP_LOSSY
                        } else {
                            @Suppress("DEPRECATION")
                            Bitmap.CompressFormat.WEBP
                        }
                        else -> Bitmap.CompressFormat.JPEG
                    }
                    val quality = if (format == Bitmap.CompressFormat.PNG) 100 else 94
                    val ok = outBitmap.compress(format, quality, fos)
                    if (!ok) throw IllegalStateException("Could not encode processed image.")
                }

                EditedPhotoResult(
                    file = outFile,
                    fileName = fileName,
                    mimeType = targetMime,
                    cacheBust = System.currentTimeMillis()
                )
            } catch (t: Throwable) {
                outFile?.delete()
                throw t
            } finally {
                srcBitmap.recycle()
                outBitmap?.recycle()
            }
        }
    }

    private fun decodeBitmapCapped(uri: Uri, maxEdge: Int): Bitmap {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val source = ImageDecoder.createSource(resolver, uri)
                return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.memorySizePolicy = ImageDecoder.MEMORY_POLICY_LOW_RAM
                    decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
                    decoder.isMutableRequired = false

                    val srcWidth = info.size.width
                    val srcHeight = info.size.height
                    val longest = max(srcWidth, srcHeight)
                    if (maxEdge < Int.MAX_VALUE && longest > maxEdge && srcWidth > 0 && srcHeight > 0) {
                        val scale = maxEdge.toFloat() / longest.toFloat()
                        val targetW = (srcWidth * scale).roundToInt().coerceAtLeast(1)
                        val targetH = (srcHeight * scale).roundToInt().coerceAtLeast(1)
                        decoder.setTargetSize(targetW, targetH)
                    }
                }
            } catch (_: Throwable) {
                // Fall back to stream-based BitmapFactory decode if provider source is non-seekable
            }
        }

        return decodeWithBitmapFactory(resolver, uri, maxEdge)
    }

    private fun decodeWithBitmapFactory(
        resolver: ContentResolver,
        uri: Uri,
        maxEdge: Int
    ): Bitmap {
        val boundsOpts = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        resolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, boundsOpts)
        } ?: throw IllegalStateException("Could not open photo stream.")

        val sampleSize = calculateInSampleSize(
            width = boundsOpts.outWidth,
            height = boundsOpts.outHeight,
            maxEdge = maxEdge
        )

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
            }
        }
        val decoded = resolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOpts)
        } ?: throw IllegalStateException("Could not decode image.")

        val orientation = try {
            resolver.openInputStream(uri)?.use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Throwable) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val oriented = applyExifOrientation(decoded, orientation)
        val longest = max(oriented.width, oriented.height)
        if (maxEdge < Int.MAX_VALUE && longest > maxEdge) {
            val scale = maxEdge.toFloat() / longest.toFloat()
            val targetW = (oriented.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (oriented.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(oriented, targetW, targetH, true)
            if (scaled !== oriented) oriented.recycle()
            return scaled
        }
        return oriented
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxEdge: Int): Int {
        if (maxEdge == Int.MAX_VALUE || width <= 0 || height <= 0) return 1
        var sampleSize = 1
        var longest = max(width, height)
        while (longest / 2 >= maxEdge) {
            sampleSize *= 2
            longest /= 2
        }
        return sampleSize
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private fun copyOriginalBytes(resolver: ContentResolver, uri: Uri, dest: File) {
        resolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output, bufferSize = 32 * 1024)
            }
        } ?: throw IllegalStateException("Could not read original photo.")
    }

    companion object {
        const val FAST_HIGH_RES_MAX_EDGE = 2560
        private const val PER_PHOTO_TIMEOUT_MS = 30_000L

        fun cleanBaseName(filename: String): String {
            val withoutExt = filename.replace(Regex("\\.[^.]+$"), "")
            val sanitized = withoutExt.replace(Regex("[^a-zA-Z0-9_-]+"), "_")
                .trim('_')
                .take(60)
            return sanitized.ifEmpty { "photo" }
        }

        fun getOutputExtension(mime: String): String = when (mime) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }

        fun getOriginalExtension(filename: String, mime: String): String {
            val match = Regex("\\.([^.]+)$").find(filename)
            if (match != null) return match.groupValues[1].lowercase()
            return (mime.substringAfter('/', "jpg")).replace("jpeg", "jpg")
        }

        private fun preferredOutputMime(inputMime: String, hasAlpha: Boolean): String = when (inputMime) {
            "image/png" -> if (hasAlpha) "image/png" else "image/jpeg"
            "image/webp" -> "image/webp"
            else -> "image/jpeg"
        }

        fun buildBlendedFilterMatrix(preset: FilterPreset, strength: Float): ColorMatrix {
            val amount = strength.coerceIn(0f, 1f)
            if (preset == FilterPreset.Original || amount <= 0f) return ColorMatrix()

            val target = buildFilterMatrix(preset).array
            val identity = ColorMatrix().array
            val blended = FloatArray(20)
            val inv = 1f - amount
            for (i in 0 until 20) {
                blended[i] = identity[i] * inv + target[i] * amount
            }
            return ColorMatrix(blended)
        }

        fun buildFilterMatrix(preset: FilterPreset): ColorMatrix {
            val matrix = ColorMatrix()
            when (preset) {
                FilterPreset.Original -> Unit
                FilterPreset.Warm -> {
                    matrix.postConcat(sepiaMatrix(0.17f))
                    matrix.postConcat(saturateMatrix(1.15f))
                    matrix.postConcat(hueRotateMatrix(-7f))
                    matrix.postConcat(contrastMatrix(1.02f))
                }
                FilterPreset.Cool -> {
                    matrix.postConcat(saturateMatrix(0.96f))
                    matrix.postConcat(hueRotateMatrix(13f))
                    matrix.postConcat(contrastMatrix(1.03f))
                }
                FilterPreset.Mono -> {
                    matrix.postConcat(saturateMatrix(0f))
                    matrix.postConcat(contrastMatrix(1.08f))
                }
                FilterPreset.Vintage -> {
                    matrix.postConcat(sepiaMatrix(0.38f))
                    matrix.postConcat(saturateMatrix(0.78f))
                    matrix.postConcat(contrastMatrix(0.93f))
                    matrix.postConcat(brightnessMatrix(1.04f))
                }
                FilterPreset.Vivid -> {
                    matrix.postConcat(saturateMatrix(1.55f))
                    matrix.postConcat(contrastMatrix(1.08f))
                }
                FilterPreset.Bright -> {
                    matrix.postConcat(brightnessMatrix(1.14f))
                    matrix.postConcat(contrastMatrix(1.04f))
                    matrix.postConcat(saturateMatrix(1.04f))
                }
            }
            return matrix
        }

        private fun sepiaMatrix(amount: Float): ColorMatrix {
            val a = amount.coerceIn(0f, 1f)
            val inv = 1f - a
            return ColorMatrix(
                floatArrayOf(
                    0.393f + 0.607f * inv, 0.769f - 0.769f * inv, 0.189f - 0.189f * inv, 0f, 0f,
                    0.349f - 0.349f * inv, 0.686f + 0.314f * inv, 0.168f - 0.168f * inv, 0f, 0f,
                    0.272f - 0.272f * inv, 0.534f - 0.534f * inv, 0.131f + 0.869f * inv, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }

        private fun saturateMatrix(saturation: Float): ColorMatrix =
            ColorMatrix().apply { setSaturation(saturation) }

        private fun hueRotateMatrix(degrees: Float): ColorMatrix {
            val rad = Math.toRadians(degrees.toDouble())
            val cosVal = cos(rad).toFloat()
            val sinVal = sin(rad).toFloat()
            return ColorMatrix(
                floatArrayOf(
                    0.213f + cosVal * 0.787f - sinVal * 0.213f,
                    0.715f - cosVal * 0.715f - sinVal * 0.715f,
                    0.072f - cosVal * 0.072f + sinVal * 0.928f,
                    0f, 0f,
                    0.213f - cosVal * 0.213f + sinVal * 0.143f,
                    0.715f + cosVal * 0.285f + sinVal * 0.140f,
                    0.072f - cosVal * 0.072f - sinVal * 0.283f,
                    0f, 0f,
                    0.213f - cosVal * 0.213f - sinVal * 0.787f,
                    0.715f - cosVal * 0.715f + sinVal * 0.715f,
                    0.072f + cosVal * 0.928f + sinVal * 0.072f,
                    0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }

        private fun contrastMatrix(contrast: Float): ColorMatrix {
            val translate = 255f * 0.5f * (1f - contrast)
            return ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }

        private fun brightnessMatrix(brightness: Float): ColorMatrix =
            ColorMatrix(
                floatArrayOf(
                    brightness, 0f, 0f, 0f, 0f,
                    0f, brightness, 0f, 0f, 0f,
                    0f, 0f, brightness, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
    }
}
