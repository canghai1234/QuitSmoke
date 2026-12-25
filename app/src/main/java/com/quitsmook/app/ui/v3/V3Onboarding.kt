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
    var step by rememberSaveable { mutableIntStateOf(1) }
    var mode by rememberSaveable { mutableIntStateOf(0) } // 0 now, 1 past, 2 future
    var startAt by rememberSaveable { mutableLongStateOf(vm.now) }
    var daily by rememberSaveable { mutableStateOf("20") }
    var perPack by rememberSaveable { mutableStateOf("20") }
    var price by rememberSaveable { mutableStateOf("25.00") }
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

    fun startTime(): Long = when (mode) {
        0 -> vm.repository.nowSec()
        else -> startAt
    }

    fun validateProfile(): String? {
        val d = daily.toIntOrNull()
        val n = perPack.toIntOrNull()
        val p = price.toDoubleOrNull()
        if (d == null || d !in 1..500) return "每天吸烟支数应为 1–500 的整数。"
        if (n == null || n !in 1..500) return "每包支数应为 1–500 的整数。"
        if (p == null || !p.isFinite() || p < 0 || p > 1_000_000) return "请输入 0–100 万元之间的有效价格。"
        return null
    }

    fun finish() {
        val problem = validateProfile()
        if (problem != null) { error = problem; return }
        val start = startTime()
        val result = vm.completeOnboarding(
            mapOf(
                "quitDateTime" to start,
                "dailyCigarettes" to daily.toInt(),
                "cigarettesPerPack" to perPack.toInt(),
                "pricePerPack" to price.toDouble(),
                "smokingYears" to "",
                "personalMotivation" to "",
                "quitReasons" to "",
            ),
        )
        if (result.isFailure) error = result.exceptionOrNull()?.message ?: "未能保存计划"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LeafMark(Modifier.padding(2.dp))
            Spacer(Modifier.weight(1f))
            Text("$step / 2", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(18.dp))
        if (step == 1) {
            Text("把自由，留在每一次选择里。", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(8.dp))
            Text("不注册、不联网，只记录你自己。", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(28.dp))
            Text("从哪一刻开始？", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            val options = listOf(
                "现在开始" to "就从此刻出发",
                "我已经开始了" to "选一个过去的日期和时间",
                "先为未来做准备" to "选一个未来的出发日",
            )
            options.forEachIndexed { index, (title, subtitle) ->
                val selected = mode == index
                QuitCard(
                    onClick = {
                        mode = index
                        if (index == 1 && startAt >= vm.now) startAt = vm.now - 86400
                        if (index == 2 && startAt <= vm.now) startAt = vm.now + 86400
                        error = null
                    },
                    color = if (selected) palette.sage else MaterialTheme.colorScheme.surface,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                    Spacer(Modifier.height(2.dp))
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(10.dp))
            }
            if (mode != 0) {
                val zoned = Instant.ofEpochSecond(startAt).atZone(ZoneId.systemDefault())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SoftButton(
                        text = zoned.format(DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)),
                        onClick = {
                            showDatePicker(context, zoned.toLocalDate()) { picked: LocalDate ->
                                val t = zoned.toLocalTime()
                                startAt = picked.atTime(t).atZone(ZoneId.systemDefault()).toEpochSecond()
                                error = null
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    SoftButton(
                        text = zoned.format(DateTimeFormatter.ofPattern("HH:mm", Locale.US)),
                        onClick = {
                            showTimePicker(context, zoned.toLocalTime()) { picked: LocalTime ->
                                startAt = zoned.toLocalDate().atTime(picked).atZone(ZoneId.systemDefault()).toEpochSecond()
                                error = null
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.height(22.dp))
            PrimaryButton(text = "继续", onClick = {
                if (mode == 2 && startAt <= vm.repository.nowSec()) {
                    error = "未来的出发日需要晚于现在。"
                } else if (mode == 1 && startAt > vm.repository.nowSec()) {
                    error = "过去的起点不能晚于现在。"
                } else {
                    error = null; step = 2
                }
            }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(14.dp))
            TextButton(onClick = { if (!busy) restore.launch(arrayOf("application/json", "text/plain", "*/*")) }, enabled = !busy) {
            Text("已有旧版明文备份？从本地恢复", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(4.dp))
            Text("可以恢复 2.1 加密备份（需输入口令）或旧版明文备份（先警示）。确认后自动保存当前快照，再校验并覆盖。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text("你的吸烟习惯", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(8.dp))
            Text("只是估算，不用于评判；以后可在「我的 → 计划」修改。", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(22.dp))
            QuitTextField(value = daily, onValueChange = { daily = it.filter(Char::isDigit).take(3); error = null }, label = "每天吸几支", suffix = "支", keyboardType = KeyboardType.Number)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuitTextField(value = perPack, onValueChange = { perPack = it.filter(Char::isDigit).take(3); error = null }, label = "每包几支", suffix = "支", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                QuitTextField(value = price, onValueChange = { price = it.filter { c -> c.isDigit() || c == '.' }.take(10); error = null }, label = "每包价格", suffix = "元", keyboardType = KeyboardType.Decimal, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            val dayCost = (price.toDoubleOrNull() ?: 0.0) * (daily.toIntOrNull() ?: 0) / (perPack.toIntOrNull()?.takeIf { it > 0 } ?: 20)
            V3Banner("按这个习惯，每天约花费 ¥${String.format(Locale.US, "%.2f", dayCost)}。这个数字只帮你了解自己的习惯。")
            Spacer(Modifier.height(18.dp))
            if (mode == 2) {
                Text("出发前，不必做完美准备。到那天，我们会陪你迈出第一步。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.height(26.dp))
            PrimaryButton(text = "进入QuitSmoke", onClick = ::finish, modifier = Modifier.fillMaxWidth(), enabled = !busy)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                TextButton(onClick = { step = 1; error = null }) { Text("返回上一步", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }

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
