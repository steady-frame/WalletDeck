package com.walletdeck.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.roundToInt

/**
 * 私有目录图片管理器：
 * - 自定义卡面存储于 context.filesDir/card_backgrounds/
 * - 个人扫描模板存储于 context.filesDir/card_templates/（WebP 轻量压缩，支持圆角透明通道）
 * - 自动裁剪为标准银行卡 1.586 : 1 比例（ISO/IEC 7810 ID-1）
 * - 内置 LruCache，确保小米 14 120Hz 高刷滑动零卡顿
 */
object ImageStorage {

    private const val DIR_CARDS = "card_backgrounds"
    private const val DIR_TEMPLATES = "card_templates"
    const val CARD_ASPECT_RATIO = 1.586f
    const val TARGET_WIDTH = 1200
    const val TARGET_HEIGHT = 756 // 1200 / 1.586 ≈ 756.6

    private val memoryCache: LruCache<String, Bitmap> by lazy {
        val maxKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        val cacheSizeKb = (maxKb / 10).coerceAtLeast(10 * 1024)
        object : LruCache<String, Bitmap>(cacheSizeKb) {
            override fun sizeOf(key: String, bitmap: Bitmap): Int = bitmap.byteCount / 1024
        }
    }

    private fun backgroundDir(context: Context): File =
        File(context.filesDir, DIR_CARDS).apply { if (!exists()) mkdirs() }

    private fun templateDir(context: Context): File =
        File(context.filesDir, DIR_TEMPLATES).apply { if (!exists()) mkdirs() }

    fun getFile(context: Context, fileName: String): File {
        val safeName = File(fileName).name
        return File(backgroundDir(context), safeName)
    }

    fun getTemplateFile(context: Context, fileName: String): File {
        val safeName = File(fileName).name
        return File(templateDir(context), safeName)
    }

    /**
     * 将已透视矫正/隐私涂抹完成的 Bitmap 压缩为轻量 WebP 存入 card_backgrounds/。
     */
    suspend fun saveBitmapAsCardWebP(context: Context, bitmap: Bitmap, quality: Int = 88): String =
        withContext(Dispatchers.IO) {
            val fileName = "card_${UUID.randomUUID()}.webp"
            val outFile = getFile(context, fileName)
            writeWebP(bitmap, outFile, quality)
            memoryCache.put("card:$fileName", bitmap)
            fileName
        }

    /**
     * 将扫描卡面压缩为 WebP 存入个人模板库目录 card_templates/。
     */
    suspend fun saveBitmapAsTemplateWebP(context: Context, bitmap: Bitmap, quality: Int = 88): String =
        withContext(Dispatchers.IO) {
            val fileName = "tpl_${UUID.randomUUID()}.webp"
            val outFile = getTemplateFile(context, fileName)
            writeWebP(bitmap, outFile, quality)
            memoryCache.put("tpl:$fileName", bitmap)
            fileName
        }

    /**
     * 复用模板时克隆一份到 card_backgrounds/，确保后续删除模板不影响已创建的卡片。
     */
    suspend fun cloneTemplateImageToCard(context: Context, templateFileName: String): String? =
        withContext(Dispatchers.IO) {
            val src = getTemplateFile(context, templateFileName)
            if (!src.exists()) return@withContext null
            val ext = src.extension.ifBlank { "webp" }
            val newName = "card_${UUID.randomUUID()}.$ext"
            val dst = getFile(context, newName)
            src.copyTo(dst, overwrite = true)
            memoryCache.get("tpl:$templateFileName")?.let { memoryCache.put("card:$newName", it) }
            newName
        }

