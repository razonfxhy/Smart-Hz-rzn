package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
        letterSpacing = 1.4.sp,
        modifier = modifier.padding(start = 4.dp)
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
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
            horizontalArrangement = Arrangement.spacedBy(12.dp)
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
    val containerColor by animateColorAsState(
        targetValue = if (highlighted) GlassCardElevated else GlassCardSurface,
        animationSpec = spring(stiffness = 400f),
        label = "card_bg_${mode.modeId}"
    )

    val borderStroke = if (highlighted) {
        BorderStroke(
            width = 1.5.dp,
            brush = Brush.linearGradient(listOf(accent, EmeraldGlow.copy(alpha = 0.75f)))
        )
    } else {
        BorderStroke(1.dp, GlassBorder)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = borderStroke,
        modifier = modifier
            .testTag("mode_card_${mode.shortLabel}")
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (highlighted) {
                        Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.16f), Color.Transparent)
                        )
                    } else {
                        Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                    }
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            shape = CircleShape,
                            color = accent.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                                Text(
                                    text = stringResource(R.string.label_active_badge),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) accent else Color.White.copy(alpha = 0.14f)
                                )
                        )
                    }
                }

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = mode.shortLabel,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 34.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (highlighted) TextPrimary else TextPrimary.copy(alpha = 0.9f),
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
                    color = if (highlighted) TextPrimary.copy(alpha = 0.85f) else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
    val borderStroke = if (isSelected) {
        BorderStroke(
            width = 1.5.dp,
            brush = Brush.horizontalGradient(listOf(ElectricCyan, EmeraldGlow))
        )
    } else {
        BorderStroke(1.dp, GlassBorder)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) GlassCardElevated else GlassCardSurface,
        border = borderStroke,
        modifier = modifier
            .fillMaxWidth()
            .testTag("mode_button_auto")
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isSelected) {
                        Brush.horizontalGradient(
                            listOf(
                                ElectricCyan.copy(alpha = 0.14f),
                                EmeraldGlow.copy(alpha = 0.10f)
                            )
                        )
                    } else {
                        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                    }
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isSelected) ElectricCyan.copy(alpha = 0.18f)
                        else Color.White.copy(alpha = 0.06f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = if (isSelected) ElectricCyan else TextSecondary,
                    modifier = Modifier.size(20.dp)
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
        shape = RoundedCornerShape(20.dp),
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
                modifier = Modifier.padding(horizontal = 16.dp),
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
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(
                    if (checked) accentColor.copy(alpha = 0.16f)
                    else Color.White.copy(alpha = 0.06f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) accentColor else TextSecondary,
                modifier = Modifier.size(19.dp)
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
                        shape = RoundedCornerShape(6.dp),
                        color = if (checked) accentColor.copy(alpha = 0.16f)
                        else Color.White.copy(alpha = 0.06f)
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
