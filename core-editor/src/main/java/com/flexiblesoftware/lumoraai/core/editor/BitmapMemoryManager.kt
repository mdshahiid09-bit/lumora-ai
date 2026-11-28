package com.flexiblesoftware.lumoraai.core.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.LruCache
import androidx.exifinterface.media.ExifInterface
import com.flexiblesoftware.lumoraai.core.common.AppResult
import com.flexiblesoftware.lumoraai.core.common.ErrorCode
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * Memory-aware bitmap loader optimized for 4 GB RAM mid-range Android devices.
 * Uses downsampled preview decoding and bounded LRU caching.
 */
@Singleton
class BitmapMemoryManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
    private val cacheSizeKb = (maxMemoryKb / 8).coerceAtMost(48 * 1024)

    private val cache = object : LruCache<String, Bitmap>(cacheSizeKb) {
        override fun sizeOf(key: String, bitmap: Bitmap): Int = bitmap.allocationByteCount / 1024
    }

    fun decodeSampledBitmap(filePath: String, maxDimensionPx: Int = 1440): Bitmap? {
        val cacheKey = "$filePath@$maxDimensionPx"
        cache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return it }

        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(filePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > maxDimensionPx) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeFile(filePath, opts) ?: return null
            val oriented = applyExifOrientation(filePath, decoded)
            cache.put(cacheKey, oriented)
            oriented
        } catch (_: OutOfMemoryError) {
            cache.evictAll()
            null
        }
    }

    fun importUriToProjectAsset(uri: Uri, projectId: String): AppResult<String> {
        return try {
            val assetDir = File(context.filesDir, "projects/$projectId/assets").apply { mkdirs() }
            val destFile = File(assetDir, "img_${UUID.randomUUID()}.png")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return AppResult.Error("Unable to read selected image.", code = ErrorCode.INVALID_INPUT)
            AppResult.Success(destFile.absolutePath)
        } catch (e: OutOfMemoryError) {
            cache.evictAll()
            AppResult.Error("Image is too large for available device memory.", e, ErrorCode.OUT_OF_MEMORY)
        } catch (e: Exception) {
            AppResult.Error("Failed to import image: ${e.message}", e)
        }
    }

    fun saveBitmapToProjectAsset(bitmap: Bitmap, projectId: String, prefix: String = "ai"): AppResult<String> {
        return try {
            val assetDir = File(context.filesDir, "projects/$projectId/assets").apply { mkdirs() }
            val destFile = File(assetDir, "${prefix}_${UUID.randomUUID()}.png")
            FileOutputStream(destFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            AppResult.Success(destFile.absolutePath)
        } catch (e: Exception) {
            AppResult.Error("Failed to save bitmap asset: ${e.message}", e)
        }
    }

    fun clearCache() {
        cache.evictAll()
    }

    private fun applyExifOrientation(path: String, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
