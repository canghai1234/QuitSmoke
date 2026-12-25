package com.quitsmook.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.Checkin
import com.quitsmook.app.data.DayDetail
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.EmptyState
import com.quitsmook.app.ui.components.IconRoundButton
import com.quitsmook.app.ui.components.MoodEmojis
import com.quitsmook.app.ui.components.PageHeading
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.QuitTextField
import com.quitsmook.app.ui.components.SegmentedControl
import com.quitsmook.app.ui.components.SoftButton
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.formatChinese
import com.quitsmook.app.ui.util.formatShort
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun JournalScreen(vm: AppViewModel) {
    val palette = LocalQuitPalette.current
    val now = vm.now
    val today = remember(now / 60_000L) {
        Instant.ofEpochSecond(now).atZone(ZoneId.systemDefault()).toLocalDate()
    }
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    var monthText by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    var selectedDate by rememberSaveable { mutableStateOf(today.toString()) }
    var query by rememberSaveable { mutableStateOf("") }
    var sheetDate by remember { mutableStateOf<String?>(null) }
    val month = remember(monthText) { runCatching { YearMonth.parse(monthText) }.getOrDefault(YearMonth.from(today)) }
    val currentMonth = YearMonth.from(today)
    val monthCheckins = remember(vm.dataRevision, month) {
        vm.repository.getMonthCheckins(month.year, month.monthValue).associateBy { it.date }
    }
    val detail = remember(vm.dataRevision, selectedDate) { vm.repository.getDayDetail(selectedDate) }
    val diaryEntries = remember(vm.dataRevision, query) { vm.repository.searchDiary(query) }
    val monthGood = monthCheckins.values.count { !it.smoked }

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
            title = "足迹",
            subtitle = "记录不是打卡任务，是写给自己的回声。",
            trailing = {
                Surface(shape = RoundedCornerShape(18.dp), color = palette.sage, contentColor = palette.onSage) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("${vm.snapshot.overview.currentStreak}", style = MaterialTheme.typography.titleLarge)
                        Text("连续无烟", style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
        )
        Spacer(Modifier.height(16.dp))
        SegmentedControl(listOf("日历", "日记"), tabIndex, { tabIndex = it })
        Spacer(Modifier.height(16.dp))

        if (tabIndex == 0) {
            QuitCard(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 15.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconRoundButton(
                        icon = Icons.Rounded.ChevronLeft,
                        onClick = {
                            val next = month.minusMonths(1)
                            monthText = next.toString()
                            selectedDate = if (next == currentMonth) today.toString() else next.atDay(1).toString()
                        },
                        contentDescription = "上个月",
                        size = 38.dp,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "${month.year}年${month.monthValue}月",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Spacer(Modifier.height(2.dp))
                        if (month != currentMonth) {
                            Text(
                                "回到本月",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                                    monthText = currentMonth.toString()
                                    selectedDate = today.toString()
                                }.padding(horizontal = 5.dp, vertical = 3.dp),
                            )
                        } else {
                            Text("本月", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconRoundButton(
                        icon = Icons.Rounded.ChevronRight,
                        onClick = {
                            val next = month.plusMonths(1)
                            if (next <= currentMonth) {
                                monthText = next.toString()
                                selectedDate = if (next == currentMonth) today.toString() else next.atDay(1).toString()
                            }
                        },
                        contentDescription = "下个月",
                        size = 38.dp,
                        enabled = month < currentMonth,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth()) {
                    listOf("一", "二", "三", "四", "五", "六", "日").forEach { dayName ->
                        Text(
                            dayName,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                val offset = month.atDay(1).dayOfWeek.value - 1
                val totalCells = offset + month.lengthOfMonth()
                val rowCount = (totalCells + 6) / 7
                for (row in 0 until rowCount) {
                    Row(Modifier.fillMaxWidth()) {
                        for (column in 0..6) {
                            val cell = row * 7 + column
                            val dayOfMonth = cell - offset + 1
                            val date = if (dayOfMonth in 1..month.lengthOfMonth()) month.atDay(dayOfMonth) else null
                            Box(modifier = Modifier.weight(1f).height(48.dp), contentAlignment = Alignment.Center) {
                                if (date != null) {
                                    val dateStr = date.toString()
                                    val checkin = monthCheckins[dateStr]
                                    val isSelected = dateStr == selectedDate
                                    val isToday = date == today
                                    val isFuture = date > today
                                    val fill = when {
                                        checkin?.smoked == false -> palette.sage
                                        checkin?.smoked == true -> palette.accentContainer
                                        isSelected -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                        else -> Color.Transparent
                                    }
                                    Column(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(fill)
                                            .then(if (isSelected) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                                            .clickable(enabled = !isFuture) {
                                                selectedDate = dateStr
                                            }
                                            .alpha(if (isFuture) 0.32f else 1f),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            dayOfMonth.toString(),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = when {
                                                checkin?.smoked == false -> palette.onSage
                                                checkin?.smoked == true -> palette.onAccentContainer
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 1.dp)
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        checkin == null -> Color.Transparent
                                                        checkin.smoked -> palette.accent
                                                        else -> palette.success
                                                    },
                                                ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(7.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LegendDot(palette.sage, palette.success, "无烟")
                    Spacer(Modifier.width(14.dp))
                    LegendDot(palette.accentContainer, palette.accent, "吸烟")
                    Spacer(Modifier.width(14.dp))
                    LegendDot(Color.Transparent, palette.outlineSoft, "未记录")
                }
                if (monthGood > 0) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "这个月已记下 $monthGood 个无烟日",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            DayDetailCard(
                detail = detail,
                today = today.toString(),
                onEdit = { sheetDate = selectedDate },
            )
        } else {
            QuitTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = "搜索日记里的某个词…",
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (query.isBlank()) "共 ${diaryEntries.size} 篇有文字的记录" else "找到 ${diaryEntries.size} 篇与「${query.trim()}」有关的记录",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            if (diaryEntries.isEmpty()) {
                QuitCard {
                    EmptyState(
                        icon = Icons.Rounded.MenuBook,
                        title = if (query.isBlank()) "还没有写下日记" else "没有找到匹配的日记",
                        text = if (query.isBlank()) "打卡时写下的那句话，会留在这里。它不必漂亮，只要真实。" else "换一个更短的关键词，或者回到日历看看那些有记录的日子。",
                    )
                    if (query.isNotBlank()) {
                        SoftButton(text = "清空搜索", onClick = { query = "" }, modifier = Modifier.fillMaxWidth())
                    }
                }
            } else {
                diaryEntries.forEachIndexed { index, entry ->
                    if (index > 0) Spacer(Modifier.height(10.dp))
                    DiaryCard(entry) {
                        val date = runCatching { LocalDate.parse(entry.date) }.getOrNull()
                        if (date != null) {
                            monthText = YearMonth.from(date).toString()
                            selectedDate = entry.date
                            tabIndex = 0
                        }
                    }
                }
            }
        }
    }

    sheetDate?.let { date ->
        val current = remember(sheetDate, vm.dataRevision) { vm.repository.getCheckin(date) }
        CheckinSheet(
            vm = vm,
            date = date,
            existing = current,
            onDismiss = { sheetDate = null },
            onSaved = { sheetDate = null },
        )
    }
}

@Composable
private fun LegendDot(fill: Color, dot: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(16.dp).clip(CircleShape).background(fill).border(1.dp, dot.copy(alpha = 0.55f), CircleShape),
        )
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DayDetailCard(detail: DayDetail, today: String, onEdit: () -> Unit) {
    val palette = LocalQuitPalette.current
    val date = runCatching { LocalDate.parse(detail.date) }.getOrNull()
    val checkin = detail.checkin
    val isToday = detail.date == today
    QuitCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (date != null) date.formatChinese() else detail.date,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    when {
                        checkin == null -> "这一天，还留着空白"
                        checkin.smoked -> "如实记下了这一天"
                        else -> "这一天，选择了无烟"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
            if (checkin != null) {
                if (checkin.mood != null) {
                    Text(MoodEmojis[checkin.mood - 1], fontSize = 28.sp)
                    Spacer(Modifier.width(6.dp))
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (checkin.smoked) palette.accentContainer else palette.sage,
                    contentColor = if (checkin.smoked) palette.onAccentContainer else palette.onSage,
                ) {
                    Text(
                        if (checkin.smoked) "吸烟 ${checkin.count} 支" else "无烟",
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (checkin == null) {
            Text(
                if (isToday) "还没关系，现在记下就好。一条真实的记录，会让明天的自己更了解今天。"
                else "漏记不会打断你的戒烟计时，也不会自动算作吸烟。想补记时，随时可以。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            if (checkin.note.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surfaceHigh,
                    border = androidx.compose.foundation.BorderStroke(1.dp, palette.outlineSoft.copy(alpha = 0.6f)),
                ) {
                    Text(
                        "“${checkin.note}”",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (checkin.cravingLevel != null) {
                    EventPill("烟瘾强度 ${checkin.cravingLevel}/5")
                }
                if (detail.cravings.isNotEmpty()) EventPill("烟瘾记录 ${detail.cravings.size} 次")
                if (detail.breathing.isNotEmpty()) EventPill("呼吸练习 ${detail.breathing.size} 次")
            }
            if (checkin.cravingLevel == null && detail.cravings.isEmpty() && detail.breathing.isEmpty()) {
                Text("没有额外记录。平平稳稳的一天，也很好。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(15.dp))
        if (checkin == null) {
            PrimaryButton(
                text = if (isToday) "记录今天" else "补记这一天",
                onClick = onEdit,
                icon = Icons.Rounded.EditNote,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            SoftButton(
                text = "编辑这一天的记录",
                onClick = onEdit,
                icon = Icons.Rounded.EditNote,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun EventPill(text: String) {
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DiaryCard(entry: Checkin, onClick: () -> Unit) {
    val palette = LocalQuitPalette.current
    val date = runCatching { LocalDate.parse(entry.date) }.getOrNull()
    QuitCard(
        onClick = onClick,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(8.dp).clip(CircleShape).background(if (entry.smoked) palette.accent else palette.success),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                date?.formatChinese() ?: entry.date,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (entry.mood != null) {
                Text(MoodEmojis[entry.mood - 1], fontSize = 20.sp)
                Spacer(Modifier.width(6.dp))
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = if (entry.smoked) palette.accentContainer else palette.sage,
                contentColor = if (entry.smoked) palette.onAccentContainer else palette.onSage,
            ) {
                Text(
                    if (entry.smoked) "吸烟日" else "无烟日",
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        Spacer(Modifier.height(9.dp))
        Text(
            entry.note,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
