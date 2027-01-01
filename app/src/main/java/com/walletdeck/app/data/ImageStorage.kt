package com.walletdeck.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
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
 * - 所有自定义卡面图片仅存储于 context.filesDir/card_backgrounds/
 * - 自动居中裁剪为标准银行卡 1.586 : 1 比例（ISO/IEC 7810 ID-1）
 * - 内置 LruCache，确保小米 14 120Hz 高刷滑动零卡顿
 */
object ImageStorage {

    private const val DIR_NAME = "card_backgrounds"
    const val CARD_ASPECT_RATIO = 1.586f
    private const val TARGET_WIDTH = 1200
    private const val TARGET_HEIGHT = 756 // 1200 / 1.586 ≈ 756.6

    private val memoryCache: LruCache<String, Bitmap> by lazy {
        val maxKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        val cacheSizeKb = (maxKb / 10).coerceAtLeast(8 * 1024)
        object : LruCache<String, Bitmap>(cacheSizeKb) {
            override fun sizeOf(key: String, bitmap: Bitmap): Int = bitmap.byteCount / 1024
        }
    }

    private fun backgroundDir(context: Context): File {
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun getFile(context: Context, fileName: String): File {
        // 防止路径穿越，仅允许纯文件名
        val safeName = File(fileName).name
        return File(backgroundDir(context), safeName)
    }

    /**
     * 通过 Android Photo Picker 返回的 Uri 读取图片，自动裁剪为 1.586:1 并保存到应用私有目录。
     */
    suspend fun importAndCropCardImage(context: Context, sourceUri: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, sourceUri)
                val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val srcWidth = info.size.width
                    val srcHeight = info.size.height
                    if (srcWidth > TARGET_WIDTH * 2 || srcHeight > TARGET_HEIGHT * 2) {
                        val scale = maxOf(
                            srcWidth / (TARGET_WIDTH * 2f),
                            srcHeight / (TARGET_HEIGHT * 2f)
                        )
                        decoder.setTargetSize(
                            (srcWidth / scale).roundToInt().coerceAtLeast(1),
                            (srcHeight / scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }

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

                val fileName = "card_${UUID.randomUUID()}.jpg"
                val outFile = getFile(context, fileName)
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 90, fos)
                    fos.flush()
                }
                memoryCache.put(fileName, scaled)
                fileName
            }.getOrNull()
        }

    private fun centerCropToCardRatio(source: Bitmap): Bitmap {
        val srcW = source.width
        val srcH = source.height
        val srcRatio = srcW.toFloat() / srcH.toFloat()

        return if (srcRatio > CARD_ASPECT_RATIO) {
            // 原图更宽，裁切左右
            val cropW = (srcH * CARD_ASPECT_RATIO).roundToInt().coerceIn(1, srcW)
            val startX = ((srcW - cropW) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(source, startX, 0, cropW, srcH)
        } else {
            // 原图更高，裁切上下
            val cropH = (srcW / CARD_ASPECT_RATIO).roundToInt().coerceIn(1, srcH)
            val startY = ((srcH - cropH) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(source, 0, startY, srcW, cropH)
        }
    }

    suspend fun loadBitmap(context: Context, fileName: String?): Bitmap? {
        if (fileName.isNullOrBlank()) return null
        memoryCache.get(fileName)?.let { return it }
        return withContext(Dispatchers.IO) {
            val file = getFile(context, fileName)
            if (!file.exists()) return@withContext null
            BitmapFactory.decodeFile(file.absolutePath)?.also { bmp ->
                memoryCache.put(fileName, bmp)
            }
        }
    }

    fun getCachedBitmap(fileName: String?): Bitmap? {
        if (fileName.isNullOrBlank()) return null
        return memoryCache.get(fileName)
    }

    suspend fun deleteImage(context: Context, fileName: String?) = withContext(Dispatchers.IO) {
        if (fileName.isNullOrBlank()) return@withContext
        memoryCache.remove(fileName)
        val file = getFile(context, fileName)
        if (file.exists()) {
            file.delete()
        }
    }

    suspend fun clearAllImages(context: Context) = withContext(Dispatchers.IO) {
        memoryCache.evictAll()
        backgroundDir(context).listFiles()?.forEach { it.delete() }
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
                val fileName = "card_${UUID.randomUUID()}.jpg"
                val file = getFile(context, fileName)
                file.writeBytes(bytes)
                fileName
            }.getOrNull()
        }
}
