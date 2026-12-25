package com.quitsmook.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quitsmook.app.ui.theme.LocalQuitPalette

fun badgeIcon(category: String): ImageVector = when (category) {
    "无烟时间" -> Icons.Rounded.Schedule
    "抵抗烟瘾" -> Icons.Rounded.VerifiedUser
    "打卡习惯" -> Icons.Rounded.EventAvailable
    "节省金额" -> Icons.Rounded.Savings
    "少吸支数" -> Icons.Rounded.Favorite
    "呼吸练习" -> Icons.Rounded.SelfImprovement
    else -> Icons.Rounded.AutoAwesome
}

@Composable
fun badgeColors(category: String): Pair<Color, Color> {
    val palette = LocalQuitPalette.current
    return when (category) {
        "无烟时间" -> palette.sage to palette.onSage
        "抵抗烟瘾" -> palette.accentContainer to palette.onAccentContainer
        "打卡习惯" -> palette.goldSoft to palette.gold
        "节省金额" -> palette.accentContainer to palette.onAccentContainer
        "少吸支数" -> palette.sage to palette.onSage
        "呼吸练习" -> palette.sage to palette.onSage
        else -> palette.goldSoft to palette.gold
    }
}

@Composable
fun BadgeMedallion(
    category: String,
    unlocked: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
) {
    val palette = LocalQuitPalette.current
    val (background, foreground) = badgeColors(category)
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(if (unlocked) background else palette.track),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            badgeIcon(category),
            contentDescription = null,
            tint = if (unlocked) foreground else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(size * 0.46f),
        )
    }
}

@Composable
fun CircularGauge(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    strokeWidth: Dp = 6.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = LocalQuitPalette.current.track,
    content: @Composable BoxScope.() -> Unit = {},
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            if (progress > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        content()
    }
}
