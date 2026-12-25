package com.quitsmook.app.ui.v3

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.quitsmook.app.data.BackupCrypto
import com.quitsmook.app.data.BackupCryptoException
import com.quitsmook.app.system.ReminderScheduler
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.QuitAlertDialog
import com.quitsmook.app.ui.components.QuitBottomSheet
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.QuitTextField
import com.quitsmook.app.ui.components.SheetHeading
import com.quitsmook.app.ui.components.SoftButton
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.readTextFromUri
import com.quitsmook.app.ui.util.writeTextToUri
import com.quitsmook.app.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class BackupSummary(
    val created: Long,
    val checkins: Int,
    val cravings: Int,
    val goals: Int,
    val health: Int,
    val breathing: Int,
)

internal fun backupSummary(raw: String): BackupSummary {
    val root = try { JSONObject(raw) } catch (_: Exception) { throw IllegalArgumentException("这份文件不是QuitSmoke备份。") }
    if (root.optString("app") != "QuitSmook" || root.optInt("version") != 1 || root.optInt("schema") != 1) {
        throw IllegalArgumentException("备份版本或格式不受支持。")
    }
    val data = root.optJSONObject("data") ?: throw IllegalArgumentException("备份缺少数据。")
    fun count(name: String): Int = data.optJSONArray(name)?.length() ?: 0
    return BackupSummary(
        created = root.optLong("created", 0L),
        checkins = count("checkins"),
        cravings = count("cravings"),
        goals = count("goals"),
        health = count("health_records"),
        breathing = count("breathing_sessions"),
    )
}

private fun displayTime(ts: Long): String =
    if (ts <= 0) "时间未知" else Instant.ofEpochSecond(ts).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm", Locale.CHINA))

