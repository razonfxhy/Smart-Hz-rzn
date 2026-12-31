package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ActiveDisplayStatus
import com.example.DisplayMode
import com.example.R
import com.example.RootStatus
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassCardElevated
import com.example.ui.theme.GlassCardSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.Mode120Accent
import com.example.ui.theme.Mode45Accent
import com.example.ui.theme.Mode60Accent
import com.example.ui.theme.Mode90Accent
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorMuted
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

fun modeAccentColor(mode: DisplayMode?): Color = when (mode) {
    DisplayMode.HZ_45 -> Mode45Accent
    DisplayMode.HZ_60 -> Mode60Accent
    DisplayMode.HZ_90 -> Mode90Accent
    DisplayMode.HZ_120 -> Mode120Accent
    DisplayMode.AUTO, null -> ElectricCyan
}

@Composable
fun TopHeaderBar(
    rootStatus: RootStatus,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(GlassCardElevated)
                        .border(1.dp, ElectricCyan.copy(alpha = 0.55f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = stringResource(R.string.app_subtitle),
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        RootStatusPill(rootStatus = rootStatus)
    }
}

@Composable
private fun RootStatusPill(rootStatus: RootStatus) {
    val labelRes: Int
    val icon: androidx.compose.ui.graphics.vector.ImageVector
    val tint: Color
    val bgColor: Color

    when (rootStatus) {
        RootStatus.GRANTED -> {
            labelRes = R.string.status_root_granted
            icon = Icons.Rounded.CheckCircle
            tint = EmeraldGlow
            bgColor = GlassCardSurface
        }
        RootStatus.DENIED -> {
            labelRes = R.string.status_no_root
            icon = Icons.Rounded.ErrorOutline
            tint = StatusError
            bgColor = StatusErrorMuted
        }
        RootStatus.CHECKING -> {
            labelRes = R.string.status_checking_root
            icon = Icons.Rounded.HourglassTop
            tint = StatusWarning
            bgColor = StatusWarningMuted
        }
    }

    val cdText = stringResource(R.string.cd_root_status)
    val label = stringResource(labelRes)

    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
        modifier = Modifier
            .testTag("root_status_badge")
            .semantics { contentDescription = "$cdText: $label" }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = tint,
                maxLines = 1
            )
        }
    }
}

@Composable
fun HeroFrequencyCard(
    activeStatus: ActiveDisplayStatus?,
    rootStatus: RootStatus,
    isPolling: Boolean,
    isExecuting: Boolean,
    onPollStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeMode = activeStatus?.activeMode
    val accent = if (rootStatus == RootStatus.DENIED && activeStatus?.detectedHz == null) {
        StatusWarning
    } else {
        modeAccentColor(activeMode)
    }

    val barFraction = when (activeStatus?.detectedHz) {
        120 -> 1.0f
        90 -> 0.75f
        60 -> 0.50f
        45 -> 0.375f
        else -> 0f
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = GlassCardSurface,
        border = BorderStroke(1.dp, if (activeStatus?.detectedHz != null) accent.copy(alpha = 0.45f) else GlassBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("hero_status_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.active_mode_label),
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                letterSpacing = 1.4.sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.testTag("active_hz_readout")
            ) {
                Text(
                    text = activeStatus?.detectedHz?.toString() ?: "—",
                    style = MaterialTheme.typography.displayLarge,
                    color = TextPrimary,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.unit_hz),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { barFraction },
                color = accent,
                trackColor = GlassCardElevated,
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .height(4.dp)
                    .clip(CircleShape)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val modeIdText = if (activeStatus?.modeId != null) {
                    stringResource(R.string.active_mode_id_readout, activeStatus.modeId)
                } else {
                    stringResource(R.string.active_mode_unknown_readout)
                }

                TelemetryChip(text = modeIdText, accent = accent)

                if (activeStatus?.exactFps != null) {
                    TelemetryChip(
                        text = stringResource(R.string.active_mode_exact_fps, activeStatus.exactFps),
                        accent = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedButton(
                onClick = onPollStatus,
                enabled = !isPolling && !isExecuting,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (isPolling || isExecuting) GlassBorder else accent.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = GlassCardElevated,
                    contentColor = TextPrimary,
                    disabledContentColor = TextTertiary
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("refresh_status_button")
            ) {
                if (isPolling || isExecuting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = accent
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.cd_refresh_status),
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        if (isPolling || isExecuting) R.string.polling_status else R.string.refresh_status
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isPolling || isExecuting) TextSecondary else TextPrimary
                )
            }
        }
    }
}

@Composable
private fun TelemetryChip(text: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = AmoledBlack,
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Text(
            text = text,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            color = accent,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
