package com.wakebolt.app.ui.alarms

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wakebolt.app.domain.model.Alarm
import com.wakebolt.app.domain.model.CustomSound
import com.wakebolt.app.domain.model.FadeInDuration
import com.wakebolt.app.domain.model.LoudnessBoost
import com.wakebolt.app.domain.model.MathDifficulty
import com.wakebolt.app.domain.model.MissionType
import com.wakebolt.app.domain.model.SoundSourceType
import com.wakebolt.app.ui.components.WakeBoltSwitch
import com.wakebolt.app.ui.theme.WakeBoltThemeTokens
import com.wakebolt.app.ui.theme.WakeBoltTypography
import kotlin.math.roundToInt

private val DAY_LETTERS = listOf("S", "M", "T", "W", "T", "F", "S")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateEditAlarmSheet(
    initialAlarm: Alarm,
    isEditing: Boolean,
    customSounds: List<CustomSound>,
    playingSoundId: String?,
    onTogglePreview: (soundId: String, sourceType: SoundSourceType, filePath: String?, boost: LoudnessBoost) -> Unit,
    onStopPreview: () -> Unit,
    onImportCustomAudio: (android.net.Uri, (CustomSound) -> Unit) -> Unit,
    onDeleteCustomSound: (CustomSound) -> Unit,
    onSave: (Alarm) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = WakeBoltThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember(initialAlarm) { mutableStateOf(initialAlarm) }
    var showSoundPicker by remember { mutableStateOf(false) }

    val initialHour12 = remember(initialAlarm.hour24) {
        when {
            initialAlarm.hour24 == 0 -> 12
            initialAlarm.hour24 > 12 -> initialAlarm.hour24 - 12
            else -> initialAlarm.hour24
        }
    }
    var hour12 by remember(initialAlarm) { mutableStateOf(initialHour12) }
    var minute by remember(initialAlarm) { mutableStateOf(initialAlarm.minute) }
    var isPm by remember(initialAlarm) { mutableStateOf(initialAlarm.hour24 >= 12) }

    fun toHour24(h12: Int, pm: Boolean): Int = when {
        pm && h12 == 12 -> 12
        pm -> h12 + 12
        h12 == 12 -> 0
        else -> h12
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.bgCanvas,
        scrimColor = colors.overlayScrim
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        ) {
            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = colors.textSecondary, fontWeight = FontWeight.Medium)
                }
                Text(
                    text = if (isEditing) "Edit Alarm" else "New Alarm",
                    style = WakeBoltTypography.sectionTitle,
                    color = colors.textPrimary
                )
                Button(
                    onClick = {
                        onSave(
                            draft.copy(
                                hour24 = toHour24(hour12, isPm),
                                minute = minute,
                                isEnabled = true
                            )
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentCoral,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Tactile Scroll Wheel Time Picker
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.bgSurface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WheelPicker(
                            items = (1..12).toList(),
                            selectedItem = hour12,
                            format = { "%d".format(it) },
                            onItemSelected = { hour12 = it },
                            modifier = Modifier.width(82.dp)
                        )
                        Text(
                            text = ":",
                            style = WakeBoltTypography.alarmCardTime,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        WheelPicker(
                            items = (0..59).toList(),
                            selectedItem = minute,
                            format = { "%02d".format(it) },
                            onItemSelected = { minute = it },
                            modifier = Modifier.width(82.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        WheelPicker(
                            items = listOf(false, true),
                            selectedItem = isPm,
                            format = { if (it) "PM" else "AM" },
                            onItemSelected = { isPm = it },
                            modifier = Modifier.width(74.dp)
                        )
                    }
                }

                // 2. Repeat Days & Label
                EditorSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Repeat",
                            style = WakeBoltTypography.bodyItem,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (draft.repeatDaysMask == 0) "One-time" else "Recurring",
                            fontSize = 12.sp,
                            color = colors.accentCyan,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        DAY_LETTERS.forEachIndexed { idx, letter ->
                            val selected = draft.isDaySelected(idx)
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) colors.accentCyan else colors.bgSurfaceVariant
                                    )
                                    .clickable {
                                        draft = draft.copy(
                                            repeatDaysMask = draft.repeatDaysMask xor (1 shl idx)
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = letter,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (selected) Color.White else colors.textSecondary
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickPresetChip(
                            label = "Weekdays",
                            selected = draft.repeatDaysMask == Alarm.WEEKDAYS_MASK,
                            onClick = {
                                draft = draft.copy(
                                    repeatDaysMask = if (draft.repeatDaysMask == Alarm.WEEKDAYS_MASK) 0 else Alarm.WEEKDAYS_MASK
                                )
                            }
                        )
                        QuickPresetChip(
                            label = "Weekends",
                            selected = draft.repeatDaysMask == Alarm.WEEKENDS_MASK,
                            onClick = {
                                draft = draft.copy(
                                    repeatDaysMask = if (draft.repeatDaysMask == Alarm.WEEKENDS_MASK) 0 else Alarm.WEEKENDS_MASK
                                )
                            }
                        )
                        QuickPresetChip(
                            label = "Every day",
                            selected = draft.repeatDaysMask == Alarm.EVERYDAY_MASK,
                            onClick = {
                                draft = draft.copy(
                                    repeatDaysMask = if (draft.repeatDaysMask == Alarm.EVERYDAY_MASK) 0 else Alarm.EVERYDAY_MASK
                                )
                            }
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = draft.label,
                        onValueChange = { draft = draft.copy(label = it) },
                        label = { Text("Label (optional)") },
                        placeholder = { Text("Wake Up, Gym, Morning Class...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accentCyan,
                            unfocusedBorderColor = colors.hairlineDivider,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        )
                    )
                }

                // 3. Dismiss Mode: Normal vs Math Mission
                EditorSectionCard {
                    Text(
                        text = "Dismiss Mode",
                        style = WakeBoltTypography.bodyItem,
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.bgSurfaceVariant)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SegmentedTab(
                            label = "Normal",
                            selected = draft.missionType == MissionType.NONE,
                            onClick = { draft = draft.copy(missionType = MissionType.NONE) },
                            modifier = Modifier.weight(1f)
                        )
                        SegmentedTab(
                            label = "Math Mission",
                            selected = draft.missionType == MissionType.MATH,
                            onClick = { draft = draft.copy(missionType = MissionType.MATH) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    AnimatedVisibility(visible = draft.missionType == MissionType.MATH) {
                        Column(modifier = Modifier.padding(top = 14.dp)) {
                            Text(
                                text = "Difficulty",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textSecondary
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MathDifficulty.entries.forEach { diff ->
                                    QuickPresetChip(
                                        label = diff.label,
                                        selected = draft.mathDifficulty == diff,
                                        onClick = { draft = draft.copy(mathDifficulty = diff) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.bgSurfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = draft.mathDifficulty.description,
                                        fontSize = 12.sp,
                                        color = colors.textSecondary
                                    )
                                    Text(
                                        text = draft.mathDifficulty.sampleExpression,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Problems to solve",
                                    style = WakeBoltTypography.bodyItem,
                                    color = colors.textPrimary
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            draft = draft.copy(
                                                mathProblemCount = (draft.mathProblemCount - 1).coerceAtLeast(1)
                                            )
                                        },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(colors.bgSurfaceVariant)
                                    ) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease", tint = colors.textPrimary)
                                    }
                                    Text(
                                        text = "${draft.mathProblemCount}",
                                        style = WakeBoltTypography.sectionTitle,
                                        color = colors.textPrimary,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                    IconButton(
                                        onClick = {
                                            draft = draft.copy(
                                                mathProblemCount = (draft.mathProblemCount + 1).coerceAtMost(10)
                                            )
                                        },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(colors.bgSurfaceVariant)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Increase", tint = colors.textPrimary)
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Mute briefly while solving",
                                        style = WakeBoltTypography.bodyItem,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = "Ducks audio for 8s while typing answers",
                                        fontSize = 12.sp,
                                        color = colors.textSecondary
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                WakeBoltSwitch(
                                    checked = draft.muteWhileSolving,
                                    onCheckedChange = { draft = draft.copy(muteWhileSolving = it) }
                                )
                            }
                        }
                    }
                }

                // 4. Sound & Loudness Engine
                EditorSectionCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showSoundPicker = true }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.accentCyan.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = colors.accentCyan
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Alarm Sound",
                                fontSize = 12.sp,
                                color = colors.textSecondary
                            )
                            Text(
                                text = draft.soundTitle,
                                style = WakeBoltTypography.bodyItem,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Choose sound",
                            tint = colors.textSecondary
                        )
                    }

                    HorizontalDivider(color = colors.hairlineDivider, modifier = Modifier.padding(vertical = 12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Alarm Volume", style = WakeBoltTypography.bodyItem, color = colors.textPrimary)
                        Text(
                            text = "${draft.volumePercent}%",
                            fontWeight = FontWeight.Bold,
                            color = colors.accentCyan
                        )
                    }
                    Slider(
                        value = draft.volumePercent.toFloat(),
                        onValueChange = { draft = draft.copy(volumePercent = it.roundToInt()) },
                        valueRange = 10f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.accentCyan,
                            activeTrackColor = colors.accentCyan,
                            inactiveTrackColor = colors.bgSurfaceVariant
                        )
                    )

                    Text("Loudness Boost", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LoudnessBoost.entries.forEach { boost ->
                            QuickPresetChip(
                                label = boost.label,
                                selected = draft.loudnessBoost == boost,
                                onClick = { draft = draft.copy(loudnessBoost = boost) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text("Gradual Fade-In", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FadeInDuration.entries.forEach { fade ->
                            QuickPresetChip(
                                label = if (fade == FadeInDuration.INSTANT) "Instant" else fade.label,
                                selected = draft.fadeInSeconds == fade.seconds,
                                onClick = { draft = draft.copy(fadeInSeconds = fade.seconds) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    HorizontalDivider(color = colors.hairlineDivider, modifier = Modifier.padding(vertical = 12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Vibration", style = WakeBoltTypography.bodyItem, color = colors.textPrimary)
                        WakeBoltSwitch(
                            checked = draft.vibrateEnabled,
                            onCheckedChange = { draft = draft.copy(vibrateEnabled = it) }
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Volume Lock", style = WakeBoltTypography.bodyItem, color = colors.textPrimary)
                            Text(
                                text = "Prevent lowering volume while ringing",
                                fontSize = 12.sp,
                                color = colors.textSecondary
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        WakeBoltSwitch(
                            checked = draft.volumeLockEnabled,
                            onCheckedChange = { draft = draft.copy(volumeLockEnabled = it) }
                        )
                    }
                }

                // 5. Snooze Settings
                EditorSectionCard {
                    Text("Snooze Duration", style = WakeBoltTypography.bodyItem, color = colors.textPrimary)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(5, 10, 15).forEach { mins ->
                            QuickPresetChip(
                                label = "$mins min",
                                selected = draft.snoozeDurationMinutes == mins,
                                onClick = { draft = draft.copy(snoozeDurationMinutes = mins) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Max Snoozes", style = WakeBoltTypography.bodyItem, color = colors.textPrimary)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            0 to "Off",
                            1 to "1",
                            3 to "3",
                            5 to "5",
                            -1 to "∞"
                        ).forEach { (count, label) ->
                            QuickPresetChip(
                                label = label,
                                selected = draft.maxSnoozeCount == count,
                                onClick = { draft = draft.copy(maxSnoozeCount = count) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showSoundPicker) {
        SoundPickerSheet(
            selectedSoundId = draft.soundId,
            selectedSourceType = draft.soundSourceType,
            customSounds = customSounds,
            playingSoundId = playingSoundId,
            loudnessBoost = draft.loudnessBoost,
            onSelectBuiltIn = { id, title ->
                draft = draft.copy(
                    soundSourceType = SoundSourceType.BUILTIN,
                    soundId = id,
                    soundTitle = title,
                    soundFilePath = null
                )
            },
            onSelectCustom = { custom ->
                draft = draft.copy(
                    soundSourceType = SoundSourceType.CUSTOM,
                    soundId = custom.id,
                    soundTitle = custom.title,
                    soundFilePath = custom.filePath
                )
            },
            onTogglePreview = { soundId, sourceType, path ->
                onTogglePreview(soundId, sourceType, path, draft.loudnessBoost)
            },
            onImportAudio = { uri ->
                onImportCustomAudio(uri) { imported ->
                    draft = draft.copy(
                        soundSourceType = SoundSourceType.CUSTOM,
                        soundId = imported.id,
                        soundTitle = imported.title,
                        soundFilePath = imported.filePath
                    )
                }
            },
            onDeleteCustomSound = onDeleteCustomSound,
            onStopPreview = onStopPreview,
            onDismiss = { showSoundPicker = false }
        )
    }
}

@Composable
private fun <T> WheelPicker(
    items: List<T>,
    selectedItem: T,
    format: (T) -> String,
    onItemSelected: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = WakeBoltThemeTokens.colors
    val haptic = LocalHapticFeedback.current
    val initialIndex = items.indexOf(selectedItem).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    val centerIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
            layoutInfo.visibleItemsInfo.minByOrNull { item ->
                kotlin.math.abs((item.offset + item.size / 2) - viewportCenter)
            }?.index ?: initialIndex
        }
    }

    LaunchedEffect(centerIndex) {
        val picked = items.getOrNull(centerIndex)
        if (picked != null && picked != selectedItem) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onItemSelected(picked)
        }
    }

    Box(
        modifier = modifier.height(144.dp),
        contentAlignment = Alignment.Center
    ) {
        // Subtle center highlight band
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.bgSurfaceVariant.copy(alpha = 0.7f))
        )

        LazyColumn(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            items(items.size) { index ->
                val item = items[index]
                val isCenter = index == centerIndex
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = format(item),
                        style = WakeBoltTypography.alarmCardTime.copy(
                            fontSize = if (isCenter) 30.sp else 21.sp,
                            fontWeight = if (isCenter) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isCenter) colors.textPrimary else colors.textMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorSectionCard(
    content: @Composable () -> Unit
) {
    val colors = WakeBoltThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.bgSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun QuickPresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = WakeBoltThemeTokens.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.accentDarkPill else colors.bgSurfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) colors.accentDarkPillText else colors.textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun SegmentedTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = WakeBoltThemeTokens.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.bgSurface else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) colors.textPrimary else colors.textSecondary
        )
    }
}
