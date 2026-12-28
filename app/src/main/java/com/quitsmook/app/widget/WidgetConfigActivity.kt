package com.quitsmook.app.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.content.res.Configuration
import androidx.compose.ui.unit.DpSize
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
import com.quitsmook.app.data.AppSnapshot
import com.quitsmook.app.ui.coast.WidgetPreview
import com.quitsmook.app.ui.components.SegmentedControl
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.theme.QuitSmokeTheme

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
        val provider = WidgetUpdater.providers.find { it.name == providerName } ?: run {
            finish()
            return
        }
        val snapshot = repo.loadSnapshot()
        val options = AppWidgetManager.getInstance(this).getAppWidgetOptions(widgetId)
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val width = options.getInt(if (landscape) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val height = options.getInt(if (landscape) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        val previewSize = if (width > 0 && height > 0) DpSize(width.dp,height.dp) else null
        setContent {
            QuitSmokeTheme(themeMode = "system") {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
                    WidgetConfigContent(
                        repo = repo, snapshot = snapshot, provider = provider, previewSize = previewSize,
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
private fun WidgetConfigContent(repo: QuitRepository, snapshot: AppSnapshot, provider: Class<*>, previewSize: DpSize?, initialTheme: String, initialPrivacy: Boolean, onCancel: () -> Unit, onSave: (String, Boolean) -> Unit) {
    var theme by rememberSaveable { mutableStateOf(initialTheme) }
    var privacy by rememberSaveable { mutableStateOf(initialPrivacy) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("小组件设置", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Text(WidgetUpdater.name(provider) + " · 仅应用到当前组件", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val preview = snapshot.copy(prefs = snapshot.prefs + mapOf("widgetTheme" to theme, "widgetPrivacy" to if (privacy) "1" else "0"))
        WidgetPreview(repo, preview, provider, Modifier.align(Alignment.CenterHorizontally), previewSize)
        QuitCard(contentPadding = PaddingValues(16.dp)) {
            Text("外观", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            val modes = listOf("system", "light", "dark")
            SegmentedControl(listOf("跟随系统", "浅色", "深色"), modes.indexOf(theme), { theme = modes[it] })
        }
        QuitCard(contentPadding = PaddingValues(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("隐私模式", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(3.dp))
                    Text("隐藏戒烟字样、金额和支数。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = privacy, onCheckedChange = { privacy = it })
            }
        }
        PrimaryButton("保存并应用", { onSave(theme, privacy) }, Modifier.fillMaxWidth())
        TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("取消") }
        Spacer(Modifier.height(16.dp))
    }
}
