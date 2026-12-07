package com.wakebolt.app.service

import com.wakebolt.app.domain.math.MathMissionGenerator
import com.wakebolt.app.domain.math.MathProblem
import com.wakebolt.app.domain.model.Alarm
import com.wakebolt.app.domain.model.MissionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

data class RingSessionState(
    val isRinging: Boolean = false,
    val isTestAlarm: Boolean = false,
    val alarm: Alarm? = null,
    val problems: List<MathProblem> = emptyList(),
    val currentProblemIndex: Int = 0,
    val isDuckedForTyping: Boolean = false,
    val wrongAttemptsCount: Int = 0
) {
    val currentProblem: MathProblem?
        get() = problems.getOrNull(currentProblemIndex)

    val isMathMissionActive: Boolean
        get() = isRinging && alarm?.missionType == MissionType.MATH && problems.isNotEmpty()

    val remainingSnoozes: Int?
        get() {
            val a = alarm ?: return null
            if (a.maxSnoozeCount == 0 || a.snoozeDurationMinutes <= 0) return 0
            if (a.maxSnoozeCount < 0) return null // unlimited
            return (a.maxSnoozeCount - a.currentSnoozeCount).coerceAtLeast(0)
        }

    val canSnooze: Boolean
        get() {
            val a = alarm ?: return false
            if (a.snoozeDurationMinutes <= 0 || a.maxSnoozeCount == 0) return false
            return a.maxSnoozeCount < 0 || a.currentSnoozeCount < a.maxSnoozeCount
        }
}

@Singleton
class ActiveAlarmStateHolder @Inject constructor() {

    private val _state = MutableStateFlow(RingSessionState())
    val state: StateFlow<RingSessionState> = _state.asStateFlow()

    fun startSession(alarm: Alarm, isTestAlarm: Boolean) {
        val problems = if (alarm.missionType == MissionType.MATH) {
            MathMissionGenerator.generateSet(alarm.mathDifficulty, alarm.mathProblemCount)
        } else {
            emptyList()
        }
        _state.value = RingSessionState(
            isRinging = true,
            isTestAlarm = isTestAlarm,
            alarm = alarm,
            problems = problems,
            currentProblemIndex = 0,
            isDuckedForTyping = false,
            wrongAttemptsCount = 0
        )
    }

    fun setDucked(ducked: Boolean) {
        _state.update { it.copy(isDuckedForTyping = ducked) }
    }

    /**
     * Evaluates an answer for the current math problem.
     * Returns true if the entire mission is now complete, false otherwise.
     */
    fun submitMathAnswer(answerText: String): AnswerOutcome {
        val current = _state.value
        val target = current.currentProblem ?: return AnswerOutcome.MISSION_COMPLETE
        val parsed = answerText.trim().toIntOrNull()
        if (parsed == null || parsed != target.answer) {
            _state.update { it.copy(wrongAttemptsCount = it.wrongAttemptsCount + 1) }
            return AnswerOutcome.WRONG
        }
        val nextIndex = current.currentProblemIndex + 1
        return if (nextIndex >= current.problems.size) {
            AnswerOutcome.MISSION_COMPLETE
        } else {
            _state.update { it.copy(currentProblemIndex = nextIndex) }
            AnswerOutcome.NEXT_PROBLEM
        }
    }

    fun clearSession() {
        _state.value = RingSessionState()
    }

    enum class AnswerOutcome {
        WRONG,
        NEXT_PROBLEM,
        MISSION_COMPLETE
    }
}
