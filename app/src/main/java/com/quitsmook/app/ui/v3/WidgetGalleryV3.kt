package com.quitsmook.app.ui.v3

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.sp
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.QuitAlertDialog
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.SegmentedControl
import com.quitsmook.app.widget.CompactWidgetProvider
import com.quitsmook.app.widget.GrowthWidgetProvider
import com.quitsmook.app.widget.QuickWidgetProvider
import com.quitsmook.app.widget.SummaryWidgetProvider
import com.quitsmook.app.widget.UrgeWidgetProvider
import com.quitsmook.app.widget.WidgetUpdater

private data class WidgetInfo(val emoji: String, val title: String, val size: String, val description: String, val preview: String, val provider: Class<*>)

private val WIDGETS = listOf(
    WidgetInfo("⏱️", "静默计时", "2×2", "抬眼就能看到走了多远。计时由系统 Chronometer 实时走秒。", "第 6 天   01:33:33   抽枝 · 第 4 阶段", CompactWidgetProvider::class.java),
    WidgetInfo("🌿", "健康与收获", "4×2", "下一健康节点、进度、预计节省与少吸支数；金额可在隐私模式隐藏。", "第 6 天 · 下一节点 2–12周 · 预计节省 ¥3,174", SummaryWidgetProvider::class.java),
    WidgetInfo("🫶", "快捷行动", "4×1", "桌面一键「烟瘾来了」或「今天没抽」，不用先打开应用。", "烟瘾来了    /    今天没抽", QuickWidgetProvider::class.java),
    WidgetInfo("🌱", "成长激励", "4×2", "成长阶段、今日一小步与下一阶段；只升不降。", "抽枝 · 第 4 阶段   今日一小步：把水杯放到手边", GrowthWidgetProvider::class.java),
    WidgetInfo("📈", "烟瘾雷达", "2×2", "近 7 天烟瘾记录、抵抗率、最常见场景；点开看完整分布。", "5 次记录 · 扛过 4 次 · 抵抗率 80%", UrgeWidgetProvider::class.java),
)

@Composable
fun WidgetGalleryV3Screen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val snapshot = vm.snapshot
    val themeOptions = listOf("", "light", "dark")
    var theme by rememberSaveable { mutableStateOf(snapshot.pref("widgetTheme", "")) }
    var privacy by rememberSaveable { mutableStateOf(snapshot.pref("widgetPrivacy", "0") == "1") }
    var help by remember { mutableStateOf<String?>(null) }

    fun save(key: String, value: String) {
        val r = vm.saveSettings(mapOf(key to value))
        if (r.isFailure) Toast.makeText(context, r.exceptionOrNull()?.message ?: "小组件设置未保存", Toast.LENGTH_SHORT).show()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        V3TopBar(title = "桌面小工具", subtitle = "把QuitSmoke放在桌面，抬眼就能看到走了多远。", onBack = onBack)
        V3Banner("计时实时走秒；金额、健康节点等会在打卡、打开应用、本地午夜、系统周期或手动刷新时更新。其他数据不会每秒刷新。", tone = "sage")
        V3Banner("每个小工具都有自己的设置：添加后长按桌面小工具 → 铅笔（设置 / 重新配置），可单独选择样式与隐私；部分启动器会在添加时自动弹出设置。下面的是未单独设置时的默认值。", tone = "accent")
        WIDGETS.forEach { w ->
            QuitCard(contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(w.emoji, fontSize = 27.sp)
                    Spacer(Modifier.width(9.dp))
                    Column(Modifier.weight(1f)) {
                        Text(w.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(w.size, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(w.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(7.dp))
                V3Banner("预览 · ${w.preview}")
                Spacer(Modifier.height(9.dp))
                PrimaryButton("添加到桌面", {
                    val ok = WidgetUpdater.requestPin(context, w.provider)
                    if (!ok) {
                        help = "这个桌面不支持直接添加，请长按桌面空白处 → 小组件 → QuitSmoke → 选择「${w.title}」。添加后可长按调整大小。"
                    } else {
                        Toast.makeText(context, "请在系统弹窗中确认添加到桌面", Toast.LENGTH_SHORT).show()
                    }
                }, Modifier.fillMaxWidth(), height = 46.dp)
            }
        }
        QuitCard(contentPadding = PaddingValues(16.dp)) {
            Text("默认样式（未单独设置的小工具）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(7.dp))
            SegmentedControl(
                options = listOf("跟随系统", "浅色", "深色"),
                selectedIndex = themeOptions.indexOf(theme).coerceAtLeast(0),
                onSelected = { idx -> theme = themeOptions[idx]; save("widgetTheme", theme) },
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("默认隐私模式", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text("隐藏金额、少吸支数与具体场景。小工具始终不显示日记、个人理由和心愿名称。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = privacy, onCheckedChange = { privacy = it; save("widgetPrivacy", if (it) "1" else "0") })
            }
        }
        Spacer(Modifier.height(16.dp))
    }
    help?.let {
        QuitAlertDialog(
            title = "怎样把QuitSmoke加到桌面",
            text = it,
            confirmText = "知道了",
            onConfirm = { help = null },
            onDismiss = { help = null },
        )
    }
}
