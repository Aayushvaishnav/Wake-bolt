package com.wakebolt.app.service

import com.wakebolt.app.domain.model.Alarm
import com.wakebolt.app.domain.model.MathDifficulty
import com.wakebolt.app.domain.model.MissionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveAlarmStateHolderTest {

    @Test
    fun `submitting wrong answer increments wrongAttempts and does not advance`() {
        val holder = ActiveAlarmStateHolder()
        val alarm = Alarm(
            id = 1L,
            missionType = MissionType.MATH,
            mathDifficulty = MathDifficulty.EASY,
            mathProblemCount = 2
        )
        holder.startSession(alarm, isTestAlarm = true)

        val problem1 = holder.state.value.currentProblem!!
        val wrongOutcome = holder.submitMathAnswer((problem1.answer + 999).toString())
        assertEquals(ActiveAlarmStateHolder.AnswerOutcome.WRONG, wrongOutcome)
        assertEquals(0, holder.state.value.currentProblemIndex)
        assertEquals(1, holder.state.value.wrongAttemptsCount)

        val nextOutcome = holder.submitMathAnswer(problem1.answer.toString())
        assertEquals(ActiveAlarmStateHolder.AnswerOutcome.NEXT_PROBLEM, nextOutcome)
        assertEquals(1, holder.state.value.currentProblemIndex)

        val problem2 = holder.state.value.currentProblem!!
        val completeOutcome = holder.submitMathAnswer(problem2.answer.toString())
        assertEquals(ActiveAlarmStateHolder.AnswerOutcome.MISSION_COMPLETE, completeOutcome)
        assertTrue(holder.state.value.isMathMissionActive)

        holder.clearSession()
        assertFalse(holder.state.value.isRinging)
    }

    @Test
    fun `snooze limits and non-numeric math answers behave properly`() {
        val holder = ActiveAlarmStateHolder()
        val limitedSnoozeAlarm = Alarm(
            id = 2L,
            missionType = MissionType.MATH,
            mathDifficulty = MathDifficulty.NORMAL,
            mathProblemCount = 1,
            snoozeDurationMinutes = 10,
            maxSnoozeCount = 2,
            currentSnoozeCount = 2
        )
        holder.startSession(limitedSnoozeAlarm, isTestAlarm = false)
        assertFalse(holder.state.value.canSnooze)
        assertEquals(0, holder.state.value.remainingSnoozes)
        assertEquals(ActiveAlarmStateHolder.AnswerOutcome.WRONG, holder.submitMathAnswer("abc"))

        val unlimitedSnoozeAlarm = limitedSnoozeAlarm.copy(
            missionType = MissionType.NONE,
            maxSnoozeCount = -1,
            currentSnoozeCount = 9
        )
        holder.startSession(unlimitedSnoozeAlarm, isTestAlarm = false)
        assertFalse(holder.state.value.isMathMissionActive)
        assertTrue(holder.state.value.canSnooze)
        assertEquals(null, holder.state.value.remainingSnoozes)

        holder.setDucked(true)
        assertTrue(holder.state.value.isDuckedForTyping)
    }
}
