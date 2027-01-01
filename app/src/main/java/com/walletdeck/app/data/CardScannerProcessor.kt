package com.walletdeck.app.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.camera.core.ImageProxy
import androidx.compose.ui.geometry.Offset
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

enum class PrivacyBrushMode(val label: String) {
    MOSAIC("马赛克打码"),
    SMEAR("同色涂抹")
}

/**
 * 单笔隐私打码路径（坐标均归一化至 0f..1f，确保预览与导出 1200x756 像素 1:1 对齐）。
 */
data class PrivacyStroke(
    val points: List<Offset>,
    val brushWidthFraction: Float,
    val mode: PrivacyBrushMode,
    val smearColorArgb: Int
)

data class ExtractedCardPalette(
    val backStartArgb: Int,
    val backEndArgb: Int,
    val accentArgb: Int
)

/**
 * 纯原生实体卡图像处理引擎（零 OpenCV、零体积膨胀）：
 * - CameraX ImageProxy 旋转解码
 * - Matrix.setPolyToPoly 四角透视矫正为标准 1.586:1 (1200x756) + 自动圆角裁切
 * - 马赛克 / 同色涂抹隐私打码烘焙
 * - AndroidX Palette API 自动提取背面和谐渐变主色与高亮对比色
 */
object CardScannerProcessor {

    private const val OUTPUT_WIDTH = ImageStorage.TARGET_WIDTH
    private const val OUTPUT_HEIGHT = ImageStorage.TARGET_HEIGHT
    // ISO/IEC 7810 ID-1 圆角比例约 3.18 / 85.6 * 1200 ≈ 45px
    private const val CORNER_RADIUS_PX = 48f

    /**
     * 从 CameraX 拍摄回调解码并按传感器角度自动旋正，同时限制最大边在 1800px 内保障流畅度。
     */
    fun decodeImageProxy(imageProxy: ImageProxy, maxSide: Int = 1800): Bitmap? {
        val buffer = imageProxy.planes.firstOrNull()?.buffer ?: return null
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)

        var sampleSize = 1
        val longest = max(bounds.outWidth, bounds.outHeight)
        while (longest / sampleSize > maxSide * 2) {
            sampleSize *= 2
        }

