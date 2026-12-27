package com.quitsmook.app.ui.v3

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quitsmook.app.data.Checkin
import com.quitsmook.app.data.CravingItem
import com.quitsmook.app.data.DayDetail
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.IconRoundButton
import com.quitsmook.app.ui.components.PillTag
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.QuitTextField
import com.quitsmook.app.ui.components.SegmentedControl
import com.quitsmook.app.ui.components.SoftButton
import com.quitsmook.app.ui.screens.CravingSheet
import com.quitsmook.app.ui.theme.LocalQuitPalette
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil

@Composable
fun FootprintsV3Screen(vm: AppViewModel, onBack: () -> Unit, onOpenCraving: () -> Unit, onOpenStats: () -> Unit) {
    val today = vm.repository.today(vm.now)
    val todayStr = today.toString()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var selectedDate by rememberSaveable { mutableStateOf(vm.selectedDate ?: todayStr) }
    androidx.compose.runtime.LaunchedEffect(Unit) { vm.selectedDate = null }
    var monthText by rememberSaveable { mutableStateOf(selectedDate.take(7)) }
    val month = runCatching { YearMonth.parse(monthText) }.getOrDefault(YearMonth.from(today))
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("全部") }
    val firstDate = remember(vm.dataRevision) {
        vm.repository.getQuitSessions().minOfOrNull { vm.repository.dateAt(it.startTs) } ?: todayStr
    }
    var editingCheckin by rememberSaveable { mutableStateOf(false) }
    var editingCraving by remember { mutableStateOf<CravingItem?>(null) }
    val wide = LocalConfiguration.current.screenWidthDp >= 840

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp)) {
        com.quitsmook.app.ui.v4.V4TopBar("全部记录", onBack = onBack)
        Spacer(Modifier.height(4.dp))
        SegmentedControl(options = listOf("日历", "日记", "烟瘾"), selectedIndex = tab, onSelected = { tab = it })
        Spacer(Modifier.height(10.dp))
        when (tab) {
            0 -> CalendarTab(
                vm = vm,
                month = month,
                today = today,
                selectedDate = selectedDate,
                onSelectDate = { selectedDate = it },
                onMoveMonth = { monthText = it.toString() },
                onEdit = {
                    if (selectedDate in firstDate..todayStr) editingCheckin = true
                    else vm.notifyUser("只能记录计划开始到今天之间的日期")
                },
                wide = wide,
            )
            1 -> DiaryTab(vm = vm, query = query, onQuery = { query = it }, onOpenDay = { date ->
                monthText = YearMonth.from(LocalDate.parse(date)).toString()
                selectedDate = date
                tab = 0
            })
            else -> CravingsTab(
                vm = vm,
                filter = filter,
                onFilter = { filter = it },
                onOpenCraving = onOpenCraving,
                onOpenStats = onOpenStats,
                onEdit = { editingCraving = it },
            )
        }
    }
    if (tab == 0 && editingCheckin) {
        com.quitsmook.app.ui.coast.CountSheet(vm, selectedDate, false, { editingCheckin = false })
    }
    editingCraving?.let { item ->
        CravingSheet(
            vm = vm,
            existing = item,
            initialTs = item.ts,
            initialDuration = item.durationSec,
            initialOutcome = item.resisted,
            onDismiss = { editingCraving = null },
            onSaved = { editingCraving = null },
        )
    }
}

