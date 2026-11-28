package com.flexiblesoftware.lumoraai.core.editor

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import com.flexiblesoftware.lumoraai.core.model.CanvasBackground
import com.flexiblesoftware.lumoraai.core.model.CanvasDocument
import com.flexiblesoftware.lumoraai.core.model.EditorLayer
import com.flexiblesoftware.lumoraai.core.model.FilterSettings
import com.flexiblesoftware.lumoraai.core.model.LayerBlendMode
import com.flexiblesoftware.lumoraai.core.model.ShapeType
import com.flexiblesoftware.lumoraai.core.model.TextAlignMode
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Native Android Canvas graphics rendering pipeline.
 * Separates immutable CanvasDocument state from Bitmap rendering.
 */
@Singleton
class CanvasRenderer @Inject constructor(
    private val bitmapMemoryManager: BitmapMemoryManager,
) {
    fun render(
        document: CanvasDocument,
        targetWidth: Int = document.width,
        targetHeight: Int = document.height,
        includeGuides: Boolean = false,
        transparentOverride: Boolean = false,
    ): Bitmap {
        val output = Bitmap.createBitmap(
            targetWidth.coerceAtLeast(64),
            targetHeight.coerceAtLeast(64),
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(output)
        val scaleX = targetWidth.toFloat() / document.width.coerceAtLeast(1)
        val scaleY = targetHeight.toFloat() / document.height.coerceAtLeast(1)

        // 1. Background
        if (!transparentOverride) {
            drawBackground(canvas, document.background, targetWidth, targetHeight)
        }

        // 2. Layers
        canvas.save()
        canvas.scale(scaleX, scaleY)
        document.layers.filter { it.visible }.forEach { layer ->
            drawLayer(canvas, layer, document)
        }
        canvas.restore()

        // 3. Global vignette if active
        if (document.globalFilters.vignette > 0.01f) {
            drawVignette(canvas, targetWidth, targetHeight, document.globalFilters.vignette)
        }

        // 4. Guides / Grid (preview only, never exported)
        if (includeGuides) {
            if (document.showGrid) drawGrid(canvas, targetWidth, targetHeight)
            if (document.showSafeArea) drawSafeArea(canvas, targetWidth, targetHeight)
        }

        return output
    }

    private fun drawBackground(canvas: Canvas, bg: CanvasBackground, w: Int, h: Int) {
        when (bg) {
            is CanvasBackground.Transparent -> { /* leave alpha 0 */ }
            is CanvasBackground.Solid -> canvas.drawColor(bg.colorArgb.toInt())
            is CanvasBackground.Gradient -> {
                val rad = bg.angleDegrees * PI / 180.0
                val x1 = (w / 2f + cos(rad) * w / 2f).toFloat()
                val y1 = (h / 2f + sin(rad) * h / 2f).toFloat()
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        w - x1, h - y1, x1, y1,
                        bg.startColorArgb.toInt(), bg.endColorArgb.toInt(),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            }
            is CanvasBackground.Image -> {
                val bmp = bitmapMemoryManager.decodeSampledBitmap(bg.filePath, maxDimensionPx = maxOf(w, h))
                if (bmp != null) {
                    canvas.drawBitmap(bmp, null, Rect(0, 0, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
                }
            }
        }
    }

    private fun drawLayer(canvas: Canvas, layer: EditorLayer, doc: CanvasDocument) {
        val cx = doc.width / 2f + layer.transform.x
        val cy = doc.height / 2f + layer.transform.y

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(layer.transform.rotationDegrees)
        val sx = layer.transform.scaleX * if (layer.transform.flipHorizontal) -1f else 1f
        val sy = layer.transform.scaleY * if (layer.transform.flipVertical) -1f else 1f
        canvas.scale(sx, sy)

        when (layer) {
            is EditorLayer.ImageLayer -> drawImageLayer(canvas, layer, doc)
            is EditorLayer.TextLayer -> drawTextLayer(canvas, layer)
            is EditorLayer.ShapeLayer -> drawShapeLayer(canvas, layer)
            is EditorLayer.StickerLayer -> drawStickerLayer(canvas, layer)
        }
        canvas.restore()
    }

    private fun drawImageLayer(canvas: Canvas, layer: EditorLayer.ImageLayer, doc: CanvasDocument) {
        val bmp = bitmapMemoryManager.decodeSampledBitmap(layer.imagePath, maxDimensionPx = maxOf(doc.width, doc.height))
            ?: return

        val srcRect = Rect(
            (bmp.width * layer.cropLeftFraction).toInt().coerceIn(0, bmp.width - 1),
            (bmp.height * layer.cropTopFraction).toInt().coerceIn(0, bmp.height - 1),
            (bmp.width * layer.cropRightFraction).toInt().coerceIn(1, bmp.width),
            (bmp.height * layer.cropBottomFraction).toInt().coerceIn(1, bmp.height),
        )

        val fitScale = min(doc.width.toFloat() / srcRect.width(), doc.height.toFloat() / srcRect.height())
        val drawW = srcRect.width() * fitScale
        val drawH = srcRect.height() * fitScale
        val dstRect = RectF(-drawW / 2f, -drawH / 2f, drawW / 2f, drawH / 2f)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (layer.opacity.coerceIn(0f, 1f) * 255).toInt()
            colorFilter = ColorMatrixColorFilter(buildColorMatrix(layer.filters, doc.globalFilters))
            applyBlendMode(this, layer.blendMode)
        }

        if (layer.shadow.enabled) {
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = layer.shadow.colorArgb.toInt()
                maskFilter = BlurMaskFilter(layer.shadow.radius.coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
            }
            val shadowRect = RectF(dstRect).apply { offset(layer.shadow.dx, layer.shadow.dy) }
            canvas.drawRect(shadowRect, shadowPaint)
        }

        canvas.drawBitmap(bmp, srcRect, dstRect, paint)
    }

    private fun drawTextLayer(canvas: Canvas, layer: EditorLayer.TextLayer) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = layer.fontSizeSp * 2.2f
            alpha = (layer.opacity.coerceIn(0f, 1f) * 255).toInt()
            letterSpacing = layer.letterSpacingEm
            textAlign = when (layer.alignment) {
                TextAlignMode.LEFT -> Paint.Align.LEFT
                TextAlignMode.CENTER -> Paint.Align.CENTER
                TextAlignMode.RIGHT -> Paint.Align.RIGHT
            }
            typeface = resolveTypeface(layer.fontFamily, layer.fontWeight, layer.customFontPath)
            if (layer.shadow.enabled) {
                setShadowLayer(layer.shadow.radius, layer.shadow.dx, layer.shadow.dy, layer.shadow.colorArgb.toInt())
            }
        }

        val lines = layer.text.split("\n")
        val lineHeight = paint.fontSpacing * layer.lineSpacingMultiplier
        val totalHeight = lineHeight * lines.size
        val maxWidth = lines.maxOfOrNull { paint.measureText(it) } ?: 100f

        if (layer.backgroundEnabled) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = layer.backgroundColorArgb.toInt()
                style = Paint.Style.FILL
            }
            val pad = 24f
            val bgRect = RectF(
                -maxWidth / 2f - pad,
                -totalHeight / 2f - pad,
                maxWidth / 2f + pad,
                totalHeight / 2f + pad,
            )
            canvas.drawRoundRect(bgRect, layer.backgroundCornerRadiusPx, layer.backgroundCornerRadiusPx, bgPaint)
        }

        if (layer.useGradient) {
            paint.shader = LinearGradient(
                -maxWidth / 2f, 0f, maxWidth / 2f, 0f,
                layer.gradientStartArgb.toInt(), layer.gradientEndArgb.toInt(),
                Shader.TileMode.CLAMP,
            )
        } else {
            paint.color = layer.colorArgb.toInt()
        }

        if (layer.curveRadius != 0f && lines.size == 1) {
            val r = kotlin.math.abs(layer.curveRadius).coerceIn(120f, 1200f)
            val path = Path()
            val oval = if (layer.curveRadius > 0f) {
                RectF(-r, -r / 2f, r, r * 1.5f)
            } else {
                RectF(-r, -r * 1.5f, r, r / 2f)
            }
            path.addArc(oval, if (layer.curveRadius > 0f) 200f else 160f, if (layer.curveRadius > 0f) 140f else -140f)
            if (layer.outlineEnabled) {
                val strokePaint = Paint(paint).apply {
                    shader = null
                    style = Paint.Style.STROKE
                    strokeWidth = layer.outlineWidthPx
                    color = layer.outlineColorArgb.toInt()
                }
                canvas.drawTextOnPath(layer.text, path, 0f, 0f, strokePaint)
            }
            canvas.drawTextOnPath(layer.text, path, 0f, 0f, paint)
            return
        }

        val startY = -totalHeight / 2f - paint.ascent()
        lines.forEachIndexed { idx, line ->
            val y = startY + idx * lineHeight
            if (layer.outlineEnabled) {
                val strokePaint = Paint(paint).apply {
                    shader = null
                    style = Paint.Style.STROKE
                    strokeWidth = layer.outlineWidthPx
                    color = layer.outlineColorArgb.toInt()
                }
                canvas.drawText(line, 0f, y, strokePaint)
            }
            canvas.drawText(line, 0f, y, paint)
        }
    }

    private fun drawShapeLayer(canvas: Canvas, layer: EditorLayer.ShapeLayer) {
        val hw = layer.widthPx / 2f
        val hh = layer.heightPx / 2f
        val rect = RectF(-hw, -hh, hw, hh)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            alpha = (layer.opacity.coerceIn(0f, 1f) * 255).toInt()
            if (layer.useGradientFill) {
                shader = LinearGradient(-hw, -hh, hw, hh, layer.fillColorArgb.toInt(), layer.gradientEndArgb.toInt(), Shader.TileMode.CLAMP)
            } else {
                color = layer.fillColorArgb.toInt()
            }
            if (layer.blurRadius > 0.5f) {
                maskFilter = BlurMaskFilter(layer.blurRadius, BlurMaskFilter.Blur.NORMAL)
            }
            applyBlendMode(this, layer.blendMode)
        }

        val strokePaint = if (layer.strokeWidthPx > 0f) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = layer.strokeWidthPx
                color = layer.strokeColorArgb.toInt()
                alpha = (layer.opacity.coerceIn(0f, 1f) * 255).toInt()
            }
        } else null

        when (layer.shapeType) {
            ShapeType.RECTANGLE -> {
                canvas.drawRoundRect(rect, layer.cornerRadiusPx, layer.cornerRadiusPx, fillPaint)
                strokePaint?.let { canvas.drawRoundRect(rect, layer.cornerRadiusPx, layer.cornerRadiusPx, it) }
            }
            ShapeType.CIRCLE -> {
                val r = min(hw, hh)
                canvas.drawCircle(0f, 0f, r, fillPaint)
                strokePaint?.let { canvas.drawCircle(0f, 0f, r, it) }
            }
            ShapeType.LINE -> {
                val linePaint = Paint(fillPaint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = layer.strokeWidthPx.coerceAtLeast(8f)
                    strokeCap = Paint.Cap.ROUND
                }
                canvas.drawLine(-hw, 0f, hw, 0f, linePaint)
            }
            ShapeType.ARROW -> {
                val arrowPaint = Paint(fillPaint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = layer.strokeWidthPx.coerceAtLeast(8f)
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                canvas.drawLine(-hw, 0f, hw, 0f, arrowPaint)
                val head = Path().apply {
                    moveTo(hw - 36f, -26f)
                    lineTo(hw, 0f)
                    lineTo(hw - 36f, 26f)
                }
                canvas.drawPath(head, arrowPaint)
            }
        }
    }

    private fun drawStickerLayer(canvas: Canvas, layer: EditorLayer.StickerLayer) {
        val half = layer.sizePx / 2f
        if (layer.isCustomImage) {
            val bmp = bitmapMemoryManager.decodeSampledBitmap(layer.stickerKey, maxDimensionPx = layer.sizePx.toInt())
            if (bmp != null) {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    alpha = (layer.opacity.coerceIn(0f, 1f) * 255).toInt()
                }
                canvas.drawBitmap(bmp, null, RectF(-half, -half, half, half), paint)
            }
            return
        }

        // Built-in procedural vector badges/stickers (zero emoji usage)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (layer.tintColorArgb ?: 0xFF00E5FF).toInt()
            alpha = (layer.opacity.coerceIn(0f, 1f) * 255).toInt()
            style = Paint.Style.FILL
        }
        when (layer.stickerKey) {
            "star_burst" -> {
                val path = Path()
                val points = 10
                for (i in 0 until points * 2) {
                    val r = if (i % 2 == 0) half else half * 0.45f
                    val angle = i * PI / points - PI / 2
                    val x = (cos(angle) * r).toFloat()
                    val y = (sin(angle) * r).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                canvas.drawPath(path, paint)
            }
            "badge_frame" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 10f
                canvas.drawRoundRect(RectF(-half, -half * 0.6f, half, half * 0.6f), 28f, 28f, paint)
            }
            else -> {
                val path = Path().apply {
                    moveTo(0f, -half)
                    lineTo(half * 0.7f, 0f)
                    lineTo(0f, half)
                    lineTo(-half * 0.7f, 0f)
                    close()
                }
                canvas.drawPath(path, paint)
            }
        }
    }

    private fun buildColorMatrix(layer: FilterSettings, global: FilterSettings): ColorMatrix {
        val cm = ColorMatrix()
        val brightness = (layer.brightness + global.brightness + (layer.exposure + global.exposure) * 0.5f) * 255f
        val contrast = (layer.contrast * global.contrast).coerceIn(0.2f, 3f)
        val sat = (layer.saturation * global.saturation).coerceIn(0f, 3f)

        val satMatrix = ColorMatrix().apply { setSaturation(if (layer.grayscale || global.grayscale) 0f else sat) }
        cm.postConcat(satMatrix)

        val translate = (-0.5f * contrast + 0.5f) * 255f + brightness
        val tempShift = (layer.temperature + global.temperature) * 35f
        val tintShift = (layer.tint + global.tint) * 30f
        cm.postConcat(
            ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate + tempShift,
                    0f, contrast, 0f, 0f, translate + tintShift,
                    0f, 0f, contrast, 0f, translate - tempShift,
                    0f, 0f, 0f, 1f, 0f,
                )
            )
        )

        if (layer.sepia || global.sepia) {
            cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        0.393f, 0.769f, 0.189f, 0f, 0f,
                        0.349f, 0.686f, 0.168f, 0f, 0f,
                        0.272f, 0.534f, 0.131f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
            )
        }
        return cm
    }

    private fun drawVignette(canvas: Canvas, w: Int, h: Int, strength: Float) {
        val radius = maxOf(w, h) * 0.75f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w / 2f, h / 2f, radius,
                intArrayOf(Color.TRANSPARENT, Color.argb((strength.coerceIn(0f, 1f) * 210).toInt(), 0, 0, 0)),
                floatArrayOf(0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    }

    private fun drawGrid(canvas: Canvas, w: Int, h: Int) {
        val paint = Paint().apply {
            color = Color.argb(70, 0, 229, 255)
            strokeWidth = 1.5f
        }
        for (i in 1..2) {
            canvas.drawLine(w * i / 3f, 0f, w * i / 3f, h.toFloat(), paint)
            canvas.drawLine(0f, h * i / 3f, w.toFloat(), h * i / 3f, paint)
        }
    }

    private fun drawSafeArea(canvas: Canvas, w: Int, h: Int) {
        val paint = Paint().apply {
            color = Color.argb(110, 124, 77, 255)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val m = min(w, h) * 0.08f
        canvas.drawRect(m, m, w - m, h - m, paint)
    }

    private fun resolveTypeface(family: String, weight: Int, customFontPath: String?): Typeface {
        if (!customFontPath.isNullOrBlank()) {
            runCatching { return Typeface.createFromFile(customFontPath) }
        }
        val base = when (family.lowercase()) {
            "serif" -> Typeface.SERIF
            "monospace" -> Typeface.MONOSPACE
            else -> Typeface.SANS_SERIF
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(base, weight.coerceIn(100, 900), false)
        } else {
            Typeface.create(base, if (weight >= 600) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    private fun applyBlendMode(paint: Paint, mode: LayerBlendMode) {
        val pd = when (mode) {
            LayerBlendMode.NORMAL -> return
            LayerBlendMode.MULTIPLY -> PorterDuff.Mode.MULTIPLY
            LayerBlendMode.SCREEN -> PorterDuff.Mode.SCREEN
            LayerBlendMode.OVERLAY -> PorterDuff.Mode.OVERLAY
            LayerBlendMode.DARKEN -> PorterDuff.Mode.DARKEN
            LayerBlendMode.LIGHTEN -> PorterDuff.Mode.LIGHTEN
            LayerBlendMode.SOFT_LIGHT -> PorterDuff.Mode.OVERLAY
            LayerBlendMode.HARD_LIGHT -> PorterDuff.Mode.MULTIPLY
            LayerBlendMode.DIFFERENCE -> PorterDuff.Mode.XOR
        }
        paint.xfermode = PorterDuffXfermode(pd)
    }
}