        val decoded = BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sampleSize }
        ) ?: return null

        val rotation = imageProxy.imageInfo.rotationDegrees
        val scale = if (max(decoded.width, decoded.height) > maxSide) {
            maxSide.toFloat() / max(decoded.width, decoded.height).toFloat()
        } else {
            1f
        }

        if (rotation == 0 && scale == 1f) {
            return decoded
        }

        val matrix = Matrix().apply {
            if (rotation != 0) postRotate(rotation.toFloat())
            if (scale < 1f) postScale(scale, scale)
        }
        val transformed = Bitmap.createBitmap(
            decoded,
            0,
            0,
            decoded.width,
            decoded.height,
            matrix,
            true
        )
        if (transformed !== decoded) {
            decoded.recycle()
        }
        return transformed
    }

    /**
     * 使用 Android 原生 Matrix.setPolyToPoly 将任意四边形四角透视拉平为 1200x756 (1.586:1)，
     * 并自动裁切标准实体卡圆角。
     * @param normalizedCorners 顺时针顺序：[左上, 右上, 右下, 左下]，取值 0f..1f
     */
    suspend fun perspectiveWarpAndRoundCorners(
        source: Bitmap,
        normalizedCorners: List<Offset>
    ): Bitmap = withContext(Dispatchers.Default) {
        require(normalizedCorners.size == 4) { "需要 4 个角点坐标" }

        val srcW = source.width.toFloat()
        val srcH = source.height.toFloat()
        val srcPoints = floatArrayOf(
            normalizedCorners[0].x * srcW, normalizedCorners[0].y * srcH,
            normalizedCorners[1].x * srcW, normalizedCorners[1].y * srcH,
            normalizedCorners[2].x * srcW, normalizedCorners[2].y * srcH,
            normalizedCorners[3].x * srcW, normalizedCorners[3].y * srcH
        )
        val dstPoints = floatArrayOf(
            0f, 0f,
            OUTPUT_WIDTH.toFloat(), 0f,
            OUTPUT_WIDTH.toFloat(), OUTPUT_HEIGHT.toFloat(),
            0f, OUTPUT_HEIGHT.toFloat()
        )

        val warpMatrix = Matrix()
        warpMatrix.setPolyToPoly(srcPoints, 0, dstPoints, 0, 4)

        val output = Bitmap.createBitmap(OUTPUT_WIDTH, OUTPUT_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val clipPath = Path().apply {
            addRoundRect(
                RectF(0f, 0f, OUTPUT_WIDTH.toFloat(), OUTPUT_HEIGHT.toFloat()),
                CORNER_RADIUS_PX,
                CORNER_RADIUS_PX,
                Path.Direction.CW
            )
        }
        canvas.clipPath(clipPath)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, warpMatrix, paint)
        output
    }

    /**
     * 采样指定归一化坐标附近的代表色，用于同色隐私涂抹画笔自然融合卡面背景。
     */
    fun sampleColorAt(bitmap: Bitmap, normalizedPoint: Offset): Int {
        val cx = (normalizedPoint.x * (bitmap.width - 1)).roundToInt().coerceIn(0, bitmap.width - 1)
        val cy = (normalizedPoint.y * (bitmap.height - 1)).roundToInt().coerceIn(0, bitmap.height - 1)
        return bitmap.getPixel(cx, cy)
    }

    /**
     * 将用户手绘的马赛克/同色隐私涂抹笔迹烘焙至最终 1200x756 卡面中。
     */
    suspend fun bakePrivacyStrokes(
        baseBitmap: Bitmap,
        strokes: List<PrivacyStroke>
    ): Bitmap = withContext(Dispatchers.Default) {
        if (strokes.isEmpty()) {
            return@withContext baseBitmap.copy(Bitmap.Config.ARGB_8888, false)
        }

        val width = baseBitmap.width
        val height = baseBitmap.height
        val result = baseBitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)

        // 保持实体卡圆角裁剪
        val clipPath = Path().apply {
            addRoundRect(
                RectF(0f, 0f, width.toFloat(), height.toFloat()),
                CORNER_RADIUS_PX,
                CORNER_RADIUS_PX,
                Path.Direction.CW
            )
        }
        canvas.clipPath(clipPath)

        val smearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val blockPaint = Paint().apply {
            style = Paint.Style.FILL
        }

        val blockSize = (width / 56).coerceIn(14, 26)

        strokes.forEach { stroke ->
            if (stroke.points.isEmpty()) return@forEach
            val strokeWidthPx = (stroke.brushWidthFraction * height).coerceAtLeast(16f)

            when (stroke.mode) {
                PrivacyBrushMode.SMEAR -> {
                    smearPaint.color = stroke.smearColorArgb
                    smearPaint.strokeWidth = strokeWidthPx
                    if (stroke.points.size == 1) {
                        val p = stroke.points.first()
                        blockPaint.color = stroke.smearColorArgb
                        canvas.drawCircle(p.x * width, p.y * height, strokeWidthPx / 2f, blockPaint)
                    } else {
                        val path = Path().apply {
                            val first = stroke.points.first()
                            moveTo(first.x * width, first.y * height)
                            for (i in 1 until stroke.points.size) {
                                val pt = stroke.points[i]
                                lineTo(pt.x * width, pt.y * height)
                            }
                        }
                        canvas.drawPath(path, smearPaint)
                    }
                }

                PrivacyBrushMode.MOSAIC -> {
                    val radius = strokeWidthPx / 2f
                    val visitedBlocks = HashSet<Long>()
                    val pts = stroke.points
                    val sampledPts = buildList {
                        for (i in pts.indices) {
                            val curr = Offset(pts[i].x * width, pts[i].y * height)
                            add(curr)
                            if (i + 1 < pts.size) {
                                val next = Offset(pts[i + 1].x * width, pts[i + 1].y * height)
                                val dist = hypot((next.x - curr.x).toDouble(), (next.y - curr.y).toDouble()).toFloat()
                                val steps = (dist / (blockSize * 0.6f)).toInt().coerceAtLeast(1)
                                for (s in 1 until steps) {
                                    val t = s.toFloat() / steps.toFloat()
                                    add(Offset(curr.x + (next.x - curr.x) * t, curr.y + (next.y - curr.y) * t))
                                }
                            }
                        }
                    }

                    sampledPts.forEach { pt ->
                        val minBx = floor(((pt.x - radius) / blockSize).toDouble()).toInt().coerceAtLeast(0)
                        val maxBx = ceil(((pt.x + radius) / blockSize).toDouble()).toInt().coerceAtMost(width / blockSize)
                        val minBy = floor(((pt.y - radius) / blockSize).toDouble()).toInt().coerceAtLeast(0)
                        val maxBy = ceil(((pt.y + radius) / blockSize).toDouble()).toInt().coerceAtMost(height / blockSize)

                        for (by in minBy..maxBy) {
                            for (bx in minBx..maxBx) {
                                val key = (bx.toLong() shl 32) or (by.toLong() and 0xFFFFFFFFL)
                                if (!visitedBlocks.add(key)) continue

                                val left = bx * blockSize
                                val top = by * blockSize
                                if (left >= width || top >= height) continue
                                val right = (left + blockSize).coerceAtMost(width)
                                val bottom = (top + blockSize).coerceAtMost(height)

                                val centerX = (left + right) / 2f
                                val centerY = (top + bottom) / 2f
                                val dx = centerX - pt.x
                                val dy = centerY - pt.y
                                if (dx * dx + dy * dy <= radius * radius * 1.15f) {
                                    val sampleX = centerX.roundToInt().coerceIn(0, width - 1)
                                    val sampleY = centerY.roundToInt().coerceIn(0, height - 1)
                                    blockPaint.color = baseBitmap.getPixel(sampleX, sampleY)
                                    canvas.drawRect(
                                        left.toFloat(),
                                        top.toFloat(),
                                        right.toFloat(),
                                        bottom.toFloat(),
                                        blockPaint
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        result
    }

    /**
     * 使用 AndroidX Palette API 提取卡面主色调、深色渐变与高对比度强调色，
     * 用于自动生成风格统一的卡片背面渐变背景与文字对比色。
     */
    suspend fun extractPalette(bitmap: Bitmap): ExtractedCardPalette = withContext(Dispatchers.Default) {
        val palette = Palette.from(bitmap)
            .maximumColorCount(16)
            .generate()

        val primaryBase = palette.darkVibrantSwatch?.rgb
            ?: palette.dominantSwatch?.rgb
            ?: palette.vibrantSwatch?.rgb
            ?: 0xFF1D283A.toInt()

        val secondaryBase = palette.darkMutedSwatch?.rgb
            ?: palette.mutedSwatch?.rgb
            ?: palette.dominantSwatch?.rgb
            ?: 0xFF0E131D.toInt()

        val rawAccent = palette.lightVibrantSwatch?.rgb
            ?: palette.vibrantSwatch?.rgb
            ?: palette.lightMutedSwatch?.rgb
            ?: palette.dominantSwatch?.rgb
            ?: 0xFF60A5FA.toInt()

        // 将提取的主色与深邃底色融合，确保卡片背面既保留卡面色相特征，又保证白色文字清晰可读
        val backStart = ColorUtils.blendARGB(primaryBase, 0xFF10141E.toInt(), 0.44f)
        val backEnd = ColorUtils.blendARGB(secondaryBase, 0xFF080B10.toInt(), 0.72f)

        // 若强调色偏暗，则提亮使其在深色背面保持高对比度
        val accent = if (ColorUtils.calculateLuminance(rawAccent) < 0.32) {
            ColorUtils.blendARGB(rawAccent, 0xFFFFFFFF.toInt(), 0.45f)
        } else {
            rawAccent
        }

        ExtractedCardPalette(
            backStartArgb = backStart,
            backEndArgb = backEnd,
            accentArgb = accent
        )
    }
}
