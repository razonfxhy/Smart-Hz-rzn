package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BackgroundPermissionStatus
import com.example.DisplayMode
import com.example.InputDetectorSource
import com.example.R
import com.example.VariableHzConfig
import com.example.VariableHzController
import com.example.VariableHzPhase
import com.example.VariableHzRuntimeState
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassCardElevated
import com.example.ui.theme.GlassCardSubtle
import com.example.ui.theme.GlassCardSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun VariableHzCard(
    config: VariableHzConfig,
    runtime: VariableHzRuntimeState,
    permissions: BackgroundPermissionStatus,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectHighMode: (DisplayMode) -> Unit,
    onSelectLowMode: (DisplayMode) -> Unit,
    onTimeoutChange: (Long) -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    onRequestOverlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRunning = runtime.isRunning
    val activeAccent = when {
        !isRunning -> TextSecondary
        runtime.phase == VariableHzPhase.TOUCH_ACTIVE -> ElectricCyan
        runtime.phase == VariableHzPhase.IDLE_LOW -> EmeraldGlow
        else -> StatusWarning
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isRunning) GlassCardElevated else GlassCardSurface,
        border = BorderStroke(
            width = if (isRunning) 1.5.dp else 1.dp,
            color = if (isRunning) activeAccent else GlassBorder
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("variable_hz_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top toggle row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleEnabled(!isRunning) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isRunning) AmoledBlack else GlassCardElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = if (isRunning) activeAccent else TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.variable_hz_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        PhaseStatusPill(runtime = runtime, accent = activeAccent)
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.variable_hz_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Switch(
                    checked = isRunning,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = AmoledBlack,
                        checkedTrackColor = activeAccent,
                        checkedBorderColor = activeAccent,
                        uncheckedThumbColor = TextSecondary,
                        uncheckedTrackColor = GlassCardElevated,
                        uncheckedBorderColor = GlassBorder
                    ),
                    modifier = Modifier.testTag("switch_variable_hz")
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = GlassBorder
            )

            // Highest & Lowest Hz selectors + Timeout slider
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ModeRangeSelectorRow(
                    label = stringResource(R.string.variable_hz_high_label),
                    options = listOf(DisplayMode.HZ_60, DisplayMode.HZ_90, DisplayMode.HZ_120),
                    selected = config.highMode,
                    isOptionEnabled = { (it.hz ?: 0) > (config.lowMode.hz ?: 0) },
                    accent = ElectricCyan,
                    tagPrefix = "var_high",
                    onSelect = onSelectHighMode
                )

                ModeRangeSelectorRow(
                    label = stringResource(R.string.variable_hz_low_label),
                    options = listOf(DisplayMode.HZ_45, DisplayMode.HZ_60, DisplayMode.HZ_90),
                    selected = config.lowMode,
                    isOptionEnabled = { (it.hz ?: 0) < (config.highMode.hz ?: 0) },
                    accent = EmeraldGlow,
                    tagPrefix = "var_low",
                    onSelect = onSelectLowMode
                )

                // Idle timeout slider
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.variable_hz_timeout_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            letterSpacing = 1.0.sp
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = AmoledBlack,
                            border = BorderStroke(1.dp, GlassBorder)
                        ) {
                            Text(
                                text = String.format(
                                    Locale.US,
                                    stringResource(R.string.variable_hz_timeout_value),
                                    config.timeoutMs / 1000f
                                ),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ElectricCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Slider(
                        value = config.timeoutMs.toFloat(),
                        onValueChange = { raw ->
                            val snapped = (raw / 500f).roundToLong() * 500L
                            onTimeoutChange(
                                snapped.coerceIn(
                                    VariableHzController.MIN_TIMEOUT_MS,
                                    VariableHzController.MAX_TIMEOUT_MS
                                )
                            )
                        },
                        valueRange = VariableHzController.MIN_TIMEOUT_MS.toFloat()..VariableHzController.MAX_TIMEOUT_MS.toFloat(),
                        steps = 18,
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricCyan,
                            activeTrackColor = ElectricCyan,
                            inactiveTrackColor = GlassCardSubtle
                        ),
                        modifier = Modifier.testTag("var_timeout_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1000L to "1s", 2000L to "2s", 3000L to "3s", 5000L to "5s").forEach { (ms, label) ->
                            val active = config.timeoutMs == ms
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (active) AmoledBlack else GlassCardSubtle,
                                border = BorderStroke(
                                    1.dp,
                                    if (active) ElectricCyan else GlassBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onTimeoutChange(ms) }
                                    .testTag("var_timeout_chip_${label}")
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = if (active) ElectricCyan else TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Plain static input detector status line
                if (isRunning) {
                    val detectorText = when (runtime.detectorSource) {
                        InputDetectorSource.ROOT_GETEVENT -> stringResource(
                            R.string.variable_hz_detector_getevent,
                            runtime.detectorDetail.ifBlank { "touch" }
                        )
                        InputDetectorSource.OVERLAY_FALLBACK -> stringResource(
                            R.string.variable_hz_detector_overlay
                        )
                        InputDetectorSource.STANDBY -> stringResource(
                            R.string.variable_hz_detector_standby
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AmoledBlack,
                        border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(activeAccent)
                            )
                            Text(
                                text = detectorText,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                color = activeAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = GlassBorder
            )

            // Background Permissions checklist
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GlassCardSubtle)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.section_bg_permissions),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextTertiary,
                    letterSpacing = 1.1.sp
                )

                PermissionRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = stringResource(R.string.perm_notifications_title),
                    subtitle = stringResource(R.string.perm_notifications_desc),
                    granted = permissions.notificationsGranted,
                    testTag = "perm_notifications_button",
                    onRequest = onRequestNotifications
                )

                PermissionRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    title = stringResource(R.string.perm_battery_title),
                    subtitle = stringResource(R.string.perm_battery_desc),
                    granted = permissions.batteryUnrestricted,
                    testTag = "perm_battery_button",
                    onRequest = onRequestBatteryExemption
                )

                PermissionRow(
                    icon = Icons.Rounded.Layers,
                    title = stringResource(R.string.perm_overlay_title),
                    subtitle = stringResource(R.string.perm_overlay_desc),
                    granted = permissions.overlayGranted,
                    optional = true,
                    testTag = "perm_overlay_button",
                    onRequest = onRequestOverlay
                )
            }
        }
    }
}

