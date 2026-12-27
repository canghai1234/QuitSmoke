package com.quitsmook.app.ui.screens

import android.Manifest
import com.quitsmook.app.system.ReminderScheduler
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.InfoBanner
import com.quitsmook.app.ui.components.PageHeading
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.QuitTextField
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.showTimePicker
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ReminderScreen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalQuitPalette.current
    val prefs = remember { vm.snapshot.prefs }
    var enabled by rememberSaveable { mutableStateOf(prefs["reminderEnabled"] == "1") }
    var time by rememberSaveable { mutableStateOf(prefs["reminderTime"]?.takeIf { it.length == 5 } ?: "20:00") }
    var daysCsv by rememberSaveable { mutableStateOf(prefs["reminderDays"].orEmpty().ifBlank { "一二三四五六日" }.filter { "一二三四五六日".contains(it) }) }
    var quietStart by rememberSaveable { mutableStateOf(prefs["quietStart"]?.takeIf { it.length == 5 } ?: "22:00") }
    var quietEnd by rememberSaveable { mutableStateOf(prefs["quietEnd"]?.takeIf { it.length == 5 } ?: "08:00") }
    var notifyProgress by rememberSaveable { mutableStateOf(prefs["notifyProgress"] == "1") }
    var notifyWeekly by rememberSaveable { mutableStateOf(prefs["notifyWeekly"] == "1") }
    var notifyGoals by rememberSaveable { mutableStateOf(prefs["notifyGoals"] == "1") }
    var eventsOnly by rememberSaveable { mutableStateOf(prefs["eventsOnly"] == "1") }
    var notifyStage by rememberSaveable { mutableStateOf(prefs["notifyStage"] == "1") }
    var message by rememberSaveable { mutableStateOf(prefs["reminderText"].orEmpty()) }
    var privateMode by rememberSaveable { mutableStateOf(prefs["reminderPrivate"] != "0") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val weekdayOrder = "一二三四五六日"
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.US) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) error = "通知权限尚未开启。提醒会保存下来，但需要允许通知后才能收到。"
    }

    fun missingNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    fun pickTime(current: String, onPicked: (String) -> Unit) {
        val initial = runCatching { LocalTime.parse(current, timeFormatter) }.getOrDefault(LocalTime.of(20, 0))
        showTimePicker(context, initial) { picked -> onPicked(picked.format(timeFormatter)) }
    }

    fun inQuiet(t: LocalTime, a: LocalTime, b: LocalTime): Boolean {
        val tm = t.hour * 60 + t.minute
        val am = a.hour * 60 + a.minute
        val bm = b.hour * 60 + b.minute
        return if (am < bm) tm in am until bm else if (am > bm) tm >= am || tm < bm else false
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
            title = "本地提醒",
            subtitle = "选好时间和频率，保存后生效。",
            onBack = onBack,
        )
        Spacer(Modifier.height(16.dp))
        QuitCard(
            color = if (enabled) palette.sage else MaterialTheme.colorScheme.surface,
            border = !enabled,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(17.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("启用本地提醒", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (enabled) "只在选定的日子提醒，每天最多一次。" else "默认关闭。关闭后，计时和记录照常保留。",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (enabled) palette.onSage.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { checked ->
                        enabled = checked
                        error = null
                        if (checked && Build.VERSION.SDK_INT >= 33 && missingNotificationPermission()) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = palette.track,
                        uncheckedBorderColor = palette.outlineSoft,
                    ),
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        QuitCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(17.dp)) {
            SwitchRow(
                title = "只提醒重要时刻",
                subtitle = "跳过日常打卡提醒，只接收下方选中的事件。",
                checked = eventsOnly,
                onChecked = {
                    eventsOnly = it
                    if (it && !notifyProgress && !notifyWeekly && !notifyGoals && !notifyStage) notifyProgress = true
                    error = null
                },
            )
            Spacer(Modifier.height(10.dp))
            Text("提醒时间", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(9.dp))
            Surface(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable { pickTime(time) { time = it; error = null } },
                shape = RoundedCornerShape(20.dp),
                color = palette.goldSoft,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.AccessTime, contentDescription = null, tint = palette.gold, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(time, style = MaterialTheme.typography.displaySmall, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Text("点按修改", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(17.dp))
            Text("提醒日", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(9.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                weekdayOrder.forEach { day ->
                    val selected = daysCsv.contains(day)
                    Surface(
                        modifier = Modifier.size(40.dp).clip(CircleShape).clickable {
                            daysCsv = weekdayOrder.filter { ch -> if (ch == day) !selected else daysCsv.contains(ch) }
                            error = null
                        },
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else palette.outlineSoft),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(day.toString(), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            Spacer(Modifier.height(17.dp))
            Text("免打扰时段", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(3.dp))
            Text("这段时间里不会发通知。起止时间相同表示关闭免打扰。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                QuietTimeBox("开始", quietStart, Modifier.weight(1f)) { pickTime(quietStart) { quietStart = it; error = null } }
                QuietTimeBox("结束", quietEnd, Modifier.weight(1f)) { pickTime(quietEnd) { quietEnd = it; error = null } }
            }
        }

        Spacer(Modifier.height(14.dp))
        QuitCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 17.dp, vertical = 8.dp)) {
            SwitchRow(
                title = "天数里程碑与周年",
                subtitle = "第 1、3、7、30、100 天等特别的日子",
                checked = notifyProgress,
                onChecked = { notifyProgress = it },
            )
            SwitchRow(
                title = "周日回顾一周",
                subtitle = "在周日提醒看看这一周的记录",
                checked = notifyWeekly,
                onChecked = { notifyWeekly = it; if (it && !daysCsv.contains("日")) daysCsv += "日" },
            )
            SwitchRow(
                title = "心愿达成提示",
                subtitle = "预计节省达到下一个心愿金额时提醒",
                checked = notifyGoals,
                onChecked = { notifyGoals = it },
            )
            SwitchRow(
                title = "成长阶段庆祝",
                subtitle = "阶段提升时给你一个安静的肯定（默认关）",
                checked = notifyStage,
                onChecked = { notifyStage = it },
            )
        }

        Spacer(Modifier.height(14.dp))
        QuitCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(17.dp)) {
            if (!eventsOnly && !privateMode) QuitTextField(
                value = message,
                onValueChange = { if (it.length <= 90) message = it },
                label = "定制提醒文字（可选）",
                placeholder = "今天过得怎么样？",
                singleLine = false,
                minLines = 2,
            )
            if (!eventsOnly && !privateMode) Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("在通知中隐藏具体内容", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "开启后，通知只显示「今天过得怎么样？」；自定义留言与事件标题都会隐藏。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = privateMode,
                    onCheckedChange = { privateMode = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = palette.track,
                        uncheckedBorderColor = palette.outlineSoft,
                    ),
                )
            }
        }

        Spacer(Modifier.height(13.dp))
        InfoBanner(
            icon = Icons.Rounded.NotificationsNone,
            text = "打卡后跳过当天的普通提醒。重要事件也只在所选提醒日发送。系统省电策略可能延迟通知。",
            background = palette.sage,
            foreground = palette.onSage,
        )
        if (enabled && !ReminderScheduler.canPost(context)) {
            androidx.compose.material3.TextButton(onClick = {
                val intent = android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                runCatching { context.startActivity(intent) }.onFailure { error="请到系统设置中开启通知。" }
            }) { Text("通知未开启 · 前往系统设置") }
        }
        if (error != null) {
            Spacer(Modifier.height(12.dp))
            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(16.dp)) {
                Text(
                    error.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth().padding(13.dp),
                )
            }
        }
        Spacer(Modifier.height(15.dp))
        PrimaryButton(
            text = "保存提醒设置",
            onClick = {
                val t = runCatching { LocalTime.parse(time, timeFormatter) }.getOrNull()
                val a = runCatching { LocalTime.parse(quietStart, timeFormatter) }.getOrNull()
                val b = runCatching { LocalTime.parse(quietEnd, timeFormatter) }.getOrNull()
                if (t == null || a == null || b == null) error = "请核对提醒与免打扰的时间"
                else if (enabled && eventsOnly && !notifyWeekly && !notifyProgress && !notifyGoals && !notifyStage) error = "请至少选择一类重要时刻"
                else if (enabled && notifyWeekly && !daysCsv.contains("日")) error = "周日回顾需要选中周日，或关闭周日回顾"
                else if (enabled && daysCsv.isEmpty()) error = "请至少选择一个提醒日"
                else if (enabled && inQuiet(t, a, b)) error = "提醒时间位于免打扰时段，请调整任意一个时间"
                else {
                    val result = vm.saveSettings(
                        mapOf(
                            "reminderEnabled" to if (enabled) "1" else "0",
                            "reminderTime" to time,
                            "reminderDays" to daysCsv,
                            "quietStart" to quietStart,
                            "quietEnd" to quietEnd,
                            "eventsOnly" to if (eventsOnly) "1" else "0",
                            "notifyProgress" to if (notifyProgress) "1" else "0",
                            "notifyWeekly" to if (notifyWeekly) "1" else "0",
                            "notifyGoals" to if (notifyGoals) "1" else "0",
                            "notifyStage" to if (notifyStage) "1" else "0",
                            "reminderText" to message.trim(),
                            "reminderPrivate" to if (privateMode) "1" else "0",
                        ),
                    )
                    if (result.isSuccess) {
                        error = null
                        if (enabled && Build.VERSION.SDK_INT >= 33 && missingNotificationPermission()) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            Toast.makeText(context, "提醒设置已保存，请允许通知权限。", Toast.LENGTH_LONG).show()
                        } else if (enabled && !ReminderScheduler.canPost(context)) {
                            error = "设置已保存，系统通知已关闭。请在系统设置中开启应用和提醒类别的通知。"
                        } else {
                            Toast.makeText(context, if (enabled) "本地提醒已保存" else "提醒已关闭，所有提醒闹钟已取消。", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        error = result.exceptionOrNull()?.message ?: "提醒未保存"
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun QuietTimeBox(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val palette = LocalQuitPalette.current
    Surface(
        modifier = modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, palette.outlineSoft),
    ) {
        Column(Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
) {
    val palette = LocalQuitPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedTrackColor = palette.track,
                uncheckedBorderColor = palette.outlineSoft,
            ),
        )
    }
}
