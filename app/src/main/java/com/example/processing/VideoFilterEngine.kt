package com.example.processing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.opengl.GLES20
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.model.BatchPhoto
import com.example.model.EditedPhotoResult
import com.example.model.FilenameTemplate
import com.example.model.FilterAdjustments
import com.example.model.FilterPreset
import com.example.model.MediaType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

class VideoFilterEngine(private val context: Context) {

    suspend fun extractDurationMs(uri: Uri): Long? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.takeIf { it > 0L }
        } catch (_: Throwable) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    suspend fun extractVideoThumbnail(sourceFile: File, maxEdge: Int = 240): Bitmap? =
        withContext(Dispatchers.IO) {
            if (!sourceFile.exists()) return@withContext null
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(sourceFile.absolutePath)
                val frame = retriever.getFrameAtTime(
                    0L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: return@withContext null
                scaleDownIfNeeded(frame, maxEdge)
            } catch (_: Throwable) {
                null
            } finally {
                try {
                    retriever.release()
                } catch (_: Throwable) {
                }
            }
        }

    @OptIn(UnstableApi::class)
    suspend fun processVideo(
        video: BatchPhoto,
        index: Int,
        filter: FilterPreset,
        strength: Float,
        adjustments: FilterAdjustments,
        filenameTemplate: FilenameTemplate,
        customPrefix: String,
        muteAudio: Boolean,
        outputDir: File,
        onProgressPercent: (Int) -> Unit
    ): EditedPhotoResult = withTimeout(PER_VIDEO_TIMEOUT_MS) {
        withContext(Dispatchers.IO) {
            if (!outputDir.exists()) outputDir.mkdirs()
        }

        val fileName = File(
            PhotoFilterEngine.buildOutputFileName(
                index = index,
                originalName = video.displayName,
                filter = filter,
                template = filenameTemplate,
                customPrefix = customPrefix,
                ext = "mp4"
            )
        ).name
        val outFile = PhotoFilterEngine.resolveConfinedOutputFile(outputDir, fileName)
        withContext(Dispatchers.IO) {
            if (outFile.exists()) outFile.delete()
        }

        val videoEffects = buildVideoEffects(filter, strength, adjustments)
        val mediaItem = MediaItem.fromUri(video.sourceUri)
        val editedMediaItem = EditedMediaItem.Builder(mediaItem)
            .setRemoveAudio(muteAudio)
            .setEffects(Effects(emptyList(), videoEffects))
            .build()

        // Media3 Transformer must be created, started, polled, and cancelled on the Main thread.
        withContext(Dispatchers.Main.immediate) {
            try {
                suspendCancellableCoroutine<Unit> { continuation ->
                    var transformerRef: Transformer? = null
                    val listener = object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            if (continuation.isActive) {
                                onProgressPercent(100)
                                continuation.resume(Unit)
                            }
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            if (continuation.isActive) {
                                continuation.resumeWithException(exportException)
                            }
                        }
                    }

                    val transformer = Transformer.Builder(context)
                        .addListener(listener)
                        .build()
                    transformerRef = transformer

                    val progressHolder = ProgressHolder()
                    val pollJob = launch {
                        while (isActive && continuation.isActive) {
                            val state = transformer.getProgress(progressHolder)
                            if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                                onProgressPercent(progressHolder.progress.coerceIn(0, 99))
                            }
                            delay(PROGRESS_POLL_INTERVAL_MS)
                        }
                    }

                    continuation.invokeOnCancellation {
                        pollJob.cancel()
                        try {
                            transformerRef?.cancel()
                        } catch (_: Throwable) {
                        }
                        outFile.delete()
                    }

                    transformer.start(editedMediaItem, outFile.absolutePath)
                }

                if (!outFile.exists() || outFile.length() == 0L) {
                    throw IllegalStateException("Exported video file was empty.")
                }

                EditedPhotoResult(
                    file = outFile,
                    fileName = fileName,
                    mimeType = "video/mp4",
                    cacheBust = System.currentTimeMillis(),
                    mediaType = MediaType.VIDEO
                )
            } catch (ce: CancellationException) {
                outFile.delete()
                throw ce
            } catch (t: Throwable) {
                outFile.delete()
                throw t
            }
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxEdge || longest <= 0) return bitmap
        val scale = maxEdge.toFloat() / longest.toFloat()
        val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    companion object {
        private const val PER_VIDEO_TIMEOUT_MS = 180_000L
        private const val PROGRESS_POLL_INTERVAL_MS = 160L

        @OptIn(UnstableApi::class)
        fun buildVideoEffects(
            preset: FilterPreset,
            strength: Float,
            adjustments: FilterAdjustments
        ): List<Effect> {
            val matrix = PhotoFilterEngine.buildBlendedFilterMatrix(preset, strength, adjustments)
            val vignette = adjustments.vignette.coerceIn(0f, 0.8f)
            if (isIdentityMatrix(matrix) && vignette < 0.005f) {
                return emptyList()
            }
            return listOf(ColorMatrixVignetteGlEffect(matrix.array.copyOf(), vignette))
        }

        private fun isIdentityMatrix(matrix: ColorMatrix): Boolean {
            val identity = ColorMatrix().array
            val values = matrix.array
            for (i in 0 until 20) {
                if (abs(values[i] - identity[i]) > 0.001f) return false
            }
            return true
        }
    }
}

