package com.quitsmook.app.ui.v4

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.quitsmook.app.data.SessionItem
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.QuitAlertDialog
import com.quitsmook.app.ui.components.QuitBottomSheet
import com.quitsmook.app.ui.components.QuitTextField
import com.quitsmook.app.ui.components.SheetHeading
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.showDatePicker
import com.quitsmook.app.ui.util.showTimePicker
import com.quitsmook.app.ui.v3.v3DateTime
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun V4PlanScreen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalQuitPalette.current
    val snapshot = vm.snapshot
    val overview = snapshot.overview
    val sessions = remember(vm.dataRevision) { vm.repository.getQuitSessions() }
    var daily by rememberSaveable { mutableStateOf(snapshot.dailyCigarettes.toString()) }
    var perPack by rememberSaveable { mutableStateOf(snapshot.cigarettesPerPack.toString()) }
    var price by rememberSaveable { mutableStateOf(String.format(Locale.US, "%.2f", snapshot.pricePerPack)) }
    var motivation by rememberSaveable { mutableStateOf(snapshot.personalMotivation) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var restartOpen by rememberSaveable { mutableStateOf(false) }
    var restartAt by rememberSaveable { mutableLongStateOf(vm.now) }
    var note by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 28.dp),
    ) {
        V4TopBar(title = "无烟计划", onBack = onBack)
        Text(
            if (overview.anchor > vm.now) "准备中" else "第 ${overview.totalSessions} 次尝试",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            if (overview.anchor > vm.now) "${v3DateTime(overview.anchor)} 出发"
            else "这次从 ${v3DateTime(overview.start)} 开始",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(5.dp))
        Text(
            if (overview.anchor > vm.now) "还有 ${com.quitsmook.app.ui.v3.v3Duration(overview.anchor - vm.now)}"
            else "已经走过 ${com.quitsmook.app.ui.v3.v3Duration((vm.now - overview.start).coerceAtLeast(0L))}。中间抽过烟，也不会抹掉累计无烟日。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(26.dp))
        V4SectionLabel(if (snapshot.estimatesEnabled) "估算基准" else "开启估算（可选）")
        Spacer(Modifier.height(5.dp))
        Text(if (snapshot.estimatesEnabled) "新基准从现在起生效，不改写之前的估算。" else "以下为示例值。确认后才从计划开始估算少吸和节省。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(11.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuitTextField(daily, { daily = it.filter(Char::isDigit).take(3); error = null }, label = "每天抽", suffix = "支", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
            QuitTextField(perPack, { perPack = it.filter(Char::isDigit).take(3); error = null }, label = "每包", suffix = "支", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(9.dp))
        QuitTextField(price, { price = it.filter { c -> c.isDigit() || c == '.' }.take(9); error = null }, label = "每包价格", suffix = "元", keyboardType = KeyboardType.Decimal)
        Spacer(Modifier.height(9.dp))
        error?.let { Spacer(Modifier.height(8.dp)); Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                val d = daily.toIntOrNull(); val n = perPack.toIntOrNull(); val p = price.toDoubleOrNull()
                if (d == null || n == null || p == null) error = "请核对支数与价格。"
                else {
                    val result = vm.saveSettings(
                        mapOf(
                            "estimateEnabled" to true,
                            "dailyCigarettes" to d,
                            "cigarettesPerPack" to n,
                            "pricePerPack" to p,
                        ),
                    )
                    if (result.isSuccess) { error = null; note = "计划基准已保存。"; Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show() }
                    else error = result.exceptionOrNull()?.message ?: "没有保存，请再试一次。"
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(18.dp),
        ) { Text(if (snapshot.estimatesEnabled) "保存基准" else "确认并开启估算", fontWeight = FontWeight.SemiBold) }

        Spacer(Modifier.height(24.dp))
        QuitTextField(motivation, { if (it.length <= 120) motivation = it }, label = "写给想抽烟时的自己（可选）", singleLine = false, minLines = 2)
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = {
                vm.saveSettings(mapOf("personalMotivation" to motivation.trim()))
                    .onSuccess { vm.notifyUser(if (motivation.isBlank()) "已清除给自己的话" else "已保存给自己的话") }
                    .onFailure { vm.notifyUser(it.message ?: "请再试一次") }
            },
            enabled = motivation.trim() != snapshot.personalMotivation,
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) { Text("保存给自己的话") }

        Spacer(Modifier.height(28.dp))
        Surface(shape = RoundedCornerShape(24.dp), color = palette.accentContainer, contentColor = palette.onAccentContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Text("重新开始", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "如果又抽了，或者想主动开始新的一次，可以从一个时间点重新计数。它只结束当前这一次并开启新的一次；累计无烟日、烟瘾记录、日记、备份都不会被删除。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onAccentContainer.copy(alpha = 0.86f),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { restartAt = vm.repository.nowSec(); restartOpen = true },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                ) { Text("选择新的开始时间", color = palette.onAccentContainer, fontWeight = FontWeight.SemiBold) }
            }
        }

        note?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = palette.success)
        }

        if (sessions.size > 1) {
            Spacer(Modifier.height(26.dp))
            V4SectionLabel("走过的尝试")
            Spacer(Modifier.height(6.dp))
            sessions.drop(1).take(5).forEachIndexed { index, session ->
                SessionLine(session, sessions.size - 1 - index)
            }
            if (sessions.size > 6) Text("只显示最近 5 次尝试。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (restartOpen) {
        RestartSheetV4(
            vm = vm,
            restartAt = restartAt,
            onRestartAt = { restartAt = it },
            onDismiss = { restartOpen = false },
            onRestarted = { _, message ->
                restartOpen = false
                note = message
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            },
        )
    }
}

@Composable
private fun SessionLine(session: SessionItem, number: Int) {
    val zone = ZoneId.systemDefault()
    val start = Instant.ofEpochSecond(session.startTs).atZone(zone).format(DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.CHINA))
    val end = session.endTs?.let { Instant.ofEpochSecond(it).atZone(zone).format(DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.CHINA)) }
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("第 $number 次", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(58.dp))
        Column(Modifier.weight(1f)) {
            Text("$start 开始", style = MaterialTheme.typography.bodyMedium)
            Text(if (end == null) "没有结束记录" else "$end 结束", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RestartSheetV4(
    vm: AppViewModel,
    restartAt: Long,
    onRestartAt: (Long) -> Unit,
    onDismiss: () -> Unit,
    onRestarted: (Long, String) -> Unit,
) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val zdt = remember(restartAt) { Instant.ofEpochSecond(restartAt).atZone(zone) }
    val dateFmt = DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)
    val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
    var error by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf(false) }
    QuitBottomSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 680.dp).verticalScroll(rememberScrollState())) {
            SheetHeading(
                title = "从这里重新开始",
                subtitle = "会结束当前这一次并开启新的一次。历史记录、累计无烟日、烟瘾记录、日记和备份都保留。",
            )
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                RestartPicker(Modifier.weight(1.25f), "日期", zdt.format(dateFmt)) {
                    showDatePicker(context, zdt.toLocalDate()) { picked: LocalDate ->
                        onRestartAt(picked.atTime(zdt.toLocalTime()).atZone(zone).toEpochSecond())
                        error = null
                    }
                }
                RestartPicker(Modifier.weight(0.75f), "时间", zdt.format(timeFmt)) {
                    showTimePicker(context, zdt.toLocalTime()) { picked: LocalTime ->
                        onRestartAt(zdt.toLocalDate().atTime(picked).atZone(zone).toEpochSecond())
                        error = null
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = { onRestartAt(vm.repository.nowSec()); error = null }) { Text("用现在这一刻", style = MaterialTheme.typography.labelLarge) }
            Spacer(Modifier.height(2.dp))
            Text(
                "新开始时间不能晚于现在。开始前是准备期：只可用现在的时刻取消准备计划并开始新的一次；已经开始的一次只能从当前起点之后重新开始。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            error?.let { Spacer(Modifier.height(8.dp)); Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { confirm = true },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(18.dp),
            ) { Text("重新开始", fontWeight = FontWeight.SemiBold) }
            Spacer(Modifier.height(8.dp))
        }
    }
    if (confirm) {
        QuitAlertDialog(
            title = "从现在开始新的一次？",
            text = "新的开始时间：${v3DateTime(restartAt)}。\n\n只结束当前这一次并开启新的一次；不会删除任何记录。",
            confirmText = "确认重新开始",
            onConfirm = {
                confirm = false
                val result = vm.restartQuitSession(restartAt)
                if (result.isSuccess) onRestarted(restartAt, "新的尝试已经开始。过去的一切都还在。")
                else error = result.exceptionOrNull()?.message ?: "无法重新开始"
            },
            onDismiss = { confirm = false },
        )
    }
}

@Composable
private fun RestartPicker(modifier: Modifier, label: String, value: String, onClick: () -> Unit) {
    Surface(modifier = modifier.clickable(onClick = onClick), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
