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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import com.example.DisplayMode
import com.example.R
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassCardElevated
import com.example.ui.theme.GlassCardSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = TextTertiary,
        letterSpacing = 1.2.sp,
        modifier = modifier.padding(start = 2.dp)
    )
}

@Composable
fun RefreshRateGrid(
    selectedMode: DisplayMode,
    activeMode: DisplayMode?,
    enabled: Boolean,
    onSelectMode: (DisplayMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RefreshRateCard(
                mode = DisplayMode.HZ_45,
                isSelected = selectedMode == DisplayMode.HZ_45,
                isHardwareActive = activeMode == DisplayMode.HZ_45,
                enabled = enabled,
                onClick = { onSelectMode(DisplayMode.HZ_45) },
                modifier = Modifier.weight(1f)
            )
            RefreshRateCard(
                mode = DisplayMode.HZ_60,
                isSelected = selectedMode == DisplayMode.HZ_60,
                isHardwareActive = activeMode == DisplayMode.HZ_60,
                enabled = enabled,
                onClick = { onSelectMode(DisplayMode.HZ_60) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RefreshRateCard(
                mode = DisplayMode.HZ_90,
                isSelected = selectedMode == DisplayMode.HZ_90,
                isHardwareActive = activeMode == DisplayMode.HZ_90,
                enabled = enabled,
                onClick = { onSelectMode(DisplayMode.HZ_90) },
                modifier = Modifier.weight(1f)
            )
            RefreshRateCard(
                mode = DisplayMode.HZ_120,
                isSelected = selectedMode == DisplayMode.HZ_120,
                isHardwareActive = activeMode == DisplayMode.HZ_120,
                enabled = enabled,
                onClick = { onSelectMode(DisplayMode.HZ_120) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun RefreshRateCard(
    mode: DisplayMode,
    isSelected: Boolean,
    isHardwareActive: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = modeAccentColor(mode)
    val highlighted = isSelected || isHardwareActive

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) GlassCardElevated else GlassCardSurface,
        border = BorderStroke(
            width = if (highlighted) 1.5.dp else 1.dp,
            color = if (highlighted) accent else GlassBorder
        ),
        modifier = modifier
            .testTag("mode_card_${mode.shortLabel}")
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.label_mode_id, mode.modeId),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (highlighted) accent else TextTertiary
                )

                if (isHardwareActive) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = AmoledBlack,
                        border = BorderStroke(1.dp, accent)
                    ) {
                        Text(
                            text = stringResource(R.string.label_active_badge),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) accent else GlassBorder)
                    )
                }
            }

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = mode.shortLabel,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 32.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = TextPrimary,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.unit_hz),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (highlighted) accent else TextSecondary,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            Text(
                text = stringResource(mode.subtitleRes),
                style = MaterialTheme.typography.bodyMedium,
                color = if (highlighted) TextPrimary else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AutoVariableButton(
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) GlassCardElevated else GlassCardSurface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) ElectricCyan else GlassBorder
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("mode_button_auto")
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) AmoledBlack else GlassCardElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = if (isSelected) ElectricCyan else TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.mode_auto_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.mode_auto_sub),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = stringResource(R.string.label_mode_id, DisplayMode.AUTO.modeId),
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) EmeraldGlow else TextTertiary
            )
        }
    }
}

@Composable
fun EngineControlsCard(
    hardLockEnabled: Boolean,
    ksuModuleEnabled: Boolean,
    isBusy: Boolean,
    onToggleHardLock: (Boolean) -> Unit,
    onToggleKsuModule: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = GlassCardSurface,
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ToggleControlRow(
                icon = Icons.Rounded.Lock,
                title = stringResource(R.string.hard_lock_title),
                subtitle = stringResource(
                    if (hardLockEnabled) R.string.hard_lock_desc else R.string.quick_switch_note
                ),
                checked = hardLockEnabled,
                enabled = !isBusy,
                accentColor = ElectricCyan,
                testTag = "switch_hard_lock",
                onCheckedChange = onToggleHardLock
            )

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = GlassBorder
            )

            ToggleControlRow(
                icon = Icons.Rounded.Memory,
                title = stringResource(R.string.ksu_module_title),
                subtitle = stringResource(R.string.ksu_module_desc),
                checked = ksuModuleEnabled,
                enabled = !isBusy,
                accentColor = EmeraldGlow,
                badgeText = stringResource(
                    if (ksuModuleEnabled) R.string.ksu_module_active_badge
                    else R.string.ksu_module_inactive_badge
                ),
                testTag = "switch_ksu_module",
                onCheckedChange = onToggleKsuModule
            )
        }
    }
}

@Composable
private fun ToggleControlRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    accentColor: Color,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
    badgeText: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (checked) AmoledBlack else GlassCardElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) accentColor else TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (badgeText != null) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = AmoledBlack,
                        border = BorderStroke(1.dp, if (checked) accentColor.copy(alpha = 0.6f) else GlassBorder)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (checked) accentColor else TextTertiary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AmoledBlack,
                checkedTrackColor = accentColor,
                checkedBorderColor = accentColor,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = GlassCardElevated,
                uncheckedBorderColor = GlassBorder
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
