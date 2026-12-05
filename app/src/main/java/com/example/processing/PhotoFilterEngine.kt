package com.example.processing

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import com.example.model.BatchPhoto
import com.example.model.EditedPhotoResult
import com.example.model.FilenameTemplate
import com.example.model.FilterAdjustments
import com.example.model.FilterPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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

    suspend fun decodePreviewBitmap(
        uri: Uri,
        maxEdge: Int = PREVIEW_MAX_EDGE
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            decodeBitmapCapped(uri, maxEdge)
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun processPhoto(
        photo: BatchPhoto,
        index: Int,
        filter: FilterPreset,
        strength: Float,
        adjustments: FilterAdjustments,
        fullResolution: Boolean,
        filenameTemplate: FilenameTemplate,
        customPrefix: String,
        watermarkEnabled: Boolean,
        watermarkText: String,
        outputDir: File
    ): EditedPhotoResult = withTimeout(PER_PHOTO_TIMEOUT_MS) {
        withContext(Dispatchers.IO) {
            if (!outputDir.exists()) outputDir.mkdirs()

            val presetUnchanged = filter == FilterPreset.Original || strength <= 0f
            val unchanged = presetUnchanged && adjustments.isDefault && !watermarkEnabled

            if (unchanged) {
                val ext = getOriginalExtension(photo.displayName, photo.mimeType)
                val fileName = File(
                    buildOutputFileName(
                        index = index,
                        originalName = photo.displayName,
                        filter = filter,
                        template = filenameTemplate,
                        customPrefix = customPrefix,
                        ext = ext
                    )
                ).name
                val outFile = resolveConfinedOutputFile(outputDir, fileName)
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
                val fileName = File(
                    buildOutputFileName(
                        index = index,
                        originalName = photo.displayName,
                        filter = filter,
                        template = filenameTemplate,
                        customPrefix = customPrefix,
                        ext = ext
                    )
                ).name
                outFile = resolveConfinedOutputFile(outputDir, fileName)

                val w = srcBitmap.width.coerceAtLeast(1)
                val h = srcBitmap.height.coerceAtLeast(1)
                outBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)

                val blendedMatrix = buildBlendedFilterMatrix(filter, strength, adjustments)
                val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = ColorMatrixColorFilter(blendedMatrix)
                }
                val canvas = Canvas(outBitmap)
                canvas.drawBitmap(srcBitmap, 0f, 0f, paint)

                if (adjustments.vignette > 0.005f) {
                    drawVignette(canvas, w.toFloat(), h.toFloat(), adjustments.vignette)
                }
                if (watermarkEnabled && watermarkText.isNotBlank()) {
                    drawCreatorWatermark(canvas, w.toFloat(), h.toFloat(), watermarkText.trim())
                }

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

    private fun drawVignette(canvas: Canvas, width: Float, height: Float, intensity: Float) {
        val alpha = (intensity.coerceIn(0f, 0.8f) * 215f).roundToInt().coerceIn(0, 210)
        if (alpha <= 0) return
        val cx = width * 0.5f
        val cy = height * 0.5f
        val radius = (max(width, height) * 0.78f).coerceAtLeast(1f)
        val gradient = RadialGradient(
            cx,
            cy,
            radius,
            intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(alpha, 0, 0, 0)),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = gradient
        }
        canvas.drawRect(0f, 0f, width, height, paint)
    }

    private fun drawCreatorWatermark(canvas: Canvas, width: Float, height: Float, text: String) {
        val label = text.take(36)
        val minEdge = kotlin.math.min(width, height).coerceAtLeast(100f)
        val textSize = (minEdge * 0.032f).coerceIn(14f, 64f)
        val margin = (minEdge * 0.035f).coerceIn(14f, 72f)
        val padH = textSize * 0.65f
        val padV = textSize * 0.38f

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(240, 244, 246, 252)
            this.textSize = textSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(4f, 0f, 2f, Color.argb(140, 0, 0, 0))
        }
        val textWidth = textPaint.measureText(label)
        val fm = textPaint.fontMetrics
        val textHeight = fm.descent - fm.ascent

        val pillRight = width - margin
        val pillBottom = height - margin
        val pillLeft = (pillRight - textWidth - padH * 2f).coerceAtLeast(margin)
        val pillTop = (pillBottom - textHeight - padV * 2f).coerceAtLeast(margin)

        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(148, 7, 10, 24)
        }
        val radius = (pillBottom - pillTop) * 0.35f
        canvas.drawRoundRect(pillLeft, pillTop, pillRight, pillBottom, radius, radius, pillPaint)

        val baseline = pillTop + padV - fm.ascent
        canvas.drawText(label, pillLeft + padH, baseline, textPaint)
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
        const val PREVIEW_MAX_EDGE = 720
        private const val PER_PHOTO_TIMEOUT_MS = 30_000L

        fun cleanBaseName(filename: String): String {
            val withoutExt = filename.replace(Regex("\\.[^.]+$"), "")
            val sanitized = withoutExt.replace(Regex("[^a-zA-Z0-9_-]+"), "_")
                .trim('_')
                .take(48)
            return sanitized.ifEmpty { "photo" }
        }

        fun buildOutputFileName(
            index: Int,
            originalName: String,
            filter: FilterPreset,
            template: FilenameTemplate,
            customPrefix: String,
            ext: String
        ): String {
            val prefixNum = (index + 1).toString().padStart(3, '0')
            val cleanBase = cleanBaseName(originalName)
            val lookSlug = filter.label.lowercase()
            return when (template) {
                FilenameTemplate.NUMBERED -> "${prefixNum}_${cleanBase}_$lookSlug.$ext"
                FilenameTemplate.DATED -> {
                    val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                    "${dateStamp}_${prefixNum}_${cleanBase}_$lookSlug.$ext"
                }
                FilenameTemplate.CUSTOM_PREFIX -> {
                    val safePrefix = cleanBaseName(customPrefix.ifBlank { "SiLab" }).take(24)
                    "${safePrefix}_${prefixNum}_${cleanBase}.$ext"
                }
            }
        }

        fun getOutputExtension(mime: String): String = when (mime) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }

        private fun resolveConfinedOutputFile(outputDir: File, fileName: String): File {
            val safeName = File(fileName).name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .ifBlank { "photo.jpg" }
            val dirCanonical = outputDir.canonicalFile
            val target = File(dirCanonical, safeName).canonicalFile
            val prefix = dirCanonical.path.trimEnd(File.separatorChar) + File.separator
            require(target.path.startsWith(prefix)) {
                "Refusing output path outside session export directory."
            }
            return target
        }

        fun getOriginalExtension(filename: String, mime: String): String {
            val leafName = File(filename).name
            val match = Regex("\\.([a-zA-Z0-9]{1,8})$").find(leafName)
            if (match != null) {
                return match.groupValues[1].lowercase()
                    .replace("jpeg", "jpg")
                    .ifEmpty { "jpg" }
            }
            val mimeExt = mime.substringAfter('/', "jpg")
                .substringBefore(';')
                .lowercase()
                .replace(Regex("[^a-z0-9]"), "")
                .replace("jpeg", "jpg")
                .take(8)
            return mimeExt.ifEmpty { "jpg" }
        }

        private fun preferredOutputMime(inputMime: String, hasAlpha: Boolean): String = when (inputMime) {
            "image/png" -> if (hasAlpha) "image/png" else "image/jpeg"
            "image/webp" -> "image/webp"
            else -> "image/jpeg"
        }

        fun buildBlendedFilterMatrix(
            preset: FilterPreset,
            strength: Float,
            adjustments: FilterAdjustments = FilterAdjustments()
        ): ColorMatrix {
            val amount = strength.coerceIn(0f, 1f)
            val baseMatrix = if (preset == FilterPreset.Original || amount <= 0f) {
                ColorMatrix()
            } else {
                val target = buildFilterMatrix(preset).array
                val identity = ColorMatrix().array
                val blended = FloatArray(20)
                val inv = 1f - amount
                for (i in 0 until 20) {
                    blended[i] = identity[i] * inv + target[i] * amount
                }
                ColorMatrix(blended)
            }

            if (kotlin.math.abs(adjustments.exposure) >= 0.005f) {
                baseMatrix.postConcat(brightnessMatrix(1f + adjustments.exposure.coerceIn(-0.5f, 0.5f) * 0.7f))
            }
            if (kotlin.math.abs(adjustments.contrast) >= 0.005f) {
                baseMatrix.postConcat(contrastMatrix(1f + adjustments.contrast.coerceIn(-0.4f, 0.4f)))
            }
            if (kotlin.math.abs(adjustments.warmth) >= 0.005f) {
                val w = adjustments.warmth.coerceIn(-0.5f, 0.5f)
                baseMatrix.postConcat(hueRotateMatrix(-w * 18f))
                baseMatrix.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1f + (w * 0.14f), 0f, 0f, 0f, 0f,
                            0f, 1f + (w * 0.03f), 0f, 0f, 0f,
                            0f, 0f, 1f - (w * 0.16f), 0f, 0f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            if (kotlin.math.abs(adjustments.saturation) >= 0.005f) {
                baseMatrix.postConcat(saturateMatrix((1f + adjustments.saturation.coerceIn(-0.5f, 0.5f)).coerceAtLeast(0f)))
            }
            return baseMatrix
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