@Composable
private fun PhaseStatusPill(
    runtime: VariableHzRuntimeState,
    accent: Color
) {
    val label = when {
        !runtime.isRunning -> stringResource(R.string.variable_hz_state_off)
        runtime.phase == VariableHzPhase.TOUCH_ACTIVE -> stringResource(
            R.string.variable_hz_state_touch,
            runtime.currentTargetMode?.hz ?: 120
        )
        runtime.phase == VariableHzPhase.IDLE_LOW -> stringResource(
            R.string.variable_hz_state_idle,
            runtime.currentTargetMode?.hz ?: 45
        )
        else -> stringResource(R.string.variable_hz_state_screen_off)
    }

    Surface(
        shape = RoundedCornerShape(4.dp),
        color = AmoledBlack,
        border = BorderStroke(1.dp, accent.copy(alpha = if (runtime.isRunning) 0.7f else 0.3f))
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ModeRangeSelectorRow(
    label: String,
    options: List<DisplayMode>,
    selected: DisplayMode,
    isOptionEnabled: (DisplayMode) -> Boolean,
    accent: Color,
    tagPrefix: String,
    onSelect: (DisplayMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            letterSpacing = 1.0.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { mode ->
                val isSelected = mode == selected
                val enabled = isOptionEnabled(mode)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        isSelected -> AmoledBlack
                        enabled -> GlassCardSubtle
                        else -> AmoledBlack
                    },
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) accent else GlassBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = enabled) { onSelect(mode) }
                        .testTag("${tagPrefix}_${mode.shortLabel}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = mode.shortLabel,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = when {
                                isSelected -> accent
                                enabled -> TextPrimary
                                else -> TextTertiary.copy(alpha = 0.4f)
                            }
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = stringResource(R.string.unit_hz),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = when {
                                isSelected -> accent
                                enabled -> TextSecondary
                                else -> TextTertiary.copy(alpha = 0.35f)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    testTag: String,
    onRequest: () -> Unit,
    optional: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = when {
                granted -> EmeraldGlow
                optional -> TextSecondary
                else -> StatusWarning
            },
            modifier = Modifier.size(18.dp)
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (granted) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = EmeraldGlow,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = stringResource(R.string.perm_granted),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = EmeraldGlow
                )
            }
        } else {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (optional) GlassCardElevated else AmoledBlack,
                border = BorderStroke(
                    1.dp,
                    if (optional) GlassBorder else StatusWarning
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onRequest)
                    .testTag(testTag)
            ) {
                Text(
                    text = stringResource(R.string.perm_grant_action),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (optional) TextPrimary else StatusWarning,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}
