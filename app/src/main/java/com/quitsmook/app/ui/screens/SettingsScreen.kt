package com.quitsmook.app.ui.screens

import android.widget.Toast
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
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.BuildConfig
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.HeroBackdrop
import com.quitsmook.app.ui.components.InfoBanner
import com.quitsmook.app.ui.components.LeafMark
import com.quitsmook.app.ui.components.PageHeading
import com.quitsmook.app.ui.components.QuitAlertDialog
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.SegmentedControl
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.formatNumber
import com.quitsmook.app.ui.util.formatRemainingLong
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

@Composable
fun SettingsScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalQuitPalette.current
    val snapshot = vm.snapshot
    val overview = snapshot.overview
    val liveElapsed = if (overview.anchor > 0) max(0L, vm.now - overview.anchor) else 0L
    val planned = overview.anchor > vm.now
    val themeModes = listOf("system", "light", "dark")
    val themeIndex = themeModes.indexOf(snapshot.themeMode).coerceAtLeast(0)
    var confirmClear by remember { mutableStateOf(false) }
    val unlocked = snapshot.badges.count { it.unlocked }
    val startText = overview.start.takeIf { it > 0 }?.let {
        Instant.ofEpochSecond(it).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm", Locale.CHINA))
    }.orEmpty()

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
            title = "设置",
            subtitle = "把QuitSmoke，调成适合你的样子。",
            onBack = onBack,
        )
        Spacer(Modifier.height(16.dp))
        HeroBackdrop(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).clickable { onNavigate("plan") },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 19.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(52.dp).clip(CircleShape).background(palette.heroText.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    LeafMark(Modifier.size(30.dp), tint = palette.heroText, accent = palette.accent)
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (planned) "准备期 · 等待出发" else "无烟计划 · 第 ${liveElapsed / 86400 + 1} 天",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.heroText,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (planned) "距离起点 ${formatRemainingLong(max(0L, overview.anchor - vm.now))}"
                        else "已坚持 ${formatRemainingLong(liveElapsed)} · 起点 $startText",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.heroMuted,
                        maxLines = 2,
                    )
                }
                Icon(Icons.Rounded.ArrowForward, contentDescription = "编辑计划", tint = palette.heroText, modifier = Modifier.size(19.dp))
            }
        }

        Spacer(Modifier.height(20.dp))
        SettingsSectionTitle("我的计划")
        SettingsCard {
            SettingsRow(
                icon = Icons.Rounded.Tune,
                title = "无烟计划与理由",
                subtitle = "起点、吸烟基准、戒烟理由",
                onClick = { onNavigate("plan") },
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Rounded.Spa,
                title = "烟瘾记录",
                subtitle = "回看每一次冲动与应对",
                onClick = { onNavigate("craving_history") },
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Rounded.EmojiEvents,
                title = "成就徽章",
                subtitle = "已收获 $unlocked / ${snapshot.badges.size} 枚",
                onClick = { onNavigate("achievements") },
            )
        }

        Spacer(Modifier.height(20.dp))
        SettingsSectionTitle("提醒与个性化")
        SettingsCard {
            Column(Modifier.padding(horizontal = 15.dp, vertical = 14.dp)) {
                Text("外观", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    "跟随系统，或选择你此刻更舒服的光线。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                SegmentedControl(
                    options = listOf("跟随系统", "浅色", "深色"),
                    selectedIndex = themeIndex,
                    onSelected = { index ->
                        val result = vm.saveSettings(mapOf("themeMode" to themeModes[index]))
                        if (result.isFailure) {
                            Toast.makeText(context, result.exceptionOrNull()?.message ?: "外观未保存", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }
            SettingsDivider()
            SettingsRow(
                icon = Icons.Rounded.NotificationsActive,
                title = "每日提醒",
                subtitle = if (snapshot.pref("reminderEnabled") == "1") "已开启 · ${snapshot.pref("reminderTime", "20:00")}" else "未开启，按自己的节奏来",
                onClick = { onNavigate("reminder") },
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Rounded.Widgets,
                title = "桌面小组件",
                subtitle = "简约计时、今日概览、快捷应对",
                onClick = { onNavigate("widgets") },
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Rounded.CloudUpload,
                title = "备份与恢复",
                subtitle = "导出 JSON、导入与本地快照",
                onClick = { onNavigate("backup") },
            )
        }

        Spacer(Modifier.height(20.dp))
        SettingsSectionTitle("关于QuitSmoke")
        QuitCard(color = palette.surfaceHigh, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LeafMark(Modifier.size(36.dp))
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text("QuitSmoke · QuitSmook", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Android 原生版 ${BuildConfig.VERSION_NAME} · 无广告 · 无网络权限",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(13.dp))
            InfoBanner(
                icon = Icons.Rounded.Lock,
                text = "所有记录离线保存在这台设备。导出的备份是明文 JSON，请放在可信的位置。卸载或更换手机前，请先把完整备份保存到应用外。",
                background = palette.sage,
                foreground = palette.onSage,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "计时、金额和健康时间轴均为估算，仅供参考。需要更多帮助时，可以向当地戒烟门诊或医生咨询。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(16.dp))
        Surface(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable { confirmClear = true },
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(21.dp))
                Column(Modifier.weight(1f)) {
                    Text("清除全部应用记录", style = MaterialTheme.typography.titleSmall)
                    Text("删除计划、日记、徽章、心愿及内部快照", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.75f))
                }
            }
        }
        Spacer(Modifier.height(13.dp))
        Text(
            "所有计划、打卡、烟瘾与呼吸记录、日记、心愿、徽章、健康感受及内部快照都会被清除，且无法从应用内恢复。你手动导出到应用外的备份不会受影响。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (confirmClear) {
        QuitAlertDialog(
            title = "清除全部记录？",
            text = "这会永久删除这台设备上的全部QuitSmoke数据，并回到首次使用状态。建议先在「备份与恢复」里导出完整备份，或确认你已有应用外的备份。",
            confirmText = "全部清除",
            destructive = true,
            onConfirm = {
                confirmClear = false
                val result = vm.resetAll()
                Toast.makeText(
                    context,
                    result.exceptionOrNull()?.message ?: "全部记录已清除",
                    Toast.LENGTH_SHORT,
                ).show()
            },
            onDismiss = { confirmClear = false },
        )
    }
}

@Composable
private fun SettingsSectionTitle(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = LocalQuitPalette.current.accent,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    QuitCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(6.dp)) {
        content()
    }
}

@Composable
private fun SettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 13.dp)
            .height(1.dp)
            .background(LocalQuitPalette.current.outlineSoft.copy(alpha = 0.55f)),
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val palette = LocalQuitPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(CircleShape).background(palette.sage),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = palette.onSage, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(1.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            Icons.Rounded.ArrowForward,
            contentDescription = "打开$title",
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(17.dp),
        )
    }
}
