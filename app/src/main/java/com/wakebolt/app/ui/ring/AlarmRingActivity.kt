package com.wakebolt.app.ui.ring

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wakebolt.app.domain.alarm.AlarmScheduleCalculator
import com.wakebolt.app.domain.model.MissionType
import com.wakebolt.app.service.ActiveAlarmStateHolder
import com.wakebolt.app.service.AlarmRingService
import com.wakebolt.app.service.RingSessionState
import com.wakebolt.app.ui.theme.WakeBoltTheme
import com.wakebolt.app.ui.theme.WakeBoltThemeTokens
import com.wakebolt.app.ui.theme.WakeBoltTypography
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import javax.inject.Inject
import kotlin.math.roundToInt

@AndroidEntryPoint
class AlarmRingActivity : ComponentActivity() {

    @Inject
    lateinit var activeAlarmStateHolder: ActiveAlarmStateHolder

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenDisplay()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Intentionally block back button while an alarm or Math Mission is active.
            }
        })

        setContent {
            WakeBoltTheme(forceDark = true) {
                val session by activeAlarmStateHolder.state.collectAsStateWithLifecycle()
                var sawRinging by remember { mutableStateOf(false) }

                LaunchedEffect(session.isRinging) {
                    if (session.isRinging) {
                        sawRinging = true
                    } else if (sawRinging) {
                        finish()
                    } else {
                        delay(2_000L)
                        if (!activeAlarmStateHolder.state.value.isRinging) {
                            finish()
                        }
                    }
                }

                AlarmRingScreen(
                    session = session,
                    onDismissNormal = {
                        AlarmRingService.sendServiceAction(this, AlarmRingService.ACTION_DISMISS)
                        finish()
                    },
                    onSnooze = {
                        AlarmRingService.sendServiceAction(this, AlarmRingService.ACTION_SNOOZE)
                        finish()
                    },
                    onMathKeypress = {
                        if (session.alarm?.muteWhileSolving == true) {
                            AlarmRingService.sendServiceAction(this, AlarmRingService.ACTION_DUCK_FOR_MATH)
                        }
                    },
                    onSubmitMath = { answer ->
                        val outcome = activeAlarmStateHolder.submitMathAnswer(answer)
                        if (outcome == ActiveAlarmStateHolder.AnswerOutcome.MISSION_COMPLETE) {
                            AlarmRingService.sendServiceAction(this, AlarmRingService.ACTION_DISMISS)
                            finish()
                        }
                        outcome
                    }
                )
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val lockEnabled = activeAlarmStateHolder.state.value.alarm?.volumeLockEnabled == true
        if (lockEnabled && (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP)) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    @Suppress("DEPRECATION")
    private fun configureLockScreenDisplay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            if (!km.isKeyguardLocked) {
                km.requestDismissKeyguard(this, null)
            }
        }
    }
}

@Composable
private fun AlarmRingScreen(
    session: RingSessionState,
    onDismissNormal: () -> Unit,
    onSnooze: () -> Unit,
    onMathKeypress: () -> Unit,
    onSubmitMath: (String) -> ActiveAlarmStateHolder.AnswerOutcome
) {
    val colors = WakeBoltThemeTokens.colors
    var currentTime by remember { mutableStateOf(LocalTime.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            currentTime = LocalTime.now()
            delay(10_000L)
        }
    }

    val (clockText, periodText) = AlarmScheduleCalculator.formatTimePadded12Hour(
        currentTime.hour,
        currentTime.minute
    )

    val alarm = session.alarm
    val isMath = alarm?.missionType == MissionType.MATH && session.problems.isNotEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F1218))
            .systemBarsPadding()
            .padding(horizontal = 20.dp, vertical = 20.dp)
    ) {
        if (!session.isRinging || alarm == null) {
            // Brief dark wait state while AlarmRingService finishes loading the alarm from Room.
            Box(modifier = Modifier.fillMaxSize())
        } else if (isMath) {
            MathMissionRingContent(
                clockText = "$clockText $periodText",
                session = session,
                onSnooze = onSnooze,
                onMathKeypress = onMathKeypress,
                onSubmitMath = onSubmitMath
            )
        } else {
            NormalAlarmRingContent(
                clockText = clockText,
                periodText = periodText,
                session = session,
                onDismiss = onDismissNormal,
                onSnooze = onSnooze
            )
        }
    }
}

