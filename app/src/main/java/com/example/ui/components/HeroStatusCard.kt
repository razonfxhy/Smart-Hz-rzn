package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.min

@Composable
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
                        .background(
                            Brush.linearGradient(
                                listOf(ElectricCyan.copy(alpha = 0.22f), EmeraldGlow.copy(alpha = 0.22f))
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(listOf(ElectricCyan, EmeraldGlow)),
                            shape = RoundedCornerShape(8.dp)
                        ),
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
    val (labelRes, icon, tint, bgColor) = when (rootStatus) {
        RootStatus.GRANTED -> Quad(
            R.string.status_root_granted,
            Icons.Rounded.CheckCircle,
            EmeraldGlow,
            EmeraldGlow.copy(alpha = 0.14f)
        )
        RootStatus.DENIED -> Quad(
            R.string.status_no_root,
            Icons.Rounded.ErrorOutline,
            StatusError,
            StatusErrorMuted
        )
        RootStatus.CHECKING -> Quad(
            R.string.status_checking_root,
            Icons.Rounded.HourglassTop,
            StatusWarning,
            StatusWarningMuted
        )
    }
    val cdText = stringResource(R.string.cd_root_status)
    val label = stringResource(labelRes)

    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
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
    val targetAccent = modeAccentColor(activeMode)
    val animatedAccent by animateColorAsState(
        targetValue = if (rootStatus == RootStatus.DENIED && activeStatus?.detectedHz == null) {
            StatusWarning
        } else {
            targetAccent
        },
        animationSpec = spring(stiffness = 300f),
        label = "hero_accent"
    )

    val sweepFraction = when (activeStatus?.detectedHz) {
        120 -> 1.0f
        90 -> 0.78f
        60 -> 0.54f
        45 -> 0.35f
        else -> 0.62f
    }

    val infiniteTransition = rememberInfiniteTransition(label = "hz_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.16f,
        targetValue = 0.32f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = GlassCardSurface,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                listOf(animatedAccent.copy(alpha = 0.42f), GlassBorder)
            )
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("hero_status_card")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle atmospheric glow + precision speedometer arc behind readout
            Canvas(
                modifier = Modifier
                    .matchParentSize()
            ) {
                val center = Offset(size.width * 0.5f, size.height * 0.44f)
                val glowRadius = min(size.width, size.height) * 0.78f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            animatedAccent.copy(alpha = pulseAlpha),
                            EmeraldGlow.copy(alpha = pulseAlpha * 0.25f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = glowRadius
                    ),
                    radius = glowRadius,
                    center = center
                )

                // Hairline gauge arc centered around the readout
                val arcDiameter = min(size.width * 0.72f, 240.dp.toPx())
                val arcTopLeft = Offset(
                    x = (size.width - arcDiameter) / 2f,
                    y = 14.dp.toPx()
                )
                val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = Color.White.copy(alpha = 0.08f),
                    startAngle = 150f,
                    sweepAngle = 240f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = Size(arcDiameter, arcDiameter),
                    style = stroke
                )
                drawArc(
                    brush = Brush.horizontalGradient(listOf(ElectricCyan, EmeraldGlow)),
                    startAngle = 150f,
                    sweepAngle = 240f * sweepFraction,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = Size(arcDiameter, arcDiameter),
                    style = stroke
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.active_mode_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    letterSpacing = 1.6.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                val readoutText = activeStatus?.detectedHz?.toString() ?: "—"

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.testTag("active_hz_readout")
                ) {
                    Text(
                        text = readoutText,
                        style = MaterialTheme.typography.displayLarge,
                        color = TextPrimary,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.unit_hz),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = animatedAccent,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }

                // Telemetry sub-pills
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val modeIdText = if (activeStatus?.modeId != null) {
                        stringResource(R.string.active_mode_id_readout, activeStatus.modeId)
                    } else {
                        stringResource(R.string.active_mode_unknown_readout)
                    }

                    TelemetryChip(text = modeIdText, accent = animatedAccent)

                    if (activeStatus?.exactFps != null) {
                        TelemetryChip(
                            text = stringResource(R.string.active_mode_exact_fps, activeStatus.exactFps),
                            accent = TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                OutlinedButton(
                    onClick = onPollStatus,
                    enabled = !isPolling && !isExecuting,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, animatedAccent.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = GlassCardElevated.copy(alpha = 0.72f),
                        contentColor = TextPrimary,
                        disabledContentColor = TextTertiary
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("refresh_status_button")
                ) {
                    if (isPolling || isExecuting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = animatedAccent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh_status),
                            tint = animatedAccent,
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
}

@Composable
private fun TelemetryChip(text: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.Black.copy(alpha = 0.55f),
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

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
