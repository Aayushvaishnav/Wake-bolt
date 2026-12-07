package com.wakebolt.app.ui.alarms

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wakebolt.app.domain.alarm.AlarmScheduleCalculator
import com.wakebolt.app.domain.model.Alarm
import com.wakebolt.app.domain.model.MissionType
import com.wakebolt.app.ui.components.AudioWaveformIcon
import com.wakebolt.app.ui.components.WakeBoltSwitch
import com.wakebolt.app.ui.theme.WakeBoltThemeTokens
import com.wakebolt.app.ui.theme.WakeBoltTypography
import com.wakebolt.app.util.ReliabilityHelper
import com.wakebolt.app.util.ReliabilityStatus

private val WEEKDAY_LABELS = listOf("S", "M", "T", "W", "T", "F", "S")

@Composable
fun AlarmListScreen(
    viewModel: AlarmListViewModel,
    contentPadding: PaddingValues,
    onEditAlarm: (Alarm) -> Unit
) {
    val context = LocalContext.current
    val colors = WakeBoltThemeTokens.colors
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val reliability by viewModel.reliabilityStatus.collectAsStateWithLifecycle()
    val playingSoundId by viewModel.playingSoundId.collectAsStateWithLifecycle()

    var headerMenuExpanded by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgCanvas),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 14.dp,
            bottom = contentPadding.calculateBottomPadding() + 92.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header: Next alarm badge + countdown + overflow menu
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.accentCyan.copy(alpha = 0.14f))
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "Next alarm",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.accentCyan
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    val countdownText = uiState.nextTriggerMillis?.let {
                        AlarmScheduleCalculator.formatCountdown(it)
                    } ?: "No active alarms"
                    Text(
                        text = countdownText,
                        style = WakeBoltTypography.nextAlarmHeader.copy(fontSize = 24.sp),
                        color = if (uiState.nextTriggerMillis != null) colors.textPrimary else colors.textSecondary
                    )
                }

                Box {
                    IconButton(onClick = { headerMenuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "Alarm list options",
                            tint = colors.textPrimary
                        )
                    }
                    DropdownMenu(
                        expanded = headerMenuExpanded,
                        onDismissRequest = { headerMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Quick Test Ring") },
                            onClick = {
                                headerMenuExpanded = false
                                viewModel.triggerQuickTestAlarm()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (uiState.sortByNextRing) "Sort by time of day"
                                    else "Sort by next ring"
                                )
                            },
                            onClick = {
                                headerMenuExpanded = false
                                viewModel.toggleSortMode()
                            }
                        )
                    }
                }
            }
        }

        // Permission Onboarding Banner if any critical/recommended permission is missing
        if (!reliability.allRecommendedGranted && !settings.onboardingDismissed) {
            item {
                ReliabilityOnboardingCard(
                    status = reliability,
                    onFixClick = {
                        when {
                            !reliability.notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            !reliability.exactAlarmGranted ->
                                ReliabilityHelper.openExactAlarmSettings(context)
                            !reliability.fullScreenIntentGranted ->
                                ReliabilityHelper.openFullScreenIntentSettings(context)
                            !reliability.batteryOptimizationIgnored ->
                                ReliabilityHelper.requestIgnoreBatteryOptimization(context)
                        }
                    },
                    onDismiss = viewModel::dismissOnboardingBanner
                )
            }
        }

        if (uiState.alarms.isEmpty()) {
            item {
                EmptyAlarmsPlaceholder()
            }
        } else {
            items(uiState.alarms, key = { it.id }) { alarm ->
                AlarmCard(
                    alarm = alarm,
                    isPreviewing = playingSoundId == alarm.soundId,
                    onCardClick = { onEditAlarm(alarm) },
                    onToggleEnabled = { enabled -> viewModel.toggleAlarm(alarm.id, enabled) },
                    onDuplicate = { viewModel.duplicateAlarm(alarm) },
                    onPreviewSound = { viewModel.toggleAlarmPreview(alarm) },
                    onTestRing = { viewModel.triggerTestAlarm(alarm) },
                    onDelete = { viewModel.deleteAlarm(alarm.id) }
                )
            }
        }
    }
}