@Composable
private fun NormalAlarmRingContent(
    clockText: String,
    periodText: String,
    session: RingSessionState,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit
) {
    val colors = WakeBoltThemeTokens.colors
    val alarm = session.alarm

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Alarm Pill & Sound Title
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 18.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.accentCoral.copy(alpha = 0.18f))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (session.isTestAlarm) "TEST ALARM" else "WAKE BOLT ALARM",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = colors.accentCoral
                )
            }
            Spacer(Modifier.height(28.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = clockText,
                    style = WakeBoltTypography.activeRingClock,
                    color = colors.textPrimary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = periodText,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
            if (!alarm?.label.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = alarm!!.label,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.bgSurface)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = colors.accentCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = alarm?.soundTitle ?: "Loud Alarm",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Bottom Controls: Snooze + Slide to Dismiss
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (session.canSnooze && alarm != null) {
                val remLabel = session.remainingSnoozes?.let { " ($it left)" } ?: ""
                Button(
                    onClick = onSnooze,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.bgSurface,
                        contentColor = colors.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Icon(Icons.Rounded.Snooze, contentDescription = null, tint = colors.accentCyan)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Snooze · ${alarm.snoozeDurationMinutes} min$remLabel",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            SwipeToDismissPill(onDismiss = onDismiss)
        }
    }
}

@Composable
private fun SwipeToDismissPill(onDismiss: () -> Unit) {
    val colors = WakeBoltThemeTokens.colors
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val thumbSize = 58.dp
    val trackPadding = 5.dp

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(RoundedCornerShape(34.dp))
            .background(colors.bgSurface),
        contentAlignment = Alignment.CenterStart
    ) {
        val maxOffsetPx = with(density) {
            (maxWidth - thumbSize - trackPadding * 2).toPx().coerceAtLeast(1f)
        }
        var dragOffsetPx by remember { mutableFloatStateOf(0f) }
        val progress = (dragOffsetPx / maxOffsetPx).coerceIn(0f, 1f)

        Text(
            text = "Slide to Dismiss",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            modifier = Modifier
                .align(Alignment.Center)
                .alpha(1f - progress * 1.2f)
        )

        Box(
            modifier = Modifier
                .padding(start = trackPadding)
                .offset { IntOffset(dragOffsetPx.roundToInt(), 0) }
                .size(thumbSize)
                .clip(CircleShape)
                .background(colors.accentCoral)
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        dragOffsetPx = (dragOffsetPx + delta).coerceIn(0f, maxOffsetPx)
                    },
                    onDragStopped = {
                        if (dragOffsetPx >= maxOffsetPx * 0.78f) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDismiss()
                        } else {
                            scope.launch {
                                val anim = Animatable(dragOffsetPx)
                                anim.animateTo(0f, tween(200)) {
                                    dragOffsetPx = value
                                }
                            }
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Slide to dismiss",
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
private fun MathMissionRingContent(
    clockText: String,
    session: RingSessionState,
    onSnooze: () -> Unit,
    onMathKeypress: () -> Unit,
    onSubmitMath: (String) -> ActiveAlarmStateHolder.AnswerOutcome
) {
    val colors = WakeBoltThemeTokens.colors
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val alarm = session.alarm
    val problem = session.currentProblem

    var input by remember(alarm?.id, session.problems, session.currentProblemIndex) { mutableStateOf("") }
    val shakeOffset = remember { Animatable(0f) }
    var isErrorState by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top bar: Time + Problem Counter + Optional Snooze pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = clockText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = "Problem ${session.currentProblemIndex + 1} / ${session.problems.size}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accentCyan
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (session.isDuckedForTyping) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.accentCyan.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeDown,
                            contentDescription = null,
                            tint = colors.accentCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Ducked",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accentCyan
                        )
                    }
                }

                if (session.canSnooze && alarm != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.bgSurface)
                            .clickable(onClick = onSnooze)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "Snooze ${alarm.snoozeDurationMinutes}m",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }

        // Center: Large high-contrast equation card + typed answer box
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.bgSurface,
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${alarm?.mathDifficulty?.label ?: "Math"} Mission",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "${problem?.expression ?: ""} = ?",
                    style = WakeBoltTypography.mathEquation,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (isErrorState) colors.accentCoral.copy(alpha = 0.18f)
                            else Color(0xFF0F1218)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = input.ifEmpty { "Enter answer" },
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isErrorState -> colors.accentCoral
                            input.isEmpty() -> colors.textMuted
                            else -> colors.accentCyan
                        }
                    )
                }
            }
        }

        // Bottom: Oversized custom numeric keypad
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9")
            )
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { digit ->
                        KeypadKey(
                            label = digit,
                            onClick = {
                                if (input.length < 6) {
                                    isErrorState = false
                                    input += digit
                                    onMathKeypress()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Backspace key
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(62.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.bgSurface)
                        .clickable {
                            isErrorState = false
                            if (input.isNotEmpty()) {
                                input = input.dropLast(1)
                            }
                            onMathKeypress()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = "Backspace",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                KeypadKey(
                    label = "0",
                    onClick = {
                        if (input.length < 6) {
                            isErrorState = false
                            input += "0"
                            onMathKeypress()
                        }
                    },
                    modifier = Modifier.weight(1f)
                )

                // Submit key in accent_cyan
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(62.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.accentCyan)
                        .clickable {
                            if (input.isEmpty()) return@clickable
                            val outcome = onSubmitMath(input)
                            if (outcome == ActiveAlarmStateHolder.AnswerOutcome.WRONG) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                isErrorState = true
                                input = ""
                                scope.launch {
                                    for (delta in listOf(-24f, 24f, -16f, 16f, -8f, 0f)) {
                                        shakeOffset.animateTo(delta, tween(42))
                                    }
                                    delay(250)
                                    isErrorState = false
                                }
                            } else {
                                isErrorState = false
                                input = ""
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Submit answer",
                        tint = Color(0xFF0F1218),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun KeypadKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = WakeBoltThemeTokens.colors
    Box(
        modifier = modifier
            .height(62.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.bgSurface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )
    }
}
