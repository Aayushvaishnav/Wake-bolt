package com.wakebolt.app.ui.settings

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wakebolt.app.domain.model.FadeInDuration
import com.wakebolt.app.domain.model.LoudnessBoost
import com.wakebolt.app.domain.model.ThemeMode
import com.wakebolt.app.ui.components.WakeBoltSwitch
import com.wakebolt.app.ui.theme.WakeBoltThemeTokens
import com.wakebolt.app.ui.theme.WakeBoltTypography
import com.wakebolt.app.util.ReliabilityHelper

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    val colors = WakeBoltThemeTokens.colors
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val status by viewModel.reliabilityStatus.collectAsStateWithLifecycle()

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

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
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
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Settings",
                style = WakeBoltTypography.nextAlarmHeader.copy(fontSize = 26.sp),
                color = colors.textPrimary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }

        // Section 1: Reliability Checklist
        item {
            SettingsCard(title = "Alarm Reliability Checklist", subtitle = "Guarantees alarms fire through Doze & lock screen") {
                ChecklistRow(
                    icon = Icons.Rounded.Schedule,
                    title = "Exact Alarms",
                    subtitle = if (status.exactAlarmGranted) "Granted · High-priority AlarmClock API" else "Required so alarms wake CPU on time",
                    granted = status.exactAlarmGranted,
                    onClick = { ReliabilityHelper.openExactAlarmSettings(context) }
                )
                HorizontalDivider(color = colors.hairlineDivider)
                ChecklistRow(
                    icon = Icons.Rounded.PhonelinkLock,
                    title = "Full-Screen Lock Overlay",
                    subtitle = if (status.fullScreenIntentGranted) "Granted · Shows directly over lock screen" else "Tap to allow full-screen alarm display",
                    granted = status.fullScreenIntentGranted,
                    onClick = { ReliabilityHelper.openFullScreenIntentSettings(context) }
                )
                HorizontalDivider(color = colors.hairlineDivider)
                ChecklistRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Alarm Notifications",
                    subtitle = if (status.notificationsGranted) "Granted" else "Required for foreground alarm service",
                    granted = status.notificationsGranted,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            ReliabilityHelper.openNotificationSettings(context)
                        }
                    }
                )
                HorizontalDivider(color = colors.hairlineDivider)
                ChecklistRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    title = "Unrestricted Battery",
                    subtitle = if (status.batteryOptimizationIgnored) "Battery optimization ignored" else "Recommended on Samsung, Xiaomi, OnePlus & Pixel",
                    granted = status.batteryOptimizationIgnored,
                    onClick = { ReliabilityHelper.requestIgnoreBatteryOptimization(context) }
                )
            }
        }

        // Section 2: OEM Battery Saver Tips
        item {
            SettingsCard(
                title = "OEM Battery Saver Guide",
                subtitle = "Extra protection against aggressive background killing"
            ) {
                OemGuideRow("Samsung (One UI)", "App Info → Battery → Unrestricted") {
                    ReliabilityHelper.openAppDetails(context)
                }
                HorizontalDivider(color = colors.hairlineDivider)
                OemGuideRow("Xiaomi / Redmi (MIUI / HyperOS)", "Enable Autostart + Battery Saver → No restrictions") {
                    ReliabilityHelper.openAppDetails(context)
                }
                HorizontalDivider(color = colors.hairlineDivider)
                OemGuideRow("OnePlus / Oppo / Realme", "Battery usage → Allow background activity & auto-launch") {
                    ReliabilityHelper.openAppDetails(context)
                }
                HorizontalDivider(color = colors.hairlineDivider)
                OemGuideRow("Google Pixel", "App Battery Usage → Allow background usage → Unrestricted") {
                    ReliabilityHelper.openAppDetails(context)
                }
            }
        }

        // Section 3: Audio & Protection Defaults
        item {
            SettingsCard(
                title = "New Alarm Defaults",
                subtitle = "Applied automatically when creating a new alarm"
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = colors.accentCyan
                        )
                        Column {
                            Text(
                                text = "Volume Lock",
                                style = WakeBoltTypography.bodyItem,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Block hardware volume buttons while ringing",
                                fontSize = 12.sp,
                                color = colors.textSecondary
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    WakeBoltSwitch(
                        checked = settings.defaultVolumeLock,
                        onCheckedChange = viewModel::setDefaultVolumeLock
                    )
                }

                HorizontalDivider(color = colors.hairlineDivider)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = colors.accentCyan
                        )
                        Column {
                            Text(
                                text = "Brief Mute While Solving Math",
                                style = WakeBoltTypography.bodyItem,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Ducks loud audio for 8s on each keypress",
                                fontSize = 12.sp,
                                color = colors.textSecondary
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    WakeBoltSwitch(
                        checked = settings.defaultMuteWhileSolving,
                        onCheckedChange = viewModel::setDefaultMuteWhileSolving
                    )
                }

                HorizontalDivider(color = colors.hairlineDivider)

                Column(modifier = Modifier.padding(vertical = 10.dp)) {
                    Text(
                        text = "Default Loudness Boost",
                        style = WakeBoltTypography.bodyItem,
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LoudnessBoost.entries.forEach { boost ->
                            SettingsOptionPill(
                                label = boost.label,
                                selected = settings.defaultLoudnessBoost == boost,
                                onClick = { viewModel.setDefaultLoudnessBoost(boost) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.hairlineDivider)

                Column(modifier = Modifier.padding(vertical = 10.dp)) {
                    Text(
                        text = "Default Gradual Fade-In",
                        style = WakeBoltTypography.bodyItem,
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FadeInDuration.entries.forEach { fade ->
                            SettingsOptionPill(
                                label = if (fade == FadeInDuration.INSTANT) "Instant" else fade.label,
                                selected = settings.defaultFadeInSeconds == fade.seconds,
                                onClick = { viewModel.setDefaultFadeInSeconds(fade.seconds) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Section 4: Appearance
        item {
            SettingsCard(
                title = "Appearance",
                subtitle = "High-contrast Light default or AMOLED Dark mode"
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        SettingsOptionPill(
                            label = mode.label,
                            selected = settings.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    val colors = WakeBoltThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.bgSurface,
        shadowElevation = if (colors.isDark) 0.dp else 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Text(
                text = title,
                style = WakeBoltTypography.sectionTitle,
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
            )
            content()
        }
    }
}

@Composable
private fun ChecklistRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    val colors = WakeBoltThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(
                    if (granted) colors.accentCyan.copy(alpha = 0.14f)
                    else colors.accentCoral.copy(alpha = 0.14f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) colors.accentCyan else colors.accentCoral,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = WakeBoltTypography.bodyItem,
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = colors.textSecondary
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = if (granted) "Granted" else "Action needed",
            tint = if (granted) colors.accentCyan else colors.accentCoral,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun OemGuideRow(
    brand: String,
    instruction: String,
    onOpenSettings: () -> Unit
) {
    val colors = WakeBoltThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenSettings)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = brand,
                style = WakeBoltTypography.bodyItem,
                color = colors.textPrimary
            )
            Text(
                text = instruction,
                fontSize = 12.sp,
                color = colors.textSecondary
            )
        }
        Text(
            text = "Open",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.accentCyan,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

@Composable
private fun SettingsOptionPill(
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
            .padding(vertical = 10.dp, horizontal = 6.dp),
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
