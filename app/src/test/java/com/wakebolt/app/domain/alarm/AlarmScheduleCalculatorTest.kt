package com.wakebolt.app.domain.alarm

import com.wakebolt.app.domain.model.Alarm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class AlarmScheduleCalculatorTest {

    private val utc = ZoneId.of("UTC")

    @Test
    fun `disabled alarm without snooze returns null`() {
        val alarm = Alarm(hour24 = 7, minute = 0, isEnabled = false)
        assertNull(AlarmScheduleCalculator.nextTriggerMillis(alarm, 1_000_000L, utc))
    }

    @Test
    fun `one-time alarm schedules today if later, or tomorrow if already passed`() {
        val now = ZonedDateTime.of(2026, 12, 7, 8, 30, 0, 0, utc)
        val nowMs = now.toInstant().toEpochMilli()

        val laterToday = Alarm(hour24 = 9, minute = 15, repeatDaysMask = 0, isEnabled = true)
        val expectedLater = ZonedDateTime.of(2026, 12, 7, 9, 15, 0, 0, utc).toInstant().toEpochMilli()
        assertEquals(expectedLater, AlarmScheduleCalculator.nextTriggerMillis(laterToday, nowMs, utc))

        val alreadyPassed = Alarm(hour24 = 7, minute = 0, repeatDaysMask = 0, isEnabled = true)
        val expectedTomorrow = ZonedDateTime.of(2026, 12, 8, 7, 0, 0, 0, utc).toInstant().toEpochMilli()
        assertEquals(expectedTomorrow, AlarmScheduleCalculator.nextTriggerMillis(alreadyPassed, nowMs, utc))
    }

    @Test
    fun `recurring weekdays alarm skips weekend`() {
        // 2026-12-05 is Saturday
        val saturdayMorning = ZonedDateTime.of(2026, 12, 5, 10, 0, 0, 0, utc)
        val alarm = Alarm(
            hour24 = 7,
            minute = 30,
            repeatDaysMask = Alarm.WEEKDAYS_MASK,
            isEnabled = true
        )
        val next = AlarmScheduleCalculator.nextTriggerMillis(alarm, saturdayMorning.toInstant().toEpochMilli(), utc)
        assertNotNull(next)
        val expectedMonday = ZonedDateTime.of(2026, 12, 7, 7, 30, 0, 0, utc).toInstant().toEpochMilli()
        assertEquals(expectedMonday, next)
    }

    @Test
    fun `active snooze timestamp overrides normal schedule`() {
        val nowMs = ZonedDateTime.of(2026, 12, 7, 7, 0, 0, 0, utc).toInstant().toEpochMilli()
        val snoozeMs = nowMs + 10 * 60_000L
        val alarm = Alarm(
            hour24 = 7,
            minute = 0,
            isEnabled = true,
            snoozeUntilEpochMillis = snoozeMs
        )
        assertEquals(snoozeMs, AlarmScheduleCalculator.nextTriggerMillis(alarm, nowMs, utc))
    }

    @Test
    fun `formatCountdown formats hours and minutes cleanly`() {
        val now = 1_000_000L
        val trigger = now + (13L * 60L + 28L) * 60_000L
        assertEquals("Ring in 13hr 28min", AlarmScheduleCalculator.formatCountdown(trigger, now))
    }

    @Test
    fun `stale snooze in the past falls back to regular schedule`() {
        val now = ZonedDateTime.of(2026, 12, 7, 8, 0, 0, 0, utc)
        val nowMs = now.toInstant().toEpochMilli()
        val staleSnoozeMs = nowMs - 5 * 60_000L
        val alarm = Alarm(
            hour24 = 9,
            minute = 0,
            isEnabled = true,
            snoozeUntilEpochMillis = staleSnoozeMs
        )
        val expected = ZonedDateTime.of(2026, 12, 7, 9, 0, 0, 0, utc).toInstant().toEpochMilli()
        assertEquals(expected, AlarmScheduleCalculator.nextTriggerMillis(alarm, nowMs, utc))
    }

    @Test
    fun `dst spring forward schedules valid local time`() {
        val ny = ZoneId.of("America/New_York")
        // 2026-03-08 is US DST spring forward (02:00 jumps to 03:00)
        val beforeDst = ZonedDateTime.of(2026, 3, 7, 22, 0, 0, 0, ny)
        val alarm = Alarm(hour24 = 7, minute = 0, repeatDaysMask = Alarm.EVERYDAY_MASK, isEnabled = true)
        val trigger = AlarmScheduleCalculator.nextTriggerMillis(alarm, beforeDst.toInstant().toEpochMilli(), ny)
        val expected = ZonedDateTime.of(2026, 3, 8, 7, 0, 0, 0, ny).toInstant().toEpochMilli()
        assertEquals(expected, trigger)
    }

    @Test
    fun `formatTime12Hour and formatTimePadded12Hour handle midnight noon and evening`() {
        assertEquals("12:00" to "AM", AlarmScheduleCalculator.formatTime12Hour(0, 0))
        assertEquals("12:00" to "PM", AlarmScheduleCalculator.formatTime12Hour(12, 0))
        assertEquals("11:59" to "PM", AlarmScheduleCalculator.formatTime12Hour(23, 59))
        assertEquals("07:05" to "AM", AlarmScheduleCalculator.formatTimePadded12Hour(7, 5))
    }

    @Test
    fun `formatCountdown handles sub-minute exact hours and multi-day spans`() {
        val now = 1_000_000L
        assertEquals("Ring in < 1min", AlarmScheduleCalculator.formatCountdown(now + 20_000L, now))
        assertEquals("Ring in 2hr", AlarmScheduleCalculator.formatCountdown(now + 2L * 3_600_000L, now))
        assertEquals(
            "Ring in 2d 3hr 15min",
            AlarmScheduleCalculator.formatCountdown(now + ((2L * 24L + 3L) * 60L + 15L) * 60_000L, now)
        )
    }
}
