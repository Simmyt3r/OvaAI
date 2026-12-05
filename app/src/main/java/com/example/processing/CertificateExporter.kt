package com.example.processing

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.R
import com.example.model.AiToolTutorial
import com.example.model.AiTutorialsCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CertificateData(
    val recipientName: String,
    val recipientEmail: String,
    val certificateId: String,
    val issuedDateText: String
)

data class ModuleCertificateData(
    val moduleId: String,
    val moduleTitle: String,
    val moduleSubtitle: String,
    val skillsSummary: String,
    val recipientName: String,
    val recipientEmail: String,
    val verificationId: String,
    val issuedDateText: String,
    val isMasterCertificate: Boolean = false
)

data class CertificateExportResult(
    val uri: Uri,
    val savedToDeviceStorage: Boolean
)

class TutorialProgressStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val validToolIds = AiTutorialsCatalog.toolTutorials.map { it.id }.toSet()

    fun getCompletedToolIds(): Set<String> {
        val raw = prefs.getStringSet(KEY_COMPLETED_TOOLS, emptySet()).orEmpty()
        return raw.filter { it in validToolIds }.toSet()
    }

    fun setToolCompleted(toolId: String, completed: Boolean): Set<String> {
        if (toolId !in validToolIds) return getCompletedToolIds()
        val updated = getCompletedToolIds().toMutableSet()
        val editor = prefs.edit()
        if (completed) {
            updated.add(toolId)
            val tsKey = "$KEY_COMPLETED_AT_PREFIX$toolId"
            if (!prefs.contains(tsKey)) {
                editor.putLong(tsKey, System.currentTimeMillis())
            }
        } else {
            updated.remove(toolId)
            editor.remove("$KEY_COMPLETED_AT_PREFIX$toolId")
        }
        editor.putStringSet(KEY_COMPLETED_TOOLS, updated).apply()
        return updated
    }

    fun getCompletionTimestamp(toolId: String): Long {
        val tsKey = "$KEY_COMPLETED_AT_PREFIX$toolId"
        val existing = prefs.getLong(tsKey, 0L)
        if (existing > 0L) return existing
        val now = System.currentTimeMillis()
        if (getCompletedToolIds().contains(toolId)) {
            prefs.edit().putLong(tsKey, now).apply()
        }
        return now
    }

    fun buildCertificateData(
        userId: String,
        displayName: String,
        email: String
    ): CertificateData {
        val cleanName = sanitizeRecipientName(displayName)
        val cleanEmail = sanitizeRecipientEmail(email)
        val certId = buildVerificationId(userId = userId, moduleCode = "ALL")
        val dateText = formatIssueDate(System.currentTimeMillis())
        return CertificateData(
            recipientName = cleanName,
            recipientEmail = cleanEmail,
            certificateId = certId,
            issuedDateText = dateText
        )
    }

    fun buildModuleCertificate(
        tool: AiToolTutorial,
        userId: String,
        displayName: String,
        email: String
    ): ModuleCertificateData {
        val cleanName = sanitizeRecipientName(displayName)
        val cleanEmail = sanitizeRecipientEmail(email)
        val moduleCode = when (tool.id) {
            "gemini" -> "GEM"
            "chatgpt" -> "GPT"
            "midjourney" -> "MDJ"
            "firefly" -> "FLY"
            "ideogram_flux" -> "IDG"
            else -> tool.id.uppercase(Locale.US).take(3)
        }
        val completedAt = getCompletionTimestamp(tool.id)
        return ModuleCertificateData(
            moduleId = tool.id,
            moduleTitle = "${tool.toolName} Photo Editing",
            moduleSubtitle = tool.nickname,
            skillsSummary = tool.bestFor,
            recipientName = cleanName,
            recipientEmail = cleanEmail,
            verificationId = buildVerificationId(userId = userId, moduleCode = moduleCode),
            issuedDateText = formatIssueDate(completedAt),
            isMasterCertificate = false
        )
    }

    fun buildMasterCertificate(
        userId: String,
        displayName: String,
        email: String
    ): ModuleCertificateData {
        val cleanName = sanitizeRecipientName(displayName)
        val cleanEmail = sanitizeRecipientEmail(email)
        val latestTimestamp = AiTutorialsCatalog.toolTutorials
            .map { getCompletionTimestamp(it.id) }
            .maxOrNull() ?: System.currentTimeMillis()
        return ModuleCertificateData(
            moduleId = MASTER_MODULE_ID,
            moduleTitle = "Master AI Photo Editing (All 5 Modules)",
            moduleSubtitle = "Complete OvaAI Photo School Curriculum",
            skillsSummary = "Google Gemini, ChatGPT, Midjourney, Adobe Firefly, Ideogram & Flux + 24 image workflows.",
            recipientName = cleanName,
            recipientEmail = cleanEmail,
            verificationId = buildVerificationId(userId = userId, moduleCode = "ALL"),
            issuedDateText = formatIssueDate(latestTimestamp),
            isMasterCertificate = true
        )
    }

    private fun buildVerificationId(userId: String, moduleCode: String): String {
        val year = SimpleDateFormat("yyyy", Locale.US).format(Date())
        val seed = "$userId::$moduleCode::ovaai-silabs"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(seed.toByteArray(Charsets.UTF_8))
        val suffix = digest.take(4).joinToString("") { "%02X".format(it) }
        return "OVAAI-$year-$moduleCode-$suffix"
    }

    private fun formatIssueDate(timestampMillis: Long): String {
        val safeTime = if (timestampMillis > 0L) timestampMillis else System.currentTimeMillis()
        return SimpleDateFormat("MMMM d, yyyy", Locale.US).format(Date(safeTime))
    }

    private fun sanitizeRecipientName(displayName: String): String =
        displayName
            .replace(Regex("[\\p{Cntrl}]"), " ")
            .trim()
            .take(42)
            .ifBlank { "OvaAI Creator" }

    private fun sanitizeRecipientEmail(email: String): String =
        email
            .replace(Regex("[\\p{Cntrl}]"), "")
            .trim()
            .take(80)

    companion object {
        const val MASTER_MODULE_ID = "master_all_5"
        private const val PREFS_NAME = "ovaai_tutorial_progress"
        private const val KEY_COMPLETED_TOOLS = "completed_tool_ids"
        private const val KEY_COMPLETED_AT_PREFIX = "completed_at_"
    }
}

