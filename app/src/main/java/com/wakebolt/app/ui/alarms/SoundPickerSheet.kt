package com.wakebolt.app.ui.alarms

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wakebolt.app.data.audio.BuiltInSoundCatalog
import com.wakebolt.app.domain.model.CustomSound
import com.wakebolt.app.domain.model.LoudnessBoost
import com.wakebolt.app.domain.model.SoundCategory
import com.wakebolt.app.domain.model.SoundSourceType
import com.wakebolt.app.ui.components.AudioWaveformIcon
import com.wakebolt.app.ui.theme.WakeBoltThemeTokens
import com.wakebolt.app.ui.theme.WakeBoltTypography

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundPickerSheet(
    selectedSoundId: String,
    selectedSourceType: SoundSourceType,
    customSounds: List<CustomSound>,
    playingSoundId: String?,
    loudnessBoost: LoudnessBoost,
    onSelectBuiltIn: (id: String, title: String) -> Unit,
    onSelectCustom: (CustomSound) -> Unit,
    onTogglePreview: (soundId: String, sourceType: SoundSourceType, filePath: String?) -> Unit,
    onImportAudio: (Uri) -> Unit,
    onDeleteCustomSound: (CustomSound) -> Unit,
    onStopPreview: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = WakeBoltThemeTokens.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember {
        mutableIntStateOf(if (selectedSourceType == SoundSourceType.CUSTOM) 1 else 0)
    }
    var selectedCategory by remember { mutableStateOf(SoundCategory.ALL) }

    val openAudioLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportAudio(uri)
        }
    }

    DisposableEffect(Unit) {
        onDispose { onStopPreview() }
    }

    ModalBottomSheet(
        onDismissRequest = {
            onStopPreview()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = colors.bgSurface,
        scrimColor = colors.overlayScrim
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 420.dp, max = 640.dp)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Sound",
                style = WakeBoltTypography.sectionTitle,
                color = colors.textPrimary,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            // Underlined Top Tabs: Built-in | My Music
            Row(modifier = Modifier.fillMaxWidth()) {
                SoundTabItem(
                    label = "Built-in",
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    modifier = Modifier.weight(1f)
                )
                SoundTabItem(
                    label = "My Music",
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = colors.hairlineDivider)
            Spacer(Modifier.height(14.dp))

            if (activeTab == 0) {
                // Built-in Category Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SoundCategory.entries.forEach { category ->
                        val isSelected = selectedCategory == category
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) colors.accentDarkPill else colors.bgSurfaceVariant
                                )
                                .clickable { selectedCategory = category }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = category.label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) colors.accentDarkPillText else colors.textSecondary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                val tracks = remember(selectedCategory) {
                    if (selectedCategory == SoundCategory.ALL) {
                        BuiltInSoundCatalog.tracks
                    } else {
                        BuiltInSoundCatalog.tracks.filter { it.category == selectedCategory }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(tracks, key = { it.id }) { track ->
                        val isSelected =
                            selectedSourceType == SoundSourceType.BUILTIN && selectedSoundId == track.id
                        val isPreviewing = playingSoundId == track.id
                        SoundTrackRow(
                            title = track.title,
                            subtitle = "${track.category.label} · ${track.durationLabel}",
                            selected = isSelected,
                            isPreviewing = isPreviewing,
                            onSelect = {
                                onSelectBuiltIn(track.id, track.title)
                                onTogglePreview(track.id, SoundSourceType.BUILTIN, null)
                            },
                            onTogglePreview = {
                                onTogglePreview(track.id, SoundSourceType.BUILTIN, null)
                            }
                        )
                    }
                }
            } else {
                // My Music Tab
                Button(
                    onClick = {
                        openAudioLauncher.launch(
                            arrayOf("audio/*", "application/ogg")
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentCoral,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Add Music from Device",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (customSounds.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "No custom tracks added yet",
                                style = WakeBoltTypography.bodyItem,
                                color = colors.textSecondary
                            )
                            Text(
                                text = "Selected files are copied locally so alarms never fail.",
                                fontSize = 12.sp,
                                color = colors.textMuted,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(customSounds, key = { it.id }) { track ->
                            val isSelected =
                                selectedSourceType == SoundSourceType.CUSTOM && selectedSoundId == track.id
                            val isPreviewing = playingSoundId == track.id
                            SoundTrackRow(
                                title = track.title,
                                subtitle = "Local copy · ${track.durationLabel}",
                                selected = isSelected,
                                isPreviewing = isPreviewing,
                                onSelect = {
                                    onSelectCustom(track)
                                    onTogglePreview(track.id, SoundSourceType.CUSTOM, track.filePath)
                                },
                                onTogglePreview = {
                                    onTogglePreview(track.id, SoundSourceType.CUSTOM, track.filePath)
                                },
                                trailingAction = {
                                    IconButton(onClick = { onDeleteCustomSound(track) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete custom sound",
                                            tint = colors.textSecondary
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SoundTabItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = WakeBoltThemeTokens.colors
    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) colors.textPrimary else colors.textSecondary,
            modifier = Modifier.padding(vertical = 10.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (selected) colors.accentCyan else Color.Transparent)
        )
    }
}

@Composable
private fun SoundTrackRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    isPreviewing: Boolean,
    onSelect: () -> Unit,
    onTogglePreview: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val colors = WakeBoltThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.bgSurfaceVariant.copy(alpha = 0.65f) else Color.Transparent)
            .clickable(onClick = onSelect)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onSelect,
            colors = RadioButtonDefaults.colors(
                selectedColor = colors.accentCyan,
                unselectedColor = colors.textMuted
            )
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = WakeBoltTypography.bodyItem,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = colors.textSecondary
            )
        }
        IconButton(onClick = onTogglePreview) {
            AudioWaveformIcon(
                isPlaying = isPreviewing,
                tint = colors.accentCyan
            )
        }
        if (trailingAction != null) {
            trailingAction()
        }
    }
}
