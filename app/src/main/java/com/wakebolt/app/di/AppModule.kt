package com.wakebolt.app.di

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import androidx.room.Room
import com.wakebolt.app.data.local.AlarmDao
import com.wakebolt.app.data.local.CustomSoundDao
import com.wakebolt.app.data.local.WakeBoltDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): WakeBoltDatabase {
        // Store database in Device Encrypted Storage so LOCKED_BOOT_COMPLETED can read schedules before unlock.
        val deContext = context.createDeviceProtectedStorageContext()
        return Room.databaseBuilder(
            deContext,
            WakeBoltDatabase::class.java,
            "wake_bolt.db"
        ).fallbackToDestructiveMigration().build()
    }

    @Provides
    fun provideAlarmDao(db: WakeBoltDatabase): AlarmDao = db.alarmDao()

    @Provides
    fun provideCustomSoundDao(db: WakeBoltDatabase): CustomSoundDao = db.customSoundDao()

    @Provides
    @Singleton
    fun provideAlarmManager(@ApplicationContext context: Context): AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    @Provides
    @Singleton
    fun provideNotificationManager(@ApplicationContext context: Context): NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    @Provides
    @Singleton
    fun provideAudioManager(@ApplicationContext context: Context): AudioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
}
