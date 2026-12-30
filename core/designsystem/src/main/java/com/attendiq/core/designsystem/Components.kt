package com.attendiq.core.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.attendiq.core.model.AttendanceHealth
import com.attendiq.core.model.AttendanceStatus

@Composable
fun healthColor(health: AttendanceHealth): Color = when (health) {
    AttendanceHealth.SAFE -> AttendIQColors.SafeGreen
    AttendanceHealth.WARNING -> AttendIQColors.WarningAmber
    AttendanceHealth.DANGER -> AttendIQColors.DangerRed
    AttendanceHealth.NO_DATA -> AttendIQColors.NeutralGrey
}

@Composable
fun healthContainerColor(health: AttendanceHealth): Color {
    val dark = isSystemInDarkTheme()
    return when (health) {
        AttendanceHealth.SAFE -> if (dark) AttendIQColors.SafeGreenDarkContainer else AttendIQColors.SafeGreenContainer
        AttendanceHealth.WARNING -> if (dark) AttendIQColors.WarningAmberDarkContainer else AttendIQColors.WarningAmberContainer
        AttendanceHealth.DANGER -> if (dark) AttendIQColors.DangerRedDarkContainer else AttendIQColors.DangerRedContainer
        AttendanceHealth.NO_DATA -> if (dark) AttendIQColors.NeutralGreyDarkContainer else AttendIQColors.NeutralGreyContainer
    }
}

fun healthIcon(health: AttendanceHealth): ImageVector = when (health) {
    AttendanceHealth.SAFE -> Icons.Rounded.CheckCircle
    AttendanceHealth.WARNING -> Icons.Rounded.WarningAmber
    AttendanceHealth.DANGER -> Icons.Rounded.ErrorOutline
    AttendanceHealth.NO_DATA -> Icons.Rounded.Info
}

@Composable
fun AnimatedAttendanceRing(
    percentage: Double,
    targetPercentage: Double,
    health: AttendanceHealth,
    modifier: Modifier = Modifier,
    size: Dp = 132.dp,
    strokeWidth: Dp = 13.dp,
    centerLabel: String = "Overall"
) {
    val animatedSweep by animateFloatAsState(
        targetValue = (percentage.coerceIn(0.0, 100.0) / 100.0 * 360.0).toFloat(),
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "attendanceSweep"
    )
    val ringColor = healthColor(health)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val targetMarkerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedSweep > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
            // Subtle target tick
            val targetAngle = -90f + (targetPercentage.coerceIn(0.0, 100.0) / 100.0 * 360.0).toFloat()
            drawArc(
                color = targetMarkerColor,
                startAngle = targetAngle - 1.5f,
                sweepAngle = 3f,
                useCenter = false,
                style = Stroke(width = strokePx + 4f, cap = StrokeCap.Butt)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = String.format("%.1f%%", percentage),
                style = if (size >= 110.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun HealthStatusBadge(
    health: AttendanceHealth,
    labelOverride: String? = null,
    modifier: Modifier = Modifier
) {
    val fg = healthColor(health)
    val bg = healthContainerColor(health)
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = healthIcon(health),
                contentDescription = health.label,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = labelOverride ?: health.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fg
            )
        }
    }
}

@Composable
fun AttendanceStatusChip(status: AttendanceStatus, modifier: Modifier = Modifier) {
    val (bg, fg, icon) = when (status) {
        AttendanceStatus.ATTENDED -> Triple(AttendIQColors.SafeGreenContainer, AttendIQColors.SafeGreen, Icons.Rounded.CheckCircle)
        AttendanceStatus.BUNKED, AttendanceStatus.ABSENT -> Triple(AttendIQColors.DangerRedContainer, AttendIQColors.DangerRed, Icons.Rounded.Cancel)
        AttendanceStatus.CANCELLED, AttendanceStatus.RESCHEDULED -> Triple(AttendIQColors.NeutralGreyContainer, AttendIQColors.NeutralGrey, Icons.Rounded.Info)
        AttendanceStatus.NOT_CONFIRMED -> Triple(AttendIQColors.WarningAmberContainer, AttendIQColors.WarningAmber, Icons.Rounded.HourglassEmpty)
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = status.label, tint = fg, modifier = Modifier.size(13.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = when (status) {
                AttendanceStatus.NOT_CONFIRMED -> "Pending"
                AttendanceStatus.CANCELLED -> "Cancelled"
                else -> status.label
            },
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
