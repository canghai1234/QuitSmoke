package com.quitsmook.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.AppSnapshot
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.HeroBackdrop
import com.quitsmook.app.ui.components.LeafMark
import com.quitsmook.app.ui.components.PageHeading
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.SectionHeading
import com.quitsmook.app.ui.components.TextArrowButton
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.formatMoney
import com.quitsmook.app.ui.util.formatNumber
import com.quitsmook.app.ui.util.formatRemainingLong
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

@Composable
fun GrowthScreen(vm: AppViewModel, onNavigate: (String) -> Unit) {
    val snapshot = vm.snapshot
    val palette = LocalQuitPalette.current
    val overview = snapshot.overview
    val now = vm.now
    val liveElapsed = if (overview.anchor > 0) max(0L, now - overview.anchor) else 0L
    val planned = overview.anchor > now
    val activeGoals = remember(vm.dataRevision) { vm.repository.getGoals(vm.now) }
    val doneGoals = activeGoals.count { it.isDone }
    val activeGoalCount = activeGoals.size - doneGoals
    val week = remember(vm.dataRevision) { vm.repository.getStats(7, vm.now) }
    val unlockedCount = snapshot.badges.count { it.unlocked }
    val achievedMilestones = snapshot.milestones.count { it.achieved }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(top = 12.dp)
            .padding(bottom = 118.dp)
            .padding(horizontal = 22.dp),
    ) {
        PageHeading(
            title = "成长",
            subtitle = "看见改变，也给下一段路一点期待。",
            trailing = { LeafMark(Modifier.size(38.dp)) },
        )
        Spacer(Modifier.height(17.dp))
        GrowthHero(snapshot = snapshot, liveElapsed = liveElapsed, planned = planned)
        Spacer(Modifier.height(24.dp))
        SectionHeading(
            eyebrow = "YOUR NEXT CHAPTER",
            title = "打开一扇门",
            subtitle = "数据、心愿与身体的变化，都在这里慢慢展开。",
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HubCard(
                modifier = Modifier.weight(1f),
                title = "数据趋势",
                caption = "看看习惯的变化",
                icon = Icons.Rounded.Insights,
                background = palette.sage,
                foreground = palette.onSage,
                onClick = { onNavigate("insights") },
            )
            HubCard(
                modifier = Modifier.weight(1f),
                title = "心愿清单",
                caption = if (activeGoalCount > 0) "$activeGoalCount 个心愿正在靠近" else if (doneGoals > 0) "已实现 $doneGoals 个心愿" else "把省下的钱留给期待",
                icon = Icons.Rounded.CardGiftcard,
                background = palette.goldSoft,
                foreground = palette.gold,
                onClick = { onNavigate("goals") },
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HubCard(
                modifier = Modifier.weight(1f),
                title = "身体恢复",
                caption = "$achievedMilestones / ${snapshot.milestones.size} 个节点已点亮",
                icon = Icons.Rounded.Spa,
                background = palette.accentContainer,
                foreground = palette.onAccentContainer,
                onClick = { onNavigate("health") },
            )
            HubCard(
                modifier = Modifier.weight(1f),
                title = "成就徽章",
                caption = "$unlockedCount / ${snapshot.badges.size} 枚已收获",
                icon = Icons.Rounded.EmojiEvents,
                background = MaterialTheme.colorScheme.surface,
                foreground = palette.accent,
                onClick = { onNavigate("achievements") },
            )
        }

        Spacer(Modifier.height(24.dp))
        SectionHeading(
            eyebrow = "THIS WEEK",
            title = "这 7 天，你做得不错",
            actionText = "完整报告",
            onAction = { onNavigate("reports") },
        )
        Spacer(Modifier.height(11.dp))
        QuitCard(onClick = { onNavigate("insights") }, contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "记录了 ${week.checked} 天，其中 ${week.good} 天无烟",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        if (week.totalCravings > 0) {
                            "面对 ${week.totalCravings} 次烟瘾，你 ${week.resistedCount} 次选择先停一停。"
                        } else {
                            "没有烟瘾记录，也没有关系。继续按自己的节奏生活。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.sage,
                    contentColor = palette.onSage,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("少吸", style = MaterialTheme.typography.labelSmall)
                        Text(
                            "${week.cigarettesAvoided}",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text("支", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        SectionHeading(
            eyebrow = "LITTLE RITUALS",
            title = "让QuitSmoke更合你的习惯",
        )
        Spacer(Modifier.height(11.dp))
        QuitCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp, 6.dp)) {
            SettingsLinkRow("提醒与陪伴", "在合适的时间，轻轻提醒你", Icons.Rounded.NotificationsActive) { onNavigate("reminder") }
            Box(Modifier.height(1.dp).fillMaxWidth().background(palette.outlineSoft.copy(alpha = 0.55f)).padding(horizontal = 12.dp))
            SettingsLinkRow("桌面小组件", "把此刻的坚持，放在桌面上", Icons.Rounded.Widgets) { onNavigate("widgets") }
            Box(Modifier.height(1.dp).fillMaxWidth().background(palette.outlineSoft.copy(alpha = 0.55f)).padding(horizontal = 12.dp))
            SettingsLinkRow("备份与恢复", "导出到应用外，换手机也不丢", Icons.Rounded.CloudUpload) { onNavigate("backup") }
        }
    }
}

@Composable
private fun GrowthHero(snapshot: AppSnapshot, liveElapsed: Long, planned: Boolean) {
    val palette = LocalQuitPalette.current
    val overview = snapshot.overview
    val elapsedDays = liveElapsed / 86400
    val startText = if (overview.start > 0) {
        Instant.ofEpochSecond(overview.start).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("yyyy.MM.dd", Locale.US))
    } else ""
    HeroBackdrop(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 21.dp, vertical = 20.dp)) {
            Text(
                if (planned) "BEFORE THE FIRST DAY" else "YOUR QUIET REVOLUTION · SINCE $startText",
                style = MaterialTheme.typography.labelSmall,
                color = palette.heroMuted,
                letterSpacing = 0.9.sp,
            )
            Spacer(Modifier.height(9.dp))
            Text(
                if (planned) "准备期，也是改变的一部分。" else "你为自己，\n留下了这么多。",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.heroText,
            )
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("累计预计节省", style = MaterialTheme.typography.labelSmall, color = palette.heroMuted)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        formatMoney(overview.moneySaved),
                        style = MaterialTheme.typography.displaySmall,
                        color = palette.heroText,
                        maxLines = 1,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "${formatNumber(overview.cigarettesAvoided)} 支",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.heroText,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text("少吸的烟", style = MaterialTheme.typography.labelSmall, color = palette.heroMuted)
                }
            }
            Spacer(Modifier.height(15.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroPill("${formatRemainingLong(liveElapsed)}无烟")
                HeroPill("${overview.resistedCount} 次成功抵抗")
                if (overview.totalDays > elapsedDays) HeroPill("${overview.totalDays} 个无烟打卡日")
            }
        }
    }
}

@Composable
private fun HeroPill(text: String) {
    val palette = LocalQuitPalette.current
    Surface(shape = RoundedCornerShape(50), color = palette.heroText.copy(alpha = 0.12f), contentColor = palette.heroText) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
        )
    }
}

@Composable
private fun HubCard(
    modifier: Modifier,
    title: String,
    caption: String,
    icon: ImageVector,
    background: Color,
    foreground: Color,
    onClick: () -> Unit,
) {
    val palette = LocalQuitPalette.current
    Surface(
        modifier = modifier.height(158.dp).clip(RoundedCornerShape(26.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(26.dp),
        color = background,
        contentColor = foreground,
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.outlineSoft.copy(alpha = 0.55f)),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(foreground.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.weight(1f))
                Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = foreground.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.weight(1f))
            Text(title, style = MaterialTheme.typography.titleLarge, color = foreground, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(caption, style = MaterialTheme.typography.bodySmall, color = foreground.copy(alpha = 0.72f))
        }
    }
}

@Composable
private fun SettingsLinkRow(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    val palette = LocalQuitPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(37.dp).clip(CircleShape).background(palette.sage),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = palette.onSage, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f), modifier = Modifier.size(17.dp))
    }
}
