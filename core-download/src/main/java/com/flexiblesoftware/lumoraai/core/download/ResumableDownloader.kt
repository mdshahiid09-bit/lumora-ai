package com.flexiblesoftware.lumoraai.core.download

import android.content.Context
import android.os.StatFs
import com.flexiblesoftware.lumoraai.core.common.AppResult
import com.flexiblesoftware.lumoraai.core.common.DispatcherProvider
import com.flexiblesoftware.lumoraai.core.common.ErrorCode
import com.flexiblesoftware.lumoraai.core.database.DownloadDao
import com.flexiblesoftware.lumoraai.core.database.DownloadEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class DownloadProgressSnapshot(
    val downloadId: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
    val etaSeconds: Long?,
) {
    val progressFraction: Float
        get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
}

@Singleton
class DownloadManagerRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val downloadDao: DownloadDao,
    private val dispatchers: DispatcherProvider,
) {
    private val activeJobs = ConcurrentHashMap<String, Job>()

    fun observeDownloads(): Flow<List<DownloadEntity>> = downloadDao.observeAll()

    suspend fun downloadFile(
        title: String,
        url: String,
        destinationFile: File,
        isAppUpdate: Boolean,
        expectedSha256: String? = null,
        existingId: String? = null,
        onProgress: ((DownloadProgressSnapshot) -> Unit)? = null,
    ): AppResult<File> = withContext(dispatchers.io) {
        val id = existingId ?: UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        destinationFile.parentFile?.mkdirs()

        val existingBytes = if (destinationFile.exists()) destinationFile.length() else 0L
        downloadDao.upsert(
            DownloadEntity(
                id = id,
                title = title,
                url = url,
                destinationPath = destinationFile.absolutePath,
                isAppUpdate = isAppUpdate,
                expectedSha256 = expectedSha256,
                status = "RUNNING",
                downloadedBytes = existingBytes,
                totalBytes = 0L,
                speedBytesPerSec = 0L,
                errorMessage = null,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            )
        )

        try {
            val reqBuilder = Request.Builder().url(url)
            if (existingBytes > 0L) {
                reqBuilder.header("Range", "bytes=$existingBytes-")
            }
            okHttpClient.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful && response.code != 206) {
                    val msg = "Download failed (HTTP ${response.code})"
                    markFailed(id, msg)
                    return@withContext AppResult.Error(msg, code = ErrorCode.NETWORK_UNAVAILABLE)
                }

                val isResumed = response.code == 206
                val contentLength = response.body?.contentLength() ?: -1L
                val totalBytes = if (isResumed && contentLength > 0) existingBytes + contentLength else contentLength

                // Verify free storage before writing
                val availableBytes = StatFs(destinationFile.parentFile!!.absolutePath).availableBytes
                if (totalBytes > 0 && availableBytes < totalBytes - existingBytes + (5 * 1024 * 1024)) {
                    val msg = "Insufficient device storage to complete download."
                    markFailed(id, msg)
                    return@withContext AppResult.Error(msg, code = ErrorCode.STORAGE_INSUFFICIENT)
                }

                val bodyStream = response.body?.byteStream()
                    ?: return@withContext AppResult.Error("Empty download stream")

                RandomAccessFile(destinationFile, "rw").use { raf ->
                    if (isResumed) {
                        raf.seek(existingBytes)
                    } else {
                        raf.setLength(0L)
                    }

                    val buffer = ByteArray(16 * 1024)
                    var downloaded = if (isResumed) existingBytes else 0L
                    var lastReportTime = System.currentTimeMillis()
                    var bytesSinceLastReport = 0L

                    while (true) {
                        val read = bodyStream.read(buffer)
                        if (read == -1) break
                        raf.write(buffer, 0, read)
                        downloaded += read
                        bytesSinceLastReport += read

                        val elapsedMs = System.currentTimeMillis() - lastReportTime
                        if (elapsedMs >= 350L) {
                            val speed = (bytesSinceLastReport * 1000L) / elapsedMs.coerceAtLeast(1L)
                            val eta = if (speed > 0 && totalBytes > downloaded) (totalBytes - downloaded) / speed else null
                            onProgress?.invoke(DownloadProgressSnapshot(id, downloaded, totalBytes, speed, eta))
                            updateProgress(id, downloaded, totalBytes, speed)
                            lastReportTime = System.currentTimeMillis()
                            bytesSinceLastReport = 0L
                        }
                    }

                    onProgress?.invoke(DownloadProgressSnapshot(id, downloaded, totalBytes.coerceAtLeast(downloaded), 0L, 0L))
                    downloadDao.getById(id)?.let { entity ->
                        downloadDao.upsert(
                            entity.copy(
                                status = "COMPLETED",
                                downloadedBytes = downloaded,
                                totalBytes = totalBytes.coerceAtLeast(downloaded),
                                speedBytesPerSec = 0L,
                                updatedAtEpochMs = System.currentTimeMillis(),
                            )
                        )
                    }
                }
                AppResult.Success(destinationFile)
            }
        } catch (e: CancellationException) {
            downloadDao.getById(id)?.let {
                downloadDao.upsert(it.copy(status = "PAUSED", updatedAtEpochMs = System.currentTimeMillis()))
            }
            throw e
        } catch (e: Exception) {
            val msg = "Download interrupted: ${e.message}"
            markFailed(id, msg)
            AppResult.Error(msg, e, ErrorCode.NETWORK_UNAVAILABLE)
        } finally {
            activeJobs.remove(id)
        }
    }

    suspend fun cancelAndRemove(downloadId: String) {
        activeJobs.remove(downloadId)?.cancel()
        downloadDao.getById(downloadId)?.let { entity ->
            File(entity.destinationPath).delete()
        }
        downloadDao.deleteById(downloadId)
    }

    suspend fun removeFromHistory(downloadId: String) {
        downloadDao.deleteById(downloadId)
    }

    private suspend fun updateProgress(id: String, downloaded: Long, total: Long, speed: Long) {
        downloadDao.getById(id)?.let { entity ->
            downloadDao.upsert(
                entity.copy(
                    downloadedBytes = downloaded,
                    totalBytes = total,
                    speedBytesPerSec = speed,
                    updatedAtEpochMs = System.currentTimeMillis(),
                )
            )
        }
    }

    private suspend fun markFailed(id: String, message: String) {
        downloadDao.getById(id)?.let { entity ->
            downloadDao.upsert(
                entity.copy(
                    status = "FAILED",
                    errorMessage = message,
                    speedBytesPerSec = 0L,
                    updatedAtEpochMs = System.currentTimeMillis(),
                )
            )
        }
    }
}
