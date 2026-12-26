package com.quitsmook.app.ui.v3

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.quitsmook.app.data.BackupCrypto
import com.quitsmook.app.system.ReminderScheduler
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.LeafMark
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.QuitAlertDialog
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.QuitTextField
import com.quitsmook.app.ui.components.SoftButton
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.readTextFromUri
import com.quitsmook.app.ui.util.showDatePicker
import com.quitsmook.app.ui.util.showTimePicker
import com.quitsmook.app.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun V3OnboardingScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val palette = LocalQuitPalette.current
    val scope = rememberCoroutineScope()
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pendingLegacyBackup by remember { mutableStateOf<String?>(null) }
    var encryptedBackupRaw by remember { mutableStateOf<String?>(null) }
    var passwordSheet by remember { mutableStateOf(false) }
    var pendingRaw by remember { mutableStateOf<String?>(null) }
    var pendingSummary by remember { mutableStateOf<BackupSummary?>(null) }

    fun importLegacy(raw: String) {
        scope.launch {
            busy = true; error = null
            val result = withContext(Dispatchers.IO) { runCatching { vm.repository.importBackup(raw).getOrThrow() } }
            if (result.isSuccess) {
                vm.refresh(showBadgeToast = false)
                runCatching { ReminderScheduler.schedule(context) }
                runCatching { WidgetUpdater.updateAll(context, vm.snapshot) }
            } else {
                error = result.exceptionOrNull()?.message ?: "无法恢复这个备份"
            }
            busy = false
        }
    }

    fun showSummary(raw: String) {
        try {
            pendingSummary = backupSummary(raw)
            pendingRaw = raw
            error = null
        } catch (e: Exception) {
            error = e.message ?: "这份文件不是有效的QuitSmoke备份。"
        }
    }

    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true; error = null
            val result = withContext(Dispatchers.IO) { readTextFromUri(context, uri) }
            if (result.isSuccess) {
                val raw = result.getOrThrow()
                when {
                    BackupCrypto.isEncrypted(raw) -> {
                        encryptedBackupRaw = raw
                        passwordSheet = true
                    }
                    raw.length > 128_000_000 -> error = "备份文件过大，无法在引导页读取。"
                    else -> pendingLegacyBackup = raw
                }
            } else error = result.exceptionOrNull()?.message ?: "无法恢复这个备份"
            busy = false
        }
    }

    com.quitsmook.app.ui.coast.Welcome(vm, busy, error,
        onError = { error = it },
        restore = { if (!busy) restore.launch(arrayOf("application/json", "text/plain", "*/*")) },
    )

    if (passwordSheet) {
        BackupPasswordSheet(
            mode = "import",
            onDismiss = { if (!busy) { passwordSheet = false; encryptedBackupRaw = null } },
            onConfirm = { password ->
                val raw = encryptedBackupRaw
                passwordSheet = false
                if (raw != null) scope.launch {
                    busy = true; error = null
                    val result = withContext(Dispatchers.Default) { runCatching { BackupCrypto.decrypt(raw, password) } }
                    busy = false
                    if (result.isSuccess) {
                        showSummary(result.getOrThrow())
                    } else {
                        error = result.exceptionOrNull()?.message ?: "口令不正确，或备份已损坏、被修改。"
                        encryptedBackupRaw = null
                    }
                }
            },
        )
    }

    pendingLegacyBackup?.let { raw ->
        QuitAlertDialog(
            title = "导入旧版明文备份？",
            text = "这份旧备份没有加密，日记、烟瘾和健康感受等文字可被直接读取。只在你信任文件来源时继续。\n\n继续后会先显示备份摘要，再由你确认是否覆盖当前计划与记录；恢复前自动保存本机快照。",
            confirmText = "我了解风险，查看摘要",
            onConfirm = {
                pendingLegacyBackup = null
                showSummary(raw)
            },
            onDismiss = { pendingLegacyBackup = null },
        )
    }

    pendingRaw?.let { raw ->
        val s = pendingSummary
        QuitAlertDialog(
            title = "用这个备份覆盖当前记录？",
            text = if (s == null) "备份会替换当前计划与记录；恢复前会自动保留本机快照。" else "备份时间：${displayBackupTime(s.created)}\n\n包含：打卡 ${s.checkins} 条 · 烟瘾 ${s.cravings} 条 · 心愿 ${s.goals} 条 · 健康感受 ${s.health} 条 · 呼吸记录 ${s.breathing} 条（以及设置等）。\n\n会覆盖当前记录；恢复前自动创建本机快照。",
            confirmText = if (busy) "正在恢复…" else "覆盖并恢复",
            onConfirm = {
                if (!busy) {
                    pendingRaw = null
                    pendingSummary = null
                    importLegacy(raw)
                }
            },
            onDismiss = { if (!busy) { pendingRaw = null; pendingSummary = null } },
        )
    }
}

private fun displayBackupTime(ts: Long): String =
    if (ts <= 0) "时间未知" else Instant.ofEpochSecond(ts).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm", Locale.CHINA))
