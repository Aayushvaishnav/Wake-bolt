package com.wakebolt.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wakebolt.app.domain.model.Alarm
import com.wakebolt.app.ui.alarms.AlarmListScreen
import com.wakebolt.app.ui.alarms.AlarmListViewModel
import com.wakebolt.app.ui.alarms.CreateEditAlarmSheet
import com.wakebolt.app.ui.settings.SettingsScreen
import com.wakebolt.app.ui.settings.SettingsViewModel
import com.wakebolt.app.ui.theme.WakeBoltTheme
import com.wakebolt.app.ui.theme.WakeBoltThemeTokens
import com.wakebolt.app.ui.theme.WakeBoltTypography

@Composable
fun WakeBoltApp() {
    val alarmViewModel: AlarmListViewModel = hiltViewModel()
    val settingsViewModel: SettingsViewModel = hiltViewModel()
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

    WakeBoltTheme(themeMode = settings.themeMode) {
        val colors = WakeBoltThemeTokens.colors
        val uiState by alarmViewModel.uiState.collectAsStateWithLifecycle()
        val playingSoundId by alarmViewModel.playingSoundId.collectAsStateWithLifecycle()
        val statusMessage by alarmViewModel.statusMessage.collectAsStateWithLifecycle()

        var selectedTab by remember { mutableIntStateOf(0) }
        var editingAlarm by remember { mutableStateOf<Alarm?>(null) }
        var isEditingExisting by remember { mutableStateOf(false) }

        val snackbarHostState = remember { SnackbarHostState() }

        LaunchedEffect(statusMessage) {
            val msg = statusMessage ?: return@LaunchedEffect
            snackbarHostState.showSnackbar(msg)
            alarmViewModel.clearStatusMessage()
        }

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = colors.bgCanvas,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (selectedTab == 0) {
                    FloatingActionButton(
                        onClick = {
                            isEditingExisting = false
                            editingAlarm = alarmViewModel.newAlarmTemplate()
                        },
                        shape = CircleShape,
                        containerColor = colors.accentCoral,
                        contentColor = Color.White,
                        elevation = FloatingActionButtonDefaults.elevation(
                            defaultElevation = 6.dp,
                            pressedElevation = 10.dp
                        ),
                        modifier = Modifier
                            .size(56.dp)
                            .shadow(
                                elevation = 10.dp,
                                shape = CircleShape,
                                ambientColor = colors.accentCoral,
                                spotColor = colors.accentCoral
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Create Alarm",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            },
            bottomBar = {
                WakeBoltBottomBar(
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it }
                )
            }
        ) { innerPadding ->
            if (selectedTab == 0) {
                AlarmListScreen(
                    viewModel = alarmViewModel,
                    contentPadding = innerPadding,
                    onEditAlarm = { alarm ->
                        isEditingExisting = true
                        editingAlarm = alarm
                    }
                )
            } else {
                SettingsScreen(
                    viewModel = settingsViewModel,
                    contentPadding = innerPadding
                )
            }
        }

        val currentEditorAlarm = editingAlarm
        if (currentEditorAlarm != null) {
            CreateEditAlarmSheet(
                initialAlarm = currentEditorAlarm,
                isEditing = isEditingExisting,
                customSounds = uiState.customSounds,
                playingSoundId = playingSoundId,
                onTogglePreview = alarmViewModel::toggleSoundPreview,
                onStopPreview = alarmViewModel::stopPreview,
                onImportCustomAudio = alarmViewModel::importCustomAudio,
                onDeleteCustomSound = alarmViewModel::deleteCustomSound,
                onSave = { saved ->
                    alarmViewModel.stopPreview()
                    alarmViewModel.saveAlarm(saved)
                    editingAlarm = null
                },
                onDismiss = {
                    alarmViewModel.stopPreview()
                    editingAlarm = null
                }
            )
        }
    }
}

@Composable
private fun WakeBoltBottomBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val colors = WakeBoltThemeTokens.colors
    Surface(
        color = colors.bgSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = colors.hairlineDivider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavItem(
                    icon = Icons.Rounded.Alarm,
                    label = "Alarms",
                    selected = selectedTab == 0,
                    onClick = { onSelectTab(0) },
                    modifier = Modifier.weight(1f)
                )
                BottomNavItem(
                    icon = Icons.Rounded.Settings,
                    label = "Settings",
                    selected = selectedTab == 1,
                    onClick = { onSelectTab(1) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = WakeBoltThemeTokens.colors
    val tint = if (selected) colors.accentCyan else colors.textSecondary
    Box(
        modifier = modifier
            .height(64.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = label,
                style = WakeBoltTypography.bottomNavLabel,
                color = tint
            )
        }
    }
}
