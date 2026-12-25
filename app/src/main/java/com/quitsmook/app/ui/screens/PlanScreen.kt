package com.quitsmook.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.REASON_OPTIONS
import com.quitsmook.app.data.SessionItem
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.PageHeading
import com.quitsmook.app.ui.components.PillTag
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.QuitAlertDialog
import com.quitsmook.app.ui.components.QuitBottomSheet
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.QuitTextField
import com.quitsmook.app.ui.components.SectionHeading
import com.quitsmook.app.ui.components.SheetHeading
import com.quitsmook.app.ui.components.SoftButton
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.formatRemainingLong
import com.quitsmook.app.ui.util.showDatePicker
import com.quitsmook.app.ui.util.showTimePicker
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanScreen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalQuitPalette.current
    val zone = ZoneId.systemDefault()
    val snapshot = vm.snapshot
    val overview = snapshot.overview
    val sessions = remember(vm.dataRevision) { vm.repository.getQuitSessions() }
    var startAt by rememberSaveable { mutableLongStateOf(overview.start.takeIf { it > 0 } ?: vm.now) }
    var daily by rememberSaveable { mutableStateOf(snapshot.dailyCigarettes.toString()) }
    var price by rememberSaveable { mutableStateOf(String.format(Locale.US, "%.2f", snapshot.pricePerPack)) }
    var perPack by rememberSaveable { mutableStateOf(snapshot.cigarettesPerPack.toString()) }
    var years by rememberSaveable { mutableStateOf(snapshot.pref("smokingYears")) }
    var reasonsCsv by rememberSaveable { mutableStateOf(snapshot.pref("quitReasons")) }
    var motivation by rememberSaveable { mutableStateOf(snapshot.personalMotivation) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var restartOpen by remember { mutableStateOf(false) }
    var restartAt by rememberSaveable { mutableLongStateOf(vm.now) }

    val startZdt = remember(startAt) { Instant.ofEpochSecond(startAt).atZone(zone) }
    val dateFmt = DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)
    val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    val reasons = reasonsCsv.split(',').filter { it.isNotBlank() }.toSet()
    val liveElapsed = if (overview.anchor > 0) max(0L, vm.now - overview.anchor) else 0L
    val planned = overview.anchor > vm.now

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
            title = "无烟计划",
            subtitle = "计划可以调整，起点也可以重新选择。",
            onBack = onBack,
        )
        Spacer(Modifier.height(16.dp))
        QuitCard(color = palette.sage, border = false, contentPadding = androidx.compose.foundation.layout.PaddingValues(17.dp)) {
            Text(
                if (planned) "准备期 · 距离出发还有 ${formatRemainingLong(max(0L, overview.anchor - vm.now))}"
                else "正在进行的计划 · 已坚持 ${formatRemainingLong(liveElapsed)}",
                style = MaterialTheme.typography.titleMedium,
                color = palette.onSage,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "时间轴只表示已经走过的时间。健康恢复因人而异，这一路的每一小步都值得被看见。",
                style = MaterialTheme.typography.bodySmall,
                color = palette.onSage.copy(alpha = 0.78f),
            )
        }

        Spacer(Modifier.height(18.dp))
        QuitCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
            Text("戒烟起点", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                "修改正在进行的起点会更新本次计时；过去或未来的时间，都可以在这里调整。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(11.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                PickerBox(
                    modifier = Modifier.weight(1.3f),
                    icon = Icons.Rounded.CalendarMonth,
                    label = "日期",
                    value = startZdt.format(dateFmt),
                    onClick = {
                        showDatePicker(context, startZdt.toLocalDate()) { picked ->
                            startAt = picked.atTime(startZdt.toLocalTime()).atZone(zone).toEpochSecond()
                        }
                    },
                )
                PickerBox(
                    modifier = Modifier.weight(0.8f),
                    icon = Icons.Rounded.AccessTime,
                    label = "时间",
                    value = startZdt.format(timeFmt),
                    onClick = {
                        showTimePicker(context, startZdt.toLocalTime()) { picked ->
                            startAt = startZdt.toLocalDate().atTime(picked).atZone(zone).toEpochSecond()
                        }
                    },
                )
            }
            Spacer(Modifier.height(18.dp))
            Text("以前的吸烟习惯", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                "烟价和支数调整从现在起生效，不会改写过去的估算。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(11.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                QuitTextField(
                    value = daily,
                    onValueChange = { daily = it.filter(Char::isDigit).take(3) },
                    label = "平均每天",
                    keyboardType = KeyboardType.Number,
                    suffix = "支",
                    modifier = Modifier.weight(1f),
                )
                QuitTextField(
                    value = perPack,
                    onValueChange = { perPack = it.filter(Char::isDigit).take(3) },
                    label = "每包",
                    keyboardType = KeyboardType.Number,
                    suffix = "支",
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                QuitTextField(
                    value = price,
                    onValueChange = { price = it.filter { ch -> ch.isDigit() || ch == '.' }.take(9) },
                    label = "每包价格",
                    keyboardType = KeyboardType.Decimal,
                    suffix = "元",
                    modifier = Modifier.weight(1f),
                )
                QuitTextField(
                    value = years,
                    onValueChange = { years = it.filter(Char::isDigit).take(3) },
                    label = "吸烟年限",
                    keyboardType = KeyboardType.Number,
                    suffix = "年",
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(18.dp))
            Text("我为什么想戒烟", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                REASON_OPTIONS.forEach { reason ->
                    PillTag(reason, reasons.contains(reason), {
                        val list = reasonsCsv.split(',').filter { it.isNotBlank() }.toMutableList()
                        if (!list.remove(reason)) list.add(reason)
                        reasonsCsv = list.joinToString(",")
                    })
                }
            }
            Spacer(Modifier.height(12.dp))
            QuitTextField(
                value = motivation,
                onValueChange = { if (it.length <= 120) motivation = it },
                label = "写一句话，留给想抽烟时的自己",
                placeholder = "例如：我想陪孩子跑完第一个五公里。",
                singleLine = false,
                minLines = 3,
            )
            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp)) {
                    Text(
                        error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    )
                }
            }
            Spacer(Modifier.height(15.dp))
            PrimaryButton(
                text = "保存计划",
                onClick = {
                    val d = daily.toIntOrNull()
                    val p = price.toDoubleOrNull()
                    val n = perPack.toIntOrNull()
                    val y = years.toIntOrNull()
                    if (d == null || n == null || p == null || years.isNotBlank() && (y == null || y !in 0..120)) {
                        error = "请核对支数、价格与吸烟年限"
                    } else {
                        val result = vm.saveSettings(
                            mapOf(
                                "quitDateTime" to startAt,
                                "dailyCigarettes" to d,
                                "pricePerPack" to p,
                                "cigarettesPerPack" to n,
                                "smokingYears" to years,
                                "quitReasons" to reasonsCsv,
                                "personalMotivation" to motivation.trim(),
                            ),
                        )
                        if (result.isSuccess) {
                            error = null
                            Toast.makeText(context, "计划已更新。", Toast.LENGTH_SHORT).show()
                        } else {
                            error = result.exceptionOrNull()?.message ?: "计划未保存"
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(17.dp))
        QuitCard(
            color = palette.accentContainer,
            border = false,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(17.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = palette.onAccentContainer, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text("重新开始一段计划", style = MaterialTheme.typography.titleLarge, color = palette.onAccentContainer)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "反复并不代表失败。重新计时会保留历史、徽章、心愿和日记，只是开启新的一段无烟计划。",
                style = MaterialTheme.typography.bodySmall,
                color = palette.onAccentContainer.copy(alpha = 0.8f),
            )
            Spacer(Modifier.height(11.dp))
            SoftButton(
                text = "选择时间，重新出发",
                onClick = {
                    restartAt = vm.repository.nowSec()
                    restartOpen = true
                },
                icon = Icons.Rounded.History,
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = palette.onAccentContainer,
                height = 48.dp,
            )
        }

        Spacer(Modifier.height(22.dp))
        SectionHeading(
            eyebrow = "YOUR JOURNEY",
            title = "走过的每一段",
            subtitle = "每一段都算数。每一次回来，也都是认真做过选择。",
        )
        Spacer(Modifier.height(11.dp))
        sessions.forEachIndexed { index, session ->
            if (index > 0) Spacer(Modifier.height(8.dp))
            SessionCard(session = session, number = sessions.size - index)
        }
    }

    if (restartOpen) {
        RestartSheet(
            vm = vm,
            restartAt = restartAt,
            onRestartAt = { restartAt = it },
            onDismiss = { restartOpen = false },
            onRestarted = { newStart ->
                restartOpen = false
                startAt = newStart
                Toast.makeText(context, "新的无烟计划已开始。之前的一切，都还在。", Toast.LENGTH_SHORT).show()
            },
        )
    }
}

@Composable
private fun PickerBox(
    modifier: Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    val palette = LocalQuitPalette.current
    Surface(
        modifier = modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, palette.outlineSoft),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SessionCard(session: SessionItem, number: Int) {
    val palette = LocalQuitPalette.current
    val zone = ZoneId.systemDefault()
    val fmt = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm", Locale.US)
    val start = Instant.ofEpochSecond(session.startTs).atZone(zone).format(fmt)
    val end = session.endTs?.let { Instant.ofEpochSecond(it).atZone(zone).format(fmt) }
    val durationDays = max(0L, ((session.endTs ?: (System.currentTimeMillis() / 1000L)) - session.startTs) / 86400)
    val label = when (session.status) {
        "active" -> "进行中"
        "planned" -> "准备期"
        else -> "已结束"
    }
    QuitCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 15.dp, vertical = 13.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).background(palette.sage),
                contentAlignment = Alignment.Center,
            ) {
                Text("$number", style = MaterialTheme.typography.labelLarge, color = palette.onSage, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("第 $number 段计划", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (session.status == "active") palette.success else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    "$start · 已走过 $durationDays 天" + if (end != null) "\n结束于 $end" + (session.endReason?.let { " · $it" } ?: "") else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RestartSheet(
    vm: AppViewModel,
    restartAt: Long,
    onRestartAt: (Long) -> Unit,
    onDismiss: () -> Unit,
    onRestarted: (Long) -> Unit,
) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val zdt = remember(restartAt) { Instant.ofEpochSecond(restartAt).atZone(zone) }
    val dateFmt = DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)
    val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    var error by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf(false) }
    QuitBottomSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 640.dp).verticalScroll(rememberScrollState())) {
            SheetHeading(
                title = "从哪里重新出发？",
                subtitle = "会结束当前这段计划，并开启一段新的计划。历史记录、徽章、心愿和日记都会保留。当前无烟时长从新的起点开始计算。",
            )
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                PickerBox(
                    modifier = Modifier.weight(1.3f),
                    icon = Icons.Rounded.CalendarMonth,
                    label = "日期",
                    value = zdt.format(dateFmt),
                    onClick = {
                        showDatePicker(context, zdt.toLocalDate()) { picked ->
                            onRestartAt(picked.atTime(zdt.toLocalTime()).atZone(zone).toEpochSecond())
                        }
                    },
                )
                PickerBox(
                    modifier = Modifier.weight(0.8f),
                    icon = Icons.Rounded.AccessTime,
                    label = "时间",
                    value = zdt.format(timeFmt),
                    onClick = {
                        showTimePicker(context, zdt.toLocalTime()) { picked ->
                            onRestartAt(zdt.toLocalDate().atTime(picked).atZone(zone).toEpochSecond())
                        }
                    },
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "新起点不能早于当前计划的起点，也不能是未来时间。如果刚刚吸了烟，可以把起点设为那一刻。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp)) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth().padding(12.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                text = "重新开始",
                onClick = { confirm = true },
                icon = Icons.Rounded.RestartAlt,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(5.dp))
            Text(
                "这不是回到原点。你已经知道了一些让自己多等一会儿的方法。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
    }
    if (confirm) {
        QuitAlertDialog(
            title = "现在重新开始计时？",
            text = "这次重新开始会保留之前的所有记录与徽章，从所选时间起计算新的无烟时长。",
            confirmText = "重新开始",
            onConfirm = {
                confirm = false
                val result = vm.restartQuitSession(restartAt)
                if (result.isSuccess) onRestarted(restartAt)
                else error = result.exceptionOrNull()?.message ?: "无法重新开始"
            },
            onDismiss = { confirm = false },
        )
    }
}
