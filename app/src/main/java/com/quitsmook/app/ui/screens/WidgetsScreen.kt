package com.quitsmook.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.HeroBackdrop
import com.quitsmook.app.ui.components.InfoBanner
import com.quitsmook.app.ui.components.PageHeading
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.SegmentedControl
import com.quitsmook.app.ui.theme.LocalQuitPalette

@Composable
fun WidgetsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalQuitPalette.current
    val prefs = vm.snapshot.prefs
    val themeOptions = listOf("", "light", "dark")
    val themeIndex = themeOptions.indexOf(prefs["widgetTheme"].orEmpty()).coerceAtLeast(0)
    val privacy = prefs["widgetPrivacy"] == "1"
    val showMoney = prefs["widgetMoney"] != "0"
    val showCount = prefs["widgetCount"] != "0"
    val showButtons = prefs["widgetButtons"] != "0"

    fun save(key: String, value: String) {
        val result = vm.saveSettings(mapOf(key to value))
        if (result.isFailure) {
            Toast.makeText(context, result.exceptionOrNull()?.message ?: "小组件设置未保存", Toast.LENGTH_SHORT).show()
        }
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
            title = "桌面小组件",
            subtitle = "把此刻的坚持，放在抬眼就能看见的地方。",
            onBack = onBack,
        )
        Spacer(Modifier.height(16.dp))
        HeroBackdrop(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("已戒烟", style = MaterialTheme.typography.labelMedium, color = palette.heroMuted)
                    Spacer(Modifier.weight(1f))
                    Text("QuitSmoke · 小组件预览", style = MaterialTheme.typography.labelSmall, color = palette.heroMuted)
                }
                Spacer(Modifier.height(4.dp))
                Text("128 天", style = MaterialTheme.typography.displayMedium, color = palette.heroText, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                val parts = ArrayList<String>()
                if (!privacy) {
                    if (showMoney) parts.add("已省 ¥3,200.00")
                    if (showCount) parts.add("少吸 2,560 支")
                }
                Text(
                    if (privacy || parts.isEmpty()) "今天也照顾好自己" else parts.joinToString("  ·  "),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.heroMuted,
                )
                Text(
                    "向第 180 天，稳稳走",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.heroMuted,
                    modifier = Modifier.padding(top = 12.dp),
                )
                if (!privacy && showButtons) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(shape = RoundedCornerShape(50), color = palette.accent, contentColor = palette.heroTop) {
                            Text(
                                "先缓一缓  →",
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Surface(shape = RoundedCornerShape(50), color = palette.heroText.copy(alpha = 0.13f), contentColor = palette.heroText) {
                            Text(
                                "记录今天",
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        InfoBanner(
            icon = Icons.Rounded.Widgets,
            text = "在桌面长按空白处 → 选择「小组件」→ 找到「QuitSmoke」，再添加喜欢的样式。实际尺寸由桌面启动器决定；系统大约每 30 分钟刷新一次，精确时间请打开应用查看。",
            background = palette.sage,
            foreground = palette.onSage,
        )

        Spacer(Modifier.height(18.dp))
        QuitCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(17.dp)) {
            Text("小组件外观", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(3.dp))
            Text("选择跟随应用，或让小组件保持固定的浅色 / 深色。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            SegmentedControl(
                listOf("跟随应用", "浅色", "深色"),
                themeIndex,
                { index -> save("widgetTheme", themeOptions[index]) },
            )
        }
        Spacer(Modifier.height(14.dp))
        QuitCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 17.dp, vertical = 8.dp)) {
            WidgetSwitchRow(
                title = "隐私模式",
                subtitle = "隐藏金额、少吸支数与操作按钮，只留下安静的陪伴",
                checked = privacy,
                onChecked = { save("widgetPrivacy", if (it) "1" else "0") },
            )
            WidgetSwitchRow(
                title = "显示预计节省金额",
                subtitle = "在小组件上展示估算省下的钱",
                checked = showMoney,
                onChecked = { save("widgetMoney", if (it) "1" else "0") },
                enabled = !privacy,
            )
            WidgetSwitchRow(
                title = "显示预计少吸支数",
                subtitle = "在概览小组件上展示少吸的支数",
                checked = showCount,
                onChecked = { save("widgetCount", if (it) "1" else "0") },
                enabled = !privacy,
            )
            WidgetSwitchRow(
                title = "显示快捷操作",
                subtitle = "显示「先缓一缓」「记录今天」等按钮",
                checked = showButtons,
                onChecked = { save("widgetButtons", if (it) "1" else "0") },
                enabled = !privacy,
            )
        }
        Spacer(Modifier.height(15.dp))
        QuitCard(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            color = palette.surfaceHigh,
        ) {
            Text("三种样式", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text("· 简约计时 2 × 2：天数和节省金额一眼可见\n· 戒烟概览 4 × 2：进度、少吸支数与今日足迹\n· 快捷应对 4 × 1：烟瘾来时，一步打开呼吸练习", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(7.dp))
            Text("小提示：隐私模式开启时，快捷操作也会隐藏。这是为了让桌面在别人眼里保持安静。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WidgetSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val palette = LocalQuitPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.5f),
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked && enabled,
            onCheckedChange = onChecked,
            enabled = enabled,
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
