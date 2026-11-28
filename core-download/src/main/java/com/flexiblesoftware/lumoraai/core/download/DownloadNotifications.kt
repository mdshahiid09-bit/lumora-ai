package com.flexiblesoftware.lumoraai.core.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat

object DownloadNotificationChannels {
    const val CHANNEL_UPDATES = "lumora_app_updates"
    const val CHANNEL_PROGRESS = "lumora_download_progress"
    const val CHANNEL_COMPLETE = "lumora_download_complete"
    const val CHANNEL_ERRORS = "lumora_download_errors"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channels = listOf(
            NotificationChannel(CHANNEL_UPDATES, "Application Updates", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_PROGRESS, "Download Progress", NotificationManager.IMPORTANCE_LOW),
            NotificationChannel(CHANNEL_COMPLETE, "Download Complete", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(CHANNEL_ERRORS, "Download Errors", NotificationManager.IMPORTANCE_HIGH),
        )
        channels.forEach { nm.createNotificationChannel(it) }
    }

    fun buildProgressNotification(
        context: Context,
        title: String,
        progressPercent: Int,
        detail: String,
    ) = NotificationCompat.Builder(context, CHANNEL_PROGRESS)
        .setSmallIcon(android.R.drawable.stat_sys_download)
        .setContentTitle(title)
        .setContentText(detail)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setProgress(100, progressPercent.coerceIn(0, 100), progressPercent < 0)
        .build()
}
