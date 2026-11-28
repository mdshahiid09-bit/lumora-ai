package com.flexiblesoftware.lumoraai.core.editor

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import com.flexiblesoftware.lumoraai.core.common.AppResult
import com.flexiblesoftware.lumoraai.core.common.DispatcherProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pixel-accurate selection & mask engine powered by ML Kit Subject Segmentation
 * combined with native bitmap brush, lasso, invert, add/subtract, and feather operations.
 */
@Singleton
class MaskSelectionEngine @Inject constructor(
    private val dispatchers: DispatcherProvider,
) {
    private val segmenter by lazy {
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundConfidenceMask()
            .enableMultipleSubjects(
                SubjectSegmenterOptions.SubjectResultOptions.Builder()
                    .enableConfidenceMask()
                    .build()
            )
            .build()
        SubjectSegmentation.getClient(options)
    }

    suspend fun segmentForegroundMask(source: Bitmap, threshold: Float = 0.5f): AppResult<Bitmap> =
        withContext(dispatchers.default) {
            runCatching {
                val inputImage = InputImage.fromBitmap(source, 0)
                val result = segmenter.process(inputImage).await()
                val maskBuffer = result.foregroundConfidenceMask
                    ?: error("ML Kit did not return a foreground confidence mask.")
                val w = source.width
                val h = source.height
                val pixels = IntArray(w * h)
                maskBuffer.rewind()
                for (i in pixels.indices) {
                    val conf = maskBuffer.get()
                    pixels[i] = if (conf >= threshold) Color.WHITE else Color.BLACK
                }
                Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
            }.fold(
                onSuccess = { AppResult.Success(it) },
                onFailure = { AppResult.Error("Subject segmentation failed: ${it.message}", it) },
            )
        }

    suspend fun removeBackground(source: Bitmap): AppResult<Bitmap> =
        withContext(dispatchers.default) {
            when (val maskResult = segmentForegroundMask(source)) {
                is AppResult.Error -> maskResult
                is AppResult.Success -> {
                    val mask = maskResult.data
                    val w = source.width
                    val h = source.height
                    val srcPixels = IntArray(w * h)
                    val maskPixels = IntArray(w * h)
                    source.getPixels(srcPixels, 0, w, 0, 0, w, h)
                    mask.getPixels(maskPixels, 0, w, 0, 0, w, h)
                    for (i in srcPixels.indices) {
                        val isForeground = Color.red(maskPixels[i]) > 127
                        if (!isForeground) {
                            srcPixels[i] = Color.TRANSPARENT
                        }
                    }
                    AppResult.Success(Bitmap.createBitmap(srcPixels, w, h, Bitmap.Config.ARGB_8888))
                }
            }
        }

    fun applyBrushStroke(
        mask: Bitmap,
        points: List<PointF>,
        brushSizePx: Float,
        addToSelection: Boolean,
        featherPx: Float = 0f,
    ): Bitmap {
        val mutable = mask.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(mutable)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (addToSelection) Color.WHITE else Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = brushSizePx
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            if (featherPx > 0.5f) {
                maskFilter = BlurMaskFilter(featherPx, BlurMaskFilter.Blur.NORMAL)
            }
        }
        val path = Path()
        points.forEachIndexed { index, pt ->
            if (index == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
        }
        canvas.drawPath(path, paint)
        return mutable
    }

    fun applyLassoPolygon(mask: Bitmap, polygon: List<PointF>, addToSelection: Boolean): Bitmap {
        if (polygon.size < 3) return mask
        val mutable = mask.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(mutable)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (addToSelection) Color.WHITE else Color.BLACK
            style = Paint.Style.FILL
        }
        val path = Path().apply {
            moveTo(polygon.first().x, polygon.first().y)
            polygon.drop(1).forEach { lineTo(it.x, it.y) }
            close()
        }
        canvas.drawPath(path, paint)
        return mutable
    }

    fun invertMask(mask: Bitmap): Bitmap {
        val w = mask.width
        val h = mask.height
        val pixels = IntArray(w * h)
        mask.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val inv = 255 - Color.red(pixels[i])
            pixels[i] = Color.rgb(inv, inv, inv)
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }

    fun createEmptyMask(width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width.coerceAtLeast(64), height.coerceAtLeast(64), Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.BLACK)
        return bmp
    }
}
