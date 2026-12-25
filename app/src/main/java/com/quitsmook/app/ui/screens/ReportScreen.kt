package com.quitsmook.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.RangeStats
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.HeroBackdrop
import com.quitsmook.app.ui.components.IconRoundButton
import com.quitsmook.app.ui.components.InfoBanner
import com.quitsmook.app.ui.components.PageHeading
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.SegmentedControl
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.formatMoney
import com.quitsmook.app.ui.util.formatNumber
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ReportScreen(vm: AppViewModel, onBack: () -> Unit) {
    val palette = LocalQuitPalette.current
    val today = remember(vm.now / 60_000L) {
        Instant.ofEpochSecond(vm.now).atZone(ZoneId.systemDefault()).toLocalDate()
    }
    var typeIndex by rememberSaveable { mutableIntStateOf(0) }
    var anchorEpochDay by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    val anchor = LocalDate.ofEpochDay(anchorEpochDay)

    fun periodStart(type: Int, a: LocalDate): LocalDate = when (type) {
        0 -> a.minusDays((a.dayOfWeek.value - 1).toLong())
        1 -> a.withDayOfMonth(1)
        else -> LocalDate.of(a.year, 1, 1)
    }

    fun periodEnd(start: LocalDate, type: Int): LocalDate = when (type) {
        0 -> minOf(start.plusDays(6), today)
        1 -> minOf(start.plusMonths(1).minusDays(1), today)
        else -> minOf(start.plusYears(1).minusDays(1), today)
    }

    val start = periodStart(typeIndex, anchor)
    val end = periodEnd(start, typeIndex)
    val nextStart = when (typeIndex) {
        0 -> start.plusDays(7)
        1 -> start.plusMonths(1)
        else -> start.plusYears(1)
    }
    val canGoNext = nextStart <= today
    val currentStart = periodStart(typeIndex, today)
    val report = remember(vm.dataRevision, typeIndex, anchorEpochDay) {
        when (typeIndex) {
            0 -> vm.repository.getWeeklyReport(anchor.toString(), vm.now)
            1 -> vm.repository.getMonthlyReport(start.year, start.monthValue, vm.now)
            else -> vm.repository.getAnnualReport(start.year, vm.now)
        }
    }

    fun goPrevious() {
        anchorEpochDay = when (typeIndex) {
            0 -> start.minusDays(7).toEpochDay()
            1 -> start.minusMonths(1).toEpochDay()
            else -> start.minusYears(1).toEpochDay()
        }
    }

    fun goNext() {
        if (canGoNext) anchorEpochDay = nextStart.toEpochDay()
    }

    val fmtFull = DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)
    val fmtShort = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
    val periodLabel = when (typeIndex) {
        0 -> "${start.format(fmtFull)} – ${end.format(fmtShort)}"
        1 -> "${start.year}年${start.monthValue}月"
        else -> "${start.year}年"
    }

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
            title = "阶段报告",
            subtitle = "定期回看，是为了看见自己走了多远。",
            onBack = onBack,
        )
        Spacer(Modifier.height(16.dp))
        SegmentedControl(listOf("周报", "月报", "年报"), typeIndex, { typeIndex = it })
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconRoundButton(Icons.Rounded.ChevronLeft, ::goPrevious, "上一期", size = 40.dp)
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(periodLabel, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                if (start != currentStart) {
                    Text(
                        "回到今天",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clickable { anchorEpochDay = today.toEpochDay() },
                    )
                }
            }
            IconRoundButton(Icons.Rounded.ChevronRight, ::goNext, "下一期", size = 40.dp, enabled = canGoNext)
        }
        Spacer(Modifier.height(14.dp))

        if (report == null) {
            QuitCard {
                Text("这一期暂时没有可显示的数据。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            ReportHero(report, typeIndex)
            Spacer(Modifier.height(15.dp))
            QuitCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
                Text("这一期的足迹", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    ReportTile("无烟日", "${report.good} 天", palette.sage, palette.onSage, Modifier.weight(1f))
                    ReportTile("吸烟打卡", "${report.smokedDays} 天", palette.accentContainer, palette.onAccentContainer, Modifier.weight(1f))
                }
                Spacer(Modifier.height(9.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    ReportTile("未打卡", "${report.missing} 天", palette.surfaceHigh, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    ReportTile("打卡成功率", "${report.successRate.roundToInt()}%", palette.goldSoft, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                }
                Spacer(Modifier.height(13.dp))
                Text(
                    "已记录 ${report.good} 个无烟日，打卡覆盖率 ${report.coverage.roundToInt()}%。" +
                        (report.mood?.let { " 平均心情 ${String.format(Locale.US, "%.1f", it)} / 5。" } ?: " 这一期还没有留下心情。"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(13.dp))
            QuitCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
                Text("烟瘾、呼吸与坚持", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    ReportTile("烟瘾记录", "${report.totalCravings} 次", palette.surfaceHigh, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    ReportTile("成功抵抗", "${report.resistedCount} 次", palette.sage, palette.onSage, Modifier.weight(1f))
                }
                Spacer(Modifier.height(9.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    ReportTile("呼吸练习", "${report.breaths} 次", palette.sage, palette.onSage, Modifier.weight(1f))
                    ReportTile("新增徽章", "${report.newBadges} 枚", palette.goldSoft, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                }
                Spacer(Modifier.height(13.dp))
                Text(
                    if (report.breathSeconds > 0) "呼吸练习累计 ${report.breathSeconds / 60} 分钟。" + if (report.known > 0) " 烟瘾抵抗率 ${report.resistRate.roundToInt()}%。" else ""
                    else "这一期没有记录呼吸练习；下一次烟瘾来时，可以回来跟着圆点慢慢呼吸。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(13.dp))
            InfoBanner(icon = Icons.Rounded.Lightbulb, text = report.insight, background = palette.goldSoft)

            Spacer(Modifier.height(13.dp))
            QuitCard(color = palette.sage, border = false, contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
                Text("给下一期的自己", style = MaterialTheme.typography.labelLarge, color = palette.onSage)
                Spacer(Modifier.height(6.dp))
                Text(
                    "不必把每一天都过成满分。愿意回来看看这些记录，就已经是在认真对待自己。",
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.onSage,
                )
            }
        }
    }
}

@Composable
private fun ReportHero(report: RangeStats, typeIndex: Int) {
    val palette = LocalQuitPalette.current
    HeroBackdrop(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 21.dp, vertical = 20.dp)) {
            Text(
                when (typeIndex) {
                    0 -> "WEEKLY REFLECTION"
                    1 -> "MONTHLY REFLECTION"
                    else -> "YEARLY REFLECTION"
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.heroMuted,
                letterSpacing = 1.2.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text("这段时间，\n你认真生活过。", style = MaterialTheme.typography.headlineMedium, color = palette.heroText)
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("预计节省", style = MaterialTheme.typography.labelSmall, color = palette.heroMuted)
                    Text(formatMoney(report.moneySaved), style = MaterialTheme.typography.displaySmall, color = palette.heroText, maxLines = 1)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${formatNumber(report.cigarettesAvoided)} 支", style = MaterialTheme.typography.titleMedium, color = palette.heroText)
                    Spacer(Modifier.height(2.dp))
                    Text("预计少吸", style = MaterialTheme.typography.labelSmall, color = palette.heroMuted)
                }
            }
        }
    }
}

@Composable
private fun ReportTile(label: String, value: String, background: androidx.compose.ui.graphics.Color, foreground: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = background,
        contentColor = foreground,
    ) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = foreground.copy(alpha = 0.7f))
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, color = foreground)
        }
    }
}