@Composable
fun BackupV3Screen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalQuitPalette.current
    val info = remember(vm.dataRevision) { vm.repository.getDatabaseInfo() }
    val snapshots = remember(vm.dataRevision) { vm.repository.listSnapshots() }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var lastExportAt by remember(vm.dataRevision) { mutableLongStateOf(vm.repository.v3Get("lastBackupExportAt", "0").toLongOrNull() ?: 0L) }
    var hideReminder by rememberSaveable { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<String?>(null) }
    var pendingRaw by remember { mutableStateOf<String?>(null) }
    var pendingSummary by remember { mutableStateOf<BackupSummary?>(null) }
    var pendingSnapshot by remember { mutableStateOf<File?>(null) }
    var legacyWarning by remember { mutableStateOf<String?>(null) }
    var passwordMode by remember { mutableStateOf<String?>(null) } // export / import
    var importPasswordRaw by remember { mutableStateOf<String?>(null) }
    var clearConfirm by remember { mutableStateOf(false) }

    fun finishImport() {
        vm.refresh(showBadgeToast = false)
        runCatching { ReminderScheduler.schedule(context) }
        runCatching { WidgetUpdater.updateAll(context, vm.snapshot) }
    }

    fun restoreRaw(raw: String, success: String) {
        scope.launch {
            busy = true; error = null; message = null
            val result = withContext(Dispatchers.IO) { runCatching { vm.repository.importBackup(raw).getOrThrow() } }
            if (result.isSuccess) {
                withContext(Dispatchers.Main) { finishImport() }
                message = success
            } else error = result.exceptionOrNull()?.message ?: "恢复失败，原始数据没有改动。"
            busy = false
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val payload = pendingExport
        pendingExport = null
        if (uri != null && payload != null) {
            scope.launch {
                busy = true; error = null
                val result = withContext(Dispatchers.IO) { runCatching { writeTextToUri(context, uri, payload).getOrThrow() } }
                if (result.isSuccess) {
                    val now = vm.repository.nowSec()
                    vm.putExtra("lastBackupExportAt", now.toString())
                    lastExportAt = now
                    message = "加密备份已导出（${displayTime(now)}）。文件只有口令可以打开，请把口令与文件分开保管。"
                } else error = result.exceptionOrNull()?.message ?: "导出失败"
                busy = false
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true; error = null; message = null
                val raw = withContext(Dispatchers.IO) { readTextFromUri(context, uri) }
                if (raw.isSuccess) {
                    val text = raw.getOrThrow()
                    if (text.length > 180_000_000) error = "文件过大，已拒绝导入。原始数据没有改动。"
                    else if (BackupCrypto.isEncrypted(text)) {
                        importPasswordRaw = text
                        passwordMode = "import"
                    } else {
                        legacyWarning = text
                    }
                } else error = raw.exceptionOrNull()?.message ?: "无法读取所选文件"
                busy = false
            }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        V3TopBar(title = "备份与恢复", subtitle = "给这段路，留一份可以带走的底稿。", onBack = onBack)
        if (lastExportAt == 0L || vm.now - lastExportAt > 30L * 86400L) {
            if (!hideReminder) {
                QuitCard(color = palette.sage, contentPadding = PaddingValues(14.dp)) {
                    Text(if (lastExportAt == 0L) "还没有导出过应用外备份" else "距离上次导出已经超过 30 天", style = MaterialTheme.typography.titleMedium, color = palette.onSage, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(3.dp))
                    Text("手机丢失、卸载或换机都会带走本机记录。建议现在导出一份加密备份。", style = MaterialTheme.typography.bodySmall, color = palette.onSage.copy(alpha = 0.85f))
                    Row { TextButton(onClick = { hideReminder = true }, contentPadding = PaddingValues(0.dp)) { Text("7 天内不再提醒", color = palette.onSage, style = MaterialTheme.typography.labelMedium) } }
                }
            }
        }
        V3Banner("默认加密导出：AES-256-GCM + PBKDF2（21 万次）。口令至少 12 位，不保存、不上传；忘记口令无法找回。旧版明文备份只在隐私警示后才能导入。", tone = "sage")
        QuitCard(contentPadding = PaddingValues(15.dp)) {
            Text("本机记录", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text("打卡 ${info.checkins} · 烟瘾 ${info.cravings} · 心愿 ${info.goals} · 身体感受 ${info.healthRecords} · 本地快照 ${snapshots.size}/5", style = MaterialTheme.typography.bodyMedium)
            if (lastExportAt > 0) { Spacer(Modifier.height(3.dp)); Text("上次导出：${displayTime(lastExportAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        QuitCard(contentPadding = PaddingValues(16.dp)) {
            Text("导出加密备份", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text("包含计划、打卡、烟瘾、日记、健康感受、心愿、成长峰值、展示/小工具偏好等全部应用内数据。通过系统文件选择器保存到应用外。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(11.dp))
            PrimaryButton(if (busy) "正在处理，请稍候…" else "导出加密备份", { error = null; passwordMode = "export" }, Modifier.fillMaxWidth(), enabled = !busy)
        }
        QuitCard(contentPadding = PaddingValues(16.dp)) {
            Text("恢复备份", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text("支持加密备份和旧版明文备份。恢复前会自动创建本机快照；口令错误、文件被篡改或截断时，原始数据保持不变。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            SoftButton("从文件恢复", { error = null; importLauncher.launch(arrayOf("application/octet-stream", "application/json", "text/plain", "*/*")) }, modifier = Modifier.fillMaxWidth(), enabled = !busy)
        }
        message?.let { V3Banner(it, tone = "sage") }
        error?.let { V3Banner(it, tone = "accent") }
        Spacer(Modifier.height(2.dp))
        Text("应用私有快照", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text("每周首次启动及导入前自动保留，最多 5 份，仅在本应用私有目录。卸载或清除全部记录会一并删除。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (snapshots.isEmpty()) QuitCard { Text("还没有本地快照。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        else snapshots.forEach { file ->
            QuitCard(contentPadding = PaddingValues(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(file.name.removePrefix("QuitSmook_").removeSuffix(".json").replace("_", " "), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text("${"%.1f".format(Locale.US, file.length() / 1024.0)} KB · 本地快照", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    SoftButton("恢复", { pendingSnapshot = file }, modifier = Modifier.width(72.dp), height = 38.dp, enabled = !busy)
                }
            }
        }
        TextButton(onClick = { clearConfirm = true }, enabled = !busy) { Text("清除全部应用记录", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Text("清除会删除全部计划、记录、心愿、成长阶段与本机快照；应用外已导出的备份不受影响。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(18.dp))
    }

    if (passwordMode != null) {
        BackupPasswordSheet(
            mode = passwordMode!!,
            onDismiss = { if (!busy) { passwordMode = null; importPasswordRaw = null } },
            onConfirm = { password ->
                val mode = passwordMode
                passwordMode = null
                when (mode) {
                    "export" -> scope.launch {
                        busy = true; error = null; message = null
                        val result = withContext(Dispatchers.Default) { runCatching { BackupCrypto.encrypt(vm.repository.exportBackupJson(), password) } }
                        busy = false
                        if (result.isSuccess) {
                            pendingExport = result.getOrThrow()
                            val stamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.US).format(Instant.ofEpochSecond(vm.repository.nowSec()).atZone(ZoneId.systemDefault()))
                            exportLauncher.launch("QuitSmoke_$stamp.qxbackup")
                        } else error = result.exceptionOrNull()?.message ?: "无法生成加密备份。"
                    }
                    "import" -> {
                        val raw = importPasswordRaw
                        importPasswordRaw = null
                        if (raw != null) scope.launch {
                            busy = true; error = null; message = null
                            val result = withContext(Dispatchers.Default) { runCatching { BackupCrypto.decrypt(raw, password) } }
                            busy = false
                            if (result.isSuccess) {
                                val plain = result.getOrThrow()
                                try {
                                    pendingSummary = backupSummary(plain)
                                    pendingRaw = plain
                                } catch (e: Exception) { error = e.message ?: "备份格式不受支持。" }
                            } else error = result.exceptionOrNull()?.message ?: "口令不正确或备份已损坏。"
                        }
                    }
                }
            },
        )
    }

    legacyWarning?.let { raw ->
        QuitAlertDialog(
            title = "这是一个旧版明文备份",
            text = "这份文件没有加密，里面的日记、烟瘾、健康感受等文字可被直接读取。只在你信任文件来源时继续。\n\n继续后会先显示摘要，再由你确认是否覆盖本机记录；恢复前会自动创建本机快照。",
            confirmText = "我了解风险，查看摘要",
            onConfirm = {
                legacyWarning = null
                try {
                    pendingSummary = backupSummary(raw)
                    pendingRaw = raw
                } catch (e: Exception) { error = e.message ?: "这份文件不是有效的QuitSmoke备份。" }
            },
            onDismiss = { legacyWarning = null },
        )
    }
    pendingRaw?.let { raw ->
        val s = pendingSummary
        QuitAlertDialog(
            title = "用这个备份覆盖本机记录？",
            text = if (s == null) "这份备份会替换本机全部应用内记录。应用会先自动创建一份本机快照。" else "备份时间：${displayTime(s.created)}\n\n包含：打卡 ${s.checkins} 条 · 烟瘾 ${s.cravings} 条 · 心愿 ${s.goals} 条 · 健康感受 ${s.health} 条 · 呼吸记录 ${s.breathing} 条（以及设置等）。\n\n会覆盖本机当前全部应用内记录；恢复前自动创建本机快照。确认后立即恢复。",
            confirmText = if (busy) "正在恢复…" else "覆盖并恢复",
            onConfirm = {
                if (!busy) {
                    pendingRaw = null; pendingSummary = null
                    restoreRaw(raw, "备份已恢复并完成校验。今日、足迹、改变、提醒、小工具与展示模式都已刷新。")
                }
            },
            onDismiss = { if (!busy) { pendingRaw = null; pendingSummary = null } },
        )
    }
    pendingSnapshot?.let { file ->
        QuitAlertDialog(
            title = "恢复这份本地快照？",
            text = "${file.name}\n\n这会覆盖当前应用内记录。应用会先自动保留一份当前快照，再执行恢复。",
            confirmText = if (busy) "正在恢复…" else "恢复快照",
            onConfirm = {
                if (!busy) {
                    pendingSnapshot = null
                    val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
                    if (raw == null) error = "无法读取这份本地快照" else restoreRaw(raw, "本地快照已恢复。")
                }
            },
            onDismiss = { if (!busy) pendingSnapshot = null },
        )
    }
    if (clearConfirm) {
        QuitAlertDialog(
            title = "清除全部应用记录？",
            text = "将删除全部计划、打卡、烟瘾、日记、心愿、健康感受、成长阶段与本机快照，应用会回到首次使用状态。你手动导出到应用外的备份不受影响。",
            confirmText = "确认清除",
            destructive = true,
            onConfirm = { clearConfirm = false; vm.resetAll() },
            onDismiss = { clearConfirm = false },
        )
    }
}

@Composable
internal fun BackupPasswordSheet(mode: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val export = mode == "export"
    var password by rememberSaveable(mode) { mutableStateOf("") }
    var again by rememberSaveable(mode) { mutableStateOf("") }
    var error by rememberSaveable(mode) { mutableStateOf<String?>(null) }
    QuitBottomSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 700.dp).verticalScroll(rememberScrollState())) {
            SheetHeading(
                title = if (export) "给备份设一个口令" else "输入备份口令",
                subtitle = if (export) "至少 ${BackupCrypto.MIN_PASSWORD_LENGTH} 位并重复输入。口令不会保存，忘记后无法找回，也无法恢复这份备份。" else "口令只在这台设备上用于解密；不会上传。",
            )
            QuitTextField(
                value = password,
                onValueChange = { password = it; error = null },
                label = "口令",
                keyboardType = KeyboardType.Password,
                visualTransformation = PasswordVisualTransformation(),
            )
            if (export) {
                Spacer(Modifier.height(9.dp))
                QuitTextField(
                    value = again,
                    onValueChange = { again = it; error = null },
                    label = "再输一遍口令",
                    keyboardType = KeyboardType.Password,
                    visualTransformation = PasswordVisualTransformation(),
                )
            }
            error?.let { Spacer(Modifier.height(7.dp)); Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.height(12.dp))
            PrimaryButton(if (export) "加密并选择保存位置" else "解密并检查备份", {
                if (export) {
                    if (password.length < BackupCrypto.MIN_PASSWORD_LENGTH) error = "口令至少需要 ${BackupCrypto.MIN_PASSWORD_LENGTH} 位。"
                    else if (password != again) error = "两次输入的口令不一致。"
                    else onConfirm(password)
                } else {
                    if (password.isEmpty()) error = "请输入口令。"
                    else onConfirm(password)
                }
            }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(7.dp))
            Text("提示：长口令比复杂符号更重要。不要用生日、手机号或与文件放在一起的密码。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
        }
    }
}