class CertificateExporter(private val context: Context) {

    suspend fun exportCertificatePdf(
        data: CertificateData,
        saveToDownloads: Boolean
    ): Result<CertificateExportResult> {
        val moduleData = ModuleCertificateData(
            moduleId = TutorialProgressStore.MASTER_MODULE_ID,
            moduleTitle = "Master AI Photo Editing (All 5 Modules)",
            moduleSubtitle = "Complete OvaAI Photo School Curriculum",
            skillsSummary = "Google Gemini, ChatGPT, Midjourney, Adobe Firefly, Ideogram & Flux + 24 image workflows.",
            recipientName = data.recipientName,
            recipientEmail = data.recipientEmail,
            verificationId = data.certificateId,
            issuedDateText = data.issuedDateText,
            isMasterCertificate = true
        )
        return exportModuleCertificatePdf(moduleData, saveToDownloads)
    }

    suspend fun exportCertificatePng(
        data: CertificateData
    ): Result<CertificateExportResult> {
        val moduleData = ModuleCertificateData(
            moduleId = TutorialProgressStore.MASTER_MODULE_ID,
            moduleTitle = "Master AI Photo Editing (All 5 Modules)",
            moduleSubtitle = "Complete OvaAI Photo School Curriculum",
            skillsSummary = "Google Gemini, ChatGPT, Midjourney, Adobe Firefly, Ideogram & Flux + 24 image workflows.",
            recipientName = data.recipientName,
            recipientEmail = data.recipientEmail,
            verificationId = data.certificateId,
            issuedDateText = data.issuedDateText,
            isMasterCertificate = true
        )
        return exportModuleCertificatePng(moduleData)
    }

