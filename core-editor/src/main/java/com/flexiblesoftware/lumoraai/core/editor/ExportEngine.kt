package com.flexiblesoftware.lumoraai.core.editor

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.flexiblesoftware.lumoraai.core.common.AppResult
import com.flexiblesoftware.lumoraai.core.common.DispatcherProvider
import com.flexiblesoftware.lumoraai.core.database.ExportRecordDao
import com.flexiblesoftware.lumoraai.core.database.ExportRecordEntity
import com.flexiblesoftware.lumoraai.core.model.CanvasDocument
import com.flexiblesoftware.lumoraai.core.model.ExportConfig
import com.flexiblesoftware.lumoraai.core.model.ExportFormat
import com.flexiblesoftware.lumoraai.core.model.ExportRecord
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExportEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val renderer: CanvasRenderer,
    private val exportRecordDao: ExportRecordDao,
    private val dispatchers: DispatcherProvider,
) {
    suspend fun exportDocument(
        document: CanvasDocument,
        config: ExportConfig,
    ): AppResult<ExportRecord> = withContext(dispatchers.io) {
        runCatching {
            val rendered = renderer.render(
                document = document,
                targetWidth = config.width,
                targetHeight = config.height,
                includeGuides = false,
                transparentOverride = config.transparentBackground && config.format == ExportFormat.PNG,
            )

            val ext = when (config.format) {
                ExportFormat.PNG -> "png"
                ExportFormat.JPEG -> "jpg"
                ExportFormat.WEBP -> "webp"
            }
            val mime = when (config.format) {
                ExportFormat.PNG -> "image/png"
                ExportFormat.JPEG -> "image/jpeg"
                ExportFormat.WEBP -> "image/webp"
            }
            val compressFormat = when (config.format) {
                ExportFormat.PNG -> Bitmap.CompressFormat.PNG
                ExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
                ExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
            }

            val safeName = config.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "lumora_export" }
            val fullName = "${safeName}_${System.currentTimeMillis()}.$ext"

            // Save a local copy in app exports folder for reliable sharing & history
            val exportsDir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "LumoraExports").apply { mkdirs() }
            val localFile = File(exportsDir, fullName)
            FileOutputStream(localFile).use { out ->
                rendered.compress(compressFormat, config.quality.coerceIn(10, 100), out)
            }

            // Also publish to MediaStore Pictures/LumoraAI on Android 10+
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fullName)
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/LumoraAI")
                }
                context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)?.let { uri ->
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        localFile.inputStream().use { it.copyTo(out) }
                    }
                }
            }

            rendered.recycle()

            val record = ExportRecord(
                id = UUID.randomUUID().toString(),
                projectId = document.projectId,
                fileName = fullName,
                filePath = localFile.absolutePath,
                format = config.format,
                width = config.width,
                height = config.height,
                sizeBytes = localFile.length(),
                exportedAtEpochMs = System.currentTimeMillis(),
            )
            exportRecordDao.insert(
                ExportRecordEntity(
                    id = record.id,
                    projectId = record.projectId,
                    fileName = record.fileName,
                    filePath = record.filePath,
                    format = record.format.name,
                    width = record.width,
                    height = record.height,
                    sizeBytes = record.sizeBytes,
                    exportedAtEpochMs = record.exportedAtEpochMs,
                )
            )
            record
        }.fold(
            onSuccess = { AppResult.Success(it) },
            onFailure = { AppResult.Error("Export failed: ${it.message}", it) },
        )
    }
}
