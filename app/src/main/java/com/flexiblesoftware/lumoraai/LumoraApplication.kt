package com.flexiblesoftware.lumoraai

import android.app.Application
import com.flexiblesoftware.lumoraai.core.download.DownloadNotificationChannels
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class LumoraApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        DownloadNotificationChannels.ensureChannels(this)
    }
}
