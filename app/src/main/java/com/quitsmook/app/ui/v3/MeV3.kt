package com.quitsmook.app.ui.v3

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quitsmook.app.data.growthStageFor
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.LeafMark
import com.quitsmook.app.ui.components.QuitAlertDialog
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.SegmentedControl
import com.quitsmook.app.ui.theme.LocalQuitPalette
import kotlin.math.max

@Composable
fun MeV3Screen(vm: AppViewModel, onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val palette = LocalQuitPalette.current
    val snapshot = vm.snapshot
    val now = vm.now
    val ov = snapshot.overview
    val planned = ov.anchor > now
    val elapsed = if (ov.anchor > 0 && now > ov.anchor) now - ov.anchor else 0L
    val stage = growthStageFor(vm.growthPeakDays)
    val themeModes = listOf("system", "light", "dark")
    val themeIndex = themeModes.indexOf(snapshot.themeMode).coerceAtLeast(0)
    var clearConfirm by remember { mutableStateOf(false) }
    val motivation = snapshot.personalMotivation
    val wide = LocalConfiguration.current.screenWidthDp >= 840

    // Left / primary column on wide screens; the single column on phones is
    // made from the same two pieces, so narrow and wide stay identical in
    // content and state.
    val primaryContent: @Composable ColumnScope.() -> Unit = {
        V3TopBar(title = "我的")

        QuitCard(onClick = { onNavigate("plan") }, contentPadding = PaddingValues(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LeafMark(Modifier.size(34.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("我的无烟计划", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        if (planned) "准备期 · 还有 ${v3Duration(max(0L, ov.anchor - now))}" else "从 ${v3DateTime(ov.anchor)} 起 · 第 ${elapsed / 86400} 天",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Icon(Icons.Rounded.KeyboardArrowRight, "编辑计划", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(7.dp))
            Text("每天 ${snapshot.dailyCigarettes} 支 · 每包 ${snapshot.cigarettesPerPack} 支 · ¥${String.format(java.util.Locale.US, "%.2f", snapshot.pricePerPack)} / 包", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                if (motivation.isBlank()) "还没有写下个人理由。可以在计划里留一句给难熬时的自己。" else "“$motivation”",
                style = MaterialTheme.typography.bodyMedium,
                color = if (motivation.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else palette.onSage,
                maxLines = 2,
                modifier = Modifier.padding(top = 3.dp),
            )
        }

        MeRow(
            icon = Icons.Rounded.Insights,
            title = "我的成长",
            subtitle = "${stage.name} · 第 ${stage.index + 1} 阶段",
            onClick = { onNavigate("change") },
        )

        Text("陪伴", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        QuitCard(contentPadding = PaddingValues(0.dp)) {
            MeRow(icon = Icons.Rounded.NotificationsActive, title = "本地提醒", subtitle = if (snapshot.pref("reminderEnabled") == "1") "已开启 · ${snapshot.pref("reminderTime", "20:00")} · 只在本机" else "未开启 · 按自己的节奏来", onClick = { onNavigate("reminder") })
            MeRow(icon = Icons.Rounded.Widgets, title = "桌面小工具", subtitle = "5 种可选 · 实时计时、健康与成长", onClick = { onNavigate("widgets") })
            MeRow(icon = Icons.Rounded.ScreenShare, title = "展示模式", subtitle = "全屏大号展示 · 默认保护隐私", onClick = { onNavigate("display") })
        }

        Text("偏好", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        QuitCard(contentPadding = PaddingValues(0.dp)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Palette, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                    Spacer(Modifier.width(11.dp))
                    Text("外观", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(9.dp))
                SegmentedControl(
                    options = listOf("跟随系统", "浅色", "深色"),
                    selectedIndex = themeIndex,
                    onSelected = { index ->
                        val result = vm.saveSettings(mapOf("themeMode" to themeModes[index]))
                        if (result.isFailure) Toast.makeText(context, result.exceptionOrNull()?.message ?: "外观未保存", Toast.LENGTH_SHORT).show()
                    },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.SelfImprovement, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text("应对偏好 · 呼吸练习", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (vm.breathingEnabled) "已开启：烟瘾来袭的建议页会显示可选入口；不会自动开始。"
                        else "默认关闭：烟瘾来袭只记录场景、今天已抽支数并给建议，不出现呼吸训练。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = vm.breathingEnabled,
                    onCheckedChange = { checked ->
                        val r = vm.setBreathingEnabled(checked)
                        if (r.isFailure) Toast.makeText(context, r.exceptionOrNull()?.message ?: "设置没有保存", Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }

        Text("数据与隐私", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        QuitCard(contentPadding = PaddingValues(0.dp)) {
            MeRow(icon = Icons.Rounded.CloudUpload, title = "备份与恢复", subtitle = "导出到应用外、恢复历史记录、本地快照", onClick = { onNavigate("backup") })
        }
    }

    val secondaryContent: @Composable ColumnScope.() -> Unit = {
        QuitCard(color = palette.sage, contentPadding = PaddingValues(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, tint = palette.onSage, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("纯离线 · 无广告 · 无网络权限", style = MaterialTheme.typography.labelLarge, color = palette.onSage)
                    Spacer(Modifier.height(3.dp))
                    Text("QuitSmoke · Android 2.1.2 构建\n没有账号、云端同步、在线社区或统计 SDK。数据只保存在这台设备；卸载前请把备份导出到应用外。", style = MaterialTheme.typography.labelSmall, color = palette.onSage.copy(alpha = 0.86f))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("健康恢复数据 v1.0.0-draft · 内容待医学审校，仅作参考，不替代医生建议。", style = MaterialTheme.typography.labelSmall, color = palette.onSage.copy(alpha = 0.86f))
        }
        Text("版本 2.1.2（versionCode 21200）。Release 签名：quitsmoke.canghai.space。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
        TextButton(
            onClick = { clearConfirm = true },
            modifier = Modifier.padding(bottom = 16.dp),
        ) { Text("清除全部应用记录", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall) }
    }

    if (wide) {
        Row(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column(Modifier.weight(1.12f), verticalArrangement = Arrangement.spacedBy(13.dp)) { primaryContent() }
            Column(Modifier.weight(0.88f), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                Spacer(Modifier.height(4.dp))
                secondaryContent()
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            primaryContent()
            secondaryContent()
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

@Composable
private fun MeRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp).then(
            Modifier.clickableIf(onClick),
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Rounded.KeyboardArrowRight, "进入$title", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun Modifier.clickableIf(onClick: () -> Unit): Modifier =
    this.then(Modifier.clickable(onClick = onClick))
