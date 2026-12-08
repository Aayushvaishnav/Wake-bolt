package com.wakebolt.app.data.repository

import com.wakebolt.app.data.local.AlarmDao
import com.wakebolt.app.data.local.AlarmEntity
import com.wakebolt.app.data.local.CustomSoundDao
import com.wakebolt.app.domain.model.Alarm
import com.wakebolt.app.domain.model.CustomSound
import com.wakebolt.app.service.AlarmScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmRepository @Inject constructor(
    private val alarmDao: AlarmDao,
    private val customSoundDao: CustomSoundDao,
    private val alarmScheduler: AlarmScheduler
) {
    val alarmsFlow: Flow<List<Alarm>> = alarmDao.observeAllAlarms().map { list ->
        list.map { it.toDomain() }
    }

    val customSoundsFlow: Flow<List<CustomSound>> = customSoundDao.observeAllCustomSounds().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun getAlarmById(id: Long): Alarm? {
        return alarmDao.getAlarmById(id)?.toDomain()
    }

    suspend fun saveAlarm(alarm: Alarm): Long {
        val clean = alarm.copy(
            currentSnoozeCount = 0,
            snoozeUntilEpochMillis = null
        )
        val assignedId = alarmDao.upsertAlarm(AlarmEntity.fromDomain(clean))
        val saved = clean.copy(id = if (clean.id == 0L) assignedId else clean.id)
        if (saved.isEnabled) {
            alarmScheduler.schedule(saved)
        } else {
            alarmScheduler.cancel(saved.id)
        }
        return saved.id
    }

    suspend fun setAlarmEnabled(alarmId: Long, enabled: Boolean) {
        alarmDao.setAlarmEnabled(alarmId, enabled)
        val alarm = alarmDao.getAlarmById(alarmId)?.toDomain() ?: return
        if (enabled) {
            alarmScheduler.schedule(alarm)
        } else {
            alarmScheduler.cancel(alarmId)
        }
    }

    suspend fun duplicateAlarm(alarm: Alarm): Long {
        val copy = alarm.copy(
            id = 0L,
            isEnabled = true,
            currentSnoozeCount = 0,
            snoozeUntilEpochMillis = null,
            createdAtEpochMillis = System.currentTimeMillis()
        )
        return saveAlarm(copy)
    }

    suspend fun deleteAlarm(alarmId: Long) {
        alarmScheduler.cancel(alarmId)
        alarmDao.deleteAlarmById(alarmId)
    }

    suspend fun snoozeAlarm(alarmId: Long): Long? {
        val alarm = alarmDao.getAlarmById(alarmId)?.toDomain() ?: return null
        val canSnooze = alarm.maxSnoozeCount < 0 || alarm.currentSnoozeCount < alarm.maxSnoozeCount
        if (!canSnooze || alarm.snoozeDurationMinutes <= 0) return null

        val nextCount = alarm.currentSnoozeCount + 1
        val snoozeUntil = System.currentTimeMillis() + alarm.snoozeDurationMinutes * 60_000L
        alarmDao.updateSnoozeState(alarmId, nextCount, snoozeUntil)

        val updated = alarm.copy(
            currentSnoozeCount = nextCount,
            snoozeUntilEpochMillis = snoozeUntil
        )
        alarmScheduler.schedule(updated)
        return snoozeUntil
    }

    suspend fun dismissAlarm(alarmId: Long) {
        val alarm = alarmDao.getAlarmById(alarmId)?.toDomain() ?: return
        alarmDao.updateSnoozeState(alarmId, 0, null)
        if (alarm.isOneTime) {
            alarmDao.setAlarmEnabled(alarmId, false)
            alarmScheduler.cancel(alarmId)
        } else if (alarm.isEnabled) {
            val refreshed = alarm.copy(currentSnoozeCount = 0, snoozeUntilEpochMillis = null)
            // Advance search window by 60s so sub-second early alarm delivery cannot re-trigger immediately.
            alarmScheduler.schedule(refreshed, nowMillis = System.currentTimeMillis() + 60_000L)
        }
    }

    suspend fun rescheduleAllActiveAlarms() {
        val now = System.currentTimeMillis()
        val active = alarmDao.getActiveOrSnoozedAlarmsSync().map { it.toDomain() }
        for (alarm in active) {
            val snoozeUntil = alarm.snoozeUntilEpochMillis
            if (snoozeUntil != null && snoozeUntil <= now) {
                // Stale snooze from while phone was powered off; clear snooze and schedule normal occurrence
                alarmDao.updateSnoozeState(alarm.id, 0, null)
                val cleared = alarm.copy(currentSnoozeCount = 0, snoozeUntilEpochMillis = null)
                if (cleared.isEnabled) {
                    alarmScheduler.schedule(cleared)
                }
            } else if (alarm.isEnabled || (snoozeUntil != null && snoozeUntil > now)) {
                alarmScheduler.schedule(alarm)
            }
        }
    }
}