@Composable
private fun AlarmCard(
    alarm: Alarm,
    isPreviewing: Boolean,
    onCardClick: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onDuplicate: () -> Unit,
    onPreviewSound: () -> Unit,
    onTestRing: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = WakeBoltThemeTokens.colors
    var menuExpanded by remember { mutableStateOf(false) }
    val (timeText, periodText) = AlarmScheduleCalculator.formatTime12Hour(alarm.hour24, alarm.minute)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.bgSurface,
        shadowElevation = if (colors.isDark) 0.dp else 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onCardClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            // Top-left: Weekday row or One-time/Snoozed badge
            if (alarm.isSnoozed) {
                Text(
                    text = "SNOOZED",
                    style = WakeBoltTypography.microWeekday,
                    color = colors.accentCoral
                )
            } else if (alarm.repeatDaysMask == 0) {
                Text(
                    text = "ONE-TIME",
                    style = WakeBoltTypography.microWeekday,
                    color = if (alarm.isEnabled) colors.accentCyan else colors.textMuted
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WEEKDAY_LABELS.forEachIndexed { idx, letter ->
                        val active = alarm.isDaySelected(idx)
                        Text(
                            text = letter,
                            style = WakeBoltTypography.microWeekday,
                            color = when {
                                active && alarm.isEnabled -> colors.accentCyan
                                active -> colors.textSecondary
                                else -> colors.textMuted
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Middle row: Large time + AM/PM + optional label on left, oversized switch on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = timeText,
                            style = WakeBoltTypography.alarmCardTime,
                            color = if (alarm.isEnabled) colors.textPrimary else colors.textSecondary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = periodText,
                            style = WakeBoltTypography.alarmCardPeriod,
                            color = if (alarm.isEnabled) colors.textPrimary else colors.textSecondary,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                    if (alarm.label.isNotBlank()) {
                        Text(
                            text = alarm.label,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                WakeBoltSwitch(
                    checked = alarm.isEnabled,
                    onCheckedChange = onToggleEnabled
                )
            }

            Spacer(Modifier.height(12.dp))

            // Bottom row: Mode badge + sound name on left, 3-dot overflow menu on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isMath = alarm.missionType == MissionType.MATH
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isMath) colors.accentCyan.copy(alpha = 0.14f)
                                else colors.bgSurfaceVariant
                            )
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isMath) Icons.Rounded.Calculate else Icons.Rounded.NotificationsNone,
                            contentDescription = null,
                            tint = if (isMath) colors.accentCyan else colors.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isMath) {
                                "Math · ${alarm.mathDifficulty.label} · ${alarm.mathProblemCount}"
                            } else {
                                "Normal"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isMath) colors.accentCyan else colors.textSecondary
                        )
                    }

                    Text(
                        text = alarm.soundTitle,
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    if (isPreviewing) {
                        AudioWaveformIcon(isPlaying = true, tint = colors.accentCyan)
                    }
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More alarm options",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (isPreviewing) "Stop Preview" else "Preview Sound") },
                            onClick = {
                                menuExpanded = false
                                onPreviewSound()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Test Ring Now") },
                            onClick = {
                                menuExpanded = false
                                onTestRing()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate") },
                            onClick = {
                                menuExpanded = false
                                onDuplicate()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = colors.accentCoral) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReliabilityOnboardingCard(
    status: ReliabilityStatus,
    onFixClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = WakeBoltThemeTokens.colors
    val nextActionLabel = when {
        !status.notificationsGranted -> "Allow Notifications"
        !status.exactAlarmGranted -> "Allow Exact Alarms"
        !status.fullScreenIntentGranted -> "Allow Lock Screen Display"
        else -> "Disable Battery Limits"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.accentCoral.copy(alpha = 0.11f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colors.accentCoral),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Never miss an alarm (${status.missingCount} setup step${if (status.missingCount > 1) "s" else ""})",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = "Grant lock-screen & battery permissions so alarms always ring.",
                    fontSize = 12.sp,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = nextActionLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.accentCoral,
                    modifier = Modifier.clickable(onClick = onFixClick)
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss setup card",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyAlarmsPlaceholder() {
    val colors = WakeBoltThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 64.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(colors.bgSurfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Alarm,
                contentDescription = null,
                tint = colors.accentCyan,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "No alarms scheduled",
            style = WakeBoltTypography.sectionTitle,
            color = colors.textPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Tap + to create a normal alarm or a Math wake-up mission with loud music.",
            fontSize = 14.sp,
            color = colors.textSecondary
        )
    }
}
