package com.wakebolt.app.domain.alarm

import com.wakebolt.app.domain.model.Alarm
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.max

object AlarmScheduleCalculator {

    fun dayOfWeekToSunZeroIndex(dayOfWeek: DayOfWeek): Int = when (dayOfWeek) {
        DayOfWeek.SUNDAY -> 0
        DayOfWeek.MONDAY -> 1
        DayOfWeek.TUESDAY -> 2
        DayOfWeek.WEDNESDAY -> 3
        DayOfWeek.THURSDAY -> 4
        DayOfWeek.FRIDAY -> 5
        DayOfWeek.SATURDAY -> 6
    }

    /**
     * Calculates the next trigger timestamp in epoch millis for [alarm],
     * prioritizing an active future snooze timestamp if present.
     */
    fun nextTriggerMillis(
        alarm: Alarm,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        val snoozeUntil = alarm.snoozeUntilEpochMillis
        if (snoozeUntil != null && snoozeUntil > nowMillis) {
            return snoozeUntil
        }
        if (!alarm.isEnabled) return null

        val nowZoned = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zoneId)
        val baseToday = nowZoned
            .withHour(alarm.hour24.coerceIn(0, 23))
            .withMinute(alarm.minute.coerceIn(0, 59))
            .withSecond(0)
            .withNano(0)

        if (alarm.repeatDaysMask == 0) {
            val candidate = if (baseToday.toInstant().toEpochMilli() > nowMillis) {
                baseToday
            } else {
                baseToday.plusDays(1)
            }
            return candidate.toInstant().toEpochMilli()
        }

        for (offsetDays in 0L..7L) {
            val candidate = baseToday.plusDays(offsetDays)
            val idx = dayOfWeekToSunZeroIndex(candidate.dayOfWeek)
            if (alarm.isDaySelected(idx) && candidate.toInstant().toEpochMilli() > nowMillis) {
                return candidate.toInstant().toEpochMilli()
            }
        }
        return null
    }

    fun formatCountdown(
        triggerMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val diffMs = max(0L, triggerMillis - nowMillis)
        val totalMinutes = (diffMs + 59_999L) / 60_000L // round up partial minute nicely
        if (totalMinutes <= 1L) {
            return if (diffMs < 60_000L) "Ring in < 1min" else "Ring in 1min"
        }
        val days = totalMinutes / (24L * 60L)
        val hours = (totalMinutes % (24L * 60L)) / 60L
        val minutes = totalMinutes % 60L
        return when {
            days > 0 -> "Ring in ${days}d ${hours}hr ${minutes}min"
            hours > 0 && minutes > 0 -> "Ring in ${hours}hr ${minutes}min"
            hours > 0 -> "Ring in ${hours}hr"
            else -> "Ring in ${minutes}min"
        }
    }

    fun formatTime12Hour(hour24: Int, minute: Int): Pair<String, String> {
        val period = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return "%d:%02d".format(hour12, minute) to period
    }

    fun formatTimePadded12Hour(hour24: Int, minute: Int): Pair<String, String> {
        val period = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return "%02d:%02d".format(hour12, minute) to period
    }
}
