package com.wakebolt.app

import android.app.Application
import android.app.NotificationManager
import com.wakebolt.app.service.AlarmRingService
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class WakeBoltApplication : Application() {

    @Inject
    lateinit var notificationManager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        AlarmRingService.ensureAlarmNotificationChannel(this, notificationManager)
    }
}