/**
 * Custom Media3 GPU shader effect applying the exact same 4x5 Android ColorMatrix
 * (linear 4x4 + translation offset column) and radial vignette used by PhotoFilterEngine.
 */
@OptIn(UnstableApi::class)
internal class ColorMatrixVignetteGlEffect(
    colorMatrixValues: FloatArray,
    private val vignetteIntensity: Float
) : GlEffect {

    // Convert Android row-major 4x5 ColorMatrix to OpenGL column-major mat4 + normalized vec4 offset.
    private val glMatrix4x4: FloatArray = FloatArray(16).apply {
        val m = colorMatrixValues
        // Row 0..3 of Android matrix mapped to columns of OpenGL mat4
        for (col in 0 until 4) {
            for (row in 0 until 4) {
                this[col * 4 + row] = m[row * 5 + col]
            }
        }
    }

    private val glColorOffset: FloatArray = floatArrayOf(
        colorMatrixValues[4] / 255f,
        colorMatrixValues[9] / 255f,
        colorMatrixValues[14] / 255f,
        colorMatrixValues[19] / 255f
    )

    private val matrixKey: Int = colorMatrixValues.contentHashCode()

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram =
        ColorMatrixVignetteShaderProgram(
            context = context,
            useHdr = useHdr,
            glMatrix4x4 = glMatrix4x4,
            glColorOffset = glColorOffset,
            vignetteIntensity = vignetteIntensity
        )

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        if (vignetteIntensity >= 0.005f) return false
        for (row in 0 until 4) {
            for (col in 0 until 4) {
                val expected = if (row == col) 1f else 0f
                if (abs(glMatrix4x4[col * 4 + row] - expected) > 0.001f) return false
            }
            if (abs(glColorOffset[row]) > 0.001f) return false
        }
        return true
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ColorMatrixVignetteGlEffect) return false
        return matrixKey == other.matrixKey &&
            abs(vignetteIntensity - other.vignetteIntensity) < 0.0005f &&
            glMatrix4x4.contentEquals(other.glMatrix4x4) &&
            glColorOffset.contentEquals(other.glColorOffset)
    }

    override fun hashCode(): Int {
        var result = matrixKey
        result = 31 * result + vignetteIntensity.hashCode()
        return result
    }
}

@OptIn(UnstableApi::class)
private class ColorMatrixVignetteShaderProgram(
    context: Context,
    useHdr: Boolean,
    private val glMatrix4x4: FloatArray,
    private val glColorOffset: FloatArray,
    private val vignetteIntensity: Float
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity = */ 1) {

    private val glProgram: GlProgram

    init {
        try {
            glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        } catch (e: IOException) {
            throw VideoFrameProcessingException(e)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
        glProgram.setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
        )
        val identityMatrix = GlUtil.create4x4IdentityMatrix()
        glProgram.setFloatsUniform("uTransformationMatrix", identityMatrix)
        glProgram.setFloatsUniform("uTexTransformationMatrix", identityMatrix)
        glProgram.setFloatsUniform("uColorMatrix", glMatrix4x4)
        glProgram.setFloatsUniform("uColorOffset", glColorOffset)
        glProgram.setFloatUniform("uVignette", vignetteIntensity.coerceIn(0f, 0.8f))
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size =
        Size(inputWidth.coerceAtLeast(1), inputHeight.coerceAtLeast(1))

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    companion object {
        private const val VERTEX_SHADER = """
            #version 100
            attribute vec4 aFramePosition;
            uniform mat4 uTransformationMatrix;
            uniform mat4 uTexTransformationMatrix;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = uTransformationMatrix * aFramePosition;
                vec4 texturePosition = vec4(aFramePosition.xy * 0.5 + 0.5, 0.0, 1.0);
                vTexSamplingCoord = (uTexTransformationMatrix * texturePosition).xy;
            }
        """

        private const val FRAGMENT_SHADER = """
            #version 100
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform mat4 uColorMatrix;
            uniform vec4 uColorOffset;
            uniform float uVignette;
            varying vec2 vTexSamplingCoord;
            void main() {
                vec4 inputColor = texture2D(uTexSampler, vTexSamplingCoord);
                vec4 transformed = uColorMatrix * inputColor + uColorOffset;
                vec3 rgb = clamp(transformed.rgb, 0.0, 1.0);
                if (uVignette > 0.005) {
                    vec2 centered = vTexSamplingCoord - vec2(0.5, 0.5);
                    float dist = length(centered) / 0.78;
                    float factor = clamp((dist - 0.48) / (1.0 - 0.48), 0.0, 1.0);
                    float maxAlpha = min(uVignette * 0.85, 0.82);
                    rgb *= (1.0 - factor * maxAlpha);
                }
                gl_FragColor = vec4(rgb, clamp(transformed.a, 0.0, 1.0));
            }
        """
    }
}
