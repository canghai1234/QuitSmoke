package com.quitsmook.app.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quitsmook.app.data.QuitRepository
import com.quitsmook.app.ui.components.PillTag
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.theme.QuitSmokeTheme
import com.quitsmook.app.ui.v3.V3Banner

/**
 * Launched by the launcher for a freshly placed widget, and again from the
 * widget's "reconfigure" action. Each instance stores its own theme/privacy.
 */
class WidgetConfigActivity : ComponentActivity() {
    private var widgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        enableEdgeToEdge()
        val existing = WidgetConfigStore.read(this, widgetId)
        val repo = QuitRepository(applicationContext)
        val initialTheme = existing?.theme ?: when (repo.v3Get("widgetTheme", "")) {
            "light" -> "light"
            "dark" -> "dark"
            else -> "system"
        }
        val initialPrivacy = existing?.privacy ?: (repo.v3Get("widgetPrivacy", "0") == "1")
        val providerName = runCatching { AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)?.provider?.className.orEmpty() }.getOrDefault("")
        val kind = when {
            providerName.endsWith("CompactWidgetProvider") -> "专注计时"
            providerName.endsWith("SummaryWidgetProvider") -> "无烟概览"
            providerName.endsWith("QuickWidgetProvider") -> "快捷行动"
            providerName.endsWith("GrowthWidgetProvider") -> "心愿进度"
            providerName.endsWith("UrgeWidgetProvider") -> "烟瘾回顾"
            providerName.endsWith("BadgeWidgetProvider") -> "徽章收藏"
            providerName.endsWith("HealthWidgetProvider") -> "健康恢复"
            else -> "桌面小组件"
        }
        setContent {
            QuitSmokeTheme(themeMode = "system") {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
                    WidgetConfigContent(
                        kind = kind,
                        initialTheme = initialTheme,
                        initialPrivacy = initialPrivacy,
                        onCancel = { finish() },
                        onSave = { theme, privacy ->
                            WidgetConfigStore.save(this, widgetId, theme, privacy)
                            WidgetUpdater.updateAll(this)
                            setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                            finish()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetConfigContent(kind: String, initialTheme: String, initialPrivacy: Boolean, onCancel: () -> Unit, onSave: (String, Boolean) -> Unit) {
    var theme by rememberSaveable { mutableStateOf(initialTheme) }
    var privacy by rememberSaveable { mutableStateOf(initialPrivacy) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("小组件设置", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Text("$kind · 这里的设置只影响这一个桌面小组件，保存在本机。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        QuitCard(contentPadding = PaddingValues(16.dp)) {
            Text("外观", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("system" to "跟随系统", "light" to "浅色", "dark" to "深色").forEach { (id, label) ->
                    PillTag(label, theme == id, { theme = id }, modifier = Modifier.weight(1f))
                }
            }
        }
        QuitCard(contentPadding = PaddingValues(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("隐私模式", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(3.dp))
                    Text("仅此组件隐藏戒烟字样、金额、少吸支数和具体内容。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = privacy, onCheckedChange = { privacy = it })
            }
            Spacer(Modifier.height(8.dp))
            V3Banner("桌面不会显示日记、戒烟理由或心愿名称。计时由系统自动更新，其他内容在记录变更或系统刷新时更新。", tone = "sage")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCancel) { Text("取消") }
            Spacer(Modifier.weight(1f))
        }
        PrimaryButton("保存并应用", { onSave(theme, privacy) }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(16.dp))
    }
}
