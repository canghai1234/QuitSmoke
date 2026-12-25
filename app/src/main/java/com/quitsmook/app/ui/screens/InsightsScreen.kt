package com.quitsmook.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.NameCount
import com.quitsmook.app.data.RangeStats
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.CircularGauge
import com.quitsmook.app.ui.components.InfoBanner
import com.quitsmook.app.ui.components.PageHeading
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.ProgressLine
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.SegmentedControl
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.formatMoney
import com.quitsmook.app.ui.util.formatNumber
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InsightsScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onOpenReports: () -> Unit,
) {
    val palette = LocalQuitPalette.current
    val rangeDays = listOf(7, 30, 90, 365)
    val rangeLabels = listOf("7 天", "30 天", "90 天", "1 年")
    var rangeIndex by rememberSaveable { mutableIntStateOf(1) }
    var metricIndex by rememberSaveable { mutableIntStateOf(0) }
    val stats = remember(vm.dataRevision, rangeIndex) { vm.repository.getStats(rangeDays[rangeIndex], vm.now) }
    val metrics = listOf("烟瘾", "心情", "吸烟", "省钱")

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
            title = "数据趋势",
            subtitle = "让记录说话，但不让数字定义你。",
            onBack = onBack,
        )
        Spacer(Modifier.height(16.dp))
        SegmentedControl(rangeLabels, rangeIndex, { rangeIndex = it })
        Spacer(Modifier.height(15.dp))

        QuitCard(color = palette.sage, border = false, contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp)) {
            Text("累计预计节省", style = MaterialTheme.typography.labelMedium, color = palette.onSage.copy(alpha = 0.74f))
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    formatMoney(stats.moneySaved),
                    style = MaterialTheme.typography.displaySmall,
                    color = palette.onSage,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 3.dp)) {
                    Text(formatNumber(stats.cigarettesAvoided) + " 支", style = MaterialTheme.typography.titleMedium, color = palette.onSage)
                    Text("预计少吸", style = MaterialTheme.typography.labelSmall, color = palette.onSage.copy(alpha = 0.7f))
                }
            }
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(palette.onSage.copy(alpha = 0.16f)))
            Spacer(Modifier.height(13.dp))
            Row(Modifier.fillMaxWidth()) {
                SummaryMetric("无烟打卡", "${stats.good} 天", Modifier.weight(1f))
                SummaryMetric("打卡成功率", "${stats.successRate.roundToInt()}%", Modifier.weight(1f))
                SummaryMetric("成功抵抗", "${stats.resistedCount} 次", Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(17.dp))
        QuitCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
            Text("这一段的节奏", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text("每个柱代表一个时间节点 · 高度是这一节点的记录值", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            SegmentedControl(metrics, metricIndex, { metricIndex = it })
            Spacer(Modifier.height(15.dp))
            TrendChart(stats = stats, metricIndex = metricIndex, palette = palette)
            Spacer(Modifier.height(4.dp))
            Text(
                metricInsight(stats, metricIndex),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(14.dp))
        InfoBanner(icon = Icons.Rounded.Lightbulb, text = stats.insight, background = palette.goldSoft)

        Spacer(Modifier.height(17.dp))
        QuitCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
            Text("打卡习惯", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularGauge(
                    progress = (stats.successRate / 100.0).toFloat(),
                    size = 84.dp,
                    strokeWidth = 7.dp,
                    color = palette.success,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${stats.successRate.roundToInt()}%", style = MaterialTheme.typography.titleLarge)
                        Text("成功率", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "${stats.good} 个无烟日，${stats.smokedDays} 个吸烟日",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "已记录 ${stats.checked} 天，还有 ${stats.missing} 天留着空白。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(7.dp))
                    ProgressLine(progress = (stats.coverage / 100.0).toFloat(), color = palette.success, height = 6.dp)
                    Spacer(Modifier.height(4.dp))
                    Text("打卡覆盖率 ${stats.coverage.roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "成功率只统计已打卡的日子；漏打卡不会打断戒烟计时，也不会被当作吸烟。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(14.dp))
        QuitCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("烟瘾与应对", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "记录了 ${stats.totalCravings} 次烟瘾，成功抵抗 ${stats.resistedCount} 次。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(10.dp))
                CircularGauge(
                    progress = (stats.resistRate / 100.0).toFloat(),
                    size = 70.dp,
                    strokeWidth = 6.dp,
                    color = palette.accent,
                ) {
                    Text(
                        if (stats.known > 0) "${stats.resistRate.roundToInt()}%" else "—",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            if (stats.topTriggers.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("常见触发因素", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(7.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    stats.topTriggers.forEach { trigger -> CountTag(trigger.name, "${trigger.count} 次", palette.accentContainer, palette.onAccentContainer) }
                }
            }
            if (stats.hours.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text("最容易想抽烟的时段", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(7.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    stats.hours.forEach { hour -> CountTag(hour.name, "${hour.count} 次", palette.surfaceHigh, MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            if (stats.methods.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("真正帮到你的方法", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                stats.methods.take(4).forEachIndexed { index, method ->
                    if (index > 0) Spacer(Modifier.height(10.dp))
                    MethodRow(method)
                }
            }
            if (stats.topTriggers.isEmpty() && stats.methods.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("这一段时间没有烟瘾记录。继续保持自己的节奏，不必为了统计而记录。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            text = "查看阶段报告",
            onClick = onOpenReports,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SummaryMetric(label: String, value: String, modifier: Modifier = Modifier) {
    val palette = LocalQuitPalette.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = palette.onSage)
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.onSage.copy(alpha = 0.68f), textAlign = TextAlign.Center)
    }
}

@Composable
private fun TrendChart(stats: RangeStats, metricIndex: Int, palette: com.quitsmook.app.ui.theme.QuitPalette) {
    val chart = stats.chart
    if (chart.isEmpty()) {
        Text("这段时间还没有可显示的记录。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val rawValues: List<Float?> = when (metricIndex) {
        0 -> chart.map { it.count.toFloat() }
        1 -> chart.map { it.mood?.toFloat() }
        2 -> chart.map { it.smoked.toFloat() }
        else -> chart.map { it.money.toFloat() }
    }
    val maxValue = max(1f, rawValues.filterNotNull().maxOrNull() ?: 1f) * if (metricIndex == 1) 1f else 1.12f
    val color = when (metricIndex) {
        0 -> palette.accent
        1 -> palette.success
        2 -> palette.warning
        else -> palette.gold
    }
    val n = rawValues.size
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(154.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            rawValues.forEachIndexed { index, raw ->
                val value = raw ?: 0f
                val fraction = (value / maxValue).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier.weight(1f).fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Box(
                        modifier = Modifier
                            .height((max(if (value > 0f) 5f else 2f, fraction * 138f)).dp)
                            .fillMaxWidth(if (n > 18) 0.58f else 0.5f)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(if (raw == null || value <= 0f) palette.track else color),
                    )
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        val axisIndices = listOf(0, n / 3, n * 2 / 3, n - 1).distinct()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            axisIndices.forEach { index ->
                Text(
                    chart[index].label.takeLast(5),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun metricInsight(stats: RangeStats, metricIndex: Int): String = when (metricIndex) {
    0 -> "本期共记录 ${stats.totalCravings} 次烟瘾，成功抵抗 ${stats.resistedCount} 次；结果未知的记录不计入抵抗率。"
    1 -> "平均心情 ${stats.mood?.let { String.format(Locale.US, "%.1f", it) } ?: "—"} / 5。它是你愿意留下的感受，不是绩效。"
    2 -> "本期吸烟打卡合计 ${stats.smokedCount} 支，涉及 ${stats.smokedDays} 个打卡日。"
    else -> "柱高表示截至每个时间节点的累计预计节省；当前为 ${formatMoney(stats.moneySaved)}。"
}

@Composable
private fun CountTag(text: String, count: String, background: Color, foreground: Color) {
    Surface(shape = RoundedCornerShape(50), color = background, contentColor = foreground) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(text, style = MaterialTheme.typography.labelMedium)
            Text(count, style = MaterialTheme.typography.labelSmall, color = foreground.copy(alpha = 0.68f))
        }
    }
}

@Composable
private fun MethodRow(method: NameCount) {
    val palette = LocalQuitPalette.current
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(method.name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(
                if (method.count > 0) "${method.wins} / ${method.count} 次没吸烟" else "—",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(5.dp))
        ProgressLine(
            progress = if (method.count > 0) method.wins.toFloat() / method.count else 0f,
            color = palette.success,
            height = 5.dp,
        )
    }
}
