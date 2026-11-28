package com.flexiblesoftware.lumoraai.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val width: Int,
    val height: Int,
    val schemaVersion: Int,
    val thumbnailPath: String?,
    val projectFilePath: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val hasUnsavedChanges: Boolean,
    val layerCount: Int,
)

@Entity(tableName = "ai_history")
data class AiHistoryEntity(
    @PrimaryKey val id: String,
    val projectId: String?,
    val prompt: String,
    val modelId: String,
    val operationType: String,
    val inputImagePath: String?,
    val outputImagePath: String?,
    val status: String,
    val createdAtEpochMs: Long,
)

@Entity(tableName = "exports")
data class ExportRecordEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val fileName: String,
    val filePath: String,
    val format: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val exportedAtEpochMs: Long,
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val destinationPath: String,
    val isAppUpdate: Boolean,
    val expectedSha256: String?,
    val status: String, // QUEUED, RUNNING, PAUSED, COMPLETED, FAILED, CANCELLED
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
    val errorMessage: String?,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Entity(tableName = "update_history")
data class UpdateHistoryEntity(
    @PrimaryKey val id: String,
    val versionName: String,
    val versionCode: Int,
    val mandatory: Boolean,
    val status: String,
    val checkedAtEpochMs: Long,
)
