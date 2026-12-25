package com.quitsmook.app.ui.screens

import android.widget.Toast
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Today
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.AppSnapshot
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.BadgeMedallion
import com.quitsmook.app.ui.components.HeroBackdrop
import com.quitsmook.app.ui.components.IconRoundButton
import com.quitsmook.app.ui.components.ProgressLine
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.SectionHeading
import com.quitsmook.app.ui.components.SoftButton
import com.quitsmook.app.ui.components.TextArrowButton
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.formatChinese
import com.quitsmook.app.ui.util.formatMoney
import com.quitsmook.app.ui.util.formatNumber
import com.quitsmook.app.ui.util.formatRemainingLong
import com.quitsmook.app.ui.util.formatShort
import com.quitsmook.app.ui.util.greetingForHour
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

@Composable
fun HomeScreen(vm: AppViewModel, onNavigate: (String) -> Unit) {
    val snapshot = vm.snapshot
    val now = vm.now
    val palette = LocalQuitPalette.current
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val nowZoned = Instant.ofEpochSecond(now).atZone(zone)
    val today = nowZoned.toLocalDate()
    val todayStr = today.toString()
    val overview = snapshot.overview
    val liveElapsed = if (overview.anchor > 0) max(0L, now - overview.anchor) else 0L
    val planned = overview.anchor > now
    val extraDays = if (overview.anchor > 0 && now >= overview.anchor) {
        max(0L, now - overview.savedAt) / 86400.0
    } else 0.0
    val liveMoney = overview.moneySaved + extraDays * overview.dailySaving
    val liveCount = overview.cigarettesAvoided + (extraDays * snapshot.dailyCigarettes).toLong()
    val todayRecord = remember(vm.dataRevision, todayStr) { vm.repository.getCheckin(todayStr) }
    val unlocked = snapshot.badges.filter { it.unlocked }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(top = 10.dp)
            .padding(bottom = 118.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "${greetingForHour(nowZoned.hour)} · ${today.formatChinese()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(3.dp))
                Text("今天也站在自己这边。", style = MaterialTheme.typography.headlineMedium)
            }
            IconRoundButton(
                icon = Icons.Rounded.Settings,
                onClick = { onNavigate("settings") },
                contentDescription = "设置",
            )
        }

        Spacer(Modifier.height(18.dp))
        HeroTimerCard(
            snapshot = snapshot,
            now = now,
            liveElapsed = liveElapsed,
            planned = planned,
            onHealth = { onNavigate("health") },
            modifier = Modifier.padding(horizontal = 22.dp),
        )

        Spacer(Modifier.height(24.dp))
        Column(Modifier.padding(horizontal = 22.dp)) {
            SectionHeading(
                eyebrow = "A MOMENT FOR YOU",
                title = "此刻，你还好吗？",
                subtitle = "冲动像一阵浪。先不急着回应它，我们陪你等它过去。",
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MomentCard(
                    modifier = Modifier.weight(1.16f),
                    background = palette.accentContainer,
                    foreground = palette.onAccentContainer,
                    icon = Icons.Rounded.Spa,
                    eyebrow = "烟瘾来袭",
                    title = "先给自己\n90 秒",
                    onClick = { onNavigate("rescue") },
                )
                MomentCard(
                    modifier = Modifier.weight(0.9f),
                    background = palette.sage,
                    foreground = palette.onSage,
                    icon = Icons.Rounded.SelfImprovement,
                    eyebrow = "回到当下",
                    title = "跟着呼吸\n慢慢来",
                    onClick = { onNavigate("rescue") },
                )
            }

            Spacer(Modifier.height(24.dp))
            if (!overview.todayChecked) {
                QuitCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(42.dp).clip(CircleShape).background(palette.sage),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Today, contentDescription = null, tint = palette.onSage, modifier = Modifier.size(21.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "今天 · ${today.formatShort()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                letterSpacing = 0.8.sp,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text("今天的你，感觉如何？", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "记下状态，为这段路留一枚脚印。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        PrimaryButton(
                            text = "今天无烟",
                            onClick = {
                                val result = vm.quickCheckin()
                                val message = result.exceptionOrNull()?.message
                                    ?: "今天已记下，连续无烟 ${vm.snapshot.overview.currentStreak} 天"
                                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1.15f),
                            icon = Icons.Rounded.Check,
                            height = 50.dp,
                        )
                        SoftButton(
                            text = "有吸烟",
                            onClick = { onNavigate("journal") },
                            modifier = Modifier.weight(1f),
                            icon = Icons.Rounded.EditNote,
                            height = 50.dp,
                        )
                    }
                }
            } else {
                val smoked = overview.todaySmoked
                QuitCard(
                    color = if (smoked) palette.accentContainer else palette.sage,
                    border = false,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
                    onClick = { onNavigate("journal") },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (smoked) palette.onAccentContainer else palette.onSage,
                            modifier = Modifier.size(28.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (smoked) "今天已如实记录" else "今天是无烟日",
                                style = MaterialTheme.typography.titleLarge,
                                color = if (smoked) palette.onAccentContainer else palette.onSage,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                if (smoked) {
                                    "吸了 ${todayRecord?.count ?: 0} 支。之前的努力还在，明天仍可重新选择。"
                                } else {
                                    "连续无烟打卡 ${overview.currentStreak} 天 · 累计记录 ${overview.totalDays} 天"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = (if (smoked) palette.onAccentContainer else palette.onSage).copy(alpha = 0.8f),
                            )
                        }
                        Icon(
                            Icons.Rounded.ArrowForward,
                            contentDescription = "查看今日记录",
                            tint = (if (smoked) palette.onAccentContainer else palette.onSage).copy(alpha = 0.7f),
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            SectionHeading(
                eyebrow = "YOUR QUIET REWARDS",
                title = "看得见的改变",
                actionText = "心愿清单",
                onAction = { onNavigate("goals") },
            )
            Spacer(Modifier.height(11.dp))
            QuitCard(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                onClick = { onNavigate("goals") },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("预计节省", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            formatMoney(liveMoney),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                    Box(Modifier.width(1.dp).height(48.dp).background(palette.outlineSoft))
                    Column(Modifier.weight(1f).padding(start = 18.dp)) {
                        Text("预计少吸", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                formatNumber(liveCount),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                            )
                            Spacer(Modifier.width(3.dp))
                            Text("支", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp))
                        }
                    }
                }
                if (overview.dailySaving > 0) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "每天约省 ${formatMoney(overview.dailySaving)} · 按你的吸烟习惯实时估算",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            val quote = snapshot.personalMotivation.ifBlank {
                if (snapshot.reasons.isNotEmpty()) "为了${snapshot.reasons.joinToString("、")}"
                else "我希望能自由地选择，怎样度过这一刻。"
            }
            SectionHeading(
                eyebrow = "A NOTE TO MYSELF",
                title = "留给自己的话",
                actionText = if (snapshot.personalMotivation.isBlank() && snapshot.reasons.isEmpty()) "写下理由" else "修改",
                onAction = { onNavigate("plan") },
            )
            Spacer(Modifier.height(11.dp))
            QuitCard(
                color = palette.goldSoft,
                border = false,
                onClick = { onNavigate("plan") },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Text("“", style = MaterialTheme.typography.displayMedium, color = palette.gold, modifier = Modifier.height(33.dp))
                Text(
                    quote,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    if (snapshot.personalMotivation.isNotBlank()) "— 写给想抽烟时的自己" else "— 给未来的自己",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(24.dp))
            SectionHeading(
                eyebrow = "SMALL WINS, REAL CHANGE",
                title = "小小成就",
                subtitle = "已收获 ${unlocked.size} / ${snapshot.badges.size} 枚徽章",
                actionText = "全部徽章",
                onAction = { onNavigate("achievements") },
            )
            Spacer(Modifier.height(11.dp))
            QuitCard(
                onClick = { onNavigate("achievements") },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 18.dp),
            ) {
                if (unlocked.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val closest = snapshot.badges.maxByOrNull { it.progress }
                        if (closest != null) {
                            BadgeMedallion(closest.def.category, false, size = 54.dp)
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text("第一枚徽章，就在不远处", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "${closest.def.description} · 已完成 ${(closest.progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        unlocked.sortedByDescending { it.unlockedAt }.take(3).forEach { badge ->
                            Column(
                                modifier = Modifier.weight(1f).padding(horizontal = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                BadgeMedallion(badge.def.category, true, size = 54.dp)
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    badge.def.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    if (badge.unlockedAt.length >= 10) {
                                        runCatching { java.time.LocalDate.parse(badge.unlockedAt).formatShort() }.getOrDefault("已获得")
                                    } else "已获得",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (unlocked.size == 1) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "继续记录，下一枚徽章正在路上。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroTimerCard(
    snapshot: AppSnapshot,
    now: Long,
    liveElapsed: Long,
    planned: Boolean,
    onHealth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalQuitPalette.current
    val overview = snapshot.overview
    val days = liveElapsed / 86400
    val hours = liveElapsed % 86400 / 3600
    val minutes = liveElapsed % 3600 / 60
    val seconds = liveElapsed % 60
    val currentMilestone = snapshot.milestones.firstOrNull { it.current }
        ?: snapshot.milestones.lastOrNull { it.achieved }

    HeroBackdrop(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 21.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        planned -> "无烟计划 · 准备期"
                        overview.anchor > overview.start -> "从最近一支烟起"
                        else -> "FREE TO BREATHE"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.heroMuted,
                    letterSpacing = 1.1.sp,
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                )
            }
            Spacer(Modifier.height(12.dp))
            if (planned) {
                val remaining = max(0L, overview.anchor - now)
                val remainDays = remaining / 86400
                val remainHours = remaining % 86400 / 3600
                val remainMinutes = remaining % 3600 / 60
                Text("把准备，变成底气。", style = MaterialTheme.typography.headlineMedium, color = palette.heroText)
                Spacer(Modifier.height(8.dp))
                Text(
                    if (remainDays > 0) "$remainDays 天 $remainHours 小时" else "$remainHours 小时 $remainMinutes 分",
                    style = MaterialTheme.typography.displaySmall,
                    color = palette.heroText,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "距离计划起点 · ${Instant.ofEpochSecond(overview.anchor).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.CHINA))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.heroMuted,
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    "先想好第一次烟瘾来袭时要做的事，把水杯放在手边。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.heroText.copy(alpha = 0.9f),
                )
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "$days",
                        style = MaterialTheme.typography.displayLarge,
                        color = palette.heroText,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "天",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.heroMuted,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 7.dp)) {
                        Text("已坚持", style = MaterialTheme.typography.labelSmall, color = palette.heroMuted)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "${hours.toString().padStart(2, '0')} 时 ${minutes.toString().padStart(2, '0')} 分 ${seconds.toString().padStart(2, '0')} 秒",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.heroText,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                if (currentMilestone != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (currentMilestone.achieved) "全部恢复节点已点亮" else "下一份身体礼物",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.heroMuted,
                            letterSpacing = 0.7.sp,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            "${currentMilestone.percent}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.heroText,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            currentMilestone.def.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.heroText,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            if (currentMilestone.achieved) "已到达" else "还需 ${formatRemainingLong(currentMilestone.remainingSeconds)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.heroMuted,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    ProgressLine(
                        progress = currentMilestone.progress,
                        color = palette.accent,
                        trackColor = palette.heroText.copy(alpha = 0.15f),
                        height = 6.dp,
                    )
                    Spacer(Modifier.height(11.dp))
                    Text(
                        currentMilestone.def.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.heroMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(11.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onHealth)
                    .padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("看看身体正在发生的变化", style = MaterialTheme.typography.labelMedium, color = palette.heroText)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = palette.heroText, modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
private fun MomentCard(
    modifier: Modifier,
    background: Color,
    foreground: Color,
    icon: ImageVector,
    eyebrow: String,
    title: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clip(RoundedCornerShape(26.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(26.dp),
        color = background,
        contentColor = foreground,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(7.dp))
                Text(eyebrow, style = MaterialTheme.typography.labelMedium, color = foreground.copy(alpha = 0.78f))
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, color = foreground, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("现在开始", style = MaterialTheme.typography.labelSmall, color = foreground.copy(alpha = 0.75f))
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier.size(26.dp).clip(CircleShape).background(foreground.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = foreground, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}
