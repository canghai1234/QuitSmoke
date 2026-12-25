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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.Checkin
import com.quitsmook.app.data.HealthRecovery
import com.quitsmook.app.data.nextGrowthStage
import com.quitsmook.app.data.growthStageFor
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.MoodPicker
import com.quitsmook.app.ui.components.NumberScale
import com.quitsmook.app.ui.components.PillTag
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.ProgressLine
import com.quitsmook.app.ui.components.QuitBottomSheet
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.QuitTextField
import com.quitsmook.app.ui.components.SheetHeading
import com.quitsmook.app.ui.components.SoftButton
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.formatMoney
import com.quitsmook.app.ui.util.formatNumber
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

@Composable
fun TodayV3Screen(vm: AppViewModel, onNavigate: (String) -> Unit) {
    val palette = LocalQuitPalette.current
    val context = LocalContext.current
    val snapshot = vm.snapshot
    val now = vm.now
    val overview = snapshot.overview
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
    val todayStr = today.toString()
    val todayRecord = remember(vm.dataRevision, todayStr) { vm.repository.getCheckin(todayStr) }
    val planned = overview.anchor > now
    val elapsed = if (overview.anchor > 0 && now > overview.anchor) now - overview.anchor else 0L
    val extraDays = if (overview.anchor > 0 && now >= overview.anchor) max(0L, now - overview.savedAt) / 86400.0 else 0.0
    val liveMoney = overview.moneySaved + extraDays * overview.dailySaving
    val liveCount = overview.cigarettesAvoided + (extraDays * snapshot.dailyCigarettes).toLong()
    val stage = growthStageFor(vm.growthPeakDays)
    val health = HealthRecovery.load(context)
    val nextNode = if (!planned) health.nextNode(elapsed) else null
    var showSheet by rememberSaveable { mutableStateOf(false) }
    var notice by rememberSaveable { mutableStateOf<String?>(null) }
    var undo by remember { mutableStateOf<(() -> Unit)?>(null) }
    val stepIndex = remember(vm.dataRevision, todayStr) { vm.repository.v3Get("dailyStepIndex.$todayStr", "0").toIntOrNull() ?: 0 }
    val stepState = remember(vm.dataRevision, todayStr) { vm.dailyStepState(todayStr) }

    LaunchedEffect(notice) {
        if (notice != null) {
            delay(5000)
            notice = null
            undo = null
        }
    }

    fun recordUndo(previous: Checkin?) {
        undo = {
            if (previous == null || previous.createdAt == 0L) {
                vm.deleteCheckin(todayStr)
            } else {
                vm.saveCheckin(previous.date, previous.smoked, previous.count, previous.mood, previous.cravingLevel, previous.note)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("今天", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(today.format(DateTimeFormatter.ofPattern("M月d日 EEE", Locale.CHINA)), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Compact hero, 180dp budget. The only large dark block on the page.
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp, max = 180.dp),
            shape = RoundedCornerShape(28.dp),
            color = palette.heroTop,
            contentColor = palette.heroText,
        ) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 15.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (planned) "准备出发" else if (elapsed >= 86400) "从 ${v3DateTime(overview.anchor)} 起" else "从 ${v3DateTime(overview.anchor)} 起",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.heroMuted,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(shape = RoundedCornerShape(20.dp), color = palette.heroText.copy(alpha = 0.12f), contentColor = palette.heroText) {
                        Row(Modifier.padding(horizontal = 9.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Spa, null, tint = palette.heroMuted, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${stage.name} · 第${stage.index + 1}阶段", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Spacer(Modifier.height(5.dp))
                when {
                    planned -> {
                        Text("还有 ${v3Duration(overview.anchor - now)}", style = MaterialTheme.typography.headlineLarge, color = palette.heroText)
                        Text("出发日 ${v3DateTime(overview.anchor)}", style = MaterialTheme.typography.bodySmall, color = palette.heroMuted)
                    }
                    elapsed >= 86400 -> {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text("第 ${elapsed / 86400} 天", style = MaterialTheme.typography.headlineLarge.copy(fontSize = 34.sp), color = palette.heroText)
                            Spacer(Modifier.width(12.dp))
                            Text(v3Clock(elapsed), style = MaterialTheme.typography.bodyMedium, color = palette.heroMuted, modifier = Modifier.padding(bottom = 5.dp))
                        }
                    }
                    else -> {
                        Text(v3Clock(elapsed), style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp), color = palette.heroText)
                    }
                }
                Spacer(Modifier.height(5.dp))
                if (nextNode != null) {
                    val start = nextNode.startSec ?: 0L
                    val end = nextNode.endSec
                    val progress = when {
                        end != null && end > start -> ((elapsed - start).toFloat() / (end - start)).coerceIn(0f, 1f)
                        elapsed >= start -> 1f
                        else -> 0f
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("下一节点 · ${nextNode.timeLabel} · ${nextNode.title}", style = MaterialTheme.typography.bodySmall, color = palette.heroMuted, modifier = Modifier.weight(1f), maxLines = 1)
                        if (elapsed < (nextNode.startSec ?: 0L)) Text("还需 ${v3Duration((nextNode.startSec ?: 0L) - elapsed)}", style = MaterialTheme.typography.labelSmall, color = palette.heroMuted)
                        else Text("正在经历", style = MaterialTheme.typography.labelSmall, color = palette.heroMuted)
                    }
                    Spacer(Modifier.height(7.dp))
                    ProgressLine(progress = progress, color = palette.accent, trackColor = palette.heroText.copy(alpha = 0.18f), height = 5.dp)
                } else {
                    Text(if (planned) "出发后，这里会出现你的下一个身体参考节点。" else "有明确时间参考的节点都走过了；长期获益仍在持续。", style = MaterialTheme.typography.bodySmall, color = palette.heroMuted)
                }
            }
        }

        notice?.let { text ->
            V3Banner(
                text = if (undo != null) "$text  [撤销]" else text,
                modifier = Modifier.clip(RoundedCornerShape(18.dp)).clickable {
                    val action = undo
                    if (action != null) action()
                    notice = null
                    undo = null
                },
                tone = "sage",
            )
        }

        when {
            planned -> {
                QuitCard(contentPadding = PaddingValues(18.dp)) {
                    Text("出发前，先做一件小事", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text("不用把一切准备好；先让出发日有个提醒。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("设好出发日提醒", { onNavigate("reminder") }, Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        TextButton(onClick = { onNavigate("plan") }) { Text("写一句理由") }
                    }
                }
            }
            todayRecord == null -> {
                QuitCard(contentPadding = PaddingValues(18.dp)) {
                    Text("今天抽了吗？", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text("如实记下就好，不用解释。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrimaryButton(
                            text = "没抽",
                            onClick = {
                                val result = vm.quickCheckin()
                                if (result.isSuccess) {
                                    recordUndo(null)
                                    notice = "今天无烟，已记下。"
                                } else notice = result.exceptionOrNull()?.message ?: "没有记上，请稍后再试。"
                            },
                            modifier = Modifier.weight(1f),
                        )
                        SoftButton(
                            text = "抽了",
                            onClick = { showSheet = true },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(7.dp))
                    Text("「抽了」只问今天几支；选完可继续加可选细节。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            todayRecord.smoked -> {
                QuitCard(contentPadding = PaddingValues(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("今天已如实记下：${todayRecord.count} 支。", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { showSheet = true }) { Text("修改") }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text("计时从 ${v3Time(overview.anchor)} 重新开始；累计无烟日与成长阶段还在。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            else -> {
                QuitCard(contentPadding = PaddingValues(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = palette.success, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("今天无烟，已记下。", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { showSheet = true }) { Text("修改") }
                    }
                    Spacer(Modifier.height(2.dp))
                    TextButton(onClick = { showSheet = true }, contentPadding = PaddingValues(0.dp)) { Text("给今天留一句话（可选）→", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                DailyStepCard(
                    stepIndex = stepIndex,
                    today = today,
                    state = stepState,
                    onChange = { next ->
                        vm.putExtra("dailyStepIndex.$todayStr", next.toString())
                    },
                    onState = { status -> vm.setDailyStepState(todayStr, status) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { onNavigate("change") }.padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            V3Metric("累计无烟", "${overview.totalDays} 天", Modifier.weight(1f))
            V3Metric("预计节省", formatMoney(liveMoney, 0), Modifier.weight(1f))
            V3Metric("预计少吸", "${formatNumber(liveCount)} 支", Modifier.weight(1f))
            Icon(Icons.Rounded.KeyboardArrowRight, "查看改变", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }

        QuitCard(onClick = { onNavigate("change") }, color = palette.surfaceHigh, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("上周回顾与本周的变化", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Icon(Icons.Rounded.KeyboardArrowRight, "去看看", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(2.dp))
            Text("去「改变」看看你的成长树、心愿和身体的下一步。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(10.dp))
    }

    if (showSheet) {
        V3QuickCheckinSheet(
            vm = vm,
            date = todayStr,
            existing = todayRecord,
            onDismiss = { showSheet = false },
            onSaved = { previous ->
                showSheet = false
                recordUndo(previous)
                notice = if (todayRecord?.smoked == true) "已记下今天的修改。" else "今天的记录已保存。"
            },
        )
    }
}

@Composable
private fun DailyStepCard(
    stepIndex: Int,
    today: LocalDate,
    state: String,
    onChange: (Int) -> Unit,
    onState: (String) -> Unit,
) {
    val palette = LocalQuitPalette.current
    val step = com.quitsmook.app.data.dailyStepFor(today, stepIndex)
    QuitCard(color = palette.surfaceHigh, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.LocalDrink, null, tint = palette.success, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("今日一小步", style = MaterialTheme.typography.labelLarge, color = palette.success)
        }
        Spacer(Modifier.height(7.dp))
        when (state) {
            "done" -> Text("✓ 做过了。今天又多了一片叶子。", style = MaterialTheme.typography.bodyLarge)
            "skipped" -> Text("今天先不做，也没关系。", style = MaterialTheme.typography.bodyLarge)
            else -> {
                Text(step, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    SoftButton("做过了", { onState("done") }, height = 40.dp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { if (stepIndex < 3) onChange((stepIndex + 1).coerceAtMost(3)) }) { Text("换一个", style = MaterialTheme.typography.labelMedium) }
                    TextButton(onClick = { onState("skipped") }) { Text("今天不做", style = MaterialTheme.typography.labelMedium) }
                }
            }
        }
    }
}

@Composable
fun V3QuickCheckinSheet(
    vm: AppViewModel,
    date: String,
    existing: Checkin?,
    onDismiss: () -> Unit,
    onSaved: (Checkin?) -> Unit,
) {
    val palette = LocalQuitPalette.current
    val summary = remember(date, existing?.updatedAt, vm.dataRevision) { vm.repository.getCheckin(date) }
    val minSmoked = remember(date) { maxOf(1, vm.repository.dayLockedSmoking(date)) }
    var selected by rememberSaveable(date) { mutableStateOf(existing?.smoked) }
    var count by rememberSaveable(date, minSmoked) { mutableIntStateOf(maxOf(minSmoked, existing?.count ?: 0).coerceAtLeast(1)) }
    var mood by rememberSaveable(date) { mutableStateOf(existing?.mood) }
    var craving by rememberSaveable(date) { mutableStateOf(existing?.cravingLevel) }
    var note by rememberSaveable(date) { mutableStateOf(existing?.note.orEmpty()) }
    var showMore by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val pretty = runCatching { LocalDate.parse(date).format(DateTimeFormatter.ofPattern("M月d日 EEE", Locale.CHINA)) }.getOrDefault(date)

    QuitBottomSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 700.dp).verticalScroll(rememberScrollState())) {
            SheetHeading(title = if (existing != null) "记录 $pretty" else "记录 $pretty", subtitle = "如实记下就好。你的感受比数字重要。")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ChoiceButton("没抽", selected == false, Modifier.weight(1f)) { selected = false; error = null }
                ChoiceButton("抽了", selected == true, Modifier.weight(1f)) {
                    selected = true
                    if (existing?.smoked != true) count = maxOf(1, minSmoked)
                    error = null
                }
            }
            if (selected == true) {
                Spacer(Modifier.height(12.dp))
                Text("今天一共抽了几支？", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                V3Stepper(count, { count = it }, min = minSmoked, max = 500)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (minSmoked > 1) "烟瘾记录里已有 ${minSmoked} 支；如果想更少，请先到足迹修改那条记录。"
                    else "当天的总吸入量以这里为准；稍后选择「还是抽了」时，只增加那一次的支数。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = { showMore = !showMore }, contentPadding = PaddingValues(0.dp)) {
                Text("多记一点（可选）${if (showMore) "⌃" else "⌄"}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (showMore) {
                Spacer(Modifier.height(6.dp))
                Text("心情", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                MoodPicker(selected = mood, onSelect = { mood = it })
                Spacer(Modifier.height(10.dp))
                Text("今天最想抽烟时的强度", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                NumberScale(selected = craving, onSelect = { craving = it })
                Spacer(Modifier.height(10.dp))
                QuitTextField(value = note, onValueChange = { note = it.take(300) }, label = "给今天留一句（可选）", singleLine = false, minLines = 2)
            }
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(14.dp))
            PrimaryButton(
                text = if (existing != null) "保存修改" else "记下",
                onClick = {
                    val choice = selected
                    if (choice == null) {
                        error = "请先选：没抽，还是抽了。"
                    } else {
                        val result = vm.saveCheckin(date, choice, if (choice) count else 0, mood, craving, note.trim())
                        if (result.isSuccess) {
                            onSaved(existing)
                        } else {
                            error = result.exceptionOrNull()?.message ?: "这次没有记上，请再试一次。"
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            if (existing != null && existing.createdAt > 0L) {
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("删除这一天的记录", color = palette.warning, style = MaterialTheme.typography.labelMedium)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (confirmDelete) {
        com.quitsmook.app.ui.components.QuitAlertDialog(
            title = "删除 $pretty 的记录？",
            text = "会删除打卡中的心情、烟瘾强度、日记和补录支数；独立的烟瘾记录不会被删除。",
            confirmText = "删除",
            destructive = true,
            onConfirm = {
                confirmDelete = false
                val result = vm.deleteCheckin(date)
                if (result.isSuccess) onSaved(existing) else error = result.exceptionOrNull()?.message ?: "未能删除"
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun ChoiceButton(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val palette = LocalQuitPalette.current
    val bg = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Surface(
        modifier = modifier.heightIn(min = 64.dp).clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = bg,
        contentColor = fg,
        border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, palette.outlineSoft),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}
