package com.quitsmook.app.ui.v3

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.CravingAnalytics
import com.quitsmook.app.data.HeatCell
import com.quitsmook.app.data.SceneCount
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.PillTag
import com.quitsmook.app.ui.components.ProgressLine
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.SegmentedControl
import com.quitsmook.app.ui.theme.LocalQuitPalette

@Composable
fun CravingStatsV3Screen(vm: AppViewModel, onBack: () -> Unit) {
    val palette = LocalQuitPalette.current
    val today = vm.repository.today(vm.now)
    val all = remember(vm.dataRevision) { vm.repository.getCravings(5000) }
    var rangeIndex by rememberSaveable { mutableIntStateOf(1) }
    val ranges = listOf(7, 30, 90, -1)
    val rangeLabels = listOf("7 天", "30 天", "90 天", "全部")
    val days = ranges[rangeIndex].takeIf { it > 0 }
    val items = remember(all, rangeIndex, today) { CravingAnalytics.filter(all, days, today) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var selectedCell by remember { mutableStateOf<HeatCell?>(null) }
    val known = items.count { it.resisted == 0 || it.resisted == 1 }
    val wins = items.count { it.resisted == 1 }
    val rate = if (known > 0) (100.0 * wins / known).toInt() else null

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp)) {
        V3TopBar(title = "烟瘾分布", subtitle = "看看你在哪些时刻、哪些场景最需要支持。", onBack = onBack)
        if (all.isNotEmpty()) SegmentedControl(options = rangeLabels, selectedIndex = rangeIndex, onSelected = { rangeIndex = it; selectedCell = null })
        Spacer(Modifier.height(7.dp))
        if (items.isNotEmpty()) SegmentedControl(options = listOf("分布", "场景与方法", "结果与趋势"), selectedIndex = tab, onSelected = { tab = it })
        Spacer(Modifier.height(9.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            if (items.isNotEmpty()) QuitCard(color = palette.sage, contentPadding = PaddingValues(14.dp)) {
                Text("${rangeLabels[rangeIndex]}：${items.size} 次记录 · 挺过 $wins 次", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.onSage)
                Spacer(Modifier.height(3.dp))
                Text(
                    if (known == 0) "未填结果的记录不计入抵抗率。" else "抵抗率 ${rate ?: 0}% · 按 $known 次已填结果计算",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSage.copy(alpha = 0.82f),
                )
            }
            if (items.isEmpty()) {
                QuitCard(contentPadding = PaddingValues(18.dp)) {
                    Text(if (all.isEmpty()) "这里可以一直留空" else "这段时间没有烟瘾记录", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(5.dp))
                    Text(if (all.isEmpty()) "没有烟瘾就不用记录。需要时，可以从首页直接进入三分钟缓冲。" else "以前的记录还在，随时可以回看。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (all.isNotEmpty()) androidx.compose.material3.TextButton({rangeIndex=3; selectedCell=null}) { Text("查看全部记录") }
                }
            } else if (tab == 0) {
                HeatmapSection(items, selectedCell) { selectedCell = it }
                SectionTitle("最常出现的时段")
                val hours = CravingAnalytics.hours(items)
                QuitCard(contentPadding = PaddingValues(15.dp)) {
                    if (hours.take(3).any { it.second >= 1 }) {
                        hours.take(3).forEach { (h, n) ->
                            Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${"%02d".format(h)}–${"%02d".format(h + 1)} 点", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(92.dp))
                                Text("$n 次", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            }
                        }
                        Text("仅统计已记录的时段。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else Text("记录还少，先不急着总结。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IntensitySection(items)
            } else if (tab == 1) {
                SectionTitle("主场景排行")
                QuitCard(contentPadding = PaddingValues(15.dp)) {
                    val scenes = CravingAnalytics.sceneStats(items)
                    if (scenes.isEmpty()) Text("还没有选过场景。下次记烟瘾时，顺手点一个就好。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else scenes.take(12).forEach { s ->
                        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(s.scene, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text("${s.count} 次", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(55.dp))
                            Text(if (s.known >= 3) "抵抗 ${(s.resistRate * 100).toInt()}%" else "样本少", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(82.dp))
                        }
                    }
                    Text("抵抗率只在有结果的同一场景记录 ≥3 次时显示；未选场景不计入排行。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SectionTitle("用过的应对方法")
                QuitCard(contentPadding = PaddingValues(15.dp)) {
                    val methods = CravingAnalytics.methodStats(items)
                    if (methods.isEmpty()) Text("这段时间没有记录应对方法。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else methods.take(10).forEach { m ->
                        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(m.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text("尝试 ${m.count} 次", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(72.dp))
                            Text(if (m.known >= 3) "扛过 ${(m.resistRate * 100).toInt()}%" else "样本少", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(82.dp))
                        }
                    }
                    Text("方法效果只反映你自己选过的应对，不代表因果。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                ResultComposition(items)
                SmokingQuantitySection(items)
                WeeklyTrend(items, today)
                DurationSection(items)
                InsightSection(items)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 3.dp))
}

@Composable
private fun HeatmapSection(items: List<com.quitsmook.app.data.CravingItem>, selected: HeatCell?, onSelect: (HeatCell?) -> Unit) {
    val palette = LocalQuitPalette.current
    val cells = remember(items) { CravingAnalytics.heat(items) }
    val lookup = remember(cells) { cells.associateBy { it.weekday * 100 + it.hour } }
    SectionTitle("24×7 分布 · 点一个格子看详情")
    QuitCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(34.dp))
            listOf("一", "二", "三", "四", "五", "六", "日").forEach {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        for (hour in 0..23) {
            Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("%02d".format(hour), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(30.dp))
                for (dow in 1..7) {
                    val cell = lookup[dow * 100 + hour] ?: HeatCell(dow, hour, 0)
                    val color = when {
                        cell.count <= 0 -> palette.track.copy(alpha = 0.55f)
                        cell.count == 1 -> palette.sage
                        cell.count == 2 -> Color(0xFF9AC5A6)
                        else -> Color(0xFF3E8067)
                    }
                    Box(
                        Modifier.weight(1f).height(19.dp).padding(1.dp).clip(RoundedCornerShape(4.dp)).background(color)
                            .then(if (cell.count > 0) Modifier.clickable { onSelect(if (selected == cell) null else cell) } else Modifier)
                            .then(if (selected == cell) Modifier.background(palette.accent.copy(alpha = 0.35f)) else Modifier),
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LegendSwatch(palette.track.copy(alpha = 0.55f), "无记录")
            LegendSwatch(palette.sage, "1 次")
            LegendSwatch(Color(0xFF9AC5A6), "2 次")
            LegendSwatch(Color(0xFF3E8067), "3 次+")
        }
        if (selected != null) {
            Spacer(Modifier.height(7.dp))
            val dow = listOf("", "周一", "周二", "周三", "周四", "周五", "周六", "周日")[selected.weekday]
            Text("$dow ${"%02d".format(selected.hour)}:00–${"%02d".format(selected.hour + 1)}:00 · ${selected.count} 次记录 · 扛过 ${selected.wins} 次 · 吸烟 ${selected.smoked} 次", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun LegendSwatch(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun IntensitySection(items: List<com.quitsmook.app.data.CravingItem>) {
    val before = IntArray(6); val after = IntArray(6)
    items.forEach { c -> c.intensity?.takeIf { it in 1..5 }?.let { before[it]++ }; c.intensityAfter?.takeIf { it in 1..5 }?.let { after[it]++ } }
    SectionTitle("强度分布（1–5）")
    QuitCard(contentPadding = PaddingValues(15.dp)) {
        if (before.sum() + after.sum() == 0) Text("还没记过强度。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else {
            for (label in listOf("开始时" to before, "结束后" to after)) {
                if (label.second.sum() == 0) continue
                Text(label.first, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                for (n in 1..5) {
                    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("$n", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(16.dp))
                        ProgressLine(progress = if (label.second.sum() > 0) label.second[n].toFloat() / label.second.sum() else 0f, modifier = Modifier.weight(1f), height = 7.dp)
                        Text(" ${label.second[n]}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(30.dp))
                    }
                }
                Spacer(Modifier.height(5.dp))
            }
            Text("空值不计入，也不按 0 处理；结束后强度只统计填过的人。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ResultComposition(items: List<com.quitsmook.app.data.CravingItem>) {
    val wins = items.count { it.resisted == 1 }; val smoked = items.count { it.resisted == 0 }; val unknown = items.size - wins - smoked
    SectionTitle("结果构成")
    QuitCard(contentPadding = PaddingValues(15.dp)) {
        val total = items.size.coerceAtLeast(1)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            V3Metric("扛过去", "$wins 次", Modifier.weight(1f))
            V3Metric("还是抽了", "$smoked 次", Modifier.weight(1f))
            V3Metric("未填结果", "$unknown 次", Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(6.dp))) {
            if (wins > 0) Box(Modifier.weight(wins.toFloat() / total).fillMaxSize().background(LocalQuitPalette.current.success))
            if (smoked > 0) Box(Modifier.weight(smoked.toFloat() / total).fillMaxSize().background(LocalQuitPalette.current.accent))
            if (unknown > 0) Box(Modifier.weight(unknown.toFloat() / total).fillMaxSize().background(LocalQuitPalette.current.track))
        }
        Spacer(Modifier.height(5.dp))
        Text("未知结果用中性色；抵抗率 = 扛过去 ÷ (扛过去 + 还是抽了)。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SmokingQuantitySection(items: List<com.quitsmook.app.data.CravingItem>) {
    val b = remember(items) { CravingAnalytics.dayCountBuckets(items) }
    val e = remember(items) { CravingAnalytics.episodeSummary(items) }
    val median = remember(items) { CravingAnalytics.dayCountMedian(items) }
    SectionTitle("烟瘾来袭时的吸烟数量")
    QuitCard(contentPadding = PaddingValues(15.dp)) {
        Text("本次之前，今天已抽（有记录 ${b.n} 条）", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(5.dp))
        if (b.n == 0) Text("还没有这组数量记录。旧记录保留为未记录。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else {
            listOf("0 支" to b.zero, "1 支" to b.one, "2–3 支" to b.twoToThree, "4–5 支" to b.fourToFive, "6 支及以上" to b.sixPlus).forEach { (label, n) ->
                Row(Modifier.padding(vertical = 2.dp)) {
                    Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(88.dp))
                    Text("$n 条", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (b.unknown > 0) Text("未记录 / 旧数据：${b.unknown} 条", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("中位数：${median?.let { if (it == it.toInt().toDouble()) it.toInt().toString() else "%.1f".format(it) } ?: "—"} 支", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(11.dp))
        Text("本次吸烟支数（仅『还是抽了』且有记录，n=${e.n}）", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(4.dp))
        if (e.n == 0) Text("还没有记录了支数的『还是抽了』。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else Text("合计 ${e.total} 支 · 平均 ${"%.1f".format(e.average)} 支/次 · 1 支 ${e.one} 次 / 2 支 ${e.two} 次 / 3 支及以上 ${e.threePlus} 次", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(4.dp))
        Text("这两个数不是同一个概念：前者是这次烟瘾之前当天已经抽了几支，后者是这一次又抽了几支。未填不按 0 计算。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WeeklyTrend(items: List<com.quitsmook.app.data.CravingItem>, today: java.time.LocalDate) {
    val weeks = remember(items, today) { CravingAnalytics.weeklyResist(items, today) }
    val palette = LocalQuitPalette.current
    SectionTitle("抵抗率趋势 · 最近 8 周")
    QuitCard(contentPadding = PaddingValues(15.dp)) {
        Row(Modifier.fillMaxWidth().height(100.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            weeks.forEach { w ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    if (w.known >= 3) {
                        Box(Modifier.fillMaxWidth().height((8 + 60 * w.resistRate).dp).clip(RoundedCornerShape(5.dp)).background(palette.success.copy(alpha = 0.82f)))
                        Spacer(Modifier.height(3.dp))
                        Text("${(w.resistRate * 100).toInt()}%", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = palette.success)
                    } else {
                        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(palette.outlineSoft))
                        Spacer(Modifier.height(3.dp))
                        Text("—", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(w.label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text("每周有结果的记录达到 3 条才显示比例；样本少的周不画成 0%。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DurationSection(items: List<com.quitsmook.app.data.CravingItem>) {
    val durations = items.map { it.durationSec }.filter { it > 0 }
    val median = CravingAnalytics.median(durations)
    SectionTitle("时长")
    QuitCard(contentPadding = PaddingValues(15.dp)) {
        if (median == null) Text("还没有有效的时长记录。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else Text("有效时长记录 ${durations.size} 条 · 中位数 ${(median / 60).toInt()} 分钟 ${(median % 60).toInt()} 秒。空值不按 0 计算。", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun InsightSection(items: List<com.quitsmook.app.data.CravingItem>) {
    val scenes = remember(items) { CravingAnalytics.sceneStats(items) }
    val hours = remember(items) { CravingAnalytics.hours(items) }
    val insights = ArrayList<String>()
    scenes.firstOrNull { it.count >= 3 }?.let { insights += "“${it.scene}”出现了 ${it.count} 次，是最常见的主场景。" }
    hours.firstOrNull { it.second >= 3 }?.let { insights += "${"%02d".format(it.first)}–${"%02d".format(it.first + 1)} 点共有 ${it.second} 次烟瘾记录。" }
    SectionTitle("这几条，来自你的记录")
    QuitCard(contentPadding = PaddingValues(15.dp)) {
        if (insights.isEmpty()) Text("记录还少，先不急着下结论。继续如实记就好。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else {
            insights.take(2).forEach { Text("· $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 3.dp)) }
            Spacer(Modifier.height(4.dp))
            Text("这只是你自己的记录，不是结论，也不是个人成功率预测。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
