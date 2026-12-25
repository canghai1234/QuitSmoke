package com.quitsmook.app.ui.screens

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
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.quitsmook.app.system.ReminderScheduler
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.InfoBanner
import com.quitsmook.app.ui.components.PageHeading
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.QuitAlertDialog
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.SectionHeading
import com.quitsmook.app.ui.components.SoftButton
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.readTextFromUri
import com.quitsmook.app.ui.util.writeTextToUri
import com.quitsmook.app.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupScreen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalQuitPalette.current
    val info = remember(vm.dataRevision) { vm.repository.getDatabaseInfo() }
    val snapshots = remember(vm.dataRevision) { vm.repository.listSnapshots() }
    var pendingExport by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<String?>(null) }
    var pendingSnapshot by remember { mutableStateOf<File?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    fun finishImport(): Boolean {
        vm.refresh()
        runCatching { ReminderScheduler.schedule(context) }
        runCatching { WidgetUpdater.updateAll(context, vm.snapshot) }
        return true
    }

    fun restoreRaw(raw: String, successMessage: String) {
        scope.launch {
            busy = true
            error = null
            val result = withContext(Dispatchers.IO) { vm.repository.importBackup(raw) }
            if (result.isSuccess) {
                withContext(Dispatchers.Main) { finishImport() }
                Toast.makeText(context, successMessage, Toast.LENGTH_LONG).show()
            } else {
                error = result.exceptionOrNull()?.message ?: "恢复失败，原始数据未变动"
            }
            busy = false
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val payload = pendingExport
        pendingExport = null
        if (uri != null && payload != null) {
            scope.launch {
                busy = true
                error = null
                val result = withContext(Dispatchers.IO) { writeTextToUri(context, uri, payload) }
                if (result.isSuccess) {
                    Toast.makeText(context, "完整备份已导出到所选位置。", Toast.LENGTH_LONG).show()
                } else {
                    error = result.exceptionOrNull()?.message ?: "导出失败"
                }
                busy = false
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                error = null
                val result = withContext(Dispatchers.IO) { readTextFromUri(context, uri) }
                if (result.isSuccess) pendingImport = result.getOrNull()
                else error = result.exceptionOrNull()?.message ?: "无法读取所选文件"
                busy = false
            }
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
            title = "备份与恢复",
            subtitle = "给这段路，留一份可以带走的底稿。",
            onBack = onBack,
        )
        Spacer(Modifier.height(16.dp))
        QuitCard(color = palette.sage, border = false, contentPadding = androidx.compose.foundation.layout.PaddingValues(17.dp)) {
            Text("本机数据", style = MaterialTheme.typography.labelMedium, color = palette.onSage.copy(alpha = 0.72f))
            Spacer(Modifier.height(11.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                CountMetric("打卡", info.checkins)
                CountMetric("烟瘾", info.cravings)
                CountMetric("呼吸", info.breathingSessions)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                CountMetric("心愿", info.goals)
                CountMetric("身体感受", info.healthRecords)
                CountMetric("徽章", info.badges)
            }
        }
        Spacer(Modifier.height(12.dp))
        InfoBanner(
            icon = Icons.Rounded.Info,
            text = "备份是明文 JSON，包含日记、健康感受和戒烟记录。请选择可信的本机位置保存；也可以恢复旧 Qt 版本导出的同格式备份。",
            background = palette.goldSoft,
        )
        Spacer(Modifier.height(18.dp))
        SectionHeading(
            eyebrow = "TAKE IT WITH YOU",
            title = "完整备份",
            subtitle = "通过系统文件选择器保存到应用外，换手机时再带回来。",
        )
        Spacer(Modifier.height(11.dp))
        PrimaryButton(
            text = if (busy) "正在处理，请稍候…" else "导出完整备份",
            onClick = {
                error = null
                scope.launch {
                    busy = true
                    val json = withContext(Dispatchers.IO) { runCatching { vm.repository.exportBackupJson() } }
                    busy = false
                    if (json.isSuccess) {
                        pendingExport = json.getOrNull()
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                        exportLauncher.launch("QuitSmoke_$stamp.json")
                    } else {
                        error = json.exceptionOrNull()?.message ?: "无法生成备份"
                    }
                }
            },
            enabled = !busy,
            icon = Icons.Rounded.FileUpload,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(9.dp))
        SoftButton(
            text = "从文件恢复",
            onClick = {
                error = null
                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            enabled = !busy,
            icon = Icons.Rounded.FileDownload,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "恢复会覆盖当前应用内记录，执行前会自动保留一份本地快照。建议先导出一份当前备份。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (error != null) {
            Spacer(Modifier.height(11.dp))
            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(16.dp)) {
                Text(
                    error.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth().padding(13.dp),
                )
            }
        }

        Spacer(Modifier.height(25.dp))
        SectionHeading(
            eyebrow = "LOCAL SNAPSHOTS",
            title = "本地自动快照",
            subtitle = "每周首次启动及导入前自动保留，最多保留最近 5 份。",
        )
        Spacer(Modifier.height(11.dp))
        if (snapshots.isEmpty()) {
            QuitCard {
                Text(
                    "还没有本地快照。创建计划后，应用会在每周首次启动时自动留下快照。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            snapshots.forEachIndexed { index, file ->
                if (index > 0) Spacer(Modifier.height(8.dp))
                SnapshotRow(file = file, enabled = !busy, onRestore = { pendingSnapshot = file })
            }
        }

        Spacer(Modifier.height(24.dp))
        SectionHeading(eyebrow = "WITH CARE", title = "重新开始之前")
        Spacer(Modifier.height(11.dp))
        Surface(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable(enabled = !busy) { confirmClear = true },
            shape = RoundedCornerShape(20.dp),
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
                    Text("会同时删除全部计划、日记、徽章、心愿与内部快照", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.75f))
                }
            }
        }
        Spacer(Modifier.height(13.dp))
        Text(
            "清除操作不可撤销，也不会影响你手动导出到应用外的备份。建议先完成导出，再继续。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    pendingImport?.let { raw ->
        QuitAlertDialog(
            title = "用这个备份覆盖本机记录？",
            text = "恢复会替换当前全部应用记录。应用会先自动保留一份本地快照，但请在确认前确保所选文件来源可信。",
            confirmText = if (busy) "正在恢复…" else "覆盖并恢复",
            onConfirm = {
                if (!busy) {
                    val text = raw
                    pendingImport = null
                    restoreRaw(text, "备份已恢复并校验完成。")
                }
            },
            onDismiss = { if (!busy) pendingImport = null },
        )
    }
    pendingSnapshot?.let { file ->
        QuitAlertDialog(
            title = "恢复这份本地快照？",
            text = "${file.name}\n\n这会覆盖当前应用内记录。应用会先自动保留一份当前快照，再执行恢复。",
            confirmText = if (busy) "正在恢复…" else "恢复快照",
            onConfirm = {
                if (!busy) {
                    val picked = file
                    pendingSnapshot = null
                    val raw = runCatching { picked.readText(Charsets.UTF_8) }.getOrNull()
                    if (raw == null) error = "无法读取这份本地快照"
                    else restoreRaw(raw, "本地快照已恢复。")
                }
            },
            onDismiss = { if (!busy) pendingSnapshot = null },
        )
    }
    if (confirmClear) {
        QuitAlertDialog(
            title = "清除全部应用记录？",
            text = "所有计划、打卡、烟瘾、呼吸、日记、心愿、徽章、身体感受与内部快照都会被删除，应用会回到首次使用状态。你手动导出到应用外的备份不受影响。",
            confirmText = "全部清除",
            destructive = true,
            onConfirm = {
                confirmClear = false
                val result = vm.resetAll()
                Toast.makeText(context, result.exceptionOrNull()?.message ?: "全部记录已清除。", Toast.LENGTH_LONG).show()
            },
            onDismiss = { confirmClear = false },
        )
    }
}

@Composable
private fun CountMetric(label: String, value: Int) {
    val palette = LocalQuitPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$value", style = MaterialTheme.typography.titleLarge, color = palette.onSage)
        Spacer(Modifier.height(1.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.onSage.copy(alpha = 0.7f))
    }
}

@Composable
private fun SnapshotRow(file: File, enabled: Boolean, onRestore: () -> Unit) {
    val palette = LocalQuitPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(CircleShape).background(palette.goldSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = palette.gold, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                file.name.removePrefix("QuitSmook_").removeSuffix(".json").replace("_", " "),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "${"%.1f".format(Locale.US, file.length() / 1024.0)} KB · 本地快照",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SoftButton(
            text = "恢复",
            onClick = onRestore,
            enabled = enabled,
            height = 38.dp,
            modifier = Modifier.width(74.dp),
        )
    }
}