    private fun writeWebP(bitmap: Bitmap, outFile: File, quality: Int) {
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(format, quality, fos)
            fos.flush()
        }
    }

    /**
     * 从 Uri 解码原图用于透视矫正（保留完整画面不裁剪，限制最大边约 1800px 兼顾清晰度与 120Hz 流畅度）。
     */
    suspend fun decodeUriForScanning(context: Context, sourceUri: Uri, maxSide: Int = 1800): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, sourceUri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val longest = maxOf(w, h)
                    if (longest > maxSide) {
                        val scale = longest.toFloat() / maxSide.toFloat()
                        decoder.setTargetSize(
                            (w / scale).roundToInt().coerceAtLeast(1),
                            (h / scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            }.getOrNull()
        }

    /**
     * 通过 Android Photo Picker 返回的 Uri 读取图片，自动裁剪为 1.586:1 并以 WebP 保存至应用私有目录。
     */
    suspend fun importAndCropCardImage(context: Context, sourceUri: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val decoded = decodeUriForScanning(context, sourceUri, maxSide = TARGET_WIDTH * 2)
                    ?: return@runCatching null

                val cropped = centerCropToCardRatio(decoded)
                if (cropped !== decoded) {
                    decoded.recycle()
                }

                val scaled = if (cropped.width != TARGET_WIDTH || cropped.height != TARGET_HEIGHT) {
                    Bitmap.createScaledBitmap(cropped, TARGET_WIDTH, TARGET_HEIGHT, true).also {
                        if (it !== cropped) cropped.recycle()
                    }
                } else {
                    cropped
                }

                saveBitmapAsCardWebP(context, scaled, quality = 88)
            }.getOrNull()
        }

    private fun centerCropToCardRatio(source: Bitmap): Bitmap {
        val srcW = source.width
        val srcH = source.height
        val srcRatio = srcW.toFloat() / srcH.toFloat()

        return if (srcRatio > CARD_ASPECT_RATIO) {
            val cropW = (srcH * CARD_ASPECT_RATIO).roundToInt().coerceIn(1, srcW)
            val startX = ((srcW - cropW) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(source, startX, 0, cropW, srcH)
        } else {
            val cropH = (srcW / CARD_ASPECT_RATIO).roundToInt().coerceIn(1, srcH)
            val startY = ((srcH - cropH) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(source, 0, startY, srcW, cropH)
        }
    }

    suspend fun loadBitmap(context: Context, fileName: String?): Bitmap? {
        if (fileName.isNullOrBlank()) return null
        val key = "card:$fileName"
        memoryCache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            val file = getFile(context, fileName)
            if (!file.exists()) return@withContext null
            BitmapFactory.decodeFile(file.absolutePath)?.also { bmp ->
                memoryCache.put(key, bmp)
            }
        }
    }

    fun getCachedBitmap(fileName: String?): Bitmap? {
        if (fileName.isNullOrBlank()) return null
        return memoryCache.get("card:$fileName")
    }

    suspend fun loadTemplateBitmap(context: Context, fileName: String?): Bitmap? {
        if (fileName.isNullOrBlank()) return null
        val key = "tpl:$fileName"
        memoryCache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            val file = getTemplateFile(context, fileName)
            if (!file.exists()) return@withContext null
            BitmapFactory.decodeFile(file.absolutePath)?.also { bmp ->
                memoryCache.put(key, bmp)
            }
        }
    }

    fun getCachedTemplateBitmap(fileName: String?): Bitmap? {
        if (fileName.isNullOrBlank()) return null
        return memoryCache.get("tpl:$fileName")
    }

    suspend fun deleteImage(context: Context, fileName: String?) = withContext(Dispatchers.IO) {
        if (fileName.isNullOrBlank()) return@withContext
        memoryCache.remove("card:$fileName")
        val file = getFile(context, fileName)
        if (file.exists()) {
            file.delete()
        }
    }

    suspend fun deleteTemplateImage(context: Context, fileName: String?) = withContext(Dispatchers.IO) {
        if (fileName.isNullOrBlank()) return@withContext
        memoryCache.remove("tpl:$fileName")
        val file = getTemplateFile(context, fileName)
        if (file.exists()) {
            file.delete()
        }
    }

    suspend fun encodeToBase64(context: Context, fileName: String?): String? =
        withContext(Dispatchers.IO) {
            if (fileName.isNullOrBlank()) return@withContext null
            val file = getFile(context, fileName)
            if (!file.exists()) return@withContext null
            Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
        }

    suspend fun saveFromBase64(context: Context, base64Data: String?): String? =
        withContext(Dispatchers.IO) {
            if (base64Data.isNullOrBlank()) return@withContext null
            runCatching {
                val bytes = Base64.decode(base64Data, Base64.NO_WRAP)
                val fileName = "card_${UUID.randomUUID()}.webp"
                val file = getFile(context, fileName)
                file.writeBytes(bytes)
                fileName
            }.getOrNull()
        }
}
