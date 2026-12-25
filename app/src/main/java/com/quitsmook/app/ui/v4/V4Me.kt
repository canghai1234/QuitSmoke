package com.quitsmook.app.ui.v4

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.QuitAlertDialog
import com.quitsmook.app.ui.components.QuitBottomSheet
import com.quitsmook.app.ui.components.SegmentedControl
import com.quitsmook.app.ui.components.SheetHeading
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.v3.v3DateTime
import com.quitsmook.app.ui.v3.v3Duration
import java.util.Locale
import kotlin.math.max

@Composable
fun V4MeScreen(vm: AppViewModel, onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val palette = LocalQuitPalette.current
    val snapshot = vm.snapshot
    val overview = snapshot.overview
    val now = vm.now
    val planned = overview.anchor > now
    val elapsed = if (overview.anchor > 0 && now > overview.anchor) now - overview.anchor else 0L
    val themeModes = listOf("system", "light", "dark")
    val themeIndex = themeModes.indexOf(snapshot.themeMode).coerceAtLeast(0)
    var moreOpen by rememberSaveable { mutableStateOf(false) }
    var clearConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
            .padding(horizontal = 24.dp).padding(top = 12.dp, bottom = 28.dp),
    ) {
        Text("我的", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(20.dp))

        V4Card(onClick = { onNavigate("plan") }, contentPadding = PaddingValues(20.dp)) {
            Text("无烟计划", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                if (planned) "准备中 · ${v3DateTime(overview.anchor)} 出发"
                else "第 ${overview.totalSessions} 次尝试 · ${attemptProgress(overview.start, elapsed)}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                if (planned) "还有 ${v3Duration(overview.anchor - now)}" else "这次从 ${v3DateTime(overview.start)} 开始",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Text("管理和重新开始  →", style = MaterialTheme.typography.labelLarge, color = palette.success)
        }

        Spacer(Modifier.height(26.dp))
        V4SectionLabel("设置")
        Spacer(Modifier.height(4.dp))
        SettingRow("本地提醒", if (snapshot.pref("reminderEnabled") == "1") "已开启 · ${snapshot.pref("reminderTime", "20:00")} · 只在本机" else "未开启 · 按自己的节奏", { onNavigate("reminder") })

        Spacer(Modifier.height(16.dp))
        Text("外观", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        SegmentedControl(
            options = listOf("跟随系统", "浅色", "深色"),
            selectedIndex = themeIndex,
            onSelected = { index ->
                val result = vm.saveSettings(mapOf("themeMode" to themeModes[index]))
                if (result.isFailure) Toast.makeText(context, result.exceptionOrNull()?.message ?: "外观未保存", Toast.LENGTH_SHORT).show()
            },
        )

        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("烟瘾来袭时提供呼吸练习", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(
                    if (vm.breathingEnabled) "在烟瘾来袭的建议页显示可选入口；不会自动开始。"
                    else "默认关闭。它只在烟瘾来袭的建议页作为可选项，不会弹出或自动开始。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(10.dp))
            Switch(
                checked = vm.breathingEnabled,
                onCheckedChange = { checked ->
                    val r = vm.setBreathingEnabled(checked)
                    if (r.isFailure) Toast.makeText(context, r.exceptionOrNull()?.message ?: "设置没有保存", Toast.LENGTH_SHORT).show()
                },
            )
        }

        Spacer(Modifier.height(26.dp))
        V4SectionLabel("数据")
        Spacer(Modifier.height(4.dp))
        SettingRow("备份与恢复", "导出/恢复加密备份，或从旧版备份迁入", { onNavigate("backup") })
        SettingRow("更多工具", "详细记录、健康参考、成长、小工具与展示", { moreOpen = true })

        Spacer(Modifier.height(25.dp))
        Text("QuitSmoke 2.2.0", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(3.dp))
        Text(
            "纯离线 · 无账号 · 无广告 · 无网络权限。健康恢复内容为待医学审校的参考，不替代医生建议。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        TextButton(
            onClick = { clearConfirm = true },
            modifier = Modifier.padding(bottom = 12.dp),
        ) { Text("清除全部应用记录", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium) }
    }

    if (moreOpen) {
        QuitBottomSheet(onDismiss = { moreOpen = false }) {
            Column(Modifier.fillMaxWidth().heightIn(max = 720.dp).verticalScroll(rememberScrollState())) {
                SheetHeading(
                    title = "更多工具",
                    subtitle = "这些是可选工具，不在每天的主路径里。需要时再打开，不需要可以完全忽略。",
                )
                MoreRow("详细记录与日记", "日历、日记与每一次烟瘾记录（可修改）") { moreOpen = false; onNavigate("footprints") }
                MoreRow("烟瘾分布", "24×7 分布、场景、方法与趋势") { moreOpen = false; onNavigate("stats") }
                MoreRow("健康恢复地图", "49 条参考与来源（内容待医学审校）") { moreOpen = false; onNavigate("health_map") }
                MoreRow("成长与心愿", "成长树、今日一小步与心愿清单") { moreOpen = false; onNavigate("change_legacy") }
                MoreRow("桌面小工具", "5 类小工具与每实例设置") { moreOpen = false; onNavigate("widgets") }
                MoreRow("展示模式", "全屏展示与长按退出") { moreOpen = false; onNavigate("display") }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (clearConfirm) {
        QuitAlertDialog(
            title = "清除全部应用记录？",
            text = "将删除计划、打卡、烟瘾、日记、心愿、健康记录、成长阶段与本机快照，并回到引导。应用外已经导出的备份不受影响。建议先导出备份。",
            confirmText = "确认清除",
            destructive = true,
            onConfirm = {
                clearConfirm = false
                vm.resetAll()
            },
            onDismiss = { clearConfirm = false },
        )
    }
}

private fun attemptProgress(start: Long, elapsed: Long): String {
    if (start <= 0) return "还没开始"
    return if (elapsed < 86400) "今天开始" else "已走 ${elapsed / 86400} 天"
}

@Composable
private fun SettingRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Text("›", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MoreRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Text("›", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
