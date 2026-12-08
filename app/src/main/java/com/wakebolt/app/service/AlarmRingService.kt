package com.wakebolt.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.wakebolt.app.R
import com.wakebolt.app.data.repository.AlarmRepository
import com.wakebolt.app.domain.model.Alarm
import com.wakebolt.app.domain.model.MissionType
import com.wakebolt.app.receiver.AlarmReceiver
import com.wakebolt.app.ui.ring.AlarmRingActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AlarmRingService : Service() {

    @Inject
    lateinit var alarmRepository: AlarmRepository

    @Inject
    lateinit var activeAlarmStateHolder: ActiveAlarmStateHolder

    @Inject
    lateinit var audioManager: AudioManager

    @Inject
    lateinit var notificationManager: NotificationManager

    @Inject
    lateinit var soundPreviewPlayer: SoundPreviewPlayer

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var audioEngine: AlarmAudioEngine
    private var wakeLock: PowerManager.WakeLock? = null
    private var volumeObserver: ContentObserver? = null
    private var activeAlarm: Alarm? = null
    private var activeIsTest: Boolean = false
    private var isStoppingSession: Boolean = false

    override fun onCreate() {
        super.onCreate()
        ensureAlarmNotificationChannel(this, notificationManager)
        audioEngine = AlarmAudioEngine(
            context = this,
            audioManager = audioManager,
            scope = serviceScope,
            onDuckChanged = { ducked -> activeAlarmStateHolder.setDucked(ducked) }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_RINGING -> {
                val alarmId = intent.getLongExtra(AlarmReceiver.EXTRA_ALARM_ID, -1L)
                val isTest = intent.getBooleanExtra(AlarmReceiver.EXTRA_IS_TEST, false)
                startRinging(alarmId, isTest)
            }
            ACTION_DISMISS -> handleDismiss()
            ACTION_SNOOZE -> handleSnooze()
            ACTION_DUCK_FOR_MATH -> {
                if (activeAlarm?.muteWhileSolving == true) {
                    audioEngine.duckTemporarily(8_000L)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun startRinging(alarmId: Long, isTest: Boolean) {
        isStoppingSession = false
        soundPreviewPlayer.stop()
        acquireServiceWakeLock()

        // Immediately post foreground notification to satisfy Android's 5-second FGS contract.
        val placeholderTitle = getString(R.string.app_name)
        val initialNotification = buildNotification(placeholderTitle, allowNotificationDismiss = false, canSnooze = false)
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            initialNotification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
        )

        serviceScope.launch {
            val loadedAlarm = if (alarmId > 0L) {
                alarmRepository.getAlarmById(alarmId)
            } else {
                null
            } ?: Alarm(id = alarmId.coerceAtLeast(1L), label = "Wake Bolt Alarm")

            activeAlarm = loadedAlarm
            activeIsTest = isTest
            activeAlarmStateHolder.startSession(loadedAlarm, isTest)

            val canSnooze = activeAlarmStateHolder.state.value.canSnooze
            val updatedNotification = buildNotification(
                title = loadedAlarm.label.ifBlank { loadedAlarm.soundTitle },
                allowNotificationDismiss = loadedAlarm.missionType == MissionType.NONE,
                canSnooze = canSnooze
            )
            notificationManager.notify(NOTIFICATION_ID, updatedNotification)

            audioEngine.start(loadedAlarm)

            if (loadedAlarm.vibrateEnabled) {
                startVibration()
            } else {
                stopVibration()
            }

            if (loadedAlarm.volumeLockEnabled) {
                registerVolumeLockObserver()
            } else {
                unregisterVolumeLockObserver()
            }

            // Launch full-screen ringing activity cleanly.
            runCatching {
                val ringIntent = Intent(this@AlarmRingService, AlarmRingActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
                }
                startActivity(ringIntent)
            }
        }
    }

    private fun handleDismiss() {
        if (isStoppingSession) return
        isStoppingSession = true
        val alarm = activeAlarm
        val isTest = activeIsTest
        activeAlarm = null
        cleanupMediaAndLocks()
        activeAlarmStateHolder.clearSession()

        serviceScope.launch {
            if (alarm != null && !isTest && alarm.id > 0L) {
                alarmRepository.dismissAlarm(alarm.id)
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun handleSnooze() {
        if (isStoppingSession) return
        isStoppingSession = true
        val alarm = activeAlarm
        val isTest = activeIsTest
        activeAlarm = null
        cleanupMediaAndLocks()
        activeAlarmStateHolder.clearSession()

        serviceScope.launch {
            if (alarm != null && !isTest && alarm.id > 0L) {
                alarmRepository.snoozeAlarm(alarm.id)
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun buildNotification(
        title: String,
        allowNotificationDismiss: Boolean,
        canSnooze: Boolean
    ): Notification {
        val fullScreenIntent = Intent(this, AlarmRingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            1001,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, ALARM_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_alarm_bolt)
            .setContentTitle("Wake Bolt Alarm")
            .setContentText(title)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)

        if (canSnooze) {
            val snoozeIntent = Intent(this, AlarmRingService::class.java).apply {
                action = ACTION_SNOOZE
            }
            val snoozePending = PendingIntent.getService(
                this,
                1002,
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Snooze", snoozePending)
        }

        if (allowNotificationDismiss) {
            val dismissIntent = Intent(this, AlarmRingService::class.java).apply {
                action = ACTION_DISMISS
            }
            val dismissPending = PendingIntent.getService(
                this,
                1003,
                dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Dismiss", dismissPending)
        }

        return builder.build()
    }

    private fun startVibration() {
        val vibrator = getVibratorCompat() ?: return
        val pattern = longArrayOf(0, 650, 350, 650, 350)
        val effect = VibrationEffect.createWaveform(pattern, 0)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        runCatching { vibrator.vibrate(effect, attrs) }
    }

    private fun stopVibration() {
        runCatching { getVibratorCompat()?.cancel() }
    }

    @Suppress("DEPRECATION")
    private fun getVibratorCompat(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun registerVolumeLockObserver() {
        if (volumeObserver != null) return
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                audioEngine.enforceTargetStreamVolume()
            }
        }
        contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        volumeObserver = observer
    }

    private fun unregisterVolumeLockObserver() {
        volumeObserver?.let { obs ->
            runCatching { contentResolver.unregisterContentObserver(obs) }
        }
        volumeObserver = null
    }

    private fun acquireServiceWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "WakeBolt:AlarmServiceWakeLock"
        ).apply {
            acquire(30 * 60_000L)
        }
    }

    private fun cleanupMediaAndLocks() {
        unregisterVolumeLockObserver()
        stopVibration()
        audioEngine.stop()
        wakeLock?.let { wl ->
            if (wl.isHeld) runCatching { wl.release() }
        }
        wakeLock = null
    }

    override fun onDestroy() {
        cleanupMediaAndLocks()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ALARM_CHANNEL_ID = "wakebolt_alarm_channel"
        private const val NOTIFICATION_ID = 7001

        const val ACTION_START_RINGING = "com.wakebolt.app.service.ACTION_START_RINGING"
        const val ACTION_DISMISS = "com.wakebolt.app.service.ACTION_DISMISS"
        const val ACTION_SNOOZE = "com.wakebolt.app.service.ACTION_SNOOZE"
        const val ACTION_DUCK_FOR_MATH = "com.wakebolt.app.service.ACTION_DUCK_FOR_MATH"

        fun ensureAlarmNotificationChannel(
            context: Context,
            notificationManager: NotificationManager
        ) {
            val existing = notificationManager.getNotificationChannel(ALARM_CHANNEL_ID)
            if (existing != null) return

            val channel = NotificationChannel(
                ALARM_CHANNEL_ID,
                context.getString(R.string.alarm_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.alarm_channel_desc)
                setSound(null, null)
                enableVibration(false)
                setBypassDnd(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            notificationManager.createNotificationChannel(channel)
        }

        fun startTestAlarm(context: Context, alarmId: Long) {
            val intent = Intent(context, AlarmRingService::class.java).apply {
                action = ACTION_START_RINGING
                putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
                putExtra(AlarmReceiver.EXTRA_IS_TEST, true)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun sendServiceAction(context: Context, action: String) {
            val intent = Intent(context, AlarmRingService::class.java).apply {
                this.action = action
            }
            runCatching { context.startService(intent) }
        }
    }
}
