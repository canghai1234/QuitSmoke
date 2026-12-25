package com.quitsmook.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.MilestoneStatus
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.HeroBackdrop
import com.quitsmook.app.ui.components.InfoBanner
import com.quitsmook.app.ui.components.PageHeading
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.ProgressLine
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.SectionHeading
import com.quitsmook.app.ui.components.SoftButton
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.formatRemainingLong
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

@Composable
fun HealthScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onOpenHealthJournal: () -> Unit,
    onOpenAchievements: () -> Unit,
) {
    val palette = LocalQuitPalette.current
    val snapshot = vm.snapshot
    val overview = snapshot.overview
    val liveElapsed = if (overview.anchor > 0) max(0L, vm.now - overview.anchor) else 0L
    val milestones = remember(liveElapsed) { vm.repository.milestones(liveElapsed) }
    val achieved = milestones.count { it.achieved }
    val current = milestones.firstOrNull { it.current }
    val records = remember(vm.dataRevision) { vm.repository.getHealthRecords(30) }
    val latestRecord = records.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(top = 12.dp)
            .padding(bottom = 26.dp)
            .padding(horizontal = 22.dp),
    ) {
        PageHeading(
            title = "身体恢复",
            subtitle = "你的身体，正在一点点回应这个选择。",
            onBack = onBack,
        )
        Spacer(Modifier.height(16.dp))
        HeroBackdrop(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 21.dp, vertical = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("HEALING, DAY BY DAY", style = MaterialTheme.typography.labelSmall, color = palette.heroMuted, letterSpacing = 1.1.sp)
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Rounded.HealthAndSafety, contentDescription = null, tint = palette.heroMuted, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    if (overview.anchor > vm.now) "计划开始后，\n身体会慢慢回应。" else "每一口气，\n都在往好的方向走。",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.heroText,
                )
                Spacer(Modifier.height(15.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$achieved", style = MaterialTheme.typography.displaySmall, color = palette.heroText)
                    Text(" / ${milestones.size}", style = MaterialTheme.typography.titleLarge, color = palette.heroMuted, modifier = Modifier.padding(bottom = 5.dp))
                    Spacer(Modifier.weight(1f))
                    Text("个恢复节点已点亮", style = MaterialTheme.typography.labelMedium, color = palette.heroMuted, modifier = Modifier.padding(bottom = 7.dp))
                }
                Spacer(Modifier.height(10.dp))
                ProgressLine(
                    progress = if (milestones.isNotEmpty()) achieved.toFloat() / milestones.size else 0f,
                    color = palette.accent,
                    trackColor = palette.heroText.copy(alpha = 0.15f),
                    height = 6.dp,
                )
                if (current != null) {
                    Spacer(Modifier.height(11.dp))
                    Text(
                        "下一站：${current.def.title} · 还需 ${formatRemainingLong(current.remainingSeconds)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.heroMuted,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        InfoBanner(
            icon = Icons.Rounded.HealthAndSafety,
            text = "时间轴参考 WHO、NHS 与 CDC 的公开戒烟资料，进度只表示经过的时间。个体恢复存在差异，不能替代医生建议。",
            background = palette.sage,
            foreground = palette.onSage,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            PrimaryButton(
                text = "记录今天的身体感受",
                onClick = onOpenHealthJournal,
                icon = Icons.Rounded.MonitorHeart,
                modifier = Modifier.weight(1.3f),
                height = 50.dp,
            )
            SoftButton(
                text = "我的徽章",
                onClick = onOpenAchievements,
                icon = Icons.Rounded.EmojiEvents,
                modifier = Modifier.weight(0.86f),
                height = 50.dp,
            )
        }

        if (latestRecord != null) {
            Spacer(Modifier.height(15.dp))
            val date = runCatching { LocalDate.parse(latestRecord.date) }.getOrNull()
            QuitCard(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                onClick = onOpenHealthJournal,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(palette.sage),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.MonitorHeart, contentDescription = null, tint = palette.onSage, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text("最近一次身体感受", style = MaterialTheme.typography.labelSmall, color = palette.accent)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            (date?.format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA)) ?: latestRecord.date) +
                                " · ${healthSummary(latestRecord)}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        SectionHeading(
            eyebrow = "RECOVERY TIMELINE",
            title = "身体恢复时间轴",
            subtitle = "不必盯着终点。你只需要把今天照顾好。",
        )
        Spacer(Modifier.height(13.dp))
        milestones.forEachIndexed { index, milestone ->
            MilestoneRow(
                milestone = milestone,
                isLast = index == milestones.lastIndex,
            )
            if (index != milestones.lastIndex) Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun MilestoneRow(milestone: MilestoneStatus, isLast: Boolean) {
    val palette = LocalQuitPalette.current
    val achieved = milestone.achieved
    val current = milestone.current
    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(
            modifier = Modifier.width(26.dp).fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 16.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            achieved -> palette.success
                            current -> palette.accent
                            else -> palette.track
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (achieved) {
                    Icon(Icons.Rounded.Check, contentDescription = "已到达", tint = ColorWhite, modifier = Modifier.size(14.dp))
                } else {
                    Box(
                        modifier = Modifier
                            .size(if (current) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (current) ColorWhite else palette.outlineSoft),
                    )
                }
            }
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .padding(top = 3.dp)
                        .width(2.dp)
                        .weight(1f)
                        .background(palette.outlineSoft.copy(alpha = 0.75f)),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        QuitCard(
            modifier = Modifier.weight(1f),
            color = when {
                achieved -> palette.sage
                current -> palette.goldSoft
                else -> MaterialTheme.colorScheme.surface
            },
            border = !achieved && !current,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 15.dp, vertical = 13.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    milestone.def.durationText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (achieved) palette.onSage else if (current) palette.gold else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    when {
                        achieved -> "已点亮"
                        current -> "正在经历 · ${milestone.percent}%"
                        else -> "还没到达"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (achieved) palette.onSage.copy(alpha = 0.8f) else if (current) palette.gold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                milestone.def.title,
                style = MaterialTheme.typography.titleLarge,
                color = if (achieved) palette.onSage else MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                milestone.def.description,
                style = MaterialTheme.typography.bodySmall,
                color = if (achieved) palette.onSage.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (current) {
                Spacer(Modifier.height(9.dp))
                ProgressLine(progress = milestone.progress, color = palette.accent, height = 6.dp)
                Spacer(Modifier.height(5.dp))
                Text(
                    "已走过 ${milestone.percent}% · 还需 ${formatRemainingLong(milestone.remainingSeconds)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.gold,
                )
            }
        }
    }
}

private val ColorWhite = androidx.compose.ui.graphics.Color.White

private fun healthSummary(record: com.quitsmook.app.data.HealthRecord): String {
    val items = listOfNotNull(
        record.breathing?.let { "呼吸 $it" },
        record.sleep?.let { "睡眠 $it" },
        record.energy?.let { "精神 $it" },
        record.exercise?.let { "运动 $it" },
        record.cough?.let { "咳嗽 $it" },
        record.taste?.let { "味觉 $it" },
    )
    return if (items.isEmpty()) "只写下了感受" else items.joinToString(" · ")
}
