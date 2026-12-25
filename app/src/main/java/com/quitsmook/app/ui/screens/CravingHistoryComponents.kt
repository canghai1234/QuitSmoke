package com.quitsmook.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quitsmook.app.data.CravingItem
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.formatRemainingLong
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun CravingRecordCard(
    craving: CravingItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalQuitPalette.current
    val resisted = craving.resisted
    val background = when (resisted) {
        1 -> palette.sage
        0 -> palette.accentContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val foreground = when (resisted) {
        1 -> palette.onSage
        0 -> palette.onAccentContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val title = when (resisted) {
        1 -> "扛过去了"
        0 -> "吸了 ${craving.count ?: 1} 支"
        else -> "待补充结果"
    }
    val icon = when (resisted) {
        1 -> Icons.Rounded.CheckCircle
        0 -> Icons.Rounded.EditNote
        else -> Icons.Rounded.MoreHoriz
    }
    val zoned = Instant.ofEpochSecond(craving.ts).atZone(ZoneId.systemDefault())
    val time = zoned.format(DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.CHINA))
    val parts = ArrayList<String>()
    parts.add(time)
    if (resisted == 1 && craving.durationSec > 0) parts.add("坚持 ${formatRemainingLong(craving.durationSec.toLong())}")
    if (craving.triggers.isNotEmpty()) parts.add(craving.triggers.take(2).joinToString("、"))
    if (craving.coping.isNotEmpty()) parts.add("试过${craving.coping.first()}")
    var detail = parts.joinToString("  ·  ")
    if (craving.note.isNotBlank()) detail += "\n“${craving.note}”"

    QuitCard(
        modifier = modifier,
        color = background,
        border = resisted == null,
        onClick = onClick,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 13.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(38.dp).clip(CircleShape).background(foreground.copy(alpha = 0.11f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = foreground)
                Spacer(Modifier.height(2.dp))
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = foreground.copy(alpha = 0.76f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
