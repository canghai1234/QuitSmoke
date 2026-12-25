package com.quitsmook.app.ui.v3

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.CravingAnalytics
import com.quitsmook.app.data.DAILY_STEPS
import com.quitsmook.app.data.GROWTH_STAGES
import com.quitsmook.app.data.HealthRecovery
import com.quitsmook.app.data.RangeStats
import com.quitsmook.app.data.dailyStepFor
import com.quitsmook.app.data.growthStageFor
import com.quitsmook.app.data.nextGrowthStage
import com.quitsmook.app.data.sceneSuggestions
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.ProgressLine
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.SoftButton
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.formatMoney
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.max

@Composable
fun ChangeV3Screen(vm: AppViewModel, onNavigate: (String) -> Unit) {
    val palette = LocalQuitPalette.current
    val context = LocalContext.current
    val now = vm.now
    val today = vm.repository.today(now)
    val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val lastEnd = thisMonday.minusDays(1)
    val lastStart = lastEnd.minusDays(6)
    val prevEnd = lastStart.minusDays(1)
    val prevStart = prevEnd.minusDays(6)
    val stats = remember(vm.dataRevision, lastStart, lastEnd) {
        vm.repository.getStatsRange(lastStart.toString(), lastEnd.toString(), now) ?: RangeStats()
    }
    val prevStats = remember(vm.dataRevision, prevStart, prevEnd) {
        vm.repository.getStatsRange(prevStart.toString(), prevEnd.toString(), now) ?: RangeStats()
    }
    val allCravings = remember(vm.dataRevision) { vm.repository.getCravings(3000) }
    val cravings30 = remember(allCravings, today) { CravingAnalytics.filter(allCravings, 30, today) }
    val sceneStats = remember(cravings30) { CravingAnalytics.sceneStats(cravings30) }
    val hours = remember(cravings30) { CravingAnalytics.hours(cravings30) }
    val goals = remember(vm.dataRevision) { vm.repository.getGoals() }
    val currentGoal = goals.firstOrNull { !it.isDone }
    val doneGoals = goals.count { it.isDone }
    val stage = growthStageFor(vm.growthPeakDays)
    val nextStage = nextGrowthStage(vm.growthPeakDays)
    val health = HealthRecovery.load(context)
    val overview = vm.snapshot.overview
    val planned = overview.anchor > now
    val elapsed = if (overview.anchor > 0 && now > overview.anchor) now - overview.anchor else 0L
    val nextNode = if (!planned) health.nextNode(elapsed) else null
    val todayStr = today.toString()
    val stepState = remember(vm.dataRevision, todayStr) { vm.repository.v3Get("dailyStep.$todayStr") }
    val stepIndex = remember(vm.dataRevision, todayStr) { vm.repository.v3Get("dailyStepIndex.$todayStr", "0").toIntOrNull() ?: 0 }
    val step = dailyStepFor(today, stepIndex.coerceIn(0, DAILY_STEPS.size - 1))
    val lastCelebrated = vm.repository.v3Get("lastCelebratedStage", "0").toIntOrNull() ?: 0

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        V3TopBar(
            title = "改变",
            subtitle = "上周 · ${lastStart.monthValue}/${lastStart.dayOfMonth}–${lastEnd.monthValue}/${lastEnd.dayOfMonth}",
        )
        // Weekly review is directly readable, not a directory card.
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = palette.heroTop,
            contentColor = palette.heroText,
        ) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                Text("上周回顾", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                Spacer(Modifier.height(5.dp))
                Text(reviewFacts(stats), style = MaterialTheme.typography.titleLarge, color = palette.heroText, fontWeight = FontWeight.SemiBold)
                val pattern = reviewPattern(stats)
                if (pattern != null) {
                    Spacer(Modifier.height(7.dp))
                    Text(pattern, style = MaterialTheme.typography.bodyMedium, color = palette.heroMuted)
                }
                if (prevStats.good > 0 && stats.good > prevStats.good) {
                    Spacer(Modifier.height(5.dp))
                    Text("比前一周多记了 ${stats.good - prevStats.good} 个无烟日。", style = MaterialTheme.typography.bodySmall, color = palette.heroMuted)
                }
                Spacer(Modifier.height(9.dp))
                Text("数据来自你自己的记录，只是观察，不是结论。", style = MaterialTheme.typography.labelSmall, color = palette.heroMuted)
            }
        }

        // Growth tree. It never withers and is never reduced by a slip.
        QuitCard(contentPadding = PaddingValues(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("你的成长", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${stage.name} · 第 ${stage.index + 1} 阶段", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = { onNavigate("display") }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("去展示 →") }
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GrowthTree(stageIndex = stage.index, modifier = Modifier.size(width = 118.dp, height = 104.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("已走过 ${GROWTH_STAGES.indexOf(stage).coerceAtLeast(0) + 1}/9 个阶段", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(3.dp))
                    Text(stage.motto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(7.dp))
                    if (nextStage != null) {
                        val span = (nextStage.minDays - stage.minDays).coerceAtLeast(1)
                        val within = (vm.growthPeakDays - stage.minDays).coerceIn(0, span)
                        ProgressLine(progress = within.toFloat() / span, height = 6.dp)
                        Spacer(Modifier.height(4.dp))
                        Text("再走 ${nextStage.minDays - vm.growthPeakDays} 个无烟日到「${nextStage.name}」", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text("这棵树的九个阶段都已走过。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(7.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("阶段只升不降。复吸不会掉级；它不是健康评分。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                TextButton(
                    onClick = { vm.putExtra("lastCelebratedStage", stage.index.toString()) },
                    contentPadding = PaddingValues(horizontal = 4.dp),
                ) { Text("ⓘ", style = MaterialTheme.typography.labelLarge) }
            }
        }

        // Today's one small step. Optional, no streak.
        QuitCard(color = palette.surfaceHigh, contentPadding = PaddingValues(16.dp)) {
            Text("今日一小步", style = MaterialTheme.typography.labelLarge, color = palette.success)
            Spacer(Modifier.height(5.dp))
            when (stepState) {
                "done" -> Text("✓ 做过了。今天又多了一片叶子。", style = MaterialTheme.typography.bodyLarge)
                "skipped" -> Text("今天先不做，也没关系。", style = MaterialTheme.typography.bodyLarge)
                else -> {
                    Text(step, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(7.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SoftButton("做过了", { vm.setDailyStepState(todayStr, "done") }, modifier = Modifier.weight(1f), height = 40.dp)
                        TextButton(onClick = { if (stepIndex < 3) vm.putExtra("dailyStepIndex.$todayStr", (stepIndex + 1).toString()) }) { Text("换一个", style = MaterialTheme.typography.labelMedium) }
                        TextButton(onClick = { vm.setDailyStepState(todayStr, "skipped") }) { Text("今天不做", style = MaterialTheme.typography.labelMedium) }
                    }
                }
            }
        }

        // One current wish. Other active wishes stay as candidates behind it.
        if (currentGoal == null) {
            QuitCard(onClick = { onNavigate("goals") }, contentPadding = PaddingValues(17.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Savings, null, tint = palette.accent, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("现在的心愿", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if (doneGoals > 0) "已经完成 $doneGoals 个心愿。再选一个想实现的吧。" else "选一个现在最想实现的心愿。", style = MaterialTheme.typography.bodyLarge)
                    }
                    Icon(Icons.Rounded.KeyboardArrowRight, "管理心愿", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            val completed = currentGoal.progress >= 0.999f
            QuitCard(onClick = { onNavigate("goals") }, contentPadding = PaddingValues(17.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(currentGoal.icon.ifBlank { "🎁" }, fontSize = 26.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("现在的心愿", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(currentGoal.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Text(if (completed) "可以实现了" else "${(currentGoal.progress * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = if (completed) palette.accent else palette.success)
                }
                Spacer(Modifier.height(8.dp))
                ProgressLine(currentGoal.progress)
                Spacer(Modifier.height(5.dp))
                Text(
                    if (completed) "已经攒够啦。点进来实现这个心愿，再选下一个。" else "预计已存到 ${formatMoney(currentGoal.saved, 0)} / ${formatMoney(currentGoal.amount, 0)} · 这是估算，不是实际账户余额。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Craving distribution summary (facts only).
        QuitCard(onClick = { onNavigate("stats") }, contentPadding = PaddingValues(17.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("烟瘾分布 · 近 30 天", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    val top = sceneStats.firstOrNull { it.count >= 3 }
                    val topHour = hours.firstOrNull { it.second >= 3 }
                    Text(
                        if (cravings30.isEmpty()) "还没有烟瘾记录。下一次烟瘾来时，按底部「烟瘾来了」记下来。"
                        else buildString {
                            append("${cravings30.size} 次记录 · 扛过 ${cravings30.count { it.resisted == 1 }} 次")
                            if (top != null) append(" · 常见场景：${top.scene}")
                            if (topHour != null) append(" · ${topHour.first}–${topHour.first + 1} 点")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.Rounded.KeyboardArrowRight, "查看完整分布", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Health: only the next headline node; the complete map is one tap away.
        QuitCard(onClick = { onNavigate("health_map") }, contentPadding = PaddingValues(17.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("身体的下一步", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(2.dp))
                    if (nextNode != null) {
                        Text("${nextNode.timeLabel} · ${nextNode.title}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(2.dp))
                        val isCurrent = elapsed >= (nextNode.startSec ?: 0L)
                        Text(if (isCurrent) "正在经历 · 证据等级 ${nextNode.evidence}" else "接下来 · 还需 ${v3Duration((nextNode.startSec ?: 0L) - elapsed)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(if (planned) "出发后，这里会出现下一条身体参考。" else "有明确时间参考的节点都已走过；长期获益仍在持续。", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(2.dp))
                        Text("每个人不同，按自己的感受和医生建议管理健康。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("查看全部", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Icon(Icons.Rounded.KeyboardArrowRight, "查看完整健康恢复地图", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Seven-day rhythm, presented as simple dots and one factual sentence.
        val rhythm = remember(vm.dataRevision, today) {
            (6 downTo 0).map { offset ->
                val d = today.minusDays(offset.toLong())
                val c = vm.repository.getCheckin(d.toString())
                Triple(d, if (c == null) 0 else if (c.smoked) 1 else 2, c?.count ?: 0)
            }
        }
        QuitCard(contentPadding = PaddingValues(17.dp)) {
            Text("你的节奏 · 最近 7 天", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(9.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                rhythm.forEach { (date, status, _) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(22.dp).clip(CircleShape).background(
                                when (status) {
                                    2 -> palette.success
                                    1 -> palette.accent
                                    else -> palette.outlineSoft
                                },
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (status == 0) Box(Modifier.size(12.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface))
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("${date.dayOfMonth}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(7.dp))
            val good = rhythm.count { it.second == 2 }
            val missing = rhythm.count { it.second == 0 }
            Text(if (rhythm.all { it.second == 0 }) "最近 7 天还没有记录。" else "最近 7 天：$good 天无烟，$missing 天未记录。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(18.dp))
    }
}

private fun reviewFacts(stats: RangeStats): String {
    if (stats.checked == 0 && stats.totalCravings == 0) return "上周没有留下记录，没关系。今天想记的时候，按一下就好。"
    return buildString {
        append("上周，你记下了 ${stats.good} 个无烟日")
        if (stats.resistedCount > 0) append("，扛过了 ${stats.resistedCount} 次烟瘾")
        append("。")
        if (stats.smokedCount > 0) append("有 ${stats.smokedCount} 次记录了吸烟，也没关系，它们仍在记录里。")
        if (stats.checked > 0) append("共记录了 ${stats.checked} 天。")
    }
}

private fun reviewPattern(stats: RangeStats): String? {
    val top = stats.topTriggers.firstOrNull()
    if (top != null && top.count >= 3) {
        val suggestion = sceneSuggestions(top.name).firstOrNull()
        return "“${top.name}”出现了 ${top.count} 次。" + (suggestion?.let { "下次可以试试：$it" } ?: "可以提前为这个场景准备一个小办法。")
    }
    return if (stats.checked == 0 && stats.totalCravings == 0) null else "下周也不必做得更多，想起时记一下就好。"
}

@Composable
internal fun GrowthTree(stageIndex: Int, modifier: Modifier = Modifier) {
    val palette = LocalQuitPalette.current
    val leaf = Color(0xFF5E9B78)
    val leafLight = Color(0xFF8FBD95)
    val trunk = Color(0xFF7B5A3F)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val baseX = w * 0.5f
        val ground = h * 0.93f
        val stage = stageIndex.coerceIn(0, 8)
        val trunkH = h * (0.22f + stage * 0.028f)
        // soft ground
        drawOval(color = leafLight.copy(alpha = 0.25f), topLeft = Offset(w * 0.22f, ground - h * 0.04f), size = androidx.compose.ui.geometry.Size(w * 0.56f, h * 0.10f))
        // trunk
        drawLine(trunk, Offset(baseX, ground), Offset(baseX, ground - trunkH), strokeWidth = (3f + stage * 0.45f), cap = StrokeCap.Round)
        if (stage >= 1) {
            // branches and leaf clusters grow with the stage. Stage 8 is a full, calm crown.
            val leafCount = 2 + stage * 2
            for (i in 0 until leafCount) {
                val angle = (-0.9f + (i % 5) * 0.45f) + (i / 5) * 0.17f
                val level = ground - trunkH * (0.45f + (i % 4) * 0.13f)
                val length = w * (0.13f + 0.012f * stage)
                val ex = baseX + kotlin.math.cos(angle) * length
                val ey = level + kotlin.math.sin(angle) * length * 0.45f
                drawLine(trunk.copy(alpha = 0.85f), Offset(baseX, level), Offset(ex, ey), strokeWidth = 2.2f, cap = StrokeCap.Round)
                drawCircle(if (i % 3 == 0) leafLight else leaf, radius = w * (0.033f + 0.004f * stage), center = Offset(ex, ey))
            }
            drawCircle(leaf, radius = w * 0.055f, center = Offset(baseX, ground - trunkH - h * 0.02f))
        } else {
            // first sprout
            drawOval(color = leafLight, topLeft = Offset(baseX - w * 0.02f, ground - trunkH - h * 0.07f), size = androidx.compose.ui.geometry.Size(w * 0.12f, h * 0.06f))
            drawOval(color = leaf, topLeft = Offset(baseX - w * 0.10f, ground - trunkH - h * 0.045f), size = androidx.compose.ui.geometry.Size(w * 0.12f, h * 0.06f))
        }
        drawCircle(palette.accent.copy(alpha = 0.7f), radius = 2.5f, center = Offset(baseX, ground - trunkH * 0.92f))
    }
}