    suspend fun exportModuleCertificatePdf(
        data: ModuleCertificateData,
        saveToDownloads: Boolean
    ): Result<CertificateExportResult> = withContext(Dispatchers.IO) {
        try {
            val safeId = sanitizeCertificateId(data.verificationId)
            val cacheFile = resolveConfinedCertificateFile("OvaAI-Certificate-$safeId.pdf")
            val pageWidth = 842
            val pageHeight = 595

            val pdf = PdfDocument()
            try {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
                val page = pdf.startPage(pageInfo)
                drawCertificateCanvas(
                    canvas = page.canvas,
                    width = pageWidth.toFloat(),
                    height = pageHeight.toFloat(),
                    data = data
                )
                pdf.finishPage(page)

                FileOutputStream(cacheFile).use { fos ->
                    pdf.writeTo(fos)
                }
            } finally {
                pdf.close()
            }

            if (saveToDownloads && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, cacheFile.name)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/OvaAI")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    try {
                        resolver.openOutputStream(uri)?.use { out ->
                            cacheFile.inputStream().use { input ->
                                input.copyTo(out, bufferSize = 16 * 1024)
                            }
                        } ?: throw IllegalStateException("Unable to open Downloads output stream.")
                        val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                        resolver.update(uri, done, null, null)
                        return@withContext Result.success(
                            CertificateExportResult(uri = uri, savedToDeviceStorage = true)
                        )
                    } catch (_: Throwable) {
                        resolver.delete(uri, null, null)
                    }
                }
            }

            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cacheFile
            )
            Result.success(CertificateExportResult(uri = shareUri, savedToDeviceStorage = false))
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun exportModuleCertificatePng(
        data: ModuleCertificateData
    ): Result<CertificateExportResult> = withContext(Dispatchers.IO) {
        val width = 1684
        val height = 1190
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            drawCertificateCanvas(
                canvas = canvas,
                width = width.toFloat(),
                height = height.toFloat(),
                data = data
            )

            val safeId = sanitizeCertificateId(data.verificationId)
            val fileName = "OvaAI-Certificate-$safeId.png"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/OvaAI"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val insertedUri = resolver.insert(collection, values)
                if (insertedUri != null) {
                    try {
                        resolver.openOutputStream(insertedUri)?.use { out ->
                            val ok = bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                            if (!ok) throw IllegalStateException("Failed to encode PNG.")
                        } ?: throw IllegalStateException("Could not open Gallery stream.")
                        val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                        resolver.update(insertedUri, done, null, null)
                        return@withContext Result.success(
                            CertificateExportResult(uri = insertedUri, savedToDeviceStorage = true)
                        )
                    } catch (_: Throwable) {
                        resolver.delete(insertedUri, null, null)
                    }
                }
            }

            val cacheFile = resolveConfinedCertificateFile(fileName)
            FileOutputStream(cacheFile).use { fos ->
                val ok = bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                if (!ok) throw IllegalStateException("Failed to encode PNG.")
            }
            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cacheFile
            )
            Result.success(CertificateExportResult(uri = shareUri, savedToDeviceStorage = false))
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            bitmap.recycle()
        }
    }

    private fun drawCertificateCanvas(
        canvas: Canvas,
        width: Float,
        height: Float,
        data: ModuleCertificateData
    ) {
        val scale = width / 842f
        fun s(v: Float): Float = v * scale

        val ovaLogo = decodeScaledBitmap(R.drawable.img_ovaai_logo_1796459548282, s(90f).toInt())
        val silabLogo = decodeScaledBitmap(R.drawable.silabs_logo, s(72f).toInt())

        val accentHex = when (data.moduleId) {
            "gemini" -> "#7B9AFF"
            "chatgpt" -> "#34D399"
            "midjourney" -> "#FBBF24"
            "firefly" -> "#FB7185"
            "ideogram_flux" -> "#C084FC"
            else -> "#7B9AFF"
        }

        try {
            // Obsidian base & elevated inner frame
            canvas.drawColor(Color.parseColor("#070A18"))

            val panelRect = RectF(s(24f), s(24f), width - s(24f), height - s(24f))
            val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0E1428")
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(panelRect, s(18f), s(18f), panelPaint)

            val outerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(accentHex)
                style = Paint.Style.STROKE
                strokeWidth = s(2.5f)
            }
            canvas.drawRoundRect(panelRect, s(18f), s(18f), outerBorderPaint)

            val innerRect = RectF(s(36f), s(36f), width - s(36f), height - s(36f))
            val goldBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FBBF24")
                alpha = 180
                style = Paint.Style.STROKE
                strokeWidth = s(1.2f)
            }
            canvas.drawRoundRect(innerRect, s(12f), s(12f), goldBorderPaint)

            // Top OvaAI Emblem
            val centerX = width / 2f
            if (ovaLogo != null) {
                drawCircularBitmap(canvas, ovaLogo, centerX, s(86f), s(26f))
            }

            val kickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(accentHex)
                textSize = s(11f)
                letterSpacing = 0.22f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(
                if (data.isMasterCertificate) "OVAAI PHOTO SCHOOL · MASTER CREDENTIAL" else "OVAAI PHOTO SCHOOL · MODULE CREDENTIAL",
                centerX,
                s(132f),
                kickerPaint
            )

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F4F6FC")
                textSize = s(28f)
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("CERTIFICATE OF COMPLETION", centerX, s(170f), titlePaint)

            val subLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#919CBF")
                textSize = s(11.5f)
                letterSpacing = 0.14f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("PROUDLY PRESENTED TO", centerX, s(212f), subLabelPaint)

            // Recipient Name
            val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FBBF24")
                textSize = s(35f)
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            canvas.drawText(data.recipientName, centerX, s(256f), namePaint)

            if (data.recipientEmail.isNotBlank()) {
                val emailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#919CBF")
                    textSize = s(11.5f)
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
                canvas.drawText(data.recipientEmail, centerX, s(278f), emailPaint)
            }

            // Gold accent divider
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FBBF24")
                strokeWidth = s(1.6f)
            }
            canvas.drawLine(centerX - s(160f), s(296f), centerX + s(160f), s(296f), linePaint)

            // Module Name & Achievement body
            val modulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F4F6FC")
                textSize = s(18f)
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(data.moduleTitle, centerX, s(332f), modulePaint)

            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#C5CCE2")
                textSize = s(13f)
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            canvas.drawText(
                data.moduleSubtitle,
                centerX,
                s(358f),
                bodyPaint
            )

            val skillLines = wrapText(data.skillsSummary, 76)
            skillLines.take(2).forEachIndexed { idx, line ->
                canvas.drawText(
                    line,
                    centerX,
                    s(384f + idx * 20f),
                    bodyPaint
                )
            }

            // Bottom footer divider
            val footerLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2A3566")
                strokeWidth = s(1f)
            }
            canvas.drawLine(s(72f), s(446f), width - s(72f), s(446f), footerLinePaint)

            // Bottom-left metadata (Date & Unique Verification ID)
            val metaLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#7E8BB3")
                textSize = s(9.5f)
                letterSpacing = 0.14f
                textAlign = Paint.Align.LEFT
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val metaValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F4F6FC")
                textSize = s(13f)
                textAlign = Paint.Align.LEFT
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("COMPLETED ON", s(72f), s(476f), metaLabelPaint)
            canvas.drawText(data.issuedDateText, s(72f), s(495f), metaValuePaint)
            canvas.drawText("UNIQUE VERIFICATION ID", s(72f), s(524f), metaLabelPaint)
            canvas.drawText(data.verificationId, s(72f), s(543f), metaValuePaint)

            // Bottom-right Parent Company Seal (SiLab & Co. Technologies Ltd.)
            if (silabLogo != null) {
                drawCircularBitmap(canvas, silabLogo, width - s(106f), s(505f), s(26f))
            }
            val rightAlignLabel = Paint(metaLabelPaint).apply { textAlign = Paint.Align.RIGHT }
            val rightAlignValue = Paint(metaValuePaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("ISSUED BY OVAAI · PARENT COMPANY", width - s(148f), s(486f), rightAlignLabel)
            canvas.drawText("SiLab & Co. Technologies Ltd.", width - s(148f), s(506f), rightAlignValue)
            val sitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(accentHex)
                textSize = s(11.5f)
                textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("silabs.com.ng", width - s(148f), s(526f), sitePaint)
        } finally {
            ovaLogo?.recycle()
            silabLogo?.recycle()
        }
    }

    private fun wrapText(text: String, maxCharsPerLine: Int): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        val current = StringBuilder()
        for (word in words) {
            if (current.isEmpty()) {
                current.append(word)
            } else if (current.length + 1 + word.length <= maxCharsPerLine) {
                current.append(' ').append(word)
            } else {
                lines.add(current.toString())
                current.setLength(0)
                current.append(word)
            }
        }
        if (current.isNotEmpty()) {
            lines.add(current.toString())
        }
        return lines
    }

    private fun drawCircularBitmap(
        canvas: Canvas,
        bitmap: Bitmap,
        cx: Float,
        cy: Float,
        radius: Float
    ) {
        canvas.save()
        val clipPath = Path().apply {
            addCircle(cx, cy, radius, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        val dest = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawBitmap(bitmap, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
        canvas.restore()

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7B9AFF")
            style = Paint.Style.STROKE
            strokeWidth = (radius * 0.08f).coerceAtLeast(1.5f)
        }
        canvas.drawCircle(cx, cy, radius, ringPaint)
    }

    private fun decodeScaledBitmap(resId: Int, targetPx: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, resId, bounds)
            val maxDim = kotlin.math.max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (maxDim / (sample * 2) >= targetPx.coerceAtLeast(64)) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeResource(context.resources, resId, opts)
        } catch (_: Throwable) {
            null
        }
    }

    private fun sanitizeCertificateId(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9_-]"), "").take(48).ifBlank { "OVAAI-CERT" }

    private fun resolveConfinedCertificateFile(fileName: String): File {
        val certDir = File(context.cacheDir, "certificates").canonicalFile
        if (!certDir.exists()) certDir.mkdirs()
        val safeName = File(fileName).name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .ifBlank { "certificate.pdf" }
        val target = File(certDir, safeName).canonicalFile
        val prefix = certDir.path.trimEnd(File.separatorChar) + File.separator
        require(target.path.startsWith(prefix)) { "Invalid certificate destination path." }
        return target
    }
}