@Composable
private fun CalendarTab(
    vm: AppViewModel,
    month: YearMonth,
    today: LocalDate,
    selectedDate: String,
    onSelectDate: (String) -> Unit,
    onMoveMonth: (YearMonth) -> Unit,
    onEdit: () -> Unit,
    wide: Boolean,
) {
    val todayStr = today.toString()
    val checkins = remember(vm.dataRevision, month) { vm.repository.getMonthCheckins(month.year, month.monthValue).associateBy { it.date } }
    val detail = remember(vm.dataRevision, selectedDate) { vm.repository.getDayDetail(selectedDate) }
    if (wide) {
        Row(Modifier.fillMaxSize().padding(bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(Modifier.weight(1.08f).verticalScroll(rememberScrollState())) {
                CalendarMonthPane(month, today, checkins, selectedDate, onSelectDate, onMoveMonth)
            }
            Column(Modifier.weight(0.92f).verticalScroll(rememberScrollState())) {
                Text("当天记录", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                CalendarDayCard(detail, selectedDate, onEdit)
                Spacer(Modifier.height(8.dp))
                Text("点左侧日期可切换查看；这一天仍可补记或修改。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    } else {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 18.dp)) {
            CalendarMonthPane(month, today, checkins, selectedDate, onSelectDate, onMoveMonth)
            Spacer(Modifier.height(8.dp))
            CalendarDayCard(detail, selectedDate, onEdit)
        }
    }
}

@Composable
private fun CalendarMonthPane(
    month: YearMonth,
    today: LocalDate,
    checkins: Map<String, Checkin>,
    selectedDate: String,
    onSelectDate: (String) -> Unit,
    onMoveMonth: (YearMonth) -> Unit,
) {
    val palette = LocalQuitPalette.current
    val todayStr = today.toString()
    val thisMonth = YearMonth.from(today)
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconRoundButton(Icons.Rounded.ChevronLeft, { onMoveMonth(month.minusMonths(1)) }, "上个月")
            Text("${month.year}年${month.monthValue}月", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            IconRoundButton(Icons.Rounded.ChevronRight, { onMoveMonth(month.plusMonths(1)) }, "下个月", enabled = month < thisMonth)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 3.dp)) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        Spacer(Modifier.height(2.dp))
        val leading = month.atDay(1).dayOfWeek.value - 1
        val totalCells = leading + month.lengthOfMonth()
        val rows = ceil(totalCells / 7.0).toInt()
        for (row in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (col in 0..6) {
                    val day = row * 7 + col - leading + 1
                    if (day in 1..month.lengthOfMonth()) {
                        val date = month.atDay(day)
                        val dateStr = date.toString()
                        DayCell(
                            date = date,
                            today = today,
                            isToday = dateStr == todayStr,
                            selected = dateStr == selectedDate,
                            checkin = checkins[dateStr],
                            onSelect = { onSelectDate(dateStr) },
                        )
                    } else Spacer(Modifier.weight(1f).aspectRatio(1f))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LegendDot(palette.success, "无烟")
            LegendDot(palette.accent, "吸烟")
            LegendDot(palette.outlineSoft, "未记录")
            Spacer(Modifier.weight(1f))
            if (month != thisMonth) TextButton(onClick = { onMoveMonth(thisMonth) }, contentPadding = PaddingValues(0.dp)) { Text("回到本月") }
        }
    }
}

@Composable
private fun CalendarDayCard(detail: DayDetail, selectedDate: String, onEdit: () -> Unit) {
    val date = runCatching { LocalDate.parse(selectedDate) }.getOrNull()
    val pretty = date?.format(DateTimeFormatter.ofPattern("M月d日 EEE", Locale.CHINA)) ?: selectedDate
    QuitCard(contentPadding = PaddingValues(17.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(pretty, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                when {
                    detail.checkin == null -> Text("这一天还没有记录。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    detail.checkin.smoked -> Text("今天已如实记下：${detail.checkin.count} 支。", style = MaterialTheme.typography.bodyLarge)
                    else -> Text("这一天，选择了无烟。", style = MaterialTheme.typography.bodyLarge)
                }
            }
            TextButton(onClick = onEdit) { Text(if (detail.checkin == null) "补记这一天" else "修改") }
        }
        if (detail.checkin?.note.orEmpty().isNotBlank()) {
            Spacer(Modifier.height(7.dp))
            Text("“${detail.checkin?.note}”", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
        if (detail.cravings.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            val eventSmoke = detail.cravings.filter { it.resisted == 0 }.sumOf { it.count ?: 0 }
            Text("烟瘾 ${detail.cravings.size} 条" + if (eventSmoke > 0) " · 记录吸烟 $eventSmoke 支" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (detail.checkin != null && detail.checkin.smoked) {
            Spacer(Modifier.height(6.dp))
            Text("今天的预计节省会按实际吸烟量估算；累计无烟日与成长阶段不会因此收回。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.DayCell(date: LocalDate, today: LocalDate, isToday: Boolean, selected: Boolean, checkin: Checkin?, onSelect: () -> Unit) {
    val palette = LocalQuitPalette.current
    val future = date > today
    val bg = when {
        selected -> MaterialTheme.colorScheme.primaryContainer
        checkin != null && checkin.smoked -> palette.accentContainer.copy(alpha = 0.55f)
        checkin != null -> palette.sage.copy(alpha = 0.7f)
        else -> Color.Transparent
    }
    val dot = when {
        checkin == null -> palette.outlineSoft
        checkin.smoked -> palette.accent
        else -> palette.success
    }
    Box(
        modifier = Modifier
            .weight(1f)
            .aspectRatio(1f)
            .padding(3.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(bg)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(15.dp))
            .clickable(enabled = !future, role = Role.Button, onClick = onSelect)
            .semantics { contentDescription = "${date.monthValue}月${date.dayOfMonth}日${if (isToday) "，今天" else ""}${if (checkin == null) "，未记录" else if (checkin.smoked) "，吸烟" else "，无烟"}" },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isToday || selected) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    future -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    isToday -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
            if (!future) {
                Box(Modifier.size(4.dp).clip(CircleShape).background(dot))
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DiaryTab(vm: AppViewModel, query: String, onQuery: (String) -> Unit, onOpenDay: (String) -> Unit) {
    val entries = remember(vm.dataRevision, query) { vm.repository.searchDiary(query.trim(), 500) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 18.dp)) {
        QuitTextField(value = query, onValueChange = onQuery, placeholder = "搜一段日记…", label = null)
        Spacer(Modifier.height(6.dp))
        Text("找到 ${entries.size} 条" + if (query.isNotBlank()) " · “${query}”" else " · 共 ${entries.size} 条", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        if (entries.isEmpty()) {
            QuitCard { Text(if (query.isBlank()) "这里会留下你写给自己的话。" else "没找到，换个短一点的词试试。", style = MaterialTheme.typography.bodyLarge) }
            if (query.isNotBlank()) TextButton(onClick = { onQuery("") }) { Text("清空搜索") }
        } else {
            entries.forEach { entry ->
                QuitCard(onClick = { onOpenDay(entry.date) }, contentPadding = PaddingValues(16.dp), modifier = Modifier.padding(bottom = 9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(entry.date, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (entry.mood != null) Text("心情 ${entry.mood}/5", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(entry.note, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    if (!entry.smoked) {
                        Spacer(Modifier.height(4.dp))
                        Text("这一天，选择了无烟。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun CravingsTab(
    vm: AppViewModel,
    filter: String,
    onFilter: (String) -> Unit,
    onOpenCraving: () -> Unit,
    onOpenStats: () -> Unit,
    onEdit: (CravingItem) -> Unit,
) {
    val palette = LocalQuitPalette.current
    val all = remember(vm.dataRevision) { vm.repository.getCravings(1500) }
    val list = remember(all, filter) {
        when (filter) {
            "缓过来了" -> all.filter { it.resisted == 1 }
            "还是抽了" -> all.filter { it.resisted == 0 }
            "未填结果" -> all.filter { it.resisted == null || it.resisted < 0 }
            else -> all
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SoftButton("缓一缓", onOpenCraving, modifier = Modifier.weight(1f), height = 44.dp)
            TextButton(onClick = onOpenStats, modifier = Modifier.height(44.dp)) { Text("查看统计 →") }
        }
        Spacer(Modifier.height(6.dp))
        if (all.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("全部", "缓过来了", "还是抽了", "未填结果").forEach { label ->
                PillTag(text = label, selected = filter == label, onClick = { onFilter(label) })
            }
        }
        Spacer(Modifier.height(10.dp))
        if (list.isEmpty()) {
            QuitCard(contentPadding = PaddingValues(18.dp)) {
                Text(
                    if (all.isEmpty()) "没有烟瘾时，这里可以留空。需要时点「缓一缓」，结束后再决定是否记录。" else "这个筛选下还没有记录。",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            if (all.isNotEmpty()) TextButton(onClick = { onFilter("全部") }) { Text("看全部记录") }
        } else {
            list.forEach { item ->
                val scene = item.mainScene ?: item.triggers.firstOrNull()
                QuitCard(onClick = { onEdit(item) }, contentPadding = PaddingValues(15.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when (item.resisted) {
                                1 -> "缓过来了"
                                0 -> "还是抽了 · ${item.count ?: 1} 支"
                                else -> "未填结果"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (item.resisted == 0) palette.accent else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Text(v3DateTime(item.ts), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(4.dp))
                    val meta = listOfNotNull(
                        scene?.takeIf { it.isNotBlank() }?.let { "场景 · $it" },
                        item.intensity?.let { "强度 $it/5" },
                        item.todayCount?.let { "本次前今天已抽 $it 支" },
                    ).joinToString("   ")
                    if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (item.note.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(item.note, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
