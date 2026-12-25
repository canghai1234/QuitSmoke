package com.quitsmook.app.ui.v4

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.quitsmook.app.data.CravingAnalytics
import com.quitsmook.app.data.HealthRecovery
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.theme.LocalQuitPalette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

/**
 * A calm review, not a statistics dashboard. The 14-day strip and two or
 * three facts are the main content; the detailed statistics still live
 * behind explicit links for people who want them.
 */
@Composable
fun V4JourneyScreen(vm: AppViewModel, onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val palette = LocalQuitPalette.current
    val snapshot = vm.snapshot
    val overview = snapshot.overview
    val now = vm.now
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
    val allCravings = remember(vm.dataRevision) { vm.repository.getCravings(3000) }
    val scenes = remember(allCravings) { CravingAnalytics.sceneStats(allCravings) }
    val topScene = scenes.firstOrNull { it.count >= 3 }
    val days = remember(vm.dataRevision, today) {
        (13 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            date to vm.repository.getCheckin(date.toString())
        }
    }
    val good = days.count { it.second?.smoked == false }
    val smoked = days.count { it.second?.smoked == true }
    val missing = days.size - good - smoked
    val elapsed = if (overview.anchor > 0 && now > overview.anchor) now - overview.anchor else 0L
    val planned = overview.anchor > now
    val health = remember(context) { HealthRecovery.load(context) }
    val nextNode = if (planned) null else health.nextNode(elapsed)
    val lateCravings = remember(allCravings, overview.start, now) {
        if (overview.start > 0) allCravings.count { it.ts >= overview.start + 14L * 86400L && it.ts <= now } else 0
    }
    val known = overview.known
    val rate = if (known >= 3) "${(100.0 * overview.resistedCount / known).toInt()}%" else "—"

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
            .padding(horizontal = 24.dp).padding(top = 12.dp, bottom = 28.dp),
    ) {
        Text(today.format(DateTimeFormatter.ofPattern("M月d日 EEE", Locale.CHINA)), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(2.dp))
        Text("经历", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text("不是每一天都要赢。你留下的记录，正在帮你看见自己的模式。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Spacer(Modifier.height(24.dp))
        V4SectionLabel("最近 14 天")
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            days.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    week.forEach { (date, checkin) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(34.dp)) {
                            Box(
                                modifier = Modifier.size(28.dp).clip(CircleShape)
                                    .background(
                                        when (checkin?.smoked) {
                                            true -> palette.accent.copy(alpha = 0.75f)
                                            false -> palette.success
                                            null -> Color.Transparent
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (checkin == null) {
                                    Box(Modifier.size(26.dp).clip(CircleShape).background(palette.track))
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                date.dayOfMonth.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (date == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (date == today) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendDot(palette.success, "无烟")
            LegendDot(palette.accent, "抽了")
            LegendDot(palette.track, "未记")
        }
        Spacer(Modifier.height(8.dp))
        Text(
            when {
                good == 0 && smoked == 0 -> "这 14 天还没有记录。没关系，想起来时记一笔就好。"
                else -> "这 14 天：$good 天无烟，$smoked 天记了吸烟，$missing 天未记。"
            },
            style = MaterialTheme.typography.bodyMedium,
        )

        Spacer(Modifier.height(26.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            V4Stat("${overview.totalDays}", "累计无烟日", Modifier.weight(1f))
            V4Stat("${overview.resistedCount}", "扛过的烟瘾", Modifier.weight(1f))
            V4Stat(rate, if (known >= 3) "扛过率" else "记录还少", Modifier.weight(1f))
        }

        Spacer(Modifier.height(27.dp))
        Text("烟瘾不是只在头几天", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(7.dp))
        Text(
            "前几周的戒断反应可能更密，但烟瘾不会按进度表消失。之后它仍可能被压力、场景和习惯触发，几周、几个月甚至更久之后也会回来。它是需要长期应对的波浪，不是线性倒计时。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (lateCravings > 0) {
            Spacer(Modifier.height(10.dp))
            Surface(shape = RoundedCornerShape(18.dp), color = palette.sage, contentColor = palette.onSage, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "按你现在的记录，有 $lateCravings 条烟瘾发生在这一段开始 14 天之后。它们同样值得被认真对待。",
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (topScene != null) {
            Spacer(Modifier.height(10.dp))
            V4Card(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                Text("常出现的主场景", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(3.dp))
                Text(topScene.scene, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(
                    "${topScene.count} 次记录" + if (topScene.known >= 3) " · 扛过 ${(topScene.resistRate * 100).toInt()}%" else " · 带结果的记录还少",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Spacer(Modifier.height(8.dp))
            Text("再记几次，等你愿意时，这里会告诉你哪些场景最常出现。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (nextNode != null) {
            Spacer(Modifier.height(25.dp))
            Text("身体在发生什么", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(7.dp))
            V4Card(contentPadding = androidx.compose.foundation.layout.PaddingValues(17.dp)) {
                Text("${nextNode.timeLabel} · ${nextNode.title}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(nextNode.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { onNavigate("health_map") }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                    Text("查看全部健康恢复参考 · 待医学审校", style = MaterialTheme.typography.labelMedium)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("这些只是群体参考，不是个人截止日期或健康分数；每个人不同。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { onNavigate("footprints") }) { Text("全部记录", style = MaterialTheme.typography.labelLarge) }
            TextButton(onClick = { onNavigate("stats") }) { Text("烟瘾分布", style = MaterialTheme.typography.labelLarge) }
        }
        Spacer(Modifier.height(8.dp))
        Text("只回看，不和自己算账。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
